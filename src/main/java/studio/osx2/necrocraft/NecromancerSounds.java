package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Spatial combat cues made from original synthesis, with no vanilla sound dependencies. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NecromancerSounds {
    private static final String[] KEYS = {
            "armored", "beam_charge", "beam_fire", "beam_focus", "blink_in", "blink_out",
            "bolt_charge", "bolt_hit", "cast_burst", "cast_charge", "cleave", "cleave_finish",
            "cleave_windup", "death", "echo_burst", "echo_call", "flight_start", "flight_step",
            "hurt", "landing", "ritual", "roar", "slam", "spin", "spin_windup", "step", "stun", "summon",
            "soul_drain_charge", "soul_drain_pulse", "soul_drain_break", "crown_lamp_call", "crown_lamp_break"
    };
    private static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>();

    static {
        for (String key : KEYS) {
            ResourceLocation id = new ResourceLocation(NecroCraft.ID, "necromancer." + key);
            SOUNDS.put(key, new SoundEvent(id).setRegistryName(id));
        }
    }

    private NecromancerSounds() {}

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> event) {
        for (SoundEvent sound : SOUNDS.values()) event.getRegistry().register(sound);
    }

    public static SoundEvent event(String cue) {
        SoundEvent sound = SOUNDS.get(cue);
        if (sound == null) throw new IllegalArgumentException("Unknown Necromancer sound: " + cue);
        return sound;
    }

    public static void play(World world, BlockPos pos, String cue, float volume) {
        play(world, pos, cue, volume, 1.0F);
    }

    public static void play(World world, BlockPos pos, String cue, float volume, float pitch) {
        if (!world.isRemote) world.playSound(null, pos, event(cue), SoundCategory.HOSTILE, volume, pitch);
    }

    public static void play(World world, double x, double y, double z, String cue, float volume, float pitch) {
        if (!world.isRemote) world.playSound(null, x, y, z, event(cue), SoundCategory.HOSTILE, volume, pitch);
    }
}
