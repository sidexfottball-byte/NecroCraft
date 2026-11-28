package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;

final class QueenGearAbilities {
    static final int BLINK_RANGE = 6;
    static final int BLINK_COOLDOWN = 8;
    static final int WARD_COOLDOWN = 12;
    static final int ABYSS_DAMAGE_PERCENT = 35;
    static final int VEIL_DURATION = 4;
    static final int VEIL_COOLDOWN = 12;
    private static final String CONTAGION_SOURCE = "necrocraft.queen_contagion_source";
    private static final String WARD_READY = "necrocraft.queen_void_ward_ready";
    private static final String VEIL_READY = "necrocraft.queen_abyss_veil_ready";
    private static final String VEIL_CROUCH = "necrocraft.queen_abyss_veil_crouch";
    private static final double CONTAGION_RANGE = 3.5;

    private QueenGearAbilities() {}

    static void infect(EntityLivingBase target, Entity source, Potion contagion, int duration) {
        if (SpiderQueenLoot.resistsVenom(target) || target.isPotionActive(contagion)) return;
        target.addPotionEffect(new PotionEffect(contagion, duration));
        if (target.isPotionActive(contagion)) target.getEntityData().setUniqueId(CONTAGION_SOURCE, source.getUniqueID());
    }

    static void spreadVenom(EntityLivingBase victim, Potion contagion) {
        PotionEffect active = victim.getActivePotionEffect(contagion);
        if (active == null || active.getDuration() <= 25 || !victim.isEntityAlive()) return;
        NBTTagCompound data = victim.getEntityData();
        if (!data.hasUniqueId(CONTAGION_SOURCE)) return;
        WorldServer world = (WorldServer) victim.world;
        Entity source = world.getEntityFromUuid(data.getUniqueId(CONTAGION_SOURCE));
        if (source == null || !source.isEntityAlive()) return;

        EntityLiving nearest = null;
        double distance = CONTAGION_RANGE * CONTAGION_RANGE;
        AxisAlignedBB reach = victim.getEntityBoundingBox().grow(CONTAGION_RANGE);
        for (EntityLiving candidate : world.getEntitiesWithinAABB(EntityLiving.class, reach,
                mob -> mob instanceof IMob && mob != victim && mob != source && !source.isOnSameTeam(mob)
                        && !mob.isPotionActive(contagion) && ServantAi.isAttackable(mob))) {
            double candidateDistance = victim.getDistanceSq(candidate);
            if (candidateDistance < distance && !SpiderQueenLoot.resistsVenom(candidate) && victim.canEntityBeSeen(candidate)) {
                nearest = candidate;
                distance = candidateDistance;
            }
        }
        // Every spread loses a full pulse; no chain can create an indefinite infection.
        if (nearest != null) infect(nearest, source, contagion, active.getDuration() - 25);
    }

    static boolean blink(EntityPlayerMP player) {
        if (!player.isEntityAlive() || player.isSpectator() || !QueenGrapple.available(player)
                || QueenVariantCombat.teleportLocked(player)) return false;
        Vec3d look = player.getLookVec();
        double horizontal = Math.sqrt(look.x * look.x + look.z * look.z);
        if (horizontal < .1) return false;
        WorldServer world = player.getServerWorld();
        AxisAlignedBB body = player.getEntityBoundingBox();
        // Preserve standing headroom even when the player activates the blade while sneaking.
        body = body.expand(0, Math.max(0, 1.8 - (body.maxY - body.minY)), 0);
        double xStep = look.x / horizontal;
        double zStep = look.z / horizontal;
        double distance = blinkDistance(world, player, body, xStep, zStep, BLINK_RANGE);
        if (distance == 0) return false;

        double x = player.posX + xStep * distance, y = player.posY, z = player.posZ + zStep * distance;
        EnderTeleportEvent event = new EnderTeleportEvent(player, x, y, z, 0);
        if (MinecraftForge.EVENT_BUS.post(event)) return false;
        if (event.getTargetX() != x || event.getTargetY() != y || event.getTargetZ() != z) {
            x = event.getTargetX();
            z = event.getTargetZ();
            double dx = x - player.posX, dz = z - player.posZ;
            double redirected = Math.sqrt(dx * dx + dz * dz);
            if (event.getTargetY() != y || !(redirected > 0 && redirected <= BLINK_RANGE)
                    || blinkDistance(world, player, body, dx / redirected, dz / redirected, redirected) < redirected) return false;
        }
        blinkParticles(world, player);
        player.setPositionAndUpdate(x, y, z);
        blinkParticles(world, player);
        return true;
    }

