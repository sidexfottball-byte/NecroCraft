package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityGate;
import studio.osx2.necrocraft.EntityLairPortal;

/** The big map: north is up, dragging moves it, the wheel zooms, space comes back to the player. */
final class BigMapScreen extends GuiScreen {
    /** Blocks across the sheet the view is cut from. */
    private static final int SHEET = 1024;
    private static DynamicTexture sheet;
    private final long openedAt = System.nanoTime();
    private long frameAt = openedAt, paintedAt;
    private int sheetX, sheetZ;
    /** The block at the middle of the view, where it is heading, and screen pixels per block. */
    private double viewX, viewZ, targetX, targetZ, zoom = 1.6, targetZoom = 2;
    private boolean follow = true, dragging;
    private int dragX, dragY;

    @Override public void initGui() {
        fontRenderer = SmoothFont.get();
        if (mc.player != null && follow) {
            viewX = targetX = mc.player.posX;
            viewZ = targetZ = mc.player.posZ;
        }
        paintedAt = 0;
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    private int left() { return 16; }
    private int top() { return 24; }
    private int across() { return width - 32; }
    private int down() { return height - 44; }

    /** Copies the remembered chunks around the view into the sheet. */
    private void paint() {
        if (sheet == null) sheet = new DynamicTexture(SHEET, SHEET);
        int[] pixels = sheet.getTextureData();
        java.util.Arrays.fill(pixels, 0);
        sheetX = (MathHelper.floor(viewX) - SHEET / 2) & ~15;
        sheetZ = (MathHelper.floor(viewZ) - SHEET / 2) & ~15;
        Map<Long, int[]> seen = MiniMap.seen(mc.world.provider.getDimension());
        for (int cz = 0; cz < SHEET / 16; cz++)
            for (int cx = 0; cx < SHEET / 16; cx++) {
                int[] chunk = seen.get(ChunkPos.asLong((sheetX >> 4) + cx, (sheetZ >> 4) + cz));
                if (chunk == null) continue;
                for (int row = 0; row < 16; row++) System.arraycopy(chunk, row * 16, pixels, (cz * 16 + row) * SHEET + cx * 16, 16);
            }
        sheet.updateDynamicTexture();
        paintedAt = System.nanoTime();
    }

    /** Far enough out to see the country, never so far that the sheet runs out. */
    private double leastZoom() { return Math.max(.5, (double) Math.max(across(), down()) / (SHEET - 160)); }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (mc.player == null || mc.world == null) return;
        long now = System.nanoTime();
        float delta = Math.min(.05F, (now - frameAt) * 1e-9F);
        frameAt = now;
        float open = SystemScreen.ease(SystemScreen.since(openedAt) / .3F);
        EntityPlayer player = mc.player;
        double px = player.prevPosX + (player.posX - player.prevPosX) * partialTicks, pz = player.prevPosZ + (player.posZ - player.prevPosZ) * partialTicks;
        if (follow) {
            targetX = px;
            targetZ = pz;
        }
        targetZoom = Math.max(leastZoom(), Math.min(8, targetZoom));
        double k = Math.min(1, delta * 14);
        viewX += (targetX - viewX) * k;
        viewZ += (targetZ - viewZ) * k;
        zoom += (targetZoom - zoom) * k;
        if (paintedAt == 0 || now - paintedAt > 500_000_000L || Math.abs(viewX - sheetX - SHEET / 2) > 64 || Math.abs(viewZ - sheetZ - SHEET / 2) > 64) paint();

        drawRect(0, 0, width, height, (int) (170 * open) << 24 | 0x040a14);
        int l = left(), t = top(), w = across(), h = down(), cx = l + w / 2, cy = t + h / 2;
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0);
        GlStateManager.scale(.85F + .15F * open, Math.max(.05F, open), 1);
        GlStateManager.translate(-cx, -cy, 0);
        for (int ring = 4; ring >= 1; ring--) box(l - ring, t - ring, w + ring * 2, h + ring * 2, ((5 - ring) * 12) << 24 | 0x4fc3ff);
        drawRect(l, t, l + w, t + h, 0xff0b1526);
        // Faint squares of the unexplored.
        int step = (int) Math.max(8, 64 * zoom);
        for (int x = (int) Math.floorMod((long) (cx - viewX * zoom) - l, (long) step); x < w; x += step) drawRect(l + x, t, l + x + 1, t + h, 0x1c4fc3ff);
        for (int y = (int) Math.floorMod((long) (cy - viewZ * zoom) - t, (long) step); y < h; y += step) drawRect(l, t + y, l + w, t + y + 1, 0x1c4fc3ff);

