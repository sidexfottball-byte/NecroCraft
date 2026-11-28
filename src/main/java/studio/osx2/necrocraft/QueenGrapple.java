package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class QueenGrapple {
    private static final NecroCraftConfig.SpiderQueen CONFIG = NecroCraftConfig.SPIDER_QUEEN;
    private static final Map<EntityPlayerMP, Grip> HELD = new WeakHashMap<>();
    private static final Map<EntityPlayerMP, Flight> THROWN = new WeakHashMap<>();

    private QueenGrapple() {}

    static boolean available(EntityPlayerMP player) {
        return !player.isBeingRidden() && !player.isRiding() && !HELD.containsKey(player) && !THROWN.containsKey(player);
    }

    static boolean inReach(EntitySpiderQueen queen, EntityPlayerMP player) {
        double dx = player.posX - queen.posX;
        double dz = player.posZ - queen.posZ;
        Vec3d forward = heading(queen);
        double longitudinal = dx * forward.x + dz * forward.z;
        return longitudinal >= .7 && longitudinal <= queen.width * .66
                && Math.abs(dx * forward.z - dz * forward.x) <= .95
                && Math.abs(player.posY - queen.posY) <= 1.1;
    }

    static boolean catchPlayer(EntitySpiderQueen queen, EntityPlayerMP player) {
        Vec3d start = player.getPositionVector();
        Vec3d forward = heading(queen);
        double mouthOffset = queen.width * .46;
        Vec3d lift = new Vec3d(queen.posX + forward.x * mouthOffset - start.x, 2,
                queen.posZ + forward.z * mouthOffset - start.z);
        // The entire standing player's swept box must fit, not just the eye or destination.
        if (player.world.collidesWithAnyBlock(player.getEntityBoundingBox().expand(lift.x, lift.y, lift.z))) return false;
        player.resetActiveHand();
        Grip grip = new Grip(queen, start, lift, player.isSneaking(), CONFIG.grabSneakPresses);
        HELD.put(player, grip);
        stop(player);
        BestiaryProgressNetwork.sendQueenGrip(player, grip.remaining);
        queen.playSound(SoundEvents.ENTITY_SPIDER_HURT, 1.4F, .58F);
        return true;
    }

    static boolean valid(EntitySpiderQueen queen, @Nullable EntityPlayerMP player) {
        return player != null && player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                && player.world == queen.world && player.getServer().getPlayerList().getPlayerByUUID(player.getUniqueID()) == player;
    }

    static boolean pin(EntitySpiderQueen queen, EntityPlayerMP player, int elapsed) {
        Grip grip = HELD.get(player);
        if (grip == null || grip.queen != queen || player.isRiding() || player.isBeingRidden()) return false;
        double t = MathHelper.clamp(elapsed / (double) QueenPose.GRAB_LIFT_TICKS, 0, 1);
        double progress = t * t * (3 - 2 * t);
        double x = grip.start.x + grip.lift.x * progress;
        double y = grip.start.y + grip.lift.y * progress;
        double z = grip.start.z + grip.lift.z * progress;
        double dx = x - player.posX, dy = y - player.posY, dz = z - player.posZ;
        double correction = dx * dx + dy * dy + dz * dz;
        if (correction > 2 || player.world.collidesWithAnyBlock(player.getEntityBoundingBox().expand(dx, dy, dz))) return false;
        if (correction > .0004) {
            player.connection.setPlayerLocation(x, y, z, player.rotationYaw, player.rotationPitch);
        }
        stop(player);
        return true;
    }

    static boolean escaped(EntityPlayerMP player) {
        Grip grip = HELD.get(player);
        return grip != null && grip.remaining == 0;
    }

    private static void stop(EntityPlayerMP player) {
        player.motionX = player.motionY = player.motionZ = 0;
        player.fallDistance = 0;
    }

    static void release(EntitySpiderQueen queen, @Nullable EntityPlayerMP player) {
        if (player == null) return;
        Grip grip = HELD.get(player);
        if (grip != null && grip.queen == queen) {
            HELD.remove(player);
            if (grip.remaining != 0 && player.connection != null) BestiaryProgressNetwork.sendQueenGrip(player, 0);
        }
    }

    static void launch(EntitySpiderQueen queen, EntityPlayerMP player) {
        release(queen, player);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.grab.escape"), true);
        Vec3d heading = towardWall(queen, player);
        long now = player.world.getTotalWorldTime();
        THROWN.put(player, new Flight(queen, heading, now, now + CONFIG.grabFlightTicks));
        double speed = CONFIG.grabThrowSpeed == 1.65 ? 2.35 : CONFIG.grabThrowSpeed;
        player.motionX = heading.x * speed;
        player.motionY = .75;
        player.motionZ = heading.z * speed;
        player.connection.sendPacket(new SPacketEntityVelocity(player));
        queen.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.35F, .59F);
    }

    static void crush(EntitySpiderQueen queen, EntityPlayerMP player) {
        release(queen, player);
        player.attackEntityFrom(DamageSource.causeMobDamage(queen).setDamageBypassesArmor(), (float) CONFIG.grabCrushDamage);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.grab.crushed"), true);
        queen.playSound(SoundEvents.BLOCK_ANVIL_LAND, .72F, .67F);
    }

    private static Vec3d heading(EntitySpiderQueen queen) {
        return Vec3d.fromPitchYaw(0, queen.renderYawOffset);
    }

    private static Vec3d towardWall(EntitySpiderQueen queen, EntityPlayerMP player) {
        Vec3d selected = heading(queen);
        Vec3d start = player.getPositionVector().addVector(0, 1.2, 0);
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 12; i++) {
            Vec3d direction = Vec3d.fromPitchYaw(0, queen.renderYawOffset + i * 30);
            RayTraceResult wall = player.world.rayTraceBlocks(start, start.add(direction.scale(30)), false, true, false);
            if (wall == null || wall.typeOfHit != RayTraceResult.Type.BLOCK || !wall.sideHit.getAxis().isHorizontal()) continue;
            double distance = start.squareDistanceTo(wall.hitVec);
            if (distance >= 2 && distance < best) {
                best = distance;
                selected = direction;
            }
        }
        return selected;
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        Grip grip = HELD.get(player);
        if (grip != null) {
            EntitySpiderQueen queen = grip.queen;
            if (!valid(queen, player) || !queen.isEntityAlive() || queen.world.getEntityByID(queen.getEntityId()) != queen) {
                release(queen, player);
            } else {
                // Sample the state already accepted by vanilla's server entity-action handler.
                boolean sneaking = player.isSneaking();
                if (sneaking && !grip.wasSneaking && grip.remaining > 0) {
                    BestiaryProgressNetwork.sendQueenGrip(player, --grip.remaining);
                }
                grip.wasSneaking = sneaking;
            }
        }
        Flight flight = THROWN.get(player);
        if (flight == null) return;
        if (!valid(flight.queen, player)) {
            THROWN.remove(player);
            return;
        }

        long now = player.world.getTotalWorldTime();
        player.fallDistance = 0;
        if (!flight.impacted && now > flight.started && now < flight.until) {
            AxisAlignedBB front = player.getEntityBoundingBox().expand(flight.direction.x * .45, 0, flight.direction.z * .45);
            if (player.collidedHorizontally || player.world.collidesWithAnyBlock(front)) {
                flight.impacted = true;
                player.motionX = player.motionZ = 0;
                player.attackEntityFrom(new EntityDamageSource("necrocraft.queen_wall", flight.queen).setDamageBypassesArmor(),
                        (float) CONFIG.grabWallDamage);
                player.connection.sendPacket(new SPacketEntityVelocity(player));
                WorldServer world = player.getServerWorld();
                world.spawnParticle(EnumParticleTypes.CLOUD, player.posX, player.posY + .65, player.posZ,
                        12, .30, .36, .30, .04);
                player.playSound(SoundEvents.BLOCK_STONE_HIT, 1.0F, .62F);
            }
        }
        if (((flight.impacted || now >= flight.until) && player.onGround) || now >= flight.until + 40) {
            THROWN.remove(player);
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP && THROWN.containsKey(event.getEntityLiving())) {
            event.setDistance(0);
        }
    }

    @SubscribeEvent
    public static void jump(LivingJumpEvent event) {
        if (HELD.containsKey(event.getEntityLiving())) event.getEntityLiving().motionY = 0;
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent event) {
        if (HELD.containsKey(event.getEntityPlayer()) && event.isCancelable()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        if (HELD.containsKey(event.getEntityPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        HELD.remove(event.player);
        THROWN.remove(event.player);
    }

    private static final class Grip {
        final EntitySpiderQueen queen;
        final Vec3d start, lift;
        int remaining;
        boolean wasSneaking;

        Grip(EntitySpiderQueen queen, Vec3d start, Vec3d lift, boolean sneaking, int remaining) {
            this.queen = queen;
            this.start = start;
            this.lift = lift;
            this.remaining = remaining;
            wasSneaking = sneaking;
        }
    }

    private static final class Flight {
        final EntitySpiderQueen queen;
        final Vec3d direction;
        final long started, until;
        boolean impacted;

        Flight(EntitySpiderQueen queen, Vec3d direction, long started, long until) {
            this.queen = queen;
            this.direction = direction;
            this.started = started;
            this.until = until;
        }
    }
}
