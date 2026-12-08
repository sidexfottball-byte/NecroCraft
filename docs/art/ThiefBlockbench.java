import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;

/**
 * Exports the underground-vagrant thief as a Blockbench project (.bbmodel, a free model): cubes grouped into bones, one painted
 * texture atlas (two texels per model unit) and the animations idle, run and attack. The model faces -Z, the way Blockbench shows
 * entities, so every z of ThiefRender's +Z-facing model is mirrored.
 * Animation values follow Blockbench's own convention, in which the rotation of a bone is shown with x and y negated; together
 * with the mirror this makes the keyframes equal to the angles ThiefRender uses.
 * Run: javac ThiefRender.java ThiefBlockbench.java; java ThiefBlockbench out-dir
 */
public class ThiefBlockbench {
    static final int ATLAS = 512, PROJECT = 256, TEXELS = 2;

    static final class Cube {
        final ThiefRender.Part part;
        double[] pivot = null;
        double rx, ry, rz;
        final String name;
        boolean glow;

        Cube(String name, ThiefRender.Part part) { this.name = name; this.part = part; }
    }

    static final class Bone {
        final String name;
        final double[] pivot;
        final List<Cube> cubes = new ArrayList<>();
        final List<Bone> kids = new ArrayList<>();
        final String uuid;

        Bone(String name, double px, double py, double pz) {
            this.name = name;
            this.pivot = new double[] {px, py, pz};
            this.uuid = UUID.nameUUIDFromBytes(("bone:" + name).getBytes(StandardCharsets.UTF_8)).toString();
        }

        Bone kid(Bone b) { kids.add(b); return b; }
    }

    static int ids = 0;

    static Cube cube(Bone bone, String name, double x0, double y0, double z0, double x1, double y1, double z1, ThiefRender.Style st, int col) {
        ThiefRender.Part p = new ThiefRender.Part();
        p.mn = new double[] {x0, y0, z0};
        p.mx = new double[] {x1, y1, z1};
        p.style = st;
        p.col = col;
        p.id = ++ids;
        Cube c = new Cube(name, p);
        c.glow = st == ThiefRender.Style.GLOW;
        bone.cubes.add(c);
        return c;
    }

    static Cube rot(Cube c, double rx, double ry, double rz, double px, double py, double pz) {
        c.rx = rx; c.ry = ry; c.rz = rz;
        c.pivot = new double[] {px, py, pz};
        return c;
    }

    static Bone root, upper, armR, foreR, dagger, armL, foreL, head, tip, thighR, shinR, thighL, shinL, scarfA, scarfB;
    static final List<Bone> cloak = new ArrayList<>();

