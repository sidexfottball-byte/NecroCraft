package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import studio.osx2.necrocraft.NecroCraftConfig;
import studio.osx2.necrocraft.terrain.RealisticChunkGenerator;
import studio.osx2.necrocraft.terrain.TerrainNoise;

/**
 * Trees and plants of the real places. Hooks the vanilla biome decorator: where a biome has a plan of its own,
 * the vanilla tree pass is replaced by {@link Flora#tree} (which still hands back vanilla trees for part of the
 * forest), and {@link Flora#extras} adds groves after the vanilla decoration. Biomes without a plan
 * (Roofed Forest, savannas, plains, deserts, mesas, swamps, modded biomes) are left exactly as they were.
 */
public final class NatureDecor {
    private NatureDecor() {}

    /** Call in pre-init. */
    public static void register() {
        MinecraftForge.TERRAIN_GEN_BUS.register(TreePass.class);
        MinecraftForge.EVENT_BUS.register(Extras.class);
    }

    private static TerrainNoise noise;
    private static long noiseSeed;

    /** Seeded low-frequency noise for patches (groves, clearings), shared by the plans. */
    static TerrainNoise noise(World world) {
        long seed = world.getSeed() ^ 0x5EED_F10AL;
        if (noise == null || noiseSeed != seed) { noise = new TerrainNoise(seed); noiseSeed = seed; }
        return noise;
    }

    /** The vanilla biome id of the chunk being decorated, or -1 when its biome is not vanilla or flora is off here. */
    static int biomeId(World world, BlockPos chunkMin) {
        if (world.isRemote || world.provider.getDimension() != 0 || !NecroCraftConfig.REALISTIC_FLORA.enabled) return -1;
        if (!NecroCraftConfig.REALISTIC_FLORA.inVanillaTerrainWorlds) {
            if (!(world.getChunkProvider() instanceof ChunkProviderServer)) return -1;
            if (!(((ChunkProviderServer) world.getChunkProvider()).chunkGenerator instanceof RealisticChunkGenerator)) return -1;
        }
        Biome biome = world.getBiome(chunkMin.add(16, 0, 16));
        ResourceLocation name = biome.getRegistryName();
        if (name == null || !"minecraft".equals(name.getResourceDomain())) return -1;
        return Biome.getIdForBiome(biome);
    }

    public static final class TreePass {
        private TreePass() {}

        @SubscribeEvent
        public static void trees(DecorateBiomeEvent.Decorate event) {
            if (event.getType() != DecorateBiomeEvent.Decorate.EventType.TREE) return;
            World world = event.getWorld();
            BlockPos min = event.getChunkPos().getBlock(0, 0, 0);
            int id = biomeId(world, min);
            if (id < 0 || !Flora.replacesTrees(id)) return;
            event.setResult(Event.Result.DENY);
            Biome biome = world.getBiome(min.add(16, 0, 16));
            Random rand = event.getRand();
            int count = biome.decorator.treesPerChunk;
            if (rand.nextFloat() < biome.decorator.extraTreeChance) count++;
            count = Flora.treeCount(id, count, world, min);
            for (int i = 0; i < count; i++) {
                BlockPos at = world.getHeight(min.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
                WorldGenAbstractTree tree = Flora.tree(id, biome, world, rand, at);
                if (tree == null) continue;
                tree.setDecorationDefaults();
                if (tree.generate(world, rand, at)) tree.generateSaplings(world, rand, at);
            }
        }
    }

    public static final class Extras {
        private Extras() {}

        @SubscribeEvent
        public static void extras(DecorateBiomeEvent.Post event) {
            World world = event.getWorld();
            BlockPos min = event.getChunkPos().getBlock(0, 0, 0);
            int id = biomeId(world, min);
            if (id < 0) return;
            Flora.extras(id, world.getBiome(min.add(16, 0, 16)), world, event.getRand(), min);
        }
    }
}
