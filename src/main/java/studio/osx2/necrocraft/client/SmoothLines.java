package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;

/**
 * The mod's short lines above the item bar, written out in its own lettering instead of the game's, and the way its
 * smaller windows fade their texts in. Messages of the game and of other mods are left alone.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SmoothLines {
    private static final float WRITE = .32F, FADE = .5F;

    /** Long enough to read: at least five seconds, longer for a long line. */
    private static float hold() { return MathHelper.clamp(text.length() * .1F, 5F, 10F); }

    private static String text = "", kind = "";
    private static long bornAt, saidAt;
    private static long windowAt;

    private SmoothLines() {}

    @SubscribeEvent
    public static void hear(ClientChatReceivedEvent event) {
        if (event.getType() != ChatType.GAME_INFO) return;
        ITextComponent message = event.getMessage();
        if (!(message instanceof TextComponentTranslation)) return;
        String key = ((TextComponentTranslation) message).getKey();
        if (!key.startsWith("necrocraft.")) return;
        event.setCanceled(true);
        show(key, message.getFormattedText());
    }

    /** A line with the same kind as the one on screen only changes its words: counters do not start over. */
    static void show(String key, String line) {
        long now = System.nanoTime();
        boolean showing = !text.isEmpty() && (now - saidAt) * 1e-9F < hold();
        if (!showing || !kind.equals(key)) bornAt = now;
        kind = key;
        text = line;
        saidAt = now;
        // Whatever the game itself was writing there makes room.
        Minecraft.getMinecraft().ingameGUI.setOverlayMessage("", false);
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || text.isEmpty()) return;
        long now = System.nanoTime();
        float age = (now - bornAt) * 1e-9F, quiet = (now - saidAt) * 1e-9F;
        if (quiet > hold() + FADE) {
            text = "";
            return;
        }
        float alpha = quiet < hold() ? 1 : 1 - (quiet - hold()) / FADE;
        alpha *= MathHelper.clamp(age / .14F, 0, 1);
        if (alpha < .03F) return;
        FontRenderer font = SmoothFont.get();
        ScaledResolution screen = event.getResolution();
        int width = font.getStringWidth(text);
        float fit = Math.min(1, (screen.getScaledWidth() - 24F) / Math.max(1, width));
        float written = MathHelper.clamp(age / WRITE, 0, 1);
        int shown = written >= 1 ? text.length() : (int) (text.length() * written);
        // A formatting code is never cut in half.
        if (shown > 0 && shown < text.length() && text.charAt(shown - 1) == '§') shown++;
        float open = 1 - (1 - written) * (1 - written);

        GlStateManager.pushMatrix();
        GlStateManager.translate(screen.getScaledWidth() / 2F, screen.getScaledHeight() - 66 + (1 - open) * 7, 0);
        GlStateManager.scale(fit, fit, 1);
        GlStateManager.enableBlend();
        // A soft dark ribbon that fades to both sides, and a thin light under the words.
        int half = (int) ((width / 2 + 22) * open);
        for (int step = 0; step < 8; step++) {
            int reach = half - step * 4;
            if (reach > 0) Gui.drawRect(-reach, -4, reach, 12, (int) (22 * alpha) << 24 | 0x040a16);
        }
        for (int step = 0; step < 5; step++) {
            int reach = (int) ((width / 2) * open) - step * 9;
            if (reach > 0) Gui.drawRect(-reach, 11, reach, 12, (int) (40 * alpha) << 24 | 0x62c8ff);
        }
        font.drawStringWithShadow(text.substring(0, shown), -width / 2F, 0, Math.max(4, (int) (255 * alpha)) << 24 | 0xeaf6ff);
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
    }

    /** Remembers when one of the smaller windows opened; refreshing the same window does not count. */
    @SubscribeEvent
    public static void opened(GuiOpenEvent event) {
        GuiScreen next = event.getGui(), last = Minecraft.getMinecraft().currentScreen;
        if (small(next) && (last == null || last.getClass() != next.getClass())) windowAt = System.nanoTime();
    }

    @SubscribeEvent
    public static void before(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (small(event.getGui())) SmoothFont.appear(windowAt);
    }

    @SubscribeEvent
    public static void after(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (small(event.getGui())) SmoothFont.still();
    }

    private static boolean small(GuiScreen screen) {
        return screen instanceof PetPanel || screen instanceof ExchangeScreen || screen instanceof RitualWheel
                || screen instanceof SummonWheel;
    }
    static boolean trackingConflict() {
        return !text.isEmpty() && (System.nanoTime()-saidAt)*1.e-9F < hold()+FADE;
    }
}
