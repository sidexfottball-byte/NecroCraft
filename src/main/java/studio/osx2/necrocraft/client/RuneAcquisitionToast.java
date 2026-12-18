package studio.osx2.necrocraft.client;

import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.RuneItem;

/** Solely visual; the server decides when an acquisition has actually occurred. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class RuneAcquisitionToast {
    private static final Queue<Integer> PENDING = new ArrayDeque<>();
    private static World world;
    private static int active = -1;
    private static long started;
    private static boolean sounded;

    private RuneAcquisitionToast() {}

    private static void sync(World next) {
        if (world == next) return;
        world = next;
        PENDING.clear();
        active = -1;
    }

    /** Must be called on the Minecraft client thread, after the reward is committed. */
    public static void show(int meta) {
        Minecraft mc = Minecraft.getMinecraft();
        sync(mc.world);
        if (world == null || meta >= RuneItem.KINDS.length
                || !((meta >= 4 && meta <= 9) || (meta >= 12 && meta <= 15))) return;
        if (active != meta && !PENDING.contains(meta) && PENDING.size() < 10) PENDING.add(meta);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        sync(mc.world);
        if (world == null) return;
        long now = System.nanoTime();
        if (active < 0 || now - started >= 4_800_000_000L) {
            Integer next = PENDING.poll();
            active = next == null ? -1 : next;
            started = now;
            sounded=false;
        }
        if (active < 0) return;
        float age = (now - started) * 1.0e-9F;
        GlassMotion.Pose pose = GlassMotion.popup(age, 4.8F - age, 0, 9, 0, 9);
        float alpha = pose.alpha;
        if (!pose.visible()) return;
        ScaledResolution res = event.getResolution();
        int sw = res.getScaledWidth(), sh = res.getScaledHeight();
        int width = Math.min(196, Math.min(sw - 20, Math.max(150, sw * 46 / 100)));
        if (width < 96) return;
        FontRenderer f = SmoothFont.get();
        String id = RuneItem.KINDS[active];
        int accent = RuneItem.COLORS[active];
        String heading = I18n.format("necrocraft.glass.rune.tag");
        String name = I18n.format("item.necrocraft.rune_" + id + ".name");
        float copyScale = .88F;
        java.util.List<String> titles = f.listFormattedStringToWidth("§l" + name, Math.max(30, (int)((width - 52) / 1.15F) - 1));
        java.util.List<String> lines = f.listFormattedStringToWidth(
                I18n.format("necrocraft.rune.acquire." + id), Math.max(52, (int)((width - 22) / copyScale) - 1));
        int headerHeight = Math.max(36, 27 + (titles.size() - 1) * 13);
        int height = headerHeight + 7 + lines.size() * 10 + 6;
        int x = (sw - width) / 2;
        int floor = SystemNotice.reserveTop(mc, res, x, width);
        int limit = Math.max(floor, sh - height - 46);
        int y = Math.max(floor, Math.min(limit, floor + pose.dy)); // under the top edge, out of the way of the game
        y = SystemNotice.avoidGlass(x, width, y, height, limit);
        GlStateManager.pushMatrix();
        try {
            if(!sounded&&mc.currentScreen==null&&!mc.gameSettings.hideGUI) {sounded=true; NoticeAudioClient.popup();}
            GlassNotice.popup(x, y, width, height, accent, pose);
            int ix = x + 23, iy = y + 19;
            // Small inner glass tile and a luminous sign behind the real inventory model.
            GlassNotice.shell(ix - 13, iy - 13, 26, 26, accent, alpha * .68F);
            GlassNotice.glyph("rune", ix, iy, accent, alpha * .56F);
            // RenderItem paints an opaque model; diminish its area alongside the glass alpha.
            if (alpha > .032F) {
                float side = 1.3F * (float)Math.sqrt((alpha - .032F) / .968F);
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(ix - side * 8F, iy - side * 8F, 0);
                    GlStateManager.scale(side, side, 1F);
                    RenderHelper.enableGUIStandardItemLighting();
                    mc.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(RuneItem.ITEM, 1, active), 0, 0);
                } finally {
                    RenderHelper.disableStandardItemLighting();
                    GlStateManager.popMatrix();
                }
            }
            GlassNotice.label(f, heading, x + 45, y + 8, .70F, 0xe6dbfa, alpha);
            int row = y + 18;
            for (String line : titles) {
                GlassNotice.label(f, line, x + 44, row, 1.15F, 0xfffaff, alpha);
                row += 13;
            }
            int ruleY = y + headerHeight;
            Gui.drawRect(x + 13, ruleY, x + width - 13, ruleY + 1, GlassNotice.ink(accent, .30F * alpha));
            row = ruleY + 6;
            for (String line : lines) {
                GlassNotice.label(f, line, x + 11, row, copyScale, 0xf7f1ff, alpha);
                row += 10;
            }
        } finally {
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.popMatrix();
        }
    }
    static boolean trackingConflict() { return active >= 0; }
}
