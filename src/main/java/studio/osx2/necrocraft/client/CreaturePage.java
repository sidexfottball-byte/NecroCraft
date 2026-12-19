package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.AutoSkills;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraftConfig;
import studio.osx2.necrocraft.PlayerUpgrade;
import studio.osx2.necrocraft.QueenMarker;
import studio.osx2.necrocraft.QueenVariant;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.ShadowArmy;
import studio.osx2.necrocraft.ShadowMonarch;
import studio.osx2.necrocraft.SoulProgress;
import studio.osx2.necrocraft.SpiderFieldGuide;
import studio.osx2.necrocraft.SpiderQueenLoot;
import studio.osx2.necrocraft.SummonLayout;

/**
 * The bestiary and the shadow army in one place: a list of creatures, the chosen one's card, and the squad underneath.
 * Hover ids 80 to 119 of the window belong to this page.
 */
final class CreaturePage {
    private static final String[] FILTERS = {"mine", "animals", "companions", "undead", "monsters", "bosses"};
    private static final int LIST_X = 104, LIST_Y = 47, LIST_W = 108, ROW = 16, ROWS = 11;
    private static final int CARD_X = 216, CARD_W = 196, VIEW_Y = 86, VIEW_H = 118, ACTION_Y = 208, SQUAD_Y = 231;
    private static final int LOOK = 0, INFO = 1, KEYS = 2;

    private static final class Line {
        final String text;
        final int color;
        Line(String text, int color) { this.text = text; this.color = color; }
    }

    private final SystemScreen ui;
    private final Map<BestiaryPreview, EntityLivingBase> models = new IdentityHashMap<>();
    private final List<BestiaryPreview> all = new ArrayList<>();
    private int filter, scroll, view = LOOK, infoScroll, infoLines;
    private BestiaryPreview selected;
    private long selectedAt = System.nanoTime(), arisenAt;
    private KeyBinding editing;
    private String problem;
    private float shownScroll;

    CreaturePage(SystemScreen ui) {
        this.ui = ui;
        for (ServantType.Category category : ServantType.Category.values()) all.addAll(BestiaryPreview.entries(category));
        filter = -1;
    }

    private static String text(String key, Object... values) { return I18n.format("necrocraft.window.creatures." + key, values); }

    private static boolean unlocked(BestiaryPreview entry) {
        if (entry.type != null && entry.type.isQueen()) return queenChance(entry.type) == 0;
        return BestiaryClient.counts.getOrDefault(entry.id, 0) >= entry.requiredKills;
    }

    private static int queenChance(ServantType type) {
        int[] chances = BestiaryClient.queenChances;
        return chances == null ? -1 : chances[type.queenVariant.ordinal()];
    }

    private static String name(BestiaryPreview entry) {
        return unlocked(entry) ? I18n.format(entry.nameKey()) : "???";
    }

    private static int category(BestiaryPreview entry) {
        if (entry.type != null) return entry.type.category.ordinal();
        return entry.guide != null ? ServantType.Category.MONSTER.ordinal() : ServantType.Category.BOSS.ordinal();
    }

    private List<BestiaryPreview> list() {
        // Opens on the player's own creatures, or on everything while there are none.
        if (filter < 0) {
            filter = 1;
            for (BestiaryPreview entry : all) if (entry.type != null && SummonWheel.known(entry.type)) filter = 0;
        }
        List<BestiaryPreview> list = new ArrayList<>();
        for (BestiaryPreview entry : all)
            if (filter == 0 ? entry.type != null && SummonWheel.known(entry.type) : category(entry) == filter - 1) list.add(entry);
        if (filter == 0) list.sort(Comparator.<BestiaryPreview>comparingInt(e -> {
            int slot = ShadowPage.squadSlot(e.type);
            return slot < 0 ? SummonLayout.SLOTS : slot;
        }).thenComparingInt(e -> e.type.isNamed() ? 0 : 1).thenComparingInt(e -> -ShadowPage.soul(e.type).experience()));
        if (selected == null || !list.contains(selected)) select(list.isEmpty() ? null : list.get(0));
        scroll = Math.max(0, Math.min(scroll, list.size() - ROWS));
        return list;
    }

    private void select(BestiaryPreview entry) {
        if (entry == selected) return;
        selected = entry;
        selectedAt = System.nanoTime();
        view = LOOK;
        infoScroll = 0;
        editing = null;
    }

