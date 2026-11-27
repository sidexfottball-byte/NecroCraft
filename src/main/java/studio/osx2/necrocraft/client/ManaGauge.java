package studio.osx2.necrocraft.client;

import net.minecraft.client.gui.Gui;

final class ManaGauge {
    private float from;
    private float target;
    private long changedAt;
    private long duration;
    private boolean ready;

    void reset() {
        ready = false;
        changedAt = 0;
    }

    void update(int mana, int maximum) {
        float next = Math.max(0, Math.min(1, mana / (float) Math.max(1, maximum)));
        if (!ready) {
            from = target = next;
            ready = true;
            return;
        }
        if (target == next) return;
        long now = System.nanoTime();
        from = fraction(now);
        target = next;
        changedAt = now;
        duration = 170_000_000L + (long) (380_000_000L * Math.min(1, Math.abs(target - from) * 2));
    }

    private float fraction(long now) {
        if (changedAt == 0 || now - changedAt >= duration) return target;
        float t = (now - changedAt) / (float) duration;
        float tail = 1 - t;
        return from + (target - from) * (1 - tail * tail * tail);
    }

    void draw(int x, int y, int width, int height, boolean inBook) {
        if (width < 3 || height < 5) return;
        int inside = width - 2;
        Gui.drawRect(x, y, x + width, y + height, inBook ? 0xffa46e48 : 0xff55718a);
        Gui.drawRect(x + 1, y + 1, x + width - 1, y + height - 1, 0xff152237);
        if (!ready) return;
        long now = System.nanoTime();
        int full = Math.round(inside * fraction(now));
        float age = changedAt == 0 ? 1 : Math.min(1, (now - changedAt) / 620_000_000.0F);
        if (target < from && age < 1) {
            int trail = Math.round(inside * (target + (from - target) * (1 - age * age)));
            Gui.drawRect(x + 1 + full, y + 1, x + 1 + Math.max(full, trail), y + height - 1, 0xff42688d);
        }
        if (full == 0) return;
        int left = x + 1;
        int right = left + full;
        Gui.drawRect(left, y + 1, right, y + height - 1, 0xff247aca);
        Gui.drawRect(left, y + 1, right, y + 2, 0xff8edbff);
        Gui.drawRect(left, y + height - 2, right, y + height - 1, 0xff1b55a3);
        long cycle = Math.floorMod(now, 3_700_000_000L);
        if (cycle < 710_000_000L && full >= 8) {
            int sweep = left - 7 + Math.round((full + 14) * cycle / 710_000_000.0F);
            int start = Math.max(left, sweep - 5);
            int end = Math.min(right, sweep + 3);
            if (end > start) {
                Gui.drawRect(start, y + 2, end, y + height - 2, 0x4ca7edff);
                if (sweep >= left && sweep < right) Gui.drawRect(sweep, y + 1, sweep + 1, y + height - 1, 0xffa3e6ff);
            }
        }
    }
}
