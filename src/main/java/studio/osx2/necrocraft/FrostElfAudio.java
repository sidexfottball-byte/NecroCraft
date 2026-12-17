package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class FrostElfAudio {
    private static final Map<String, SoundEvent> EVENTS = new LinkedHashMap<>();

    static {
        for (String cue : new String[] {"intro", "dash_warn", "dash_cast", "slash_warn", "slash_cut",
                "ring_warn", "ring_cast", "phase", "hurt", "defeat"}) {
            ResourceLocation id = new ResourceLocation(NecroCraft.ID, "frost_elf." + cue);
            EVENTS.put(cue, new SoundEvent(id).setRegistryName(id));
        }
        for (String cue : new String[] {"peg", "arc", "land", "free", "ward", "catch", "counter", "split", "break", "hurt", "fall", "intro"}) {
            String key = "trapper." + cue;
            ResourceLocation id = new ResourceLocation(NecroCraft.ID, "frost_elf." + key);
            EVENTS.put(key, new SoundEvent(id).setRegistryName(id));
        }
    }

    private FrostElfAudio() {}

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> event) {
        for (SoundEvent cue : EVENTS.values()) event.getRegistry().register(cue);
    }

    static SoundEvent sound(String cue) {
        return EVENTS.get(cue);
    }

    static void play(EntityFrostElf actor, String cue, float volume, float pitch) {
        if (actor.world.isRemote) return;
        SoundEvent event = sound(cue);
        if (event != null) actor.world.playSound(null, actor.posX, actor.posY + .85, actor.posZ,
                event, SoundCategory.HOSTILE, volume, pitch);
    }
}
