package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.PositionedSoundRecord;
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

    private static int cueDelay;
    private static ISound cue;

    static boolean inAdaptiveLair() { return scene.adaptive(); }

    private LairMusic() {}

    public static void receive(int id) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            updateWorld(mc);
            Scene[] scenes = Scene.values();
            if (mc.world != null && id >= 0 && id < scenes.length) {
                Scene next = scenes[id];
                if (scene == Scene.OUTSIDE && next != Scene.OUTSIDE) {
                    for (MusicTicker.MusicType vanilla : MusicTicker.MusicType.values()) {
                        mc.getSoundHandler().stop(vanilla.getMusicLocation().getSoundName().toString(), SoundCategory.MUSIC);
                    }
                }
                if (next != scene) {
                    if (cue != null) {
                        mc.getSoundHandler().stopSound(cue);
                        cue = null;
                    }
                    // Heartbeats do not retrigger a cue. One quiet accent on crossing
                    // a gate or contacting an enemy, never on a timed puzzle step.
                    if (next.adaptive() && next != Scene.CRIMSON_COCOONS && (next.ambience() != scene.ambience() || next.fighting())
                            && cueDelay == 0 && mc.gameSettings.getSoundLevel(SoundCategory.MASTER) > 0
                            && mc.gameSettings.getSoundLevel(SoundCategory.AMBIENT) > 0) {
                        cue = new PositionedSoundRecord(next.cue().getSoundName(), SoundCategory.AMBIENT,
                                .29F, 1, false, 0, ISound.AttenuationType.NONE, 0, 0, 0);
                        mc.getSoundHandler().playSound(cue);
                        cueDelay = 50;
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
        if (cueDelay > 0) cueDelay--;
        if (mc.gameSettings.getSoundLevel(SoundCategory.MASTER) <= 0) {
            stopTracks(mc);
            return;
        }
        // Minecraft stops voices at zero slider volume. Drop their handles too
        // so unmuting either slider starts just that layer, even without a packet.
        TRACKS.values().removeIf(track -> {
            if (track.isDonePlaying()) return true;
            if (mc.gameSettings.getSoundLevel(track.getCategory()) > 0) {
                // A stream evicted during a crossfade no longer receives update(), so
                // isDonePlaying() alone can leave a silent handle pinned indefinitely.
                // Tolerate startup/buffering. Only the current scene may restart it below.
                if (mc.getSoundHandler().isSoundPlaying(track)) track.silentTicks = 0;
                else if (++track.silentTicks >= 20) {
                    mc.getSoundHandler().stopSound(track);
                    return true;
                }
                return false;
            }
            mc.getSoundHandler().stopSound(track);
            return true;
        });
        for (Track track : TRACKS.values()) track.target = 0;
        if (scene.adaptive() && mc.gameSettings.getSoundLevel(SoundCategory.AMBIENT) > 0)
            TRACKS.computeIfAbsent(scene.ambience(), sound -> start(mc, sound, SoundCategory.AMBIENT)).target =
                    scene == Scene.CRIMSON_COCOONS ? .37F : scene.fighting() ? .13F : .21F;
        SoundEvent current = scene.music();
        if (current == null || mc.gameSettings.getSoundLevel(SoundCategory.MUSIC) <= 0) return;
        if (scene.adaptive()) {
            TRACKS.computeIfAbsent(current, sound -> start(mc, sound, SoundCategory.MUSIC)).target =
                    scene.fighting() ? .51F : .32F;
            return; // the original Matriarch's percussion stays in her own dungeon
        }
        float level = scene == Scene.VEIL ? .075F : scene.fighting() ? .57F : scene == Scene.HOLLOW ? .31F : .42F;
        TRACKS.computeIfAbsent(current, sound -> start(mc, sound, SoundCategory.MUSIC)).target = level;
        if (scene.fighting()) {
            TRACKS.computeIfAbsent(LairSoundscape.DRUMS, sound -> start(mc, sound, SoundCategory.MUSIC)).target =
                    scene == Scene.PERCUSSION ? .48F : QUIET;
        }
    }

    private static void updateWorld(Minecraft mc) {
        if (world == mc.world) return;
        stopTracks(mc);
        cueDelay = 0;
        world = mc.world;
        scene = Scene.OUTSIDE;
    }

    private static void stopTracks(Minecraft mc) {
        for (Track track : TRACKS.values()) mc.getSoundHandler().stopSound(track);
        TRACKS.clear();
        if (cue != null) mc.getSoundHandler().stopSound(cue);
        cue = null;
    }

    private static Track start(Minecraft mc, SoundEvent sound, SoundCategory category) {
        Track track = new Track(sound, category);
        mc.getSoundHandler().playSound(track);
        return track;
    }

    private static final class Track extends MovingSound {
        private float target = QUIET;
        private int silentTicks;
        private final boolean adaptive;

        Track(SoundEvent sound, SoundCategory category) {
            super(sound, category);
            String path = sound.getSoundName().getResourcePath();
            adaptive = path.startsWith("lair.abyss_") || path.startsWith("lair.crimson_") || path.startsWith("lair.green_");
            attenuationType = AttenuationType.NONE;
            repeat = true;
            repeatDelay = 0;
            volume = QUIET;
        }

        @Override public void update() {
            if (adaptive) {
                float rate = getCategory() == SoundCategory.AMBIENT ? .014F : .025F;
                volume += Math.max(-rate, Math.min(rate, target - volume));
            } else volume += Math.max(-.09F, Math.min(.09F, target - volume)) * .40F;
            donePlaying = target == 0 && volume <= .005F;
        }
    }
}
