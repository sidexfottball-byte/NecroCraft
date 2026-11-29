package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntitySpider;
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
import net.minecraftforge.event.entity.living.LivingAttackEvent;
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

    private static final int SYNC_INTERVAL = 4;
    private static long nextGripId;
    private static final Map<EntityPlayerMP, Grip> HELD = new WeakHashMap<>();
    private static final Map<EntityPlayerMP, Flight> THROWN = new WeakHashMap<>();
    private static final Map<EntityPlayerMP, Long> GRACE = new WeakHashMap<>();

    private QueenGrapple() {}

    static int durationTicks() {
        return CONFIG.grabQteTicks;
    }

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

    static boolean grabbable(EntityLiving spider, EntityPlayerMP player) {
        return valid(spider,player) && available(player)
                && GRACE.getOrDefault(player,0L)<=spider.world.getTotalWorldTime();
    }

    static boolean catchPlayer(EntitySpiderQueen queen, EntityPlayerMP player) {
        if (!grabbable(queen,player)) return false;
        Vec3d start = player.getPositionVector();
        Vec3d forward = heading(queen);
        double mouthOffset = queen.width * .46;
        Vec3d lift = new Vec3d(queen.posX + forward.x * mouthOffset - start.x, 2,
                queen.posZ + forward.z * mouthOffset - start.z);
        return startGrip(queen,player,start,lift,durationTicks());
    }

    static boolean catchSpider(EntitySpider spider, EntityPlayerMP player, Vec3d mouth) {
        if (!grabbable(spider,player)) return false;
        Vec3d start=player.getPositionVector();
        return startGrip(spider,player,start,mouth.subtract(start),80);
    }

    private static boolean startGrip(EntityLiving spider, EntityPlayerMP player, Vec3d start, Vec3d lift, int duration) {
        // The entire standing player's swept box must fit, not just the eye or destination.
        if (player.world.collidesWithAnyBlock(player.getEntityBoundingBox().expand(lift.x, lift.y, lift.z))) return false;
        player.resetActiveHand();
        long now = player.world.getTotalWorldTime();
        Grip grip = new Grip(++nextGripId, spider, start, lift, now, duration);
        HELD.put(player, grip);
        stop(player);
        grip.sync(player, now);
        spider.playSound(SoundEvents.ENTITY_SPIDER_HURT, 1.4F, .58F);
        return true;
    }

    static boolean valid(EntityLiving queen, @Nullable EntityPlayerMP player) {
        return player != null && player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                && player.world == queen.world && player.getServer().getPlayerList().getPlayerByUUID(player.getUniqueID()) == player;
    }

    static boolean pin(EntityLiving queen, EntityPlayerMP player, int elapsed) {
        Grip grip = HELD.get(player);
        if (grip == null || grip.queen != queen || player.isRiding() || player.isBeingRidden()) return false;
        double t = MathHelper.clamp(elapsed / (double) QueenPose.GRAB_LIFT_TICKS, 0, 1);
        double progress = t * t * (3 - 2 * t);
        double x = grip.start.x + grip.lift.x * progress;
        double y = grip.start.y + grip.lift.y * progress;
        double z = grip.start.z + grip.lift.z * progress;
        double dx = x - grip.x, dy = y - grip.y, dz = z - grip.z;
        AxisAlignedBB previous = player.getEntityBoundingBox()
                .offset(grip.x - player.posX, grip.y - player.posY, grip.z - player.posZ);
        if (player.world.collidesWithAnyBlock(previous.expand(dx, dy, dz))) return false;
        grip.x = x;
        grip.y = y;
        grip.z = z;
        if (player.getDistanceSq(x, y, z) > .0004) {
            player.connection.setPlayerLocation(x, y, z, player.rotationYaw, player.rotationPitch);
        }
        stop(player);
        return true;
    }

    static boolean escaped(EntityPlayerMP player) {
        Grip grip = HELD.get(player);
        return grip != null && grip.meter.complete();
    }

    static void click(EntityPlayerMP player, long gripId) {
        Grip grip = HELD.get(player);
        if (grip == null || grip.id != gripId || !valid(grip.queen, player)
                || !grip.queen.isEntityAlive() || player.isRiding() || player.isBeingRidden()
                || grip.queen.world.getEntityByID(grip.queen.getEntityId()) != grip.queen) return;
        long now = player.world.getTotalWorldTime();
        if (grip.meter.click(now)) grip.sync(player, now);
    }

    private static void stop(EntityPlayerMP player) {
        player.motionX = player.motionY = player.motionZ = 0;
        player.setSneaking(false);
        player.fallDistance = 0;
    }

    static void release(EntityLiving queen, @Nullable EntityPlayerMP player) {
        if (player == null) return;
        Grip grip = HELD.get(player);
        if (grip != null && grip.queen == queen) {
            HELD.remove(player);
            if (player.world==queen.world) GRACE.put(player,player.world.getTotalWorldTime()+40);
            if (player.connection != null) BestiaryProgressNetwork.sendQueenGrip(player, grip.id, 0, -1, false);
        }
    }

    static void clearFlights(EntitySpiderQueen queen) {
        THROWN.values().removeIf(flight -> flight.queen == queen);
    }

    static void escape(EntitySpiderQueen queen, EntityPlayerMP player) {
        queen.ritualEscape(player);
        release(queen, player);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.grab.escape"), true);
    }

    static void crush(EntitySpiderQueen queen, EntityPlayerMP player) {
        hurt(player, DamageSource.causeMobDamage(queen).setDamageBypassesArmor(), CONFIG.grabCrushDamage);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.grab.crushed"), true);
        queen.playSound(SoundEvents.BLOCK_ANVIL_LAND, .72F, .67F);
    }

    static void launch(EntitySpiderQueen queen, EntityPlayerMP player) {
        release(queen, player);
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

    private static void hurt(EntityPlayerMP player, DamageSource source, double damage) {
        if (damage <= 0) return;
        // The wall impact is a distinct hit and can follow the crush within vanilla's hit cooldown.
        int previous = player.hurtResistantTime;
        player.hurtResistantTime = 0;
        player.attackEntityFrom(source, (float) damage);
        player.hurtResistantTime = Math.max(previous, player.hurtResistantTime);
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
            EntityLiving queen = grip.queen;
            if (!valid(queen, player) || !queen.isEntityAlive() || queen.world.getEntityByID(queen.getEntityId()) != queen) {
                release(queen, player);
            } else {
                long now = player.world.getTotalWorldTime();
                stop(player);
                grip.meter.advance(now);
                if (now >= grip.meter.deadline ? grip.lastSync < grip.meter.deadline : now - grip.lastSync >= SYNC_INTERVAL) {
                    grip.sync(player, now);
                }
                if (!(queen instanceof EntitySpiderQueen)) tickSmallGrip(grip,player,now);
            }
        }
        Flight flight = THROWN.get(player);
        if (flight == null) return;
        if (!valid(flight.queen, player) || !flight.queen.canFightAt(player)) {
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
                hurt(player, new EntityDamageSource("necrocraft.queen_wall", flight.queen).setDamageBypassesArmor(),
                        CONFIG.grabWallDamage);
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
        if (event.getEntityLiving() instanceof EntityPlayerMP
                && (HELD.containsKey(event.getEntityLiving()) || THROWN.containsKey(event.getEntityLiving()))) {
            event.setDistance(0);
        }
    }

    @SubscribeEvent
    public static void jump(LivingJumpEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP && HELD.containsKey(event.getEntityLiving())) {
            event.getEntityLiving().motionY = 0;
        }
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent event) {
        if (event.getEntityPlayer() instanceof EntityPlayerMP && HELD.containsKey(event.getEntityPlayer())
                && event.isCancelable()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        if (event.getEntityPlayer() instanceof EntityPlayerMP && HELD.containsKey(event.getEntityPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void suppressRepeatedSpiderBite(LivingAttackEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP)) return;
        Grip grip=HELD.get(event.getEntityLiving());
        if (grip!=null && !(grip.queen instanceof EntitySpiderQueen)
                && "mob".equals(event.getSource().damageType) && event.getSource().getTrueSource()==grip.queen) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        HELD.remove(event.player);
        THROWN.remove(event.player);
        GRACE.remove(event.player);
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        Grip grip = HELD.get(player);
        if (grip != null) release(grip.queen, player);
        THROWN.remove(player);
        GRACE.remove(player);
    }

    private static void tickSmallGrip(Grip grip, EntityPlayerMP player, long now) {
        EntityLiving spider=grip.queen;
        if (Servants.ownerOf(spider)!=null || spider.getDistanceSq(grip.x,grip.y,grip.z)>9
                || !pin(spider,player,(int)(now-grip.started))) {release(spider,player);return;}
        spider.getNavigator().clearPath();
        spider.motionX=spider.motionZ=0;
        if (!grip.meter.complete() && now<grip.meter.deadline) return;
        boolean escaped=grip.meter.complete();
        release(spider,player);
        if (!escaped) hurt(player,DamageSource.causeMobDamage(spider),4);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.spider.grab."+(escaped?"escape":"bite")),true);
    }

    private static final class Grip {
        final long id,started;
        final EntityLiving queen;
        final Vec3d start, lift;
        final GripResistance meter;
        long lastSync;
        double x, y, z;

        Grip(long id, EntityLiving queen, Vec3d start, Vec3d lift, long now, int duration) {
            this.id = id;
            this.started = now;
            this.queen = queen;
            this.start = start;
            this.lift = lift;
            meter = new GripResistance(now,duration,CONFIG.grabClickGain,CONFIG.grabDecayPerSecond);
            x = start.x;
            y = start.y;
            z = start.z;
        }

        void sync(EntityPlayerMP player, long now) {
            lastSync = now;
            BestiaryProgressNetwork.sendQueenGrip(player, id, meter.displayed(), (int)Math.max(0,meter.deadline-now),meter.steady(now));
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