    static Bone build() {
        int cloth = 0x372e41, hood = 0x4b3b54, scarf = 0x3a2f44;
        int leather = 0x8a5a34, tan = 0xb89464, steel = 0xc4cad4, gold = 0xe8b040, boot = 0x3e2a1d, skin = 0x120e18;
        ThiefRender.Style C = ThiefRender.Style.CLOTH, L = ThiefRender.Style.LEATHER, G = ThiefRender.Style.GOLD, M = ThiefRender.Style.METAL;
        root = new Bone("root", 0, 0, 0);
        upper = root.kid(new Bone("upper", 0, 12, 0));
        for (int side = 0; side < 2; side++) {
            String n = side == 0 ? "R" : "L";
            double x0 = side == 0 ? -4 : 0, x1 = x0 + 4, hx = side == 0 ? -2 : 2;
            Bone th = root.kid(new Bone("thigh" + n, hx, 12, 0));
            Bone sh = th.kid(new Bone("shin" + n, hx, 6, 0));
            cube(th, "thigh" + n, x0, 6, -2, x1, 12, 2, C, cloth);
            cube(sh, "shin" + n, x0, 0, -2, x1, 6, 2, C, 0x31293a);
            cube(sh, "boot" + n, x0 - .25, 0, -2.25, x1 + .25, 4.4, 2.25, L, boot);
            cube(sh, "wrap" + n, x0 - .35, 4.4, -2.35, x1 + .35, 5.9, 2.35, C, tan);
            cube(sh, "buckle" + n, x0 + 1.4, 1.2, 2.25, x0 + 2.6, 2.6, 2.65, G, gold);
            cube(sh, "toe" + n, x0 + .2, 0, 2, x1 - .2, 1.2, 4.6, L, 0x35241a);
            if (side == 0) { thighR = th; shinR = sh; } else { thighL = th; shinL = sh; }
        }
        // torso and belongings
        cube(upper, "torso", -4, 12, -2, 4, 24, 2, C, cloth);
        cube(upper, "belt", -4.35, 12.1, -2.35, 4.35, 14.3, 2.35, L, 0x5e3c22);
        cube(upper, "belt_buckle", -1.1, 12.4, 2.35, 1.1, 14, 2.75, G, gold);
        rot(cube(upper, "bandolier", -5.7, 18, -2.45, 5.7, 19.8, 2.45, L, leather), 0, 0, 33, 0, 19, 0);
        cube(upper, "bandolier_buckle", -0.6, 17.6, 2.45, 0.6, 19.6, 2.8, G, gold);
        cube(upper, "satchel", 3.8, 9.6, -1.6, 7.2, 14.2, 1.6, L, 0x84582f);
        cube(upper, "satchel_flap", 3.7, 12.2, -1.7, 7.3, 14.2, 1.7, L, 0x654328);
        cube(upper, "satchel_clasp", 5.0, 11.4, 1.6, 6.0, 12.4, 1.9, G, gold);
        cube(upper, "pouch", -6.3, 11.4, 0.4, -4.3, 14.7, 2.7, L, 0x6e4a2c);
        cube(upper, "pouch_flap", -6.4, 13.8, 0.3, -4.2, 14.9, 2.8, L, 0x573a22);
        cube(upper, "neck_scarf", -4.6, 22.4, -3.1, 4.6, 24.6, 3.1, C, scarf);
        scarfA = upper.kid(new Bone("scarf_a", -2.4, 23, -3));
        scarfB = scarfA.kid(new Bone("scarf_b", -2.4, 14.2, -3));
        cube(scarfA, "scarf_tail_a", -3.4, 14, -3.8, -1.4, 23, -2.8, C, scarf);
        cube(scarfB, "scarf_tail_b", -3.4, 11.5, -3.8, -1.4, 14.2, -2.8, C, 0x322840);
        // arms and the dagger
        for (int side = 0; side < 2; side++) {
            String n = side == 0 ? "R" : "L";
            double ax = side == 0 ? 6 : -6, x0 = side == 0 ? 4 : -8, x1 = x0 + 4;
            Bone arm = upper.kid(new Bone("arm" + n, ax, 24, 0));
            Bone fore = arm.kid(new Bone("fore" + n, ax, 18, 0));
            cube(arm, "arm" + n, x0, 18, -2, x1, 24, 2, C, cloth);
            cube(fore, "forearm" + n, x0 - .1, 12, -2.1, x1 + .1, 18, 2.1, C, 0x31293a);
            cube(fore, "bracer" + n, x0 - .3, 13.4, -2.3, x1 + .3, 15, 2.3, C, tan);
            cube(fore, "glove" + n, x0 - .2, 11.2, -2.2, x1 + .2, 13.4, 2.2, L, 0x2a2018);
            if (side == 0) {
                armR = arm; foreR = fore;
                dagger = fore.kid(new Bone("dagger", 6, 11.5, 0.5));
                cube(dagger, "grip", 5.3, 10.8, 1.0, 6.7, 12.0, 6.0, L, 0x4a2f1c);
                cube(dagger, "guard", 4.6, 10.3, 5.9, 7.4, 12.5, 6.9, G, gold);
                cube(dagger, "blade", 5.4, 10.9, 6.9, 6.6, 11.9, 14.6, M, steel);
                cube(dagger, "tip", 5.75, 11.15, 14.6, 6.25, 11.65, 17.0, M, steel);
                cube(dagger, "pommel", 5.0, 10.9, 0.2, 7.0, 11.9, 1.1, G, gold);
            } else { armL = arm; foreL = fore; }
        }
        // head and hood
        head = upper.kid(new Bone("head", 0, 24, 0));
        cube(head, "face", -4, 24, -4, 4, 32, 4, ThiefRender.Style.SKIN, skin);
        cube(head, "mask", -4.15, 24, 3.9, 4.15, 27.2, 4.5, C, 0x2a2232);
        cube(head, "eye_r", -3, 27.7, 4, -1.2, 29.0, 4.5, ThiefRender.Style.GLOW, 0xfff0d0);
        cube(head, "eye_l", 1.2, 27.7, 4, 3, 29.0, 4.5, ThiefRender.Style.GLOW, 0xfff0d0);
        int trim = ThiefRender.lighten(hood, .18);
        cube(head, "hood_back", -4.95, 23.3, -4.95, 4.95, 33, -4, C, hood);
        cube(head, "hood_left", -4.95, 23.3, -4, -4, 33, 4.95, C, hood);
        cube(head, "hood_right", 4, 23.3, -4, 4.95, 33, 4.95, C, hood);
        cube(head, "hood_top", -4, 30.2, -4, 4, 33, 4.95, C, hood);
        cube(head, "hood_brim", -4.95, 30.2, 4.95, 4.95, 33, 5.8, C, trim);
        cube(head, "hood_trim_l", -5.8, 23.3, 4.5, -4.95, 33, 5.4, C, trim);
        cube(head, "hood_trim_r", 4.95, 23.3, 4.5, 5.8, 33, 5.4, C, trim);
        tip = head.kid(new Bone("hood_tip", 0, 31.5, -4));
        rot(cube(tip, "hood_peak", -2.4, 31, -7.8, 2.4, 34.6, -3.6, C, hood), -30, 0, 0, 0, 31.5, -4);
        // cloak: mantle and tattered strips
        cube(upper, "mantle", -6.8, 21.2, -3.4, 6.8, 24.8, 3.4, C, 0x46394f);
        cube(upper, "mantle_l", -7.2, 20.6, -3.4, -5.6, 22.6, 3.5, C, 0x2c2336);
        cube(upper, "mantle_r", 5.6, 20.6, -3.4, 7.2, 22.6, 3.5, C, 0x2c2336);
        double[] len = {6, 2.5, 8.5, 2, 7, 2.5, 9, 3.5, 6.5, 2, 7.5};
        for (int i = 0; i < len.length; i++) {
            double x0 = -7 + i * 1.3;
            Bone b = upper.kid(new Bone("cloak_" + i, x0 + .65, 22.5, -2.5));
            Cube c = cube(b, "cloak_strip_" + i, x0, len[i], -3.9, x0 + 1.3, 22.5, -2.5, C, i % 2 == 0 ? 0x3a2e46 : 0x2c2336);
            c.part.rough = 1.3;
            cloak.add(b);
        }
        return root;
    }

