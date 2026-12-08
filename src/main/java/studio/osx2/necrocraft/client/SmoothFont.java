package studio.osx2.necrocraft.client;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;

/**
 * The mod's own lettering: smooth glyphs drawn from a font of the player's computer, in place of the pixel font, behind
 * the same calls. Headings carry a slow gleam, and a page that has just opened writes its lines in from the top.
 * Chat and the rest of the game keep their own font.
 */
final class SmoothFont extends FontRenderer {
    private static final int SIZE = 36, SHEET = 1024, CELL = 52, PAD = 2;
    /** Colours that mark a heading; these gleam. */
    private static final int[] GLEAMING = {0x7fd2ff, 0xffe28a, 0xffd36a};
    private static final int[] CODES = new int[16];

    private static FontRenderer instance;
    private static long appearAt;

    private static final class Glyph {
        float u, v, u2, v2, width, advance;
    }

    private final Font face, symbols;
    private final FontRenderContext context = new FontRenderContext(null, true, true);
    private final Map<Character, Glyph> glyphs = new HashMap<>();
    private final int texture;
    /** GUI units for one pixel of the sheet, and the baseline inside a cell. */
    private final float unit;
    private final int baseline;
    private int penX, penY;

    static FontRenderer get() {
        if (instance == null) {
            Minecraft mc = Minecraft.getMinecraft();
            try {
                instance = new SmoothFont(mc);
            } catch (Throwable problem) {
                LogManager.getLogger("NecroCraft").warn("Smooth lettering is unavailable, using the game font", problem);
                instance = mc.fontRenderer;
            }
        }
        return instance;
    }

    /** Lines drawn from now until {@link #still()} slide in, the upper ones first. */
    static void appear(long since) { appearAt = since; }

    static void still() { appearAt = 0; }

    private SmoothFont(Minecraft mc) {
        super(mc.gameSettings, new ResourceLocation("textures/font/ascii.png"), mc.getTextureManager(), false);
        Set<String> families = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        Font chosen = null;
        for (String name : new String[]{"Segoe UI Semibold", "Segoe UI", "Bahnschrift", "Arial"})
            if (chosen == null && families.contains(name)) chosen = new Font(name, Font.PLAIN, SIZE);
        face = chosen != null ? chosen : new Font(Font.SANS_SERIF, Font.PLAIN, SIZE);
        symbols = new Font(families.contains("Segoe UI Symbol") ? "Segoe UI Symbol" : Font.DIALOG, Font.PLAIN, SIZE);
        double cap = face.createGlyphVector(context, "H").getVisualBounds().getHeight();
        unit = (float) (6.4 / cap);
        baseline = Math.round(CELL * .74F);
        texture = TextureUtil.glGenTextures();
        TextureUtil.allocateTexture(texture, SHEET, SHEET);
        for (int i = 0; i < 16; i++) {
            int light = (i >> 3 & 1) * 85;
            int r = (i >> 2 & 1) * 170 + light, g = (i >> 1 & 1) * 170 + light, b = (i & 1) * 170 + light;
            if (i == 6) r += 85;
            CODES[i] = r << 16 | g << 8 | b;
        }
    }

