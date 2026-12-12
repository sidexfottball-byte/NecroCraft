package studio.osx2.necrocraft.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.QueenVariant;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SoulProgress;

/**
 * The skill tree of one creature, inside the System window: five nodes on the left, the chosen one on the right.
 * Hover ids 120 to 126 of the window belong to this page.
 */
final class PetTreePage {
    private static final String[] STATS = {"vitality", "power", "ward", "agility", "breath"};
    private static final int[] X = {122, 153, 184, 215, 246}, Y = {102, 134, 150, 134, 102};
    private static final int[] COLORS = {0xfff497a0, 0xffecad70, 0xffa5c7e7, 0xff9bd3ac, 0xffd5a8e7};
    private static final int CARD_X = 268, CARD_W = 144;

    private final SystemScreen ui;
    /** The screen to return to, or null when the tree was opened from the window itself. */
    final GuiScreen outer;
    private final ServantType type;
    private final BestiaryPreview entry;
    private final boolean usable;
    private final float[] grow = new float[5];
    private final long born = System.nanoTime();
    private EntityLivingBase model;
    private SoulProgress soul;
    private int node = 5, pending = -1, lastRank, rankedNode = -1;
    private boolean abilities, confirm;
    private KeyBinding editing;
    private String bindingError;
    private long previewAt, clickedAt = born, requestedAt, rankedAt;
    private float shownXp;

    PetTreePage(SystemScreen ui, GuiScreen outer, ServantType type, BestiaryPreview entry, EntityLiving live) {
        this.ui = ui;
        this.outer = outer;
        this.type = type;
        this.entry = entry;
        usable = live != null;
        if (live != null && live.world != null) {
            EntityLiving replica = type.create(live.world);
            for (EntityEquipmentSlot slot : EntityEquipmentSlot.values())
                replica.setItemStackToSlot(slot, live.getItemStackFromSlot(slot).copy());
            model = replica;
        }
        soul = BestiaryClient.petSoul(type.id);
        if (type.hasSkills()) {
            node = 0;
            abilities = true;
        }
    }

    private static String text(String key, Object... values) { return I18n.format("necrocraft.pet." + key, values); }

