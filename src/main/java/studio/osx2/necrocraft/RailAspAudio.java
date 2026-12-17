package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Authored station-acoustic telegraphs and impacts only for the Rail Asp. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RailAspAudio {
    private static final Map<String,SoundEvent> EVENTS=new LinkedHashMap<>();
    static {
        for(String cue:new String[]{"intro","charge_warn","charge_run","snap_warn","snap_hit","tail_warn","tail_hit","hurt","fall",
                "line_warn","line_arc","echo_warn","echo_wave","plating_open"}) {
            ResourceLocation id=new ResourceLocation(NecroCraft.ID,"rail_asp."+cue);
            EVENTS.put(cue,new SoundEvent(id).setRegistryName(id));
        }
    }

    private RailAspAudio(){}
    @SubscribeEvent public static void register(RegistryEvent.Register<SoundEvent> event) {
        for(SoundEvent cue:EVENTS.values()) event.getRegistry().register(cue);
    }
    static void play(EntityRailAsp actor,String cue,float volume,float pitch) {
        if(actor.world.isRemote) return;
        SoundEvent event=EVENTS.get(cue);
        if(event!=null) actor.world.playSound(null,actor.posX,actor.posY+.75,actor.posZ,event,SoundCategory.HOSTILE,volume,pitch);
    }
}
