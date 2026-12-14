package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Mouse;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.RuneItem;

/** The four rune slots to the right of the survival inventory, and the rune stones' own Blockbench models. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class RuneSlots {
    /** The panel in the inventory's own coordinates. */
    private static final int LEFT = 179, TOP = 0, WIDTH = 28, HEIGHT = 108, FIRST = 15, STEP = 22;

    private RuneSlots() {}

    @SubscribeEvent
    public static void models(ModelRegistryEvent event) {
        for (int i = 0; i < RuneItem.KINDS.length; i++)
            ModelLoader.setCustomModelResourceLocation(RuneItem.ITEM, i,
                    new ModelResourceLocation(NecroCraft.ID + ":rune_" + RuneItem.KINDS[i], "inventory"));
    }

    @SubscribeEvent
    public static void opened(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.getGui() instanceof GuiInventory) RuneItem.ask(-1);
    }

    /** The slot under a point given in the inventory's coordinates, or -1. */
    private static int slot(int x, int y) {
        int number = (y - TOP - FIRST) / STEP;
        return x >= LEFT + 5 && x < LEFT + 23 && y >= TOP + FIRST && number < RuneItem.SLOTS && (y - TOP - FIRST) % STEP < 18 ? number : -1;
    }

    /** Drawn with the foreground, so that a rune carried by the mouse stays on top of the panel. */
    @SubscribeEvent
    public static void draw(GuiContainerEvent.DrawForeground event) {
        if (!(event.getGuiContainer() instanceof GuiInventory)) return;
        GuiContainer gui = event.getGuiContainer();
        Minecraft mc = Minecraft.getMinecraft();
        int mouseX = event.getMouseX() - gui.getGuiLeft(), mouseY = event.getMouseY() - gui.getGuiTop();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        Gui.drawRect(LEFT, TOP, LEFT + WIDTH, TOP + HEIGHT, 0xf00b0d1c);
        Gui.drawRect(LEFT, TOP, LEFT + WIDTH, TOP + 1, 0xff7a5cff);
        Gui.drawRect(LEFT, TOP + HEIGHT - 1, LEFT + WIDTH, TOP + HEIGHT, 0xff7a5cff);
        Gui.drawRect(LEFT + WIDTH - 1, TOP, LEFT + WIDTH, TOP + HEIGHT, 0xff7a5cff);
        mc.fontRenderer.drawString(I18n.format("necrocraft.rune.title"),
                LEFT + (WIDTH - mc.fontRenderer.getStringWidth(I18n.format("necrocraft.rune.title"))) / 2, TOP + 4, 0xc9b8ff);
        int[] worn = RuneItem.shown;
        for (int i = 0; i < RuneItem.SLOTS; i++) {
            int x = LEFT + 5, y = TOP + FIRST + i * STEP;
            int edge = worn[i] < 0 ? 0xff3b3f66 : 0xff000000 | RuneItem.COLORS[worn[i]];
            Gui.drawRect(x - 1, y - 1, x + 19, y + 19, edge);
            Gui.drawRect(x, y, x + 18, y + 18, 0xff171a2e);
            if (slot(mouseX, mouseY) == i) Gui.drawRect(x, y, x + 18, y + 18, 0x40ffffff);
        }
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.enableDepth();
        for (int i = 0; i < RuneItem.SLOTS; i++)
            if (worn[i] >= 0) mc.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(RuneItem.ITEM, 1, worn[i]), LEFT + 6, TOP + FIRST + 1 + i * STEP);
        // The game draws the stack on the cursor right after this and counts on the item light being on.
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 1);
    }

    @SubscribeEvent
    public static void tooltip(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!(event.getGui() instanceof GuiInventory)) return;
        GuiContainer gui = (GuiContainer) event.getGui();
        Minecraft mc = Minecraft.getMinecraft();
        int number = slot(event.getMouseX() - gui.getGuiLeft(), event.getMouseY() - gui.getGuiTop());
        if (number < 0 || !mc.player.inventory.getItemStack().isEmpty()) return;
        int kind = RuneItem.shown[number];
        List<String> lines = new ArrayList<>();
        if (kind < 0) {
            lines.add(I18n.format("necrocraft.rune.empty"));
            lines.add(TextFormatting.GRAY + I18n.format("necrocraft.rune.put"));
        } else {
            lines.add(I18n.format("item.necrocraft.rune_" + RuneItem.KINDS[kind] + ".name"));
            lines.add(TextFormatting.LIGHT_PURPLE + I18n.format("necrocraft.rune." + (RuneItem.active(kind) ? RuneItem.KINDS[kind] : "retired")));
        }
        GuiUtils.drawHoveringText(lines, event.getMouseX(), event.getMouseY(), gui.width, gui.height, 220, mc.fontRenderer);
        RenderHelper.disableStandardItemLighting();
    }

    /** Every mouse event over the panel is the panel's own: otherwise the inventory would throw the carried item away. */
    @SubscribeEvent
    public static void click(GuiScreenEvent.MouseInputEvent.Pre event) {
        GuiScreen screen = event.getGui();
        if (!(screen instanceof GuiInventory)) return;
        GuiContainer gui = (GuiContainer) screen;
        Minecraft mc = Minecraft.getMinecraft();
        int x = Mouse.getEventX() * screen.width / mc.displayWidth - gui.getGuiLeft();
        int y = screen.height - Mouse.getEventY() * screen.height / mc.displayHeight - 1 - gui.getGuiTop();
        if (x < LEFT || x >= LEFT + WIDTH || y < TOP || y >= TOP + HEIGHT) return;
        int button = Mouse.getEventButton();
        if (button < 0) return;
        int number = slot(x, y);
        if (Mouse.getEventButtonState() && number >= 0) RuneItem.ask(number);
        event.setCanceled(true);
    }
}