    private void update() {
        SoulProgress next = BestiaryClient.petSoul(type.id);
        if (pending >= 0 && next.rank(pending) > lastRank) {
            rankedNode = pending;
            pending = -1;
            rankedAt = System.nanoTime();
            ui.burst(X[rankedNode % 5], Y[rankedNode % 5], COLORS[rankedNode % 5] & 0xffffff, 40);
            ui.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.6F);
        }
        if (pending >= 0 && SystemScreen.since(requestedAt) > 2) pending = -1;
        soul = next;
    }

    private KeyBinding binding() { return abilities ? BestiaryClient.skillBinding(type, node) : null; }

    private boolean canRaise() { return soul.canRaise(node) && pending < 0; }

    void draw(int mx, int my) {
        update();
        if (SoulProgress.REDOING) {
            drawRedoing(mx, my);
            return;
        }
        if (model == null) model = entry == null ? type.create(ui.mc.world) : entry.createModel(ui.mc.world);
        ui.button(120, 104, 30, 50, 13, "< " + text("back"), true, mx, my);
        ui.button(121, 158, 30, 125, 13, text("abilities"), type.hasSkills(), mx, my);
        ui.button(122, 287, 30, 125, 13, text("traits"), true, mx, my);
        SystemScreen.drawRect(abilities ? 158 : 287, 43, abilities ? 283 : 412, 45, 0xff8fe0ff);
        drawTree(mx, my);
        drawCard(mx, my);

        KeyBinding binding = binding();
        if (binding != null) ui.button(125, 104, 238, 160, 18,
                editing != null ? text("press_key") : text("bind_key", binding.getDisplayName()), true, mx, my);
        else if (abilities) ui.centred(I18n.format("necrocraft.bestiary.binding.automatic"), 184, 243, 156, SystemScreen.MUTED);
        if (abilities && usable) ui.button(126, CARD_X, 238, CARD_W, 18, text("use"), soul.rank(node) > 0, mx, my);
        if (bindingError != null) ui.tip(bindingError);
    }

    /** While the skills and the characteristics of servants are being made anew: only a note, and the way back. */
    private void drawRedoing(int mx, int my) {
        ui.button(120, 104, 30, 50, 13, "< " + text("back"), true, mx, my);
        ui.centred(SummonWheel.name(type), 258, 33, 200, SystemScreen.WHITE);
        float age = SystemScreen.since(born), breath = .5F + .5F * (float) Math.sin(age * 2.4F);
        ui.box(104, 52, 308, 180, 0x99122846, SystemScreen.LINE);
        ui.box(118, 92, 280, 60, 0xcc0d1d36, (int) (120 + 110 * breath) << 24 | 0x4fc3ff);
        ui.centred(text("redoing"), 258, 106, 260, 0xffffe28a);
        ui.centred(text("redoing_hint"), 258, 124, 260, SystemScreen.MUTED);
        // Three dots that run while the work goes on.
        for (int i = 0; i < 3; i++) {
            float lit = .5F + .5F * (float) Math.sin(age * 4 - i * .9F);
            SystemScreen.drawRect(250 + i * 7, 140, 253 + i * 7, 143, (int) (60 + 195 * lit) << 24 | 0x7fd2ff);
        }
        if (type == ServantType.PARROT) ui.centred(text("redoing_scout"), 258, 178, 280, 0xff8fe8a0);
    }

    private void drawTree(int mx, int my) {
        ui.box(104, 48, 160, 186, 0x99122846, SystemScreen.LINE);
        ui.centred(SummonWheel.name(type), 184, 54, 150, SystemScreen.WHITE);
        int accent = COLORS[node % 5];
        float age = SystemScreen.since(born);
        SystemScreen.drawRect(X[0], 76, X[4] + 1, 77, SystemScreen.LINE);
        SystemScreen.drawRect(184, 66, 185, 76, SystemScreen.LINE);
        for (int i = 0; i < 5; i++) SystemScreen.drawRect(X[i], 76, X[i] + 1, Y[i] - 14, i == node % 5 ? accent : SystemScreen.LINE);
        // A light running from the root of the tree to the chosen node.
        int branch = node % 5;
        float across = Math.abs(X[branch] - 184), down = Y[branch] - 90, travel = (across + down) * ((age * .85F) % 1);
        GlStateManager.pushMatrix();
        GlStateManager.translate(184 + Math.signum(X[branch] - 184) * Math.min(across, travel), 76 + Math.max(0, travel - across), 0);
        SystemScreen.drawRect(-1, -1, 2, 2, 0xffffffff);
        GlStateManager.popMatrix();

        for (int i = 0; i < 5; i++) {
            int index = abilities ? i : 5 + i;
            boolean selected = node == index, over = SystemScreen.inside(mx, my, X[i] - 14, Y[i] - 14, 29, 29);
            boolean unlocked = soul.level() >= SoulProgress.requiredLevel(index);
            grow[i] = ui.toward(grow[i], over ? 1 : selected ? .6F : 0, 12);
            ui.box(X[i] - 14, Y[i] - 14, 29, 29, selected ? 0xff1d4a7d : 0xff10294a, selected ? accent : 0xff347bb8);
            float flash = index == rankedNode ? Math.max(0, 1 - SystemScreen.since(rankedAt) / .8F) : 0;
            float pop = selected ? (float) Math.sin(Math.PI * Math.min(1, SystemScreen.since(clickedAt) / .3F)) * .15F : 0;
            GlStateManager.pushMatrix();
            GlStateManager.translate(X[i] + .5F, Y[i] + .5F, 0);
            float zoom = 1 + grow[i] * .14F + pop + flash * .3F;
            GlStateManager.scale(zoom, zoom, 1);
            PetIcons.icon(ui.mc, abilities ? 5 + i : i, -12, -12, 24, unlocked ? 0xffffffff : 0xff62708a);
            PetIcons.shine(ui.mc, 0, 0, 28, age + i * .49, unlocked ? Math.max(flash, selected ? .7F : grow[i] * .4F) : 0);
            GlStateManager.popMatrix();
            GlStateManager.enableBlend();
            ui.centred(soul.rank(index) + "/" + SoulProgress.maxRank(index), X[i], Y[i] + 18, 29,
                    selected ? accent : SystemScreen.MUTED);
        }
        ui.centred(text("points", soul.level(), soul.freePoints()), 184, 202, 150,
                soul.freePoints() > 0 ? 0xffffe28a : SystemScreen.WHITE);
        int next = SoulProgress.experienceForNextLevel(soul.level());
        shownXp = ui.toward(shownXp, next == 0 ? 1 : SoulProgress.experienceInLevel(soul.experience()) / (float) next, 5);
        ui.bar(114, 218, 140, shownXp);
    }

    private String skillKey() {
        return "necrocraft.bestiary.skill." + (type.isQueen() ? QueenVariant.CRIMSON.soulId : type.id).getResourcePath() + "." + (node + 1);
    }

    private String title() { return abilities ? I18n.format(skillKey()) : text(STATS[node - 5]); }

    private String description() {
        if (!abilities) return text(STATS[node - 5] + "_desc");
        String key = skillKey() + ".description";
        return I18n.format(I18n.hasKey(key) ? key : "necrocraft.bestiary.skill.description_missing");
    }

    private void drawCard(int mx, int my) {
        int accent = COLORS[node % 5], middle = CARD_X + CARD_W / 2;
        ui.box(CARD_X, 48, CARD_W, 186, 0x99122846, SystemScreen.LINE);
        ui.centred(title(), middle, 54, CARD_W - 8, accent);
        float enter = SystemScreen.ease(SystemScreen.since(clickedAt) / .3F);
        GlStateManager.pushMatrix();
        GlStateManager.translate((1 - enter) * 14, 0, 0);
        if (previewAt != 0) {
            float part = Math.min(1, SystemScreen.since(previewAt) / 2.5F);
            preview(part, accent);
            if (part == 1) previewAt = 0;
        } else {
            // A long description is drawn smaller rather than cut off.
            float fit = 1;
            int lines = ui.font().listFormattedStringToWidth(description(), CARD_W - 12).size();
            while (fit > .55F && lines * 10 * fit > 90) {
                fit -= .05F;
                lines = ui.font().listFormattedStringToWidth(description(), (int) ((CARD_W - 12) / fit)).size();
            }
            GlStateManager.pushMatrix();
            GlStateManager.translate(CARD_X + 6, 68, 0);
            GlStateManager.scale(fit, fit, 1);
            ui.paragraph(description(), 0, 0, (int) ((CARD_W - 12) / fit), lines, SystemScreen.WHITE);
            GlStateManager.popMatrix();
        }
        GlStateManager.popMatrix();
        ui.centred(text("rank_cost", SoulProgress.requiredLevel(node), SoulProgress.cost(node)), middle, 166, CARD_W - 8,
                SystemScreen.MUTED);
        ui.button(123, CARD_X + 6, 180, CARD_W - 12, 18, text("preview"), true, mx, my);
        ui.button(124, CARD_X + 6, 208, CARD_W - 12, 18, text(pending >= 0 ? "pending" : confirm ? "confirm" : "improve"),
                canRaise(), mx, my);
        if (confirm) ui.box(CARD_X + 5, 207, CARD_W - 10, 20, 0, 0xffffe28a);
    }

    private void preview(float p, int color) {
        float wave = (float) Math.sin(p * Math.PI);
        int mode = node % 5, x = CARD_X + CARD_W / 2 - 6;
        boolean flight = abilities && type == ServantType.PARROT && node == 1;
        if (mode == 3 || flight) x += (int) (wave * 25);
        int y = 148 - (int) (flight ? wave * 35 : mode == 3 ? wave * 9 : 0);
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16 + p * 3;
            int px = CARD_X + CARD_W / 2 + (int) (Math.cos(a) * 36), py = 150 + (int) (Math.sin(a) * 9);
            SystemScreen.drawRect(px, py, px + 2, py + 1, i % 4 == 0 ? color : 0xff2f6a9c);
        }
        ModelPreview.draw(ui.mc, model, type, x, y, flight ? 30 : 48, -28 + wave * 54, false, ui.screenScale());
        if (!abilities && (mode == 0 || mode == 4))
            ui.bar(CARD_X + 36, 82, 72, mode == 0 ? .55F + p * .45F : .4F + p * .35F);
        if (!abilities && mode == 2) {
            float impact = Math.max(0, 1 - Math.abs(p - .6F) * 6);
            PetIcons.icon(ui.mc, 2, x + 17 - (int) (impact * 3), y - 36 - (int) (impact * 3), 20 + (int) (impact * 7), 0xffffffff);
            GlStateManager.enableBlend();
        }
        for (int i = 0; i < 7; i++) {
            double a = i * 2 * Math.PI / 7 + p * 8;
            int r = (int) (19 + wave * 19);
            int px = x + (int) (Math.cos(a) * r), py = y - 22 + (int) (Math.sin(a) * r * .46);
            if (mode == 1 && !flight) {
                px = x + (int) (18 + p * 40);
                py = y - 17 + i * 2;
            }
            if (mode == 0 || mode == 4) py -= (int) (wave * 15);
            SystemScreen.drawRect(px, py, px + 1 + i % 2, py + 1 + i % 2, color);
        }
        ui.centred(text("simulation"), CARD_X + CARD_W / 2, 68, CARD_W - 8, SystemScreen.MUTED);
    }

    // ------------------------------------------------------------------------------------------------ input

    private void select(int next) {
        node = next;
        clickedAt = System.nanoTime();
        confirm = false;
        previewAt = 0;
        ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.3F);
    }

    void click(int mx, int my, int button) {
        if (button != 0) return;
        if (SystemScreen.inside(mx, my, 104, 238, 160, 18) && binding() != null) {
            editing = binding();
            bindingError = null;
            KeyBinding.unPressAllKeys();
            return;
        }
        editing = null;
        bindingError = null;
        if (SoulProgress.REDOING) {
            if (SystemScreen.inside(mx, my, 104, 30, 50, 13)) ui.closeTree();
            return;
        }
        for (int i = 0; i < 5; i++)
            if (SystemScreen.inside(mx, my, X[i] - 14, Y[i] - 14, 29, 29)) {
                select(abilities ? i : 5 + i);
                return;
            }
        if (SystemScreen.inside(mx, my, 104, 30, 50, 13)) ui.closeTree();
        else if (SystemScreen.inside(mx, my, 158, 30, 125, 13) && type.hasSkills()) {
            abilities = true;
            select(0);
        } else if (SystemScreen.inside(mx, my, 287, 30, 125, 13)) {
            abilities = false;
            select(5);
        } else if (SystemScreen.inside(mx, my, CARD_X + 6, 180, CARD_W - 12, 18)) {
            previewAt = System.nanoTime();
            confirm = false;
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.1F);
        } else if (SystemScreen.inside(mx, my, CARD_X + 6, 208, CARD_W - 12, 18)) {
            if (!canRaise()) {
                ui.sound(SoundEvents.BLOCK_NOTE_BASS, .6F);
            } else if (!confirm) {
                // Skill points are spent for good, so the first click only asks.
                confirm = true;
                ui.sound(SoundEvents.UI_BUTTON_CLICK, 1F);
            } else {
                confirm = false;
                pending = node;
                lastRank = soul.rank(node);
                requestedAt = System.nanoTime();
                BestiaryProgressNetwork.requestRank(type.id, node);
            }
        } else if (SystemScreen.inside(mx, my, CARD_X, 238, CARD_W, 18) && abilities && usable && soul.rank(node) > 0) {
            BestiaryProgressNetwork.requestUseSkill(type.id, node);
            ui.mc.displayGuiScreen(null);
        }
    }

    /** True when the key was used by the tree. */
    boolean key(char typed, int code) {
        if (editing == null) {
            if (code != Keyboard.KEY_ESCAPE) return false;
            if (confirm) confirm = false;
            else ui.closeTree();
            return true;
        }
        if (code == Keyboard.KEY_ESCAPE) {
            editing = null;
            bindingError = null;
            KeyBinding.unPressAllKeys();
        } else if (code != Keyboard.KEY_NONE && !KeyModifier.isKeyCodeModifier(code)) {
            KeyModifier modifier = KeyModifier.getActiveModifier();
            bindingError = BestiaryKeyConflicts.problem(ui.mc.gameSettings, editing, code, modifier);
            if (bindingError == null) {
                editing.setKeyModifierAndCode(modifier, code);
                KeyBinding.resetKeyBindingArrayAndHash();
                ui.mc.gameSettings.saveOptions();
                KeyBinding.unPressAllKeys();
                editing = null;
            }
        }
        return true;
    }
}
