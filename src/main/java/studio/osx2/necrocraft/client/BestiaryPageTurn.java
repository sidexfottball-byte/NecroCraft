package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.Comparator;

final class BestiaryPageTurn {
    private static final long DURATION = 460_000_000L;
    private static final float LEFT = 58, SPINE = 320, RIGHT = 582, TOP = 46, BOTTOM = 322;
    private static final int STRIPS = 28;
    private final Column[] columns = new Column[STRIPS + 1];
    private final Strip[] strips = new Strip[STRIPS];
    private int previousTexture;
    private int nextTexture;
    private int width;
    private int height;
    private boolean captured;
    private long capturedAt;
    private long startedAt;
    private int direction;

    BestiaryPageTurn() {
        for (int i = 0; i < columns.length; i++) columns[i] = new Column();
        for (int i = 0; i < strips.length; i++) strips[i] = new Strip(columns[i], columns[i + 1]);
    }

    void begin(boolean forward) {
        if (!captured || startedAt != 0) return;
        direction = forward ? 1 : -1;
        startedAt = System.nanoTime();
    }

    boolean isTurning() { return startedAt != 0 && System.nanoTime() - startedAt < DURATION; }

    void frame(int x, int y, int w, int h, int screenWidth, int screenHeight, float bookWidth, float bookHeight) {
        if (w < 1 || h < 1 || x < 0 || y < 0 || x + w > screenWidth || y + h > screenHeight) {
            release();
            return;
        }
        if (w != width || h != height) {
            release();
            width = w;
            height = h;
        }
        if (previousTexture == 0) previousTexture = allocate();
        if (!isTurning()) {
            long now = System.nanoTime();
            boolean finished = startedAt != 0;
            startedAt = 0;
            if (!captured || finished || now - capturedAt >= 33_000_000L) {
                capture(previousTexture, x, y);
                captured = true;
                capturedAt = now;
            }
            return;
        }
        if (nextTexture == 0) nextTexture = allocate();
        capture(nextTexture, x, y);
        float time = Math.min(1, (System.nanoTime() - startedAt) / (float) DURATION);
        float eased = time * time * (3 - 2 * time);
        draw(eased, bookWidth, bookHeight);
    }