    // ------------------------------------------------------------------------------------------------ texture atlas

    static BufferedImage atlas = new BufferedImage(ATLAS, ATLAS, BufferedImage.TYPE_INT_ARGB);
    static BufferedImage glowAtlas = new BufferedImage(ATLAS, ATLAS, BufferedImage.TYPE_INT_ARGB);
    static int penX = 1, penY = 1, rowH = 0;

    /** Paints the six faces of a cube into the atlas, returns the face JSON. */
    static String faces(Cube c, int texture) {
        ThiefRender.Part p = c.part;
        double dx = p.mx[0] - p.mn[0], dy = p.mx[1] - p.mn[1], dz = p.mx[2] - p.mn[2];
        String[] names = {"north", "east", "south", "west", "up", "down"};
        StringBuilder sb = new StringBuilder("{");
        for (int f = 0; f < 6; f++) {
            double w = f == 1 || f == 3 ? dz : dx, h = f >= 4 ? dz : dy;
            int tw = Math.max(1, (int) Math.ceil(w * TEXELS)), th = Math.max(1, (int) Math.ceil(h * TEXELS));
            if (penX + tw + 1 > ATLAS) { penX = 1; penY += rowH + 1; rowH = 0; }
            if (penY + th + 1 > ATLAS) throw new IllegalStateException("atlas full");
            for (int j = 0; j < th; j++) for (int i = 0; i < tw; i++) {
                double fu = (i + .5) / tw, fv = (j + .5) / th;
                double[] hit = new double[3];
                int axis, sign;
                switch (f) {
                    case 0: hit[0] = p.mx[0] - fu * dx; hit[1] = p.mx[1] - fv * dy; hit[2] = p.mx[2]; axis = 2; sign = 1; break;
                    case 1: hit[2] = p.mn[2] + fu * dz; hit[1] = p.mx[1] - fv * dy; hit[0] = p.mx[0]; axis = 0; sign = 1; break;
                    case 2: hit[0] = p.mn[0] + fu * dx; hit[1] = p.mx[1] - fv * dy; hit[2] = p.mn[2]; axis = 2; sign = -1; break;
                    case 3: hit[2] = p.mx[2] - fu * dz; hit[1] = p.mx[1] - fv * dy; hit[0] = p.mn[0]; axis = 0; sign = -1; break;
                    case 4: hit[0] = p.mn[0] + fu * dx; hit[2] = p.mx[2] - fv * dz; hit[1] = p.mx[1]; axis = 1; sign = 1; break;
                    default: hit[0] = p.mn[0] + fu * dx; hit[2] = p.mn[2] + fv * dz; hit[1] = p.mn[1]; axis = 1; sign = -1; break;
                }
                int rgb = ThiefRender.paint(p, hit, axis, sign);
                // a little face shading, painted in: tops light, undersides dark
                double shade = f == 4 ? 1.12 : f == 5 ? .72 : (f == 1 || f == 3 ? .9 : 1.0);
                if (p.style != ThiefRender.Style.GLOW) rgb = ThiefRender.rgb((rgb >> 16 & 255) * shade, (rgb >> 8 & 255) * shade, (rgb & 255) * shade);
                atlas.setRGB(penX + i, penY + j, 0xff000000 | rgb);
                if (p.style == ThiefRender.Style.GLOW) glowAtlas.setRGB(penX + i, penY + j, 0xff000000 | rgb);
            }
            double u0 = penX / (double) TEXELS, v0 = penY / (double) TEXELS, u1 = (penX + tw) / (double) TEXELS, v1 = (penY + th) / (double) TEXELS;
            if (f > 0) sb.append(',');
            sb.append(String.format(Locale.ROOT, "\"%s\":{\"uv\":[%s,%s,%s,%s],\"texture\":%d}", names[f], num(u0), num(v0), num(u1), num(v1), texture));
            penX += tw + 1;
            rowH = Math.max(rowH, th);
        }
        return sb.append('}').toString();
    }