    private EntityLivingBase model(BestiaryPreview entry) {
        return models.computeIfAbsent(entry, e -> e.createModel(ui.mc.world));
    }

    private boolean hasKeys() {
        return selected != null && selected.type != null && selected.type.hasSkills() && unlocked(selected);
    }

    private static int slotWidth() { return 232 / SummonLayout.SLOTS; }

    // ------------------------------------------------------------------------------------------------ drawing

    void draw(int mx, int my) {
        List<BestiaryPreview> list = list();
        for (int i = 0; i < FILTERS.length; i++) {
            int x = LIST_X + i * 52;
            ui.button(80 + i, x, 30, 48, 13, i == 0 ? text("mine") : I18n.format("necrocraft.bestiary.tab." + FILTERS[i]), true, mx, my);
            if (i == filter) SystemScreen.drawRect(x, 43, x + 48, 45, 0xff8fe0ff);
        }
        drawList(list, mx, my);
        ui.box(CARD_X, LIST_Y, CARD_W, 180, 0x99122846, selected != null && selected.type != null && selected.type.isNamed()
                ? 0xffffd36a : SystemScreen.LINE);
        if (selected == null) {
            ui.paragraph(text("none"), CARD_X + 8, LIST_Y + 40, CARD_W - 16, 6, SystemScreen.MUTED);
        } else drawCard(mx, my);
        drawSquad(mx, my);
    }

    private void drawList(List<BestiaryPreview> list, int mx, int my) {
        ui.box(LIST_X, LIST_Y, LIST_W, ROWS * ROW + 4, 0x99122846, SystemScreen.LINE);
        shownScroll = ui.toward(shownScroll, scroll, 16);
        for (int row = 0; row < ROWS && scroll + row < list.size(); row++) {
            BestiaryPreview entry = list.get(scroll + row);
            int y = LIST_Y + 2 + row * ROW;
            boolean over = SystemScreen.inside(mx, my, LIST_X + 1, y, LIST_W - 6, ROW);
            boolean open = unlocked(entry);
            if (entry == selected) SystemScreen.drawRect(LIST_X + 1, y, LIST_X + LIST_W - 5, y + ROW, 0x883ca0e8);
            else if (over) SystemScreen.drawRect(LIST_X + 1, y, LIST_X + LIST_W - 5, y + ROW, 0x337fd2ff);
            int mark = 0xff2a4260, color = SystemScreen.MUTED;
            if (open && entry.type != null) {
                mark = ShadowPage.GRADE_COLORS[ShadowArmy.grade(ShadowPage.soul(entry.type).level())];
                color = entry.type.isNamed() ? 0xffffd36a : SystemScreen.WHITE;
            } else if (open) color = SystemScreen.WHITE;
            SystemScreen.drawRect(LIST_X + 4, y + 4, LIST_X + 7, y + ROW - 4, mark);
            String name = ui.font().trimStringToWidth(name(entry), LIST_W - 18);
            ui.label(name, LIST_X + 11 + (over ? 2 : 0), y + 4, color);
        }
        if (list.size() > ROWS) {
            int height = ROWS * ROW, thumb = Math.max(10, height * ROWS / list.size());
            float at = (height - thumb) * Math.min(1F, shownScroll / (list.size() - ROWS));
            SystemScreen.drawRect(LIST_X + LIST_W - 4, LIST_Y + 2, LIST_X + LIST_W - 2, LIST_Y + 2 + height, 0xff0a1a31);
            GlStateManager.pushMatrix();
            GlStateManager.translate(0, at, 0);
            SystemScreen.drawRect(LIST_X + LIST_W - 4, LIST_Y + 2, LIST_X + LIST_W - 2, LIST_Y + 2 + thumb, 0xff4fc3ff);
            GlStateManager.popMatrix();
        }
    }

