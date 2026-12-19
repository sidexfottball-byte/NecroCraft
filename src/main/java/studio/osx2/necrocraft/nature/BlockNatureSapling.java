package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.BlockBush;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraftforge.event.terraingen.TerrainGen;

/** Saplings of the new trees. A redwood sapling grows into a young redwood; four in a square grow a giant. */
public class BlockNatureSapling extends BlockBush implements IGrowable {
    public enum Kind implements IStringSerializable {
        RED_MAPLE, ORANGE_MAPLE, REDWOOD;
        static final String[] NAMES = {"red_maple", "orange_maple", "redwood"};
        @Override public String getName() { return NAMES[ordinal()]; }
    }

    public static final PropertyEnum<Kind> KIND = PropertyEnum.create("kind", Kind.class);
    public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 1);
    private static final AxisAlignedBB BOX = new AxisAlignedBB(0.1, 0, 0.1, 0.9, 0.8, 0.9);

    BlockNatureSapling() {
        setDefaultState(blockState.getBaseState().withProperty(KIND, Kind.RED_MAPLE).withProperty(STAGE, 0));
        setSoundType(SoundType.PLANT);
        setHardness(0);
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return BOX; }

    @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (world.isRemote) return;
        super.updateTick(world, pos, state, rand);
        if (!world.isAreaLoaded(pos, 1)) return;
        if (world.getLightFromNeighbors(pos.up()) >= 9 && rand.nextInt(7) == 0) grow(world, rand, pos, state);
    }

    @Override public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) { return true; }

    @Override public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) { return rand.nextFloat() < 0.45; }

    @Override public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        if (state.getValue(STAGE) == 0) { world.setBlockState(pos, state.cycleProperty(STAGE), 4); return; }
        if (!TerrainGen.saplingGrowTree(world, rand, pos)) return;
        Kind kind = state.getValue(KIND);
        BlockPos origin = pos;
        boolean square = false;
        WorldGenAbstractTree tree;
        if (kind == Kind.REDWOOD) {
            // Four redwood saplings in a square grow one giant from their north-west corner.
            for (int dx = 0; dx >= -1 && !square; dx--) for (int dz = 0; dz >= -1 && !square; dz--) {
                if (isSame(world, pos.add(dx, 0, dz), kind) && isSame(world, pos.add(dx + 1, 0, dz), kind)
                        && isSame(world, pos.add(dx, 0, dz + 1), kind) && isSame(world, pos.add(dx + 1, 0, dz + 1), kind)) {
                    origin = pos.add(dx, 0, dz);
                    square = true;
                }
            }
            tree = square ? new WorldGenRedwood(true, 30, 44) : new WorldGenRedwood(false, 16, 24);
        } else {
            tree = new WorldGenMaple(true, kind == Kind.RED_MAPLE ? BlockMapleLeaves.Color.RED : BlockMapleLeaves.Color.ORANGE, false);
        }
        IBlockState air = Blocks.AIR.getDefaultState();
        int w = square ? 2 : 1;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++) world.setBlockState(origin.add(dx, 0, dz), air, 4);
        if (!tree.generate(world, rand, origin)) {
            for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++) world.setBlockState(origin.add(dx, 0, dz), state, 4);
        }
    }

    private boolean isSame(World world, BlockPos p, Kind kind) {
        IBlockState s = world.getBlockState(p);
        return s.getBlock() == this && s.getValue(KIND) == kind;
    }

    @Override public int damageDropped(IBlockState state) { return state.getValue(KIND).ordinal(); }

    @Override public void getSubBlocks(CreativeTabs tab, NonNullList<ItemStack> items) {
        for (Kind k : Kind.values()) items.add(new ItemStack(this, 1, k.ordinal()));
    }

    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(KIND, Kind.values()[Math.min(2, meta & 3)]).withProperty(STAGE, (meta & 8) >> 3);
    }

    @Override public int getMetaFromState(IBlockState state) { return state.getValue(KIND).ordinal() | state.getValue(STAGE) << 3; }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, KIND, STAGE); }
}
