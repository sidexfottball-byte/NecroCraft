import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/**
 * Preview renderer for the thief mob: an animated box model (16 units = one block) with painted pixel textures, cast shadows,
 * rim light and glowing eyes, traced pixel by pixel. Writes a run cycle, an idle turntable of the three variants and still images.
 * Run: javac ThiefRender.java; java ThiefRender out-dir [all|stills|run|idle]
 */
public class ThiefRender {
    enum Style { CLOTH, LEATHER, METAL, GOLD, SACK, SKIN, GLOW }

    static final class Xf {
        final double[] pv; final double[][] r; final double[] tr;
        Xf(double[] pv, double[][] r, double[] tr) { this.pv = pv; this.r = r; this.tr = tr; }
    }

    static final class Part {
        double[] mn, mx;
        final List<Xf> xf = new ArrayList<>();
        int col;
        Style style = Style.CLOTH;
        double rough = 1;
        int id;
    }

    static List<Part> parts, upper;
    static boolean collect;
    static double sx = 1, sy = 1, sz = 1;

    static Part box(double x0, double y0, double z0, double x1, double y1, double z1, Style st, int col) {
        Part p = new Part();
        p.mn = new double[] {x0 * sx, y0 * sy, z0 * sz};
        p.mx = new double[] {x1 * sx, y1 * sy, z1 * sz};
        p.col = col;
        p.style = st;
        p.id = parts.size() + 1;
        parts.add(p);
        if (collect) upper.add(p);
        return p;
    }

    static Part rot(Part p, double ax, double ay, double az, double px, double py, double pz) {
        p.xf.add(new Xf(new double[] {px * sx, py * sy, pz * sz}, mul(rz(az), mul(ry(ay), rx(ax))), new double[3]));
        return p;
    }

    static void rotAll(List<Part> list, double ax, double ay, double az, double px, double py, double pz) {
        for (Part p : list) rot(p, ax, ay, az, px, py, pz);
    }

    static void shiftAll(List<Part> list, double dx, double dy, double dz) {
        for (Part p : list) p.xf.add(new Xf(new double[3], rx(0), new double[] {dx * sx, dy * sy, dz * sz}));
    }

    static double[][] rx(double a) { double c = Math.cos(Math.toRadians(a)), s = Math.sin(Math.toRadians(a)); return new double[][] {{1, 0, 0}, {0, c, -s}, {0, s, c}}; }
    static double[][] ry(double a) { double c = Math.cos(Math.toRadians(a)), s = Math.sin(Math.toRadians(a)); return new double[][] {{c, 0, s}, {0, 1, 0}, {-s, 0, c}}; }
    static double[][] rz(double a) { double c = Math.cos(Math.toRadians(a)), s = Math.sin(Math.toRadians(a)); return new double[][] {{c, -s, 0}, {s, c, 0}, {0, 0, 1}}; }

    static double[][] mul(double[][] a, double[][] b) {
        double[][] m = new double[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) m[i][j] += a[i][k] * b[k][j];
        return m;
    }

    static int lighten(int c, double t) { return mix(c, 0xffffff, t); }
    static int darken(int c, double t) { return mix(c, 0x000000, t); }

    // ------------------------------------------------------------------------------------------------ the models

