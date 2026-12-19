package studio.osx2.necrocraft.nature;

import net.minecraft.block.BlockLog;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** The fibrous red-brown bark of the coast redwood and the giant sequoia. Burns and crafts like spruce. */
public class BlockRedwoodLog extends BlockLog {
    BlockRedwoodLog() {
        setDefaultState(blockState.getBaseState().withProperty(LOG_AXIS, EnumAxis.Y));
    }

    public IBlockState axis(EnumAxis axis) { return getDefaultState().withProperty(LOG_AXIS, axis); }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, LOG_AXIS); }

    @Override public IBlockState getStateFromMeta(int meta) {
        EnumAxis axis;
        switch (meta & 12) {
            case 4: axis = EnumAxis.X; break;
            case 8: axis = EnumAxis.Z; break;
            case 12: axis = EnumAxis.NONE; break;
            default: axis = EnumAxis.Y;
        }
        return getDefaultState().withProperty(LOG_AXIS, axis);
    }

    @Override public int getMetaFromState(IBlockState state) {
        switch (state.getValue(LOG_AXIS)) {
            case X: return 4;
            case Z: return 8;
            case NONE: return 12;
            default: return 0;
        }
    }

    @Override public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) { return MapColor.RED_STAINED_HARDENED_CLAY; }

    @Override public int damageDropped(IBlockState state) { return 0; }
}
