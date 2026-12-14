package studio.osx2.necrocraft.client;

import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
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

    private static void box(int x, int y, int w, int h, int color) {
        Gui.drawRect(x, y, x + w, y + h, color);
    }

    @SubscribeEvent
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
        }
        if (active < 0) return;
        float age = (now - started) * 1.0e-9F;
        float motion = Math.max(0, 1 - age / .38F);
        float exit = Math.max(0, (age - 4.45F) / .35F);
        int width = Math.min(290, event.getResolution().getScaledWidth() - 12);
        if (width < 85) return;
        FontRenderer font = mc.fontRenderer;
        String id = RuneItem.KINDS[active];
        int accent = 0xff000000 | RuneItem.COLORS[active];
        java.util.List<String> lines = font.listFormattedStringToWidth(
                I18n.format("necrocraft.rune.acquire." + id), width - 34);
        int height = 88 + lines.size() * 10;
        int x = (event.getResolution().getScaledWidth() - width) / 2;
        int y = Math.max(4, (event.getResolution().getScaledHeight() - height) / 2);
        y += (int) (motion * motion * 32 - exit * exit * 40);
        int mid = x + width / 2;
        GlStateManager.pushMatrix();
        try {
            box(x - 2, y + 3, width + 4, height, 0x9003000a);
            box(x, y, width, height, 0xff302134);
            box(x + 2, y + 2, width - 4, height - 4, 0xf5110e1b);
            box(x + 8, y + 9, 2, height - 18, accent);
            box(x + width - 10, y + 9, 2, height - 18, accent);
            int wing = (int) ((width / 2 - 16) * (1 - motion * motion));
            box(mid - wing, y, wing * 2, 1, accent);
            box(mid - wing, y + height - 1, wing * 2, 1, accent);
            font.drawStringWithShadow(I18n.format("necrocraft.rune.acquire.title"),
                    mid - font.getStringWidth(I18n.format("necrocraft.rune.acquire.title")) / 2F, y + 8, 0xffd7bfc6);

            // The same baked, three-dimensional item used by the inventory and the equipped slot.
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(mid - 24, y + 21, 0);
                GlStateManager.scale(3F, 3F, 1F);
                RenderHelper.enableGUIStandardItemLighting();
                mc.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(RuneItem.ITEM, 1, active), 0, 0);
            } finally {
                RenderHelper.disableStandardItemLighting();
                GlStateManager.popMatrix();
            }
            String name = I18n.format("item.necrocraft.rune_" + id + ".name");
            font.drawStringWithShadow(name, mid - font.getStringWidth(name) / 2F, y + 72, accent);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                font.drawStringWithShadow(line, mid - font.getStringWidth(line) / 2F, y + 84 + 10 * i, 0xffede5e8);
            }
        } finally {
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.popMatrix();
        }
    }
}