        ScaledResolution screen = new ScaledResolution(mc);
        int f = screen.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(l * f, mc.displayHeight - (t + h) * f, w * f, h * f);

        GlStateManager.enableBlend();
        GlStateManager.bindTexture(sheet.getGlTextureId());
        GlStateManager.color(1, 1, 1, 1);
        double u0 = (viewX - w / 2.0 / zoom - sheetX) / SHEET, v0 = (viewZ - h / 2.0 / zoom - sheetZ) / SHEET;
        double u1 = u0 + w / zoom / SHEET, v1 = v0 + h / zoom / SHEET;
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        b.pos(l, t + h, 0).tex(u0, v1).endVertex();
        b.pos(l + w, t + h, 0).tex(u1, v1).endVertex();
        b.pos(l + w, t, 0).tex(u1, v0).endVertex();
        b.pos(l, t, 0).tex(u0, v0).endVertex();
        Tessellator.getInstance().draw();

        GlStateManager.disableCull();
        Set<UUID> mine = new HashSet<>();
        for (SquadClient.Row row : SquadClient.rows()) mine.add(row.data.id);
        float beat = 1 + .2F * (float) Math.sin(SystemScreen.since(openedAt) * 5);
        String hint = null;
        for (Entity entity : mc.world.loadedEntityList) {
            if (entity == player) continue;
            int colour = MiniMap.markColour(entity, mine);
            if (colour == 0) continue;
            float x = (float) (cx + (entity.posX - viewX) * zoom), y = (float) (cy + (entity.posZ - viewZ) * zoom);
            boolean portal = entity instanceof EntityGate || entity instanceof EntityLairPortal;
            MiniMap.dot(x, y, portal ? 3.2F * beat : entity instanceof EntityPlayer ? 2.6F : 1.8F, 0xff000000 | colour);
            if (Math.abs(mouseX - x) < 5 && Math.abs(mouseY - y) < 5) hint = entity.getName();
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx + (px - viewX) * zoom, cy + (pz - viewZ) * zoom, 0);
        GlStateManager.rotate(player.rotationYaw + 180, 0, 0, 1);
        MiniMap.arrow(0, 0, 0xffffffff);
        GlStateManager.popMatrix();
        GlStateManager.enableTexture2D();
        GlStateManager.enableCull();
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        box(l, t, w, h, 0xff4fc3ff);
        fontRenderer.drawStringWithShadow(I18n.format("necrocraft.minimap.title"), l, t - 13, SystemScreen.CYAN);
        String north = I18n.format("necrocraft.minimap.north");
        fontRenderer.drawStringWithShadow(north, cx - fontRenderer.getStringWidth(north) / 2F, t + 4, 0xffff7a7a);
        int bx = MathHelper.floor(viewX + (mouseX - cx) / zoom), bz = MathHelper.floor(viewZ + (mouseY - cy) / zoom);
        double far = Math.sqrt((bx - px) * (bx - px) + (bz - pz) * (bz - pz));
        String where = I18n.format("necrocraft.minimap.cursor", bx, bz, (int) far);
        fontRenderer.drawStringWithShadow(where, l + w - fontRenderer.getStringWidth(where), t - 13, SystemScreen.WHITE);
        String keys = I18n.format("necrocraft.minimap.hint");
        fontRenderer.drawStringWithShadow(keys, cx - fontRenderer.getStringWidth(keys) / 2F, t + h + 6, SystemScreen.MUTED);
        GlStateManager.popMatrix();
        if (hint != null) drawHoveringText(hint, mouseX, mouseY);
    }

    private void box(int x, int y, int w, int h, int colour) {
        drawRect(x, y, x + w, y + 1, colour);
        drawRect(x, y + h - 1, x + w, y + h, colour);
        drawRect(x, y, x + 1, y + h, colour);
        drawRect(x + w - 1, y, x + w, y + h, colour);
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) {
        dragging = button == 0;
        dragX = mouseX;
        dragY = mouseY;
    }

    @Override protected void mouseReleased(int mouseX, int mouseY, int button) { dragging = false; }

    @Override protected void mouseClickMove(int mouseX, int mouseY, int button, long held) {
        if (!dragging) return;
        follow = false;
        targetX -= (mouseX - dragX) / zoom;
        targetZ -= (mouseY - dragY) / zoom;
        viewX = targetX;
        viewZ = targetZ;
        dragX = mouseX;
        dragY = mouseY;
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) targetZoom *= wheel > 0 ? 1.3 : 1 / 1.3;
    }

    @Override protected void keyTyped(char typed, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE || key == MiniMap.KEY.getKeyCode()) mc.displayGuiScreen(null);
        else if (key == Keyboard.KEY_SPACE) follow = true;
    }
}