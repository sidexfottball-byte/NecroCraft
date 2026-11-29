package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PlayerUpgrade;

import java.util.Locale;

import static studio.osx2.necrocraft.client.BestiaryStyle.*;

/** Player upgrades only; servant skill pages are independent. Coordinates are in book pixels. */
final class PlayerSkillTree extends Gui {
    private static final String TEXT = "necrocraft.bestiary.reference.tree.";
    private static final ResourceLocation ICONS = new ResourceLocation(NecroCraft.ID, "textures/gui/player_skill_icons.png");
    private static final ResourceLocation GILDING = new ResourceLocation(NecroCraft.ID, "textures/gui/player_skill_gilding.png");
    private static final int ATLAS = 512, MEDALLION_V = 400, MEDALLION_UV = 88, MEDALLION_SIZE = 44;
    private static final int BRASS = 0xffd6a563, BRASS_SHADE = 0xff805d3d;

    private static final int BUY_X = 365, BUY_Y = 228, BUY_W = 193, BUTTON_H = 22;
    private static final long TIMEOUT = 3_000_000_000L;
    private static final Node[] NODES = {
            new Node(PlayerUpgrade.LUCK, 132, 191, 0xffd7ae68),
            new Node(PlayerUpgrade.RESERVE, 190, 115, 0xff94b9bb),
            new Node(PlayerUpgrade.FLOW, 254, 176, 0xffa8b879),
            new Node(PlayerUpgrade.UNBROKEN, 190, 193, 0xffdba98c)
    };

    enum Control { LUCK, RESERVE, FLOW, UNBROKEN, REVIEW, CONFIRM, CANCEL, BACK }
    private static final Control[] CONTROLS = Control.values();
    private final float[] hover = new float[CONTROLS.length];
    private final float[] depth = new float[CONTROLS.length];
    private Node selected, pending, ranked;
    private Control held, released;
    private boolean confirming, timedOut;
    private int requestedRank;
    private long selectedAt, previousFrame, sentAt, rankedAt, releasedAt;

    void open() {
        previousFrame = System.nanoTime();
        selected = null;
        confirming = false;
        timedOut = false;
        held = released = null;
        java.util.Arrays.fill(hover, 0);
        java.util.Arrays.fill(depth, 0);
    }

    boolean sync(int[] ranks) {
        if (pending != null && rank(pending, ranks) > requestedRank) {
            ranked = pending;
            rankedAt = System.nanoTime();
            pending = null;
            timedOut = false;
            return true;
        }
        return false;
    }

    boolean back() {
        cancelPress();
        if (confirming) confirming = false;
        else if (selected != null) selected = null;
        else return false;
        timedOut = false;
        selectedAt = System.nanoTime();
        return true;
    }

    void tick() {
        if (pending != null && System.nanoTime() - sentAt >= TIMEOUT) {
            pending = null;
            timedOut = true;
            BestiaryProgressNetwork.requestProgress();
        }
    }

    void press(Minecraft mc, int x, int y, int[] ranks) {
        held = controlAt(mc, x, y, ranks);
    }

    void cancelPress() { held = null; }

    Control release(Minecraft mc, int x, int y, int[] ranks) {
        Control control = held;
        cancelPress();
        if (control == null || control != controlAt(mc, x, y, ranks)) return null;
        long now = System.nanoTime();
        depth[control.ordinal()] = 1F;
        released = control;
        releasedAt = now;
        switch (control) {
            case LUCK:
            case RESERVE:
            case FLOW:
            case UNBROKEN:
                Node node = NODES[control.ordinal()];
                if (selected != node) {
                    selected = node;
                    selectedAt = now;
                    timedOut = false;
                }
                break;
            case REVIEW:
                confirming = true;
                selectedAt = now;
                break;
            case CONFIRM:
                pending = selected;
                requestedRank = rank(pending, ranks);
                sentAt = now;
                confirming = false;
                selectedAt = now;
                timedOut = false;
                BestiaryProgressNetwork.requestPlayerUpgrade(pending.upgrade);
                break;
            case CANCEL: back(); break;
            case BACK: break; // The screen owns page navigation.
        }
        return control;
    }

    private Control controlAt(Minecraft mc, int x, int y, int[] ranks) {
        if (inside(x, y, 76, 279, 106, 20)) return Control.BACK;
        if (!confirming) {
            for (int i = 0; i < NODES.length; ++i) if (NODES[i].over(x, y)) return CONTROLS[i];
        }
        if (confirming && inside(x, y, 465, BUY_Y, 93, BUTTON_H)) return Control.CANCEL;
        if (selected == null || !canBuy(mc, selected, ranks)) return null;
        if (confirming && inside(x, y, BUY_X, BUY_Y, 94, BUTTON_H)) return Control.CONFIRM;
        if (!confirming && inside(x, y, BUY_X, BUY_Y, BUY_W, BUTTON_H)) return Control.REVIEW;
        return null;
    }

