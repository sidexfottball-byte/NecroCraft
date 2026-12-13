package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The three works a trapper puts up: a bait among traps, a watch post with a turret, and a passage hung with nets.
 * Each is a list of steps, so that it can be seen to grow as the trapper hammers at it.
 */
final class GoblinTrapWorks {
    static final String[] KINDS = {"bait", "tower", "passage"};
    /** Half the side of the square a work needs. */
    static final int HALF = 3;

    private static final IBlockState LOG = Blocks.LOG2.getStateFromMeta(1);
    private static final IBlockState BOARD = Blocks.PLANKS.getStateFromMeta(BlockPlanks.EnumType.SPRUCE.getMetadata());
    private static final IBlockState FENCE = Blocks.DARK_OAK_FENCE.getDefaultState();

    private GoblinTrapWorks() {}

    /** Whether the ground round {@code middle} is flat, firm, natural and free, so that nothing of anybody is built over. */
    static boolean room(World world, BlockPos middle) {
        for (int x = -HALF; x <= HALF; x++)
            for (int z = -HALF; z <= HALF; z++) {
                BlockPos at = middle.add(x, 0, z), under = at.down();
                if (!world.isBlockLoaded(at) || !natural(world.getBlockState(under)) || !world.getBlockState(under).isFullCube()) return false;
                for (int y = 0; y < 6; y++) {
                    IBlockState here = world.getBlockState(at.up(y));
                    if (!world.isAirBlock(at.up(y)) && !here.getBlock().isReplaceable(world, at.up(y))) return false;
                    if (here.getMaterial().isLiquid()) return false;
                }
            }
        return world.getEntitiesWithinAABB(EntityGoblinTrap.class, new AxisAlignedBB(middle).grow(16, 4, 16)).isEmpty()
                && world.getEntitiesWithinAABB(EntityGoblinProp.class, new AxisAlignedBB(middle).grow(6, 4, 6)).isEmpty();
    }

    private static boolean natural(IBlockState state) {
        net.minecraft.block.Block block = state.getBlock();
        return block == Blocks.GRASS || block == Blocks.DIRT || block == Blocks.STONE || block == Blocks.GRAVEL
                || block == Blocks.SAND || GoblinSlate.isSlate(block);
    }

    /** The steps of one work, round a free square whose middle is the block above the ground. */
    static List<Runnable> plan(World world, BlockPos at, int kind, Random random) {
        List<Runnable> steps = new ArrayList<>();
        if (kind == 0) bait(world, at, random, steps);
        else if (kind == 1) tower(world, at, steps);
        else passage(world, at, random, steps);
        return steps;
    }

    private static void bait(World world, BlockPos at, Random random, List<Runnable> steps) {
        steps.add(() -> {
            for (int x : new int[]{-2, 2}) for (int z : new int[]{-2, 2}) {
                put(world, at.add(x, 0, z), LOG);
                put(world, at.add(x, 1, z), GoblinDecor.STAKE.getDefaultState());
            }
        });
        steps.add(() -> {
            GoblinCamp.chest(world, at, random);
            GoblinCamp.prop(world, at.add(0, 0, -1), EntityGoblinProp.BONES, random.nextInt(360));
        });
        steps.add(() -> {
            int[] kinds = {EntityGoblinTrap.JAW, EntityGoblinTrap.SPIKES, EntityGoblinTrap.NET, EntityGoblinTrap.SPRING};
            for (int[] spot : new int[][]{{0, 2}, {2, 0}, {-2, 0}, {1, -2}, {-1, -2}, {1, 1}, {-1, 1}})
                trap(world, at.add(spot[0], 0, spot[1]), kinds[random.nextInt(kinds.length)]);
        });
    }

    private static void tower(World world, BlockPos at, List<Runnable> steps) {
        for (int y = 0; y < 3; y++) {
            final int level = y;
            steps.add(() -> {
                for (int x : new int[]{-1, 1}) for (int z : new int[]{-1, 1}) put(world, at.add(x, level, z), LOG);
            });
        }
        steps.add(() -> {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(world, at.add(x, 3, z), BOARD);
            for (int x : new int[]{-1, 1}) for (int z : new int[]{-1, 1}) put(world, at.add(x, 4, z), FENCE);
        });
        steps.add(() -> {
            trap(world, at.add(0, 4, 0), EntityGoblinTrap.DARTS);
            for (EnumFacing side : EnumFacing.HORIZONTALS) trap(world, at.offset(side, 3), EntityGoblinTrap.SPIKES);
        });
    }

    private static void passage(World world, BlockPos at, Random random, List<Runnable> steps) {
        for (int y = 0; y < 2; y++) {
            final int level = y;
            steps.add(() -> {
                for (int z = -2; z <= 2; z++) for (int x : new int[]{-2, 2}) put(world, at.add(x, level, z), level == 0 ? LOG : FENCE);
            });
        }
        steps.add(() -> {
            // the beams the nets hang from, and the loot at the far end that draws one in
            for (int z : new int[]{-2, 2}) {
                for (int x : new int[]{-2, 2}) put(world, at.add(x, 2, z), LOG);
                for (int x = -1; x <= 1; x++) put(world, at.add(x, 3, z), BOARD);
                for (int x : new int[]{-2, 2}) put(world, at.add(x, 3, z), LOG);
            }
            GoblinCamp.prop(world, at.add(0, 0, -3), EntityGoblinProp.GOLD_PILE, random.nextInt(360));
        });
        steps.add(() -> {
            for (int x = -1; x <= 1; x++) {
                trap(world, at.add(x, 0, 1), EntityGoblinTrap.NET);
                trap(world, at.add(x, 0, -1), x == 0 ? EntityGoblinTrap.JAW : EntityGoblinTrap.SPIKES);
            }
        });
    }

    private static void put(World world, BlockPos at, IBlockState state) {
        if (!world.isAirBlock(at) && !world.getBlockState(at).getBlock().isReplaceable(world, at)) return;
        world.setBlockState(at, state, 3);
        world.playSound(null, at, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, .7F, .8F);
    }

    private static void trap(World world, BlockPos at, int kind) {
        if (!world.getBlockState(at.down()).getMaterial().blocksMovement() || world.getBlockState(at).getMaterial().blocksMovement()) return;
        EntityGoblinTrap trap = new EntityGoblinTrap(world);
        trap.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        trap.lay(kind);
        world.spawnEntity(trap);
    }
}
