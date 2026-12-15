package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;

/** What the client knows about the System: the rank and today's contracts, as the bestiary page shows them. */
public final class SystemClient {
    static long raceAt;
    static final class Row {
        String id;
        int target, progress, status, exp, levels, rankGain;
        int kind;
    }

    static int rank, health, failures, slots = 1, debt, experience, gatesClosed, elites;
    static boolean monarch, clean;
    static int statLegacyBonus;
    static int[] stats = new int[studio.osx2.necrocraft.PlayerStats.COUNT];

    /** How many servants the player may keep. */
    public static int slotLimit() { return Math.max(1, slots); }
    /** The reserve of mana as the server counts it: halved while a debt is owed. */
    static int level() { return studio.osx2.necrocraft.PlayerExperience.levelAt(experience); }

    static int mana(int full) {
        full += stats[studio.osx2.necrocraft.PlayerStats.INTELLECT] * studio.osx2.necrocraft.PlayerStats.MANA_PER_INTELLECT;
        if (monarch) full += full * studio.osx2.necrocraft.ShadowMonarch.MANA_PERCENT / 100;
        return debt > 0 ? full / 2 : full;
    }

    static Row[] rows = new Row[0];
    private static long refreshAt;
    private static long receivedAt;
    private static int rankBefore = -1;
    /** Time of the last rank change, for the page's glow. */
    static long rankChangedAt;

    private SystemClient() {}

    public static void receiveClass(INetHandler connection, boolean newMonarch, boolean newClean, int newGates, int newElites) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.world == null || client.getConnection() != connection) return;
            monarch = newMonarch;
            clean = newClean;
            gatesClosed = newGates;
            elites = newElites;
        });
    }

    public static void receive(INetHandler connection, int[] newStats, int newLegacyBonus, int newExperience, int newDebt, int newRank, int newHealth, int newSlots, int refresh, String[] ids, int[] target,
                               int[] progress, int[] status, int[] exp, int[] levels, int[] rankGain, int[] kind, int newFailures, int notice, int serial, int race) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.world == null || client.getConnection() != connection) return;
            if (rankBefore >= 0 && newRank != rankBefore) rankChangedAt = System.nanoTime();
            rankBefore = newRank;
            rank = newRank;
            health = newHealth;
            slots = newSlots;
            debt = newDebt;
            stats = newStats;
            statLegacyBonus = newLegacyBonus;
            experience = newExperience;
            receivedAt = System.nanoTime();
            raceAt = race<0?0:receivedAt+race*50_000_000L;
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
                row.kind = kind[i];
                fresh[i] = row;
            }
            rows = fresh;
            failures = Math.max(0, Math.min(3, newFailures));
            QuestNoticeOverlay.receive(connection, notice, serial, failures, fresh.length == 0 ? null : fresh[0], refresh);
        });
    }

    /** Estimated real time until the synced deadline (at 20 TPS). */
    static int secondsToRefresh() {
        return (int) Math.max(0, (refreshAt - System.nanoTime()) / 1_000_000_000L);
    }
}
