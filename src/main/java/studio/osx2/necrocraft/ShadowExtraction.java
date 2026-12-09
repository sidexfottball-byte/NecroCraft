package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/**
 * Shadow extraction: the way a creature joins the army. Every kill that can yield a shadow leaves its corpse lying for
 * a minute, each with its own three tries, so that after a fight with several creatures the player chooses by looking.
 * Holding the boost key on a corpse spends mana for one try: success opens the creature for good, the third failure
 * lets the shadow dissolve. Creatures that are already known are not offered again. Queens use their own chance.
 */
public final class ShadowExtraction {
    public static final int WINDOW = 1200, MOST = 8;
    private static final double REACH_SQ = 16 * 16;
    private static final Map<UUID, List<Offer>> OFFERS = new HashMap<>();
    private static int nextId;

    private static final class Offer {
        final int id = ++nextId;
        final ResourceLocation mob;
        final ServantType type;
        @Nullable final EntityLivingBase victim;
        final QueenVariant queen;
        final double x, y, z;
        final int dimension;
        final long until;
        int tries = NamedShadows.ATTEMPTS;
        /** A body lies there although there is no creature to copy: the master of a gate. */
        boolean body;

        Offer(ResourceLocation mob, ServantType type, @Nullable EntityLivingBase victim, QueenVariant queen, double x, double y, double z,
              int dimension, long until) {
            this.mob = mob; this.type = type; this.victim = victim; this.queen = queen;
            this.x = x; this.y = y; this.z = z; this.dimension = dimension; this.until = until;
        }
    }

    private ShadowExtraction() {}

    static void forget(UUID player) { OFFERS.remove(player); }

    /**
     * How well the player is looking at the corpse lying at x, y, z: above zero when it is the one meant. Both sides use
     * this, so the shadow that lights up on the screen is the one the server takes.
     */
    public static double aim(Vec3d eyes, Vec3d look, double x, double y, double z) {
        Vec3d to = new Vec3d(x - eyes.x, y + .6 - eyes.y, z - eyes.z);
        double far = to.lengthVector();
        if (far < .01) return 1;
        double facing = to.scale(1 / far).dotProduct(look);
        // Straight at it, or standing over it.
        if (facing > .94 || to.x * to.x + to.z * to.z < 2.25 && look.y < -.5) return facing + 1 / (1 + far);
        return 0;
    }
    static int cost(ServantType type) { return Math.max(10, type.manaCost / 4); }

    /** Percent. */
    static int chance(BestiaryProgress progress, ResourceLocation mob, ServantType type, @Nullable QueenVariant queen) {
        if (queen != null) return progress.queenTameChance(queen);
        int level = SoulProgress.levelAt(progress.playerExperience());
        int bonus = ShadowMonarch.is(progress.system) ? ShadowMonarch.EXTRACTION_BONUS : 0;
        if (type.isNamed()) return Math.min(95, NamedShadows.chance(type) + bonus);
        if (BestiaryKills.requiredKills(mob) == 2) return Math.min(95, MathHelper.clamp(8 + level / 4, 8, 30) + bonus);
        return Math.min(95, MathHelper.clamp(40 + 3 * (level - type.requiredPlayerLevel), 20, 95) + bonus);
    }