    private static double blinkDistance(WorldServer world, EntityPlayerMP player, AxisAlignedBB start,
                                        double x, double z, double range) {
        double best = 0, walked = 0;
        AxisAlignedBB from = start;
        while (walked < range) {
            double next = Math.min(walked + .5, range);
            double dx = x * (next - walked), dz = z * (next - walked);
            AxisAlignedBB sweep = from.expand(dx, 0, dz);
            BlockPos min = new BlockPos(sweep.minX, sweep.minY - .16, sweep.minZ);
            BlockPos max = new BlockPos(sweep.maxX, sweep.maxY, sweep.maxZ);
            if (min.getY() < 0 || max.getY() >= world.getHeight() || !world.getWorldBorder().contains(min)
                    || !world.getWorldBorder().contains(max) || !world.isAreaLoaded(min, max, false)
                    || world.collidesWithAnyBlock(sweep) || world.containsAnyLiquid(sweep)) break;
            AxisAlignedBB to = from.offset(dx, 0, dz);
            if (world.collidesWithAnyBlock(to.offset(0, -.16, 0)) && world.checkNoEntityCollision(to, player)
                    && !world.isFlammableWithin(to)) best = next;
            from = to;
            walked = next;
        }
        return best;
    }

    private static void blinkParticles(WorldServer world, EntityPlayerMP player) {
        world.spawnParticle(EnumParticleTypes.PORTAL, player.posX, player.posY + .9, player.posZ, 22, .38, .7, .38, .18);
        world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_ENDERMEN_TELEPORT,
                SoundCategory.PLAYERS, .75F, .9F);
    }

    static boolean ward(EntityLivingBase wearer) {
        NBTTagCompound data = wearer.getEntityData();
        long now = wearer.world.getTotalWorldTime();
        if (now < data.getLong(WARD_READY)) return false;
        data.setLong(WARD_READY, now + WARD_COOLDOWN * 20L);
        ((WorldServer) wearer.world).spawnParticle(EnumParticleTypes.SPELL_WITCH, wearer.posX,
                wearer.posY + wearer.height * .6, wearer.posZ, 24, .45, .4, .45, .07);
        return true;
    }

    static void updateVeil(EntityPlayerMP wearer, boolean equipped) {
        NBTTagCompound data = wearer.getEntityData();
        if (!equipped || !wearer.isSneaking() || !dark(wearer)) {
            if (data.hasKey(VEIL_CROUCH)) data.removeTag(VEIL_CROUCH);
            return;
        }
        if (data.getBoolean(VEIL_CROUCH) || wearer.isSpectator()) return;
        data.setBoolean(VEIL_CROUCH, true);
        long now = wearer.world.getTotalWorldTime();
        if (now < data.getLong(VEIL_READY) || wearer.isPotionActive(MobEffects.INVISIBILITY)) return;
        wearer.addPotionEffect(new PotionEffect(MobEffects.INVISIBILITY, VEIL_DURATION * 20, 0, false, false));
        if (wearer.isPotionActive(MobEffects.INVISIBILITY)) data.setLong(VEIL_READY, now + VEIL_COOLDOWN * 20L);
    }

    static boolean dark(EntityLivingBase entity) {
        return entity.world.getLight(new BlockPos(entity.posX, entity.posY + entity.height * .5, entity.posZ)) <= 7;
    }
}
