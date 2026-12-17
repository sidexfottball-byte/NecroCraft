package studio.osx2.necrocraft.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.GateRules;
import studio.osx2.necrocraft.PlayerStats;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.ShadowArmy;
import studio.osx2.necrocraft.ShadowMonarch;

/**
 * The System window, the one menu of the mod: a column of four sections on the left and the open one on the right. The
 * hunter, the creatures and the quests have pages of their own; the gates and the class change are drawn here.
 */
public final class SystemScreen extends GuiScreen {
    @Override public void setWorldAndResolution(net.minecraft.client.Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    private static final int W = 420, H = 262, MENU = 96, HEAD = 26, ENTRY = 40, SHIFT = 13;
    private static final int HERO = 0, CREATURES = 1, QUESTS = 2, GATES = 3;
    private static final String[] ENTRIES = {"hero", "creatures", "quests", "gates"};
    static final int CYAN = 0xff7fd2ff, WHITE = 0xffe4f3ff, MUTED = 0xff86a9c8, LINE = 0xff24527e;

    private static final class Spark {
        float x, y, vx, vy, life;
        int color;
    }

    private final Random random = new Random();
    private final List<Spark> sparks = new ArrayList<>();
    private final float[] hover = new float[128];
    private final HeroPage hero = new HeroPage(this);
    private CreaturePage creatures;
    private final QuestPage quests = new QuestPage(this);
    private PetTreePage tree;
    private String tip;
    private boolean crownTab;
    private boolean wasMonarch = SystemClient.monarch;
    private long askedAt;
    private int chosenGateKind=-1, chosenGateId;
    private int section = HERO;
    private float scale, left, top, mark = HERO, delta;
    private long openedAt, sectionAt, frameAt;

    @Override public void initGui() {
        // Room is left under the window for the line of explanations.
        scale = Math.min((width - 16F) / W, (height - 16F) / (H + 40));
        if (creatures == null) creatures = new CreaturePage(this);
        scale = Math.max(.5F, Math.min(1.6F, scale));
        left = (width - W * scale) / 2;
        top = (height - (H + 26) * scale) / 2;
        if (openedAt == 0) {
            openedAt = sectionAt = frameAt = System.nanoTime();
            sound(SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, 1.4F);
            BestiaryProgressNetwork.requestProgress();
        }
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    static float since(long at) { return (System.nanoTime() - at) * 1e-9F; }

    static float ease(float t) {
        t = Math.max(0, Math.min(1, t)) - 1;
        return 1 + 2.2F * t * t * t + 1.2F * t * t;
    }

    float toward(float value, float target, float speed) { return value + (target - value) * Math.min(1F, delta * speed); }

    void sound(SoundEvent event, float pitch) {
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(event, pitch));
    }

    private static String text(String key, Object... values) { return I18n.format("necrocraft.window." + key, values); }

    /** A line that shrinks to its place instead of losing its last letters. */
    void squeezed(String value, int x, int y, int width, int color) {
        float fit = Math.min(1F, width / (float) Math.max(1, fontRenderer.getStringWidth(value)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(fit, fit, 1);
        fontRenderer.drawStringWithShadow(value, 0, 0, color);
        GlStateManager.popMatrix();
    }

    void label(String value, int x, int y, int color) { fontRenderer.drawStringWithShadow(value, x, y, color); }

    void centred(String value, int x, int y, int width, int color) {
        float fit = Math.min(1F, width / (float) Math.max(1, fontRenderer.getStringWidth(value)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(fit, fit, 1);
        fontRenderer.drawStringWithShadow(value, -fontRenderer.getStringWidth(value) / 2F, 0, color);
        GlStateManager.popMatrix();
    }

    void box(int x, int y, int w, int h, int fill, int edge) {
        drawRect(x, y, x + w, y + h, fill);
        drawRect(x, y, x + w, y + 1, edge);
        drawRect(x, y + h - 1, x + w, y + h, edge);
        drawRect(x, y, x + 1, y + h, edge);
        drawRect(x + w - 1, y, x + w, y + h, edge);
    }

    void bar(int x, int y, int w, float part) {
        drawRect(x, y, x + w, y + 5, 0xff0a1a31);
        float fill = w * Math.max(0, Math.min(1, part));
        if (fill > .05F) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(fill / 100F, 1, 1);
            drawGradientRect(0, 0, 100, 5, 0xff8fe8ff, 0xff2f7fd8);
            GlStateManager.popMatrix();
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + fill - 1, y, 0);
            drawRect(0, 0, 1, 5, 0xffffffff);
            GlStateManager.popMatrix();
        }
    }

    void burst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, speed = 20 + random.nextDouble() * 80;
            Spark spark = new Spark();
            spark.x = x;
            spark.y = y;
            spark.vx = (float) (Math.cos(angle) * speed);
            spark.vy = (float) (Math.sin(angle) * speed) - 20;
            spark.life = 1;
            spark.color = color;
            sparks.add(spark);
        }
    }

    private int level() { return SystemClient.level(); }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        delta = Math.min(.05F, (now - frameAt) * 1e-9F);
        frameAt = now;
        drawDefaultBackground();
        tip = null;
        int mx = toX(mouseX), my = toY(mouseY);
        float open = ease(since(openedAt) / .35F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left + W * scale / 2, top + H * scale / 2, 0);
        GlStateManager.scale(scale * (.7F + .3F * open), scale * Math.max(.04F, open), 1);
        GlStateManager.translate(-W / 2F, -H / 2F, 0);

        // The frame with a breathing glow around it and a slow scan line.
        float breath = .5F + .5F * (float) Math.sin(since(openedAt) * 2);
        for (int ring = 4; ring >= 1; ring--) {
            int alpha = (int) ((5 - ring) * (8 + 6 * breath));
            box(-ring, -ring, W + ring * 2, H + ring * 2, 0, alpha << 24 | 0x4fc3ff);
        }
        box(0, 0, W, H, 0xf0091426, 0xff4fc3ff);
        for (int i = 0; i < 22; i++) {
            float x = (i * 97 % W) + (float) Math.sin(since(openedAt) + i) * 4;
            float y = H - ((since(openedAt) * (6 + i % 5 * 3) + i * 41) % H);
            drawRect((int) x, (int) y, (int) x + 1, (int) y + 1, 0x66509fe0);
        }
        int scan = (int) ((since(openedAt) * 45) % (H + 60)) - 40;
        for (int i = 0; i < 30; i++) {
            int y = scan + i;
            if (y > 0 && y < H - 1) drawRect(1, y, W - 1, y + 1, (int) (14 * Math.sin(Math.PI * i / 30)) << 24 | 0x70c8ff);
        }

        SmoothFont.appear(openedAt);
        label(text("title"), 10, 9, CYAN);
        if (SystemClient.monarch) label(text("monarch"), 18 + fontRenderer.getStringWidth(text("title")), 9, 0xffffe28a);
        String head = text("level", level());
        String rank = text("rank", I18n.format("necrocraft.system.rank." + SystemClient.rank));
        label(head, W - 10 - fontRenderer.getStringWidth(head), 9, WHITE);
        label(rank, W - 22 - fontRenderer.getStringWidth(head) - fontRenderer.getStringWidth(rank), 9, MUTED);
        drawRect(1, HEAD, W - 1, HEAD + 1, LINE);
        drawRect(MENU, HEAD, MENU + 1, H - 1, LINE);

        drawMenu(mx, my);
        side(58, H - 62, "necrocraft.guide.button", mx, my);
        side(59, H - 46, "necrocraft.team.button", mx, my);
        // The shop is its own window, opened from under the sections.
        boolean shop = inside(mx, my, 4, H - 30, MENU - 7, 24);
        box(4, H - 30, MENU - 7, 24, shop ? 0xff4a3a10 : 0xff2a2208, shop ? 0xffffe28a : 0xffb08a2a);
        centred(I18n.format("necrocraft.shop.button"), MENU / 2, H - 22, MENU - 14, 0xffffd86a);

        SmoothFont.appear(sectionAt);
        GlStateManager.pushMatrix();
        float slide = 1 - ease(since(sectionAt) / .3F);
        GlStateManager.translate(slide * 30, 0, 0);
        if (tree != null) tree.draw(mx, my);
        else if (section == HERO) hero.draw(mx, my);
        else if (section == CREATURES) creatures.draw(mx, my);
        else if (section == QUESTS) quests.draw(mx, my);
        else drawGateSection(mx, my);
        GlStateManager.popMatrix();
        SmoothFont.still();
        drawTip();

        if (SystemClient.monarch && !wasMonarch) {
            wasMonarch = true;
            burst(W / 2F, H / 2F, 0xffe28a, 120);
        }
        drawSparks();
        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private static int entryY(int index) { return HEAD + 8 + index * ENTRY; }

    /** A thin button under the sections. */
    private void side(int id, int y, String key, int mx, int my) {
        button(id, 4, y, MENU - 7, 14, I18n.format(key), true, mx, my);
    }

    private void drawMenu(int mx, int my) {
        mark = toward(mark, section, 14);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, HEAD + 8 + mark * ENTRY, 0);
        drawRect(4, 0, MENU - 3, ENTRY - 4, 0x883ca0e8);
        drawRect(4, 0, 6, ENTRY - 4, 0xff8fe0ff);
        GlStateManager.popMatrix();
        for (int i = 0; i < ENTRIES.length; i++) {
            boolean over = inside(mx, my, 4, entryY(i), MENU - 7, ENTRY - 4);
            hover[i] = toward(hover[i], over ? 1 : 0, 12);
            if (hover[i] > .02F) drawRect(4, entryY(i), MENU - 3, entryY(i) + ENTRY - 4, (int) (hover[i] * 50) << 24 | 0x7fd2ff);
            GlStateManager.pushMatrix();
            GlStateManager.translate(hover[i] * 3, 0, 0);
            label(text("menu." + ENTRIES[i]), 12, entryY(i) + 14, WHITE);
            GlStateManager.popMatrix();
        }
    }

