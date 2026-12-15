package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import org.apache.logging.log4j.LogManager;
import net.minecraftforge.fml.common.IWorldGenerator;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Overworld shrines: never run on chunk load. A complete ruin lives inside its own populated chunk. */
final class RuneShrineGenerator implements IWorldGenerator {
    private static final Logger LOG = LogManager.getLogger("NecroCraft/RuneShrines");
    private static final int SHADE = 6, ENTRY = 7;

    @Override public void generate(Random ignored, int cx, int cz, World world,
                                   IChunkGenerator generator, IChunkProvider provider) {
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || world.getWorldType() == WorldType.FLAT || !candidate(world.getSeed(), cx, cz)) return;
        BlockPos column = new BlockPos((cx << 4) + 7, 0, (cz << 4) + 7);
        if (!world.getWorldBorder().contains(column.add(-SHADE, 0, -SHADE))
                || !world.getWorldBorder().contains(column.add(SHADE, 0, ENTRY + 1))) return;
        int meta = choose(world, column);
        if (meta < 0) return;
        int y = grade(world, column);
        if (y < 0) return;
        BlockPos center = column.up(y);
        shell((WorldServer) world, center, meta);
        RuneSites.build((WorldServer) world, center, meta);
        LOG.info("Rune shrine meta={} floor={},{},{} entrance=+Z", meta, center.getX(), y, center.getZ());
    }

    /**
     * At most one candidate in each 8x8 chunk cell (128 blocks), and only in about two cells of three.
     * It used to be two in every 4x4 cell, which put a shrine every 40-50 blocks.
     */
    static boolean candidate(long seed, int cx, int cz) {
        int a = Math.floorDiv(cx, 8), b = Math.floorDiv(cz, 8);
        Random roll = new Random(seed ^ 0x7576651F69FD7C43L ^ (a * 341873128712L + b * 132897987541L));
        if (roll.nextInt(100) >= 65) return false;
        int x = 1 + roll.nextInt(6), z = 1 + roll.nextInt(6);
        return Math.floorMod(cx, 8) == x && Math.floorMod(cz, 8) == z;
    }

    private static int choose(World world, BlockPos center) {
        Biome here = world.getBiome(center);
        if (BiomeDictionary.hasType(here, Type.WATER)) return -1;
        // The biome provider samples GenLayer; it does not load or generate neighboring chunks.
        int[][] samples = {{-16,0},{16,0},{0,-16},{0,16},{-20,-20},{20,-20},{-20,20},{20,20}};
        for (int[] d : samples)
            if (BiomeDictionary.hasType(world.getBiomeProvider().getBiome(center.add(d[0],0,d[1])), Type.RIVER)) return 5;
        if (BiomeDictionary.hasType(here, Type.SNOWY)) return 7;
        if (BiomeDictionary.hasType(here, Type.MOUNTAIN) || BiomeDictionary.hasType(here, Type.HILLS)) return 6;
        if (BiomeDictionary.hasType(here, Type.COLD)) return 7;
        if (BiomeDictionary.hasType(here, Type.FOREST)) return 9;
        // A forest edge is discoverable even when every forest chunk has trees on the footprint.
        // Never clear trees merely to force a site to fit.
        for (int[] d : samples)
            if (BiomeDictionary.hasType(world.getBiomeProvider().getBiome(center.add(d[0],0,d[1])), Type.FOREST)) return 9;
        return -1;
    }

    // Only natural, solid surface and shallow vegetation. No water, chests, tiles, paths,
    // tree trunks, leaves, ruins or player blocks outside this conservative terrain palette.
    private static boolean ground(IBlockState state) {
        Block b = state.getBlock();
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.STONE || b == Blocks.SAND
                || b == Blocks.GRAVEL || b == Blocks.SANDSTONE || b == Blocks.CLAY;
    }

    private static boolean plant(IBlockState state) {
        Block b = state.getBlock();
        return b == Blocks.AIR || b == Blocks.TALLGRASS || b == Blocks.YELLOW_FLOWER || b == Blocks.RED_FLOWER
                || b == Blocks.SNOW_LAYER || b == Blocks.DEADBUSH;
    }

    /** Dry grade under the ruin and a walkable approach. All reads and writes stay inside the candidate chunk. */
    static int grade(World world, BlockPos center) {
        int high = 0, low = 256, minFloor = 0, maxFloor = 256;
        int[][] elevations = new int[13][13];
        for (int x = -SHADE; x <= SHADE; ++x) for (int z = -SHADE; z <= SHADE; ++z) {
            BlockPos foot = surface(world, center.add(x, 0, z));
            if (foot == null) return -1;
            elevations[x + SHADE][z + SHADE] = foot.getY();
            high = Math.max(high, foot.getY());
            low = Math.min(low, foot.getY());
        }
        // A terrace may shave at most two natural layers uphill and add at most three downhill.
        // Intersect this range with all six approach columns to guarantee a walkable entry.
        minFloor = Math.max(minFloor, high - 2);
        maxFloor = Math.min(maxFloor, low + 3);
        for (int x = -1; x <= 1; ++x) for (int z = ENTRY; z <= ENTRY + 1; ++z) {
            BlockPos foot = surface(world, center.add(x, 0, z));
            if (foot == null) return -1;
            minFloor = Math.max(minFloor, foot.getY() - 1);
            maxFloor = Math.min(maxFloor, foot.getY() + 1);
        }
        if (minFloor > maxFloor || minFloor + 8 >= world.getActualHeight()) return -1;
        int floor = Math.min(high, maxFloor);
        for (int x = -1; x <= 1; ++x) for (int z = ENTRY; z <= ENTRY + 1; ++z)
            for (int y = floor + 1; y <= floor + 3; ++y) {
                BlockPos at = center.add(x, y, z);
                // The first step may be one natural block above the main floor.
                if (y == floor + 1 && ground(world.getBlockState(at)) && world.getTileEntity(at) == null) continue;
                if (!plant(world.getBlockState(at)) || world.getTileEntity(at) != null) return -1;
            }
        for (int x = -SHADE; x <= SHADE; ++x) for (int z = -SHADE; z <= SHADE; ++z)
            for (int y = Math.min(elevations[x + SHADE][z + SHADE], floor); y <= floor + 7; ++y) {
                BlockPos at = center.add(x, y, z);
                IBlockState state = world.getBlockState(at);
                boolean terrainSlice = y <= elevations[x + SHADE][z + SHADE] && ground(state);
                if ((!plant(state) && !terrainSlice) || world.getTileEntity(at) != null) return -1;
            }
        return floor;
    }

    private static BlockPos surface(World world, BlockPos column) {
        BlockPos at = world.getHeight(column).down();
        while (at.getY() > 0 && plant(world.getBlockState(at))) at = at.down();
        if (at.getY() < 1 || !ground(world.getBlockState(at)) || world.getTileEntity(at) != null) return null;
        return at;
    }

    // Preserve all natural foundations. Stone risers fill at most a three-block gap.
    private static void shell(WorldServer world, BlockPos center, int meta) {
        Block masonry = meta == 9 ? LairDecor.PLAGUE_MOSS : LairDecor.PLAGUE_BRICK;
        Block trim = meta == 7 ? LairDecor.ABYSS_LIGHT : meta == 9 ? LairDecor.PLAGUE_CRACKED
                : meta == 6 ? LairDecor.PLAGUE_HUSK : LairDecor.PLAGUE_LIGHT;
        Block lamp = meta == 7 ? LairDecor.ABYSS_LIGHT : meta == 6 ? LairDecor.NECRO_BRAZIER
                : LairDecor.PLAGUE_LAMP;
        for (int x = -SHADE; x <= SHADE; ++x) for (int z = -SHADE; z <= SHADE; ++z) {
            BlockPos base = center.add(x,0,z);
            for (int dy = 1; dy <= 3 && base.getY() - dy > 0 && plant(world.getBlockState(base.down(dy))); ++dy)
                put(world, base.down(dy), masonry);
            put(world, base, (Math.abs(x)==5 || Math.abs(z)==5) && (x+z)%2==0 ? trim : masonry);
            for (int y = 1; y <= 7; ++y)
                if (!world.isAirBlock(base.up(y))) put(world, base.up(y), Blocks.AIR);
            boolean wall = Math.abs(x) == SHADE || Math.abs(z) == SHADE;
            boolean door = z == SHADE && Math.abs(x) <= 1;
            if (wall) {
                for (int y = door ? 4 : 1; y <= 4; ++y) {
                    if (y == 3 && Math.abs(x) == 6 && (z == -3 || z == 3)) continue;
                    put(world, base.up(y), y == 4 && (Math.abs(x) == 6 || (x & 1) == 0) ? trim : masonry);
                }
            }
            if (meta == 7 || meta == 5 && (Math.abs(x) >= 3 || Math.abs(z) >= 3))
                put(world, base.up(5), (x + z) % 4 == 0 ? trim : masonry);
            if (meta == 6 && Math.abs(x) == 6 && Math.abs(z) == 6) {
                put(world, base.up(5), masonry);
                put(world, base.up(6), trim);
                put(world, base.up(7), lamp);
            }
            if (meta == 9 && wall && !door && (x - z) % 3 == 0) put(world, base.up(5), trim);
        }
        for (int x : new int[] {-2, 2}) {
            put(world, center.add(x,2,6), lamp);
            put(world, center.add(x,1,6), trim);
        }
    }

    private static void put(WorldServer world, BlockPos at, Block block) {
        world.setBlockState(at, block.getDefaultState(), 2);
    }
}