    void draw(Minecraft mc, int x, int y, int[] ranks) {
        FontRenderer font = mc.fontRenderer;
        long now = System.nanoTime();
        long delta = now - previousFrame;
        previousFrame = now;
        Control hot = controlAt(mc, x, y, ranks);
        float hoverStep = approachStep(delta, 60_000_000F);
        float pressStep = approachStep(delta, 34_000_000F);
        float releaseStep = approachStep(delta, 84_000_000F);
        for (Control control : CONTROLS) {
            int i = control.ordinal();
            boolean pointed = hot == control && (held == null || held == control);
            boolean down = pointed && held == control;
            hover[i] += ((pointed ? 1F : 0F) - hover[i]) * hoverStep;
            depth[i] += ((down ? 1F : 0F) - depth[i]) * (down ? pressStep : releaseStep);
        }
        gilding(mc, 76, 70, 0, 0, 456, 392, 228, 196, 1F);
        gilding(mc, 349, 70, 0, 0, 456, 392, 225, 196, 1F);
        center(font, text("map"), 190, 80, 214, PAPER);
        rule(103, 277, 94);

        for (int i = 0; i < NODES.length; ++i) {
            Node node = NODES[i];
            if (node.y > 162) {
                int line = blend(BRASS_SHADE, BRASS, node == selected ? 1F : hover[i]);
                drawRect(Math.min(node.x, 190), 162, Math.max(node.x, 190) + 1, 163, line);
                drawRect(node.x, 162, node.x + 1, node.y - 21, line);
                diamond(node.x, 162, 2, line);
            }
        }
        drawRect(190, 156, 191, 163, selected != null ? BRASS : BRASS_SHADE);
        diamond(190, 162, 2, BRASS);
        for (int i = 0; i < NODES.length; ++i) drawNode(mc, NODES[i], ranks, CONTROLS[i], now);
        center(font, text("levels", levels(mc)), 190, 249, 214, PAPER);
        drawDetails(mc, ranks, now);
        button(font, I18n.format("necrocraft.bestiary.reference.back"), Control.BACK, 76, 279, 106, 20, true, now);
    }

    private void drawNode(Minecraft mc, Node node, int[] ranks, Control control, long now) {
        FontRenderer font = mc.fontRenderer;
        int rank = rank(node, ranks);
        int x = node.x, y = node.y;
        float focus = hover[control.ordinal()];
        float press = depth[control.ordinal()];
        float pulse = node == ranked ? 1F - fraction(now - rankedAt, 630_000_000L) : 0F;
        boolean active = node == selected;
        float wave = releaseWave(control, now);
        if (wave > 0F) {
            int size = MEDALLION_SIZE + 2 + Math.round(8F * (1F - wave));
            gilding(mc, x - size / 2, y - size / 2, 2 * MEDALLION_UV, MEDALLION_V,
                    MEDALLION_UV, MEDALLION_UV, size, size, wave * wave * .65F);
        }
        int inset = Math.round(2F * press);
        int medal = MEDALLION_SIZE - 2 * inset;
        int left = x - medal / 2, top = y - medal / 2 + inset;
        gilding(mc, left, top, 0, MEDALLION_V, MEDALLION_UV, MEDALLION_UV, medal, medal, 1F);
        float gleam = Math.max(pulse, active ? 1F : focus * .8F) * (1F - press * .25F);
        if (gleam > .02F) gilding(mc, left, top, MEDALLION_UV, MEDALLION_V, MEDALLION_UV, MEDALLION_UV, medal, medal, gleam);
        int size = 28 + Math.round(3 * focus - 4 * press);
        icon(mc, node, x - size / 2, y - size / 2 + inset, size);
        if (pulse > 0F) drawRankSparks(x, y, GOLD, pulse);
        center(font, title(node), x, y + 26, 108, active ? PAPER : BODY_TEXT);
        for (int i = 0; i < node.upgrade.maxRank(); i++) {
            int p = x - (node.upgrade.maxRank()-1)*4 + i * 8;
            diamond(p, y + 39, 2, i < rank ? blend(node.color, PAPER, pulse * .65F) : BRASS_SHADE);
            if (i >= rank) drawRect(p, y + 39, p + 1, y + 40, DARK);
        }
    }

