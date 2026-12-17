package studio.osx2.necrocraft;

import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

/** Separate from puzzle progress: a failed combat never calls or resets a puzzle. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class VoidGuardianEncounter {
    public static final ResourceLocation ID=new ResourceLocation(NecroCraft.ID,"void_guardian");
    static final String READY="GuardReady", LEFT="GuardLeft", BODY="GuardBody", LOST="GuardLost";
    static final String[] NAMES={"zvonar","vodomer","dvulikiy","svetolov","slepok"};

    private VoidGuardianEncounter() {}

    @SubscribeEvent public static void register(RegistryEvent.Register<EntityEntry> event){
        VoidGuardianFx.register();
        event.getRegistry().register(EntityEntryBuilder.create().entity(EntityVoidGuardian.class)
            .id(ID,92).name("void_guardian").tracker(80,1,true).build());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent event){
        if(event.getEntityLiving() instanceof EntityVoidGuardian && event.getEntityLiving().world instanceof WorldServer)
            QueenDungeons.voidGuardianDead((WorldServer)event.getEntityLiving().world,(EntityVoidGuardian)event.getEntityLiving());
    }

    static boolean ready(VoidWing wing){return wing.state.getBoolean(READY);}
    static void arm(VoidWing wing){wing.state.setBoolean(READY,true);}

    private static final String WAVE="GuardWave", BONUS="GuardBonus", DOWN="GuardDown", NEXT="GuardNext";
    private static final int WAVES=3;
    private static String key(int slot){return slot==0?BODY:BODY+slot;}
    private static String lost(int slot){return slot==0?LOST:LOST+slot;}
    private static int size(NBTTagCompound n){return Math.max(1,Math.min(5,n.getInteger(WAVE)+n.getInteger(BONUS)));}
    private static void forget(NBTTagCompound n,int i){
        n.removeTag(key(i)+"Most");n.removeTag(key(i)+"Least");n.removeTag(lost(i));
    }
    private static Entity tracked(WorldServer w,NBTTagCompound n,int slot){
        return n.hasUniqueId(key(slot))?w.getEntityFromUuid(n.getUniqueId(key(slot))):null;
    }
    // Snapshot once for all waves. Count only live bodies in this dungeon, not absent contract slots.
    static int bonus(WorldServer w,AxisAlignedBB site){
        java.util.Map<UUID,java.util.Set<Integer>> party=new java.util.HashMap<>();
        for(net.minecraft.entity.player.EntityPlayer p:w.playerEntities)
            if(DungeonParty.fighter(p)&&site.intersects(p.getEntityBoundingBox()))
                party.put(p.getUniqueID(),new java.util.HashSet<>());
        for(EntityMercenary npc:w.getEntitiesWithinAABB(EntityMercenary.class,site)){
            java.util.Set<Integer> slots=party.get(npc.leader());
            if(slots!=null&&npc.slot()>=0&&npc.state()==EntityMercenary.HIRED&&npc.isEntityAlive()
                &&!npc.isDead&&Servants.ownerOf(npc)==null)slots.add(npc.slot());
        }
        int count=party.size();
        for(java.util.Set<Integer> slots:party.values())count+=slots.size();
        return DungeonParty.bonus(count);
    }
    static boolean clearOrTick(WorldServer w,VoidWing wing,List<EntityPlayerMP> group,AxisAlignedBB siteBounds){
        NBTTagCompound n=wing.state;
        if(w.getDifficulty()==EnumDifficulty.PEACEFUL){
            for(int i=0;i<5;i++){
                Entity g=tracked(w,n,i);
                if(g instanceof EntityVoidGuardian)g.setDead();
            }
            return true;
        }
        if(!n.hasKey(WAVE)){
            if(n.hasKey(LEFT)&&n.getInteger(LEFT)==0)return true;
            if(group.stream().noneMatch(DungeonParty::fighter))return false;
            n.setInteger(BONUS,bonus(w,siteBounds));
            n.setInteger(WAVE,1);
            n.setInteger(LEFT,size(n));
            for(EntityPlayerMP p:group)announce(p,wing.stage-1);
        }
        long now=w.getTotalWorldTime();
        if(n.getInteger(LEFT)==0){
            if(n.getInteger(WAVE)>=WAVES)return true;
            if(!n.hasKey(NEXT)){n.setLong(NEXT,now+45);return false;}
            if(now<n.getLong(NEXT)||group.stream().noneMatch(DungeonParty::fighter))return false;
            n.removeTag(NEXT);n.removeTag(DOWN);
            n.setInteger(WAVE,n.getInteger(WAVE)+1);
            n.setInteger(LEFT,size(n));
        }
        if(group.stream().noneMatch(DungeonParty::fighter))return false;
        int made=0;
        for(int i=0;i<size(n);i++){
            if((n.getInteger(DOWN)&(1<<i))!=0)continue;
            if(n.hasUniqueId(key(i))){
                Entity g=tracked(w,n,i);
                if(g instanceof EntityVoidGuardian){n.removeTag(lost(i));continue;}
                long since=n.getLong(lost(i));
                if(!n.hasKey(lost(i))||since>now){n.setLong(lost(i),now);continue;}
                if(now-since<120||!w.isAreaLoaded(wing.at(0,1,0),34))continue;
                forget(n,i);
            }
            if(spawn(w,wing,i))made++;
        }
        if(made>0)for(EntityPlayerMP p:group)p.sendStatusMessage(new net.minecraft.util.text.TextComponentString(
            "◆ "+n.getInteger(WAVE)+"/"+WAVES+"   ").appendSibling(
            new TextComponentTranslation("necrocraft.void.guard.remaining",n.getInteger(LEFT))),true);
        return false;
    }
    private static boolean spawn(WorldServer w,VoidWing wing,int slot){
        NBTTagCompound n=wing.state;
        int v=wing.stage-1, lane=EntityVoidGuardian.lane(slot);
        int x=v==1?-10:v==4?6:v==3?lane*2:lane*4, y=v==4?4:1;
        int z=v==2?-5:v==3?7:v==4?10-4*slot:v==1?lane*4:0;
        EntityVoidGuardian g=new EntityVoidGuardian(w);
        g.setup(v,wing.at(0,0,0),wing.facing,slot);
        if(v==4)g.setRecording(n.getByteArray("track"),n.getInteger("length"));
        int[][] offsets={{0,0},{0,-3},{0,3},{-2,0},{2,0},{0,-6},{0,6},{-1,0},{1,0}};
        for(int[] off:offsets){
            BlockPos foot=wing.at(x+off[0],y,z+off[1]);
            g.setLocationAndAngles(foot.getX()+.5,foot.getY(),foot.getZ()+.5,wing.facing.getOpposite().getHorizontalAngle(),0);
            if(!w.isBlockLoaded(foot)||!w.getCollisionBoxes(g,g.getEntityBoundingBox()).isEmpty()
                    ||!w.checkNoEntityCollision(g.getEntityBoundingBox())
                    ||w.getCollisionBoxes(g,g.getEntityBoundingBox().offset(0,-.18,0)).isEmpty())continue;
            if(w.spawnEntity(g)){n.setUniqueId(key(slot),g.getUniqueID());return true;}
        }
        return false;
    }

    private static void announce(EntityPlayerMP player,int v){
        BestiaryProgressNetwork.sendTale(player,"necrocraft.void.guard."+NAMES[v],
            new TextComponentTranslation("necrocraft.void.guard."+NAMES[v]+".intro"));
    }

    static boolean interact(WorldServer w,VoidWing wing,EntityPlayerMP p,BlockPos pos){
        for(int i=0;i<size(wing.state);i++){
            Entity e=tracked(w,wing.state,i);
            if(e instanceof EntityVoidGuardian&&e.isEntityAlive()&&((EntityVoidGuardian)e).interactProp(p,pos))return true;
        }
        return false;
    }

    static boolean tracks(VoidWing wing,UUID id){
        NBTTagCompound n=wing.state;
        if(!ready(wing))return false;
        for(int i=0;i<size(n);i++)if(n.hasUniqueId(key(i))&&n.getUniqueId(key(i)).equals(id))return true;
        return false;
    }

    static boolean defeated(VoidWing wing,UUID id){
        NBTTagCompound n=wing.state;
        if(!ready(wing))return false;
        for(int i=0;i<size(n);i++)if(n.hasUniqueId(key(i))&&n.getUniqueId(key(i)).equals(id)){
            forget(n,i);
            n.setInteger(DOWN,n.getInteger(DOWN)|(1<<i));
            n.setInteger(LEFT,Math.max(0,n.getInteger(LEFT)-1));
            return true;
        }
        return false;
    }
}
