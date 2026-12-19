package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.EnumPlantType;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Bamboo (it does not exist in 1.12.2): a thin woody stalk that grows upwards on grass, dirt, podzol or sand,
 * like sugar cane but much taller (8 to 14 blocks, each stalk its own height). The top section carries leaves.
 * Breaking a section drops everything above it. Plant it from the item; two stalks craft a stick.
 */
public class BlockBamboo extends Block implements IPlantable {
    public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 15);
    /** Only for the model: true on the top section. */
    public static final PropertyBool TOP = PropertyBool.create("top");
    private static final AxisAlignedBB STALK = new AxisAlignedBB(0.375, 0, 0.375, 0.625, 1, 0.625);
    private static final AxisAlignedBB SELECT = new AxisAlignedBB(0.3, 0, 0.3, 0.7, 1, 0.7);

    BlockBamboo() {
        super(Material.PLANTS);
        setDefaultState(blockState.getBaseState().withProperty(AGE, 0).withProperty(TOP, false));
        setTickRandomly(true);
        setHardness(0.8F);
        setSoundType(SoundType.WOOD);
        setHarvestLevel("axe", 0);
    }

    /** The tallest this stalk grows: 8 to 14, fixed per column so a grove has uneven tops. */
    static int maxHeight(BlockPos pos) {
        long h = MathHelper.getPositionRandom(new BlockPos(pos.getX(), 0, pos.getZ()));
        return 8 + (int) ((h >>> 16) % 7);
    }

    @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (!checkStay(world, pos, state)) return;
        if (!world.isAirBlock(pos.up()) || pos.getY() >= 254) return;
        int below = 1;
        while (world.getBlockState(pos.down(below)).getBlock() == this) below++;
        if (below >= maxHeight(pos)) return;
        int age = state.getValue(AGE);
        if (ForgeHooks.onCropsGrowPre(world, pos, state, rand.nextInt(2) == 0)) {
            if (age >= 7) {
                world.setBlockState(pos.up(), getDefaultState());
                world.setBlockState(pos, state.withProperty(AGE, 0), 4);
            } else {
                world.setBlockState(pos, state.withProperty(AGE, age + 1), 4);
            }
            ForgeHooks.onCropsGrowPost(world, pos, state, world.getBlockState(pos));
        }
    }

    @Override public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && canStay(world, pos);
    }

    boolean canStay(IBlockAccess world, BlockPos pos) {
        IBlockState below = world.getBlockState(pos.down());
        Block b = below.getBlock();
        return b == this || b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.SAND || b == Blocks.GRAVEL
                || b.canSustainPlant(below, world, pos.down(), EnumFacing.UP, this);
    }

    private boolean checkStay(World world, BlockPos pos, IBlockState state) {
        if (canStay(world, pos)) return true;
        dropBlockAsItem(world, pos, state, 0);
        world.setBlockToAir(pos);
        return false;
    }

    @Override public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        checkStay(world, pos, state);
    }

    @Override public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(TOP, world.getBlockState(pos.up()).getBlock() != this);
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return SELECT; }
    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return STALK; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @SideOnly(Side.CLIENT)
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

    @Override public EnumPlantType getPlantType(IBlockAccess world, BlockPos pos) { return EnumPlantType.Plains; }
    @Override public IBlockState getPlant(IBlockAccess world, BlockPos pos) { return getDefaultState(); }

    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(AGE, meta & 15); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(AGE); }
    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, AGE, TOP); }
}
