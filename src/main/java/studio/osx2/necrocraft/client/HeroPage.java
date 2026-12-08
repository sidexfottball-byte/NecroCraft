package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PersonalSkill;
import studio.osx2.necrocraft.PersonalTrials;
import studio.osx2.necrocraft.PlayerStats;
import studio.osx2.necrocraft.PlayerUpgrade;
import studio.osx2.necrocraft.QueenVariant;
import studio.osx2.necrocraft.RestorationCircle;
import studio.osx2.necrocraft.SoulProgress;

/**
 * The hunter: characteristics on the left; skills and upgrades on the right. A click on a skill opens its own card with
 * the preview and the places in the wheel. Hover ids 60 to 79 of the window belong to this page.
 */
final class HeroPage {
    private static final ResourceLocation UPGRADE_ICONS = new ResourceLocation(NecroCraft.ID, "textures/gui/player_skill_icons.png");
    private static final int RIGHT_X = 236, RIGHT_W = 176, UPGRADE_Y = 172, UPGRADE_ROW = 18;

    private final SystemScreen ui;
    private final float[] shown = new float[PlayerStats.COUNT];
    private final long[] popped = new long[PlayerStats.COUNT];
    private final long[] unlockedAt = new long[PersonalSkill.values().length];
    private final float[] glow = new float[PersonalSkill.values().length];
    private int maskBefore = -1, confirming = -1;
    private long confirmAt, previewAt, focusAt, resetAt;
    private PersonalSkill focus;
    private boolean knifeConfirm;
    private float shownXp;

    HeroPage(SystemScreen ui) { this.ui = ui; }

    private static String text(String key, Object... values) { return I18n.format("necrocraft.window." + key, values); }

    private static String upgradeText(String key, Object... values) {
        return I18n.format("necrocraft.bestiary.reference.tree." + key, values);
    }

    private static int statY(int stat) { return 48 + stat * 20; }

    private static int columnX(int branch) { return RIGHT_X + 32 + branch * 56; }

    private static int rowY(int tier) { return 68 + tier * 26; }

    /** The skill that no branch of the characteristics gives. */
    private static PersonalSkill outsider() {
        next:
        for (PersonalSkill skill : PersonalSkill.values()) {
            for (PersonalSkill[] branch : PlayerStats.SKILLS) for (PersonalSkill held : branch) if (held == skill) continue next;
            return skill;
        }
        return null;
    }

    void draw(int mx, int my) {
        drawStats(mx, my);
        ui.box(RIGHT_X, 30, RIGHT_W, 228, 0x99122846, SystemScreen.LINE);
        float enter = SystemScreen.ease(SystemScreen.since(focusAt) / .3F);
        GlStateManager.pushMatrix();
        GlStateManager.translate((1 - enter) * 20, 0, 0);
        if (focus == null) drawSkills(mx, my);
        else drawFocus(mx, my);
        GlStateManager.popMatrix();
    }