    /** A button that glows and lifts under the pointer. */
    void button(int id, int x, int y, int w, int h, String caption, boolean enabled, int mx, int my) {
        boolean over = enabled && inside(mx, my, x, y, w, h);
        hover[id] = toward(hover[id], over ? 1 : 0, 14);
        int lift = Math.round(hover[id]);
        if (hover[id] > .05F) box(x - 2, y - 2 - lift, w + 4, h + 4, 0, (int) (hover[id] * 150) << 24 | 0x5ab4ff);
        box(x, y - lift, w, h, enabled ? (over ? 0xff1d4a7d : 0xff10294a) : 0xff0d1c30, enabled ? 0xff347bb8 : 0xff22384f);
        centred(caption, x + w / 2, y - lift + (h - 8) / 2, w - 4, enabled ? WHITE : 0xff4d6784);
    }

    void radar(int cx, int cy, int radius, float[] shown) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        for (int ring = 1; ring <= 3; ring++) polygon(GL11.GL_LINE_LOOP, cx, cy, radius * ring / 3F, null, .14F, .32F, .5F, 1);
        float[] values = new float[PlayerStats.COUNT];
        for (int i = 0; i < values.length; i++) values[i] = (10 + shown[i]) / (10 + PlayerStats.CAP);
        polygon(GL11.GL_POLYGON, cx, cy, radius, values, .31F, .75F, 1, .4F);
        polygon(GL11.GL_LINE_LOOP, cx, cy, radius, values, .56F, .88F, 1, 1);
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        for (int i = 0; i < PlayerStats.COUNT; i++) {
            double angle = Math.PI * 2 * i / PlayerStats.COUNT;
            centred(text("short." + i), cx + (int) (Math.sin(angle) * (radius + 12)), cy - (int) (Math.cos(angle) * (radius + 9)) - 4, 30, CYAN);
        }
    }

    private void polygon(int mode, int cx, int cy, float radius, float[] values, float r, float g, float b, float a) {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(mode, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < PlayerStats.COUNT; i++) {
            double angle = Math.PI * 2 * i / PlayerStats.COUNT;
            float reach = radius * (values == null ? 1 : values[i]);
            buffer.pos(cx + Math.sin(angle) * reach, cy - Math.cos(angle) * reach, 0).color(r, g, b, a).endVertex();
        }
        tessellator.draw();
    }

    // ------------------------------------------------------------------------------------------------ the gates

    private static int rankX(int rank) { return 104 + rank * 52; }

    /** The gates and, on the second tab, the change of class. */
    private void drawGateSection(int mx, int my) {
        String[] tabs = {text("menu.gates"), text("menu.monarch")};
        for (int tab = 0; tab < 2; tab++) {
            button(52 + tab, tabX(tab), 29, 152, 11, tabs[tab], true, mx, my);
            if ((tab == 1) == crownTab) drawRect(tabX(tab), 40, tabX(tab) + 152, 41, 0xff8fe0ff);
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, SHIFT, 0);
        if (crownTab) drawMonarch(mx, my - SHIFT);
        else drawGates(mx, my - SHIFT);
        GlStateManager.popMatrix();
    }

    private void drawGates(int mx, int my) {
        if (since(askedAt) > 1) {
            askedAt = System.nanoTime();
            BestiaryProgressNetwork.requestGates();
        }
        int level = level();
        String tip = null;
        // The six ranks: a small turning gate each, how many are closed, and the level it asks for.
        for (int rank = 0; rank < GateRules.COUNT; rank++) {
            int x = rankX(rank), y = HEAD + 8, color = GateRules.COLORS[rank];
            boolean allowed = level >= GateRules.LEVELS[rank], over = inside(mx, my, x, y, 48, 66);
            hover[24 + rank] = toward(hover[24 + rank], over ? 1 : 0, 10);
            float light = hover[24 + rank];
            GlStateManager.pushMatrix();
            GlStateManager.translate(0, -light * 3, 0);
            box(x, y, 48, 66, 0x99122846, over ? 0xff000000 | color : LINE);
            vortex(x + 24, y + 28, 12 + light * 3, allowed ? color : 0x44546a, since(openedAt) * (1 + rank * .15F));
            centred(GateRules.LETTERS[rank], x + 24, y + 24, 20, allowed ? 0xffffffff : 0xff7c8ba0);
            centred(String.valueOf(GateClient.cleared[rank]), x + 24, y + 46, 44, WHITE);
            centred(text("gate_level", GateRules.LEVELS[rank]), x + 24, y + 55, 44, allowed ? MUTED : 0xffff7788);
            if (over) tip = text(allowed ? "gate_open_rank" : "gate_closed_rank", GateRules.LETTERS[rank], GateRules.LEVELS[rank],
                    GateRules.EXPERIENCE[rank], GateClient.cleared[rank]);
            GlStateManager.popMatrix();
        }
        // The gates standing in the world right now.
        box(104, HEAD + 80, 308, 120, 0x99122846, LINE);
        label(text("gates_open"), 112, HEAD + 86, CYAN);
        int[] list = GateClient.gates;
        int count = list.length / GateClient.FIELDS;
        if (count == 0) {
            int y = HEAD + 128;
            for (String line : fontRenderer.listFormattedStringToWidth(text("no_gates"), 270)) {
                centred(line, 258, y, 290, MUTED);
                y += 11;
            }
        }
        int selected=selectedGate();
        boolean surface = mc.player.dimension == 0;
        for (int i = 0; i < count; i++) {
            int at = i * GateClient.FIELDS, rank = GateRules.clamp(list[at]), color = GateRules.COLORS[rank];
            int y = HEAD + 98 + i * 17;
            float enter = ease((since(sectionAt) - i * .05F) / .3F);
            int x = 108;
            GlStateManager.pushMatrix();
            GlStateManager.translate((1 - enter) * 40, 0, 0);
            boolean over = inside(mx, my, x, y, 300, 16);
            hover[32 + i] = toward(hover[32 + i], over || at == selected ? 1 : 0, 10);
            drawRect(x, y, x + 300, y + 16, (int) (hover[32 + i] * 60) << 24 | color);
            int left = Math.max(0, list[at + 4] - (int) since(GateClient.receivedAt));
            drawRect(x, y, x + 2, y + 16, 0xff000000 | color);
            label(text("gate_rank", GateRules.LETTERS[rank]), x + 6, y + 4, 0xff000000 | color);
            if (GateClient.tracking(list[at+GateClient.KIND],list[at+GateClient.ID]))
                drawRect(x+59,y+6,x+63,y+10,0xffb4ffd7);
            label(list[at + 1] + " " + list[at + 2] + " " + list[at + 3], x + 66, y + 4, WHITE);
            double dx = list[at + 1] + .5 - mc.player.posX, dz = list[at + 3] + .5 - mc.player.posZ;
            if (surface) {
                label(text("meters", (int) Math.sqrt(dx * dx + dz * dz)), x + 176, y + 4, MUTED);
                // An arrow that points the way relative to where the player looks.
                float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.rotationYaw;
                arrow(x + 232, y + 8, bearing, 0xff000000 | color);
            }
            // Red and beating when the break is close.
            boolean soon = left < 120;
            String clock = String.format("%d:%02d", left / 60, left % 60);
            label(clock, x + 294 - fontRenderer.getStringWidth(clock), y + 4,
                    soon && (int) (since(openedAt) * 3) % 2 == 0 ? 0xffff5566 : soon ? 0xffffaaaa : WHITE);
            GlStateManager.popMatrix();
        }
        box(104, HEAD + 204, 308, 14, 0x99122846, LINE);
        boolean choose=selected>=0&&!GateClient.tracking(chosenGateKind,chosenGateId);
        boolean cancel=GateClient.canCancel();
        if (choose||cancel) {
            if (choose) button(55,108,HEAD+205,140,12,text("gate_route_start"),true,mx,my);
            if (cancel) button(56,268,HEAD+205,140,12,text("gate_route_stop"),true,mx,my);
            if (tip!=null) this.tip=tip;
        } else centred(tip!=null?tip:text("gates_hint"),258,HEAD+207,300,MUTED);
    }

    private void vortex(int cx, int cy, float radius, int color, float time) {
        for (int arm = 0; arm < 3; arm++)
            for (int i = 0; i < 14; i++) {
                double angle = time * 2.2 + arm * Math.PI * 2 / 3 + i * .24;
                float reach = radius * (1.15F - i / 18F);
                int x = cx + (int) Math.round(Math.cos(angle) * reach), y = cy + (int) Math.round(Math.sin(angle) * reach * 1.15);
                drawRect(x - 1, y - 1, x + 1, y + 1, (220 - i * 13) << 24 | color);
            }
    }

    private void arrow(int cx, int cy, float degrees, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0);
        GlStateManager.rotate(degrees, 0, 0, 1);
        for (int row = 0; row < 4; row++) drawRect(-row - 1, -5 + row * 2, row + 1, -3 + row * 2, color);
        drawRect(-1, 3, 1, 6, color);
        GlStateManager.popMatrix();
    }

    // ------------------------------------------------------------------------------------------------ the class

    private static boolean trialButton(int mx, int my) { return inside(mx, my, 262, HEAD + 188, 144, 22); }

    private boolean[] trials() {
        return new boolean[]{level() >= ShadowMonarch.LEVEL, SystemClient.gatesClosed >= ShadowMonarch.GATES,
                SystemClient.elites >= ShadowMonarch.SHADOWS};
    }

    private boolean trialReady() {
        boolean ready = !SystemClient.monarch;
        for (boolean done : trials()) ready &= done;
        return ready;
    }

    private void drawMonarch(int mx, int my) {
        if (since(askedAt) > 1) {
            askedAt = System.nanoTime();
            BestiaryProgressNetwork.requestProgress();
        }
        boolean crowned = SystemClient.monarch;
        int glow = crowned ? 0xffd36a : 0x8a6bd8;
        // Left card: the figure in rising darkness, and the crown over it once it is earned.
        box(104, HEAD + 8, 150, 208, 0x99122846, crowned ? 0xffffd36a : LINE);
        for (int i = 0; i < 26; i++) {
            float t = (since(openedAt) * (.25F + i % 4 * .07F) + i * .173F) % 1;
            int x = 124 + i * 37 % 110 + (int) (Math.sin(t * 7 + i) * 4), y = HEAD + 112 - (int) (t * 90);
            drawRect(x, y, x + 2, y + 4, (int) ((1 - t) * 190) << 24 | glow);
        }
        GlStateManager.color(1, 1, 1, 1);
        GuiInventory.drawEntityOnScreen(179, HEAD + 112, 40, 179 - mx, HEAD + 55 - my, mc.player);
        GlStateManager.enableBlend();
        if (crowned) crown(179, HEAD + 22 + (int) Math.round(Math.sin(since(openedAt) * 2) * 2));
        centred(text("monarch"), 179, HEAD + 119, 140, crowned ? 0xffffe28a : MUTED);
        int y = HEAD + 134;
        String[] gifts = {text("gift.power", ShadowMonarch.POWER_PERCENT), text("gift.mana", ShadowMonarch.MANA_PERCENT),
                text("gift.cost"), text("gift.extraction", ShadowMonarch.EXTRACTION_BONUS),
                text("gift.army", studio.osx2.necrocraft.SquadRules.LIMIT)};
        for (String gift : gifts) {
            for (String line : fontRenderer.listFormattedStringToWidth(gift, 140)) {
                label(line, 110, y, crowned ? WHITE : MUTED);
                y += 10;
            }
            y += 3;
        }

        // Right card: the three conditions and the way into the trial.
        box(258, HEAD + 8, 154, 208, 0x99122846, LINE);
        label(text("trials"), 266, HEAD + 15, CYAN);
        boolean[] done = trials();
        String[] counts = {level() + "/" + ShadowMonarch.LEVEL, SystemClient.gatesClosed + "/" + ShadowMonarch.GATES,
                SystemClient.elites + "/" + ShadowMonarch.SHADOWS};
        for (int i = 0; i < done.length; i++) {
            boolean met = done[i] || crowned;
            float enter = ease((since(sectionAt) - i * .08F) / .35F);
            int x = 262, row = HEAD + 30 + i * 36;
            GlStateManager.pushMatrix();
            GlStateManager.translate((1 - enter) * 40, 0, 0);
            box(x, row, 146, 32, met ? 0x6620603c : 0x66101c30, met ? 0xff4fd28a : LINE);
            label(met ? "\u2714" : String.valueOf(i + 1), x + 6, row + 12, met ? 0xff8affb4 : MUTED);
            int line = row + 5;
            for (String part : fontRenderer.listFormattedStringToWidth(text("trial." + i), 122)) {
                label(part, x + 18, line, WHITE);
                line += 10;
            }
            if (!counts[i].isEmpty() && !crowned) label(counts[i], x + 140 - fontRenderer.getStringWidth(counts[i]), row + 22, MUTED);
            GlStateManager.popMatrix();
        }
        button(51, 262, HEAD + 188, 144, 22, text(crowned ? "marshal_begin" : "trial_begin"), crowned || trialReady(), mx, my);
    }

    /** A small golden crown. */
    private void crown(int cx, int top) {
        drawRect(cx - 12, top + 7, cx + 12, top + 12, 0xffffd36a);
        for (int point = -1; point <= 1; point++)
            for (int row = 0; row < 7; row++)
                drawRect(cx + point * 9 - row / 2 - 1, top + row, cx + point * 9 + row / 2 + 1, top + row + 1, 0xffffe28a);
        drawRect(cx - 2, top + 8, cx + 2, top + 11, 0xffb56bff);
    }

    private void drawSparks() {
        for (Iterator<Spark> i = sparks.iterator(); i.hasNext();) {
            Spark spark = i.next();
            spark.life -= delta * 1.3F;
            if (spark.life <= 0) {
                i.remove();
                continue;
            }
            spark.vy += 90 * delta;
            spark.x += spark.vx * delta;
            spark.y += spark.vy * delta;
            drawRect((int) spark.x, (int) spark.y, (int) spark.x + 2, (int) spark.y + 2, (int) (spark.life * 255) << 24 | spark.color);
        }
    }

    // ------------------------------------------------------------------------------------------------ input

    static boolean inside(int x, int y, int left, int top, int width, int height) {
        return x >= left && y >= top && x < left + width && y < top + height;
    }

    private int toX(int mouseX) { return (int) ((mouseX - left) / scale); }

    private int toY(int mouseY) { return (int) ((mouseY - top) / scale); }

    private static int tabX(int tab) { return 104 + tab * 156; }

    private void open(int next) {
        if (next == section) return;
        section = next;
        sectionAt = System.nanoTime();
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        int mx = toX(mouseX), my = toY(mouseY);
        if (button == 0 && inside(mx, my, 4, H - 30, MENU - 7, 24)) {
            sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            mc.displayGuiScreen(new ShopScreen(this));
            return;
        }
        if (button == 0 && inside(mx, my, 4, H - 62, MENU - 7, 14)) {
            sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            mc.displayGuiScreen(new GuideScreen(this));
            return;
        }
        if (button == 0 && inside(mx, my, 4, H - 46, MENU - 7, 14)) {
            sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            mc.displayGuiScreen(new TeamScreen(this));
            return;
        }
        for (int i = 0; i < ENTRIES.length && button == 0; i++) {
            if (!inside(mx, my, 4, entryY(i), MENU - 7, ENTRY - 4)) continue;
            sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            if (tree != null) {
                tree = null;
                sectionAt = System.nanoTime();
            }
            open(i);
            return;
        }
        if (tree != null) tree.click(mx, my, button);
        else if (section == HERO) hero.click(mx, my, button);
        else if (section == CREATURES) creatures.click(mx, my, button);
        else if (button != 0) return;
        else if (section == QUESTS) quests.click(mx, my);
        else clickGates(mx, my);
    }

    /** Match identity, never the old index in a distance-sorted list. */
    private int selectedGate() {
        for(int at=0;at+GateClient.FIELDS<=GateClient.gates.length;at+=GateClient.FIELDS)
            if(chosenGateKind>=0&&GateClient.gates[at+GateClient.KIND]==chosenGateKind
                    &&GateClient.gates[at+GateClient.ID]==chosenGateId) return at;
        return -1;
    }

    private void clickGates(int mx, int my) {
        for (int tab = 0; tab < 2; tab++)
            if (inside(mx, my, tabX(tab), 29, 152, 11)) {
                crownTab = tab == 1;
                sectionAt = System.nanoTime();
                sound(SoundEvents.UI_BUTTON_CLICK, 1.3F);
                return;
            }
        int y = my - SHIFT;
        if (crownTab) {
            if (trialButton(mx, y) && (SystemClient.monarch || trialReady())) {
                BestiaryProgressNetwork.shadowOrder(ShadowArmy.TRIAL, null);
                burst(mx, my, 0xffe28a, 40);
                sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 1.2F);
            }
            return;
        }
        if (inside(mx,y,268,HEAD+205,140,12)&&GateClient.canCancel()) {
            GateClient.cancel();
            sound(SoundEvents.UI_BUTTON_CLICK,1.3F);
            return;
        }
        if (inside(mx,y,108,HEAD+205,140,12)&&selectedGate()>=0
                &&!GateClient.tracking(chosenGateKind,chosenGateId)) {
            GateClient.choose(chosenGateKind,chosenGateId);
            sound(SoundEvents.UI_BUTTON_CLICK,1.3F);
            return;
        }
        for (int i = 0; i < GateClient.gates.length / GateClient.FIELDS; i++)
            if (inside(mx, y, 108, HEAD + 98 + i * 17, 300, 16)) {
                int at=i*GateClient.FIELDS;
                chosenGateKind=GateClient.gates[at+GateClient.KIND];
                chosenGateId=GateClient.gates[at+GateClient.ID];
                burst(mx, my, GateRules.COLORS[GateRules.clamp(GateClient.gates[i * GateClient.FIELDS])], 14);
                sound(SoundEvents.UI_BUTTON_CLICK, 1.3F);
            }
        for (int rank = 0; rank < GateRules.COUNT; rank++)
            if (inside(mx, y, rankX(rank), HEAD + 8, 48, 66)) {
                burst(rankX(rank) + 24, HEAD + 36 + SHIFT, GateRules.COLORS[rank], 22);
                sound(SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, .8F + rank * .12F);
            }
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && tree == null && section == CREATURES)
            creatures.scroll(toX(Mouse.getEventX() * width / mc.displayWidth), -Integer.signum(wheel));
    }

    @Override protected void keyTyped(char typed, int key) throws IOException {
        if (tree != null) {
            if (tree.key(typed, key)) return;
        } else if (section == CREATURES && creatures.key(typed, key)) return;
        if (BestiaryClient.isBestiaryKey(key)) {
            mc.displayGuiScreen(null);
            mc.setIngameFocus();
        } else super.keyTyped(typed, key);
    }

    /** The window opened straight on a creature's skill tree, returning to the screen that asked for it. */
    static SystemScreen petTree(GuiScreen back, ServantType type, BestiaryPreview entry, EntityLiving live) {
        SystemScreen screen = new SystemScreen();
        screen.section = CREATURES;
        screen.mark = CREATURES;
        screen.tree = new PetTreePage(screen, back, type, entry, live);
        return screen;
    }

    void openTree(ServantType type, BestiaryPreview entry) {
        tree = new PetTreePage(this, null, type, entry, null);
        sectionAt = System.nanoTime();
    }

    void closeTree() {
        sound(SoundEvents.UI_BUTTON_CLICK, 1F);
        if (tree.outer != null) {
            mc.displayGuiScreen(tree.outer);
            return;
        }
        tree = null;
        sectionAt = System.nanoTime();
    }

    // ------------------------------------------------------------------------------------------------ for the pages

    FontRenderer font() { return fontRenderer; }

    float screenScale() { return scale; }

    long sectionAt() { return sectionAt; }

    /** The line at the bottom of the window that explains whatever is under the pointer. */
    void tip(String text) { tip = text; }

    /** Wrapped text of at most so many lines; returns where the next block may start. */
    int paragraph(String text, int x, int y, int width, int lines, int color) {
        int count = 0;
        for (String line : fontRenderer.listFormattedStringToWidth(text, width)) {
            if (count++ >= lines) break;
            label(line, x, y, color);
            y += 10;
        }
        return y;
    }

    private void drawTip() {
        if (tip == null) return;
        List<String> lines = fontRenderer.listFormattedStringToWidth(tip, W - 20);
        int height = lines.size() * 10 + 4, y = H + 6;
        box(0, y, W, height, 0xf0091426, LINE);
        for (int i = 0; i < lines.size(); i++) centred(lines.get(i), W / 2, y + 3 + i * 10, W - 12, WHITE);
    }
}