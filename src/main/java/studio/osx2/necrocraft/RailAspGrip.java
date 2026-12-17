package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Finite, server-authorized participant bindings; never serialized as mounts. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RailAspGrip {
    private static final String RETURN="NecroCraftRailAspReturn";
    private static final Map<EntityPlayerMP,Session> HELD=new WeakHashMap<>();
    private static final Map<EntityPlayerMP,Long> GRACE=new WeakHashMap<>(), RESCUE=new WeakHashMap<>();
    private static final Map<EntityPlayerMP,Shove> SHOVED=new WeakHashMap<>();
    private static long next;

    private static final class Shove {
        final long until;
        final double edge;
        final int side;
        Shove(long until,double edge,int side){this.until=until;this.edge=edge;this.side=side;}
    }
    private RailAspGrip(){}

    static final class Session {
        final EntityRailAsp boss;
        final EntityPlayerMP player;
        final int slot,duration,needed;
        final long id,began;
        final Vec3d initial;
        int progress,nextPulse;
        Vec3d lastPin;
        long lastPress,lastHold,lastSync,lastGain,lastCorrection;
        boolean restored;
        Session(EntityRailAsp boss,EntityPlayerMP player,int slot,int duration,int needed){
            this.boss=boss;this.player=player;this.slot=slot;this.duration=duration;this.needed=needed;
            id=++next;began=boss.world.getTotalWorldTime();initial=player.getPositionVector();lastPin=initial;
            lastPress=lastHold=lastSync=lastGain=lastCorrection=began-99;
        }
        int age(){return (int)Math.max(0,boss.world.getTotalWorldTime()-began);}
    }

    static boolean available(EntityPlayerMP p,EntityRailAsp boss){
        return p.world==boss.world && p.isEntityAlive() && !p.isRiding() && !p.isBeingRidden()
                && !HELD.containsKey(p) && QueenGrapple.available(p)
                && GRACE.getOrDefault(p,Long.MIN_VALUE)<=boss.world.getTotalWorldTime();
    }
    static boolean valid(Session s){
        EntityPlayerMP p=s.player;
        GateData.Gate gate=s.boss.activeGate();
        return HELD.get(p)==s && gate!=null && s.boss.world.getEntityByID(s.boss.getEntityId())==s.boss
                && s.boss.isEntityAlive() && s.boss.playerFoe(p) && p.isEntityAlive() && p.world==s.boss.world
                && !p.isRiding() && !p.isBeingRidden() && s.boss.gateFoe(p,gate)
                && p.getServer()!=null && p.getServer().getPlayerList().getPlayerByUUID(p.getUniqueID())==p
                && s.age()<s.duration+14;
    }
    @Nullable static Session begin(EntityRailAsp asp,EntityPlayerMP p,int slot,int duration,int needed){
        if(!available(p,asp))return null;
        Session s=new Session(asp,p,slot,duration,needed);
        if(!safe(p,s.initial))return null;
        HELD.put(p,s);
        p.resetActiveHand();
        NBTTagCompound back=new NBTTagCompound();
        back.setInteger("Dim",p.dimension);
        back.setInteger("Gate",GateRules.instanceAt(p.posX));
        back.setDouble("X",p.posX);back.setDouble("Y",p.posY);back.setDouble("Z",p.posZ);
        p.getEntityData().setTag(RETURN,back);
        stop(p);
        sync(s);
        return s;
    }

    static boolean safe(EntityPlayerMP p,Vec3d point){
        AxisAlignedBB box=p.getEntityBoundingBox().offset(point.x-p.posX,point.y-p.posY,point.z-p.posZ).shrink(.006);
        return p.world.isBlockLoaded(new BlockPos(point)) && !p.world.collidesWithAnyBlock(box);
    }
    static boolean clearPin(EntityPlayerMP p,Vec3d from,Vec3d goal){
        Vec3d delta=goal.subtract(from);
        int pieces=Math.max(1,(int)Math.ceil(delta.lengthVector()/.25));
        for(int i=1;i<=pieces;i++)if(!safe(p,from.add(delta.scale(i/(double)pieces))))return false;
        return true;
    }
    private static boolean connected(EntityPlayerMP p){
        return p.connection!=null && p.connection.getNetworkManager()!=null && p.connection.getNetworkManager().isChannelOpen();
    }
    private static void stop(EntityPlayerMP p){
        p.motionX=p.motionY=p.motionZ=0;
        p.fallDistance=0;
        if(p.isSneaking())p.setSneaking(false);
    }
    private static void place(EntityPlayerMP p,Vec3d v,boolean send){
        if(send && connected(p))p.connection.setPlayerLocation(v.x,v.y,v.z,p.rotationYaw,p.rotationPitch);
        else p.setPosition(v.x,v.y,v.z);
    }
    private static Vec3d position(Session s){
        if(s.slot==0)return s.initial;
        return RailAspPose.feet(s.boss,s.slot,s.boss.poseAge());
    }

    static void tick(Session s){
        if(!valid(s))return;
        long now=s.boss.world.getTotalWorldTime();
        if(s.lastHold>=now-5 && s.lastPress<now-2 && s.lastGain<=now-5 && s.age()>4) gain(s,now);
        if(now-s.lastSync>=5)sync(s);
    }

    static void sync(Session s){
        s.lastSync=s.boss.world.getTotalWorldTime();
        if(connected(s.player))RailAspInput.hud(s.player,s.id,s.boss.getEntityId(),s.slot==0?1:s.slot<0?2:3,
                s.progress,s.needed,s.duration,Math.max(0,s.duration-s.age()));
    }

    static void input(EntityPlayerMP p,EntityRailAsp asp,long id,boolean held){
        Session s=HELD.get(p);
        if(s==null || s.boss!=asp || s.id!=id || !valid(s) || s.age()>=s.duration)return;
        long now=asp.world.getTotalWorldTime();
        if(held) {
            if(s.lastPress<now-5)s.lastHold=now;
        } else if(now-s.lastPress>=3) {
            s.lastPress=now;s.lastHold=now-99;
            if(now-s.lastGain>=3)gain(s,now);
        }
    }

    private static void gain(Session s,long now){
        if(s.progress>=(s.slot!=0&&!s.boss.eyeRunning()?RailAspPose.EYE_HEAD_TAPS:s.needed))return;
        s.lastGain=now;s.progress++;sync(s);
    }

    static double aim(EntityPlayerMP p,Vec3d target,double max){
        Vec3d eyes=p.getPositionEyes(1F), relative=target.subtract(eyes);
        if(relative.lengthSquared()>max*max)return Double.POSITIVE_INFINITY;
        Vec3d dir=p.getLookVec();
        double forward=relative.dotProduct(dir);
        if(forward<.15)return Double.POSITIVE_INFINITY;
        double miss=relative.subtract(dir.scale(forward)).lengthVector();
        if(miss>1.18)return Double.POSITIVE_INFINITY;
        RayTraceResult ray=p.world.rayTraceBlocks(eyes,target,false,true,false);
        if(ray!=null && ray.hitVec.squareDistanceTo(target)>.06)return Double.POSITIVE_INFINITY;
        return miss;
    }

    static boolean rescuerTap(EntityPlayerMP p) {
        long now=p.world.getTotalWorldTime();
        if(RESCUE.getOrDefault(p,Long.MIN_VALUE)>now)return false;
        RESCUE.put(p,now+8);return true;
    }

    static void release(Session s,boolean thrown){
        EntityPlayerMP p=s.player;
        if(HELD.get(p)!=s)return;
        HELD.remove(p);
        p.getEntityData().removeTag(RETURN);
        if(connected(p))RailAspInput.hud(p,s.id,s.boss.getEntityId(),0,0,1,1,0);
        if(p.world!=s.boss.world || !p.isEntityAlive())return;
        long now=p.world.getTotalWorldTime();
        GRACE.put(p,now+32);
        stop(p);
        if(s.slot==0)return;
        Vec3d at=p.getPositionVector(), along=at.subtract(s.boss.getPositionVector());
        Vec3d away=new Vec3d(along.x,0,along.z).normalize();
        Vec3d goal=at.add(away.scale(.73));
        if(!safe(p,at) || !connected(p)){
            if(safe(p,s.initial)) place(p,s.initial,true);
        } else if(safe(p,goal)) place(p,goal,true);
        else place(p,at,true);
        if(thrown && connected(p)){
            p.motionX=away.x*.27;p.motionY=.02;p.motionZ=away.z*.27;
            p.connection.sendPacket(new SPacketEntityVelocity(p));
        }
    }

    @SubscribeEvent public static void playerTick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)event.player;
        Shove shove=SHOVED.get(p);
        if(shove!=null)advanceShove(p,shove);
        Session s=HELD.get(p);
        if(s==null||s.slot!=0)return;
        if(!valid(s)){release(s,false);return;}
        follow(s);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attachEyesAfterMovement(TickEvent.WorldTickEvent event){
        if(event.phase!=TickEvent.Phase.END || event.world.isRemote || HELD.isEmpty())return;
        // Player updates can precede this arena boss. Apply the anchor only after both have moved.
        for(Session s:new ArrayList<>(HELD.values()))if(s.slot!=0 && s.player.world==event.world){
            if(valid(s))follow(s);else release(s,false);
        }
    }

    static void follow(Session s){
        EntityPlayerMP p=s.player;
        Vec3d goal=position(s);
        if(!clearPin(p,s.lastPin,goal)){release(s,false);return;}
        s.lastPin=goal;
        long now=p.world.getTotalWorldTime();
        boolean correction=now-s.lastCorrection>=4;
        if(p.getDistanceSq(goal.x,goal.y,goal.z)>.0005){
            place(p,goal,correction);
            if(correction)s.lastCorrection=now;
        }
        stop(p);
    }

    static void slam(EntityPlayerMP p,EntityRailAsp boss,int side){
        // One attributable hit. Bypass the shield and vanilla armour/difficulty multipliers,
        // with no second damage packet for colliding with the wall.
        DamageSource attack=new EntityDamageSource("necrocraft.asp_slam",boss){
            @Override public boolean isDifficultyScaled(){return false;}
        }.setDamageBypassesArmor().setDamageIsAbsolute();
        int before=p.hurtResistantTime;
        p.hurtResistantTime=0;
        boolean hit=p.attackEntityFrom(attack,4F);
        p.hurtResistantTime=Math.max(before,p.hurtResistantTime);
        if(!hit || !p.isEntityAlive())return;
        long now=p.world.getTotalWorldTime();
        Shove shove=new Shove(now+17,RailAspStation.centre(boss.posX)+side*19.1,side);
        SHOVED.put(p,shove);
        GRACE.put(p,Math.max(GRACE.getOrDefault(p,Long.MIN_VALUE),now+28));
        p.motionY=Math.max(0,Math.min(.13,p.motionY));
        advanceShove(p,shove);
    }

    private static void advanceShove(EntityPlayerMP p,Shove shove){
        if(!p.isEntityAlive() || p.world.getTotalWorldTime()>=shove.until){
            SHOVED.remove(p);return;
        }
        double limit=Math.min(1.34,Math.max(0,(shove.edge-p.posX)*shove.side));
        double safe=0;
        for(double dist=.125;dist<=limit+.001;dist+=.125){
            if(!safe(p,p.getPositionVector().addVector(dist*shove.side,0,0)))break;
            safe=dist;
        }
        if(safe<.125){
            SHOVED.remove(p);
            p.motionX=0;p.motionZ=0;
        }else {
            p.motionX=safe*shove.side;p.motionZ=0;
        }
        p.fallDistance=0;
        if(connected(p))p.connection.sendPacket(new SPacketEntityVelocity(p));
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void protectWallImpact(LivingAttackEvent e){
        if(!SHOVED.containsKey(e.getEntityLiving()))return;
        DamageSource source=e.getSource();
        if(source==DamageSource.IN_WALL || source==DamageSource.FLY_INTO_WALL)e.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(AttackEntityEvent event){
        if(!(event.getEntityPlayer() instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)event.getEntityPlayer();
        if(HELD.containsKey(p)){event.setCanceled(true);return;}
        if(event.getTarget() instanceof EntityRailAsp && ((EntityRailAsp)event.getTarget()).fight.eyeStrike(p,0))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent event){
        if(event.getEntityPlayer() instanceof EntityPlayerMP && HELD.containsKey(event.getEntityPlayer()) && event.isCancelable())
            event.setCanceled(true);
    }
    @SubscribeEvent public static void jump(LivingEvent.LivingJumpEvent event){
        if(HELD.containsKey(event.getEntityLiving()))event.getEntityLiving().motionY=0;
    }
    @SubscribeEvent public static void fall(LivingFallEvent event){
        if(!(event.getEntityLiving() instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)event.getEntityLiving();
        if(HELD.containsKey(p) || GRACE.getOrDefault(p,Long.MIN_VALUE)>=p.world.getTotalWorldTime())event.setDistance(0);
    }
    @SubscribeEvent public static void death(LivingDeathEvent event){forget(event.getEntityLiving());}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        Session s=HELD.get(event.player);
        if(s!=null && s.slot!=0 && s.player.world==s.boss.world && safe(s.player,s.initial))place(s.player,s.initial,false);
        forget(event.player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){forget(event.player);}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if(!(event.player instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)event.player;
        if(!p.getEntityData().hasKey(RETURN,10))return;
        NBTTagCompound back=p.getEntityData().getCompoundTag(RETURN);
        p.getEntityData().removeTag(RETURN);
        Vec3d old=new Vec3d(back.getDouble("X"),back.getDouble("Y"),back.getDouble("Z"));
        if(p.dimension==GateSystem.ID && p.dimension==back.getInteger("Dim")
                && GateRules.instanceAt(p.posX)==back.getInteger("Gate")
                && safe(p,old)){
            place(p,old,true);stop(p);
        }
    }
    private static void forget(Object e){
        Session s=HELD.get(e);
        if(s!=null)release(s,false);
        GRACE.remove(e);RESCUE.remove(e);SHOVED.remove(e);
    }
    static void clearServer(MinecraftServer server){
        for(Session s:new ArrayList<>(HELD.values()))if(s.player.getServer()==server){
            if(s.slot!=0 && s.player.world==s.boss.world && safe(s.player,s.initial))place(s.player,s.initial,true);
            release(s,false);
        }
    }
}
