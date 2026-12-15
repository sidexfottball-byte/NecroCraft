package studio.osx2.necrocraft;

import net.minecraft.world.World;

/** Every seventh evening is a feast in the Copper Mug: the bard plays on, the regulars dance, drinks are free, the board pays double. */
final class TavernFestival {
    private TavernFestival() {}

    static long day(World w) { return w.getWorldTime() / 24000; }

    static boolean on(World w) {
        long t = w.getWorldTime();
        long inDay = t % 24000;
        return day(w) % 7 == 6 && inDay >= 11000 && inDay < 23000;
    }
}