    private int allocate() {
        int texture = GlStateManager.generateTexture();
        GlStateManager.bindTexture(texture);
        GlStateManager.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (IntBuffer) null);
        GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        return texture;
    }

    private void capture(int texture, int x, int y) {
        GlStateManager.bindTexture(texture);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, x, y, width, height);
    }

    private void draw(float turn, float bookWidth, float bookHeight) {
        GlStateManager.enableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GlStateManager.color(1, 1, 1, 1);
        try {
            GlStateManager.bindTexture(previousTexture);
            fillUnturnedSide(turn, bookWidth, bookHeight);
            double halfway = Math.sin(Math.PI * turn);
            float leafWidth = RIGHT - SPINE;
            for (int i = 0; i <= STRIPS; i++) {
                float u = i / (float) STRIPS;
                double angle = Math.PI * turn + halfway * (.72 - u * .99);
                double depth = Math.sin(angle) * u;
                float projected = (float) (1 - depth * .09);
                Column column = columns[i];
                column.x = SPINE + direction * leafWidth * u * (float) Math.cos(angle) * projected;
                column.sourceTop = paperTop(u);
                column.sourceBottom = paperBottom(u);
                column.top = column.sourceTop - (float) depth * 15;
                column.bottom = column.sourceBottom + (float) depth * 5;
                column.frontU = (SPINE + direction * leafWidth * u) / bookWidth;
                column.backU = (SPINE - direction * leafWidth * u) / bookWidth;
                column.depth = (float) depth;
                column.front = angle <= Math.PI / 2;
                column.shade = (float) (1 - halfway * (.08 + .26 * (1 - Math.abs(Math.cos(angle)))));
            }
            // Draw from the spine outward by depth so a curling edge can overlap the flat sheet.
            Arrays.sort(strips, Comparator.comparingDouble(strip -> strip.first.depth + strip.second.depth));
            drawShadow((float) halfway, columns[STRIPS].x);
            GlStateManager.disableBlend();
            int bound = 0;
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            for (Strip strip : strips) {
                boolean front = strip.first.front;
                int texture = front ? previousTexture : nextTexture;
                if (bound != texture) {
                    if (bound != 0) tessellator.draw();
                    GlStateManager.bindTexture(texture);
                    bound = texture;
                    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
                }
                point(buffer, strip.first, front, true, bookHeight);
                point(buffer, strip.first, front, false, bookHeight);
                point(buffer, strip.second, front, false, bookHeight);
                point(buffer, strip.second, front, true, bookHeight);
            }
            if (bound != 0) tessellator.draw();
        } finally {
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    private void fillUnturnedSide(float turn, float bookWidth, float bookHeight) {
        if (turn > .87F) return;
        float a = direction > 0 ? LEFT : SPINE;
        float b = direction > 0 ? SPINE : RIGHT;
        float alpha = Math.min(1, (.87F - turn) / .18F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        float aTop = paperTop(a == SPINE ? 0 : 1);
        float bTop = paperTop(b == SPINE ? 0 : 1);
        float aBottom = paperBottom(a == SPINE ? 0 : 1);
        float bBottom = paperBottom(b == SPINE ? 0 : 1);
        buffer.pos(a, aTop, 0).tex(a / bookWidth, 1 - aTop / bookHeight).color(1F, 1F, 1F, alpha).endVertex();
        buffer.pos(a, aBottom, 0).tex(a / bookWidth, 1 - aBottom / bookHeight).color(1F, 1F, 1F, alpha).endVertex();
        buffer.pos(b, bBottom, 0).tex(b / bookWidth, 1 - bBottom / bookHeight).color(1F, 1F, 1F, alpha).endVertex();
        buffer.pos(b, bTop, 0).tex(b / bookWidth, 1 - bTop / bookHeight).color(1F, 1F, 1F, alpha).endVertex();
        Tessellator.getInstance().draw();
        GlStateManager.disableBlend();
    }

    private void drawShadow(float amount, float edge) {
        float soft = 45 * amount;
        float a = Math.max(LEFT, Math.min(RIGHT, edge - soft));
        float b = Math.max(LEFT, Math.min(RIGHT, edge + soft));
        if (b - a < 1) return;
        float middle = (a + b) / 2;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        shadowBand(buffer, a, middle, 0, amount * .40F);
        shadowBand(buffer, middle, b, amount * .40F, 0);
        Tessellator.getInstance().draw();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
    }

    private void shadowBand(BufferBuilder buffer, float a, float b, float leftAlpha, float rightAlpha) {
        buffer.pos(a, TOP, 0).color(.14F, .08F, .04F, leftAlpha).endVertex();
        buffer.pos(a, BOTTOM, 0).color(.14F, .08F, .04F, leftAlpha).endVertex();
        buffer.pos(b, BOTTOM, 0).color(.14F, .08F, .04F, rightAlpha).endVertex();
        buffer.pos(b, TOP, 0).color(.14F, .08F, .04F, rightAlpha).endVertex();
    }

    private void point(BufferBuilder buffer, Column column, boolean front, boolean top, float bookHeight) {
        buffer.pos(column.x, top ? column.top : column.bottom, 0)
                .tex(front ? column.frontU : column.backU, 1 - (top ? column.sourceTop : column.sourceBottom) / bookHeight)
                .color(column.shade, column.shade * .99F, column.shade * .96F, 1).endVertex();
    }

    private static float paperTop(float u) { return TOP + (1 - u) * 11; }
    private static float paperBottom(float u) { return BOTTOM + (1 - u) * 10; }

    void release() {
        if (previousTexture != 0) GlStateManager.deleteTexture(previousTexture);
        if (nextTexture != 0) GlStateManager.deleteTexture(nextTexture);
        previousTexture = nextTexture = width = height = 0;
        captured = false;
        capturedAt = 0;
        startedAt = 0;
    }

    private static final class Column {
        float x, top, bottom, sourceTop, sourceBottom, frontU, backU, depth, shade;
        boolean front;
    }

    private static final class Strip {
        final Column first, second;

        Strip(Column first, Column second) {
            this.first = first;
            this.second = second;
        }
    }
}
