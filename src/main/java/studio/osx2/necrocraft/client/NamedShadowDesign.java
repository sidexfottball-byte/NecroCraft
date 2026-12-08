package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.List;

/**
 * The boxes of the named knights. The game builds its models from this list and docs/art/NamedShadowAssets.java paints
 * the textures and the Blockbench files from it, so the two never drift apart. Nothing here depends on Minecraft.
 */
public final class NamedShadowDesign {
    public static final int SIZE = 128;
    public static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5, CAPE = 6;
    /** Where each limb turns, in the coordinates of the biped: y grows downwards, the front is -z. */
    public static final float[][] PIVOTS = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}, {0, 1, 2.6F}};

    public enum Skin { PLATE, DARK, TRIM, CLOTH, PLUME, BLADE, GRIP, GLOW }

    public static final class Box {
        public final int limb, w, h, d;
        public final float x, y, z;
        public final Skin skin;
        public int u, v;

        Box(int limb, Skin skin, float x, float y, float z, int w, int h, int d) {
            this.limb = limb;
            this.skin = skin;
            this.x = x;
            this.y = y;
            this.z = z;
            this.w = w;
            this.h = h;
            this.d = d;
        }
    }

    private final List<Box> boxes = new ArrayList<>();

    private void box(int limb, Skin skin, double x, double y, double z, int w, int h, int d) {
        boxes.add(new Box(limb, skin, (float) x, (float) y, (float) z, w, h, d));
    }

    /** A box on the right side and its mirror on the left. */
    private void pair(int right, int left, Skin skin, double x, double y, double z, int w, int h, int d) {
        box(right, skin, x, y, z, w, h, d);
        box(left, skin, -x - w, y, z, w, h, d);
    }

    /** What both knights wear: an under-suit, a breastplate, greaves and gauntlets. */
    private void knight() {
        box(HEAD, Skin.PLATE, -4.5, -8.5, -4.5, 9, 9, 9);
        box(HEAD, Skin.DARK, -3.5, -5.5, -4.8, 7, 5, 1);
        pair(HEAD, HEAD, Skin.GLOW, -2.8, -4.5, -5, 2, 1, 1);
        box(BODY, Skin.PLATE, -4.5, -.2, -2.8, 9, 7, 5);
        box(BODY, Skin.TRIM, -3, -.5, -3.1, 6, 2, 1);
        box(BODY, Skin.DARK, -3.5, 6.5, -2, 7, 4, 4);
        box(BODY, Skin.TRIM, -4, 10, -2.5, 8, 2, 5);
        box(BODY, Skin.CLOTH, -2, 12, -2.8, 4, 8, 1);
        pair(RIGHT_ARM, LEFT_ARM, Skin.DARK, -3, -1, -2, 4, 7, 4);
        pair(RIGHT_ARM, LEFT_ARM, Skin.PLATE, -3.5, 5, -2.5, 5, 5, 5);
        pair(RIGHT_ARM, LEFT_ARM, Skin.TRIM, -3.5, 5, -2.5, 5, 1, 5);
        pair(RIGHT_ARM, LEFT_ARM, Skin.DARK, -2.5, 10, -1.5, 3, 2, 3);
        pair(RIGHT_LEG, LEFT_LEG, Skin.DARK, -2, 0, -2, 4, 6, 4);
        pair(RIGHT_LEG, LEFT_LEG, Skin.PLATE, -2.5, 5.9, -2.5, 5, 6, 5);
        pair(RIGHT_LEG, LEFT_LEG, Skin.TRIM, -1.5, 4.5, -3, 3, 3, 1);
    }

    public static List<Box> igris() {
        NamedShadowDesign d = new NamedShadowDesign();
        d.knight();
        // A tall red plume that falls behind the back, and two blades on the temples.
        d.box(HEAD, Skin.TRIM, -1, -9.5, -3, 2, 2, 5);
        d.box(HEAD, Skin.PLUME, -.5, -13.5, -1, 1, 4, 6);
        d.box(HEAD, Skin.PLUME, -.5, -12, 5, 1, 7, 3);
        d.box(HEAD, Skin.PLUME, -.5, -7, 7, 1, 6, 2);
        d.pair(HEAD, HEAD, Skin.TRIM, -5.5, -9.5, -1, 1, 5, 2);
        d.pair(RIGHT_ARM, LEFT_ARM, Skin.PLATE, -4.5, -3, -3, 6, 4, 6);
        d.pair(RIGHT_ARM, LEFT_ARM, Skin.TRIM, -4.5, 1, -3, 6, 1, 6);
        d.box(BODY, Skin.GLOW, -1, 2, -3.3, 2, 2, 1);
        d.box(CAPE, Skin.CLOTH, -5, 0, 0, 10, 20, 1);
        // The greatsword, held forward out of the right hand.
        d.box(RIGHT_ARM, Skin.GRIP, -1.5, 10, -1, 1, 1, 5);
        d.box(RIGHT_ARM, Skin.TRIM, -2, 8, -2, 2, 5, 1);
        d.box(RIGHT_ARM, Skin.BLADE, -1.5, 9, -18, 1, 3, 16);
        d.box(RIGHT_ARM, Skin.BLADE, -1.5, 10, -20, 1, 1, 2);
        return pack(d.boxes);
    }

    public static List<Box> bellion() {
        NamedShadowDesign d = new NamedShadowDesign();
        d.knight();
        // A crown of horns, layered shoulders with spikes, a split cloak and the long jointed blade.
        d.pair(HEAD, HEAD, Skin.TRIM, -6, -12, -1, 2, 6, 2);
        d.pair(HEAD, HEAD, Skin.TRIM, -7, -15, -1, 1, 4, 1);
        d.pair(HEAD, HEAD, Skin.TRIM, -3, -11, -4, 1, 3, 1);
        d.box(HEAD, Skin.TRIM, -.5, -13, -4.5, 1, 5, 1);
        d.pair(RIGHT_ARM, LEFT_ARM, Skin.PLATE, -5.5, -3.5, -3.5, 7, 4, 7);
        d.pair(RIGHT_ARM, LEFT_ARM, Skin.TRIM, -5.5, .5, -3.5, 7, 1, 7);
        d.pair(RIGHT_ARM, LEFT_ARM, Skin.PLATE, -6.5, -5, -2, 4, 2, 4);
        d.pair(RIGHT_ARM, LEFT_ARM, Skin.TRIM, -7, -8, -1, 2, 4, 2);
        d.box(BODY, Skin.GLOW, -1.5, 1.8, -3.4, 3, 3, 1);
        d.box(BODY, Skin.TRIM, -5, -1.5, 1.5, 10, 3, 2);
        d.pair(CAPE, CAPE, Skin.CLOTH, -7, 0, 0, 6, 22, 1);
        d.box(CAPE, Skin.CLOTH, -2, 0, .2, 4, 15, 1);
        d.box(RIGHT_ARM, Skin.GRIP, -1.5, 10, -1, 1, 1, 5);
        d.box(RIGHT_ARM, Skin.TRIM, -2, 8.5, -2, 2, 4, 1);
        for (int i = 0; i < 6; i++) {
            d.box(RIGHT_ARM, Skin.BLADE, -1.5, 9 + (i % 2 == 0 ? -.5 : .5), -6 - i * 4, 1, 2, 4);
            d.box(RIGHT_ARM, Skin.GLOW, -1.4, 10, -3 - i * 4, 1, 1, 1);
        }
        return pack(d.boxes);
    }

    /** Lays the unfolded boxes out on the sheet in shelves, tallest first. */
    private static List<Box> pack(List<Box> boxes) {
        List<Box> order = new ArrayList<>(boxes);
        order.sort((a, b) -> (b.d + b.h) - (a.d + a.h));
        int x = 0, y = 0, shelf = 0;
        for (Box box : order) {
            int width = 2 * (box.w + box.d), height = box.d + box.h;
            if (x + width > SIZE) {
                x = 0;
                y += shelf;
                shelf = 0;
            }
            if (y + height > SIZE) throw new IllegalStateException("The shadow sheet is full");
            box.u = x;
            box.v = y;
            x += width;
            shelf = Math.max(shelf, height);
        }
        return boxes;
    }
}
