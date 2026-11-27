package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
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

    static boolean free(EntityPlayerMP player) {
        return !HELD.containsKey(player) && !THROWN.containsKey(player);
    }

    static boolean catchPlayer(EntitySpiderQueen queen, EntityPlayerMP player) {
        if (!free(player) || player.isBeingRidden() || player.isRiding()) return false;
        Vec3d at = queen.getPositionVector().add(heading(queen).scale(queen.width * .42)).addVector(0, .45, 0);
        AxisAlignedBB bounds = player.getEntityBoundingBox().offset(at.x - player.posX, at.y - player.posY, at.z - player.posZ);
        if (!queen.world.getCollisionBoxes(player, bounds).isEmpty()) {
            // A close wall can obstruct the mouth position. Keep the victim in the clear side of the bite.
            at = player.getPositionVector();
        }
        player.resetActiveHand();
        HELD.put(player, new Grip(at, player.isSneaking()));
        pin(player, at);
        BestiaryProgressNetwork.sendQueenGrip(player, CONFIG.grabSneakPresses);
        queen.playSound(SoundEvents.ENTITY_SPIDER_HURT, 1.4F, .58F);
        return true;
    }

    static boolean valid(EntitySpiderQueen queen, @Nullable EntityPlayerMP player) {
        return player != null && player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                && player.world == queen.world && player.getServer().getPlayerList().getPlayerByUUID(player.getUniqueID()) == player;
    }

    static boolean hold(EntitySpiderQueen queen, EntityPlayerMP player) {
        Grip grip = HELD.get(player);
        if (!valid(queen, player) || grip == null) return false;
        pin(player, grip.position);
        boolean sneaking = player.isSneaking();
        if (sneaking && !grip.wasSneaking) {
            grip.presses++;
            BestiaryProgressNetwork.sendQueenGrip(player, Math.max(0, CONFIG.grabSneakPresses - grip.presses));
            if (grip.presses >= CONFIG.grabSneakPresses) {
                release(player);
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.grab.escape"), true);
                return false;
            }
        }
        grip.wasSneaking = sneaking;
        return true;
    }

    private static void pin(EntityPlayerMP player, Vec3d point) {
        if (player.getPositionVector().squareDistanceTo(point) > .0025) {
            player.connection.setPlayerLocation(point.x, point.y, point.z, player.rotationYaw, player.rotationPitch);
        }
        player.motionX = player.motionY = player.motionZ = 0;
        player.fallDistance = 0;
    }

    static void release(@Nullable EntityPlayerMP player) {
        if (player != null && HELD.remove(player) != null && player.connection != null) {
            BestiaryProgressNetwork.sendQueenGrip(player, 0);
        }
    }

    static void launch(EntitySpiderQueen queen, EntityPlayerMP player) {
        release(player);
        if (!valid(queen, player)) return;
        Vec3d heading = towardWall(queen, player);
        long now = player.world.getTotalWorldTime();
        THROWN.put(player, new Flight(queen, heading, now, now + CONFIG.grabFlightTicks));
        player.motionY = .46;
        sendVelocity(player, heading);
        queen.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.35F, .59F);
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

    private static void sendVelocity(EntityPlayerMP player, Vec3d direction) {
        player.motionX = direction.x * CONFIG.grabThrowSpeed;
        player.motionZ = direction.z * CONFIG.grabThrowSpeed;
        player.connection.sendPacket(new SPacketEntityVelocity(player));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        Flight flight = THROWN.get(player);
        if (flight == null) return;
        if (!valid(flight.queen, player)) {
            THROWN.remove(player);
            return;
        }

        long now = player.world.getTotalWorldTime();
        player.fallDistance = 0;
        if (!flight.impacted && now > flight.started && now < flight.until) {
            boolean collision = player.collidedHorizontally;
            Vec3d front = player.getPositionVector().addVector(0, .85, 0);
            RayTraceResult contact = player.world.rayTraceBlocks(front, front.add(flight.direction.scale(.45)), false, true, false);
            if (collision || contact != null && contact.typeOfHit == RayTraceResult.Type.BLOCK) {
                flight.impacted = true;
                player.motionX = player.motionZ = 0;
                player.attackEntityFrom(new EntityDamageSource("necrocraft.queen_wall", flight.queen).setDamageBypassesArmor(),
                        (float) CONFIG.grabWallDamage);
                player.connection.sendPacket(new SPacketEntityVelocity(player));
                WorldServer world = player.getServerWorld();
                world.spawnParticle(EnumParticleTypes.CLOUD, player.posX, player.posY + .65, player.posZ,
                        12, .30, .36, .30, .04);
                player.playSound(SoundEvents.BLOCK_STONE_HIT, 1.0F, .62F);
            } else if (now % 2 == 0) {
                sendVelocity(player, flight.direction);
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
        final Vec3d position;
        int presses;
        boolean wasSneaking;

        Grip(Vec3d position, boolean sneaking) {
            this.position = position;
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
