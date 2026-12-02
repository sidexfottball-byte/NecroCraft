package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;

/** What the client knows about the System: the rank and today's contracts, as the bestiary page shows them. */
public final class SystemClient {
    static final class Row {
        String id;
        int target, progress, status, exp, levels, rankGain, upgrade;
        boolean trial;
    }

    static int rank, health;
    static Row[] rows = new Row[0];
    private static long refreshAt;
    private static long receivedAt;
    private static int rankBefore = -1;
    /** Time of the last rank change, for the page's glow. */
    static long rankChangedAt;

    private SystemClient() {}

    public static void receive(INetHandler connection, int newRank, int newHealth, int refresh, String[] ids, int[] target,
                               int[] progress, int[] status, int[] exp, int[] levels, int[] rankGain, int[] upgrade, boolean[] trial) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.world == null || client.getConnection() != connection) return;
            if (rankBefore >= 0 && newRank != rankBefore) rankChangedAt = System.nanoTime();
            rankBefore = newRank;
            rank = newRank;
            health = newHealth;
            receivedAt = System.nanoTime();
            refreshAt = receivedAt + refresh * 50_000_000L;
            Row[] fresh = new Row[ids.length];
            for (int i = 0; i < ids.length; i++) {
                Row row = new Row();
                row.id = ids[i];
                row.target = target[i];
                row.progress = progress[i];
                row.status = status[i];
                row.exp = exp[i];
                row.levels = levels[i];
                row.rankGain = rankGain[i];
                row.upgrade = upgrade[i];
                row.trial = trial[i];
                fresh[i] = row;
            }
            rows = fresh;
        });
    }

    /** Seconds until the daily contracts change. */
    static int secondsToRefresh() {
        return (int) Math.max(0, (refreshAt - System.nanoTime()) / 1_000_000_000L);
    }
}
