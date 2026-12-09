package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeJungle;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The land of the goblins: a flat, lush green jungle (jungle trees and vines, thick fern and grass) with the small
 * works of the tribe in it ({@link GoblinSites}) and, rarely, their fortress with the king ({@link GoblinCamp}).
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinWilds extends BiomeJungle {
    private static GoblinWilds biome;

    private GoblinWilds() {
        super(false, new BiomeProperties("Goblin Wilds").setBaseHeight(.1F).setHeightVariation(.015F)
                .setTemperature(.95F).setRainfall(.9F).setWaterColor(0x3f9f5a));
        setRegistryName(NecroCraft.ID, "goblin_wilds");
        // Flat country is walked across, so the trees stand further apart than in a vanilla jungle.
        decorator.treesPerChunk = 5;
        decorator.grassPerChunk = 16;
        decorator.flowersPerChunk = 0;
        decorator.deadBushPerChunk = 0;
        decorator.mushroomsPerChunk = 1;
        spawnableCreatureList.clear();
        spawnableCreatureList.add(new SpawnListEntry(EntityParrot.class, 20, 1, 2));
        // The goblins do not roam the jungle: they stand at their camps, mines and posts (GoblinSites), and nowhere else.
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Biome> event) {
        biome = new GoblinWilds();
        event.getRegistry().register(biome);
    }

    static void enableGeneration() {
        BiomeDictionary.addTypes(biome, BiomeDictionary.Type.JUNGLE, BiomeDictionary.Type.LUSH, BiomeDictionary.Type.DENSE);
        BiomeManager.addBiome(BiomeManager.BiomeType.WARM, new BiomeManager.BiomeEntry(biome, 2));
        BiomeManager.addBiome(BiomeManager.BiomeType.COOL, new BiomeManager.BiomeEntry(biome, 2));
    }

    static Biome biome() { return biome; }

    private static final net.minecraft.block.state.IBlockState LOG = net.minecraft.init.Blocks.LOG.getDefaultState()
            .withProperty(net.minecraft.block.BlockOldLog.VARIANT, net.minecraft.block.BlockPlanks.EnumType.JUNGLE);
    private static final net.minecraft.block.state.IBlockState LEAF = net.minecraft.init.Blocks.LEAVES.getDefaultState()
            .withProperty(net.minecraft.block.BlockOldLeaf.VARIANT, net.minecraft.block.BlockPlanks.EnumType.JUNGLE)
            .withProperty(net.minecraft.block.BlockLeaves.CHECK_DECAY, false);

    /** Few giants, mostly small jungle trees and bushes, so that the flat country can be seen across and walked. */
    @Override public net.minecraft.world.gen.feature.WorldGenAbstractTree getRandomTreeFeature(Random random) {
        if (random.nextInt(16) == 0) return new net.minecraft.world.gen.feature.WorldGenMegaJungle(false, 10, 14, LOG, LEAF);
        if (random.nextInt(3) == 0) return new net.minecraft.world.gen.feature.WorldGenShrub(LOG, LEAF);
        return new net.minecraft.world.gen.feature.WorldGenTrees(false, 4 + random.nextInt(4), LOG, LEAF, true);
    }

    @SideOnly(Side.CLIENT)
    @Override public int getGrassColorAtPos(BlockPos pos) { return 0x3FB02A; }

    @SideOnly(Side.CLIENT)
    @Override public int getFoliageColorAtPos(BlockPos pos) { return 0x2C9A1C; }

    @Override public void decorate(World world, Random random, BlockPos chunk) {
        super.decorate(world, random, chunk);
        if (world.provider.getDimension() != 0) return;
        // The small works are built on the spot; the fortress is only noted, and built when its whole ground exists.
        GoblinSites.maybe(world, random, chunk);
        GoblinCamps.propose(world, chunk.getX() + 16, chunk.getZ() + 16);
    }
}