    /**
     * Variant 1: classic thief 1.8 tall with a sack. 2: underground vagrant 2.0 with a tattered cloak. 3: goblin thief 1.4.
     * run: running pose with the given phase (radians) when true, otherwise a breathing idle with the same phase.
     */
    static List<Part> model(int variant, boolean run, double ph) {
        parts = new ArrayList<>();
        upper = new ArrayList<>();
        boolean gob = variant == 3, vag = variant == 2;
        sx = gob ? 1.25 : 1;
        sz = gob ? 1.25 : 1;
        sy = variant == 1 ? .9 : gob ? .72 : 1;
        int hood = gob ? 0x8a2f36 : vag ? 0x4b3b54 : 0x5a3744;
        int cloth = gob ? 0x4a3a44 : vag ? 0x372e41 : 0x40343f;
        int skin = gob ? 0x5f8a3a : 0x120e18;
        int leather = 0x8a5a34, tan = 0xb89464, steel = 0xc4cad4, gold = 0xe8b040, boot = 0x3e2a1d;
        int scarf = vag ? 0x3a2f44 : gob ? 0x7a2f33 : 0x4a2f3a;

        // ---- legs: thigh, shin with a knee, boot with a wrap
        double hipA = run ? 40 : 4, bob = run ? Math.abs(Math.sin(ph)) * 1.4 : Math.sin(ph) * .25;
        for (int side = 0; side < 2; side++) {
            double s = side == 0 ? -1 : 1, x0 = side == 0 ? -4 : 0, x1 = x0 + 4, hx = s * 2;
            double lp = ph + (side == 0 ? 0 : Math.PI);
            double leg = run ? Math.sin(lp) : (side == 0 ? 1 : -1);
            double hip = -leg * hipA;
            double knee = run ? 62 * Math.max(0, Math.cos(lp)) : 0;
            List<Part> shin = new ArrayList<>();
            Part th = box(x0, 6, -2, x1, 12, 2, Style.CLOTH, cloth);
            shin.add(box(x0, 0, -2, x1, 6, 2, Style.CLOTH, darken(cloth, .1)));
            shin.add(box(x0 - .25, 0, -2.25, x1 + .25, 4.4, 2.25, Style.LEATHER, boot));
            shin.add(box(x0 - .35, 4.4, -2.35, x1 + .35, 5.9, 2.35, Style.CLOTH, tan));
            shin.add(box(x0 + 1.4, 1.2, 2.25, x0 + 2.6, 2.6, 2.65, Style.GOLD, gold));
            shin.add(box(x0 + .2, 0, 2, x1 - .2, 1.2, 4.6, Style.LEATHER, darken(boot, .15)));
            rotAll(shin, knee, 0, 0, hx, 6, 0);
            shin.add(th);
            rotAll(shin, hip, 0, 0, hx, 12, 0);
        }
        // ---- upper body
        collect = true;
        box(-4, 12, -2, 4, 24, 2, Style.CLOTH, cloth);
        box(-4.35, 12.1, -2.35, 4.35, 14.3, 2.35, Style.LEATHER, 0x5e3c22);
        box(-1.1, 12.4, 2.35, 1.1, 14, 2.75, Style.GOLD, gold);
        rot(box(-5.7, 18, -2.45, 5.7, 19.8, 2.45, Style.LEATHER, leather), 0, 0, 33, 0, 19, 0);
        box(-0.6, 17.6, 2.45, 0.6, 19.6, 2.8, Style.GOLD, gold);
        box(3.8, 9.6, -1.6, 7.2, 14.2, 1.6, Style.LEATHER, 0x84582f);
        box(3.7, 12.2, -1.7, 7.3, 14.2, 1.7, Style.LEATHER, 0x654328);
        box(5.0, 11.4, 1.6, 6.0, 12.4, 1.9, Style.GOLD, gold);
        box(-6.3, 11.4, 0.4, -4.3, 14.7, 2.7, Style.LEATHER, 0x6e4a2c);
        box(-6.4, 13.8, 0.3, -4.2, 14.9, 2.8, Style.LEATHER, 0x573a22);
        box(-4.6, 22.4, -3.1, 4.6, 24.6, 3.1, Style.CLOTH, scarf);
        double tail = run ? 24 + 16 * Math.sin(ph - .8) : 5 + 3 * Math.sin(ph - .8);
        rot(box(-3.4, 14, -3.8, -1.4, 23, -2.8, Style.CLOTH, scarf), tail, 0, 0, -2.4, 23, -3);
        Part t2 = box(-3.4, 11.5, -3.8, -1.4, 14.2, -2.8, Style.CLOTH, darken(scarf, .15));
        rot(t2, tail * .6, 0, 0, -2.4, 14.2, -3);
        rot(t2, tail, 0, 0, -2.4, 23, -3);
        // arms: the right one holds the dagger forward, the left one swings
        double rArm = run ? -62 + 8 * Math.sin(ph * 2) : -58 + 3 * Math.sin(ph);
        double lArm = run ? 38 * Math.sin(ph) : 12 + 4 * Math.sin(ph + 1);
        for (int side = 0; side < 2; side++) {
            double ax = side == 0 ? 6 : -6, a = side == 0 ? rArm : lArm;
            double x0 = side == 0 ? 4 : -8, x1 = x0 + 4;
            List<Part> arm = new ArrayList<>();
            arm.add(box(x0, 18, -2, x1, 24, 2, Style.CLOTH, cloth));
            List<Part> fore = new ArrayList<>();
            fore.add(box(x0 - .1, 12, -2.1, x1 + .1, 18, 2.1, Style.CLOTH, darken(cloth, .08)));
            fore.add(box(x0 - .3, 13.4, -2.3, x1 + .3, 15, 2.3, Style.CLOTH, tan));
            fore.add(box(x0 - .2, 11.2, -2.2, x1 + .2, 13.4, 2.2, Style.LEATHER, gob ? skin : 0x2a2018));
            if (side == 0) {
                List<Part> dag = new ArrayList<>();
                dag.add(box(5.3, 10.8, 1.0, 6.7, 12.0, 6.0, Style.LEATHER, 0x4a2f1c));
                dag.add(box(4.6, 10.3, 5.9, 7.4, 12.5, 6.9, Style.GOLD, gold));
                dag.add(box(5.4, 10.9, 6.9, 6.6, 11.9, 14.6, Style.METAL, steel));
                dag.add(box(5.75, 11.15, 14.6, 6.25, 11.65, 17.0, Style.METAL, steel));
                dag.add(box(5.0, 10.9, 0.2, 7.0, 11.9, 1.1, Style.GOLD, gold));
                // counter-rotate: a ready stance, the blade raised and turned across the body, not held out to the viewer
                rotAll(dag, -23 - a, -28, 0, 6, 11.5, 0.5);
                fore.addAll(dag);
            }
            rotAll(fore, run && side == 1 ? -32 : -12, 0, 0, ax, 18, 0);
            fore.addAll(arm);
            rotAll(fore, a, 0, 0, ax, 24, 0);
        }
        // ---- head
        List<Part> head = new ArrayList<>();
        head.add(box(-4, 24, -4, 4, 32, 4, Style.SKIN, skin));
        double blink = Math.sin(ph + 1.2) > .985 ? .15 : 1;
        if (gob) {
            head.add(box(-0.9, 25.6, 4, 0.9, 28.2, 8.2, Style.SKIN, 0x6c9a42));
            rot(box(-9.4, 28, -1, -4, 30.2, 1.6, Style.SKIN, skin), 0, 0, 22 + 6 * Math.sin(ph * 2), -4, 29, 0);
            head.add(parts.get(parts.size() - 1));
            rot(box(4, 28, -1, 9.4, 30.2, 1.6, Style.SKIN, skin), 0, 0, -22 - 6 * Math.sin(ph * 2), 4, 29, 0);
            head.add(parts.get(parts.size() - 1));
            head.add(box(-3.1, 28.3, 4, -1.3, 28.3 + 1.3 * blink, 4.4, Style.GLOW, 0xffd04a));
            head.add(box(1.3, 28.3, 4, 3.1, 28.3 + 1.3 * blink, 4.4, Style.GLOW, 0xffd04a));
            head.add(box(-2.6, 24.6, 3.9, 2.6, 25.8, 4.4, Style.GOLD, 0xece4c4));
        } else {
            head.add(box(-4.15, 24, 3.9, 4.15, 27.2, 4.5, Style.CLOTH, 0x2a2232));
            head.add(box(-3, 27.7, 4, -1.2, 27.7 + 1.3 * blink, 4.5, Style.GLOW, 0xfff0d0));
            head.add(box(1.2, 27.7, 4, 3, 27.7 + 1.3 * blink, 4.5, Style.GLOW, 0xfff0d0));
        }
        int hoodTrim = lighten(hood, .18);
        head.add(box(-4.95, 23.3, -4.95, 4.95, 33, -4, Style.CLOTH, hood));
        head.add(box(-4.95, 23.3, -4, -4, 33, 4.95, Style.CLOTH, hood));
        head.add(box(4, 23.3, -4, 4.95, 33, 4.95, Style.CLOTH, hood));
        head.add(box(-4, 30.2, -4, 4, 33, 4.95, Style.CLOTH, hood));
        head.add(box(-4.95, 30.2, 4.95, 4.95, 33, 5.8, Style.CLOTH, hoodTrim));
        head.add(box(-5.8, 23.3, 4.5, -4.95, 33, 5.4, Style.CLOTH, hoodTrim));
        head.add(box(4.95, 23.3, 4.5, 5.8, 33, 5.4, Style.CLOTH, hoodTrim));
        double wob = run ? 14 * Math.sin(ph * 2 - .5) : 4 * Math.sin(ph - .5);
        rot(box(-2.4, 31, -7.8, 2.4, 34.6, -3.6, Style.CLOTH, hood), -30 + wob, 0, 0, 0, 31.5, -4);
        head.add(parts.get(parts.size() - 1));
        if (gob) {
            rot(box(-1.6, 33, -7.4, 1.6, 36.4, -4, Style.CLOTH, hood), -55 + wob * 1.6, 0, 0, 0, 32, -4);
            head.add(parts.get(parts.size() - 1));
        }
        rotAll(head, (run ? -4 : 2 * Math.sin(ph - .4)), 0, run ? 4 * Math.sin(ph) : 0, 0, 24, 0);
        // ---- cloak and the sack
        if (vag) {
            box(-6.8, 21.2, -3.4, 6.8, 24.8, 3.4, Style.CLOTH, 0x46394f);
            box(-7.2, 20.6, -3.4, -5.6, 22.6, 3.5, Style.CLOTH, 0x2c2336);
            box(5.6, 20.6, -3.4, 7.2, 22.6, 3.5, Style.CLOTH, 0x2c2336);
            double[] len = {6, 2.5, 8.5, 2, 7, 2.5, 9, 3.5, 6.5, 2, 7.5};
            for (int i = 0; i < len.length; i++) {
                double x0 = -7 + i * 1.3;
                double a = run ? 20 + 16 * Math.sin(ph - i * .6) : 4 + 3.5 * Math.sin(ph - i * .5);
                Part p = box(x0, len[i], -3.9, x0 + 1.3, 22.5, -2.5, Style.CLOTH, i % 2 == 0 ? 0x3a2e46 : 0x2c2336);
                rot(p, a, 0, 0, x0 + .65, 22.5, -2.5);
                p.rough = 1.3;
            }
        }
        if (variant == 1 || gob) {
            double s = gob ? 1.25 : 1;
            List<Part> sack = new ArrayList<>();
            sack.add(box(-5 * s, 9, -8.6 * s, 5 * s, 19, -3.7, Style.SACK, 0x9a6c30));
            sack.add(box(-3.8 * s, 18.4, -7.6 * s, 3.8 * s, 23, -4, Style.SACK, 0xa27634));
            sack.add(box(-1.7, 22.4, -6.4 * s, 1.7, 25.2, -4.6, Style.SACK, 0x6e4a24));
            double[][] coins = {{-3, 21.6, -8}, {0, 22.6, -9}, {2.5, 21.4, -7}, {-1, 22.8, -6.2}, {1.6, 23.2, -7.6}};
            for (double[] c : coins) sack.add(box(c[0], c[1], c[2], c[0] + 1.6, c[1] + .9, c[2] + 1.6, Style.GOLD, gold));
            rotAll(sack, run ? 5 * Math.sin(ph * 2) + 5 : 6, 0, 0, 0, 14, -4);
        }
        collect = false;
        if (run) rotAll(upper, 9, 0, 0, 0, 12, 0);
        shiftAll(parts, 0, bob, 0);
        return parts;
    }