    private void drawCard(int mx, int my) {
        boolean open = unlocked(selected);
        ServantType type = selected.type;
        int middle = CARD_X + CARD_W / 2;
        ui.centred(name(selected), middle, LIST_Y + 5, CARD_W - 8, type != null && type.isNamed() ? 0xffffd36a : SystemScreen.WHITE);
        String state;
        int stateColor = SystemScreen.MUTED;
        SoulProgress soul = type == null ? SoulProgress.EMPTY : ShadowPage.soul(type);
        if (open && type != null) {
            int grade = ShadowArmy.grade(soul.level());
            state = text("rank", ShadowPage.gradeName(grade), soul.level());
            stateColor = ShadowPage.GRADE_COLORS[grade];
        } else state = open ? I18n.format("necrocraft.bestiary.unlocked") : I18n.format("necrocraft.bestiary.locked");
        ui.centred(state, middle, LIST_Y + 15, CARD_W - 8, stateColor);

        String[] views = {text("view.look"), text("view.info"), text("view.keys")};
        int count = hasKeys() ? 3 : 2;
        for (int i = 0; i < count; i++) {
            int w = (CARD_W - 8) / count, x = CARD_X + 4 + i * w;
            ui.button(86 + i, x, LIST_Y + 25, w - 2, 11, views[i], true, mx, my);
            if (i == view) SystemScreen.drawRect(x, LIST_Y + 36, x + w - 2, LIST_Y + 37, 0xff8fe0ff);
        }

        float enter = SystemScreen.ease(SystemScreen.since(selectedAt) / .3F);
        GlStateManager.pushMatrix();
        GlStateManager.translate((1 - enter) * 14, 0, 0);
        if (view == KEYS && hasKeys()) drawKeys(mx, my);
        else if (view == INFO) drawInfo();
        else drawLook(open, soul);
        GlStateManager.popMatrix();
        drawActions(open, mx, my);
    }

    private void drawLook(boolean open, SoulProgress soul) {
        ServantType type = selected.type;
        SystemScreen.drawRect(CARD_X + 4, VIEW_Y, CARD_X + CARD_W - 4, VIEW_Y + VIEW_H - 12, 0x66060f1e);
        // Light rising from the floor of the frame.
        for (int i = 0; i < 16; i++) {
            float t = (SystemScreen.since(selectedAt) * (.25F + i % 4 * .08F) + i * .217F) % 1;
            int x = CARD_X + 14 + i * 41 % (CARD_W - 28), y = VIEW_Y + VIEW_H - 16 - (int) (t * 80);
            SystemScreen.drawRect(x, y, x + 1, y + 3, (int) ((1 - t) * 170) << 24 | (open ? 0x7fd2ff : 0x40597a));
        }
        ResourceLocation id = selected.id;
        if (open && BestiaryClient.hasPendingReveal(id)) {
            BestiaryClient.completeReveal(id);
            ui.burst(CARD_X + CARD_W / 2F, VIEW_Y + 50, 0xffe28a, 60);
        }
        float yaw = (SystemScreen.since(selectedAt) * 34 + 28) % 360;
        ModelPreview.draw(ui.mc, model(selected), type, CARD_X + CARD_W / 2, VIEW_Y + VIEW_H - 18, 82, yaw, !open, ui.screenScale());
        int level = soul.level();
        float part;
        String caption;
        if (open && type != null) {
            int next = SoulProgress.experienceForNextLevel(level);
            part = next == 0 ? 1 : SoulProgress.experienceInLevel(soul.experience()) / (float) next;
            caption = next == 0 ? I18n.format("necrocraft.bestiary.experience_max")
                    : SoulProgress.experienceInLevel(soul.experience()) + "/" + next;
        } else {
            int kills = BestiaryClient.counts.getOrDefault(id, 0);
            part = open ? 1 : Math.min(1F, kills / (float) selected.requiredKills);
            caption = "";
        }
        ui.bar(CARD_X + 6, VIEW_Y + VIEW_H - 8, CARD_W - 12, part);
        if (!caption.isEmpty()) ui.label(caption, CARD_X + CARD_W - 7 - ui.font().getStringWidth(caption), VIEW_Y + VIEW_H - 22, SystemScreen.MUTED);
    }

    private void add(List<Line> lines, String text, int color) {
        for (String part : ui.font().listFormattedStringToWidth(text, CARD_W - 16)) lines.add(new Line(part, color));
    }

    private void section(List<Line> lines, String title, String body) {
        if (!lines.isEmpty()) lines.add(new Line("", 0));
        add(lines, title, SystemScreen.CYAN);
        add(lines, body, SystemScreen.WHITE);
    }

