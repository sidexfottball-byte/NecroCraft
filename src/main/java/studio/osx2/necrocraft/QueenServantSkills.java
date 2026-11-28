package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

final class QueenServantSkills {
    private static final Skill[] SKILLS = {new Brood(), new Web(), new Venom(), new Leap(), new Nest()};
    private static final int[] DEFAULT_COOLDOWNS = {45, 20, 25, 30, 120};
    private static final String LEAP_DAMAGE = "necrocraft.queen_leap";
    private int nextSkill;
    private long readyAt;
    private long leapAt;
    private float leapDamage;
    private Vec3d nest;
    private long nestUntil;
    private double nestRadius;

    void tick(EntitySpiderQueen queen) {
        WorldServer world = (WorldServer) queen.world;
        long now = world.getTotalWorldTime();
        if (leapAt != 0 && now >= leapAt) {
            leapAt = 0;
            queen.circle(world, queen.getPositionVector(), 4, EnumParticleTypes.CLOUD);
            for (EntityLiving foe : world.getEntitiesWithinAABB(EntityLiving.class, queen.getEntityBoundingBox().grow(4),
                    target -> target instanceof IMob && ServantAi.isAttackable(target) && queen.getDistanceSq(target) <= 16)) {
                foe.attackEntityFrom(new EntityDamageSource(LEAP_DAMAGE, queen), leapDamage);
            }
        }
        tickNest(queen, world, now);
        if (now < readyAt) return;
        if (queen.pose() != QueenPose.IDLE) queen.setPose(QueenPose.IDLE);
        if (!(queen.getAttackTarget() instanceof EntityLiving)) return;
        EntityLiving target = (EntityLiving) queen.getAttackTarget();
        if (!(target instanceof IMob) || !ServantAi.isAttackable(target) || queen.getDistanceSq(target) > 64) return;
        if (!(world.getPlayerEntityByUUID(Servants.ownerOf(queen)) instanceof EntityPlayerMP)) return;
        EntityPlayerMP owner = (EntityPlayerMP) world.getPlayerEntityByUUID(Servants.ownerOf(queen));
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null) return;
        ServantType type = ServantType.forQueen(queen.variant());
        SoulProgress soul = progress.soul(type.id);
        for (int offset = 0; offset < SKILLS.length; offset++) {
            int slot = (nextSkill + offset) % SKILLS.length;
            int rank = soul.rank(slot);
            if (rank < 1 || now < progress.skillReadyAt(type, slot)) continue;
            if (!SKILLS[slot].cast(this, queen, target, rank, now)) continue;
            int[] configured = EntitySpiderQueen.CONFIG.servantCooldownSeconds;
            int cooldown = slot < configured.length ? Math.max(1, configured[slot]) : DEFAULT_COOLDOWNS[slot];
            progress.setSkillReadyAt(type, slot, now + 20L * cooldown);
            nextSkill = (slot + 1) % SKILLS.length;
            readyAt = now + 22;
            return;
        }
    }

    private void tickNest(EntitySpiderQueen queen, WorldServer world, long now) {
        if (nest == null) return;
        if (now >= nestUntil) {
            nest = null;
            return;
        }
        if (now % 10 != 0) return;
        queen.circle(world, nest, nestRadius, EnumParticleTypes.CLOUD);
        AxisAlignedBB area = new AxisAlignedBB(nest.x, nest.y, nest.z, nest.x, nest.y, nest.z).grow(nestRadius, 2, nestRadius);
        for (EntityLiving entity : world.getEntitiesWithinAABB(EntityLiving.class, area)) {
            if (entity.getPositionVector().squareDistanceTo(nest) > nestRadius * nestRadius) continue;
            if (entity instanceof EntityCaveSpider && SpiderQueenEvents.isHelperOf(entity, queen)) {
                entity.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 15, 0));
            } else if (entity instanceof IMob && ServantAi.isAttackable(entity) && ServantSkills.canControl(entity)) {
                entity.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 15, 1));
            }
        }
    }

    static boolean isLeap(DamageSource source) { return LEAP_DAMAGE.equals(source.getDamageType()); }

    private static double interpolate(double first, double last, int rank) {
        return first + (last - first) * (rank - 1) / (SoulProgress.MAX_RANK - 1);
    }

    private interface Skill {
        boolean cast(QueenServantSkills state, EntitySpiderQueen queen, EntityLiving target, int rank, long now);
    }

    private static final class Brood implements Skill {
        @Override public boolean cast(QueenServantSkills state, EntitySpiderQueen queen, EntityLiving target, int rank, long now) {
            int count = (int) Math.round(interpolate(1, 3, rank));
            boolean spawned = false;
            for (int i = 0; i < count; i++) {
                BlockPos spot = queen.nearbyGround(i * 2);
                if (spot != null) spawned |= queen.spawnHelper(spot);
            }
            if (spawned) queen.setPose(QueenPose.BROOD);
            return spawned;
        }
    }

    private static final class Web implements Skill {
        @Override public boolean cast(QueenServantSkills state, EntitySpiderQueen queen, EntityLiving target, int rank, long now) {
            if (!queen.canEntityBeSeen(target) || !ServantSkills.canControl(target)) return false;
            target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, (int) Math.round(20 * interpolate(1, 4, rank)), 6));
            queen.circle((WorldServer) queen.world, target.getPositionVector(), .8, EnumParticleTypes.CLOUD);
            queen.setPose(QueenPose.WEB);
            return true;
        }
    }

    private static final class Venom implements Skill {
        @Override public boolean cast(QueenServantSkills state, EntitySpiderQueen queen, EntityLiving target, int rank, long now) {
            if (!queen.canEntityBeSeen(target)) return false;
            SpiderQueenLoot.applyVenom(target, (int) Math.round(20 * interpolate(3, 8, rank)));
            queen.circle((WorldServer) queen.world, target.getPositionVector(), .8, EnumParticleTypes.SLIME);
            queen.setPose(QueenPose.BITE);
            return true;
        }
    }

    private static final class Leap implements Skill {
        @Override public boolean cast(QueenServantSkills state, EntitySpiderQueen queen, EntityLiving target, int rank, long now) {
            if (queen.isBeingRidden() || !queen.onGround || !queen.canEntityBeSeen(target)) return false;
            Vec3d direction = target.getPositionVector().subtract(queen.getPositionVector());
            queen.motionX = direction.x * .11;
            queen.motionZ = direction.z * .11;
            queen.motionY = .51;
            queen.velocityChanged = true;
            queen.setPose(QueenPose.LEAP);
            state.leapAt = now + 12;
            state.leapDamage = (float) interpolate(6, 14, rank);
            return true;
        }
    }

    private static final class Nest implements Skill {
        @Override public boolean cast(QueenServantSkills state, EntitySpiderQueen queen, EntityLiving target, int rank, long now) {
            state.nest = target.getPositionVector();
            state.nestUntil = now + 20L * EntitySpiderQueen.CONFIG.servantNestSeconds;
            state.nestRadius = interpolate(4, 9, rank);
            queen.setPose(QueenPose.WEB);
            return true;
        }
    }
}
