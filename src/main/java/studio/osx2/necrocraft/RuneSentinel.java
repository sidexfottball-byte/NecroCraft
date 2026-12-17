package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Optional sentinels do not belong to the main wave, and never carry a rune as loot. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RuneSentinel {
    private static final String TAG="RuneSentinel";
    private RuneSentinel(){}
    static boolean locked(NBTTagCompound n){return n.getInteger("Sentinels")>0;}
    static void arm(WorldServer w,BlockPos c,NBTTagCompound n,EntityPlayerMP p){
        int m=n.getInteger("Meta");
        if(m!=4&&m!=12)return;
        int group=DungeonParty.expedition(w.playerEntities, e ->
            w.provider.getDimension()==GateSystem.ID ? GateRules.instanceAt(e.posX)==GateRules.instanceAt(c.getX())
            : e.getEntityBoundingBox().intersects(new AxisAlignedBB(c).grow(6)));
        n.setInteger("Sentinels",1+DungeonParty.bonus(group));
        maintain(w,c,n,p);
    }
    static void maintain(WorldServer w,BlockPos c,NBTTagCompound n,EntityPlayerMP p){
        if(!locked(n)||!w.isAreaLoaded(c,6))return;
        for(int i=0;i<n.getInteger("Sentinels");i++){
            String slot="G"+i;
            if(n.getBoolean(slot+"Down"))continue;
            if(n.hasUniqueId(slot)){
                Entity existing=w.getEntityFromUuid(n.getUniqueId(slot));
                if(existing!=null&&!existing.isDead)continue;
                // Unloaded or removed without a death is not a victory. Allow chunks to finish loading first.
                if(!n.hasKey(slot+"Missing"))n.setLong(slot+"Missing",w.getTotalWorldTime());
                if(w.getTotalWorldTime()-n.getLong(slot+"Missing")<100)continue;
            }
            net.minecraft.entity.EntityCreature mob=n.getInteger("Meta")==4?EntityBellMane.create(w):EntityRoyalHalberd.create(w);
            mob.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(mob.getMaxHealth()*2);
            mob.setHealth(mob.getMaxHealth());
            mob.enablePersistence();
            mob.setHomePosAndDistance(c.up(),6);
            mob.getEntityData().setBoolean(TAG,true);
            mob.getEntityData().setLong("Relic",c.toLong());
            mob.getEntityData().setInteger("Index",i);
            for(int j=0;j<9;j++){
                int k=(i+j)%9;
                mob.setLocationAndAngles(c.getX()+.5+((k+1)%3-1)*3,c.getY()+1,c.getZ()-2.5+k/3*3,0,0);
                if(!w.getCollisionBoxes(mob,mob.getEntityBoundingBox()).isEmpty()
                    ||!w.checkNoEntityCollision(mob.getEntityBoundingBox()))continue;
                if(w.spawnEntity(mob)){
                    n.setUniqueId(slot,mob.getUniqueID());
                    n.removeTag(slot+"Missing");
                    if(DungeonParty.fighter(p))mob.setAttackTarget(p);
                }
                break;
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void killed(LivingDeathEvent ev){
        Entity mob=ev.getEntityLiving();
        if(!(mob.world instanceof WorldServer)||!mob.getEntityData().getBoolean(TAG))return;
        WorldServer w=(WorldServer)mob.world;
        BlockPos c=BlockPos.fromLong(mob.getEntityData().getLong("Relic"));
        RunePuzzleRooms d=RunePuzzleRooms.get(w);
        NBTTagCompound n=d.room(c);
        String slot="G"+mob.getEntityData().getInteger("Index");
        if(RuneItem.decommissioned(n.getInteger("Meta"))||!locked(n)||!mob.getUniqueID().equals(n.getUniqueId(slot)))return;
        n.setBoolean(slot+"Down",true);
        for(int i=0;i<n.getInteger("Sentinels");i++)if(!n.getBoolean("G"+i+"Down")){d.markDirty();return;}
        n.setInteger("Sentinels",0);
        for(net.minecraft.entity.player.EntityPlayer p:w.playerEntities)
            if(d.find(p.getPosition())!=null&&c.equals(d.find(p.getPosition()))&&p.isEntityAlive()&&!p.isSpectator()){
                n.setBoolean("Won"+p.getUniqueID(),true);
                p.sendMessage(new TextComponentTranslation("necrocraft.rune_trial.solved"));
            }
        d.markDirty();
    }
    @SubscribeEvent public static void leash(LivingUpdateEvent ev){
        if(!(ev.getEntityLiving() instanceof EntityLiving))return;
        EntityLiving mob=(EntityLiving)ev.getEntityLiving();
        if(!(mob.world instanceof WorldServer)||mob.ticksExisted%20!=0||!mob.getEntityData().getBoolean(TAG))return;
        WorldServer w=(WorldServer)mob.world;
        BlockPos c=BlockPos.fromLong(mob.getEntityData().getLong("Relic"));
        NBTTagCompound n=RunePuzzleRooms.get(w).room(c);
        if(RuneItem.decommissioned(n.getInteger("Meta"))||!locked(n)||!mob.getUniqueID().equals(n.getUniqueId("G"+mob.getEntityData().getInteger("Index")))
            ||(mob.dimension==GateSystem.ID&&!GateData.get(w.getMinecraftServer().getWorld(0)).gates.containsKey(GateRules.instanceAt(c.getX())))){
            mob.setDead();
            return;
        }
        if(mob.getDistanceSqToCenter(c)>81){
            mob.setAttackTarget(null);
            mob.setPositionAndUpdate(c.getX()+.5,c.getY()+1,c.getZ()-2.5);
        }
    }
}