    private static String reference(String key, Object... values) { return I18n.format("necrocraft.bestiary.reference." + key, values); }

    private static String leveling(String key, Object... values) { return I18n.format("necrocraft.bestiary.leveling." + key, values); }

    /** Everything written about the creature, as one page that scrolls. */
    private List<Line> information() {
        List<Line> lines = new ArrayList<>();
        ServantType type = selected.type;
        SpiderFieldGuide guide = selected.guide;
        boolean open = unlocked(selected);
        // A boss not yet won keeps its secrets.
        if (!open && category(selected) == ServantType.Category.BOSS.ordinal()) {
            section(lines, leveling("unlock_title"), text("boss_unknown"));
            return lines;
        }
        if (type != null && type.isNamed()) {
            section(lines, text("gift"), I18n.format("necrocraft.named.gift." + type.id.getResourcePath()));
            if (!open) section(lines, leveling("unlock_title"), I18n.format("necrocraft.named.source." + type.id.getResourcePath()));
        } else if (!open) {
            section(lines, leveling("unlock_title"), type != null && type.isQueen()
                    ? reference("boss.tame.body") : leveling("unlock", selected.requiredKills));
        }
        if (type != null && open) {
            SoulProgress soul = ShadowPage.soul(type);
            int grade = ShadowArmy.grade(soul.level()), need = ShadowArmy.nextLevel(soul.level());
            section(lines, ShadowPage.gradeName(grade), I18n.format("necrocraft.window.grade_bonus", ShadowArmy.healthPercent(grade),
                    ShadowArmy.damagePercent(grade), ShadowMonarch.cost(SystemClient.monarch, type.manaCost))
                    + (need == 0 ? "" : " " + I18n.format("necrocraft.window.grade_next", ShadowPage.gradeName(grade + 1), need)));
        }
        if (guide != null && open) {
            section(lines, I18n.format("necrocraft.bestiary.field.habitat"), I18n.format(guide.key("habitat")));
            for (int i = 0; i < guide.moves(); i++)
                section(lines, I18n.format(guide.key(guide.icon(i))), I18n.format(guide.key(guide.icon(i)) + ".description"));
        }
        if (type != null) {
            List<String> own = new ArrayList<>();
            for (int[] rule : AutoSkills.describe(type))
                own.add(I18n.format("necrocraft.auto.card.line",
                        I18n.format("necrocraft.bestiary.skill." + type.id.getResourcePath() + "." + (rule[0] + 1)),
                        I18n.format("necrocraft.auto.when." + rule[1], rule[2])));
            if (AutoSkills.hasAimed(type)) own.add(I18n.format("necrocraft.auto.card.aimed"));
            if (!own.isEmpty()) section(lines, text("auto"), String.join("\n", own));
        }
        if (type != null && type.isQueen()) {
            NecroCraftConfig.SpiderQueen config = NecroCraftConfig.SPIDER_QUEEN;
            int luck = 2 * Math.max(BestiaryClient.upgrades[PlayerUpgrade.LUCK.ordinal()],
                    PlayerUpgrade.rankFrom(SystemClient.stats[studio.osx2.necrocraft.PlayerStats.LUCK]));
            section(lines, reference("boss.phase1"), reference("boss.phase1.body"));
            section(lines, reference("boss.phase2"), reference("boss.phase2.body"));
            section(lines, reference("boss.phase3"), reference("boss.phase3.body", QueenMarker.HEALING_HITS,
                    config.cocoonHealPercentPerSecond, config.cocoonVeilSeconds));
            section(lines, reference("boss.tame"), reference("boss.tame.body"));
            section(lines, reference("boss.gear"), reference("boss.gear.body",
                    SpiderQueenLoot.gearChance(config.bladeDropChance, luck)));
            section(lines, reference("boss.egg"), reference("boss.egg.body"));
        } else if (type != null && !type.isNamed()) {
            section(lines, leveling("hunt_title"), leveling(type == ServantType.COW ? "hunt_cow" : "hunt"));
            section(lines, leveling("party_title"), leveling("party"));
            if (type == ServantType.CRYPT_LANTERNKEEPER || type == ServantType.GRAVE_DIGGER) {
                // Its five skills open by soul level alone and it uses them by itself.
                String key = type == ServantType.GRAVE_DIGGER ? "grave_digger" : "crypt_lanternkeeper";
                List<String> skills = new ArrayList<>();
                for (int i = 0; i < SoulProgress.SKILL_COUNT; i++)
                    skills.add(I18n.format("necrocraft.crypt_lanternkeeper.skill_line", SoulProgress.requiredLevel(i),
                            I18n.format("necrocraft.bestiary.skill." + key + "." + (i + 1)),
                            I18n.format("necrocraft.bestiary.skill." + key + "." + (i + 1) + ".description")));
                section(lines, I18n.format("necrocraft.crypt_lanternkeeper.skills_title"), String.join("\n", skills));
            } else
            section(lines, leveling("points_title"), selected.showsSkills() ? leveling("points", SoulProgress.requiredLevel(0),
                    SoulProgress.requiredLevel(1), SoulProgress.requiredLevel(2), SoulProgress.requiredLevel(3), SoulProgress.requiredLevel(4))
                    : I18n.format("necrocraft.bestiary.skills_unavailable"));
        }
        return lines;
    }

