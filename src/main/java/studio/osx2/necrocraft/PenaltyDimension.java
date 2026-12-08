package studio.osx2.necrocraft;

import java.util.Collections;
import java.util.List;
import net.minecraft.block.BlockSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** The penalty zone: an endless red desert under a starless sky, a world of its own. */
public final class PenaltyDimension extends WorldProvider {
    @Override public DimensionType getDimensionType() { return PenaltyZone.type; }

    @Override protected void init() {
        biomeProvider = new BiomeProviderSingle(Biomes.DESERT);
        hasSkyLight = false;
    }

    @Override protected void generateLightBrightnessTable() {
        // A dim glow everywhere: there is no sun and no torch, but the sand must be readable.
        for (int level = 0; level <= 15; level++) {
            float dark = 1F - level / 15F;
            lightBrightnessTable[level] = (1F - dark) / (dark * 3F + 1F) * .55F + .45F;
        }
    }

    @Override public IChunkGenerator createChunkGenerator() { return new Desert(world); }
    @Override public float calculateCelestialAngle(long time, float partial) { return .5F; }
    @Override public boolean isSurfaceWorld() { return false; }
    @Override public boolean canRespawnHere() { return false; }
    @Override public boolean canCoordinateBeSpawn(int x, int z) { return false; }

    @SideOnly(Side.CLIENT) @Override public Vec3d getFogColor(float angle, float partial) { return new Vec3d(.28, .05, .04); }
    @SideOnly(Side.CLIENT) @Override public boolean doesXZShowFog(int x, int z) { return true; }

    /** Height of the top sand block; the dunes are the same formula everywhere. */
    static int surface(int x, int z) { return 63 + (int) Math.round(2.5 * Math.sin(x * .045) * Math.cos(z * .037)); }

    private static final class Desert implements IChunkGenerator {
        private final World world;

        Desert(World world) { this.world = world; }

        @Override public Chunk generateChunk(int chunkX, int chunkZ) {
            ChunkPrimer primer = new ChunkPrimer();
            IBlockState sand = Blocks.SAND.getDefaultState().withProperty(BlockSand.VARIANT, BlockSand.EnumType.RED_SAND);
            IBlockState rock = Blocks.RED_SANDSTONE.getDefaultState();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int wx = chunkX * 16 + x, wz = chunkZ * 16 + z, top = surface(wx, wz);
                primer.setBlockState(x, 0, z, Blocks.BEDROCK.getDefaultState());
                for (int y = 1; y <= top; y++) primer.setBlockState(x, y, z, y > top - 3 ? sand : rock);
                // Broken black pillars, to take cover behind.
                if (Math.floorMod(wx, 19) < 2 && Math.floorMod(wz, 23) < 2) {
                    int height = 2 + Math.floorMod(Math.floorDiv(wx, 19) * 7 + Math.floorDiv(wz, 23) * 13, 5);
                    for (int y = 1; y <= height; y++) primer.setBlockState(x, top + y, z, Blocks.OBSIDIAN.getDefaultState());
                }
            }
            Chunk chunk = new Chunk(world, primer, chunkX, chunkZ);
            byte[] biomes = chunk.getBiomeArray();
            java.util.Arrays.fill(biomes, (byte) Biome.getIdForBiome(Biomes.DESERT));
            chunk.generateSkylightMap();
            return chunk;
        }

        @Override public void populate(int x, int z) {}
        @Override public boolean generateStructures(Chunk chunk, int x, int z) { return false; }
        @Override public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, BlockPos pos) { return Collections.emptyList(); }
        @Override public BlockPos getNearestStructurePos(World worldIn, String name, BlockPos position, boolean unexplored) { return null; }
        @Override public void recreateStructures(Chunk chunk, int x, int z) {}
        @Override public boolean isInsideStructure(World worldIn, String name, BlockPos pos) { return false; }
    }
}
