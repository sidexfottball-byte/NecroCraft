package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import studio.osx2.necrocraft.BestiaryProgressNetwork;

/**
 * The orders of the System: rank, the quests of the day, the chains, the hidden deeds and the perks of the rank.
 * Hover ids 112 to 119 belong to this page.
 */
final class QuestPage {
    private static final int ROWS = 4;
    private final SystemScreen ui;
    private final float[] fill = new float[ROWS];
    /** 0 today, 1 chains, 2 hidden deeds. */
    private int tab;
    private long tabAt;

    QuestPage(SystemScreen ui) { this.ui = ui; }

    private static String text(String key, Object... values) { return I18n.format("necrocraft.bestiary.system." + key, values); }

    private static String rankName(int rank) { return I18n.format("necrocraft.system.rank." + rank); }

    private static int rowY(int row) { return 70 + row * 41; }

    private List<SystemClient.Row> shown() {
        List<SystemClient.Row> list = new ArrayList<>();
        for (SystemClient.Row row : SystemClient.rows)
            if (tab == 0 ? row.kind < 3 : row.kind == tab + 2) list.add(row);
        return list;
    }

    void draw(int mx, int my) {
        int rank = SystemClient.rank;
        double pulse = .5 + .5 * Math.sin(System.nanoTime() * 1e-9 * 4.0);
        ui.box(104, 30, 308, 36, 0x99122846, SystemScreen.LINE);
        SystemScreen.drawRect(122, 41, 260, 43, 0xff1d3a5c);
        SystemScreen.drawRect(122, 41, 122 + 46 * Math.min(rank, 3), 43, 0xff7fd2ff);
        for (int i = 0; i < 4; i++) {
            int x = 122 + i * 46;
            if (i == rank) SystemScreen.drawRect(x - 8, 34, x + 8, 50, (int) (50 + 70 * pulse) << 24 | 0x7fd2ff);
            SystemScreen.drawRect(x - 5, 37, x + 5, 47, i <= rank ? 0xff8fe8ff : 0xff24466c);
            ui.centred(rankName(i), x, 54, 44, i <= rank ? SystemScreen.WHITE : SystemScreen.MUTED);
        }
        int seconds = SystemClient.secondsToRefresh();
        ui.centred(text("refresh", seconds / 60, String.format("%02d", seconds % 60)), 346, 35, 124, SystemScreen.MUTED);
        for (int i = 0; i < 3; i++) ui.button(116 + i, 283 + i * 43, 47, 41, 15, text("tab." + i), true, mx, my);
        SystemScreen.drawRect(283 + tab * 43, 62, 324 + tab * 43, 64, 0xff8fe8ff);
        if (SystemScreen.inside(mx, my, 108, 32, 170, 32)) ui.tip(text("bonus", SystemClient.health / 2));

        List<SystemClient.Row> rows = shown();
        if (rows.isEmpty()) ui.centred(text("empty"), 258, 140, 290, SystemScreen.MUTED);
        for (int i = 0; i < rows.size() && i < ROWS; i++) {
            SystemClient.Row row = rows.get(i);
            // A hidden deed keeps its name to itself until it is done.
            boolean unknown = row.kind == 4 && row.status != 3;
            int y = rowY(i);
            int accent = row.status == 2 ? 0xff6ccf6a : row.kind == 2 ? 0xffe05a4a : row.kind == 1 || row.kind == 4 ? 0xffcf68d0
                    : row.kind == 3 ? 0xffffd36a : 0xff4fc3ff;
            float enter = SystemScreen.ease((SystemScreen.since(Math.max(ui.sectionAt(), tabAt)) - i * .06F) / .3F);
            GlStateManager.pushMatrix();
            GlStateManager.translate((1 - enter) * 40, 0, 0);
            ui.box(104, y, 308, 39, 0x99122846, row.status == 3 ? SystemScreen.LINE : accent);
            int color = row.status == 3 ? SystemScreen.MUTED : SystemScreen.WHITE;
            String key = "necrocraft.system.quest." + row.id;
            ui.squeezed(unknown ? "???" : I18n.format(key + ".name"), 110, y + 4, 160, color);
            String kind = row.kind == 4 ? text("secret") : row.kind == 3 ? text("chain") : row.kind == 2 ? text("mandate")
                    : row.kind == 1 ? text(row.rankGain > 0 ? "rank_up" : "trial") : text("daily");
            ui.label(kind, 336 - ui.font().getStringWidth(kind), y + 4, row.status == 3 ? SystemScreen.MUTED : accent);
            ui.paragraph(unknown ? I18n.format("necrocraft.system.hidden_desc") : I18n.format(key + ".desc"), 110, y + 14, 226, 2, SystemScreen.MUTED);
            fill[i] = ui.toward(fill[i], row.status == 3 ? 1 : Math.min(1F, row.progress / (float) Math.max(1, row.target)), 8);
            ui.bar(110, y + 33, 226, fill[i]);
            String label = row.status == 0 ? text("accept") : row.status == 4 ? text("start")
                    : row.status == 1 ? unknown ? "?" : text("taken", row.progress, row.target) : row.status == 2 ? text("claim") : text("done");
            ui.button(112 + i, 342, y + 5, 66, 17, label, row.status == 0 || row.status == 2 || row.status == 4, mx, my);
            ui.centred(text("reward", row.exp, row.levels), 375, y + 27, 66, row.status == 3 ? SystemScreen.MUTED : 0xff9fd08c);
            GlStateManager.popMatrix();
        }

        for (int i = 0; i < 3; i++) {
            boolean owned = rank > i;
            int x = 104 + i * 104;
            ui.box(x, 236, 100, 20, 0x99122846, owned ? 0xff6ccf6a : SystemScreen.LINE);
            ui.centred(text("perk." + i), x + 50, 242, 92, owned ? SystemScreen.WHITE : SystemScreen.MUTED);
            if (SystemScreen.inside(mx, my, x, 236, 100, 20))
                ui.tip(owned ? text("perk." + i + ".desc", RankSkillKeys.name(i)) : text("perk.locked", rankName(i + 1)));
        }
    }

    void click(int mx, int my) {
        for (int i = 0; i < 3; i++) {
            if (!SystemScreen.inside(mx, my, 283 + i * 43, 47, 41, 15)) continue;
            if (tab != i) {
                tab = i;
                tabAt = System.nanoTime();
                java.util.Arrays.fill(fill, 0);
                ui.sound(SoundEvents.UI_BUTTON_CLICK, 1.2F);
            }
            return;
        }
        List<SystemClient.Row> rows = shown();
        for (int i = 0; i < rows.size() && i < ROWS; i++) {
            if (!SystemScreen.inside(mx, my, 342, rowY(i) + 5, 66, 17)) continue;
            SystemClient.Row row = rows.get(i);
            if (row.status == 4) {
                // The stage is played in the world, so the menu steps aside.
                ui.sound(SoundEvents.UI_BUTTON_CLICK, 1F);
                BestiaryProgressNetwork.systemAction(2, row.id);
                net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(null);
            } else if (row.status == 0 || row.status == 2) {
                BestiaryProgressNetwork.systemAction(row.status == 0 ? 0 : 1, row.id);
                ui.burst(375, rowY(i) + 13, row.status == 2 ? 0xffe28a : 0x8fe0ff, 24);
                ui.sound(row.status == 2 ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.UI_BUTTON_CLICK, 1.4F);
            }
            return;
        }
    }
}