    private int visibleLines() { return VIEW_H / 10; }

    private void drawInfo() {
        List<Line> lines = information();
        infoLines = lines.size();
        infoScroll = Math.max(0, Math.min(infoScroll, infoLines - visibleLines()));
        for (int i = 0; i < visibleLines() && infoScroll + i < infoLines; i++) {
            Line line = lines.get(infoScroll + i);
            ui.label(line.text, CARD_X + 6, VIEW_Y + 1 + i * 10, line.color);
        }
        if (infoLines > visibleLines()) {
            int thumb = Math.max(10, VIEW_H * visibleLines() / infoLines);
            int at = VIEW_Y + (VIEW_H - thumb) * infoScroll / (infoLines - visibleLines());
            SystemScreen.drawRect(CARD_X + CARD_W - 4, at, CARD_X + CARD_W - 2, at + thumb, 0xff4fc3ff);
        }
    }

    private static String binding(String key, Object... values) { return I18n.format("necrocraft.bestiary.binding." + key, values); }

    private String skillName(int skill) {
        ResourceLocation id = selected.type.isQueen() ? QueenVariant.CRIMSON.soulId : selected.id;
        String key = "necrocraft.bestiary.skill." + id.getResourcePath() + "." + (skill + 1);
        return I18n.hasKey(key) ? I18n.format(key) : I18n.format("necrocraft.bestiary.skill.slot", skill + 1);
    }

    private static int keyRow(int skill) { return VIEW_Y + skill * 17; }

    private void drawKeys(int mx, int my) {
        for (int skill = 0; skill < SoulProgress.SKILL_COUNT; skill++) {
            int y = keyRow(skill);
            KeyBinding key = BestiaryClient.skillBinding(selected.type, skill);
            boolean over = key != null && SystemScreen.inside(mx, my, CARD_X + 4, y, CARD_W - 8, 16);
            SystemScreen.drawRect(CARD_X + 4, y, CARD_X + CARD_W - 4, y + 16, editing != null && editing == key ? 0x886b4a1c
                    : over ? 0x553ca0e8 : 0x33122846);
            ui.label(ui.font().trimStringToWidth(skillName(skill), 112), CARD_X + 8, y + 4, SystemScreen.WHITE);
            String value = key == null ? binding("automatic") : editing == key ? "..."
                    : key.getKeyCode() == Keyboard.KEY_NONE ? binding("unassigned") : key.getDisplayName();
            value = ui.font().trimStringToWidth(value, 64);
            ui.label(value, CARD_X + CARD_W - 8 - ui.font().getStringWidth(value), y + 4, key == null ? SystemScreen.MUTED : SystemScreen.CYAN);
        }
        boolean editable = false;
        for (int skill = 0; skill < SoulProgress.SKILL_COUNT; skill++)
            editable |= BestiaryClient.skillBinding(selected.type, skill) != null;
        String note = editing != null ? problem != null ? problem : text("press_key") : text(editable ? "keys_hint" : "keys_none");
        ui.paragraph(note, CARD_X + 6, keyRow(SoulProgress.SKILL_COUNT) + 2, CARD_W - 12, 3,
                problem != null ? 0xffffa794 : SystemScreen.MUTED);
    }