    /** A kill of something that is not yet known: the corpse stays and its shadow waits over it. */
    static void offer(EntityPlayerMP player, BestiaryProgress progress, ResourceLocation mob, ServantType type,
                      @Nullable EntityLivingBase victim, @Nullable QueenVariant queen, double x, double y, double z) {
        Offer offer = new Offer(mob, type, victim, queen, x, y, z, player.dimension, player.world.getTotalWorldTime() + WINDOW);
        add(player, offer, victim != null ? victim.rotationYaw : player.rotationYaw + 180F);
        WorldServer world = player.getServerWorld();
        world.spawnParticle(EnumParticleTypes.PORTAL, x, y + .8, z, 60, .5, .8, .5, .6);
        world.playSound(null, x, y, z, SoundEvents.BLOCK_PORTAL_AMBIENT, SoundCategory.PLAYERS, .5F, 1.6F);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.shadow.offer",
                victim != null ? victim.getDisplayName() : new TextComponentTranslation("necrocraft.shadow.queen_name"),
                cost(type), chance(progress, mob, type, queen), offer.tries,
                new net.minecraft.util.text.TextComponentKeybind("key.necrocraft.boost")), true);
    }

    /** The shadow of a gate's master; its silhouette is built from the type, not from a corpse. */
    static void offerNamed(EntityPlayerMP player, BestiaryProgress progress, ServantType type, double x, double y, double z,
                           boolean body, float yaw) {
        List<Offer> waiting = OFFERS.get(player.getUniqueID());
        if (waiting != null) {
            prune(player, waiting);
            for (Offer each : waiting) if (each.type == type) return;
        }
        Offer offer = new Offer(type.id, type, null, null, x, y, z, player.dimension, player.world.getTotalWorldTime() + WINDOW);
        offer.body = body;
        add(player, offer, yaw);
        WorldServer world = player.getServerWorld();
        world.spawnParticle(EnumParticleTypes.PORTAL, x, y + .8, z, 90, .6, 1, .6, .8);
        world.playSound(null, x, y, z, SoundEvents.BLOCK_PORTAL_AMBIENT, SoundCategory.PLAYERS, .8F, .8F);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.named.offer",
                new TextComponentTranslation("necrocraft.bestiary.mob." + type.id.getResourcePath()),
                cost(type), chance(progress, type.id, type, null), offer.tries,
                new net.minecraft.util.text.TextComponentKeybind("key.necrocraft.boost")), true);
    }

    private static void add(EntityPlayerMP player, Offer offer, float yaw) {
        List<Offer> list = OFFERS.computeIfAbsent(player.getUniqueID(), id -> new ArrayList<>());
        prune(player, list);
        // Too many at once: the oldest dissolves.
        while (list.size() >= MOST) send(player, list.remove(0), 2, 0F);
        list.add(offer);
        send(player, offer, 0, yaw);
    }

    private static void send(EntityPlayerMP player, Offer offer, int phase, float yaw) {
        BestiaryProgressNetwork.sendShadow(player, phase, offer.id, offer.tries, offer.victim != null || offer.body, offer.mob.toString(),
                offer.x, offer.y, offer.z, yaw);
    }

    private static void prune(EntityPlayerMP player, List<Offer> list) {
        long now = player.world.getTotalWorldTime();
        list.removeIf(offer -> now > offer.until || player.dimension != offer.dimension);
    }

    /** The boost key: true when it was spent on an extraction. */
    static boolean attempt(EntityPlayerMP player) {
        List<Offer> list = OFFERS.get(player.getUniqueID());
        if (list == null) return false;
        prune(player, list);
        Offer offer = null;
        double best = 0;
        for (Offer each : list) {
            double score = aim(player.getPositionEyes(1F), player.getLookVec(), each.x, each.y, each.z);
            if (score > best) {
                best = score;
                offer = each;
            }
        }
        if (offer == null) return false;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return false;
        if (player.getDistanceSq(offer.x, offer.y, offer.z) > REACH_SQ) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.shadow.far"), true);
            return true;
        }
        int cost = cost(offer.type);
        if (progress.mana() < cost) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.shadow.mana", cost), true);
            return true;
        }
        progress.changeMana(-cost);
        boolean success = player.world.rand.nextInt(100) < chance(progress, offer.mob, offer.type, offer.queen);
        offer.tries--;
        WorldServer world = player.getServerWorld();
        if (success) {
            list.remove(offer);
            send(player, offer, 1, 0F);
            if (offer.queen != null) {
                progress.queenTameAttempt(offer.queen, true);
                progress.putInWheel(offer.type);
            } else {
                boolean known = progress.hasUnlocked(offer.mob);
                progress.extract(offer.mob);
                if (!known && offer.type.isEnabled()) progress.putInWheel(offer.type);
                if (!known && offer.victim != null && !offer.type.legacyAi) progress.captureVariant(offer.type, offer.victim);
                // The other corpses of the same creature have nothing more to give, unless the harvest asks for them.
                if (!SystemQuests.wants(player, SystemQuests.Quest.HARVEST)) {
                    ResourceLocation taken = offer.mob;
                    for (Offer other : new ArrayList<>(list))
                        if (other.mob.equals(taken)) {
                            list.remove(other);
                            send(player, other, 2, 0F);
                        }
                }
            }
            SystemQuests.event(player, SystemQuests.Kind.HARVEST, 1);
            world.spawnParticle(EnumParticleTypes.SPELL_WITCH, offer.x, offer.y + 1, offer.z, 80, .4, .9, .4, .1);
            world.playSound(null, offer.x, offer.y, offer.z, SoundEvents.ENTITY_ENDERMEN_TELEPORT, SoundCategory.PLAYERS, .7F, .6F);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.shadow.success"), true);
            BestiaryProgressNetwork.sendProgress(player, offer.queen != null ? offer.queen.soulId : offer.mob);
        } else {
            boolean last = offer.tries <= 0;
            if (last) {
                list.remove(offer);
                if (offer.queen != null) progress.queenTameAttempt(offer.queen, false);
            }
            send(player, offer, last ? 2 : 3, 0F);
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, offer.x, offer.y + .8, offer.z, last ? 40 : 12, .4, .6, .4, .02);
            world.playSound(null, offer.x, offer.y, offer.z, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.PLAYERS, .8F, last ? .7F : 1.3F);
            player.sendStatusMessage(last ? new TextComponentTranslation("necrocraft.shadow.fail")
                    : new TextComponentTranslation("necrocraft.shadow.again", offer.tries), true);
            BestiaryProgressNetwork.sendProgress(player);
        }
        return true;
    }
}