package studio.osx2.necrocraft.client;

/** First progress packet of a connection establishes a silent baseline. */
final class RitualUnlocks {
    private int seen;
    private boolean initialized;

    void reset() { seen = 0; initialized = false; }

    int update(int mask) {
        int added = initialized ? mask & ~seen : 0;
        seen |= mask;
        initialized = true;
        return added;
    }
}
