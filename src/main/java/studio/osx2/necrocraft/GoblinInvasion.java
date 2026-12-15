package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.BlockChest;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Surface invasion. Cancelling/restarting never commits an unfinished theft. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinInvasion {
    static final String TAG="NecroCraftInvasion", OLD="necrocraft.undead_raid";
    private static final String OWNER="NecroCraftRaidChestOwner", CHEST_ID="NecroCraftRaidChestId";
    private static final int TIMEOUT=20*180, ESCAPE_TIMEOUT=20*35, PAUSE=80;
    private static Raid active;
    static boolean running(){return active!=null;}

    private static final String CLOCK="necrocraft_goblin_invasion_clock";

    public static final class Clock extends WorldSavedData {
        private long deadline;
        public Clock(String name){super(name);}
        @Override public void readFromNBT(NBTTagCompound tag){deadline=tag.getLong("Next");}
        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag){tag.setLong("Next",deadline);return tag;}
        private void advance(WorldServer w,long now) {
            deadline=now+24000L*(8+w.rand.nextInt(2));markDirty();
        }
    }

    private static Clock clock(WorldServer w) {
        MapStorage storage=w.getPerWorldStorage();
        Clock c=(Clock)storage.getOrLoadData(Clock.class,CLOCK);
        if(c==null){c=new Clock(CLOCK);storage.setData(CLOCK,c);}
        if(c.deadline<=0)c.advance(w,w.getTotalWorldTime());
        return c;
    }

    private static void natural(WorldServer w,long now) {
        if(w.provider.getDimension()!=0||now%100!=0)return;
        Clock c=clock(w);
        if(active!=null||w.getDifficulty()==EnumDifficulty.PEACEFUL||now<c.deadline)return;
        // Don't fill unloaded chunks, target players inside lairs, or reset the timer on relog.
        ArrayList<EntityPlayerMP> candidates=new ArrayList<>();
        for(EntityPlayer p:w.playerEntities)
            if(p instanceof EntityPlayerMP&&eligible(w,(EntityPlayerMP)p)&&w.canSeeSky(p.getPosition()))candidates.add((EntityPlayerMP)p);
        if(!candidates.isEmpty())start(w,candidates.get(w.rand.nextInt(candidates.size())));
    }

    private static boolean eligible(WorldServer w,EntityPlayerMP p) {
        return w!=null&&w==p.world&&p.isEntityAlive()&&w.getDifficulty()!=EnumDifficulty.PEACEFUL
             &&!p.isCreative()&&!p.isSpectator()&&!GateSystem.lair(w,p.getPosition());
    }

    private static final class Raid {
        final WorldServer world;
        final UUID id=UUID.randomUUID(), owner;
        final BlockPos home;
        final long until;
        final Map<UUID,Watch> alive=new HashMap<>();
        final BossInfoServer bar=new BossInfoServer(new TextComponentTranslation("necrocraft.invasion.title"),BossInfo.Color.YELLOW,BossInfo.Overlay.PROGRESS);
        int wave,total;
        long next;
        boolean kingDead;
        EntityGoblinGatherer thief;
        BlockPos chest, exit;
        String chestId;
        int slot=-1;
        ItemStack cargo=ItemStack.EMPTY;
        long fleeUntil;
        Raid(WorldServer w,EntityPlayer p) {
            world=w; owner=p.getUniqueID();home=p.getPosition();
            next=w.getTotalWorldTime();until=next+TIMEOUT;
        }
    }
    private static final class Watch {
        final EntityLiving mob;
        BlockPos position;
        int still;
        Watch(EntityLiving e) {mob=e;position=e.getPosition();}
    }

    static boolean start(WorldServer w,EntityPlayerMP p) {
        if(active!=null||Challenges.robberyRunning()||!eligible(w,p))return false;
        // Manual starts also restart the interval, preventing an immediate automatic follow-up.
        if(w.provider.getDimension()==0)clock(w).advance(w,w.getTotalWorldTime());
        Raid r=new Raid(w,p);active=r;r.bar.addPlayer(p);
        say(p,"start");return true;
    }

    static void stop(WorldServer w,boolean silent) {
        Raid r=active;
        if(r==null||r.world!=w)return;
        active=null;for(EntityPlayerMP member:new java.util.ArrayList<>(r.bar.getPlayers()))r.bar.removePlayer(member);
        for(Watch x:r.alive.values())x.mob.setDead();
        EntityPlayer p=w.getPlayerEntityByUUID(r.owner);
        if(!silent&&p!=null)say(p,"ended");
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void placed(BlockEvent.PlaceEvent e) {
        if(e.getWorld().isRemote||!(e.getPlayer() instanceof EntityPlayerMP)
            ||!(e.getPlacedBlock().getBlock() instanceof BlockChest))return;
        TileEntity te=e.getWorld().getTileEntity(e.getPos());
        if(te instanceof TileEntityChest) {
            te.getTileData().setString(OWNER,e.getPlayer().getUniqueID().toString());
            te.getTileData().setString(CHEST_ID,UUID.randomUUID().toString());
            te.markDirty();
        }
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload e) {
        if(active!=null&&active.world==e.getWorld()) stop(active.world,true);
    }

    @SubscribeEvent public static void joined(EntityJoinWorldEvent e) {
        Entity mob=e.getEntity();
        if(mob.world.isRemote)return;
        String id=mob.getEntityData().getString(TAG);
        if(mob.getEntityData().getBoolean(OLD)||(!id.isEmpty()&&(active==null||!id.equals(active.id.toString()))))
            e.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void died(LivingDeathEvent e) {
        Raid r=active;
        EntityLiving entity=e.getEntityLiving() instanceof EntityLiving?(EntityLiving)e.getEntityLiving():null;
        if(r!=null&&entity!=null&&entity.world==r.world&&r.alive.remove(entity.getUniqueID())!=null) {
            if(entity instanceof EntityGoblinKing)r.kingDead=true;
            if(entity==r.thief){r.thief=null;r.cargo=ItemStack.EMPTY;}
        }
    }

    @SubscribeEvent public static void tick(TickEvent.WorldTickEvent e) {
        if(e.phase!=TickEvent.Phase.END||!(e.world instanceof WorldServer))return;
        WorldServer w=(WorldServer)e.world;long now=w.getTotalWorldTime();
        natural(w,now);
        Raid r=active;
        if(r==null||w!=r.world)return;
        if(now%10!=0)return;
        EntityPlayer p=w.getPlayerEntityByUUID(r.owner);
        if(!(p instanceof EntityPlayerMP)||!p.isEntityAlive()||p.isCreative()||p.isSpectator()
          ||p.getDistanceSq(r.home)>60*60||now>=r.until||w.getDifficulty()==EnumDifficulty.PEACEFUL){stop(w,false);return;}
        for(Watch x:r.alive.values()){
            if(x.mob.isDead||w.getEntityFromUuid(x.mob.getUniqueID())!=x.mob){stop(w,false);return;}
            if(x.mob.getDistanceSq(x.position)>2.0){x.position=x.mob.getPosition();x.still=0;}
            else if(++x.still==8)x.mob.setGlowing(true);
        }
        if(r.thief!=null)thiefTick(r,p,now);
        if(!r.alive.isEmpty()){
            r.next=now+PAUSE;
            r.bar.setPercent((float)r.alive.size()/r.total);return;
        }
        if(now<r.next)return;
        if(r.wave==2){
            if(!r.kingDead){stop(w,false);return;}
            stop(w,true);
            EntityItem reward=new EntityItem(w,p.posX,p.posY+.25,p.posZ,GoblinKingForkItem.reward());
            reward.setNoPickupDelay();
            if(w.spawnEntity(reward)) say(p,"victory");
            return;
        }
        if(!spawn(r,p)) stop(w,false);
    }

    private static void prepareRaider(EntityGoblinGatherer mob) {
        // Use the ordinary green rig but not the gatherer's native chest/ground/inventory AI.
        for (net.minecraft.entity.ai.EntityAITasks tasks : new net.minecraft.entity.ai.EntityAITasks[]{mob.tasks,mob.targetTasks})
            for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(tasks.taskEntries))
                if (!(entry.action instanceof net.minecraft.entity.ai.EntityAISwimming)
                        && !(entry.action instanceof EntityGoblin.Fight)) tasks.removeTask(entry.action);
        mob.setCanPickUpLoot(false);
        mob.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24);
        mob.setHealth(24);
        mob.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);
        mob.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        mob.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
        mob.setCustomNameTag(new TextComponentTranslation("necrocraft.challenge.runner").getUnformattedText());
        mob.setAlwaysRenderNameTag(true);
    }

    private static boolean spawn(Raid r,EntityPlayer p) {
        ArrayList<EntityLiving> mobs=new ArrayList<>();
        if(r.wave++==0){r.thief=new EntityGoblinGatherer(r.world);prepareRaider(r.thief);mobs.add(r.thief);mobs.add(new EntityGoblinDefender(r.world));
            mobs.add(new EntityGoblinWarrior(r.world));if(r.world.rand.nextBoolean())mobs.add(new EntityGoblinWarrior(r.world));}
        else {mobs.add(new EntityGoblinKing(r.world));mobs.add(new EntityGoblinDefender(r.world));mobs.add(new EntityGoblinWarrior(r.world));}
        for(EntityLiving mob:mobs){
            if(!place(r,mob))return false;
            mob.getEntityData().setString(TAG,r.id.toString());
            mob.enablePersistence();
            if(!r.world.spawnEntity(mob))return false;
            mob.setAttackTarget(p);
            r.alive.put(mob.getUniqueID(),new Watch(mob));
        }
        r.total=mobs.size();r.bar.setPercent(1);
        r.bar.setName(new TextComponentTranslation("necrocraft.invasion.wave",r.wave));
        say(p,"wave",r.wave);
        if(r.wave==1){r.exit=r.thief.getPosition();r.thief.setAttackTarget(null);}
        return true;
    }

    private static boolean place(Raid r,EntityLiving e) {
        WorldServer world=r.world;
        for(int i=0;i<24;i++){
            double a=world.rand.nextDouble()*2*Math.PI, radius=18+world.rand.nextInt(8);
            int x=(int)Math.floor(r.home.getX()+Math.cos(a)*radius),z=(int)Math.floor(r.home.getZ()+Math.sin(a)*radius);
            if(!world.isBlockLoaded(new BlockPos(x,r.home.getY(),z)))continue;
            BlockPos foot=GateSystem.ground(world,x,z,r.home.getY());
            if(foot==null||Math.abs(foot.getY()-r.home.getY())>9)continue;
            e.setPosition(foot.getX()+.5,foot.getY(),foot.getZ()+.5);
            if(!GateSystem.lair(world,foot)&&world.getCollisionBoxes(e,e.getEntityBoundingBox()).isEmpty()
                &&!world.containsAnyLiquid(e.getEntityBoundingBox()))return true;
        }
        return false;
    }

    private static boolean own(Raid r,TileEntityChest c) {
        return !c.isInvalid()&&r.world.isBlockLoaded(c.getPos())
            &&r.owner.toString().equals(c.getTileData().getString(OWNER))&&c.getTileData().hasKey(CHEST_ID);
    }

    private static TileEntityChest chestAt(Raid r,BlockPos pos) {
        if(pos==null||!r.world.isBlockLoaded(pos))return null;
        TileEntity c=r.world.getTileEntity(pos);
        return c instanceof TileEntityChest && own(r,(TileEntityChest)c)?(TileEntityChest)c:null;
    }

    private static void thiefTick(Raid r,EntityPlayer p,long now) {
        EntityGoblinGatherer thief=r.thief;
        if(!r.cargo.isEmpty()){
            if(now>r.fleeUntil){r.cargo=ItemStack.EMPTY;thief.setAttackTarget(p);return;}
            thief.setAttackTarget(null);thief.detachHome();
            if(thief.getDistanceSqToCenter(r.exit)<=4){
                TileEntityChest c=chestAt(r,r.chest);
                // No debit exists before this point. Only exact unchanged stack in the same placed chest is debited.
                if(c!=null&&r.chestId.equals(c.getTileData().getString(CHEST_ID))
                    &&ItemStack.areItemStacksEqual(c.getStackInSlot(r.slot),r.cargo)){
                    c.setInventorySlotContents(r.slot,ItemStack.EMPTY);c.markDirty();
                    say(p,"escaped",r.cargo.getTextComponent());
                    r.alive.remove(thief.getUniqueID());r.thief=null;thief.setDead();
                } else thief.setAttackTarget(p);
                r.cargo=ItemStack.EMPTY;
                return;
            }
            thief.getNavigator().tryMoveToXYZ(r.exit.getX()+.5,r.exit.getY(),r.exit.getZ()+.5,1.3);
            return;
        }
        if(r.slot>=0 || now%20!=0)return;
        TileEntityChest nearest=null;
        if(r.chest!=null)nearest=chestAt(r,r.chest);
        if(nearest==null){
            double best=22*22;
            for(TileEntity c:r.world.loadedTileEntityList)
                if(c instanceof TileEntityChest&&own(r,(TileEntityChest)c)&&!((TileEntityChest)c).isEmpty()
                    &&c.getPos().distanceSq(r.home)<best){nearest=(TileEntityChest)c;best=c.getPos().distanceSq(r.home);}
            if(nearest==null){thief.setAttackTarget(p);return;}
            r.chest=nearest.getPos();
        }
        thief.setAttackTarget(null);thief.detachHome();
        if(thief.getDistanceSqToCenter(r.chest)>6.25){
            thief.getNavigator().tryMoveToXYZ(r.chest.getX()+.5,r.chest.getY(),r.chest.getZ()+.5,1.16);return;
        }
        for(int slot=0;slot<nearest.getSizeInventory();slot++){
            ItemStack stack=nearest.getStackInSlot(slot);
            if(stack.isEmpty())continue;
            r.chestId=nearest.getTileData().getString(CHEST_ID);
            r.slot=slot;r.cargo=stack.copy();r.fleeUntil=now+ESCAPE_TIMEOUT;
            say(p,"stealing",r.cargo.getTextComponent(),r.chest.getX(),r.chest.getY(),r.chest.getZ());
            return;
        }
        r.chest=null;
    }

    private static void say(EntityPlayer p,String key,Object... values){
        p.sendStatusMessage(new TextComponentTranslation("necrocraft.invasion."+key,values),false);
    }
}