    private void drawStats(int mx, int my) {
        int level = SystemClient.level(), points = PlayerStats.free(level, SystemClient.stats);
        ui.box(104, 30, 128, 228, 0x99122846, SystemScreen.LINE);
        ui.label(text("points"), 109, 35, SystemScreen.MUTED);
        String free = String.valueOf(points);
        ui.label(free, 227 - ui.font().getStringWidth(free), 35, points > 0 ? 0xffffe28a : SystemScreen.WHITE);
        for (int i = 0; i < PlayerStats.COUNT; i++) {
            shown[i] = ui.toward(shown[i], SystemClient.stats[i], 7);
            int y = statY(i);
            if (SystemScreen.inside(mx, my, 106, y, 124, 19)) {
                SystemScreen.drawRect(106, y, 230, y + 19, 0x227fd2ff);
                ui.tip(text("effect." + i));
            }
            ui.squeezed(text("stat." + i), 109, y + 2, 70, SystemScreen.WHITE);
            ui.bar(109, y + 12, 78, shown[i] / PlayerStats.CAP);
            float pop = Math.max(0, 1 - SystemScreen.since(popped[i]) / .4F);
            GlStateManager.pushMatrix();
            GlStateManager.translate(198, y + 10, 0);
            GlStateManager.scale(1 + pop * .8F, 1 + pop * .8F, 1);
            ui.centred(String.valueOf(10 + SystemClient.stats[i]), 0, -4, 20, pop > 0 ? 0xffffe28a : SystemScreen.WHITE);
            GlStateManager.popMatrix();
            ui.button(60 + i, 210, y + 2, 18, 15, "+", points > 0 && SystemClient.stats[i] < PlayerStats.CAP, mx, my);
        }
        ui.radar(168, 189, 27, shown);
        boolean asked = resetAt != 0 && SystemScreen.since(resetAt) <= 3, spent = spent();
        ui.button(65, 200, 220, 30, 12, text(asked ? "sure" : "reset"), spent, mx, my);
        if (SystemScreen.inside(mx, my, 200, 220, 30, 12)) ui.tip(text("reset_tip", PlayerStats.RESET_LEVELS));
        String life = text("hp") + " " + Math.round(ui.mc.player.getHealth()) + "  " + text("mana") + " "
                + Math.max(0, BestiaryClient.hudMana(ui.mc.player)) + "/" + BestiaryClient.hudMaxMana();
        ui.centred(life, 168, 233, 120, SystemClient.debt > 0 ? 0xffff7788 : SystemScreen.WHITE);
        int next = SoulProgress.experienceForNextLevel(level);
        shownXp = ui.toward(shownXp, next == 0 ? 1 : SoulProgress.experienceInLevel(SystemClient.experience) / (float) next, 5);
        ui.bar(110, 246, 116, shownXp);
        if (SystemScreen.inside(mx, my, 110, 244, 116, 10))
            ui.tip(next == 0 ? text("xp_full") : text("xp", SoulProgress.experienceInLevel(SystemClient.experience), next));
    }

    private static boolean spent() {
        for (int value : SystemClient.stats) if (value > 0) return true;
        return false;
    }

    private void medallion(PersonalSkill skill, int x, int y, int size, int mx, int my) {
        int i = skill.ordinal();
        boolean known = RitualWheel.known(skill), over = SystemScreen.inside(mx, my, x - 12, y - 12, 24, 24);
        glow[i] = ui.toward(glow[i], over ? 1 : 0, 12);
        float pop = Math.max(0, 1 - SystemScreen.since(unlockedAt[i]) / .9F);
        if (pop > .95F) ui.burst(x, y, 0x8fe0ff, 6);
        float grow = 1 + glow[i] * .18F + (float) Math.sin(pop * Math.PI) * .6F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(grow, grow, 1);
        GlStateManager.color(1, 1, 1, 1);
        RitualWheel.icon(ui.mc, skill, 0, 0, size, known);
        GlStateManager.popMatrix();
        GlStateManager.enableBlend();
        if (over) ui.tip(I18n.format(skill.nameKey()) + (known ? "" : ": " + I18n.format("necrocraft.bestiary.locked")));
    }