    /** Why the creature cannot be called now, or null when it can. */
    private String blocked() {
        ServantType type = selected.type;
        if (type == null) return "later";
        if (!SummonWheel.known(type)) return "locked";
        if (SystemClient.level() < type.requiredPlayerLevel) return "low_level";
        if (BestiaryClient.active >= SystemClient.slotLimit()) return "army_full";
        return BestiaryClient.hudMana(ui.mc.player) < ShadowMonarch.cost(SystemClient.monarch, type.manaCost) ? "low_mana" : null;
    }

    private boolean tameable() {
        return selected.type != null && selected.type.isQueen() && queenChance(selected.type) > 0;
    }

    private void drawActions(boolean open, int mx, int my) {
        ServantType type = selected.type;
        if (type == null) return;
        if (tameable()) {
            ui.button(90, CARD_X + 4, ACTION_Y, CARD_W - 8, 16, I18n.format("necrocraft.queen.tame.button", queenChance(type)), true, mx, my);
            return;
        }
        String reason = blocked();
        ui.button(90, CARD_X + 4, ACTION_Y, 92, 16, text("fight", ShadowMonarch.cost(SystemClient.monarch, type.manaCost)), reason == null, mx, my);
        ui.button(91, CARD_X + 100, ACTION_Y, 92, 16, text("tree"), open, mx, my);
        if (reason != null && SystemScreen.inside(mx, my, CARD_X + 4, ACTION_Y, 92, 16))
            ui.tip(I18n.format("necrocraft.bestiary.summon_hint." + reason, type.requiredPlayerLevel));
    }

    private void drawSquad(int mx, int my) {
        float call = Math.max(0, 1 - SystemScreen.since(arisenAt) / .8F);
        ui.button(93, LIST_X, SQUAD_Y, 72, 24, I18n.format("necrocraft.window.arise"), ShadowPage.squadSize() > 0, mx, my);
        if (call > 0) ui.box(LIST_X - Math.round((1 - call) * 12), SQUAD_Y - Math.round((1 - call) * 8), 72 + Math.round((1 - call) * 24),
                24 + Math.round((1 - call) * 16), 0, (int) (call * 220) << 24 | 0xb79cff);
        int width = slotWidth();
        for (int slot = 0; slot < SummonLayout.SLOTS; slot++) {
            ServantType there = SummonWheel.at(slot);
            int x = 180 + slot * width;
            boolean over = SystemScreen.inside(mx, my, x, SQUAD_Y, width - 3, 24);
            ui.box(x, SQUAD_Y, width - 3, 24, over ? 0xff1d4a7d : 0x99122846,
                    there == null ? SystemScreen.LINE : ShadowPage.GRADE_COLORS[ShadowArmy.grade(ShadowPage.soul(there).level())]);
            ui.centred(String.valueOf(slot + 1), x + (width - 3) / 2, SQUAD_Y + 3, width - 6, SystemScreen.MUTED);
            ui.centred(there == null ? "+" : ShadowPage.name(there), x + (width - 3) / 2, SQUAD_Y + 13, width - 6,
                    there == null ? SystemScreen.MUTED : SystemScreen.WHITE);
            if (over) ui.tip(text(there == null ? "slot_put" : "slot_both"));
        }
    }

    // ------------------------------------------------------------------------------------------------ input

