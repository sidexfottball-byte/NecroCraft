package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.network.INetHandler;
import net.minecraft.util.SoundCategory;
import studio.osx2.necrocraft.NoticeCues;

/** Only the small HUD click uses this cooldown. Spatial openings, countdowns and other cues are independent. */
final class NoticeAudioClient {
    private static final long GAP = 680_000_000L;
    private static INetHandler session;
    private static long last;
    private NoticeAudioClient() {}

    static void popup() { popup(false); }

    static void popup(boolean silent) {
        if (silent) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || mc.getConnection() == null) return;
        if (session != mc.getConnection()) {
            session = mc.getConnection();
            last = 0L;
        }
        if (mc.gameSettings.getSoundLevel(SoundCategory.PLAYERS) <= 0
                || mc.gameSettings.getSoundLevel(SoundCategory.MASTER) <= 0) return;
        long now = System.nanoTime();
        if (last != 0L && now - last < GAP) return;
        last = now;
        mc.getSoundHandler().playSound(new PositionedSoundRecord(
                NoticeCues.HUD_GLASS_CLICK.getSoundName(), SoundCategory.PLAYERS, .82F, 1F,
                false, 0, ISound.AttenuationType.NONE, 0F, 0F, 0F));
    }
}
