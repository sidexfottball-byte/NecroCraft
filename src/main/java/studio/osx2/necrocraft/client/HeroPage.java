package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.PlayerStats;
import studio.osx2.necrocraft.PlayerExperience;

/** Passive character statistics and point allocation. */
final class HeroPage {

    private final SystemScreen ui;
    private final float[] shown = new float[PlayerStats.COUNT];
    private final long[] popped = new long[PlayerStats.COUNT];
    private long resetAt;
    private float shownXp;

    HeroPage(SystemScreen ui) { this.ui = ui; }

    private static String text(String key, Object... values) { return I18n.format("necrocraft.window." + key, values); }

    private static int statY(int stat) { return 48 + stat * 20; }

    void draw(int mx, int my) {
        drawStats(mx, my);
    }

    private void drawStats(int mx, int my) {
        int level = SystemClient.level(), points = PlayerStats.free(level, SystemClient.stats, SystemClient.statLegacyBonus);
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
        int next = PlayerExperience.experienceForNextLevel(level);
        shownXp = ui.toward(shownXp, next == 0 ? 1 : PlayerExperience.experienceInLevel(SystemClient.experience) / (float) next, 5);
        ui.bar(110, 246, 116, shownXp);
        if (SystemScreen.inside(mx, my, 110, 244, 116, 10))
            ui.tip(next == 0 ? text("xp_full") : text("xp", PlayerExperience.experienceInLevel(SystemClient.experience), next));
    }

    private static boolean spent() {
        for (int value : SystemClient.stats) if (value > 0) return true;
        return false;
    }

    void click(int mx, int my, int button) {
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
            if (PlayerStats.free(level, SystemClient.stats, SystemClient.statLegacyBonus) > 0 && SystemClient.stats[i] < PlayerStats.CAP) {
                BestiaryProgressNetwork.requestStat(i);
                popped[i] = System.nanoTime();
                ui.burst(219, statY(i) + 9, 0x8fe0ff, 18);
                ui.sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, .9F + i * .12F);
            } else ui.sound(SoundEvents.BLOCK_NOTE_BASS, .6F);
            return;
        }
    }
}
