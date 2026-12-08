package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** The land of the goblins: rough olive woodland with their camps in it. Only in newly explored country. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinWilds extends Biome {
    private static GoblinWilds biome;

    private GoblinWilds() {
        super(new BiomeProperties("Goblin Wilds").setBaseHeight(.12F).setHeightVariation(.12F)
                .setTemperature(.6F).setRainfall(.6F).setWaterColor(0x6f8f4a));
        setRegistryName(NecroCraft.ID, "goblin_wilds");
        decorator.treesPerChunk = 3;
        decorator.grassPerChunk = 6;
        decorator.deadBushPerChunk = 2;
        decorator.mushroomsPerChunk = 1;
        decorator.flowersPerChunk = 0;
        spawnableCreatureList.clear();
        spawnableMonsterList.add(new SpawnListEntry(EntityGoblinGatherer.class, 40, 1, 2));
        spawnableMonsterList.add(new SpawnListEntry(EntityGoblinWarrior.class, 40, 1, 2));
        spawnableMonsterList.add(new SpawnListEntry(EntityGoblinTrapper.class, 20, 1, 1));
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Biome> event) {
        biome = new GoblinWilds();
        event.getRegistry().register(biome);
    }

    static void enableGeneration() {
        BiomeDictionary.addTypes(biome, BiomeDictionary.Type.FOREST, BiomeDictionary.Type.SPARSE);
        BiomeManager.addBiome(BiomeManager.BiomeType.WARM, new BiomeManager.BiomeEntry(biome, 9));
        BiomeManager.addBiome(BiomeManager.BiomeType.COOL, new BiomeManager.BiomeEntry(biome, 9));
    }

    static Biome biome() { return biome; }

    @SideOnly(Side.CLIENT)
    @Override public int getGrassColorAtPos(BlockPos pos) { return 0x7C8A35; }

    @SideOnly(Side.CLIENT)
    @Override public int getFoliageColorAtPos(BlockPos pos) { return 0x5C6E24; }

    @Override public void decorate(World world, Random random, BlockPos chunk) {
        super.decorate(world, random, chunk);
        // A camp is wider than what is ready now: the spot is only noted, and built when its whole ground exists.
        if (world.provider.getDimension() == 0) GoblinCamps.propose(world, chunk.getX() + 16, chunk.getZ() + 16);
    }
}
