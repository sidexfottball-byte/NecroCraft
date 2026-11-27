package studio.osx2.necrocraft;

import net.minecraft.entity.MoverType;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WallClimbSkill implements SpiderSkill {
    private static final Map<EntitySpider, Ride> RIDES = new WeakHashMap<>();

    @Override
    public int slot() { return 0; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySpider spider, int rank) {
        if (!spider.isEntityAlive() || spider.isBeingRidden() || !owner.startRiding(spider)) return false;
        NecroCraftConfig.SpiderSkills config = SpiderSkills.CONFIG;
        spider.getNavigator().clearPath();
        spider.setAttackTarget(null);
        Ride previous = RIDES.get(spider);
        if (ParrotSkills.isCopy() && owner.isRiding()) return false;
        Ride ride = new Ride(atRank(config.climbFirstHeight, config.climbLastHeight, rank));
        if (previous != null && !spider.onGround) ride.climbed = previous.climbed;
        RIDES.put(spider, ride);
        return true;
    }

    @SubscribeEvent
    public static void mount(PlayerInteractEvent.EntityInteract event) {
        ServantType type = ServantType.of(event.getTarget());
        if (event.getHand() != EnumHand.MAIN_HAND || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || (type != ServantType.SPIDER && type != ServantType.SPIDER_QUEEN)) return;
        EntityPlayerMP owner = (EntityPlayerMP) event.getEntityPlayer();
        if (!owner.isEntityAlive() || owner.isSpectator() || owner.isSneaking()
                || !owner.getUniqueID().equals(Servants.ownerOf(event.getTarget()))) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (type == ServantType.SPIDER_QUEEN) new WallClimbSkill().activate(owner, (EntitySpider) event.getTarget(), 1);
        else SpiderSkills.use(owner, (EntitySpider) event.getTarget(), 0);
    }

    @SubscribeEvent
    public static void ride(LivingUpdateEvent event) {
        if (event.getEntity().world.isRemote || !(event.getEntityLiving() instanceof EntitySpider)) return;
        EntitySpider spider = (EntitySpider) event.getEntityLiving();
        Ride ride = RIDES.get(spider);
        if (ride == null) return;
        if (spider.getPassengers().isEmpty() || !(spider.getPassengers().get(0) instanceof EntityPlayerMP)) {
            if (spider.onGround) RIDES.remove(spider);
            return;
        }
        EntityPlayerMP owner = (EntityPlayerMP) spider.getPassengers().get(0);
        NecroCraftConfig.SpiderSkills config = SpiderSkills.CONFIG;
        if (spider.onGround) ride.climbed = 0;
        spider.getNavigator().clearPath();
        spider.rotationYaw = owner.rotationYaw;
        spider.renderYawOffset = owner.rotationYaw;
        spider.rotationYawHead = owner.rotationYaw;
        Vec3d look = owner.getLook(1);
        Vec3d forward = new Vec3d(look.x, 0, look.z).normalize();
        Vec3d sideways = new Vec3d(forward.z, 0, -forward.x);
        Vec3d direction = forward.scale(owner.moveForward).add(sideways.scale(owner.moveStrafing));
        spider.motionX = spider.motionZ = 0;
        if (direction.lengthSquared() < .001) return;
        Vec3d movement = direction.normalize().scale(config.rideSpeed * Math.min(1, direction.lengthVector()));
        spider.move(MoverType.SELF, movement.x, 0, movement.z);
        if (spider.collidedHorizontally && owner.moveForward > 0 && ride.climbed < ride.height) {
            double oldY = spider.posY;
            double ascent = Math.min(config.climbSpeed, ride.height - ride.climbed);
            spider.move(MoverType.SELF, 0, ascent, 0);
            ride.climbed += Math.max(0, spider.posY - oldY);
            spider.motionY = 0;
            spider.fallDistance = 0;
            owner.fallDistance = 0;
        } else if (spider.collidedHorizontally) {
            spider.collidedHorizontally = false;
            spider.setBesideClimbableBlock(false);
        }
    }

    private static final class Ride {
        final double height;
        double climbed;

        Ride(double height) { this.height = height; }
    }
}