    static String num(double v) { return String.format(Locale.ROOT, "%.4f", v).replaceAll("0+$", "").replaceAll("\\.$", ""); }

    static String uuid(String s) { return UUID.nameUUIDFromBytes(s.getBytes(StandardCharsets.UTF_8)).toString(); }

    // ------------------------------------------------------------------------------------------------ json

    static String cubeJson(Cube c, int texture) {
        ThiefRender.Part p = c.part;
        double[] pivot = c.pivot == null ? new double[] {(p.mn[0] + p.mx[0]) / 2, (p.mn[1] + p.mx[1]) / 2, (p.mn[2] + p.mx[2]) / 2} : c.pivot;
        String faces = faces(c, texture);
        return String.format(Locale.ROOT, "{\"name\":\"%s\",\"box_uv\":false,\"rescale\":false,\"locked\":false,\"light_emission\":%d,\"render_order\":\"default\","
                        + "\"allow_mirror_modeling\":false,\"from\":[%s,%s,%s],\"to\":[%s,%s,%s],\"autouv\":0,\"color\":0,\"origin\":[%s,%s,%s],\"rotation\":[%s,%s,%s],"
                        + "\"faces\":%s,\"type\":\"cube\",\"uuid\":\"%s\"}",
                c.name, c.glow ? 15 : 0, num(p.mn[0]), num(p.mn[1]), num(-p.mx[2]), num(p.mx[0]), num(p.mx[1]), num(-p.mn[2]),
                num(pivot[0]), num(pivot[1]), num(-pivot[2]), num(-c.rx), num(-c.ry), num(c.rz), faces, uuid("cube:" + c.name));
    }

