import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import javax.imageio.ImageIO;

/**
 * Generates the Necromancer Overlord for Blockbench: models/blockbench/necromancer.bbmodel (editable, with animations),
 * the colour texture and the glow texture used by the game.
 *
 * Run from the project root:  javac -d build/art docs/art/NecromancerModel.java && java -cp build/art NecromancerModel
 *
 * Conventions: Y up, one block = 16 units, the front of the model looks towards -Z (Blockbench "north"). Rotations are
 * right-handed and applied in Z, Y, X order. After editing the model in Blockbench, save it over the same file: the
 * game loads it directly from models/blockbench/necromancer.bbmodel (copied into the jar by Gradle).
 */
public final class NecromancerModel {
    static final int TEX = 256;
    static final BufferedImage COLOR = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);
    static final BufferedImage GLOW = new BufferedImage(TEX, TEX, BufferedImage.TYPE_INT_ARGB);
    static int shelfX, shelfY, shelfH;
    static final Random RANDOM = new Random(7);

    static final int METAL = 0x4A4E57, METAL_DARK = 0x2C2F36, GOLD = 0xB5902F, GREEN = 0x1D5C3C, GREEN_DARK = 0x113823,
            BONE = 0xD8D2B8, GLOW_GREEN = 0x74FF8C, BLACK = 0x14161A, CLOTH = 0x20262B;

    static final class Cube {
        String name, material;
        double[] from, to;
        int u, v, w, h, d;
        String uuid;
    }

    static final class Group {
        Group parent;
        String name, uuid;
        double[] origin;
        final List<Object> children = new ArrayList<>();
    }

    static final List<Cube> CUBES = new ArrayList<>();
    static final Map<String, Group> GROUPS = new LinkedHashMap<>();

    static String id(String name) { return UUID.nameUUIDFromBytes(("necromancer/" + name).getBytes(StandardCharsets.UTF_8)).toString(); }

    static Group group(String name, double x, double y, double z) {
        Group g = new Group();
        g.name = name;
        g.uuid = id("group/" + name);
        g.origin = new double[]{x, y, z};
        GROUPS.put(name, g);
        return g;
    }

    static Cube cube(Group parent, String name, double x1, double y1, double z1, double x2, double y2, double z2, int material) {
        Cube c = new Cube();
        c.name = name;
        c.uuid = id("cube/" + name);
        c.from = new double[]{x1, y1, z1};
        c.to = new double[]{x2, y2, z2};
        c.w = Math.max(1, (int) Math.round(x2 - x1));
        c.h = Math.max(1, (int) Math.round(y2 - y1));
        c.d = Math.max(1, (int) Math.round(z2 - z1));
        int fw = 2 * (c.w + c.d), fh = c.d + c.h;
        if (shelfX + fw > TEX) { shelfX = 0; shelfY += shelfH + 1; shelfH = 0; }
        if (shelfY + fh > TEX) throw new IllegalStateException("Texture is full at " + name);
        c.u = shelfX;
        c.v = shelfY;
        shelfX += fw + 1;
        shelfH = Math.max(shelfH, fh);
        paint(c, material);
        CUBES.add(c);
        parent.children.add(c);
        return c;
    }

    static int[] faceRect(Cube c, String face) {
        switch (face) {
            case "east": return new int[]{c.u, c.v + c.d, c.u + c.d, c.v + c.d + c.h};
            case "north": return new int[]{c.u + c.d, c.v + c.d, c.u + c.d + c.w, c.v + c.d + c.h};
            case "west": return new int[]{c.u + c.d + c.w, c.v + c.d, c.u + 2 * c.d + c.w, c.v + c.d + c.h};
            case "south": return new int[]{c.u + 2 * c.d + c.w, c.v + c.d, c.u + 2 * c.d + 2 * c.w, c.v + c.d + c.h};
            case "up": return new int[]{c.u + c.d, c.v, c.u + c.d + c.w, c.v + c.d};
            default: return new int[]{c.u + c.d + c.w, c.v, c.u + c.d + 2 * c.w, c.v + c.d};
        }
    }

    static int shade(int rgb, double factor) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * factor), g = (int) Math.min(255, ((rgb >> 8) & 255) * factor),
                b = (int) Math.min(255, (rgb & 255) * factor);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    static void paint(Cube c, int base) {
        String[] faces = {"north", "east", "south", "west", "up", "down"};
        double[] light = {1.0, .86, .8, .86, 1.15, .62};
        for (int i = 0; i < faces.length; i++) {
            int[] r = faceRect(c, faces[i]);
            for (int x = r[0]; x < r[2]; x++) {
                for (int y = r[1]; y < r[3]; y++) {
                    double noise = .93 + RANDOM.nextDouble() * .14;
                    boolean edge = x == r[0] || y == r[1] || x == r[2] - 1 || y == r[3] - 1;
                    COLOR.setRGB(x, y, shade(base, light[i] * noise * (edge ? .72 : 1)));
                }
            }
        }
    }

    static void pixel(Cube c, String face, int x, int y, int rgb, boolean glow) {
        int[] r = faceRect(c, face);
        int px = r[0] + x, py = r[1] + y;
        if (px < r[0] || px >= r[2] || py < r[1] || py >= r[3]) return;
        COLOR.setRGB(px, py, 0xFF000000 | rgb);
        if (glow) GLOW.setRGB(px, py, 0xFF000000 | rgb);
    }

    static void fill(Cube c, String face, int x, int y, int w, int h, int rgb, boolean glow) {
        for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) pixel(c, face, x + i, y + j, rgb, glow);
    }

    // ------------------------------------------------------------------------------------------------ the model

    static Group root;

    static void build() {
        root = group("root", 0, 0, 0);
        Group body = group("body", 0, 16, 0);
        Group head = group("head", 0, 32, 0);
        Group armA = group("armA", -9, 31, 0);
        Group armB = group("armB", 9, 31, 0);
        Group staff = group("staff", -9.5, 13.5, 0);
        Group cloak = group("cloak", 0, 33, 4.5);
        Group cloakLow = group("cloakLow", 0, 16, 5);
        Group legA = group("legA", -3, 15, 0);
        Group legB = group("legB", 3, 15, 0);
        root.children.add(body);
        root.children.add(legA);
        root.children.add(legB);
        Group souls = group("souls", 0, 28, 0);
        root.children.add(souls);
        body.children.add(head);
        body.children.add(armA);
        body.children.add(armB);
        body.children.add(cloak);
        armA.children.add(staff);
        cloak.children.add(cloakLow);

        Cube chest = cube(body, "chest", -6, 21, -3.5, 6, 32, 3.5, METAL);
        fill(chest, "north", 4, 3, 4, 4, GOLD, false);
        fill(chest, "north", 5, 4, 2, 2, BLACK, false);
        fill(chest, "north", 3, 9, 6, 1, GOLD, false);
        Cube belly = cube(body, "belly", -5, 16, -3, 5, 21, 3, METAL_DARK);
        fill(belly, "north", 1, 2, 8, 1, GOLD, false);
        Cube belt = cube(body, "belt", -5.5, 15, -3.4, 5.5, 17, 3.4, BLACK);
        fill(belt, "north", 4, 0, 3, 2, GOLD, false);
        Cube tabard = cube(body, "tabard", -3, 4, -3.8, 3, 16, -3.5, GREEN);
        fill(tabard, "north", 0, 10, 6, 2, GOLD, false);
        fill(tabard, "north", 2, 2, 2, 5, GREEN_DARK, false);
        cube(body, "collar", -7, 30, -4.5, 7, 34, 4.5, METAL_DARK);
        Cube padA = cube(body, "padA", -12, 29, -4.5, -6, 34, 4.5, METAL);
        Cube padB = cube(body, "padB", 6, 29, -4.5, 12, 34, 4.5, METAL);
        for (Cube p : new Cube[]{padA, padB}) fill(p, "up", 0, 0, p.w, 1, GOLD, false);
        cube(body, "spikeA", -11, 34, -1, -9, 38.5, 1, METAL_DARK);
        cube(body, "spikeB", 9, 34, -1, 11, 38.5, 1, METAL_DARK);

        cube(head, "hood", -5, 33, -5, 5, 43, 5, GREEN_DARK);
        Cube mask = cube(head, "mask", -3.5, 34, -5.4, 3.5, 41, -4.9, METAL);
        fill(mask, "north", 1, 2, 2, 1, GLOW_GREEN, true);
        fill(mask, "north", 4, 2, 2, 1, GLOW_GREEN, true);
        fill(mask, "north", 3, 3, 1, 3, METAL_DARK, false);
        fill(mask, "north", 2, 5, 3, 1, BLACK, false);
        pixel(mask, "north", 0, 0, GOLD, false);
        pixel(mask, "north", 6, 0, GOLD, false);
        cube(head, "brow", -4, 40, -5.6, 4, 41.5, -4.6, METAL_DARK);
        cube(head, "hoodBack", -4, 36, 5, 4, 44, 7, GREEN);
        Cube crest = cube(head, "crest", -1, 43, -4, 1, 45, 5, GOLD);
        fill(crest, "up", 0, 0, 2, 9, GOLD, false);

        Cube upperA = cube(armA, "upperA", -12, 23, -2.5, -7, 31, 2.5, GREEN);
        fill(upperA, "north", 0, 6, 5, 2, GOLD, false);
        Cube gauntletA = cube(armA, "gauntletA", -12.5, 15, -3, -6.5, 23, 3, METAL);
        fill(gauntletA, "north", 0, 0, 6, 1, GOLD, false);
        cube(armA, "handA", -11.5, 12, -2.5, -7.5, 15, 2.5, METAL_DARK);
        cube(staff, "pole", -10, 2, -0.5, -9, 50, 0.5, 0x4B3A28);
        Cube skull = cube(staff, "skullTop", -11.5, 50, -2, -7.5, 54, 2, BONE);
        fill(skull, "north", 0, 1, 1, 1, BLACK, false);
        fill(skull, "north", 3, 1, 1, 1, BLACK, false);
        fill(skull, "north", 1, 3, 2, 1, BLACK, false);
        cube(staff, "ring", -11, 47, -1.5, -8, 48.5, 1.5, GOLD);
        Cube orb = cube(staff, "orb", -10.3, 54.2, -0.8, -8.7, 55.8, 0.8, GLOW_GREEN);
        for (String face : new String[]{"north", "east", "south", "west", "up", "down"}) {
            int[] r = faceRect(orb, face);
            fill(orb, face, 0, 0, r[2] - r[0], r[3] - r[1], GLOW_GREEN, true);
        }

        Cube upperB = cube(armB, "upperB", 7, 23, -2.5, 12, 31, 2.5, GREEN);
        fill(upperB, "north", 0, 6, 5, 2, GOLD, false);
        Cube gauntletB = cube(armB, "gauntletB", 6.5, 15, -3, 12.5, 23, 3, METAL);
        fill(gauntletB, "north", 0, 0, 6, 1, GOLD, false);
        cube(armB, "handB", 7.5, 12, -2.5, 11.5, 15, 2.5, METAL_DARK);

        Cube cloakTop = cube(cloak, "cloakTop", -7.5, 16, 3.8, 7.5, 33, 5.4, GREEN);
        Cube cloakBottom = cube(cloakLow, "cloakLow", -8, 2, 4, 8, 16, 5.6, GREEN);
        for (Cube c : new Cube[]{cloakTop, cloakBottom}) {
            for (String face : new String[]{"north", "south"}) {
                int[] r = faceRect(c, face);
                for (int x = 2; x < r[2] - r[0]; x += 3) fill(c, face, x, 0, 1, r[3] - r[1], GREEN_DARK, false);
            }
        }
        fill(cloakBottom, "north", 0, cloakBottom.h - 1, cloakBottom.w, 1, GOLD, false);
        fill(cloakBottom, "south", 0, cloakBottom.h - 1, cloakBottom.w, 1, GOLD, false);

        for (int side = -1; side <= 1; side += 2) {
            Group leg = side < 0 ? legA : legB;
            String s = side < 0 ? "A" : "B";
            double x1 = side < 0 ? -5.5 : 0.5, x2 = side < 0 ? -0.5 : 5.5;
            cube(leg, "thigh" + s, x1, 7, -3, x2, 15, 3, GREEN_DARK);
            Cube greave = cube(leg, "greave" + s, x1 - .3, 1.5, -3.5, x2 + .3, 7, 3.5, METAL);
            fill(greave, "north", 0, 0, greave.w, 1, GOLD, false);
            cube(leg, "boot" + s, x1 - .5, 0, -5, x2 + .5, 3, 3.5, METAL_DARK);
        }

        // Horns, a spiked crown, chains and a skull on the belt, spines on the cloak, bone prongs round the staff's skull.
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "A" : "B";
            double o = side;
            cube(head, "hornBase" + s, o > 0 ? 3 : -5, 42, -1.2, o > 0 ? 5 : -3, 45.5, 1.2, METAL_DARK);
            cube(head, "hornMid" + s, o > 0 ? 4.4 : -6.4, 45, -1, o > 0 ? 6.4 : -4.4, 48.5, 1, METAL);
            Cube tip = cube(head, "hornTip" + s, o > 0 ? 5.8 : -7.8, 48, -.7, o > 0 ? 7.8 : -5.8, 52.5, .7, BONE);
            fill(tip, "north", 0, 0, tip.w, 1, GOLD, false);
            for (int k = 0; k < 3; k++) cube(body, "plate" + s + k, o > 0 ? 6.5 + k * 1.2 : -12.5 + k * 1.2, 34, -3.5 + k * 3.2, o > 0 ? 7.5 + k * 1.2 : -11.5 + k * 1.2, 35.8 + k * .4, -1.5 + k * 3.2, METAL_DARK);
            cube(body, "chain" + s, o > 0 ? 2.4 : -3.6, 5, -4.4, o > 0 ? 3.6 : -2.4, 15, -3.9, METAL);
        }
        for (int k = 0; k < 5; k++) cube(head, "crown" + k, -4 + k * 2, 43, -5.3, -3 + k * 2, 43.8 + (k % 2 == 0 ? 3 : 1.6), -4.6, GOLD);
        Cube beltSkull = cube(body, "beltSkull", -1.6, 12.8, -4.4, 1.6, 16, -3.5, BONE);
        fill(beltSkull, "north", 0, 1, 1, 1, BLACK, false);
        fill(beltSkull, "north", 2, 1, 1, 1, BLACK, false);
        fill(beltSkull, "north", 1, 2, 1, 1, BLACK, false);
        for (int k = 0; k < 3; k++) cube(cloak, "spine" + k, -3.5 + k * 3.5, 33, 5.2, -2 + k * 3.5, 38 + (k == 1 ? 3 : 0), 6.4, METAL_DARK);
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2;
            cube(staff, "prong" + k, -9.8 + Math.cos(a) * 2.6, 50.5, Math.sin(a) * 2.6 - .5, -9.2 + Math.cos(a) * 2.6, 56 + (k % 2), Math.sin(a) * 2.6 + .5, BONE);
        }
        for (int k = 0; k < 4; k++) {
            double l = 3.2;
            cube(cloakLow, "tatter" + k, -7.6 + k * 4.1, 0.3 + (k % 2) * 0.9, 4.1, -5.1 + k * 4.1, 2, 5.5, GREEN_DARK);
        }

        // Glowing details: runes on the chest, the back of the cloak and the gauntlets, eyes of the belt skull, horn tips.
        int rune = 0x4CFFA0;
        for (int i = 0; i < 5; i++) fill(chest, "north", 3 + i, 1 + Math.abs(i - 2), 1, 1, rune, true);
        fill(chest, "north", 2, 8, 8, 1, 0x2FBF70, true);
        fill(chest, "north", 5, 6, 2, 1, rune, true);
        for (String face : new String[]{"north", "south"}) {
            for (int x : new int[]{3, 8, 13}) fill(cloakBottom, face, x, 2, 1, cloakBottom.h - 5, 0x2FBF70, true);
            fill(cloakBottom, face, 2, 2, 12, 1, rune, true);
            fill(cloakBottom, face, 6, 5, 4, 1, rune, true);
        }
        for (Cube gauntlet : new Cube[]{gauntletA, gauntletB}) {
            fill(gauntlet, "north", 1, 3, gauntlet.w - 2, 1, rune, true);
            fill(gauntlet, "north", 2, 5, gauntlet.w - 4, 1, 0x2FBF70, true);
        }
        pixel(beltSkull, "north", 0, 1, GLOW_GREEN, true);
        pixel(beltSkull, "north", 2, 1, GLOW_GREEN, true);
        for (int k = 0; k < 2; k++) {
            Cube horn = null;
            for (Cube c : CUBES) if (c.name.equals(k == 0 ? "hornTipA" : "hornTipB")) horn = c;
            if (horn != null) fill(horn, "north", 0, horn.h - 2, horn.w, 2, 0xB8FFC8, true);
        }
        for (Cube c : CUBES) {
            if (c.name.startsWith("crown")) fill(c, "north", 0, 0, c.w, 1, 0xFFE27A, true);
        }
        // Soul shards that circle the Necromancer.
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3, r = 15 + (k % 2) * 3, h = (k % 3) * 4 - 4;
            Cube shard = cube(souls, "shard" + k, Math.cos(a) * r - 1, 28 + h, Math.sin(a) * r - 1, Math.cos(a) * r + 1, 31.5 + h, Math.sin(a) * r + 1, GLOW_GREEN);
            for (String face : new String[]{"north", "east", "south", "west", "up", "down"}) {
                int[] rect = faceRect(shard, face);
                fill(shard, face, 0, 0, rect[2] - rect[0], rect[3] - rect[1], k % 2 == 0 ? GLOW_GREEN : 0xB8FFC8, true);
            }
        }
    }

    // ----------------------------------------------------------------------------------------------- animations

    static final class Clip {
        String name, loop;
        double length;
        final List<String[]> frames = new ArrayList<>();
    }

    static final List<Clip> CLIPS = new ArrayList<>();
    static Clip clip;

    static void begin(String name, double length, String loop) {
        clip = new Clip();
        clip.name = name;
        clip.length = length;
        clip.loop = loop;
        CLIPS.add(clip);
    }

    static void key(String group, String channel, double time, double x, double y, double z) {
        clip.frames.add(new String[]{group, channel, String.valueOf(time), String.valueOf(x), String.valueOf(y), String.valueOf(z)});
    }

    static void rot(String group, double[] times, double[] x) { rot(group, times, x, null, null); }

    static void rot(String group, double[] times, double[] x, double[] y, double[] z) {
        for (int i = 0; i < times.length; i++)
            key(group, "rotation", times[i], x == null ? 0 : x[i], y == null ? 0 : y[i], z == null ? 0 : z[i]);
    }

    static void move(String group, double[] times, double[] y) {
        for (int i = 0; i < times.length; i++) key(group, "position", times[i], 0, y[i], 0);
    }

    static double[] a(double... values) { return values; }

    static void animate() {
        begin("idle", 3.0, "loop");
        double[] t = a(0, 1.5, 3);
        move("body", t, a(0, 0.5, 0));
        rot("body", t, a(0, 1.5, 0));
        rot("head", t, a(0, -3, 0), a(0, 5, 0), null);
        rot("cloak", t, a(-2, -6, -2));
        rot("cloakLow", t, a(-3, -9, -3));
        rot("armB", t, a(-3, 5, -3));
        rot("armA", t, a(0, 2, 0));
        rot("souls", t, null, a(0, 180, 360), null);
        move("souls", t, a(0, 1.2, 0));

        begin("walk", 1.0, "loop");
        t = a(0, .25, .5, .75, 1);
        rot("legA", t, a(0, 32, 0, -32, 0));
        rot("legB", t, a(0, -32, 0, 32, 0));
        rot("armB", t, a(0, 24, 0, -24, 0));
        rot("armA", t, a(0, -8, 0, 8, 0));
        move("body", t, a(0, 0.8, 0, 0.8, 0));
        rot("body", t, null, a(0, -4, 0, 4, 0), null);
        rot("cloak", t, a(-12, -22, -12, -22, -12));
        rot("cloakLow", t, a(-18, -32, -18, -32, -18));
        rot("souls", t, null, a(0, 90, 180, 270, 360), null);

        begin("cast", 1.6, "hold");
        t = a(0, .35, 1.1, 1.6);
        rot("body", t, a(0, -8, -8, 0));
        rot("armB", t, a(0, 100, 100, 0), null, a(0, 15, 15, 0));
        rot("head", t, a(0, -10, -10, 0));
        rot("armA", t, a(0, 12, 12, 0));
        rot("cloak", t, a(-4, -20, -20, -4));
        rot("cloakLow", t, a(-6, -30, -30, -6));
        rot("souls", t, null, a(0, 220, 600, 760), null);
        move("souls", t, a(0, 3, 3, 0));

        begin("summon", 2.4, "hold");
        t = a(0, .6, 1.8, 2.4);
        rot("armA", t, a(0, 150, 150, 0), null, a(0, -18, -18, 0));
        rot("armB", t, a(0, 150, 150, 0), null, a(0, 18, 18, 0));
        move("body", t, a(0, 2, 2, 0));
        rot("body", t, a(0, 10, 10, 0));
        rot("head", t, a(0, 22, 22, 0));
        rot("cloak", t, a(-4, -34, -34, -6));
        rot("cloakLow", t, a(-6, -45, -45, -8));
        rot("souls", t, null, a(0, 300, 900, 1080), null);
        move("souls", t, a(0, 5, 5, 0));

        begin("slam", 1.2, "hold");
        t = a(0, .45, .55, .7, .9, 1.2);
        rot("armA", t, a(0, 160, 160, 30, 30, 0));
        rot("armB", t, a(0, 60, 60, -15, -15, 0));
        rot("body", t, a(0, 8, 8, -22, -22, 0));
        move("body", t, a(0, 1, 1, -1.5, -1.5, 0));
        rot("head", t, a(0, 8, 8, -14, -14, 0));
        rot("cloak", t, a(-4, 10, 10, -38, -20, -4));
        rot("souls", t, null, a(0, 60, 60, 240, 300, 360), null);
        move("souls", t, a(0, 2, 2, -3, -3, 0));

        begin("death", 2.0, "hold");
        t = a(0, .5, 1.4, 2.0);
        rot("root", t, a(0, 15, 90, 90));
        move("root", t, a(0, 0, 4, 4));
        rot("armA", t, a(0, 20, 50, 50), null, a(0, -25, -50, -50));
        rot("armB", t, a(0, -20, -50, -50), null, a(0, 25, 50, 50));
        rot("cloak", t, a(0, -10, -4, -4));
        // The ritual: he rises off the floor with his arms raised while the shards spin ever faster.
        begin("ritual", 3.0, "hold");
        t = a(0, .6, 1.4, 3.0);
        move("body", t, a(0, 5, 6, 6));
        rot("body", t, a(0, -10, -12, -12));
        rot("armA", t, a(0, 170, 175, 175), null, a(0, -35, -45, -45));
        rot("armB", t, a(0, 170, 175, 175), null, a(0, 35, 45, 45));
        rot("head", t, a(0, -28, -32, -32));
        rot("cloak", t, a(-4, -30, -42, -42));
        rot("cloakLow", t, a(-6, -40, -55, -55));
        rot("legA", t, a(0, 10, 14, 14));
        rot("legB", t, a(0, -6, -10, -10));
        rot("souls", t, null, a(0, 360, 1080, 2520), null);
        move("souls", t, a(0, 4, 7, 7));

        // Stunned: bent over, arms hanging, swaying a little.
        begin("stun", 2.5, "hold");
        t = a(0, .35, 1.0, 1.7, 2.5);
        rot("body", t, a(0, 28, 24, 30, 26));
        move("body", t, a(0, -1.5, -1.2, -1.6, -1.4));
        rot("head", t, a(0, 32, 26, 34, 30), a(0, 0, -10, 8, 0), null);
        rot("armA", t, a(0, 18, 24, 14, 20), null, a(0, -6, -10, -4, -8));
        rot("armB", t, a(0, 22, 14, 26, 18), null, a(0, 6, 10, 4, 8));
        rot("cloak", t, a(-4, 8, 4, 10, 6));
        rot("legA", t, a(0, -12, -10, -14, -12));
        rot("legB", t, a(0, 12, 10, 14, 12));
        rot("souls", t, null, a(0, 40, 90, 130, 180), null);
        move("souls", t, a(0, -3, -3, -4, -3));

        // The roar of the last phase: head thrown back, arms flung wide, the shards burst outwards.
        begin("roar", 2.0, "hold");
        t = a(0, .4, .8, 1.5, 2.0);
        rot("body", t, a(0, -20, -22, -20, 0));
        move("body", t, a(0, 1, 2.5, 2, 0));
        rot("head", t, a(0, -34, -38, -34, 0));
        rot("armA", t, a(0, 40, 55, 50, 0), null, a(0, -70, -80, -75, 0));
        rot("armB", t, a(0, 40, 55, 50, 0), null, a(0, 70, 80, 75, 0));
        rot("cloak", t, a(-4, -36, -48, -40, -4));
        rot("cloakLow", t, a(-6, -50, -62, -52, -6));
        rot("souls", t, null, a(0, 400, 900, 1500, 1800), null);
        move("souls", t, a(0, 6, 9, 7, 0));    }


    // -------------------------------------------------------------------------------------------------- preview

    static double[][] identity() { double[][] m = new double[4][4]; for (int i = 0; i < 4; i++) m[i][i] = 1; return m; }

    static double[][] mul(double[][] a, double[][] b) {
        double[][] r = new double[4][4];
        for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) for (int k = 0; k < 4; k++) r[i][j] += a[i][k] * b[k][j];
        return r;
    }

    static double[][] translate(double x, double y, double z) { double[][] m = identity(); m[0][3] = x; m[1][3] = y; m[2][3] = z; return m; }

    static double[][] rotate(int axis, double degrees) {
        double r = Math.toRadians(degrees), c = Math.cos(r), s = Math.sin(r);
        double[][] m = identity();
        if (axis == 0) { m[1][1] = c; m[1][2] = -s; m[2][1] = s; m[2][2] = c; }
        else if (axis == 1) { m[0][0] = c; m[0][2] = s; m[2][0] = -s; m[2][2] = c; }
        else { m[0][0] = c; m[0][1] = -s; m[1][0] = s; m[1][1] = c; }
        return m;
    }

    static double[] sample(Clip clip, String group, String channel, double time, double[] fallback) {
        List<String[]> keys = new ArrayList<>();
        for (String[] f : clip.frames) if (f[0].equals(group) && f[1].equals(channel)) keys.add(f);
        if (keys.isEmpty()) return fallback;
        keys.sort((p, q) -> Double.compare(Double.parseDouble(p[2]), Double.parseDouble(q[2])));
        double t = clip.loop.equals("loop") ? time % clip.length : Math.min(time, clip.length);
        String[] previous = keys.get(0);
        if (t <= Double.parseDouble(previous[2])) return values(previous);
        for (int i = 1; i < keys.size(); i++) {
            String[] next = keys.get(i);
            double t0 = Double.parseDouble(previous[2]), t1 = Double.parseDouble(next[2]);
            if (t <= t1) {
                double f = (t - t0) / (t1 - t0);
                f = f * f * (3 - 2 * f);
                double[] a = values(previous), b = values(next);
                return new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
            }
            previous = next;
        }
        return values(previous);
    }

    static double[] values(String[] f) { return new double[]{Double.parseDouble(f[3]), Double.parseDouble(f[4]), Double.parseDouble(f[5])}; }

    static final class Quad { double[][] p = new double[4][]; double depth; Color color; }

    static void collect(Group group, double[][] parent, Clip clip, double time, List<double[][]> out, List<Object> owners, Map<Cube, double[][]> matrices) {
        double[] rotation = sample(clip, group.name, "rotation", time, new double[3]);
        double[] position = sample(clip, group.name, "position", time, new double[3]);
        double[][] m = mul(parent, translate(group.origin[0] + position[0], group.origin[1] + position[1], group.origin[2] + position[2]));
        m = mul(m, rotate(2, rotation[2]));
        m = mul(m, rotate(1, rotation[1]));
        m = mul(m, rotate(0, rotation[0]));
        m = mul(m, translate(-group.origin[0], -group.origin[1], -group.origin[2]));
        for (Object child : group.children) {
            if (child instanceof Cube) matrices.put((Cube) child, m);
            else collect((Group) child, m, clip, time, out, owners, matrices);
        }
    }

    static double[] apply(double[][] m, double x, double y, double z) {
        return new double[]{m[0][0] * x + m[0][1] * y + m[0][2] * z + m[0][3], m[1][0] * x + m[1][1] * y + m[1][2] * z + m[1][3],
                m[2][0] * x + m[2][1] * y + m[2][2] * z + m[2][3]};
    }

    static Color average(Cube c, String face) {
        int[] r = faceRect(c, face);
        long red = 0, green = 0, blue = 0;
        int n = 0;
        for (int x = r[0]; x < r[2]; x++) for (int y = r[1]; y < r[3]; y++) {
            int argb = COLOR.getRGB(x, y);
            red += (argb >> 16) & 255; green += (argb >> 8) & 255; blue += argb & 255; n++;
        }
        return n == 0 ? Color.MAGENTA : new Color((int) (red / n), (int) (green / n), (int) (blue / n));
    }

    /** Orthographic software preview: view 0 is from the front, view 1 from the side. */
    static void draw(java.awt.Graphics2D g, Clip clip, double time, int view, int ox, int oy, double zoom) {
        Map<Cube, double[][]> matrices = new LinkedHashMap<>();
        collect(root, identity(), clip, time, null, null, matrices);
        List<Quad> quads = new ArrayList<>();
        String[] faces = {"north", "east", "south", "west", "up", "down"};
        for (Map.Entry<Cube, double[][]> e : matrices.entrySet()) {
            Cube c = e.getKey();
            double[] f = c.from, t = c.to;
            double[][][] corners = {
                    {{t[0], t[1], f[2]}, {f[0], t[1], f[2]}, {f[0], f[1], f[2]}, {t[0], f[1], f[2]}},
                    {{t[0], t[1], t[2]}, {t[0], t[1], f[2]}, {t[0], f[1], f[2]}, {t[0], f[1], t[2]}},
                    {{f[0], t[1], t[2]}, {t[0], t[1], t[2]}, {t[0], f[1], t[2]}, {f[0], f[1], t[2]}},
                    {{f[0], t[1], f[2]}, {f[0], t[1], t[2]}, {f[0], f[1], t[2]}, {f[0], f[1], f[2]}},
                    {{f[0], t[1], f[2]}, {t[0], t[1], f[2]}, {t[0], t[1], t[2]}, {f[0], t[1], t[2]}},
                    {{f[0], f[1], t[2]}, {t[0], f[1], t[2]}, {t[0], f[1], f[2]}, {f[0], f[1], f[2]}}};
            double[][] normals = {{0, 0, -1}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
            for (int i = 0; i < 6; i++) {
                Quad q = new Quad();
                double depth = 0;
                for (int k = 0; k < 4; k++) {
                    q.p[k] = apply(e.getValue(), corners[i][k][0], corners[i][k][1], corners[i][k][2]);
                    depth += view == 0 ? q.p[k][2] : q.p[k][0];
                }
                double[] n = apply(e.getValue(), normals[i][0], normals[i][1], normals[i][2]);
                double[] zero = apply(e.getValue(), 0, 0, 0);
                double nx = n[0] - zero[0], ny = n[1] - zero[1], nz = n[2] - zero[2];
                double facing = view == 0 ? -nz : nx;
                if (facing <= 0) continue;
                q.depth = depth / 4;
                double shade = .55 + .45 * Math.max(0, facing) * (.7 + .3 * ny);
                Color base = average(c, faces[i]);
                q.color = new Color(Math.min(255, (int) (base.getRed() * shade)), Math.min(255, (int) (base.getGreen() * shade)), Math.min(255, (int) (base.getBlue() * shade)));
                quads.add(q);
            }
        }
        quads.sort((a, b) -> Double.compare(view == 0 ? b.depth : a.depth, view == 0 ? a.depth : b.depth));
        for (Quad q : quads) {
            int[] xs = new int[4], ys = new int[4];
            for (int k = 0; k < 4; k++) {
                xs[k] = (int) Math.round(ox + (view == 0 ? -q.p[k][0] : -q.p[k][2]) * zoom);
                ys[k] = (int) Math.round(oy - q.p[k][1] * zoom);
            }
            g.setColor(q.color);
            g.fillPolygon(xs, ys, 4);
            g.setColor(new Color(0, 0, 0, 70));
            g.drawPolygon(xs, ys, 4);
        }
    }

    static void preview() throws Exception {
        String[] names = {"idle", "walk", "cast", "summon", "slam", "death", "ritual", "stun", "roar"};
        double[] times = {.75, .25, .8, 1.2, .5, 2.0, 1.6, 1.0, .9};
        double zoom = 3.2;
        int cell = 210;
        BufferedImage sheet = new BufferedImage(cell * 9, cell * 2, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0x2A2A32));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int i = 0; i < names.length; i++) {
            Clip found = null;
            for (Clip c : CLIPS) if (c.name.equals(names[i])) found = c;
            for (int view = 0; view < 2; view++) {
                draw(g, found, times[i], view, i * cell + cell / 2, view * cell + cell - 28, zoom);
                g.setColor(Color.WHITE);
                g.drawString(names[i] + (view == 0 ? " front" : " side"), i * cell + 6, view * cell + 14);
            }
        }
        g.dispose();
        File out = new File("build/art/necromancer_preview.png");
        out.getParentFile().mkdirs();
        ImageIO.write(sheet, "png", out);
    }
    // -------------------------------------------------------------------------------------------------- output

    static String num(double v) {
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.ROOT, "%s", v);
    }

    static String arr(double[] v) { return "[" + num(v[0]) + ", " + num(v[1]) + ", " + num(v[2]) + "]"; }

    static String groupJson(Group g, String pad) {
        StringBuilder sb = new StringBuilder();
        sb.append(pad).append("{\n");
        sb.append(pad).append("  \"name\": \"").append(g.name).append("\",\n");
        sb.append(pad).append("  \"origin\": ").append(arr(g.origin)).append(",\n");
        sb.append(pad).append("  \"color\": 0,\n");
        sb.append(pad).append("  \"uuid\": \"").append(g.uuid).append("\",\n");
        sb.append(pad).append("  \"export\": true,\n");
        sb.append(pad).append("  \"isOpen\": true,\n");
        sb.append(pad).append("  \"visibility\": true,\n");
        sb.append(pad).append("  \"children\": [");
        boolean first = true;
        for (Object child : g.children) {
            sb.append(first ? "\n" : ",\n");
            first = false;
            if (child instanceof Cube) sb.append(pad).append("    \"").append(((Cube) child).uuid).append("\"");
            else sb.append(groupJson((Group) child, pad + "    "));
        }
        sb.append("\n").append(pad).append("  ]\n").append(pad).append("}");
        return sb.toString();
    }

    static String cubeJson(Cube c) {
        StringBuilder sb = new StringBuilder();
        sb.append("    {\n      \"name\": \"").append(c.name).append("\",\n");
        sb.append("      \"box_uv\": false,\n      \"rescale\": false,\n      \"locked\": false,\n");
        sb.append("      \"from\": ").append(arr(c.from)).append(",\n      \"to\": ").append(arr(c.to)).append(",\n");
        sb.append("      \"autouv\": 0,\n      \"color\": 0,\n");
        sb.append("      \"origin\": ").append(arr(new double[]{(c.from[0] + c.to[0]) / 2, (c.from[1] + c.to[1]) / 2, (c.from[2] + c.to[2]) / 2})).append(",\n");
        sb.append("      \"faces\": {\n");
        String[] faces = {"north", "east", "south", "west", "up", "down"};
        for (int i = 0; i < faces.length; i++) {
            int[] r = faceRect(c, faces[i]);
            sb.append("        \"").append(faces[i]).append("\": {\"uv\": [").append(r[0]).append(", ").append(r[1]).append(", ")
                    .append(r[2]).append(", ").append(r[3]).append("], \"texture\": 0}").append(i < 5 ? ",\n" : "\n");
        }
        sb.append("      },\n      \"type\": \"cube\",\n      \"uuid\": \"").append(c.uuid).append("\"\n    }");
        return sb.toString();
    }

    static String png(BufferedImage image) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    static String animationsJson() {
        StringBuilder sb = new StringBuilder("[");
        for (int c = 0; c < CLIPS.size(); c++) {
            Clip clip = CLIPS.get(c);
            sb.append(c == 0 ? "\n" : ",\n");
            sb.append("    {\n      \"uuid\": \"").append(id("anim/" + clip.name)).append("\",\n");
            sb.append("      \"name\": \"").append(clip.name).append("\",\n");
            sb.append("      \"loop\": \"").append(clip.loop).append("\",\n");
            sb.append("      \"override\": false,\n      \"length\": ").append(num(clip.length)).append(",\n");
            sb.append("      \"snapping\": 20,\n      \"selected\": false,\n      \"anim_time_update\": \"\",\n");
            sb.append("      \"blend_weight\": \"\",\n      \"start_delay\": \"\",\n      \"loop_delay\": \"\",\n      \"animators\": {");
            Map<String, List<String[]>> byGroup = new LinkedHashMap<>();
            for (String[] f : clip.frames) byGroup.computeIfAbsent(f[0], k -> new ArrayList<>()).add(f);
            boolean firstGroup = true;
            for (Map.Entry<String, List<String[]>> e : byGroup.entrySet()) {
                sb.append(firstGroup ? "\n" : ",\n");
                firstGroup = false;
                sb.append("        \"").append(GROUPS.get(e.getKey()).uuid).append("\": {\n          \"name\": \"").append(e.getKey())
                        .append("\",\n          \"type\": \"bone\",\n          \"keyframes\": [");
                boolean firstKey = true;
                for (String[] f : e.getValue()) {
                    sb.append(firstKey ? "\n" : ",\n");
                    firstKey = false;
                    sb.append("            {\"channel\": \"").append(f[1]).append("\", \"data_points\": [{\"x\": \"").append(f[3])
                            .append("\", \"y\": \"").append(f[4]).append("\", \"z\": \"").append(f[5]).append("\"}], \"uuid\": \"")
                            .append(id("key/" + clip.name + "/" + f[0] + "/" + f[1] + "/" + f[2])).append("\", \"time\": ").append(f[2])
                            .append(", \"color\": -1, \"interpolation\": \"linear\"}");
                }
                sb.append("\n          ]\n        }");
            }
            sb.append("\n      }\n    }");
        }
        return sb.append("\n  ]").toString();
    }

    public static void main(String[] args) throws Exception {
        build();
        animate();
        StringBuilder json = new StringBuilder();
        json.append("{\n  \"meta\": {\"format_version\": \"4.5\", \"model_format\": \"free\", \"box_uv\": false},\n");
        json.append("  \"name\": \"necromancer\",\n  \"model_identifier\": \"\",\n  \"visible_box\": [2, 4, 0],\n");
        json.append("  \"variable_placeholders\": \"\",\n  \"resolution\": {\"width\": ").append(TEX).append(", \"height\": ").append(TEX).append("},\n");
        json.append("  \"elements\": [\n");
        for (int i = 0; i < CUBES.size(); i++) json.append(cubeJson(CUBES.get(i))).append(i + 1 < CUBES.size() ? ",\n" : "\n");
        json.append("  ],\n  \"outliner\": [\n").append(groupJson(root, "    ")).append("\n  ],\n");
        json.append("  \"textures\": [\n    {\n      \"path\": \"\", \"name\": \"necromancer.png\", \"folder\": \"\", \"namespace\": \"\",\n");
        json.append("      \"id\": \"0\", \"particle\": false, \"render_mode\": \"default\", \"frame_time\": 1, \"frame_order_type\": \"loop\",\n");
        json.append("      \"frame_order\": \"\", \"frame_interpolate\": false, \"visible\": true, \"mode\": \"bitmap\", \"saved\": true,\n");
        json.append("      \"uuid\": \"").append(id("texture")).append("\",\n      \"source\": \"data:image/png;base64,").append(png(COLOR)).append("\"\n    }\n  ],\n");
        json.append("  \"animations\": ").append(animationsJson()).append("\n}\n");
        File model = new File("models/blockbench/necromancer.bbmodel");
        Files.write(model.toPath(), json.toString().getBytes(StandardCharsets.UTF_8));
        File textures = new File("src/main/resources/assets/necrocraft/textures/entity");
        textures.mkdirs();
        ImageIO.write(COLOR, "png", new File(textures, "necromancer.png"));
        ImageIO.write(GLOW, "png", new File(textures, "necromancer_glow.png"));
        preview();
        System.out.println("Wrote " + model.getPath() + " (" + CUBES.size() + " cubes, " + CLIPS.size() + " animations)");
    }
}
