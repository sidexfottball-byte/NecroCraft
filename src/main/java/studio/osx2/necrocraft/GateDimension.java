package studio.osx2.necrocraft;

import java.util.Collections;
import java.util.List;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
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

/** The other side of the gates: nothing but darkness, with each dungeon built in it far from the others. */
public final class GateDimension extends WorldProvider {
    @Override public DimensionType getDimensionType() { return GateSystem.type; }

    @Override protected void init() {
        biomeProvider = new BiomeProviderSingle(Biomes.VOID);
        hasSkyLight = false;
    }

    @Override protected void generateLightBrightnessTable() {
        for (int level = 0; level <= 15; level++) {
            float dark = 1F - level / 15F;
            lightBrightnessTable[level] = (1F - dark) / (dark * 3F + 1F) * .75F + .25F;
        }
    }

    @Override public IChunkGenerator createChunkGenerator() { return new Nothing(world); }
    @Override public float calculateCelestialAngle(long time, float partial) { return .5F; }
    @Override public boolean isSurfaceWorld() { return false; }
    @Override public boolean canRespawnHere() { return false; }
    @Override public boolean canCoordinateBeSpawn(int x, int z) { return false; }

    @SideOnly(Side.CLIENT) @Override public Vec3d getFogColor(float angle, float partial) { return new Vec3d(.04, .02, .09); }

    private static final class Nothing implements IChunkGenerator {
        private final World world;

        Nothing(World world) { this.world = world; }

        @Override public Chunk generateChunk(int x, int z) {
            Chunk chunk = new Chunk(world, new ChunkPrimer(), x, z);
            java.util.Arrays.fill(chunk.getBiomeArray(), (byte) Biome.getIdForBiome(Biomes.VOID));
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
