package studio.osx2.necrocraft;

import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Ordinary and cave spiders each have their own wind-up and cooldown. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class SpiderGrapples {
    private static final int WINDUP=12, RETRY=40, COOLDOWN=240;
    private static final double RANGE=2.6;
    private static final Map<EntitySpider, Attack> ATTACKS=new WeakHashMap<>();

    private SpiderGrapples() {}

    @SubscribeEvent
    public static void tick(LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntitySpider) || event.getEntityLiving() instanceof EntitySpiderQueen
                || event.getEntityLiving() instanceof EntityIncubatorSpider) return;
        EntitySpider spider=(EntitySpider)event.getEntityLiving();
        if (spider.world.isRemote || !spider.isEntityAlive() || Servants.ownerOf(spider)!=null
                || spider.getEntityData().getBoolean(PlagueArena.WALL_BROOD)) return;
        long now=spider.world.getTotalWorldTime();
        Attack attack=ATTACKS.get(spider);
        if (attack!=null && now<attack.ready) return;
        if (attack!=null && attack.target!=null) {
            EntityPlayerMP target=spider.getServer().getPlayerList().getPlayerByUUID(attack.target);
            if (!inReach(spider,target)) {attack.target=null;attack.ready=now+RETRY;return;}
            pause(spider,target);
            if (now<attack.windup) return;
            attack.target=null;
            attack.ready=now+(grab(spider,target)?COOLDOWN:RETRY);
            return;
        }
        // Do not turn neutral daylight spiders into aggressors. Once hostile, pick a free player.
        if (!(spider.getAttackTarget() instanceof EntityPlayerMP)) return;
        EntityPlayerMP preferred=(EntityPlayerMP)spider.getAttackTarget();
        EntityPlayerMP target=inReach(spider,preferred)?preferred:spider.world.getEntitiesWithinAABB(
                EntityPlayerMP.class,spider.getEntityBoundingBox().grow(RANGE),p -> inReach(spider,p))
                .stream().min(Comparator.comparingDouble(spider::getDistanceSq)).orElse(null);
        if (target==null) return;
        if (attack==null) {attack=new Attack();ATTACKS.put(spider,attack);}
        attack.target=target.getUniqueID();attack.windup=now+WINDUP;
        pause(spider,target);
        spider.playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,1,.65F);
    }

    private static boolean inReach(EntitySpider spider,EntityPlayerMP target) {
        return QueenGrapple.grabbable(spider,target) && spider.onGround && !spider.isOnLadder()
                && spider.getDistanceSq(target)<=RANGE*RANGE && Math.abs(spider.posY-target.posY)<.85
                && spider.canEntityBeSeen(target);
    }

    private static void pause(EntitySpider spider,EntityPlayerMP target) {
        spider.getNavigator().clearPath();
        spider.getLookHelper().setLookPositionWithEntity(target,35,25);
        spider.motionX*=.25;spider.motionZ*=.25;
    }

    private static boolean grab(EntitySpider spider,EntityPlayerMP target) {
        Vec3d origin=spider.getPositionVector();
        Vec3d facing=new Vec3d(target.posX-spider.posX,0,target.posZ-spider.posZ).normalize();
        if (facing.lengthSquared()<.5) facing=Vec3d.fromPitchYaw(0,spider.renderYawOffset);
        float yaw=(float)(Math.atan2(-facing.x,facing.z)*180/Math.PI);
        spider.rotationYaw=spider.rotationYawHead=spider.renderYawOffset=yaw;
        Vec3d mouth=origin.add(facing.scale(spider.width*.62)).addVector(0,spider.height*.40,0);
        return QueenGrapple.catchSpider(spider,target,mouth);
    }

    private static final class Attack {
        UUID target;
        long windup,ready;
    }
}
