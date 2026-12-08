package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * The inside of the worm: a long wide gut of flesh with six growths, three pools, and the heart at the far end. It hangs high
 * in the penalty dimension, one for each player, and is built and torn down with the visit. The walk goes towards +X.
 */
final class WormStomach {
    static final int Y = 130, Z = 4008, LENGTH = 82, HALF = 8, HEIGHT = 11;
    /** Seconds after the swallowing at which the acid climbs one more block. */
    static final int[] RISE = {70, 120, 165, 205};
    /** Where each pool of acid begins; each is eight blocks long and crosses the whole gut. */
    private static final int[] POOLS = {18, 40, 62};
    /** Each growth as {x, height, side}. */
    private static final double[][] GROWTHS = {{10.5, 1.2, 1}, {14.5, 3, -1}, {30.5, 1.2, -1}, {35.5, 3, 1}, {52.5, 3, -1}, {57.5, 1.2, 1}};
    private static final int FLAGS = 2 | 16;

    private WormStomach() {}

    private static void set(World world, int x, int y, int z, IBlockState state) {
        world.setBlockState(new BlockPos(x, y, z), state, FLAGS);
    }

    static void build(WorldServer world, int ox, String owner, String tag) {
        clear(world, ox);
        IBlockState wart = Blocks.NETHER_WART_BLOCK.getDefaultState(), flesh = Blocks.RED_NETHER_BRICK.getDefaultState();
        IBlockState rib = Blocks.BONE_BLOCK.getDefaultState(), soft = Blocks.NETHERRACK.getDefaultState();
        IBlockState glow = Blocks.GLOWSTONE.getDefaultState();
        for (int x = -2; x <= LENGTH + 2; x++) for (int y = -3; y <= HEIGHT + 1; y++) for (int z = -HALF - 1; z <= HALF + 1; z++) {
            boolean outside = x < 0 || x > LENGTH || y < 0 || y > HEIGHT || Math.abs(z) > HALF;
            // The corners are filled in, so that the gut looks round.
            boolean corner = x >= 0 && x <= LENGTH && Math.abs(z) - (HALF - 3) + Math.max(2 - y, y - (HEIGHT - 2)) > 3;
            if (!outside && !corner) continue;
            IBlockState state = Math.floorMod(x * 7 + y * 13 + z * 5, 11) == 0 ? soft
                    : Math.floorMod(x + y * 3 + z, 4) == 0 ? flesh : wart;
            if (x >= 0 && x <= LENGTH && x % 8 == 4 && (corner || Math.abs(z) == HALF + 1 || y == HEIGHT + 1)) state = rib;
            if (x % 6 == 2 && (y == HEIGHT + 1 && Math.abs(z) == 2 || y == 3 && Math.abs(z) == HALF + 1)) state = glow;
            set(world, ox + x, Y + y, Z + z, state);
        }
        // The pools: two blocks deep, crossed by jumping over single stones that wander from side to side.
        for (int p = 0; p < POOLS.length; p++) {
            for (int x = POOLS[p]; x < POOLS[p] + 8; x++) for (int z = -HALF; z <= HALF; z++) {
                for (int y = -2; y <= -1; y++) set(world, ox + x, Y + y, Z + z, BlockWormAcid.BLOCK.getDefaultState());
                set(world, ox + x, Y - 3, Z + z, flesh);
            }
            int side = p % 2 == 0 ? 1 : -1;
            for (int[] stone : new int[][]{{1, 0}, {2, 0}, {4, 2}, {6, 0}})
                for (int y = -2; y <= -1; y++) set(world, ox + POOLS[p] + stone[0], Y + y, Z + stone[1] * side, rib);
        }
        for (double[] spot : GROWTHS)
            growth(world, ox + spot[0], Y + spot[1], Z + .5 + spot[2] * (HALF - 1.6), false, owner, tag);
        growth(world, ox + LENGTH - 4 + .5, Y + .6, Z + .5, true, owner, tag);
    }

    private static void growth(WorldServer world, double x, double y, double z, boolean heart, String owner, String tag) {
        EntityWormGrowth growth = new EntityWormGrowth(world, heart);
        growth.setPosition(x, y, z);
        growth.getEntityData().setString(tag, owner);
        world.getChunkFromBlockCoords(new BlockPos(x, y, z));
        world.spawnEntity(growth);
    }

    /** The gut is long: its far end must be loaded before anything is counted in it. */
    static void load(World world, double fromX, double toX) {
        for (double x = fromX; x < toX + 16; x += 16)
            for (int side = -1; side <= 1; side += 2) world.getChunkFromBlockCoords(new BlockPos(Math.min(x, toX), Y, Z + side * HALF));
    }

    static boolean heartBeats(WorldServer world, int ox) {
        load(world, ox, ox + LENGTH);
        return !world.getEntitiesWithinAABB(EntityWormGrowth.class, box(ox), growth -> growth.heart() && growth.isEntityAlive()).isEmpty();
    }

    private static AxisAlignedBB box(int ox) {
        return new AxisAlignedBB(ox - 4, Y - 6, Z - 10, ox + LENGTH + 6, Y + HEIGHT + 4, Z + 11);
    }

    /** The acid covers every empty place of one more layer; level 0 lies on the floor. */
    static void flood(WorldServer world, int ox, int level) {
        for (int x = 0; x <= LENGTH; x++) for (int z = -HALF; z <= HALF; z++) {
            BlockPos pos = new BlockPos(ox + x, Y + level, Z + z);
            if (world.isAirBlock(pos)) world.setBlockState(pos, BlockWormAcid.BLOCK.getDefaultState(), FLAGS);
        }
    }

    /** A hole torn in the end of the gut, with light behind it. */
    static void open(WorldServer world, int ox) {
        for (int x = LENGTH; x <= LENGTH + 2; x++) for (int y = 0; y <= 3; y++) for (int z = -1; z <= 1; z++)
            set(world, ox + x, Y + y, Z + z, x == LENGTH + 2 ? Blocks.SEA_LANTERN.getDefaultState() : Blocks.AIR.getDefaultState());
        // Nothing burns the way out.
        for (int x = LENGTH - 3; x <= LENGTH; x++) for (int y = 0; y <= 3; y++) for (int z = -1; z <= 1; z++)
            if (world.getBlockState(new BlockPos(ox + x, Y + y, Z + z)).getBlock() == BlockWormAcid.BLOCK)
                set(world, ox + x, Y + y, Z + z, Blocks.AIR.getDefaultState());
    }

    static void clear(WorldServer world, int ox) {
        for (int x = -2; x <= LENGTH + 2; x++) for (int y = -3; y <= HEIGHT + 1; y++) for (int z = -HALF - 1; z <= HALF + 1; z++) {
            BlockPos pos = new BlockPos(ox + x, Y + y, Z + z);
            if (!world.isAirBlock(pos)) world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
        }
        for (Entity entity : world.getEntitiesWithinAABB(EntityWormGrowth.class, box(ox))) entity.setDead();
    }
}
