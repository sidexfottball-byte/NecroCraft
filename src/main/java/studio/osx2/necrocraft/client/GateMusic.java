package studio.osx2.necrocraft.client;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.MusicTicker;
import net.minecraft.entity.Entity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.SoundLoadEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntityGoblin;
import studio.osx2.necrocraft.EntityGoblinKing;
import studio.osx2.necrocraft.EntityIgris;
import studio.osx2.necrocraft.EntityNecromancer;
import studio.osx2.necrocraft.EntitySpiderQueen;
import studio.osx2.necrocraft.QueenVariant;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.NecroSounds;

/**
 * The music of the mod's places, chosen from what the client already sees: the dark of an empty hall and the drums of a
 * fight behind a gate, Igris's own theme once he is on his feet, the penalty zone, the lairs of the three other queens,
 * the necromancer's tower and the goblins at peace and at war. The first queen's lair has its own (LairMusic).
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class GateMusic {
    private static final int GATES = 7742, PENALTY = 7741;
    private static final float QUIET = .001F;
    private static final Map<SoundEvent, Track> TRACKS = new LinkedHashMap<>();
    private static SoundEvent playing;
    private static Object world;

    private GateMusic() {}

    private static SoundEvent choose(Minecraft mc) {
        if (LairMusic.inAdaptiveLair()) return null;
        if (NecroSounds.inIgrisRoom(mc.player)) return NecroSounds.IGRIS_ROOM;
        boolean throne = false;
        for (Entity entity : mc.world.loadedEntityList) {
            // The Grand Marshal fights to the same theme; while he kneels the hall is still.
            if (entity instanceof studio.osx2.necrocraft.EntityBellion && entity.isEntityAlive() && !((studio.osx2.necrocraft.EntityBellion) entity).serves()) {
                if (((studio.osx2.necrocraft.EntityBellion) entity).kneeling()) throne |= entity.getDistanceSq(mc.player) < 90 * 90;
                else if (entity.getDistanceSq(mc.player) < 45 * 45) return NecroSounds.IGRIS_THEME;
            }
            if (!(entity instanceof EntityIgris) || !entity.isEntityAlive() || ((EntityIgris) entity).serves()) continue;
            double distance = entity.getDistanceSq(mc.player);
            if (((EntityIgris) entity).enthroned()) throne |= distance < 70 * 70;
            // In a gate, the entrance and cleared halls control Igris music. Outside, retain his original theme.
            else if (mc.world.provider.getDimension() != GATES && distance < 40 * 40) return NecroSounds.IGRIS_THEME;
        }
        if (mc.world.provider.getDimension() == PENALTY) return NecroSounds.PENALTY;
        if (mc.world.provider.getDimension() != GATES) return abroad(mc);
        return !throne && System.currentTimeMillis() < NecroSounds.fightUntil ? NecroSounds.BATTLE : NecroSounds.AMBIENT;
    }
    /** Outside the dimensions of the System: a queen's lair, the tower or a goblin camp close by. */
    private static SoundEvent abroad(Minecraft mc) {
        double queen = Double.MAX_VALUE, necromancer = Double.MAX_VALUE;
        int goblins = 0, angry = 0;
        boolean king = false;
        for (Entity entity : mc.world.loadedEntityList) {
            if (!entity.isEntityAlive()) continue;
            double distance = entity.getDistanceSq(mc.player);
            if (entity instanceof EntitySpiderQueen) {
                EntitySpiderQueen one = (EntitySpiderQueen) entity;
                // Crimson and Green use authored dungeon scores. Summoned servants don't start a score.
                if (!one.isSummonedQueen() && one.variant() != QueenVariant.CRIMSON && one.variant() != QueenVariant.PLAGUE)
                    queen = Math.min(queen, distance);
            } else if (entity instanceof EntityNecromancer) {
                if (!((EntityNecromancer) entity).isShadow()) necromancer = Math.min(necromancer, distance);
            }
            else if (entity instanceof EntityGoblin && distance < 32 * 32 && SquadClient.find(entity.getUniqueID()) == null) {
                goblins++;
                if (((EntityGoblin) entity).alert()) angry++;
                king |= entity instanceof EntityGoblinKing;
            }
        }
        if (queen < 64 * 64) return queen < 24 * 24 ? NecroSounds.QUEEN_FIGHT : NecroSounds.QUEEN_DEPTHS;
        if (necromancer < 40 * 40) return NecroSounds.TOWER;
        // One or two goblins are company, not a tribe.
        if (goblins >= 4 || king) return angry >= 2 ? NecroSounds.GOBLIN_WAR : NecroSounds.GOBLIN_CAMP;
        return null;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (world != mc.world) {
            stop(mc);
            NecroSounds.clearRoomMusic();
            world = mc.world;
        }
        if (mc.world == null || mc.player == null || mc.isGamePaused()) return;
        if (mc.gameSettings.getSoundLevel(SoundCategory.MASTER) <= 0 || mc.gameSettings.getSoundLevel(SoundCategory.MUSIC) <= 0) {
            stop(mc);
            return;
        }
        if (mc.player.ticksExisted % 5 == 0) {
            SoundEvent next = choose(mc);
            if (next != null && playing == null)
                for (MusicTicker.MusicType vanilla : MusicTicker.MusicType.values())
                    mc.getSoundHandler().stop(vanilla.getMusicLocation().getSoundName().toString(), SoundCategory.MUSIC);
            playing = next;
        }
        TRACKS.values().removeIf(Track::isDonePlaying);
        for (Track track : TRACKS.values()) track.target = 0;
        if (playing == null) return;
        float level = playing == NecroSounds.IGRIS_THEME || playing == NecroSounds.IGRIS_ROOM ? .65F
                : playing == NecroSounds.BATTLE || playing == NecroSounds.GOBLIN_WAR || playing == NecroSounds.QUEEN_FIGHT ? .5F : .45F;
        TRACKS.computeIfAbsent(playing, sound -> {
            Track track = new Track(sound);
            mc.getSoundHandler().playSound(track);
            return track;
        }).target = level;
    }

    private static void stop(Minecraft mc) {
        for (Track track : TRACKS.values()) mc.getSoundHandler().stopSound(track);
        TRACKS.clear();
        playing = null;
    }

    @SubscribeEvent
    public static void suppressVanillaMusic(PlaySoundEvent event) {
        ISound sound = event.getResultSound();
        if (playing != null && sound != null && sound.getCategory() == SoundCategory.MUSIC
                && "minecraft".equals(sound.getSoundLocation().getResourceDomain())) event.setResultSound(null);
    }

    @SubscribeEvent
    public static void onSoundReload(SoundLoadEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> stop(mc));
    }

    private static final class Track extends MovingSound {
        private float target = QUIET;

        Track(SoundEvent sound) {
            super(sound, SoundCategory.MUSIC);
            attenuationType = AttenuationType.NONE;
            repeat = true;
            repeatDelay = 0;
            volume = QUIET * 20;
        }

        @Override public void update() {
            volume += Math.max(-.03F, Math.min(.04F, target - volume));
            donePlaying = target == 0 && volume <= .005F;
        }
    }
}
