package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The three active skills of the System, one for each rank, taken from the grey spiders: the lunge of the Hammer, the
 * shell of the Shieldbearer and the grapple of the Hook. They cost mana and have their own cooldowns.
 */
final class RankSkills {
    static final int COUNT = 3;
    static final int[] COST = {8, 14, 12};
    static final int[] COOLDOWN = {120, 500, 240};
    private static final Map<UUID, long[]> READY = new HashMap<>();

    private RankSkills() {}

    static boolean unlocked(int rank, int skill) { return skill >= 0 && skill < COUNT && rank >= skill + 1; }

    private static void tell(EntityPlayerMP player, String key, Object... values) {
        player.sendStatusMessage(new TextComponentTranslation(key, values), true);
    }

    static void cast(EntityPlayerMP player, int skill) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || skill < 0 || skill >= COUNT || !player.isEntityAlive() || player.isSpectator()) return;
        int rank = SystemQuests.rank(progress.system);
        if (!unlocked(rank, skill)) {
            tell(player, "necrocraft.rankskill.locked", new TextComponentTranslation("necrocraft.system.rank." + (skill + 1)));
            return;
        }
        long now = PersonalSkills.clock(player);
        long[] ready = READY.computeIfAbsent(player.getUniqueID(), id -> new long[COUNT]);
        if (now < ready[skill]) {
            tell(player, "necrocraft.rankskill.cooldown", (int) Math.ceil((ready[skill] - now) / 20.0));
            return;
        }
        if (progress.mana() < COST[skill]) {
            tell(player, "necrocraft.rankskill.mana", COST[skill]);
            return;
        }
        boolean used = skill == 0 ? dash(player) : skill == 1 ? ward(player) : hook(player);
        if (!used) return;
        progress.changeMana(-COST[skill]);
        ready[skill] = now + COOLDOWN[skill];
        BestiaryProgressNetwork.sendProgress(player);
    }

    private static boolean dash(EntityPlayerMP player) {
        Vec3d look = player.getLookVec();
        double flat = Math.max(.001, Math.sqrt(look.x * look.x + look.z * look.z));
        player.motionX = look.x / flat * 1.55;
        player.motionZ = look.z / flat * 1.55;
        player.motionY = Math.max(.22, look.y * .5 + .18);
        player.velocityChanged = true;
        player.fallDistance = 0;
        WorldServer world = player.getServerWorld();
        world.playSound(null, player.getPosition(), SoundEvents.ENTITY_BAT_TAKEOFF, SoundCategory.PLAYERS, 1F, .7F);
        world.spawnParticle(EnumParticleTypes.CLOUD, player.posX, player.posY + .2, player.posZ, 12, .3, .1, .3, .05);
        return true;
    }

    private static boolean ward(EntityPlayerMP player) {
        player.addPotionEffect(new PotionEffect(MobEffects.ABSORPTION, 240, 0));
        player.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 80, 0));
        WorldServer world = player.getServerWorld();
        world.playSound(null, player.getPosition(), SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1F, .6F);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            world.spawnParticle(EnumParticleTypes.SPELL_MOB, player.posX + Math.cos(a) * .9, player.posY + 1, player.posZ + Math.sin(a) * .9, 0, .2, 1, .45, 1);
        }
        return true;
    }

    private static boolean hook(EntityPlayerMP player) {
        Vec3d eye = player.getPositionEyes(1F), look = player.getLookVec();
        EntityLivingBase best = null;
        double bestScore = 0;
        AxisAlignedBB area = player.getEntityBoundingBox().grow(16);
        for (EntityLivingBase target : player.world.getEntitiesWithinAABB(EntityLivingBase.class, area, e -> e != player && e.isEntityAlive() && e instanceof IMob)) {
            Vec3d to = target.getPositionVector().addVector(0, target.height * .5, 0).subtract(eye);
            double distance = to.lengthVector();
            if (distance < 2.5 || distance > 16) continue;
            double aim = to.normalize().dotProduct(look);
            if (aim < .93 || !player.canEntityBeSeen(target)) continue;
            double score = aim - distance * .01;
            if (score > bestScore) {
                bestScore = score;
                best = target;
            }
        }
        if (best == null) {
            tell(player, "necrocraft.rankskill.notarget");
            return false;
        }
        Vec3d pull = player.getPositionVector().subtract(best.getPositionVector());
        Vec3d direction = new Vec3d(pull.x, 0, pull.z).normalize();
        best.motionX = direction.x * 1.5;
        best.motionZ = direction.z * 1.5;
        best.motionY = .35;
        best.velocityChanged = true;
        best.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 40, 1));
        best.attackEntityFrom(DamageSource.causePlayerDamage(player), 3F);
        WorldServer world = player.getServerWorld();
        world.playSound(null, player.getPosition(), SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1F, .6F);
        Vec3d from = eye.addVector(0, -.3, 0), to = best.getPositionVector().addVector(0, best.height * .5, 0);
        for (int i = 0; i <= 14; i++) {
            Vec3d at = from.add(to.subtract(from).scale(i / 14.0));
            world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, at.x, at.y, at.z, 1, 0D, 0D, 0D, 0D);
        }
        return true;
    }
}
