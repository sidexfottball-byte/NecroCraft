package studio.osx2.necrocraft.terrain;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;

/**
 * The vanilla Overworld generator with only the shape of the land replaced. Caves, ravines,
 * mineshafts, villages, strongholds, temples, monuments, mansions, ores, lakes, trees and every
 * surface block still come from vanilla (and from mods hooked into it), because only
 * {@link #setBlocksInChunk} is overridden: it lays down stone and water, nothing else.
 */
public class RealisticChunkGenerator extends ChunkGeneratorOverworld {
    private static final IBlockState STONE = Blocks.STONE.getDefaultState();
    private static final IBlockState WATER = Blocks.WATER.getDefaultState();
    private static final int SEA = RealPlaces.SEA;
    private static final int GRID = TerrainShaper.GRID, SIDE = TerrainShaper.SIDE;

    private final World world;
    private final TerrainShaper shaper;
    private final Map<Biome, Integer> codes = new IdentityHashMap<>();
    private final int[] cells = new int[GRID * GRID];
    private final int[] heights = new int[SIDE * SIDE];
    private final float[] modded = new float[256];
    private Biome[] cellBiomes;
    private int shapedX = Integer.MIN_VALUE, shapedZ = Integer.MIN_VALUE;

    public RealisticChunkGenerator(World world, long seed, boolean mapFeatures, String options) {
        super(world, seed, mapFeatures, options);
        this.world = world;
        this.shaper = new TerrainShaper(seed);
    }

    @Override
    public void setBlocksInChunk(int chunkX, int chunkZ, ChunkPrimer primer) {
        int gx = TerrainShaper.gridOrigin(chunkX), gz = TerrainShaper.gridOrigin(chunkZ);
        cellBiomes = world.getBiomeProvider().getBiomesForGeneration(cellBiomes, gx, gz, GRID, GRID);
        for (int i = 0; i < cells.length; i++) cells[i] = code(cellBiomes[i]);

        // Biomes from other mods keep the vanilla shape (and blend into the new relief at their edges).
        ChunkPrimer vanilla = null;
        int[] vanillaTop = null;
        if (TerrainShaper.needsVanilla(cells)) {
            vanilla = new ChunkPrimer();
            super.setBlocksInChunk(chunkX, chunkZ, vanilla);
            vanillaTop = new int[256];
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) vanillaTop[x + z * 16] = topSolid(vanilla, x, z);
        }

        shaper.shape(chunkX, chunkZ, cells, vanillaTop, heights, modded);
        shapedX = chunkX;
        shapedZ = chunkZ;

        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (vanilla != null && modded[x + z * 16] > 0.999F) {
                for (int y = 0; y < 256; y++) primer.setBlockState(x, y, z, vanilla.getBlockState(x, y, z));
                continue;
            }
            int top = heights[(x + 1) + (z + 1) * SIDE];
            for (int y = 0; y <= top; y++) primer.setBlockState(x, y, z, STONE);
            for (int y = top + 1; y < SEA; y++) primer.setBlockState(x, y, z, WATER);
        }
    }

    /** After vanilla has put grass, sand and the rest on top: steep cliffs show bare stone. */
    @Override
    public void replaceBiomeBlocks(int chunkX, int chunkZ, ChunkPrimer primer, Biome[] biomes) {
        super.replaceBiomeBlocks(chunkX, chunkZ, primer, biomes);
        if (chunkX != shapedX || chunkZ != shapedZ || biomes == null) return;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (modded[x + z * 16] > 0.5F || !bareCliffs(code(biomes[x + z * 16]))) continue;
            int i = (x + 1) + (z + 1) * SIDE, h = heights[i];
            if (h < SEA) continue;
            int slope = Math.max(Math.max(Math.abs(h - heights[i - 1]), Math.abs(h - heights[i + 1])),
                    Math.max(Math.abs(h - heights[i - SIDE]), Math.abs(h - heights[i + SIDE])));
            if (slope < 4) continue;
            for (int y = Math.min(255, h + 1); y >= Math.max(1, h - 6); y--) {
                Block b = primer.getBlockState(x, y, z).getBlock();
                if (b == Blocks.GRASS || b == Blocks.DIRT) primer.setBlockState(x, y, z, STONE);
            }
        }
    }

    /** Deserts, beaches, mesas and mushroom islands keep their own colours on cliffs. */
    private static boolean bareCliffs(int id) {
        switch (id) {
            case TerrainShaper.MODDED:
            case 2: case 17: case 130: case 16: case 26: case 14: case 15: case 6: case 134:
            case 37: case 38: case 39: case 165: case 166: case 167:
                return false;
            default:
                return true;
        }
    }

    private static int topSolid(ChunkPrimer primer, int x, int z) {
        for (int y = 255; y > 0; y--) {
            IBlockState s = primer.getBlockState(x, y, z);
            if (s.getBlock() != Blocks.AIR && s.getMaterial() != Material.WATER) return y;
        }
        return 0;
    }

    private int code(Biome biome) {
        Integer c = codes.get(biome);
        if (c == null) {
            ResourceLocation name = biome == null ? null : biome.getRegistryName();
            int id = biome == null ? -1 : Biome.getIdForBiome(biome);
            c = name != null && "minecraft".equals(name.getResourceDomain()) && RealPlaces.has(id) ? id : TerrainShaper.MODDED;
            codes.put(biome, c);
        }
        return c;
    }
}
