package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class AbyssHammerAlcove {
    static final int STAGE = 1;
    static final int BEHIND_GATE = 6;
    static final IBlockState SLAB = Blocks.STONEBRICK.getDefaultState()
            .withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);

    private AbyssHammerAlcove() {}

    static BlockPos slabAt(BlockPos gate, EnumFacing forward, int edge) {
        return gate.offset(forward.rotateY(), edge - SpiderLairLayout.gateX(false))
                .offset(forward.getOpposite(), BEHIND_GATE);
    }

    static void open(World world, BlockPos base, BlockPos struck) {
        BlockPos top = base.up();
        if ((!base.equals(struck) && !top.equals(struck)) || !world.getBlockState(struck).equals(SLAB)) return;
        for (BlockPos part : new BlockPos[]{base, top}) {
            if (!world.getBlockState(part).equals(SLAB)) continue;
            world.playEvent(2001, part, Block.getStateId(SLAB));
            world.setBlockToAir(part);
        }
    }
}
