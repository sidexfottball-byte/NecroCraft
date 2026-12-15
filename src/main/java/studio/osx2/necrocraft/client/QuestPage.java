package studio.osx2.necrocraft.client;

import net.minecraft.client.resources.I18n;
import studio.osx2.necrocraft.NecroSounds;
import studio.osx2.necrocraft.BestiaryProgressNetwork;

final class QuestPage {
    private final SystemScreen ui;

    QuestPage(SystemScreen ui) { this.ui = ui; }

    void draw(int mx, int my) {
        ui.box(104, 31, 308, 56, 0x99122846, SystemScreen.LINE);
        ui.squeezed(I18n.format("necrocraft.system.rank." + SystemClient.rank), 112, 42, 136, SystemScreen.WHITE);
        ui.paragraph(QuestNoticeOverlay.text("rank_rule"), 112, 62, 202, 2, SystemScreen.MUTED);
        ui.squeezed(QuestNoticeOverlay.text("failures", SystemClient.failures), 316, 42, 88, 0xfff38f96);

        SystemClient.Row row = SystemClient.rows.length == 0 ? null : SystemClient.rows[0];
        if (row == null) {
            ui.box(104, 104, 308, 108, 0x99122846, SystemScreen.LINE);
            ui.centred(QuestNoticeOverlay.text("empty"), 258, 144, 290, SystemScreen.WHITE);
            ui.centred(QuestNoticeOverlay.text("empty_hint"), 258, 164, 288, SystemScreen.MUTED);
            return;
        }

        boolean ready = row.status == 2;
        int accent = ready ? 0xff84e0a1 : 0xff8fe8ff;
        ui.box(104, 104, 308, 108, 0x99122846, accent);
        ui.squeezed(QuestNoticeOverlay.name(row), 113, 113, 285, accent);
        ui.paragraph(QuestNoticeOverlay.description(row), 113, 129, 284, 3, SystemScreen.MUTED);
        ui.bar(113, 165, 286, Math.min(1F, row.progress / (float) Math.max(1, row.target)));
        String state = ready ? QuestNoticeOverlay.text("claim_hint")
                : QuestNoticeOverlay.text("tracking", row.progress, row.target, QuestNoticeOverlay.clock(SystemClient.secondsToRefresh()));
        ui.squeezed(state, 113, 174, 280, SystemScreen.WHITE);
        ui.squeezed(QuestNoticeOverlay.reward(row), 113, 195, ready ? 203 : 285, 0xff9fd08c);
        if (ready) ui.button(112, 327, 187, 74, 19, QuestNoticeOverlay.text("claim"), true, mx, my);
    }

    void click(int mx, int my) {
        if (SystemClient.rows.length == 0 || SystemClient.rows[0].status != 2
                || !SystemScreen.inside(mx, my, 327, 187, 74, 19)) return;
        BestiaryProgressNetwork.systemAction(1, SystemClient.rows[0].id);
        ui.sound(NecroSounds.RUNE, 1.1F);
    }
}