    private void drawSkills(int mx, int my) {
        if (maskBefore >= 0) {
            int fresh = RitualWheel.mask & ~maskBefore;
            for (PersonalSkill skill : PersonalSkill.values())
                if ((fresh & skill.bit()) != 0) unlockedAt[skill.ordinal()] = System.nanoTime();
        }
        maskBefore = RitualWheel.mask;
        ui.label(text("skills"), RIGHT_X + 6, 35, SystemScreen.CYAN);
        for (int branch = 0; branch < PlayerStats.BRANCHES.length; branch++) {
            ui.centred(text("stat." + PlayerStats.BRANCHES[branch]), columnX(branch), 46, 52, SystemScreen.MUTED);
            for (int tier = 0; tier < PlayerStats.TIERS.length; tier++) {
                PersonalSkill skill = PlayerStats.SKILLS[branch][tier];
                if (tier > 0) SystemScreen.drawRect(columnX(branch) - 1, rowY(tier) - 15, columnX(branch) + 1, rowY(tier) - 11,
                        RitualWheel.known(skill) ? 0xff7fd2ff : 0xff1d3a5c);
                medallion(skill, columnX(branch), rowY(tier), 22, mx, my);
            }
        }
        PersonalSkill extra = outsider();
        if (extra != null) {
            medallion(extra, columnX(0), 144, 20, mx, my);
            ui.label(ui.font().trimStringToWidth(I18n.format(extra.nameKey()), 124), columnX(0) + 16, 140,
                    RitualWheel.known(extra) ? SystemScreen.WHITE : SystemScreen.MUTED);
        }

        ui.label(text("upgrades"), RIGHT_X + 6, 160, SystemScreen.CYAN);
        String levels = text("xp_levels", ui.mc.player.experienceLevel);
        ui.label(levels, RIGHT_X + RIGHT_W - 6 - ui.font().getStringWidth(levels), 160, 0xff9fd08c);
        if (confirming >= 0 && SystemScreen.since(confirmAt) > 3) confirming = -1;
        for (PlayerUpgrade upgrade : PlayerUpgrade.values()) {
            int i = upgrade.ordinal(), y = UPGRADE_Y + i * UPGRADE_ROW, rank = BestiaryClient.upgrades[i];
            String key = upgrade.name().toLowerCase(java.util.Locale.ROOT);
            GlStateManager.color(1, 1, 1, 1);
            if (upgrade == PlayerUpgrade.UNBROKEN) RitualWheel.medallion(ui.mc, 9, RIGHT_X + 13, y + 8, 15, !locked(upgrade));
            else {
                ui.mc.getTextureManager().bindTexture(UPGRADE_ICONS);
                GlStateManager.enableBlend();
                SystemScreen.drawScaledCustomSizeModalRect(RIGHT_X + 5, y, 24 * i, 0, 24, 24, 16, 16, 72, 24);
            }
            GlStateManager.enableBlend();
            ui.squeezed(upgradeText(key), RIGHT_X + 25, y, 96, SystemScreen.WHITE);
            for (int pip = 0; pip < upgrade.maxRank(); pip++)
                SystemScreen.drawRect(RIGHT_X + 25 + pip * 9, y + 11, RIGHT_X + 32 + pip * 9, y + 14,
                        pip < rank ? 0xff8fe8ff : 0xff1d3a5c);
            boolean max = rank >= upgrade.maxRank();
            String caption = max ? upgradeText("maxed") : confirming == i ? text("sure") : text("cost_levels", PlayerUpgrade.XP_COST);
            ui.button(66 + i, RIGHT_X + 124, y + 1, 48, 14, caption, canBuy(upgrade), mx, my);
            if (SystemScreen.inside(mx, my, RIGHT_X + 4, y, RIGHT_W - 8, UPGRADE_ROW - 1)) {
                String effect = locked(upgrade) ? upgradeText("trial_required")
                        : upgradeText(upgrade == PlayerUpgrade.UNBROKEN ? "unbroken.ready_body" : key + ".body");
                ui.tip(effect);
            }
        }
    }

    private static boolean locked(PlayerUpgrade upgrade) {
        return upgrade == PlayerUpgrade.UNBROKEN && (RitualWheel.trialFlags & PersonalTrials.ENDURED) == 0;
    }

    private boolean canBuy(PlayerUpgrade upgrade) {
        return !locked(upgrade) && ui.mc.player.experienceLevel >= PlayerUpgrade.XP_COST
                && BestiaryClient.upgrades[upgrade.ordinal()] < upgrade.maxRank();
    }

    private static boolean knifeStage(int bit) { return (RitualWheel.trialFlags & bit) != 0; }

    private boolean knifeAction() {
        return focus == PersonalSkill.KNIFE && !RitualWheel.known(focus) && previewAt == 0 && knifeStage(PersonalTrials.VOID_WIN);
    }

    /** What the player must still do to learn the focused skill. */
    private String goal() {
        if (focus == PersonalSkill.CIRCLE) return I18n.format("necrocraft.ritual.goal", RitualWheel.kills, RestorationCircle.REQUIRED_KILLS);
        if (focus == PersonalSkill.BLOOD)
            return I18n.format(focus.goalKey(), BestiaryClient.counts.getOrDefault(new ResourceLocation("minecraft", "skeleton"), 0));
        if (focus == PersonalSkill.SLASH) {
            int wins = 0;
            for (QueenVariant queen : QueenVariant.values()) if (BestiaryClient.counts.getOrDefault(queen.soulId, 0) > 0) wins++;
            return I18n.format(focus.goalKey(), Math.min(2, wins));
        }
        if (knifeAction()) return I18n.format("necrocraft.trial." + (knifeStage(PersonalTrials.AIM_DONE)
                ? knifeConfirm ? "confirm_hint" : "offer_hint" : "aim_hint"));
        return I18n.format(focus.goalKey());
    }

