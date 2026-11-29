package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

import javax.annotation.Nullable;

/** Decorative pipe: all six sockets are derived from neighbouring pipe blocks, not saved metadata. */
final class PlaguePipe extends Block {
    static final EnumFacing[] FACES = EnumFacing.values();
    private static final PropertyBool[] ARMS = {
            PropertyBool.create("down"), PropertyBool.create("up"), PropertyBool.create("north"),
            PropertyBool.create("south"), PropertyBool.create("west"), PropertyBool.create("east")
    };

    PlaguePipe() {
        super(Material.IRON);
        setRegistryName(NecroCraft.ID, "plague_pipe");
        setUnlocalizedName(NecroCraft.ID + ".plague_pipe");
        setCreativeTab(CreativeTabs.DECORATIONS);
        setSoundType(SoundType.METAL);
        setHardness(2);
        setResistance(8);
        setLightOpacity(0);
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, ARMS); }
    @Override public int getMetaFromState(IBlockState state) { return 0; }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState(); }

    @Override public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        for (EnumFacing face : FACES) {
            state = state.withProperty(ARMS[face.ordinal()], world.getBlockState(pos.offset(face)).getBlock() == this);
        }
        return state;
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }

    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        IBlockState s = getActualState(state, world, pos);
        return new AxisAlignedBB(on(s, EnumFacing.WEST) ? 0 : .25, on(s, EnumFacing.DOWN) ? 0 : .25,
                on(s, EnumFacing.NORTH) ? 0 : .25, on(s, EnumFacing.EAST) ? 1 : .75,
                on(s, EnumFacing.UP) ? 1 : .75, on(s, EnumFacing.SOUTH) ? 1 : .75);
    }

    static boolean on(IBlockState s, EnumFacing face) { return s.getValue(ARMS[face.ordinal()]); }
}
