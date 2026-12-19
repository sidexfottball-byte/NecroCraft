package studio.osx2.necrocraft.nature;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import studio.osx2.necrocraft.NecroCraft;

/** Ambient nature sounds, synthesized by docs/art/nature_sounds.py. Played on the client by client/AmbientNature. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NatureSounds {
    public static final SoundEvent WIND = event("nature.wind");
    public static final SoundEvent BIRDS_FOREST = event("nature.birds.forest");
    public static final SoundEvent BIRDS_SPRUCE = event("nature.birds.spruce");

    private NatureSounds() {}

    private static SoundEvent event(String name) {
        ResourceLocation id = new ResourceLocation(NecroCraft.ID, name);
        return new SoundEvent(id).setRegistryName(id);
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(WIND, BIRDS_FOREST, BIRDS_SPRUCE);
    }
}