    private void drawDetails(Minecraft mc, int[] ranks, long now) {
        FontRenderer font = mc.fontRenderer;
        if (selected == null) {
            center(font, text("details"), 461, 116, 192, PAPER);
            rule(372, 550, 130);
            font.drawSplitString(text("choose"), 371, 138, 181, BODY_TEXT);
            font.drawSplitString(text("choose_cost", PlayerUpgrade.XP_COST), 371, 192, 181, BODY_TEXT);
            return;
        }
        Node node = selected;
        int rank = rank(node, ranks);
        boolean max = rank >= node.upgrade.maxRank();
        float settling = 1F - fraction(now - selectedAt, 210_000_000L);
        int slide = Math.round(7F * settling * settling * settling);
        icon(mc, node, 365, 84 + slide, 30);
        label(font, title(node), 406, 87 + slide, 145, PAPER);
        label(font, text("rank", rank, node.upgrade.maxRank()), 406, 103 + slide, 145, BODY_TEXT);
        rule(365, 558, 122);
        if (released == Control.REVIEW || released == Control.CONFIRM || released == Control.CANCEL) {
            float t = fraction(now - releasedAt, 280_000_000L);
            if (t < 1F) {
                int end = 365 + Math.round(193F * (1F - (1F - t) * (1F - t)));
                drawRect(365, 122, end, 123, translucent(GOLD, Math.round(225F * (1F - t))));
            }
        }
        if (confirming) {
            label(font, text("confirm_title", rank + 1), 367, 135 + slide, 189, PAPER);
            font.drawSplitString(text("confirm_body", PlayerUpgrade.XP_COST), 367, 153 + slide, 189, BODY_TEXT);
        } else {
            String detail = node.upgrade == PlayerUpgrade.UNBROKEN && !locked(node) ? "unbroken.ready_body" : node.key + ".body";
            font.drawSplitString(text(detail), 367, 133 + slide, 189, BODY_TEXT);
        }
        label(font, text("current", effect(node, rank)), 367, 180, 189, BODY_TEXT);
        if (!max) label(font, text("next", effect(node, rank + 1)), 367, 194, 189, PAPER);

        boolean allowed = canBuy(mc, node, ranks);
        if (confirming) {
            button(font, text("confirm"), Control.CONFIRM, BUY_X, BUY_Y, 94, BUTTON_H, allowed, now);
            button(font, text("cancel"), Control.CANCEL, 465, BUY_Y, 93, BUTTON_H, true, now);
        } else {
            String action = pending != null ? "saving" : max ? "maxed" : locked(node) ? "trial_required" : allowed ? "review" : "not_enough";
            button(font, text(action, PlayerUpgrade.XP_COST), Control.REVIEW, BUY_X, BUY_Y, BUY_W, BUTTON_H, allowed, now);
            if (timedOut) label(font, text("timeout"), 367, 212, 189, 0xfff3ad8e);
            else if (node == ranked && now - rankedAt < 1_200_000_000L) label(font, text("upgraded"), 367, 212, 189, GREEN);
        }
    }

    private void button(FontRenderer font, String caption, Control control, int x, int y, int w, int h,
                        boolean enabled, long now) {
        float focus = enabled ? hover[control.ordinal()] : 0F;
        float press = enabled ? depth[control.ordinal()] : 0F;
        int sink = Math.round(2F * press);
        int edge = enabled ? blend(GOLD, GREEN, focus) : FRAME_MUTED;
        int body = enabled ? blend(blend(DARK, HOVER_BODY, focus), INK, press * .65F) : DARK;
        int top = y + sink;
        int height = h - sink;
        bevel(x + 1, top + 2, w, height, 5, 0x80301b10);
        bevel(x, top, w, height, 5, edge);
        bevel(x + 1, top + 1, w - 2, height - 2, 4, body);
        if (enabled) {
            float glint = releaseWave(control, now);
            drawRect(x + 6, top + 1, x + w - 6, top + 2, blend(edge, PAPER, .22F + glint * .35F));
            diamond(x + 7, top + height / 2, 1, edge);
            diamond(x + w - 8, top + height / 2, 1, edge);
        }
        center(font, caption, x + w / 2, y + (h - 8) / 2 + sink, w - 8, enabled ? PAPER : MUTED);
    }

    private float releaseWave(Control control, long now) {
        return control == released ? 1F - fraction(now - releasedAt, 265_000_000L) : 0F;
    }

    private static void rule(int left, int right, int y) {
        drawRect(left, y, right, y + 1, BRASS_SHADE);
        diamond((left + right) / 2, y, 2, BRASS);
    }

    private static void diamond(int x, int y, int radius, int color) {
        for (int row = -radius; row <= radius; ++row) {
            int half = radius - Math.abs(row);
            drawRect(x - half, y + row, x + half + 1, y + row + 1, color);
        }
    }

    private static void bevel(int x, int y, int w, int h, int cut, int color) {
        drawRect(x, y + cut, x + w, y + h - cut, color);
        for (int row = 0; row < cut; ++row) {
            int inset = cut - row;
            drawRect(x + inset, y + row, x + w - inset, y + row + 1, color);
            drawRect(x + inset, y + h - row - 1, x + w - inset, y + h - row, color);
        }
    }

