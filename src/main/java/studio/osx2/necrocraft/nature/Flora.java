package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import studio.osx2.necrocraft.nature.BlockMapleLeaves.Color;
import studio.osx2.necrocraft.terrain.TerrainNoise;

/**
 * Which trees grow in which vanilla biome (by id), matching the real place each biome is modelled on
 * (see terrain/RealPlaces). Roofed Forest (Aokigahara, Yakushima), the savannas, plains, deserts, mesas,
 * swamps, jungles other than Jungle M, and every modded biome keep their vanilla vegetation.
 */
final class Flora {
    private Flora() {}

    // Thin white spruces of the boreal forest and old 2x2 Sitka-like giants.
    static final WorldGenGiantSpruce BOREAL = new WorldGenGiantSpruce(18, 30, false);
    static final WorldGenGiantSpruce BOREAL_GIANT = new WorldGenGiantSpruce(28, 40, true);
    static final WorldGenGiantSpruce SITKA = new WorldGenGiantSpruce(34, 50, true);
    static final WorldGenGiantSpruce ALPINE = new WorldGenGiantSpruce(13, 22, false);
    static final WorldGenRedwood REDWOOD = new WorldGenRedwood(true, 40, 58);
    static final WorldGenRedwood YOUNG_REDWOOD = new WorldGenRedwood(false, 22, 32);
    static final WorldGenMaple MOMIJI_RED = new WorldGenMaple(false, Color.RED, false);
    static final WorldGenMaple MOMIJI_ORANGE = new WorldGenMaple(false, Color.ORANGE, false);
    static final WorldGenMaple SUGAR_ORANGE = new WorldGenMaple(false, Color.ORANGE, true);
    static final WorldGenMaple SUGAR_RED = new WorldGenMaple(false, Color.RED, true);
    static final WorldGenTallHardwood POPLAR = new WorldGenTallHardwood();
    static final WorldGenBambooGrove GROVE = new WorldGenBambooGrove(34, 5);
    static final WorldGenBambooGrove THICKET = new WorldGenBambooGrove(14, 3);

    static boolean replacesTrees(int id) {
        switch (id) {
            case 5: case 19: case 133:          // Taiga: Ontario, Algonquin, the Yukon
            case 30: case 31: case 158:         // Cold Taiga: the snowy north of Canada
            case 32: case 33:                   // Mega Taiga: the Olympic rainforest, the Cascades
            case 160: case 161:                 // Redwood National Park, Mount Rainier
            case 3: case 34: case 20: case 131: // the Rockies, Banff, the Front Range, Yosemite
            case 4: case 18:                    // the Great Smoky Mountains, the Blue Ridge
            case 27: case 28: case 155: case 156: // Vermont, New Hampshire, the Laurentians
            case 132:                           // Biei, Hokkaido
            case 162:                           // the Japanese Alps
                return true;
            default:
                return false;
        }
    }

    /** How many trees, starting from the vanilla count for the chunk. */
    static int treeCount(int id, int vanilla, World world, BlockPos min) {
        switch (id) {
            case 32: case 33: return Math.max(1, vanilla * 2 / 3);   // giants need room
            case 160: case 161: return Math.max(2, vanilla * 2 / 3);
            case 3: case 34: case 20: case 131: case 162: return Math.max(1, vanilla);
            case 5: case 19: case 133: case 30: case 31: case 158: return Math.max(1, vanilla * 3 / 4);
            default: return vanilla;
        }
    }

