package studio.osx2.necrocraft.client;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;

/**
 * The System speaking: a window that opens out of a line of light, with its words set in a smooth font of the player's
 * own computer and written out letter by letter. Penalties come red and shaking, victories green, the Monarch's gold.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SystemNotice {
    private static final int[] ACCENT = {0x4fc3ff, 0xff3b4e, 0x4fe0a0, 0xb98bff};
    private static final int DANGER = 1, ROYAL = 3;
    private static final float OPEN = .5F, CLOSE = .4F, LETTERS = 38F;
    private static final int LONG = 130;

    private static final class Notice {
        int kind;
        /** Rules and inscriptions leave a copy in the chat afterwards, so they can be read again. */
        boolean keep, portal;
        String title, body;
    }

    /** One line of words turned into a picture. */
    private static final class Words {
        DynamicTexture texture;
        int width, height;
    }

    private static final ArrayDeque<Notice> QUEUE = new ArrayDeque<>();
    private static Notice current;
    private static Words title;
    private static final List<Words> lines = new ArrayList<>();
    private static float age, life;
    private static long drawn;
    private static int builtFor;
    private static WorldClient scene;
    private static Set<String> families;

    private SystemNotice() {}

    /** The wide System announcement owns the centre during its entrance and exit. */
    static boolean occupiesQuestLane(Minecraft mc) {
        return scene==mc.world&&(current!=null||!QUEUE.isEmpty());
    }

    public static void receive(INetHandler connection, int kind, ITextComponent heading, ITextComponent words, boolean keep) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if (mc.getConnection() != connection || mc.world == null) return;
            if (scene != mc.world) reset();
            scene = mc.world;
            Notice notice = new Notice();
            notice.kind = MathHelper.clamp(kind, 0, ACCENT.length - 1);
            if (heading instanceof TextComponentTranslation) {
                String key = ((TextComponentTranslation) heading).getKey();
                notice.portal = "necrocraft.gate.opened.title".equals(key) || "necrocraft.gate.lair_opened.title".equals(key);
            }
            notice.title = heading.getUnformattedText();
            notice.body = words.getUnformattedText().replaceFirst("^\\[[^\\]]{1,12}\\]\\s*", "");
            // The heading is not repeated at the start of the words.
            if (notice.body.startsWith(notice.title + ". ") || notice.body.startsWith(notice.title + ": ")) {
                String rest = notice.body.substring(notice.title.length() + 2);
                if (!rest.isEmpty()) notice.body = Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
            }
            notice.keep = keep;
            // The same words are not queued twice.
            if (current != null && current.body.equals(notice.body)) return;
            for (Notice waiting : QUEUE) if (waiting.body.equals(notice.body)) return;
            if (QUEUE.size() >= 6) return;
            // A warning does not wait behind a long explanation.
            if (notice.kind == DANGER && current != null && current.kind != DANGER) {
                age = Math.max(age, life - CLOSE);
                QUEUE.addFirst(notice);
            } else QUEUE.add(notice);
        });
    }

    /** A long text is written faster, so nobody waits more than a few seconds for its end. */
    private static float speed(Notice notice) { return Math.max(LETTERS, notice.body.length() / 4F); }

    private static void reset() {
        QUEUE.clear();
        drop();
    }

    private static void drop() {
        current = null;
        if (title != null) title.texture.deleteGlTexture();
        for (Words line : lines) line.texture.deleteGlTexture();
        title = null;
        lines.clear();
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.nanoTime();
        float passed = Math.min(.1F, (now - drawn) * 1e-9F);
        drawn = now;
        if (mc.world == null || mc.world != scene || mc.gameSettings.hideGUI) return;
        // An open screen holds the notice back, so nothing is missed behind a menu.
        if (mc.currentScreen != null) return;
        // The portal notification already reached chat. Wait until the stone's
        // short ceremony finishes before the large banner covers the world.
        Notice next = current == null ? QUEUE.peek() : current;
        if (next != null && next.portal && RunePortalRitualFx.isShowing()) return;
        ScaledResolution screen = event.getResolution();
        if (current == null) {
            if (QUEUE.isEmpty()) return;
            current = QUEUE.poll();
            age = 0;
            build(mc, screen);
            mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(
                    current.kind == DANGER ? SoundEvents.BLOCK_NOTE_BASS : SoundEvents.BLOCK_NOTE_CHIME,
                    current.kind == DANGER ? .5F : current.kind == ROYAL ? .8F : 1.2F));
        } else if (builtFor != mc.displayHeight) {
            build(mc, screen);
        }
        age += passed;
        if (current.keep && age >= life - CLOSE) {
            current.keep = false;
            mc.ingameGUI.getChatGUI().printChatMessage(new TextComponentString(
                    TextFormatting.AQUA + "[" + current.title + "] " + TextFormatting.GRAY + current.body));
        }
        if (age >= life) {
            drop();
            return;
        }
        render(mc, screen);
    }

    // ------------------------------------------------------------------------------------------------ words

    private static Font font(int style, int size, String... wanted) {
        if (families == null)
            families = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String name : wanted) if (families.contains(name)) return new Font(name, style, size);
        return new Font(Font.SANS_SERIF, style, size);
    }

    private static List<String> wrap(String text, FontMetrics metrics, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && metrics.stringWidth(line + " " + word) > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    /** White words on a clear ground, with a halo of the accent colour. */
    private static Words words(String text, Font font, int halo, Color top, Color bottom, float spacing) {
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = probe.createGraphics();
        java.util.Map<java.awt.font.TextAttribute, Object> attributes = new java.util.HashMap<>();
        attributes.put(java.awt.font.TextAttribute.TRACKING, spacing);
        Font spaced = font.deriveFont(attributes);
        FontMetrics metrics = g.getFontMetrics(spaced);
        int glow = Math.max(3, font.getSize() / 7);
        Words words = new Words();
        words.width = metrics.stringWidth(text) + glow * 4;
        words.height = metrics.getHeight() + glow * 2;
        g.dispose();
        BufferedImage image = new BufferedImage(words.width, words.height, BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(spaced);
        int x = glow * 2, y = glow + metrics.getAscent();
        Color shade = new Color(halo >> 16 & 255, halo >> 8 & 255, halo & 255, 22);
        g.setColor(shade);
        for (int r = glow; r > 0; r -= Math.max(1, glow / 3))
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * i / 6;
                g.drawString(text, (float) (x + Math.cos(a) * r), (float) (y + Math.sin(a) * r));
            }
        g.setColor(new Color(0, 0, 0, 150));
        g.drawString(text, x + 1, y + 2);
        g.setPaint(new GradientPaint(0, y - metrics.getAscent(), top, 0, y, bottom));
        g.drawString(text, x, y);
        g.dispose();
        words.texture = new DynamicTexture(image);
        return words;
    }

    private static void build(Minecraft mc, ScaledResolution screen) {
        Notice notice = current;
        current = null;
        drop();
        current = notice;
        builtFor = mc.displayHeight;
        int size = MathHelper.clamp(mc.displayHeight / 36, 15, 40), accent = ACCENT[notice.kind];
        // Long explanations are set a little smaller and wider, to keep clear of the crosshair.
        boolean longRead = notice.body.length() > LONG;
        if (longRead) size = Math.max(14, size * 6 / 7);
        Font head = notice.kind == ROYAL ? font(Font.BOLD, size * 8 / 5, "Georgia", "Cambria")
                : font(Font.BOLD, size * 8 / 5, "Bahnschrift", "Segoe UI", "Arial");
        Font text = font(Font.PLAIN, size, "Segoe UI Semibold", "Segoe UI", "Bahnschrift", "Arial");
        Color tint = new Color(mix(0xffffff, accent, .55F));
        title = words(notice.title, head, accent, notice.kind == ROYAL ? new Color(0xfff3c4) : Color.WHITE,
                notice.kind == ROYAL ? new Color(0xffc84a) : tint, .09F);
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = probe.createGraphics();
        List<String> split = wrap(notice.body, g.getFontMetrics(text), (int) (mc.displayWidth * (longRead ? .66F : .52F)));
        g.dispose();
        for (String line : split) lines.add(words(line, text, accent, Color.WHITE, new Color(0xcfdcee), .01F));
        life = OPEN + notice.body.length() / speed(notice) + 7F + Math.max(0, notice.body.length() - LONG) / 14F + CLOSE;
    }

    private static int mix(int a, int b, float part) {
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8)
            out |= (int) ((a >> shift & 255) + ((b >> shift & 255) - (a >> shift & 255)) * part) << shift;
        return out;
    }

    // ------------------------------------------------------------------------------------------------ drawing

    private static float ease(float t) {
        t = MathHelper.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    private static void rect(float x, float y, float right, float bottom, int alpha, int color) {
        if (right > x && bottom > y && alpha > 3)
            Gui.drawRect(Math.round(x), Math.round(y), Math.round(right), Math.round(bottom), MathHelper.clamp(alpha, 0, 255) << 24 | color);
    }

    /** Everything is laid out in real pixels, so the smooth letters stay sharp at any GUI scale. */
    private static void render(Minecraft mc, ScaledResolution screen) {
        int accent = ACCENT[current.kind];
        boolean danger = current.kind == DANGER;
        float closing = ease((age - (life - CLOSE)) / CLOSE);
        float wide = ease(age / .24F) * (1 - ease((closing - .45F) / .55F));
        float tall = ease((age - .18F) / .3F) * (1 - ease(closing / .6F));
        int pad = title.height / 3, lineHeight = lines.isEmpty() ? 0 : lines.get(0).height * 4 / 5;
        int content = title.width;
        for (Words line : lines) content = Math.max(content, line.width);
        float width = Math.max(content + pad * 4, mc.displayWidth * .42F);
        float height = pad * 3 + title.height + lineHeight * lines.size() + pad;
        float cx = mc.displayWidth / 2F, cy = mc.displayHeight * (current.body.length() > LONG ? .04F : .13F) + height / 2;
        if (danger && age < .7F) {
            cx += MathHelper.sin(age * 95) * (1 - age / .7F) * pad * .8F;
            cy += MathHelper.cos(age * 77) * (1 - age / .7F) * pad * .3F;
        }
        float w = width * wide, h = Math.max(3, height * tall);
        float left = cx - w / 2, right = cx + w / 2, top = cy - h / 2, bottom = cy + h / 2;

        GlStateManager.pushMatrix();
        float unit = 1F / screen.getScaleFactor();
        GlStateManager.scale(unit, unit, 1);
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        float pulse = .5F + .5F * MathHelper.sin(age * (danger ? 9 : 4));
        for (int ring = 6; ring >= 1; ring--)
            rect(left - ring * 3, top - ring * 3, right + ring * 3, bottom + ring * 3, (int) ((8 + 6 * pulse) * wide), accent);
        rect(left, top, right, bottom, (int) (225 * wide), mix(0x050b16, accent, .09F));
        // A sweep of light running down the window, and fine scan lines.
        float sweep = top + (age * .55F % 1) * h;
        for (int i = 0; i < 10; i++) rect(left, Math.max(top, sweep - i * 4), right, Math.min(bottom, sweep - i * 4 + 4), 26 - i * 2, accent);
        for (float y = top + 3; y < bottom; y += 6) rect(left, y, right, y + 1, 18, accent);
        // Rising sparks.
        for (int i = 0; i < 26 && tall > .5F; i++) {
            float t = (age * (.18F + i % 5 * .05F) + i * .137F) % 1;
            float x = left + (i * 0.618034F % 1) * w, y = bottom - t * h;
            rect(x, y, x + 3, y + 3 + i % 3 * 3, (int) ((1 - t) * 150), accent);
        }
        // Edges and the corner brackets that slide into place.
        rect(left, top - 2, right, top + 1, (int) (255 * wide), accent);
        rect(left, bottom - 1, right, bottom + 2, (int) (255 * wide), accent);
        rect(left, top, left + 1, bottom, 120, accent);
        rect(right - 1, top, right, bottom, 120, accent);
        float corner = pad * 1.4F, out = 8 + (1 - ease((age - .2F) / .45F)) * 60;
        int bright = mix(0xffffff, accent, .45F);
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sy = -1; sy <= 1; sy += 2) {
                float x = cx + sx * (w / 2 + out), y = cy + sy * (h / 2 + out);
                rect(Math.min(x, x - sx * corner), y - 2, Math.max(x, x - sx * corner), y + 2, (int) (230 * tall), bright);
                rect(x - 2, Math.min(y, y - sy * corner), x + 2, Math.max(y, y - sy * corner), (int) (230 * tall), bright);
            }

        if (tall > .85F) {
            float fade = 1 - ease(closing / .3F);
            float shown = ease((age - .32F) / .4F) * fade;
            float titleY = top + pad;
            float slide = (1 - ease((age - .32F) / .45F)) * pad * 2;
            // A penalty's heading tears apart now and then.
            boolean glitch = danger && (age < .85F || age % 1.7F < .12F);
            if (glitch) {
                float tear = MathHelper.sin(age * 140) * pad * .5F;
                picture(title, cx - title.width / 2F + tear, titleY, shown * .55F, 0xff2030, 1);
                picture(title, cx - title.width / 2F - tear, titleY + 2, shown * .55F, 0x20d0ff, 1);
            }
            picture(title, cx - title.width / 2F + slide, titleY, shown, 0xffffff, 1);
            float rule = ease((age - .45F) / .5F) * w * .4F;
            float ruleY = titleY + title.height + pad / 4F;
            for (int i = 0; i < 20; i++) {
                float from = rule * i / 20, to = rule * (i + 1) / 20;
                rect(cx + from, ruleY, cx + to, ruleY + 2, (int) ((220 - i * 11) * fade), bright);
                rect(cx - to, ruleY, cx - from, ruleY + 2, (int) ((220 - i * 11) * fade), bright);
            }
            // The body is written out letter by letter, with a cursor of light.
            int total = Math.max(1, current.body.length());
            float written = MathHelper.clamp((age - OPEN) * speed(current) / total, 0, 1);
            float whole = 0;
            for (Words line : lines) whole += line.width;
            float budget = written * whole, y = titleY + title.height + pad;
            for (Words line : lines) {
                float part = MathHelper.clamp(budget / line.width, 0, 1);
                budget -= line.width;
                if (part > 0) {
                    float x = cx - line.width / 2F;
                    picture(line, x, y, fade, 0xffffff, part);
                    if (part < 1) rect(x + line.width * part, y + line.height * .18F, x + line.width * part + 3, y + line.height * .82F, 230, bright);
                }
                y += lineHeight;
            }
            // How long the window will stay.
            rect(left, bottom - 5, left + w * (1 - MathHelper.clamp(age / (life - CLOSE), 0, 1)), bottom - 2, (int) (170 * fade), bright);
        }

        GlStateManager.enableDepth();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    /** Draws the left "part" of a picture of words. */
    private static void picture(Words words, float x, float y, float alpha, int tint, float part) {
        if (alpha <= .03F) return;
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.bindTexture(words.texture.getGlTextureId());
        GlStateManager.color((tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F, alpha);
        int px = Math.round(x), py = Math.round(y);
        int shown = Math.round(words.width * part);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(px, py);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(px, py + words.height);
        GL11.glTexCoord2f(part, 1);
        GL11.glVertex2f(px + shown, py + words.height);
        GL11.glTexCoord2f(part, 0);
        GL11.glVertex2f(px + shown, py);
        GL11.glEnd();
        GlStateManager.color(1, 1, 1, 1);
    }
}
