package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

final class QueenImpact {
    private static final double CLAW_REACH = 5.25;
    private static final double RUIN_CENTER = 3.65;
    private static final double RUIN_DEPTH = 2.55;
    private static final double RUIN_WIDTH = 2.9;

    private QueenImpact() {}

    static void warn(EntitySpiderQueen queen, WorldServer world, int elapsed) {
        if (elapsed % 5 != 0) return;
        Vec3d forward = Vec3d.fromPitchYaw(0, queen.renderYawOffset);
        double x = queen.posX + forward.x * RUIN_CENTER;
        double z = queen.posZ + forward.z * RUIN_CENTER;
        if (elapsed == 0) {
            world.playSound(null, x, queen.posY, z, SoundEvents.ENTITY_SPIDER_AMBIENT,
                    SoundCategory.HOSTILE, 1.1F, .52F);
        }
        int flare = queen.poseDuration() - 8;
        boolean imminent = elapsed >= flare;
        if (imminent && elapsed - flare < 5) {
            world.playSound(null, x, queen.posY, z, SoundEvents.BLOCK_GRAVEL_STEP,
                    SoundCategory.HOSTILE, 1.15F, .57F);
        }
        for (int i = 0; i < 24; i++) {
            double angle = i * (2 * Math.PI / 24);
            double depth = MathHelper.cos((float) angle) * RUIN_DEPTH;
            double across = MathHelper.sin((float) angle) * RUIN_WIDTH;
            world.spawnParticle(EnumParticleTypes.REDSTONE, x + forward.x * depth - forward.z * across,
                    queen.posY + .14, z + forward.z * depth + forward.x * across,
                    0, 1, imminent ? .08 : .46, .03, 1);
        }
    }

    static void land(EntitySpiderQueen queen, WorldServer world, boolean ruin) {
        Vec3d forward = Vec3d.fromPitchYaw(0, queen.renderYawOffset);
        if (ruin) breakCover(queen, world, forward);

        double y = queen.posY;
        double range = ruin ? RUIN_CENTER + RUIN_DEPTH : CLAW_REACH;
        double top = y + (ruin ? 1.9 : 2.2);
        AxisAlignedBB bounds = new AxisAlignedBB(queen.posX - range, y - 1, queen.posZ - range,
                queen.posX + range, top, queen.posZ + range);
        float damage = (float) (EntitySpiderQueen.CONFIG.sweepDamage * (ruin ? 1.15 : .72));
        DamageSource source = DamageSource.causeMobDamage(queen);
        for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class, bounds)) {
            double dx = victim.posX - queen.posX;
            double dz = victim.posZ - queen.posZ;
            double depth = dx * forward.x + dz * forward.z;
            double across = dz * forward.x - dx * forward.z;
            if (victim == queen || victim.posY < y - 1 || victim.posY > top
                    || !(ruin ? inRuin(depth, across) : inClaw(depth, across))
                    || !(queen.combatant(victim) || !ruin && queen.canLandClawRetaliation(victim))
                    || !queen.canEntityBeSeen(victim)
                    || !victim.attackEntityFrom(source, damage)) continue;
            // Throw in the direction the forelegs traveled as well as away from the queen.
            double sidePush = ruin ? .94 : .26;
            double pushX = dx - forward.z * sidePush;
            double pushZ = dz + forward.x * sidePush;
            double strength = (ruin ? 1.92 : .58) / Math.sqrt(pushX * pushX + pushZ * pushZ);
            victim.motionX = pushX * strength;
            victim.motionZ = pushZ * strength;
            victim.motionY = Math.max(victim.motionY, ruin ? .60 : .18);
            victim.velocityChanged = true;
        }

        if (ruin) {
            ruinEffects(queen, world, forward);
        } else {
            queen.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.04F, 1.29F);
            for (int i = 0; i < 4; i++) {
                double across = -2.7 + i * 1.15;
                double depth = 4.05 - across * across * .25;
                world.spawnParticle(EnumParticleTypes.SWEEP_ATTACK,
                        queen.posX + forward.x * depth - forward.z * across, y + .75,
                        queen.posZ + forward.z * depth + forward.x * across, 0, -.25, 0, 0, 1D);
            }
        }
    }

    private static boolean inClaw(double depth, double across) {
        return depth >= .65 && depth * depth + across * across <= CLAW_REACH * CLAW_REACH
                && across >= -Math.min(3.2, depth + .4) && across <= Math.min(1.35, depth * .45 + .25);
    }

    private static boolean inRuin(double depth, double across) {
        double forward = (depth - RUIN_CENTER) / RUIN_DEPTH;
        double side = across / RUIN_WIDTH;
        return forward * forward + side * side <= 1;
    }

    private static void breakCover(EntitySpiderQueen queen, WorldServer world, Vec3d forward) {
        double reach = RUIN_CENTER + RUIN_DEPTH;
        int feet = MathHelper.floor(queen.posY);
        int minX = MathHelper.floor(queen.posX - reach), maxX = MathHelper.floor(queen.posX + reach);
        int minZ = MathHelper.floor(queen.posZ - reach), maxZ = MathHelper.floor(queen.posZ + reach);
        BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            double dx = x + .5 - queen.posX;
            for (int z = minZ; z <= maxZ; z++) {
                double dz = z + .5 - queen.posZ;
                if (!inRuin(dx * forward.x + dz * forward.z, dz * forward.x - dx * forward.z)) continue;
                // Sweep the two blocks above the floor, never the floor itself.
                for (int y = feet + 1; y >= feet; y--) {
                    scan.setPos(x, y, z);
                    if (!world.isBlockLoaded(scan)) continue;
                    IBlockState state = world.getBlockState(scan);
                    if (state.getMaterial() == Material.AIR || state.getMaterial().isLiquid()) continue;
                    if (queen.destroySlamBlock(world, scan.toImmutable())) {
                        world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, x + .5, y + .5, z + .5,
                                5, .30, .25, .30, .10, Block.getStateId(state));
                    }
                }
            }
        }
    }

    private static void ruinEffects(EntitySpiderQueen queen, WorldServer world, Vec3d forward) {
        double x = queen.posX + forward.x * RUIN_CENTER;
        double y = queen.posY;
        double z = queen.posZ + forward.z * RUIN_CENTER;
        world.playSound(null, x, y, z, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, .73F, .58F);
        world.playSound(null, x, y, z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, .92F, .72F);
        world.setEntityState(queen, (byte) 63);
        BlockPos.MutableBlockPos floor = new BlockPos.MutableBlockPos();
        for (int i = -4; i <= 4; i++) {
            double across = i * .67;
            double depth = .72 - across * across * .13;
            double fx = x + forward.x * depth - forward.z * across;
            double fz = z + forward.z * depth + forward.x * across;
            world.spawnParticle(EnumParticleTypes.CLOUD, fx, y + .3, fz, 7, .30, .17, .30, .08);
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, fx, y + .25, fz, 2, .18, .12, .18, .04);
            floor.setPos(MathHelper.floor(fx), MathHelper.floor(y) - 1, MathHelper.floor(fz));
            if (world.isBlockLoaded(floor) && !world.isAirBlock(floor)) {
                world.spawnParticle(EnumParticleTypes.BLOCK_DUST, fx, y + .18, fz, 8, .31, .13, .31, .10,
                        Block.getStateId(world.getBlockState(floor)));
            }
        }
    }
}