    void click(int mx, int my, int button) {
        List<BestiaryPreview> list = list();
        if (editing != null) {
            assign(button - 100, KeyModifier.getActiveModifier());
            return;
        }
        for (int slot = 0; slot < SummonLayout.SLOTS; slot++) {
            int x = 180 + slot * slotWidth();
            if (!SystemScreen.inside(mx, my, x, SQUAD_Y, slotWidth() - 3, 24)) continue;
            if (button == 1 && SummonWheel.at(slot) != null) BestiaryProgressNetwork.assignSummonSlot(slot, null);
            else if (button == 0 && selected != null && selected.type != null && SummonWheel.known(selected.type)
                    && SummonWheel.at(slot) != selected.type) BestiaryProgressNetwork.assignSummonSlot(slot, selected.type);
            else return;
            ui.burst(x + slotWidth() / 2F, SQUAD_Y + 12, 0x8fe0ff, 14);
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.5F);
            return;
        }
        if (button != 0) return;
        if (SystemScreen.inside(mx, my, LIST_X, SQUAD_Y, 72, 24) && ShadowPage.squadSize() > 0) {
            BestiaryProgressNetwork.shadowOrder(ShadowArmy.RAISE, null);
            arisenAt = System.nanoTime();
            for (int i = 0; i < 5; i++) ui.burst(LIST_X + 8 + i * 14, SQUAD_Y + 10, 0xb79cff, 10);
            ui.sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 1.7F);
            return;
        }
        for (int i = 0; i < FILTERS.length; i++) {
            if (!SystemScreen.inside(mx, my, LIST_X + i * 52, 30, 48, 13)) continue;
            filter = i;
            scroll = 0;
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.4F);
            return;
        }
        for (int row = 0; row < ROWS && scroll + row < list.size(); row++) {
            if (!SystemScreen.inside(mx, my, LIST_X + 1, LIST_Y + 2 + row * ROW, LIST_W - 6, ROW)) continue;
            select(list.get(scroll + row));
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            return;
        }
        if (selected == null) return;
        int count = hasKeys() ? 3 : 2;
        for (int i = 0; i < count; i++) {
            int w = (CARD_W - 8) / count;
            if (!SystemScreen.inside(mx, my, CARD_X + 4 + i * w, LIST_Y + 25, w - 2, 11)) continue;
            view = i;
            infoScroll = 0;
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.3F);
            return;
        }
        if (view == KEYS && hasKeys()) {
            for (int skill = 0; skill < SoulProgress.SKILL_COUNT; skill++) {
                KeyBinding key = BestiaryClient.skillBinding(selected.type, skill);
                if (key == null || !SystemScreen.inside(mx, my, CARD_X + 4, keyRow(skill), CARD_W - 8, 16)) continue;
                editing = key;
                problem = null;
                KeyBinding.unPressAllKeys();
                ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.3F);
                return;
            }
        }
        ServantType type = selected.type;
        if (type == null) return;
        if (tameable()) {
            if (SystemScreen.inside(mx, my, CARD_X + 4, ACTION_Y, CARD_W - 8, 16)) {
                BestiaryProgressNetwork.requestQueenTaming(type.queenVariant);
                ui.sound(SoundEvents.UI_BUTTON_CLICK, .9F);
            }
            return;
        }
        if (SystemScreen.inside(mx, my, CARD_X + 4, ACTION_Y, 92, 16)) {
            if (blocked() != null) {
                ui.sound(SoundEvents.BLOCK_NOTE_BASS, .6F);
                return;
            }
            BestiaryProgressNetwork.shadowOrder(ShadowArmy.SUMMON, type);
            ui.burst(CARD_X + 50, ACTION_Y + 8, 0xb79cff, 30);
            ui.sound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, .7F);
        } else if (unlocked(selected) && SystemScreen.inside(mx, my, CARD_X + 100, ACTION_Y, 92, 16)) {
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.1F);
            ui.openTree(type, selected);
        }
    }

    void scroll(int mx, int direction) {
        if (mx < CARD_X) scroll = Math.max(0, Math.min(scroll + direction * 2, list().size() - ROWS));
        else if (view == INFO) infoScroll = Math.max(0, Math.min(infoScroll + direction * 3, infoLines - visibleLines()));
    }

    /** True when the key went into a binding being changed. */
    boolean key(char typed, int code) {
        if (editing == null) return false;
        if (code == Keyboard.KEY_ESCAPE) finish();
        else if (code == Keyboard.KEY_DELETE) assign(Keyboard.KEY_NONE, KeyModifier.NONE);
        else if (!KeyModifier.isKeyCodeModifier(code)) {
            if (code != Keyboard.KEY_NONE) assign(code, KeyModifier.getActiveModifier());
            else if (typed > 0) assign(typed + 256, KeyModifier.getActiveModifier());
        }
        return true;
    }

    private void assign(int code, KeyModifier modifier) {
        problem = BestiaryKeyConflicts.problem(ui.mc.gameSettings, editing, code, modifier);
        if (problem != null) return;
        editing.setKeyModifierAndCode(modifier, code);
        KeyBinding.resetKeyBindingArrayAndHash();
        ui.mc.gameSettings.saveOptions();
        finish();
    }

    private void finish() {
        editing = null;
        problem = null;
        KeyBinding.unPressAllKeys();
    }
}