    /** The tree to grow at a spot, or null for none. Returning the biome's own feature keeps a vanilla share. */
    static WorldGenAbstractTree tree(int id, Biome biome, World world, Random rand, BlockPos at) {
        int r = rand.nextInt(100);
        switch (id) {
            case 32: case 33:
                return r < 40 ? SITKA : r < 60 ? BOREAL : biome.getRandomTreeFeature(rand);
            case 160: case 161:
                return r < 50 ? REDWOOD : r < 70 ? YOUNG_REDWOOD : r < 85 ? BOREAL : biome.getRandomTreeFeature(rand);
            case 131: // Yosemite: a giant sequoia now and then among the pines
                return r < 6 ? REDWOOD : r < 50 ? ALPINE : biome.getRandomTreeFeature(rand);
            case 3: case 34: case 20:
                return r < 55 ? ALPINE : biome.getRandomTreeFeature(rand);
            case 4: case 18:
                return r < 35 ? POPLAR : biome.getRandomTreeFeature(rand);
            case 27: case 28: case 155: case 156: // birch with sugar maples in autumn colours
                return r < 25 ? SUGAR_ORANGE : r < 35 ? SUGAR_RED : biome.getRandomTreeFeature(rand);
            case 132:
                return r < 25 ? MOMIJI_RED : r < 40 ? MOMIJI_ORANGE : biome.getRandomTreeFeature(rand);
            case 162:
                return r < 25 ? MOMIJI_RED : r < 35 ? MOMIJI_ORANGE : r < 75 ? ALPINE : biome.getRandomTreeFeature(rand);
            default:   // all spruce taigas
                return r < 55 ? BOREAL : r < 70 ? BOREAL_GIANT : biome.getRandomTreeFeature(rand);
        }
    }

    /** Groves and plants added after the vanilla decoration. */
    static void extras(int id, Biome biome, World world, Random rand, BlockPos min) {
        TerrainNoise n = NatureDecor.noise(world);
        switch (id) {
            case 12: {
                // Ice Plains: the taiga edge of the Northwest Territories. Spruce forest on the flat in wide patches,
                // open snowy tundra between them - snowy taiga on level ground, not only in the mountains.
                double patch = n.unit(TerrainNoise.MASK, min.getX() + 8, min.getZ() + 8, 420, 3);
                int trees = patch > 0.62 ? 7 : patch > 0.5 ? 3 : patch > 0.42 ? 1 : 0;
                for (int i = 0; i < trees; i++) {
                    WorldGenAbstractTree tree = rand.nextInt(4) == 0 ? biome.getRandomTreeFeature(rand) : BOREAL;
                    plant(world, rand, min, tree);
                }
                break;
            }
            case 13: {
                // Mount Fuji: maple woods and bamboo on the lower slopes, bare snow above.
                for (int i = 0; i < 3; i++) {
                    BlockPos at = spot(world, rand, min);
                    if (at.getY() > 100 || rand.nextInt(3) == 0) continue;
                    WorldGenAbstractTree tree = rand.nextInt(3) == 0 ? MOMIJI_ORANGE : MOMIJI_RED;
                    tree.setDecorationDefaults();
                    tree.generate(world, rand, at);
                }
                grove(world, rand, min, 90, 4);
                break;
            }
            case 132: grove(world, rand, min, 200, 10); break;   // Biei: small thickets
            case 162: grove(world, rand, min, 110, 6); break;    // Japanese Alps: groves in the valleys
            case 149: {                                          // Jungle M, Iriomote: bamboo everywhere
                if (rand.nextInt(2) == 0) GROVE.generate(world, rand, spot(world, rand, min));
                if (rand.nextInt(2) == 0) THICKET.generate(world, rand, spot(world, rand, min));
                break;
            }
            default:
        }
    }

    /** A grove once per {@code oneIn} chunks on average, only below {@code maxY}. */
    private static void grove(World world, Random rand, BlockPos min, int maxY, int oneIn) {
        if (rand.nextInt(oneIn) != 0) return;
        BlockPos at = spot(world, rand, min);
        if (at.getY() <= maxY) (rand.nextInt(3) == 0 ? THICKET : GROVE).generate(world, rand, at);
    }

    private static BlockPos spot(World world, Random rand, BlockPos min) {
        return world.getHeight(min.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
    }

    private static void plant(World world, Random rand, BlockPos min, WorldGenAbstractTree tree) {
        BlockPos at = spot(world, rand, min);
        tree.setDecorationDefaults();
        tree.generate(world, rand, at);
    }
}
