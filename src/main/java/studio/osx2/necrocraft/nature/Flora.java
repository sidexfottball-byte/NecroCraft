package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import studio.osx2.necrocraft.terrain.TerrainNoise;

/** Which trees grow in which vanilla biome (by id), matching the real place each biome is modelled on. */
final class Flora {
    private Flora() {}

    // Thin white spruces of the boreal forest and old 2x2 Sitka-like giants.
    static final WorldGenGiantSpruce BOREAL = new WorldGenGiantSpruce(18, 30, false);
    static final WorldGenGiantSpruce BOREAL_GIANT = new WorldGenGiantSpruce(28, 40, true);
    static final WorldGenGiantSpruce SITKA = new WorldGenGiantSpruce(34, 50, true);
    static final WorldGenGiantSpruce ALPINE = new WorldGenGiantSpruce(13, 22, false);

    static boolean replacesTrees(int id) {
        switch (id) {
            case 5: case 19: case 133:          // Taiga: Ontario, Algonquin, the Yukon
            case 30: case 31: case 158:         // Cold Taiga: the snowy north of Canada
            case 32: case 33:                   // Mega Taiga: the Olympic rainforest, the Cascades
                return true;
            default:
                return false;
        }
    }

    /** How many trees, starting from the vanilla count for the chunk. */
    static int treeCount(int id, int vanilla, World world, BlockPos min) {
        switch (id) {
            case 32: case 33: return Math.max(1, vanilla * 2 / 3);   // giants need room
            default: return Math.max(1, vanilla * 3 / 4);
        }
    }

    /** The tree to grow at a spot, or null for none. Returning the biome's own feature keeps a vanilla share. */
    static WorldGenAbstractTree tree(int id, Biome biome, World world, Random rand, BlockPos at) {
        int r = rand.nextInt(100);
        switch (id) {
            case 32: case 33:
                return r < 40 ? SITKA : r < 60 ? BOREAL : biome.getRandomTreeFeature(rand);
            default:   // all spruce taigas
                return r < 55 ? BOREAL : r < 70 ? BOREAL_GIANT : biome.getRandomTreeFeature(rand);
        }
    }

    /** Groves and plants added after the vanilla decoration. */
    static void extras(int id, Biome biome, World world, Random rand, BlockPos min) {
        if (id == 12) {
            // Ice Plains: the taiga edge of the Northwest Territories. Spruce forest on the flat in wide patches,
            // open snowy tundra between them - snowy taiga on level ground, not only in the mountains.
            TerrainNoise n = NatureDecor.noise(world);
            double patch = n.unit(TerrainNoise.MASK, min.getX() + 8, min.getZ() + 8, 420, 3);
            int trees = patch > 0.62 ? 7 : patch > 0.5 ? 3 : patch > 0.42 ? 1 : 0;
            for (int i = 0; i < trees; i++) {
                BlockPos at = world.getHeight(min.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
                WorldGenAbstractTree tree = rand.nextInt(4) == 0 ? biome.getRandomTreeFeature(rand) : BOREAL;
                tree.setDecorationDefaults();
                tree.generate(world, rand, at);
            }
        }
    }
}