    /** The points of the characteristic that would also give this skill, or null when none does. */
    private String statWay() {
        for (int branch = 0; branch < PlayerStats.BRANCHES.length; branch++)
            for (int tier = 0; tier < PlayerStats.TIERS.length; tier++)
                if (PlayerStats.SKILLS[branch][tier] == focus) {
                    int stat = PlayerStats.BRANCHES[branch];
                    return text("skill_locked", PlayerStats.TIERS[tier], text("stat." + stat), SystemClient.stats[stat]);
                }
        return null;
    }

    private static int wheelX(int slot) { return RIGHT_X + 6 + slot * (164 / PersonalSkill.SLOTS); }

    private void drawFocus(int mx, int my) {
        boolean known = RitualWheel.known(focus);
        ui.button(70, RIGHT_X + 4, 33, 24, 13, "<", true, mx, my);
        GlStateManager.color(1, 1, 1, 1);
        RitualWheel.icon(ui.mc, focus, RIGHT_X + 42, 40, 20, known);
        GlStateManager.enableBlend();
        ui.label(ui.font().trimStringToWidth(I18n.format(focus.nameKey()), 114), RIGHT_X + 56, 36,
                known ? SystemScreen.WHITE : SystemScreen.MUTED);
        if (previewAt != 0) {
            double elapsed = (System.nanoTime() - previewAt) / 50_000_000.0;
            GlStateManager.pushMatrix();
            GlStateManager.translate(RIGHT_X + RIGHT_W / 2F, 112, 0);
            GlStateManager.scale(.82F, .82F, 1);
            RitualPreview.draw(focus, 0, 0, elapsed);
            GlStateManager.popMatrix();
            GlStateManager.enableBlend();
            String note = focus == PersonalSkill.VOID_SENSE ? "necrocraft.ritual.void_sense.preview." + RitualPreview.voidStage(elapsed)
                    : "necrocraft.ritual.preview.note";
            ui.paragraph(I18n.format(note), RIGHT_X + 6, 160, RIGHT_W - 12, 4, SystemScreen.MUTED);
        } else {
            int y = ui.paragraph(I18n.format(focus.nameKey() + ".effect"), RIGHT_X + 6, 54, RIGHT_W - 12, 7, SystemScreen.WHITE);
            y = ui.paragraph(I18n.format("necrocraft.ritual.cost", focus.cost, focus.seconds), RIGHT_X + 6, y + 3, RIGHT_W - 12, 2,
                    SystemScreen.CYAN);
            if (known) ui.paragraph(I18n.format("necrocraft.ritual.slot_hint"), RIGHT_X + 6, y + 3, RIGHT_W - 12, 4, SystemScreen.MUTED);
            else {
                y = ui.paragraph(goal(), RIGHT_X + 6, y + 3, RIGHT_W - 12, 5, 0xffffc98a);
                String other = statWay();
                if (other != null && y < 178) ui.paragraph(other, RIGHT_X + 6, y + 3, RIGHT_W - 12, 3, SystemScreen.MUTED);
            }
        }
        ui.button(71, RIGHT_X + 6, 204, RIGHT_W - 12, 15,
                I18n.format("necrocraft.ritual.preview." + (previewAt == 0 ? "open" : "close")), true, mx, my);
        if (knifeAction()) {
            ui.button(72, RIGHT_X + 6, 228, RIGHT_W - 12, 22, I18n.format("necrocraft.trial."
                    + (knifeStage(PersonalTrials.AIM_DONE) ? knifeConfirm ? "confirm" : "offer" : "start")), true, mx, my);
            return;
        }
        for (int slot = 0; slot < PersonalSkill.SLOTS; slot++) {
            PersonalSkill there = PersonalSkill.at(RitualWheel.layout, slot);
            int x = wheelX(slot), w = 164 / PersonalSkill.SLOTS - 3;
            ui.button(73 + slot, x, 228, w, 22, "", known || there != null, mx, my);
            if (there != null) {
                GlStateManager.color(1, 1, 1, 1);
                RitualWheel.icon(ui.mc, there, x + w / 2, 239, 18, RitualWheel.known(there));
                GlStateManager.enableBlend();
            } else ui.centred(String.valueOf(slot + 1), x + w / 2, 235, w, SystemScreen.MUTED);
            if (there == focus) ui.box(x - 1, 226, w + 2, 25, 0, 0xffffe28a);
        }
    }

    // ------------------------------------------------------------------------------------------------ input