    private void drawRankSparks(int x, int y, int color, float remaining) {
        int dx = 22 + Math.round(9F * (1F - remaining));
        int dy = 7 + Math.round(8F * (1F - remaining));
        int c = translucent(blend(color, 0xffffffff, .45F), Math.round(240F * remaining));
        for (int side = -1; side <= 1; side += 2) {
            int px = x + side * dx, py = y - dy;
            drawRect(px - 2, py, px + 3, py + 1, c);
            drawRect(px, py - 2, px + 1, py + 3, c);
            drawRect(px, y + dy, px + 2, y + dy + 2, c);
        }
    }

    private static void icon(Minecraft mc, Node node, int x, int y, int size) {
        if (node.upgrade == PlayerUpgrade.UNBROKEN) {
            RitualWheel.medallion(mc, 9, x + size/2, y + size/2, size, !locked(node));
            return;
        }
        sprite(mc, ICONS, x, y, 24 * node.upgrade.ordinal(), 0, 24, 24, size, size, 72, 24, 1F);
    }

    private static void gilding(Minecraft mc, int x, int y, int u, int v, int sw, int sh, int w, int h, float alpha) {
        sprite(mc, GILDING, x, y, u, v, sw, sh, w, h, ATLAS, ATLAS, alpha);
    }

    private static void sprite(Minecraft mc, ResourceLocation texture, int x, int y, int u, int v,
                               int sw, int sh, int w, int h, int tw, int th, float alpha) {
        mc.getTextureManager().bindTexture(texture);
        GlStateManager.color(1, 1, 1, alpha);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        drawScaledCustomSizeModalRect(x, y, u, v, sw, sh, w, h, tw, th);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
    }

    private static void center(FontRenderer font, String value, int x, int y, int width, int color) {
        String fitted = font.trimStringToWidth(value, width);
        label(font, fitted, x - font.getStringWidth(fitted) / 2, y, width, color);
    }

    private static void label(FontRenderer font, String value, int x, int y, int width, int color) {
        font.drawString(font.trimStringToWidth(value, width), x, y, color, false);
    }

    private boolean canBuy(Minecraft mc, Node node, int[] ranks) {
        return pending == null && mc.player != null && mc.player.isEntityAlive() && !mc.player.isSpectator()
                && !locked(node) && levels(mc) >= PlayerUpgrade.XP_COST && rank(node, ranks) < node.upgrade.maxRank();
    }

    private static boolean locked(Node node) {
        return node.upgrade == PlayerUpgrade.UNBROKEN && (RitualWheel.trialFlags & studio.osx2.necrocraft.PersonalTrials.ENDURED) == 0;
    }

    private static String effect(Node node, int rank) {
        switch (node.upgrade) {
            case LUCK: return text("effect.luck", rank * 2);
            case RESERVE: return text("effect.reserve", node.upgrade.manaBonus(rank));
            case UNBROKEN: return text(rank == 0 ? "effect.unbroken_off" : "effect.unbroken");
            default: return text("effect.flow", node.upgrade.regenerationTicks(rank));
        }
    }

    private static int rank(Node node, int[] ranks) { return ranks[node.upgrade.ordinal()]; }
    private static int levels(Minecraft mc) { return mc.player == null ? 0 : mc.player.experienceLevel; }
    private static String title(Node node) { return text(node.key); }
    private static String text(String key, Object... args) { return I18n.format(TEXT + key, args); }
    private static float approachStep(long delta, float duration) { return 1F - (float) Math.exp(-delta / duration); }
    private static int translucent(int color, int alpha) { return alpha << 24 | color & 0xffffff; }
    private static float fraction(long elapsed, long duration) { return Math.max(0F, Math.min(1F, (float) elapsed / duration)); }
    private static boolean inside(int x, int y, int l, int t, int w, int h) { return x >= l && x < l + w && y >= t && y < t + h; }

    private static int blend(int from, int to, float amount) {
        int result = 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int base = from >> shift & 255;
            result |= (base + Math.round(((to >> shift & 255) - base) * amount)) << shift;
        }
        return result;
    }

    private static final class Node {
        final PlayerUpgrade upgrade;
        final String key;
        final int x, y, color;

        Node(PlayerUpgrade upgrade, int x, int y, int color) {
            this.upgrade = upgrade;
            this.key = upgrade.name().toLowerCase(Locale.ROOT);
            this.x = x;
            this.y = y;
            this.color = color;
        }

        boolean over(int px, int py) { return inside(px, py, x - 22, y - 22, 44, 64); }
    }
}
