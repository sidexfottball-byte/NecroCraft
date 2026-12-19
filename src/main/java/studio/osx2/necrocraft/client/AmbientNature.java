package studio.osx2.necrocraft.client;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeForest;
import net.minecraft.world.biome.BiomeTaiga;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.NecroCraftConfig;
import studio.osx2.necrocraft.nature.NatureSounds;

/**
 * Occasional sounds of the open Overworld: wind that grows with altitude in the mountains (and in storms), and
 * birdsong by day in spruce forests and ordinary forests - silent at night, in the rain and underground.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class AmbientNature {
    private static final Random RAND = new Random();
    private static int windIn = 100, birdsIn = 200;

    private AmbientNature() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        EntityPlayer player = mc.player;
        if (world == null || player == null || mc.isGamePaused() || !NecroCraftConfig.AMBIENT_SOUNDS.enabled) return;
        if (world.provider.getDimension() != 0) return;
        BlockPos pos = new BlockPos(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        boolean outside = world.getLightFor(EnumSkyBlock.SKY, pos) >= 8;
        if (--windIn <= 0) windIn = wind(mc, world, player, pos, outside);
        if (--birdsIn <= 0) birdsIn = birds(mc, world, player, pos, outside);
    }

    /** Wind from about y 85 upwards, louder the higher you stand and when it storms. Returns ticks until the next try. */
    private static int wind(Minecraft mc, World world, EntityPlayer player, BlockPos pos, boolean outside) {
        double y = player.posY;
        float rain = world.getRainStrength(1), thunder = world.getThunderStrength(1);
        double start = 92 - 10 * thunder;
        if (!outside || y < start) return 60;
        double a = Math.min(1, (y - start) / 70);
        float volume = (float) ((0.18 + 0.6 * a) * (1 + 0.5 * rain + 0.4 * thunder) * NecroCraftConfig.AMBIENT_SOUNDS.windVolume / 100.0);
        if (volume <= 0.01F) return 100;
        play(mc, NatureSounds.WIND, player, 3, 1, Math.min(1.6F, volume), 0.85F + RAND.nextFloat() * 0.3F);
        // Each gust lasts 9 s with long fades: high up they overlap into a steady wind, lower down they come and go.
        return 150 + RAND.nextInt(30) + (int) ((1 - a) * RAND.nextInt(400));
    }

    private static int birds(Minecraft mc, World world, EntityPlayer player, BlockPos pos, boolean outside) {
        long time = world.getWorldTime() % 24000;
        boolean dawn = time >= 23000 || time < 2000;
        boolean day = dawn || time < 12300;
        if (!day || !outside || world.getRainStrength(1) > 0.2F || player.posY < world.getSeaLevel() - 4) return 200;
        Biome biome = world.getBiome(pos);
        SoundEvent song;
        if (biome instanceof BiomeTaiga) song = NatureSounds.BIRDS_SPRUCE;
        else if (biome instanceof BiomeForest || isForest(biome)) song = NatureSounds.BIRDS_FOREST;
        else return 200;
        float volume = (float) (0.55 * NecroCraftConfig.AMBIENT_SOUNDS.birdVolume / 100.0);
        if (volume > 0.01F) play(mc, song, player, 6 + RAND.nextInt(8), 4 + RAND.nextInt(8), Math.min(1, volume), 0.92F + RAND.nextFloat() * 0.16F);
        int pause = 220 + RAND.nextInt(500);
        return dawn ? pause / 2 : pause;
    }

    /** Vanilla and modded forest-like biomes that are not BiomeForest: wooded hills, jungle edges and the like. */
    private static boolean isForest(Biome biome) {
        return biome.decorator.treesPerChunk >= 5 && biome.getRainfall() >= 0.6F && biome.getDefaultTemperature() >= 0.3F;
    }

    private static void play(Minecraft mc, SoundEvent sound, EntityPlayer player, int distance, int up, float volume, float pitch) {
        double angle = RAND.nextDouble() * Math.PI * 2;
        float x = (float) (player.posX + Math.cos(angle) * distance);
        float z = (float) (player.posZ + Math.sin(angle) * distance);
        float y = (float) (player.posY + up);
        mc.getSoundHandler().playSound(new PositionedSoundRecord(sound, SoundCategory.AMBIENT, volume, pitch, x, y, z));
    }
}
