package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

final class CloudFleeceSkill implements SheepSkill.Command {
    @Override
    public int slot() { return 4; }

    @Override
    public int cooldownSeconds() { return SheepSkills.CONFIG.cloudCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySheep sheep, BestiaryProgress progress, int rank) {
        WorldServer world = owner.getServerWorld();
        BlockPos position = new BlockPos(owner.posX, MathHelper.floor(owner.getEntityBoundingBox().minY) - 1, owner.posZ);
        if (!canPlace(owner, world, position)) {
            SheepSkills.status(owner, "cloud_space");
            return false;
        }
        BlockSnapshot original = BlockSnapshot.getBlockSnapshot(world, position, 2);
        CloudFleeceBlock block = CloudFleeceBlock.INSTANCE;
        if (!world.setBlockState(position, block.getDefaultState(), 2)) {
            SheepSkills.status(owner, "cloud_space");
            return false;
        }
        boolean denied = ForgeEventFactory.onPlayerBlockPlace(owner, original, EnumFacing.UP, EnumHand.MAIN_HAND).isCanceled();
        TileEntity tile = world.getTileEntity(position);
        if (denied || !(tile instanceof CloudFleeceBlock.Expiry) || world.getBlockState(position).getBlock() != block) {
            if (world.getBlockState(position).getBlock() == block) original.restore(true, false);
            SheepSkills.status(owner, "cloud_space");
            return false;
        }
        NecroCraftConfig.SheepSkills config = SheepSkills.CONFIG;
        long duration = ServantSkills.durationTicks(config.cloudFirstSeconds, config.cloudLastSeconds, rank);
        ((CloudFleeceBlock.Expiry) tile).expireAt(world.getTotalWorldTime() + duration);
        owner.fallDistance = 0;
        sheep.playSound(SoundEvents.BLOCK_CLOTH_PLACE, 1, 1.1F);
        return true;
    }

    private static boolean canPlace(EntityPlayerMP owner, WorldServer world, BlockPos pos) {
        return pos.getY() >= 0 && pos.getY() < world.getHeight() && world.isBlockLoaded(pos)
                && world.getWorldBorder().contains(pos) && world.getBlockState(pos).getBlock() == Blocks.AIR
                && world.getTileEntity(pos) == null
                && world.isBlockModifiable(owner, pos) && owner.canPlayerEdit(pos, EnumFacing.UP, ItemStack.EMPTY)
                && world.checkNoEntityCollision(new AxisAlignedBB(pos), owner);
    }
}