    // ------------------------------------------------------------------------------------------------ math helpers

    static double[] sub(double[] a, double[] b) { return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] norm(double[] a) { double l = Math.sqrt(dot(a, a)); return new double[] {a[0] / l, a[1] / l, a[2] / l}; }
    static double[] cross(double[] a, double[] b) { return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] mulT(double[][] r, double[] v) {
        return new double[] {r[0][0] * v[0] + r[1][0] * v[1] + r[2][0] * v[2], r[0][1] * v[0] + r[1][1] * v[1] + r[2][1] * v[2], r[0][2] * v[0] + r[1][2] * v[1] + r[2][2] * v[2]};
    }
    static double[] mulV(double[][] r, double[] v) {
        return new double[] {r[0][0] * v[0] + r[0][1] * v[1] + r[0][2] * v[2], r[1][0] * v[0] + r[1][1] * v[1] + r[1][2] * v[2], r[2][0] * v[0] + r[2][1] * v[1] + r[2][2] * v[2]};
    }

    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t), g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    static int rgb(double r, double g, double b) {
        return Math.max(0, Math.min(255, (int) r)) << 16 | Math.max(0, Math.min(255, (int) g)) << 8 | Math.max(0, Math.min(255, (int) b));
    }

    static double rnd(int a, int b, int c) {
        int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
        h ^= h >>> 13;
        h *= 1274126177;
        h ^= h >>> 16;
        return (h & 0xffff) / 32767.5 - 1;
    }

    // ------------------------------------------------------------------------------------------------ the tracer

    /** Intersects a ray with a part. res: t, axis, sign, local hit x y z. */
    static boolean hit(Part p, double[] o, double[] d, double[] res, boolean full) {
        double[] oo = o, dd = d;
        for (int k = p.xf.size() - 1; k >= 0; k--) {
            Xf x = p.xf.get(k);
            double[] t = mulT(x.r, new double[] {oo[0] - x.tr[0] - x.pv[0], oo[1] - x.tr[1] - x.pv[1], oo[2] - x.tr[2] - x.pv[2]});
            oo = new double[] {x.pv[0] + t[0], x.pv[1] + t[1], x.pv[2] + t[2]};
            dd = mulT(x.r, dd);
        }
        double tmin = -1e30, tmax = 1e30;
        int axis = -1, sign = 0;
        for (int a = 0; a < 3; a++) {
            if (Math.abs(dd[a]) < 1e-9) {
                if (oo[a] < p.mn[a] || oo[a] > p.mx[a]) return false;
                continue;
            }
            double t1 = (p.mn[a] - oo[a]) / dd[a], t2 = (p.mx[a] - oo[a]) / dd[a];
            int s = -1;
            if (t1 > t2) { double tt = t1; t1 = t2; t2 = tt; s = 1; }
            if (t1 > tmin) { tmin = t1; axis = a; sign = s; }
            if (t2 < tmax) tmax = t2;
            if (tmin > tmax) return false;
        }
        if (tmin <= 1e-4) return false;
        res[0] = tmin;
        if (!full) return true;
        res[1] = axis; res[2] = sign;
        res[3] = oo[0] + dd[0] * tmin; res[4] = oo[1] + dd[1] * tmin; res[5] = oo[2] + dd[2] * tmin;
        return true;
    }

    static boolean occluded(List<Part> model, double[] o, double[] d) {
        double[] res = new double[6];
        for (Part p : model) if (hit(p, o, d, res, false)) return true;
        return false;
    }

    static final double[] LIGHT = norm(new double[] {-.55, 1, .7});

    /** The painted colour of a texel of a part. */
    static int paint(Part p, double[] h, int axis, int sign) {
        int a1 = (axis + 1) % 3, a2 = (axis + 2) % 3;
        int ia = (int) Math.floor(h[a1] * 2), ib = (int) Math.floor(h[a2] * 2);
        double n = rnd(ia, ib, p.id * 7 + axis * 3 + sign);
        double edge = Math.min(Math.min(h[a1] - p.mn[a1], p.mx[a1] - h[a1]), Math.min(h[a2] - p.mn[a2], p.mx[a2] - h[a2]));
        double lum = 1;
        switch (p.style) {
            case CLOTH: {
                double fold = .5 + .5 * Math.sin(h[0] * 1.9 + h[2] * 1.5 + h[1] * .22 + p.id);
                lum = 1 + n * .09 * p.rough + (fold - .5) * .26 + (((ia + ib) & 1) == 0 ? .035 : -.035);
                if (edge < .5) lum *= .9;
                break;
            }
            case LEATHER: {
                lum = 1 + n * .14;
                if (edge > .45 && edge < .95 && ((ia + ib) & 1) == 0) lum *= 1.32;
                if (edge < .45) lum *= .86;
                break;
            }
            case METAL: {
                double across = Math.min(1, edge / .9);
                double[] size = {p.mx[0] - p.mn[0], p.mx[1] - p.mn[1], p.mx[2] - p.mn[2]};
                int along = size[0] > size[1] && size[0] > size[2] ? 0 : size[1] > size[2] ? 1 : 2;
                double v = (h[along] - p.mn[along]) / Math.max(.01, size[along]);
                lum = .78 + .42 * across + .18 * Math.sin(v * 9) * (1 - across) + n * .03;
                if (axis == 1 && sign > 0 && edge > .25 && edge < .55) lum *= .62;
                break;
            }
            case GOLD: lum = 1 + n * .1 + (((ia + ib) & 1) == 0 ? .18 : -.08); if (edge < .3) lum *= 1.15; break;
            case SACK: {
                boolean weave = ((ia & 1) == 0) != ((ib & 1) == 0);
                lum = (weave ? 1.1 : .88) + n * .1;
                if (edge < .5) lum *= .88;
                break;
            }
            case SKIN: lum = 1 + n * .08; break;
            default: lum = 1;
        }
        int c = p.col;
        return rgb((c >> 16 & 255) * lum, (c >> 8 & 255) * lum, (c & 255) * lum);
    }

    static final int HIT = 0x01000000, GLOWFLAG = 0x02000000;

    /** Colour seen along a ray, or -1 when nothing is hit. */
    static int trace(List<Part> model, double[] o, double[] d) {
        double best = 1e30;
        Part bp = null;
        double[] res = new double[6], bres = new double[6];
        for (Part p : model) {
            if (hit(p, o, d, res, true) && res[0] < best) {
                best = res[0];
                bp = p;
                System.arraycopy(res, 0, bres, 0, 6);
            }
        }
        if (bp == null) return -1;
        int axis = (int) bres[1], sign = (int) bres[2];
        double[] h = {bres[3], bres[4], bres[5]};
        double[] nl = {0, 0, 0};
        nl[axis] = sign;
        double[] n = nl;
        for (Xf x : bp.xf) n = mulV(x.r, n);
        double[] wp = {o[0] + d[0] * best, o[1] + d[1] * best, o[2] + d[2] * best};
        int base = paint(bp, h, axis, sign);
        if (bp.style == Style.GLOW) return base | HIT | GLOWFLAG;
        double key = Math.max(0, dot(n, LIGHT));
        if (key > 0 && occluded(model, new double[] {wp[0] + n[0] * .06, wp[1] + n[1] * .06, wp[2] + n[2] * .06}, LIGHT)) key *= .22;
        double fill = Math.max(0, dot(n, norm(new double[] {.6, .15, -.5})));
        double up = .5 + .5 * n[1];
        double lum = .34 + .95 * key + .22 * fill + .1 * up;
        double rim = Math.pow(1 - Math.max(0, -dot(n, d)), 3) * .42;
        double r = (base >> 16 & 255) * lum, g = (base >> 8 & 255) * lum, b = (base & 255) * lum;
        r += rim * 120; g += rim * 90; b += rim * 190;
        if (bp.style == Style.METAL || bp.style == Style.GOLD) {
            double dn = dot(d, n);
            double[] refl = {d[0] - 2 * dn * n[0], d[1] - 2 * dn * n[1], d[2] - 2 * dn * n[2]};
            double sp = Math.pow(Math.max(0, dot(refl, LIGHT)), bp.style == Style.METAL ? 28 : 14) * (key > .1 ? 1 : 0);
            r += sp * 255; g += sp * 245; b += sp * 220;
        }
        double ao = .8 + .2 * Math.min(1, wp[1] / 9);
        return rgb(r * ao, g * ao, b * ao) | HIT;
    }

    static int background(List<Part> model, double[] o, double[] d, double v) {
        int bg = mix(0x241d30, 0x0a090f, v);
        if (d[1] < -1e-6) {
            double t = -o[1] / d[1];
            double x = o[0] + d[0] * t, z = o[2] + d[2] * t, r = Math.hypot(x, z);
            double tile = (Math.floor(x / 9) + Math.floor(z / 9)) % 2 == 0 ? 1.07 : .93;
            double line = Math.min(Math.abs(x / 9 - Math.round(x / 9)), Math.abs(z / 9 - Math.round(z / 9))) * 9 < .25 ? .8 : 1;
            int floor = mix(bg, 0x3a3346, Math.exp(-(r / 52) * (r / 52)));
            double shadow = Math.exp(-(r / 8.5) * (r / 8.5)) * .55;
            if (r < 40 && occluded(model, new double[] {x, 0.05, z}, LIGHT)) shadow = Math.max(shadow, .7);
            double lum = tile * line * (1 - shadow);
            int fl = rgb((floor >> 16 & 255) * lum, (floor >> 8 & 255) * lum, (floor & 255) * lum);
            return mix(fl, 0x5b3a88, Math.exp(-(r / 14) * (r / 14)) * .12);
        }
        return bg;
    }

    // ------------------------------------------------------------------------------------------------ rendering

    /** Renders the model into the (x0, y0, size) block of pix. progress 0..1 drives the floating sparks. */
    static void render(int[] pix, int stride, int x0, int y0, int size, List<Part> model, double theta, double elev, int ss, double progress) {
        double[] target = {0, 17.5 * sy, 0};
        double ce = Math.cos(Math.toRadians(elev));
        final double[] pos = {target[0] + 72 * Math.sin(Math.toRadians(theta)) * ce, target[1] + 72 * Math.sin(Math.toRadians(elev)), target[2] + 72 * Math.cos(Math.toRadians(theta)) * ce};
        final double[] fwd = norm(sub(target, pos));
        final double[] right = norm(cross(fwd, new double[] {0, 1, 0}));
        final double[] up = cross(right, fwd);
        final double fov = Math.tan(Math.toRadians(17));
        final float[] glow = new float[size * size * 3];
        final int[] out = new int[size * size];
        final double[] centre = {0, 16 * sy, 0};
        final double radius = 34;
        IntStream.range(0, size).parallel().forEach(py -> {
            for (int px = 0; px < size; px++) {
                double rr = 0, gg = 0, bb = 0, glr = 0, glg = 0, glb = 0;
                for (int sj = 0; sj < ss; sj++) for (int si = 0; si < ss; si++) {
                    double nx = ((px + (si + .5) / ss) / size) * 2 - 1, ny = 1 - ((py + (sj + .5) / ss) / size) * 2;
                    double[] d = norm(new double[] {fwd[0] + right[0] * nx * fov + up[0] * ny * fov, fwd[1] + right[1] * nx * fov + up[1] * ny * fov, fwd[2] + right[2] * nx * fov + up[2] * ny * fov});
                    int c = -1;
                    double[] oc = sub(pos, centre);
                    double bq = dot(oc, d), cq = dot(oc, oc) - radius * radius;
                    if (bq * bq - cq > 0) c = trace(model, pos, d);
                    if (c == -1) c = background(model, pos, d, py / (double) size);
                    rr += c >> 16 & 255; gg += c >> 8 & 255; bb += c & 255;
                    if ((c & GLOWFLAG) != 0) { glr += c >> 16 & 255; glg += c >> 8 & 255; glb += c & 255; }
                }
                int n = ss * ss, i = py * size + px;
                out[i] = rgb(rr / n, gg / n, bb / n);
                glow[i * 3] = (float) (glr / n); glow[i * 3 + 1] = (float) (glg / n); glow[i * 3 + 2] = (float) (glb / n);
            }
        });
        for (int k = 0; k < 46; k++) {
            double ang = rnd(k, 1, 2) * Math.PI, rad = 9 + 10 * (rnd(k, 3, 4) * .5 + .5);
            double frac = ((k * .6180339 + progress) % 1.0);
            double[] sp = {Math.cos(ang) * rad + 1.6 * Math.sin((progress * 2 + k) * Math.PI * 2), frac * 40, Math.sin(ang) * rad};
            double[] v = sub(sp, pos);
            double depth = dot(v, fwd);
            if (depth < 1) continue;
            double cx = (dot(v, right) / (depth * fov) + 1) / 2 * size, cy = (1 - dot(v, up) / (depth * fov)) / 2 * size;
            double bright = Math.sin(frac * Math.PI);
            boolean gold = k % 3 != 0;
            for (int dy = -3; dy <= 3; dy++) for (int dx = -3; dx <= 3; dx++) {
                int px = (int) cx + dx, py = (int) cy + dy;
                if (px < 0 || py < 0 || px >= size || py >= size) continue;
                double f = Math.exp(-(dx * dx + dy * dy) / 2.2) * bright;
                int i = py * size + px;
                glow[i * 3] += (float) (f * (gold ? 255 : 170)); glow[i * 3 + 1] += (float) (f * (gold ? 200 : 120)); glow[i * 3 + 2] += (float) (f * (gold ? 90 : 255));
            }
        }
        float[] blur = blur(blur(glow, size, 5), size, 11);
        for (int py = 0; py < size; py++) for (int px = 0; px < size; px++) {
            int i = py * size + px, c = out[i];
            double vig = 1 - .35 * Math.pow(Math.hypot(px / (double) size - .5, py / (double) size - .5) * 1.5, 2);
            double r = ((c >> 16 & 255) + glow[i * 3] * .8 + blur[i * 3] * 2.6) * vig;
            double g = ((c >> 8 & 255) + glow[i * 3 + 1] * .8 + blur[i * 3 + 1] * 2.6) * vig;
            double b = ((c & 255) + glow[i * 3 + 2] * .8 + blur[i * 3 + 2] * 2.6) * vig;
            pix[(y0 + py) * stride + x0 + px] = 0xff000000 | rgb(r, g, b);
        }
    }

    static float[] blur(float[] src, int size, int radius) {
        float[] tmp = new float[src.length], dst = new float[src.length];
        for (int pass = 0; pass < 2; pass++) {
            final float[] from = pass == 0 ? src : tmp, to = pass == 0 ? tmp : dst;
            final boolean horizontal = pass == 0;
            IntStream.range(0, size).parallel().forEach(a -> {
                for (int b = 0; b < size; b++) {
                    double r = 0, g = 0, bl = 0;
                    for (int k = -radius; k <= radius; k++) {
                        int q = b + k;
                        if (q < 0 || q >= size) continue;
                        int i = horizontal ? a * size + q : q * size + a;
                        r += from[i * 3]; g += from[i * 3 + 1]; bl += from[i * 3 + 2];
                    }
                    int o = horizontal ? a * size + b : b * size + a;
                    to[o * 3] = (float) (r / (2 * radius + 1)); to[o * 3 + 1] = (float) (g / (2 * radius + 1)); to[o * 3 + 2] = (float) (bl / (2 * radius + 1));
                }
            });
        }
        return dst;
    }

    // ------------------------------------------------------------------------------------------------ output

    static void gif(File file, List<BufferedImage> frames, int delayCs) throws Exception {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        ImageTypeSpecifier type = ImageTypeSpecifier.createFromBufferedImageType(BufferedImage.TYPE_INT_ARGB);
        IIOMetadata meta = writer.getDefaultImageMetadata(type, param);
        String format = meta.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);
        IIOMetadataNode ext = node(root, "GraphicControlExtension");
        ext.setAttribute("disposalMethod", "none");
        ext.setAttribute("userInputFlag", "FALSE");
        ext.setAttribute("transparentColorFlag", "FALSE");
        ext.setAttribute("delayTime", Integer.toString(delayCs));
        ext.setAttribute("transparentColorIndex", "0");
        IIOMetadataNode apps = node(root, "ApplicationExtensions");
        IIOMetadataNode app = new IIOMetadataNode("ApplicationExtension");
        app.setAttribute("applicationID", "NETSCAPE");
        app.setAttribute("authenticationCode", "2.0");
        app.setUserObject(new byte[] {1, 0, 0});
        apps.appendChild(app);
        meta.setFromTree(format, root);
        try (ImageOutputStream out = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(out);
            writer.prepareWriteSequence(null);
            for (BufferedImage f : frames) writer.writeToSequence(new IIOImage(f, null, meta), param);
            writer.endWriteSequence();
        }
        writer.dispose();
    }

    static IIOMetadataNode node(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++) if (root.item(i).getNodeName().equalsIgnoreCase(name)) return (IIOMetadataNode) root.item(i);
        IIOMetadataNode n = new IIOMetadataNode(name);
        root.appendChild(n);
        return n;
    }

    static BufferedImage image(int[] pix, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, w, h, pix, 0, w);
        return img;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "thief");
        dir.mkdirs();
        String only = args.length > 1 ? args[1] : "all";
        int frames = 36;
        if (only.equals("all") || only.equals("stills")) {
            int[] hero = new int[800 * 800];
            render(hero, 800, 0, 0, 800, model(2, true, 1.15), 32, 8, 3, .3);
            ImageIO.write(image(hero, 800, 800), "png", new File(dir, "thief_vagrant_hero.png"));
            int cell = 520;
            int[] gal = new int[cell * 3 * cell];
            for (int v = 0; v < 3; v++) render(gal, cell * 3, v * cell, 0, cell, model(v + 1, false, 0.6), 28 + v * 6, 8, 3, .25 + v * .1);
            ImageIO.write(image(gal, cell * 3, cell), "png", new File(dir, "thief_gallery.png"));
            System.out.println("stills");
        }
        if (only.equals("all") || only.equals("run")) {
            List<BufferedImage> run = new ArrayList<>();
            for (int f = 0; f < frames; f++) {
                int[] pix = new int[480 * 480];
                double ph = f * Math.PI * 2 / frames;
                render(pix, 480, 0, 0, 480, model(2, true, ph), 38 + 22 * Math.sin(ph), 8, 2, f / (double) frames);
                run.add(image(pix, 480, 480));
            }
            gif(new File(dir, "thief_run.gif"), run, 4);
            System.out.println("run");
        }
        if (only.equals("all") || only.equals("idle")) {
            List<BufferedImage> idle = new ArrayList<>();
            int cell = 380;
            for (int f = 0; f < 48; f++) {
                int[] pix = new int[cell * 3 * cell];
                double ph = f * Math.PI * 2 / 48;
                for (int v = 0; v < 3; v++) render(pix, cell * 3, v * cell, 0, cell, model(v + 1, false, ph), f * 360.0 / 48, 9, 2, f / 48.0);
                idle.add(image(pix, cell * 3, cell));
            }
            gif(new File(dir, "thief_idle_turntable.gif"), idle, 6);
            System.out.println("idle");
        }
        System.out.println("done");
    }
}