    private void open(PersonalSkill skill) {
        focus = skill;
        focusAt = System.nanoTime();
        previewAt = 0;
        knifeConfirm = false;
    }

    /** Esc steps back out of a skill's card. */
    boolean back() {
        if (previewAt != 0) previewAt = 0;
        else if (focus != null) open(null);
        else return false;
        return true;
    }

    void click(int mx, int my, int button) {
        if (focus != null) {
            for (int slot = 0; slot < PersonalSkill.SLOTS && !knifeAction(); slot++) {
                if (!SystemScreen.inside(mx, my, wheelX(slot), 228, 164 / PersonalSkill.SLOTS - 3, 22)) continue;
                if (button == 1) BestiaryProgressNetwork.clearSkillSlot(slot);
                else if (button == 0 && RitualWheel.known(focus)) BestiaryProgressNetwork.requestSkillSlot(focus, slot);
                else return;
                ui.burst(wheelX(slot) + 14, 239, 0xffe28a, 16);
                ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.5F);
                return;
            }
        }
        if (button != 0) return;
        if (spent() && SystemScreen.inside(mx, my, 200, 220, 30, 12)) {
            // The levels are spent for good, so the first click only asks.
            if (resetAt == 0 || SystemScreen.since(resetAt) > 3) resetAt = System.nanoTime();
            else {
                resetAt = 0;
                BestiaryProgressNetwork.requestStatReset();
            }
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1F);
            return;
        }
        int level = SystemClient.level();
        for (int i = 0; i < PlayerStats.COUNT; i++) {
            if (!SystemScreen.inside(mx, my, 210, statY(i) + 2, 18, 15)) continue;
            if (PlayerStats.free(level, SystemClient.stats) > 0 && SystemClient.stats[i] < PlayerStats.CAP) {
                BestiaryProgressNetwork.requestStat(i);
                popped[i] = System.nanoTime();
                ui.burst(219, statY(i) + 9, 0x8fe0ff, 18);
                ui.sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, .9F + i * .12F);
            } else ui.sound(SoundEvents.BLOCK_NOTE_BASS, .6F);
            return;
        }
        if (focus != null) {
            if (SystemScreen.inside(mx, my, RIGHT_X + 4, 33, 24, 13)) open(null);
            else if (SystemScreen.inside(mx, my, RIGHT_X + 6, 204, RIGHT_W - 12, 15)) {
                knifeConfirm = false;
                previewAt = previewAt == 0 ? System.nanoTime() : 0;
            } else if (knifeAction() && SystemScreen.inside(mx, my, RIGHT_X + 6, 228, RIGHT_W - 12, 22)) {
                boolean offer = knifeStage(PersonalTrials.AIM_DONE);
                if (offer && !knifeConfirm) knifeConfirm = true;
                else {
                    knifeConfirm = false;
                    BestiaryProgressNetwork.requestKnifeTrial(offer);
                }
            } else return;
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            return;
        }
        PersonalSkill clicked = null;
        for (int branch = 0; branch < PlayerStats.BRANCHES.length; branch++)
            for (int tier = 0; tier < PlayerStats.TIERS.length; tier++)
                if (SystemScreen.inside(mx, my, columnX(branch) - 12, rowY(tier) - 12, 24, 24)) clicked = PlayerStats.SKILLS[branch][tier];
        if (outsider() != null && SystemScreen.inside(mx, my, columnX(0) - 12, 132, 150, 24)) clicked = outsider();
        if (clicked != null) {
            open(clicked);
            ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.3F);
            return;
        }
        for (PlayerUpgrade upgrade : PlayerUpgrade.values()) {
            int i = upgrade.ordinal(), y = UPGRADE_Y + i * UPGRADE_ROW;
            if (!SystemScreen.inside(mx, my, RIGHT_X + 124, y + 1, 48, 14)) continue;
            if (!canBuy(upgrade)) ui.sound(SoundEvents.BLOCK_NOTE_BASS, .6F);
            else if (confirming != i) {
                // Experience levels are spent for good, so the first click only asks.
                confirming = i;
                confirmAt = System.nanoTime();
                ui.sound(SoundEvents.UI_BUTTON_CLICK, 1F);
            } else {
                confirming = -1;
                BestiaryProgressNetwork.requestPlayerUpgrade(upgrade);
                ui.burst(RIGHT_X + 148, y + 8, 0xffe28a, 30);
                ui.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.6F);
            }
            return;
        }
    }
}
