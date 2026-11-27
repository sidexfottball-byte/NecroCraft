package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.MusicTicker;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.SoundLoadEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.LairSoundscape;
import studio.osx2.necrocraft.LairSoundscape.Scene;
import studio.osx2.necrocraft.NecroCraft;

import java.util.LinkedHashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class LairMusic {
    private static final float QUIET = .001F;
    private static WorldClient world;
    private static Scene scene = Scene.OUTSIDE;
    private static final Map<SoundEvent, Track> TRACKS = new LinkedHashMap<>();

    private LairMusic() {}

    public static void receive(int id) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            updateWorld(mc);
            Scene[] scenes = Scene.values();
            if (mc.world != null && id < scenes.length) {
                Scene next = scenes[id];
                if (scene == Scene.OUTSIDE && next != Scene.OUTSIDE) {
                    for (MusicTicker.MusicType vanilla : MusicTicker.MusicType.values()) {
                        mc.getSoundHandler().stop(vanilla.getMusicLocation().getSoundName().toString(), SoundCategory.MUSIC);
                    }
                }
                scene = next;
            }
        });
    }

    @SubscribeEvent
    public static void suppressVanillaMusic(PlaySoundEvent event) {
        if (scene != Scene.OUTSIDE && (isVanillaMusic(event.getSound()) || isVanillaMusic(event.getResultSound()))) {
            event.setResultSound(null);
        }
    }

    private static boolean isVanillaMusic(ISound sound) {
        return sound != null && sound.getCategory() == SoundCategory.MUSIC
                && "minecraft".equals(sound.getSoundLocation().getResourceDomain());
    }

    @SubscribeEvent
    public static void onSoundReload(SoundLoadEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> stopTracks(mc));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        updateWorld(mc);
        if (mc.world == null || mc.isGamePaused()) return;
        if (mc.gameSettings.getSoundLevel(SoundCategory.MASTER) <= 0
                || mc.gameSettings.getSoundLevel(SoundCategory.MUSIC) <= 0) {
            stopTracks(mc);
            return;
        }
        TRACKS.values().removeIf(Track::isDonePlaying);
        for (Track track : TRACKS.values()) track.target = 0;
        SoundEvent current = scene.music();
        if (current == null) return;
        float level = scene == Scene.VEIL ? .075F : scene.fighting() ? .57F : scene == Scene.HOLLOW ? .31F : .42F;
        TRACKS.computeIfAbsent(current, sound -> start(mc, sound)).target = level;
        if (scene.fighting()) {
            TRACKS.computeIfAbsent(LairSoundscape.DRUMS, sound -> start(mc, sound)).target =
                    scene == Scene.PERCUSSION ? .48F : QUIET;
        }
    }

    private static void updateWorld(Minecraft mc) {
        if (world == mc.world) return;
        stopTracks(mc);
        world = mc.world;
        scene = Scene.OUTSIDE;
    }

    private static void stopTracks(Minecraft mc) {
        for (Track track : TRACKS.values()) mc.getSoundHandler().stopSound(track);
        TRACKS.clear();
    }

    private static Track start(Minecraft mc, SoundEvent sound) {
        Track track = new Track(sound);
        mc.getSoundHandler().playSound(track);
        return track;
    }

    private static final class Track extends MovingSound {
        private float target = QUIET;

        Track(SoundEvent sound) {
            super(sound, SoundCategory.MUSIC);
            attenuationType = AttenuationType.NONE;
            repeat = true;
            repeatDelay = 0;
            volume = QUIET;
        }

        @Override public void update() {
            volume += Math.max(-.09F, Math.min(.09F, target - volume)) * .40F;
            donePlaying = target == 0 && volume <= .005F;
        }
    }
}
