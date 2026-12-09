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
 * WARNING (2026-12-09): the model was then edited by hand in Blockbench (fx_beam, fx_charge, fx_sigil, fx_wave, fx_spikes
 * effect groups and their keyframes). Running this generator again overwrites that work; use it only for a fresh start.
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

    static void glowCube(Cube c, int rgb) {
        for (String face : new String[]{"north", "east", "south", "west", "up", "down"}) {
            int[] r = faceRect(c, face);
            fill(c, face, 0, 0, r[2] - r[0], r[3] - r[1], rgb, true);
        }
    }

    static void build() {
        root = group("root", 0, 0, 0);
        Group body = group("body", 0, 17, 0);
        Group head = group("head", 0, 34, 0);
        Group armA = group("armA", -10, 33, 0);
        Group armB = group("armB", 10, 33, 0);
        Group staff = group("staff", -11, 14, -1);   // the greatsword (keeps the old group name)
        Group cloak = group("cloak", 0, 35, 4.5);
        Group cloakLow = group("cloakLow", 0, 17, 5);
        Group legA = group("legA", -3.5, 16, 0);
        Group legB = group("legB", 3.5, 16, 0);
        Group souls = group("souls", 0, 28, 0);
        root.children.add(body);
        root.children.add(legA);
        root.children.add(legB);
        root.children.add(souls);
        body.children.add(head);
        body.children.add(armA);
        body.children.add(armB);
        body.children.add(cloak);
        armA.children.add(staff);
        cloak.children.add(cloakLow);

        // --- Torso: black plate over a bare, glowing ribcage.
        Cube chest = cube(body, "chest", -6.5, 22, -4, 6.5, 34, 4, METAL_DARK);
        fill(chest, "north", 1, 1, 11, 1, GOLD, false);
        fill(chest, "north", 5, 3, 3, 6, BLACK, false);
        fill(chest, "north", 1, 10, 11, 1, GOLD, false);
        for (int k = 0; k < 3; k++) {
            fill(chest, "north", 2, 3 + k * 2, 3, 1, BONE, false);
            fill(chest, "north", 8, 3 + k * 2, 3, 1, BONE, false);
        }
        Cube core = cube(body, "soulCore", -2, 25.5, -4.6, 2, 30.5, -3.8, GLOW_GREEN);
        glowCube(core, GLOW_GREEN);
        Cube cuirassA = cube(body, "ribPlateA", -7, 21, -4.5, -2.5, 23.5, 4.5, METAL);
        Cube cuirassB = cube(body, "ribPlateB", 2.5, 21, -4.5, 7, 23.5, 4.5, METAL);
        fill(cuirassA, "north", 0, 0, cuirassA.w, 1, GOLD, false);
        fill(cuirassB, "north", 0, 0, cuirassB.w, 1, GOLD, false);
        Cube waist = cube(body, "waist", -4.5, 17, -3, 4.5, 22, 3, BLACK);
        for (int k = 0; k < 3; k++) fill(waist, "north", 1 + k * 3, 1, 1, 4, GLOW_GREEN, true);
        Cube belt = cube(body, "belt", -6, 15.5, -3.8, 6, 17.5, 3.8, METAL);
        fill(belt, "north", 5, 0, 2, 2, GOLD, false);
        // Fauld: hanging plate skirt.
        for (int k = 0; k < 5; k++) {
            Cube plate = cube(body, "fauld" + k, -6 + k * 2.4 - (k == 2 ? 0 : 0), 8, -4.5, -3.8 + k * 2.4, 15.5, -3.7, k % 2 == 0 ? METAL_DARK : METAL);
            fill(plate, "north", 0, plate.h - 1, plate.w, 1, GOLD, false);
        }
        cube(body, "gorget", -5, 34, -4, 5, 37, 4, METAL_DARK);

        // --- Huge spiked pauldrons.
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "A" : "B";
            double sx = side;
            Cube pauld = cube(body, "pauldron" + s, sx > 0 ? 6.5 : -14.5, 31, -5.5, sx > 0 ? 14.5 : -6.5, 36, 5.5, METAL_DARK);
            fill(pauld, "up", 0, 0, pauld.w, 1, GOLD, false);
            cube(body, "pauldronTop" + s, sx > 0 ? 8 : -13, 36, -4, sx > 0 ? 13 : -8, 38, 4, METAL);
            for (int k = 0; k < 3; k++)
                cube(body, "shoulderSpike" + s + k, (sx > 0 ? 8.5 : -12.5) + k * 1.6 * sx - (sx < 0 ? 0 : 0), 38, -3 + k * 3, (sx > 0 ? 9.7 : -11.3) + k * 1.6 * sx, 42 + (k == 1 ? 3 : 0), -1.8 + k * 3, BONE);
            Cube skullPad = cube(body, "shoulderSkull" + s, sx > 0 ? 12 : -15.4, 31.5, -2, sx > 0 ? 15.4 : -12, 35, 2, BONE);
        }

        // --- Head: a bone skull under an iron crown.
        Cube skull = cube(head, "skull", -3.5, 37, -3.8, 3.5, 44.5, 3.8, BONE);
        fill(skull, "north", 1, 3, 2, 2, BLACK, false);
        fill(skull, "north", 4, 3, 2, 2, BLACK, false);
        fill(skull, "north", 1, 3, 2, 2, GLOW_GREEN, true);
        fill(skull, "north", 4, 3, 2, 2, GLOW_GREEN, true);
        fill(skull, "north", 3, 5, 1, 1, BLACK, false);
        Cube jaw = cube(head, "jaw", -2.8, 35.5, -3.4, 2.8, 37, 3, BONE);
        for (int k = 0; k < 5; k++) if (k % 2 == 0) fill(jaw, "north", k + 0, 0, 1, 1, BLACK, false);
        cube(head, "helmBack", -4, 37, 3.6, 4, 45, 5.2, METAL_DARK);
        cube(head, "helmSideA", -4.6, 38, -3.2, -3.6, 45, 4, METAL_DARK);
        cube(head, "helmSideB", 3.6, 38, -3.2, 4.6, 45, 4, METAL_DARK);
        Cube band = cube(head, "crownBand", -4.6, 44.5, -4.4, 4.6, 46.5, 4.4, GOLD);
        for (int k = 0; k < 7; k++) {
            double h = k % 2 == 0 ? 6 : 3.5;
            cube(head, "crownSpike" + k, -4.2 + k * 1.4, 46.5, -4.0, -3.2 + k * 1.4, 46.5 + h, -3.0, k % 2 == 0 ? METAL : GOLD);
        }
        for (int k = 0; k < 4; k++) {
            double h = k % 2 == 0 ? 6 : 3.5;
            cube(head, "crownSide" + k, -4.2 + (k % 2) * 7.4, 46.5, -2.5 + (k / 2) * 5, -3.2 + (k % 2) * 7.4, 46.5 + h, -1.5 + (k / 2) * 5, GOLD);
        }
        Cube gem = cube(head, "crownGem", -.8, 44.8, -4.9, .8, 46.2, -4.4, GLOW_GREEN);
        glowCube(gem, GLOW_GREEN);
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "A" : "B";
            double o = side;
            cube(head, "hornBase" + s, o > 0 ? 4.4 : -6.6, 42, -1.2, o > 0 ? 6.6 : -4.4, 45, 1.2, METAL_DARK);
            cube(head, "hornMid" + s, o > 0 ? 6 : -8.2, 44.6, -1, o > 0 ? 8.2 : -6, 48, 1, METAL);
            Cube tip = cube(head, "hornTip" + s, o > 0 ? 7.6 : -9.6, 47.6, -.7, o > 0 ? 9.6 : -7.6, 52, .7, BONE);
            fill(tip, "north", 0, 0, tip.w, 2, 0xB8FFC8, true);
        }

        // --- Arms: sword arm (A) and casting arm (B), plate over bone.
        Cube upperA = cube(armA, "upperA", -13, 24, -3, -8, 33, 3, METAL);
        fill(upperA, "north", 0, 0, 5, 1, GOLD, false);
        Cube lowerA = cube(armA, "gauntletA", -13.5, 15, -3.5, -7.5, 24, 3.5, METAL_DARK);
        fill(lowerA, "north", 0, 0, 6, 1, GOLD, false);
        fill(lowerA, "north", 2, 3, 2, 3, GLOW_GREEN, true);
        cube(armA, "handA", -12.5, 12, -3, -8.5, 15, 3, BONE);
        Cube upperB = cube(armB, "upperB", 8, 24, -3, 13, 33, 3, METAL);
        fill(upperB, "north", 0, 0, 5, 1, GOLD, false);
        Cube lowerB = cube(armB, "gauntletB", 7.5, 15, -3.5, 13.5, 24, 3.5, METAL_DARK);
        fill(lowerB, "north", 0, 0, 6, 1, GOLD, false);
        fill(lowerB, "north", 2, 3, 2, 3, GLOW_GREEN, true);
        cube(armB, "handB", 8.5, 12, -3, 12.5, 15, 3, BONE);
        for (int k = 0; k < 3; k++) cube(armB, "fingerB" + k, 8.6 + k * 1.4, 9.4, -1.6, 9.4 + k * 1.4, 12, -.6 + 0, BONE);

        // --- Greatsword in the left hand: hilt in the hand, blade down along the floor line, glowing runes.
        cube(staff, "grip", -11, 11, -.8, -9.6, 20, .8, 0x3A2A1C);
        cube(staff, "pommel", -11.4, 9.8, -1.2, -9.2, 11.2, 1.2, GOLD);
        Cube guard = cube(staff, "guard", -14.5, 20, -1.5, -6, 22, 1.5, GOLD);
        cube(staff, "guardSkull", -11.6, 22, -2, -8.9, 24.5, 2, BONE);
        Cube blade = cube(staff, "blade", -11.6, 24.5, -1, -8.9, 48, 1, METAL);
        fill(blade, "north", 1, 2, 1, blade.h - 6, GLOW_GREEN, true);
        for (int k = 0; k < 4; k++) fill(blade, "north", 0, 6 + k * 6, 3, 1, 0x2FBF70, true);
        cube(staff, "bladeTip", -11.1, 48, -.8, -9.4, 51, .8, METAL);

        // --- Tattered cape, in broken strips.
        Cube cloakTop = cube(cloak, "cloakTop", -8, 17, 4, 8, 35, 5.4, GREEN_DARK);
        Cube cloakBottom = cube(cloakLow, "cloakLow", -8.5, 4, 4.2, 8.5, 17, 5.6, GREEN);
        for (Cube c : new Cube[]{cloakTop, cloakBottom})
            for (String face : new String[]{"north", "south"}) {
                int[] r = faceRect(c, face);
                for (int x = 2; x < r[2] - r[0]; x += 3) fill(c, face, x, 0, 1, r[3] - r[1], GREEN_DARK, false);
            }
        for (int k = 0; k < 5; k++)
            cube(cloakLow, "tatter" + k, -8.2 + k * 3.4, 0.5 + (k % 3) * 1.1, 4.4, -5.6 + k * 3.4, 4.2, 5.3, GREEN_DARK);
        for (int k = 0; k < 3; k++)
            cube(cloak, "spine" + k, -4 + k * 4, 35, 5.2, -2.4 + k * 4, 39 + (k == 1 ? 3 : 0), 6.2, METAL_DARK);
        for (String face : new String[]{"north", "south"}) {
            for (int x : new int[]{3, 8, 13}) fill(cloakBottom, face, x, 2, 1, cloakBottom.h - 5, 0x2FBF70, true);
            fill(cloakBottom, face, 2, 2, 13, 1, 0x4CFFA0, true);
        }

        // --- Legs: plate greaves with spiked knees.
        for (int side = -1; side <= 1; side += 2) {
            Group leg = side < 0 ? legA : legB;
            String s = side < 0 ? "A" : "B";
            double x1 = side < 0 ? -6 : 1, x2 = side < 0 ? -1 : 6;
            cube(leg, "thigh" + s, x1, 8, -3.2, x2, 16, 3.2, METAL_DARK);
            cube(leg, "knee" + s, x1 + .5, 7, -4.4, x2 - .5, 10, -3, GOLD);
            cube(leg, "kneeSpike" + s, x1 + 1.7, 7.8, -6.6, x2 - 1.7, 9.2, -4.4, BONE);
            Cube greave = cube(leg, "greave" + s, x1 - .3, 2, -3.6, x2 + .3, 7, 3.6, METAL);
            fill(greave, "north", 0, 0, greave.w, 1, GOLD, false);
            cube(leg, "boot" + s, x1 - .5, 0, -5.5, x2 + .5, 3, 3.6, BLACK);
        }

        // --- Soul shards circling him.
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3, r = 15 + (k % 2) * 3, h = (k % 3) * 4 - 4;
            Cube shard = cube(souls, "shard" + k, Math.cos(a) * r - 1, 28 + h, Math.sin(a) * r - 1, Math.cos(a) * r + 1, 31.5 + h, Math.sin(a) * r + 1, GLOW_GREEN);
            glowCube(shard, k % 2 == 0 ? GLOW_GREEN : 0xB8FFC8);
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
        // idle: a heavy, regal stance. Slow breathing, the sword hangs from the hand, the cape drifts, shards orbit.
        begin("idle", 4.0, "loop");
        double[] t = a(0, 2, 4);
        move("body", t, a(0, 0.4, 0));
        rot("body", t, a(0, 1.5, 0), a(-2, 2, -2), null);
        rot("head", t, a(2, -2, 2), a(6, -6, 6), null);
        rot("armA", t, a(4, 7, 4), null, a(0, -2, 0));
        rot("armB", t, a(-4, 3, -4), null, a(4, 7, 4));
        rot("cloak", t, a(-2, -5, -2));
        rot("cloakLow", t, a(-3, -9, -3));
        rot("souls", t, null, a(0, 180, 360), null);
        move("souls", t, a(0, 1.5, 0));

        // walk: slow, heavy stride with a sway of the shoulders; the sword stays low.
        begin("walk", 1.2, "loop");
        t = a(0, .3, .6, .9, 1.2);
        rot("legA", t, a(0, 26, 0, -26, 0));
        rot("legB", t, a(0, -26, 0, 26, 0));
        rot("armB", t, a(0, 16, 0, -16, 0));
        rot("armA", t, a(6, -4, 6, 10, 6));
        move("body", t, a(0, 0.9, 0, 0.9, 0));
        rot("body", t, a(3, 3, 3, 3, 3), a(0, -5, 0, 5, 0), a(0, 2, 0, -2, 0));
        rot("head", t, null, a(0, 4, 0, -4, 0), null);
        rot("cloak", t, a(-10, -18, -10, -18, -10));
        rot("cloakLow", t, a(-14, -26, -14, -26, -14));
        rot("souls", t, null, a(0, 90, 180, 270, 360), null);

        // cast: free hand thrusts forward and snaps open, the head drops to watch the target.
        begin("cast", 1.6, "hold");
        t = a(0, .3, .5, 1.1, 1.6);
        rot("body", t, a(0, 6, -6, -6, 0), a(0, 12, -6, -6, 0), null);
        rot("armB", t, a(0, 40, 105, 105, 0), a(0, -10, -4, -4, 0), a(0, 8, 14, 14, 0));
        rot("armA", t, a(0, -10, 15, 15, 0));
        rot("head", t, a(0, 14, 10, 10, 0));
        rot("cloak", t, a(-4, 4, -22, -22, -4));
        rot("cloakLow", t, a(-6, 6, -32, -32, -6));
        rot("souls", t, null, a(0, 100, 300, 700, 760), null);
        move("souls", t, a(0, 1, 4, 4, 0));

        // summon: the sword is raised, driven into the ground, then both hands open to the sky and the dead rise (at 1.4 s).
        begin("summon", 2.4, "hold");
        t = a(0, .4, .8, 1.4, 1.8, 2.4);
        rot("armA", t, a(4, 170, 35, 35, 35, 4));
        rot("staff", t, a(0, 0, -215, -215, -215, 0));
        rot("armB", t, a(0, 20, 20, 160, 160, 0), null, a(0, 6, 6, 24, 24, 0));
        move("body", t, a(0, 0, -2.5, 1.2, 1.5, 0));
        rot("body", t, a(0, -10, 24, -8, -6, 0));
        rot("head", t, a(0, -12, 18, -26, -22, 0));
        rot("cloak", t, a(-4, 8, 10, -34, -30, -6));
        rot("cloakLow", t, a(-6, 10, 12, -46, -42, -8));
        rot("souls", t, null, a(0, 40, 240, 960, 1080, 1080), null);
        move("souls", t, a(0, 0, -2, 6, 6, 0));

        // slam: the sword goes up over the shoulder, then comes down into the floor at 0.7 s.
        begin("slam", 1.2, "hold");
        t = a(0, .25, .55, .7, .9, 1.2);
        rot("armA", t, a(4, 100, 175, 62, 62, 4), null, a(0, -10, -16, 0, 0, 0));
        rot("staff", t, a(0, -20, 0, -215, -215, 0));
        rot("armB", t, a(0, 30, 70, 50, 50, 0), null, a(0, -20, -30, -25, -25, 0));
        rot("body", t, a(0, -10, -18, 28, 28, 0));
        move("body", t, a(0, 0, 1.5, -2.5, -2.5, 0));
        rot("head", t, a(0, -8, -14, 18, 18, 0));
        rot("legA", t, a(0, -6, -10, 14, 14, 0));
        rot("legB", t, a(0, 8, 12, -10, -10, 0));
        rot("cloak", t, a(-4, 8, 20, -42, -26, -4));
        rot("souls", t, null, a(0, 40, 80, 240, 300, 360), null);
        move("souls", t, a(0, 1, 2, -3, -3, 0));

        // cleave: a lunging cut across the body (hit at 0.7 s) and a backhand back again (hit at 1.15 s).
        begin("cleave", 1.4, "hold");
        t = a(0, .25, .5, .7, .85, 1.0, 1.15, 1.4);
        rot("body", t, a(0, 6, 4, 14, 14, 8, 10, 0), a(0, 18, 60, -58, -62, -30, 55, 0), null);
        move("body", t, a(0, -1.5, -1, -.5, -.5, -1, -.5, 0));
        rot("armA", t, a(4, 40, 88, 90, 80, 85, 90, 4), null, a(0, -10, -8, 0, 0, -8, 0, 0));
        rot("staff", t, a(0, -60, -175, -175, -165, -175, -175, 0));
        rot("armB", t, a(0, -20, -30, 40, 50, 20, -10, 0), null, a(0, 15, 30, 10, 10, 20, 30, 0));
        rot("head", t, null, a(0, 10, 40, -35, -38, -15, 35, 0), null);
        rot("legA", t, a(0, -10, -22, 20, 20, 0, -12, 0));
        rot("legB", t, a(0, 8, 14, -16, -16, 0, 10, 0));
        rot("cloak", t, a(-4, 4, 18, -30, -26, -10, 14, -4));
        rot("cloakLow", t, a(-6, 6, 24, -40, -34, -14, 18, -6));
        rot("souls", t, null, a(0, 60, 150, 300, 360, 420, 520, 540), null);

        // beam: the free hand points and follows (0 - 0.7 s), locks, and fires at 1.1 s with a recoil.
        begin("beam", 1.8, "hold");
        t = a(0, .3, .7, 1.1, 1.4, 1.8);
        rot("armB", t, a(0, 70, 95, 100, 70, 0), null, a(0, 10, 12, 14, 10, 0));
        rot("armA", t, a(4, 4, 12, 18, 10, 4));
        rot("staff", t, a(0, 0, -20, -30, -10, 0));
        rot("body", t, a(0, -4, -8, -14, -6, 0), a(0, 10, 14, 6, 0, 0), null);
        move("body", t, a(0, -1, -1.5, 0, 0, 0));
        rot("head", t, a(0, 10, 14, 10, 6, 0));
        rot("legA", t, a(0, -8, -10, -10, -4, 0));
        rot("legB", t, a(0, 10, 12, 12, 4, 0));
        rot("cloak", t, a(-4, -10, -24, -34, -14, -4));
        rot("cloakLow", t, a(-6, -14, -34, -46, -20, -6));
        rot("souls", t, null, a(0, 200, 600, 1000, 1200, 1300), null);
        move("souls", t, a(0, 2, 5, 6, 3, 0));

        // blink: he sinks into shadow (hidden 0.22 - 0.46 s) and steps out with the sword already raised.
        begin("blink", .6, "hold");
        t = a(0, .15, .25, .45, .6);
        rot("body", t, a(0, 22, 30, 10, 0), a(0, 0, 0, 35, 40), null);
        move("body", t, a(0, -2, -3, 0, 0));
        rot("armA", t, a(4, 40, 60, 70, 70));
        rot("staff", t, a(0, -40, -80, -130, -130));
        rot("armB", t, a(0, -20, -30, -10, -10));
        rot("cloak", t, a(-4, 10, 20, -30, -18));
        rot("head", t, a(0, 16, 22, 0, 0));

        // spin: he winds up, then whirls twice round with the blade out flat (hits at 0.8, 1.1 and 1.4 s).
        begin("spin", 2.0, "hold");
        t = a(0, .3, .55, .8, 1.1, 1.4, 1.7, 2.0);
        rot("body", t, a(0, 8, 8, 8, 8, 8, 6, 0), a(0, -35, -60, 120, 390, 660, 700, 720), null);
        move("body", t, a(0, -2, -2.5, -2.5, -2.5, -2.5, -1, 0));
        rot("armA", t, a(4, 60, 88, 88, 88, 88, 60, 4));
        rot("staff", t, a(0, -90, -175, -175, -175, -175, -90, 0));
        rot("armB", t, a(0, 40, 80, 80, 80, 80, 40, 0), null, a(0, 40, 70, 70, 70, 70, 40, 0));
        rot("head", t, a(0, 6, 8, 8, 8, 8, 4, 0));
        rot("legA", t, a(0, -10, -16, -16, -16, -16, -8, 0));
        rot("legB", t, a(0, 10, 16, 16, 16, 16, 8, 0));
        rot("cloak", t, a(-4, 0, -30, -50, -55, -55, -20, -4));
        rot("cloakLow", t, a(-6, 0, -40, -70, -75, -75, -30, -6));
        rot("souls", t, null, a(0, 100, 300, 900, 1500, 2100, 2400, 2520), null);

        // death: the armour buckles at the knees, the king kneels on the sword, then topples.
        begin("death", 2.0, "hold");
        t = a(0, .6, 1.2, 2.0);
        rot("legA", t, a(0, -70, -70, -70));
        rot("legB", t, a(0, -80, -80, -80));
        move("body", t, a(0, -7, -7, -7));
        rot("body", t, a(0, 18, 24, 24));
        rot("head", t, a(0, 30, 40, 40));
        rot("armA", t, a(0, 30, 60, 60), null, a(0, -10, -30, -30));
        rot("armB", t, a(0, 20, 40, 40), null, a(0, 14, 40, 40));
        rot("cloak", t, a(0, -14, -6, -6));
        rot("root", t, a(0, 0, 90, 90));
        move("root", t, a(0, 0, 3, 3));

        // ritual: he floats up with arms spread out sideways like a cross while the shards whirl faster and faster.
        begin("ritual", 3.0, "hold");
        t = a(0, .7, 1.5, 3.0);
        move("body", t, a(0, 6, 8, 8));
        rot("body", t, a(0, -6, -8, -8), a(0, 0, 90, 360), null);
        rot("armA", t, a(0, 10, 15, 15), null, a(0, -85, -90, -90));
        rot("armB", t, a(0, 10, 15, 15), null, a(0, 85, 90, 90));
        rot("head", t, a(0, -24, -34, -34));
        rot("legA", t, a(0, 6, 10, 10));
        rot("legB", t, a(0, -4, -6, -6));
        rot("cloak", t, a(-4, -26, -40, -40));
        rot("cloakLow", t, a(-6, -36, -52, -52));
        rot("souls", t, null, a(0, 360, 1080, 2520), null);
        move("souls", t, a(0, 4, 8, 8));

        // stun: down on one knee, head hung, sword dragging.
        begin("stun", 2.5, "hold");
        t = a(0, .35, 1.0, 1.7, 2.5);
        move("body", t, a(0, -5, -5, -5.4, -5));
        rot("body", t, a(0, 20, 16, 22, 18), a(0, 0, 4, -4, 0), null);
        rot("head", t, a(0, 36, 30, 38, 34), a(0, 0, -12, 10, 0), null);
        rot("legA", t, a(0, -62, -60, -64, -62));
        rot("legB", t, a(0, 18, 16, 20, 18));
        rot("armA", t, a(0, 24, 28, 22, 26), null, a(0, -8, -12, -6, -10));
        rot("armB", t, a(0, 40, 30, 46, 36), null, a(0, 8, 14, 6, 10));
        rot("cloak", t, a(-4, 10, 6, 12, 8));
        rot("souls", t, null, a(0, 40, 90, 130, 180), null);
        move("souls", t, a(0, -4, -4, -5, -4));

        // roar: chest out, head back, both arms flung wide, the sword held high, shards burst outwards.
        begin("roar", 2.0, "hold");
        t = a(0, .4, .8, 1.5, 2.0);
        rot("body", t, a(0, -18, -20, -18, 0));
        move("body", t, a(0, 1, 2, 1.5, 0));
        rot("head", t, a(0, -36, -42, -36, 0));
        rot("armA", t, a(0, 140, 150, 145, 0), null, a(0, -30, -40, -34, 0));
        rot("armB", t, a(0, 30, 40, 36, 0), null, a(0, 72, 82, 76, 0));
        rot("cloak", t, a(-4, -34, -46, -38, -4));
        rot("cloakLow", t, a(-6, -48, -60, -50, -6));
        rot("souls", t, null, a(0, 400, 900, 1500, 1800), null);
        move("souls", t, a(0, 6, 9, 7, 0));
    }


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
        String[] names = {"idle", "walk", "cast", "summon", "slam", "cleave", "beam", "blink", "spin", "death", "ritual", "stun", "roar"};
        double[] times = {.75, .25, .8, 1.2, .7, .7, 1.1, .6, 1.1, 2.0, 1.6, 1.0, .9};
        double zoom = 3.2;
        int cell = 210;
        BufferedImage sheet = new BufferedImage(cell * 13, cell * 2, BufferedImage.TYPE_INT_RGB);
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
