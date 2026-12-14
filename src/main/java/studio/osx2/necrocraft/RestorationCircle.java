package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** First player ritual. Placement, mana cost and healing are decided on the server. */
public final class RestorationCircle {
    public static final ResourceLocation CHALLENGE_MOB = new ResourceLocation("minecraft", "zombie");
    public static final int REQUIRED_KILLS = 5, COST = 12, SECONDS = 8, COOLDOWN_SECONDS = 30;
    static final int DURATION = SECONDS * 20, PULSE = 20;
    private static final float HEAL_PER_PULSE = 1F;
    static final double RADIUS = 2.5;
    private final WorldServer world;
    private final Vec3d center;
    private int age;

    private RestorationCircle(WorldServer world, Vec3d center) {
        this.world = world;
        this.center = center;
    }

    static void cast(EntityPlayerMP player) {
        if (!player.isEntityAlive() || player.isSpectator() || player.getLowestRidingEntity() != player) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        long now = player.getServerWorld().getMinecraftServer().getWorld(0).getTotalWorldTime();
        if (now < progress.circleReadyAt || progress.mana() < COST) return;
        WorldServer world = player.getServerWorld();
        Vec3d feet = new Vec3d(player.posX, player.posY + .08, player.posZ);
        RayTraceResult floor = world.rayTraceBlocks(feet, feet.subtract(0, .5, 0), false, true, false);
        if (!player.onGround || floor == null || floor.sideHit != EnumFacing.UP || player.isInWater()) {
            return;
        }
        Vec3d center = new Vec3d(feet.x, floor.hitVec.y + .07, feet.z);
        progress.changeMana(-COST);
        progress.circleReadyAt = now + COOLDOWN_SECONDS * 20L;
        progress.circle = new RestorationCircle(world, center);
        BestiaryProgressNetwork.rune(world,PersonalSkill.CIRCLE,center,-1,DURATION,(float)RADIUS,0);
        RitualSounds.play(world, center, PersonalSkill.CIRCLE);
        BestiaryProgressNetwork.sendProgress(player);
    }

    static void tick(EntityPlayerMP player, BestiaryProgress progress) {
        RestorationCircle circle = progress.circle;
        if (circle == null) return;
        if (player.world != circle.world || !player.isEntityAlive() || player.isSpectator()) {
            progress.circle = null;
            return;
        }
        ++circle.age;
        boolean inside = inside(player.posX - circle.center.x, player.posY - circle.center.y, player.posZ - circle.center.z);
        if (circle.age % PULSE == 0 && inside && player.getHealth() < player.getMaxHealth())
            player.heal(HEAL_PER_PULSE);
        if (circle.age >= DURATION) progress.circle = null;
    }

    static boolean inside(double x, double y, double z) {
        return Math.abs(y) <= .75 && x * x + z * z <= RADIUS * RADIUS;
    }
}
