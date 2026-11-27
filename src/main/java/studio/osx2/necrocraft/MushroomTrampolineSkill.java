package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.WorldServer;

final class MushroomTrampolineSkill implements MooshroomSkill {
    @Override
    public int slot() { return 1; }

    @Override
    public int cooldownSeconds() { return MooshroomSkills.CONFIG.trampolineCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityMooshroom cow, int rank) {
        NecroCraftConfig.MooshroomSkills config = MooshroomSkills.CONFIG;
        WorldServer world = owner.getServerWorld();
        RayTraceResult hit = owner.rayTrace(config.trampolineAimRange, 1);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || hit.sideHit != EnumFacing.UP) {
            MooshroomSkills.status(owner, "cap_space");
            return false;
        }
        BlockPos ground = hit.getBlockPos();
        BlockPos pad = ground.up();
        if (!world.isBlockLoaded(pad) || !world.getWorldBorder().contains(pad)
                || world.getBlockState(pad).getBlock() != Blocks.AIR
                || !world.isSideSolid(ground, EnumFacing.UP) || !world.isBlockModifiable(owner, pad)) {
            MooshroomSkills.status(owner, "cap_space");
            return false;
        }
        double height = atRank(config.trampolineFirstHeight, config.trampolineLastHeight, rank);
        EntityMushroomCap cap = new EntityMushroomCap(world);
        cap.prepare(owner, pad, config.trampolineRadius, height, world.getTotalWorldTime() + ParrotSkills.scale(20L * config.trampolineLifetime));
        if (!world.spawnEntity(cap)) return false;
        cow.playSound(SoundEvents.BLOCK_SLIME_PLACE, .9F, 1.1F);
        return true;
    }
}
