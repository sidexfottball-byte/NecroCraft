package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WatcherSounds {
    private static final Map<String,SoundEvent> EVENTS = new LinkedHashMap<>();
    static {
        for (String key : new String[]{"count_one","count_two","count_three","open","warning","look","penalty","crack",
                          "step","sweep_windup","sweep","quake_windup","quake","hurt","death",
                "floor_mark","floor_impact","lever","jaws_click","jaws_snap",
                "slab_windup","slab","ram_windup","ram","rain_windup","rain"}) {
            ResourceLocation id = new ResourceLocation(NecroCraft.ID,"watcher."+key);
            EVENTS.put(key,new SoundEvent(id).setRegistryName(id));
        }
    }

    private WatcherSounds() {}
    @SubscribeEvent public static void register(RegistryEvent.Register<SoundEvent> e) {
        for (SoundEvent event : EVENTS.values()) e.getRegistry().register(event);
    }
    static SoundEvent sound(String key) { return EVENTS.get(key); }

    static void spatial(World world, Vec3d spot, String cue, float volume) {
        if (!world.isRemote) world.playSound(null,spot.x,spot.y,spot.z,sound(cue),SoundCategory.HOSTILE,volume,1);
    }

    /** Put the audible instruction on the listener's side of any wall without changing its bearing. */
    static void signal(EntityPlayerMP p, Vec3d boss, String cue, float volume) {
        Vec3d ear = p.getPositionEyes(1), from = boss.subtract(ear);
        Vec3d origin = ear.add(from.lengthSquared() > 49 ? from.normalize().scale(7) : from);
        p.connection.sendPacket(new SPacketSoundEffect(sound(cue),SoundCategory.HOSTILE,origin.x,origin.y,origin.z,volume,1F));
    }
}