    static void collect(Bone b, List<Cube> out) {
        out.addAll(b.cubes);
        for (Bone k : b.kids) collect(k, out);
    }

    static String outliner(Bone b) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "{\"name\":\"%s\",\"origin\":[%s,%s,%s],\"color\":0,\"uuid\":\"%s\",\"export\":true,\"mirror_uv\":false,\"isOpen\":true,"
                        + "\"locked\":false,\"visibility\":true,\"autouv\":0,\"children\":[", b.name, num(b.pivot[0]), num(b.pivot[1]), num(-b.pivot[2]), b.uuid));
        boolean first = true;
        for (Cube c : b.cubes) { if (!first) sb.append(','); sb.append('"').append(uuid("cube:" + c.name)).append('"'); first = false; }
        for (Bone k : b.kids) { if (!first) sb.append(','); sb.append(outliner(k)); first = false; }
        return sb.append("]}").toString();
    }

    // ------------------------------------------------------------------------------------------------ animation

    /** Keyframe tracks: bone name -> channel -> list of {time, x, y, z}. */
    static final class Anim {
        final String name;
        final double length;
        final boolean loop;
        final java.util.LinkedHashMap<String, java.util.LinkedHashMap<String, List<double[]>>> tracks = new java.util.LinkedHashMap<>();

        Anim(String name, double length, boolean loop) { this.name = name; this.length = length; this.loop = loop; }

        void key(String bone, String channel, double t, double x, double y, double z) {
            tracks.computeIfAbsent(bone, k -> new java.util.LinkedHashMap<>()).computeIfAbsent(channel, k -> new ArrayList<>()).add(new double[] {t, x, y, z});
        }

        void rot(String bone, double t, double x, double y, double z) { key(bone, "rotation", t, x, y, z); }
    }

    static Bone find(Bone b, String name) {
        if (b.name.equals(name)) return b;
        for (Bone k : b.kids) { Bone r = find(k, name); if (r != null) return r; }
        return null;
    }

    /** The pose of one moment: angles of every bone in ThiefRender's convention. run selects the gait, ph the phase. */
    static void pose(Anim a, double t, boolean run, double ph, boolean armed) {
        double hipA = run ? 40 : 4;
        for (int side = 0; side < 2; side++) {
            String n = side == 0 ? "R" : "L";
            double lp = ph + (side == 0 ? 0 : Math.PI);
            double leg = run ? Math.sin(lp) : (side == 0 ? 1 : -1);
            a.rot("thigh" + n, t, -leg * hipA, 0, 0);
            a.rot("shin" + n, t, run ? 62 * Math.max(0, Math.cos(lp)) : 0, 0, 0);
        }
        double rArm = run ? -62 + 8 * Math.sin(ph * 2) : -58 + 3 * Math.sin(ph);
        double lArm = run ? 38 * Math.sin(ph) : 12 + 4 * Math.sin(ph + 1);
        a.rot("upper", t, run ? -11 : -5, 0, 0);
        double bob = run ? Math.abs(Math.sin(ph)) * 1.4 : Math.sin(ph) * .25;
        a.key("root", "position", t, 0, bob, 0);
        if (!armed) {
            // Hands free and loose, the dagger put away.
            rArm = run ? 38 * Math.sin(ph + Math.PI) : 8 + 4 * Math.sin(ph + .6);
            a.key("dagger", "scale", t, 0, 0, 0);
        }
        a.rot("armR", t, rArm, 0, 0);
        a.rot("foreR", t, armed ? -12 : (run ? -32 : -12), 0, 0);
        a.rot("dagger", t, -23 - rArm, -28, 0);
        a.rot("armL", t, lArm, 0, 0);
        a.rot("foreL", t, run ? -32 : -12, 0, 0);
        a.rot("head", t, run ? -4 : 2 * Math.sin(ph - .4), 0, run ? 4 * Math.sin(ph) : 0);
        double wob = run ? 14 * Math.sin(ph * 2 - .5) : 4 * Math.sin(ph - .5);
        a.rot("hood_tip", t, wob, 0, 0);
        double tail = run ? 24 + 16 * Math.sin(ph - .8) : 5 + 3 * Math.sin(ph - .8);
        a.rot("scarf_a", t, tail, 0, 0);
        a.rot("scarf_b", t, tail * .6, 0, 0);
        for (int i = 0; i < cloak.size(); i++) a.rot("cloak_" + i, t, run ? 20 + 16 * Math.sin(ph - i * .6) : 4 + 3.5 * Math.sin(ph - i * .5), 0, 0);
    }

    static Anim cycle(String name, double length, boolean run, int samples, boolean armed) {
        Anim a = new Anim(name, length, true);
        for (int i = 0; i <= samples; i++) pose(a, length * i / samples, run, 2 * Math.PI * (i % samples) / samples, armed);
        return a;
    }

    /** A stab: wind up, lunge, recover. Times in seconds. */
    static Anim attack() {
        Anim a = new Anim("attack", 0.7, false);
        double[][] k = {
                // t, armR, foreR, upper, thighR, thighL, head, dagger pitch, dagger yaw, lunge z
                {0.00, -58, -12, 0, -4, 4, 0, -35, -28, 0},
                {0.18, -112, -30, 10, 6, -6, -8, -75, -28, -1},
                {0.30, -78, -6, -24, -34, 26, 8, -6, 0, 5},
                {0.42, -80, -8, -22, -32, 24, 6, -8, 0, 5},
                {0.70, -58, -12, 0, -4, 4, 0, -35, -28, 0}};
        for (double[] r : k) {
            double t = r[0];
            a.rot("armR", t, r[1], 0, 0);
            a.rot("foreR", t, r[2], 0, 0);
            a.rot("upper", t, r[3], 0, 0);
            a.rot("thighR", t, r[4], 0, 0);
            a.rot("thighL", t, r[5], 0, 0);
            a.rot("shinR", t, r[4] < -20 ? 8 : 0, 0, 0);
            a.rot("shinL", t, r[5] > 20 ? 40 : 0, 0, 0);
            a.rot("head", t, r[6], 0, 0);
            a.rot("dagger", t, r[7] - r[1] - r[2], r[8], 0);
            a.rot("armL", t, 12 + r[3], 0, 0);
            a.rot("foreL", t, -12, 0, 0);
            a.key("root", "position", t, 0, 0, -r[9]);
            for (int i = 0; i < cloak.size(); i++) a.rot("cloak_" + i, t, 4 - r[3] * .5, 0, 0);
            a.rot("scarf_a", t, 5 - r[3], 0, 0);
            a.rot("scarf_b", t, 3 - r[3] * .6, 0, 0);
            a.rot("hood_tip", t, -r[3] * .4, 0, 0);
        }
        return a;
    }

    static String animJson(Anim a) {
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "{\"uuid\":\"%s\",\"name\":\"%s\",\"loop\":\"%s\",\"override\":false,\"length\":%s,\"snapping\":24,"
                        + "\"selected\":false,\"anim_time_update\":\"\",\"blend_weight\":\"\",\"start_delay\":\"\",\"loop_delay\":\"\",\"animators\":{",
                uuid("anim:" + a.name), a.name, a.loop ? "loop" : "once", num(a.length)));
        boolean first = true;
        for (java.util.Map.Entry<String, java.util.LinkedHashMap<String, List<double[]>>> e : a.tracks.entrySet()) {
            Bone b = find(root, e.getKey());
            if (b == null) throw new IllegalStateException("no bone " + e.getKey());
            if (!first) sb.append(',');
            first = false;
            sb.append(String.format(Locale.ROOT, "\"%s\":{\"name\":\"%s\",\"type\":\"bone\",\"keyframes\":[", b.uuid, b.name));
            boolean fk = true;
            for (java.util.Map.Entry<String, List<double[]>> ch : e.getValue().entrySet()) {
                int n = 0;
                for (double[] k : ch.getValue()) {
                    if (!fk) sb.append(',');
                    fk = false;
                    sb.append(String.format(Locale.ROOT, "{\"channel\":\"%s\",\"data_points\":[{\"x\":\"%s\",\"y\":\"%s\",\"z\":\"%s\"}],\"uuid\":\"%s\",\"time\":%s,\"color\":-1,\"interpolation\":\"%s\"}",
                            ch.getKey(), num(k[1]), num(k[2]), num(k[3]), uuid("kf:" + a.name + b.name + ch.getKey() + (n++)), num(k[0]), a.name.equals("attack") ? "linear" : "catmullrom"));
                }
            }
            sb.append("]}");
        }
        return sb.append("}}").toString();
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "thief");
        dir.mkdirs();
        build();
        List<Cube> cubes = new ArrayList<>();
        collect(root, cubes);
        StringBuilder elements = new StringBuilder();
        for (int i = 0; i < cubes.size(); i++) { if (i > 0) elements.append(','); elements.append(cubeJson(cubes.get(i), 0)); }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(atlas, "png", png);
        ImageIO.write(atlas, "png", new File(dir, "thief_vagrant.png"));
        ImageIO.write(glowAtlas, "png", new File(dir, "thief_vagrant_glow.png"));
        String source = "data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray());
        String texture = String.format(Locale.ROOT, "{\"path\":\"\",\"name\":\"thief_vagrant.png\",\"folder\":\"\",\"namespace\":\"\",\"id\":\"0\",\"width\":%d,\"height\":%d,"
                + "\"uv_width\":%d,\"uv_height\":%d,\"particle\":false,\"render_mode\":\"normal\",\"render_sides\":\"auto\",\"frame_time\":1,\"frame_order_type\":\"loop\","
                + "\"frame_order\":\"\",\"frame_interpolation\":false,\"visible\":true,\"internal\":true,\"saved\":false,\"uuid\":\"%s\",\"source\":\"%s\"}",
                ATLAS, ATLAS, PROJECT, PROJECT, uuid("texture"), source);
        String anims = animJson(cycle("idle", 2.0, false, 16, false)) + "," + animJson(cycle("run", 0.8, true, 16, false)) + "," + animJson(cycle("idle_armed", 2.0, false, 16, true)) + "," + animJson(cycle("run_armed", 0.8, true, 16, true)) + "," + animJson(attack());
        String json = String.format(Locale.ROOT, "{\"meta\":{\"format_version\":\"4.10\",\"model_format\":\"free\",\"box_uv\":false},\"name\":\"thief_vagrant\",\"model_identifier\":\"\","
                        + "\"visible_box\":[1,2,0],\"variable_placeholders\":\"\",\"variable_placeholder_buttons\":[],\"timeline_setups\":[],\"unhandled_root_fields\":{},"
                        + "\"resolution\":{\"width\":%d,\"height\":%d},\"elements\":[%s],\"outliner\":[%s],\"textures\":[%s],\"animations\":[%s]}",
                PROJECT, PROJECT, elements, outliner(root), texture, anims);
        Files.write(new File(dir, "thief_vagrant.bbmodel").toPath(), json.getBytes(StandardCharsets.UTF_8));
        System.out.println("cubes " + cubes.size() + ", atlas rows to y=" + (penY + rowH) + ", bytes " + json.length());
    }
}
