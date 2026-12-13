package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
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
        // the same answer the menu gives: won by zombies, by the hero's stats or granted before
        if ((PersonalSkills.unlocked(progress) & PersonalSkill.CIRCLE.bit()) == 0) { tell(player, "locked"); return; }
        long now = player.getServerWorld().getMinecraftServer().getWorld(0).getTotalWorldTime();
        if (now < progress.circleReadyAt) {
            tell(player, "cooldown", (progress.circleReadyAt - now + 19) / 20);
            return;
        }
        if (progress.mana() < COST) { tell(player, "low_mana", COST); return; }
        WorldServer world = player.getServerWorld();
        Vec3d feet = new Vec3d(player.posX, player.posY + .08, player.posZ);
        RayTraceResult floor = world.rayTraceBlocks(feet, feet.subtract(0, .5, 0), false, true, false);
        if (!player.onGround || floor == null || floor.sideHit != EnumFacing.UP || player.isInWater()) {
            tell(player, "ground");
            return;
        }
        Vec3d center = new Vec3d(feet.x, floor.hitVec.y + .07, feet.z);
        progress.changeMana(-COST);
        progress.circleReadyAt = now + COOLDOWN_SECONDS * 20L;
        progress.circle = new RestorationCircle(world, center);
        BestiaryProgressNetwork.rune(world,PersonalSkill.CIRCLE,center,-1,DURATION,(float)RADIUS,0);
        progress.circle.draw(true);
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
        if (circle.age % 10 == 0 && player.getDistanceSq(circle.center.x, circle.center.y, circle.center.z) < 36 * 36) {
            if (circle.age < DURATION) circle.draw(inside);
        }
        if (circle.age % PULSE == 0 && inside && player.getHealth() < player.getMaxHealth()) {
            float previous = player.getHealth();
            player.heal(HEAL_PER_PULSE);
            if (player.getHealth() > previous) {
                circle.world.spawnParticle(EnumParticleTypes.HEART, player.posX, player.posY + 1.3, player.posZ,
                        3, .28, .2, .28, 0);
            }
        }
        if (circle.age >= DURATION) progress.circle = null;
    }

    static boolean inside(double x, double y, double z) {
        return Math.abs(y) <= .75 && x * x + z * z <= RADIUS * RADIUS;
    }

    private void draw(boolean charged) {
        double rotation = age * .016;
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12;
            spark(angle, RADIUS, .0, i % 6 == 0, charged);
            if (i % 2 == 0) spark(angle + rotation, RADIUS - .42, .01, true, charged);
            if (i % 6 == 0) spark(angle + rotation, RADIUS - .85, .22, true, charged);
        }
    }

    private void spark(double angle, double radius, double height, boolean rune, boolean charged) {
        double x = center.x + Math.cos(angle) * radius, z = center.z + Math.sin(angle) * radius;
        world.spawnParticle(EnumParticleTypes.REDSTONE, x, center.y + height, z, 0,
                rune ? 1 : .48, charged && rune ? .70 : .24, rune ? .16 : .72, 1);
    }

    private static void tell(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.ritual." + key, args), true);
    }
}
