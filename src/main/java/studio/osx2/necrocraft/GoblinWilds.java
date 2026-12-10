package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.feature.WorldGenTaiga2;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The land of the goblins: slate ravines and mossy ridges with cliffside hamlets, and the small
 * works of the tribe in it ({@link GoblinSites}) and, rarely, their fortress with the king ({@link GoblinCamp}).
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinWilds extends Biome {
    private static GoblinWilds biome;

    private GoblinWilds() {
        super(new BiomeProperties("Goblin Wilds").setBaseHeight(.35F).setHeightVariation(.19F)
                .setTemperature(.72F).setRainfall(.65F).setWaterColor(0x457979));
        setRegistryName(NecroCraft.ID, "goblin_wilds");
        this.topBlock=GoblinRavine.SLATE;
        this.fillerBlock=GoblinRavine.DARK_SLATE;
        // Leave room to see the walls and the bridges from across the ravine.
        decorator.treesPerChunk = 0;
        decorator.extraTreeChance = 0;
        decorator.sandPatchesPerChunk = 0;
        decorator.gravelPatchesPerChunk = 0;
        decorator.clayPerChunk = 0;
        decorator.grassPerChunk = 0;
        decorator.flowersPerChunk = 0;
        decorator.deadBushPerChunk = 0;
        decorator.mushroomsPerChunk = 0;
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

    @Override public net.minecraft.world.biome.BiomeDecorator createBiomeDecorator() {
        return getModdedBiomeDecorator(new net.minecraft.world.biome.BiomeDecorator() {
            @Override protected void generateOres(World w, Random random) {
                // Preserve deposits and RNG, but make pockets exposed on the cliff face part of the slate.
                dirtGen = new net.minecraft.world.gen.feature.WorldGenMinable(GoblinRavine.SLATE,chunkProviderSettings.dirtSize);
                graniteGen = new net.minecraft.world.gen.feature.WorldGenMinable(GoblinRavine.DARK_SLATE,chunkProviderSettings.graniteSize);
                dioriteGen = new net.minecraft.world.gen.feature.WorldGenMinable(GoblinRavine.SLATE,chunkProviderSettings.dioriteSize);
                gravelOreGen = new net.minecraft.world.gen.feature.WorldGenMinable(GoblinRavine.SCREE,chunkProviderSettings.gravelSize);
                super.generateOres(w,random);
            }
        });
    }

    @Override public net.minecraft.world.gen.feature.WorldGenAbstractTree getRandomTreeFeature(Random random) {
        return new WorldGenTaiga2(false);
    }

    @Override public void genTerrainBlocks(World w, Random random, ChunkPrimer primer, int x, int z, double noise) {
        super.genTerrainBlocks(w, random, primer, x, z, noise);
        GoblinRavine.cutTerrain(w, primer, x, z, noise);
    }

    @SideOnly(Side.CLIENT)
    @Override public int getGrassColorAtPos(BlockPos pos) { return GoblinRavine.grass(pos); }

    @SideOnly(Side.CLIENT)
    @Override public int getFoliageColorAtPos(BlockPos pos) { return 0x416249; }

    @Override public void decorate(World world, Random random, BlockPos chunk) {
        super.decorate(world, random, chunk);
        if (world.provider.getDimension() != 0) return;
        // The small works are built on the spot; the fortress is only noted, and built when its whole ground exists.
        int x=chunk.getX()+16, z=chunk.getZ()+16;
        GoblinCliffHamlet.propose(world,x,z);
        // the old fortress camp no longer rises out of the wilds by itself; /necro_goblins camp still builds one on purpose
        if (!GoblinCliffHamlet.reserved(world,x,z)) GoblinSites.maybe(world, random, chunk);
    }
}