    private Glyph glyph(char c) {
        Glyph glyph = glyphs.get(c);
        if (glyph != null) return glyph;
        Font font = face.canDisplay(c) ? face : symbols;
        String text = String.valueOf(c);
        float advance = (float) font.getStringBounds(text, context).getWidth();
        int width = MathHelper.ceil(Math.max(advance, 4)) + PAD * 2;
        if (penX + width > SHEET) {
            penX = 0;
            penY += CELL;
        }
        // Far more room than the mod's texts need; a full sheet simply repeats the question mark.
        if (penY + CELL > SHEET) return c == '?' ? new Glyph() : glyph('?');
        BufferedImage image = new BufferedImage(width, CELL, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(font);
        g.setColor(java.awt.Color.WHITE);
        g.drawString(text, PAD, baseline);
        g.dispose();
        // Clear pixels are white too, so smoothing never darkens the edges of a letter.
        for (int x = 0; x < width; x++)
            for (int y = 0; y < CELL; y++) image.setRGB(x, y, image.getRGB(x, y) | 0x00ffffff);
        TextureUtil.uploadTextureImageSub(texture, image, penX, penY, true, true);
        glyph = new Glyph();
        glyph.u = penX / (float) SHEET;
        glyph.v = penY / (float) SHEET;
        glyph.u2 = (penX + width) / (float) SHEET;
        glyph.v2 = (penY + CELL) / (float) SHEET;
        glyph.width = width;
        glyph.advance = advance;
        penX += width;
        glyphs.put(c, glyph);
        return glyph;
    }

    private float measure(String text) {
        float total = 0;
        boolean bold = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                if (code == 'l') bold = true;
                else if (code == 'r' || Character.digit(code, 16) >= 0) bold = false;
                continue;
            }
            total += glyph(c).advance * unit + (bold ? .5F : 0);
        }
        return total;
    }

    @Override public int getStringWidth(String text) { return text == null ? 0 : MathHelper.ceil(measure(text)); }

    @Override public int getCharWidth(char c) {
        if (c == '§') return -1;
        return Math.max(1, Math.round(glyph(c).advance * unit));
    }

    @Override public int drawString(String text, float x, float y, int color, boolean shadow) {
        if (text == null || text.isEmpty()) return (int) x;
        if ((color & 0xfc000000) == 0) color |= 0xff000000;
        float alpha = (color >>> 24) / 255F;
        if (appearAt != 0) {
            float age = (System.nanoTime() - appearAt) * 1e-9F - Math.max(0, y) * .0017F;
            float part = MathHelper.clamp(age / .24F, 0, 1);
            part = 1 - (1 - part) * (1 - part);
            alpha *= part;
            x -= (1 - part) * 9;
        }
        float width = measure(text);
        if (alpha < .02F) return (int) (x + width);
        boolean gleam = false;
        for (int heading : GLEAMING) gleam |= (color & 0xffffff) == heading;
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, .004F);
        GlStateManager.bindTexture(texture);
        GlStateManager.color(1, 1, 1, 1);
        if (shadow) line(text, x + .55F, y + .65F, 0x05080f, alpha * .75F, false);
        line(text, x, y, color & 0xffffff, alpha, gleam);
        GlStateManager.alphaFunc(GL11.GL_GREATER, .1F);
        GlStateManager.color(1, 1, 1, 1);
        return (int) (x + width) + (shadow ? 1 : 0);
    }

    @Override public java.util.List<String> listFormattedStringToWidth(String text, int width) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        String codes = "";
        for (String paragraph : text.split("\n", -1)) {
            String line = "";
            for (String word : paragraph.split(" ", -1)) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && measure(longer) > width) {
                    lines.add(codes + line);
                    codes = carried(codes + line);
                    longer = word;
                }
                line = longer;
                while (line.length() > 1 && measure(line) > width) {
                    String head = trimStringToWidth(line, width);
                    if (head.isEmpty() || head.length() >= line.length()) break;
                    lines.add(codes + head);
                    codes = carried(codes + head);
                    line = line.substring(head.length());
                }
            }
            lines.add(codes + line);
            codes = carried(codes + line);
        }
        return lines;
    }

    /** The colour and weight still in force at the end of a line. */
    private static String carried(String text) {
        String codes = "";
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != '§') continue;
            char code = Character.toLowerCase(text.charAt(++i));
            if (code == 'r') codes = "";
            else if (Character.digit(code, 16) >= 0) codes = "§" + code;
            else codes += "§" + code;
        }
        return codes;
    }

    @Override public String trimStringToWidth(String text, int width) { return trimStringToWidth(text, width, false); }

    @Override public String trimStringToWidth(String text, int width, boolean reverse) {
        if (measure(text) <= width) return text;
        for (int length = text.length() - 1; length > 0; length--) {
            String part = reverse ? text.substring(text.length() - length) : text.substring(0, length);
            if (measure(part) <= width) return part;
        }
        return "";
    }

    @Override public void drawSplitString(String text, int x, int y, int width, int color) {
        for (String line : listFormattedStringToWidth(text, width)) {
            drawString(line, (float) x, (float) y, color, false);
            y += FONT_HEIGHT;
        }
    }

    private void line(String text, float x, float y, int base, float alpha, boolean gleam) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        float top = y + 7 - baseline * unit, height = CELL * unit, pen = x;
        // The gleam is a narrow band of light that crosses the heading every few seconds.
        float band = (System.currentTimeMillis() % 2800L) / 2800F * 320 - 60;
        int color = base;
        boolean bold = false, plain = base == 0x05080f && !gleam;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                int number = Character.digit(code, 16);
                if (number >= 0) {
                    color = plain ? base : CODES[number];
                    bold = false;
                } else if (code == 'l') bold = true;
                else if (code == 'r') {
                    color = base;
                    bold = false;
                }
                continue;
            }
            Glyph glyph = glyphs.get(c);
            if (glyph == null) glyph = glyph('?');
            int tint = color;
            if (gleam) {
                float near = Math.max(0, 1 - Math.abs(pen - x - band) / 18F);
                tint = lighten(color, near * .85F);
            }
            float left = pen - PAD * unit, right = left + glyph.width * unit;
            quad(buffer, left, top, right, top + height, glyph, tint, alpha);
            if (bold) quad(buffer, left + .5F, top, right + .5F, top + height, glyph, tint, alpha);
            pen += glyph.advance * unit + (bold ? .5F : 0);
        }
        Tessellator.getInstance().draw();
    }

    private static int lighten(int color, float part) {
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            int value = color >> shift & 255;
            out |= (int) (value + (255 - value) * part) << shift;
        }
        return out;
    }

    private static void quad(BufferBuilder buffer, float x, float y, float right, float bottom, Glyph glyph, int color, float alpha) {
        float r = (color >> 16 & 255) / 255F, g = (color >> 8 & 255) / 255F, b = (color & 255) / 255F;
        buffer.pos(x, bottom, 0).tex(glyph.u, glyph.v2).color(r, g, b, alpha).endVertex();
        buffer.pos(right, bottom, 0).tex(glyph.u2, glyph.v2).color(r, g, b, alpha).endVertex();
        buffer.pos(right, y, 0).tex(glyph.u2, glyph.v).color(r, g, b, alpha).endVertex();
        buffer.pos(x, y, 0).tex(glyph.u, glyph.v).color(r, g, b, alpha).endVertex();
    }
}
