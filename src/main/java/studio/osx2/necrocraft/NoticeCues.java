package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Short, registered sound events for the System's notices and the D race. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NoticeCues {
    /** Bit carried in the existing notice tone byte only when this player got the spatial opening signal. */
    public static final int SPATIAL_OPEN = 0x40;
    public static final SoundEvent GATE_STONE_OPEN = sound("gate_stone_open");
    public static final SoundEvent HUD_GLASS_CLICK = sound("hud_glass_click");
    public static final SoundEvent GATE_RACE_WARN = sound("gate_race_warn");
    public static final SoundEvent GATE_RACE_TICK = sound("gate_race_tick");

    private static final double OPEN_RANGE = 15D;

    private NoticeCues() {}

    private static SoundEvent sound(String path) {
        ResourceLocation name = new ResourceLocation(NecroCraft.ID, path);
        return new SoundEvent(name).setRegistryName(name);
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(GATE_STONE_OPEN, HUD_GLASS_CLICK, GATE_RACE_WARN, GATE_RACE_TICK);
    }

    /** Favor the entrance within the native attenuation range; don't layer a second notification sound. */
    static boolean opening(EntityPlayerMP player, WorldServer world, BlockPos at) {
        double x = at.getX() + .5, y = at.getY(), z = at.getZ() + .5;
        if (player.world != world || player.connection == null || player.getDistanceSq(x, y, z) > OPEN_RANGE * OPEN_RANGE)
            return false;
        player.connection.sendPacket(new SPacketSoundEffect(GATE_STONE_OPEN, SoundCategory.AMBIENT,
                x, y, z, 1F, 1F));
        return true;
    }

    static boolean isRaceCue(int ticks) { return ticks == 200 || ticks == 60 || ticks == 40 || ticks == 20; }

    static void race(EntityPlayerMP player, int ticks) {
        if (player.connection == null || !isRaceCue(ticks)) return;
        player.connection.sendPacket(new SPacketSoundEffect(ticks == 200 ? GATE_RACE_WARN : GATE_RACE_TICK,
                SoundCategory.PLAYERS, player.posX, player.posY, player.posZ, 1F, 1F));
    }
}
