package studio.osx2.necrocraft;

import java.util.Random;

/**
 * The look of the other runes' effects as plain geometry (see {@link ThunderShape}). Every rune has a plain and a plated
 * version; the plate makes it bigger, denser and brighter. The game and the preview GIFs draw the same segments.
 */
final class RuneShapes {
    static final int FROST = 0, THORNS = 1, FLAME = 2, BLOOD = 3, SHADOW = 4, GREED = 5, RECOVERY = 6, FROST_SHARD = 7, THORN_CRACKS = 8;
    private static final int[] LIFE = {22, 22, 26, 22, 30, 24, 44, 9, 22};
    static final int KINDS = 9;

    private RuneShapes() {}

    static int life(int rune) { return LIFE[rune]; }

    private static double smooth(double f) {
        f = Math.max(0, Math.min(1, f));
        return f * f * (3 - 2 * f);
    }

    /** {@code a} is where it happens (a body's feet, a ground point, or the victim for Blood); {@code b} is Blood's owner. */
    static void build(int rune, boolean plated, int seed, double ax, double ay, double az, double bx, double by, double bz, double t, ThunderShape.Sink out) {
        if (t < 0 || t >= LIFE[rune]) return;
        switch (rune) {
            case FROST: frost(plated, seed, ax, ay, az, t, out); break;
            case FROST_SHARD: shard(ax, ay, az, t, out); break;
            case THORNS: thorns(plated, seed, ax, ay, az, t, true, out); break;
            case THORN_CRACKS: thorns(plated, seed, ax, ay, az, t, false, out); break;
            case FLAME: flame(plated, seed, ax, ay, az, t, out); break;
            case BLOOD: blood(plated, seed, ax, ay, az, bx, by, bz, t, out); break;
            case SHADOW: shadow(plated, seed, ax, ay, az, t, out); break;
            case GREED: greed(plated, seed, ax, ay, az, t, out); break;
            default: recovery(plated, seed, ax, ay, az, t, out);
        }
    }

    // ------------------------------------------------------------------------------------------------ helpers

    private static void seg(ThunderShape.Sink o, double[] p, double[] q, double w, int rgb, double alpha) {
        if (alpha < .02) return;
        o.ribbon(p[0], p[1], p[2], q[0], q[1], q[2], w, rgb, (int) Math.min(255, alpha * 255));
    }

    private static void ring(ThunderShape.Sink o, double cx, double cy, double cz, double r, int n, double w, int rgb, double alpha, double phase) {
        if (r < .02 || alpha < .02) return;
        for (int i = 0; i < n; i++) {
            double u = phase + Math.PI * 2 * i / n, v = phase + Math.PI * 2 * (i + 1) / n;
            seg(o, new double[]{cx + Math.cos(u) * r, cy, cz + Math.sin(u) * r}, new double[]{cx + Math.cos(v) * r, cy, cz + Math.sin(v) * r}, w, rgb, alpha);
        }
    }

    private static void sparkle(ThunderShape.Sink o, double x, double y, double z, double r, int rgb, double alpha) {
        if (alpha < .02 || r < .01) return;
        seg(o, new double[]{x - r, y, z}, new double[]{x + r, y, z}, r * .16, rgb, alpha);
        seg(o, new double[]{x, y - r, z}, new double[]{x, y + r, z}, r * .16, rgb, alpha);
        seg(o, new double[]{x, y, z - r}, new double[]{x, y, z + r}, r * .16, rgb, alpha);
    }

    /** A helix climbing from {@code y0}; {@code radius(u)} and {@code half(u)} shape it, {@code from..to} is the visible part. */
    private static void helix(ThunderShape.Sink o, double cx, double y0, double cz, double height, double r0, double r1, double turns, double phase,
                              double from, double to, double w, int glow, int body, int core, double alpha) {
        int steps = 18;
        for (int i = 0; i < steps; i++) {
            double u = from + (to - from) * i / steps, v = from + (to - from) * (i + 1) / steps;
            if (v <= u) continue;
            double[] p = hp(cx, y0, cz, height, r0, r1, turns, phase, u), q = hp(cx, y0, cz, height, r0, r1, turns, phase, v);
            double taper = Math.sin(Math.PI * Math.min(1, Math.max(0, (u + v) / 2)) * .92 + .1);
            seg(o, p, q, w * 2.4 * taper, glow, alpha * .3);
            seg(o, p, q, w * 1.3 * taper, body, alpha * .75);
            seg(o, p, q, w * .55 * taper, core, alpha);
        }
    }

    private static double[] hp(double cx, double y0, double cz, double h, double r0, double r1, double turns, double phase, double u) {
        double r = r0 + (r1 - r0) * u, a = phase + u * turns * Math.PI * 2;
        return new double[]{cx + Math.cos(a) * r, y0 + u * h, cz + Math.sin(a) * r};
    }

    private static double[][] jagged(Random r, double fx, double fy, double fz, double tx, double ty, double tz, int steps, double jag) {
        double[][] pts = new double[steps + 1][3];
        double dx = tx - fx, dz = tz - fz, len = Math.sqrt(dx * dx + dz * dz) + 1e-6, px = -dz / len, pz = dx / len, off = 0;
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps;
            off = off * .5 + (r.nextDouble() - .5) * jag;
            double taper = Math.min(1, Math.sin(Math.PI * f) * 2);
            pts[i][0] = fx + dx * f + px * off * taper;
            pts[i][1] = fy + (ty - fy) * f;
            pts[i][2] = fz + dz * f + pz * off * taper;
        }
        return pts;
    }

    // ------------------------------------------------------------------------------------------------ frost

    /** A stand-in for the game's falling icicle (the preview only). */
    private static void shard(double x, double y, double z, double t, ThunderShape.Sink o) {
        double fall = Math.min(1, t / 7.5), top = y + 3.4 * (1 - fall * fall) + .05;
        for (int i = 0; i < 5; i++) {
            double h0 = top + .9 - i * .2, h1 = top + .9 - (i + 1) * .2, w = .2 - i * .038;
            seg(o, new double[]{x, h0, z}, new double[]{x, h1, z}, w, i % 2 == 0 ? 0xbfefff : 0x7fd0f2, .95);
        }
    }

    private static void frost(boolean plated, int seed, double x, double y, double z, double t, ThunderShape.Sink o) {
        double open = smooth(t / 3.5), fade = 1 - smooth((t - 9) / 13), arm = (plated ? 1.35 : .95) * open, yy = y + .05;
        if (fade < .02) return;
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + .2;
            double ex = x + Math.cos(a) * arm, ez = z + Math.sin(a) * arm;
            seg(o, new double[]{x, yy, z}, new double[]{ex, yy, ez}, .035, 0x7fd0f2, fade * .45);
            seg(o, new double[]{x, yy, z}, new double[]{ex, yy, ez}, .02, 0xeaffff, fade);
            for (int s = 0; s < 2; s++) {
                double at = .45 + s * .25, bx = x + Math.cos(a) * arm * at, bz = z + Math.sin(a) * arm * at, bl = arm * (.3 - s * .1);
                for (int side = -1; side <= 1; side += 2) {
                    double ba = a + side * Math.PI / 3;
                    seg(o, new double[]{bx, yy, bz}, new double[]{bx + Math.cos(ba) * bl, yy, bz + Math.sin(ba) * bl}, .018, 0xcdf3ff, fade * .9);
                }
            }
            if (plated) {
                double ia = a + Math.PI / 6, il = arm * .55;
                seg(o, new double[]{x, yy, z}, new double[]{x + Math.cos(ia) * il, yy, z + Math.sin(ia) * il}, .016, 0xeaffff, fade * .85);
            }
        }
        ring(o, x, yy, z, arm * .85, 36, .02, 0x9fe3ff, fade * .6, 0);
        if (plated) ring(o, x, yy, z, arm * .45, 24, .016, 0xeaffff, fade * .6, .1);
        // cold mist rising off the ice
        Random r = new Random(seed * 31L + 7);
        int n = plated ? 10 : 6;
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * arm * .8, ph = r.nextDouble();
            double rise = ((t * .045 + ph) % 1.0) * (plated ? 1.2 : .8);
            double mx = x + Math.cos(a) * d, mz = z + Math.sin(a) * d;
            seg(o, new double[]{mx, y + .05 + rise, mz}, new double[]{mx, y + .2 + rise, mz}, .045, 0xdff7ff, fade * .35 * (1 - rise / 1.3));
        }
        if (plated) for (int i = 0; i < 8; i++) {
            double a = i * .785 + t * .05, d = arm * (.3 + .5 * ((i * 7) % 5) / 5.0);
            sparkle(o, x + Math.cos(a) * d, y + .15 + .6 * smooth(t / 12) * (1 + (i % 3) * .3), z + Math.sin(a) * d, .1, 0xffffff, fade * (.5 + .5 * Math.sin(t * .8 + i)));
        }
    }

    // ------------------------------------------------------------------------------------------------ thorns

    private static void thorns(boolean plated, int seed, double x, double y, double z, double t, boolean standing, ThunderShape.Sink o) {
        Random r = new Random(seed * 13L + 1);
        double radius = plated ? 4 : 3, grow = smooth(t / 4), fade = 1 - smooth((t - 12) / 9);
        int cracks = plated ? 12 : 7;
        if (fade < .02) return;
        for (int k = 0; k < cracks; k++) {
            double a = Math.PI * 2 * k / cracks + (r.nextDouble() - .5) * .4, len = radius * (.75 + .25 * r.nextDouble()) * grow;
            double[][] p = jagged(r, x, y + .05, z, x + Math.cos(a) * len, y + .05, z + Math.sin(a) * len, 7, .5);
            for (int i = 0; i < p.length - 1; i++) {
                seg(o, p[i], p[i + 1], .07, 0x7ed23c, fade * .35);
                seg(o, p[i], p[i + 1], .035, 0x1a120d, fade);
            }
        }
        ring(o, x, y + .05, z, radius * grow, 44, .045, 0x907d73, fade * .8, 0);
        // the thorns: tapered stone spikes standing up around the ring and through the middle (the game draws its own)
        int spikes = standing ? (plated ? 26 : 15) : 0;
        for (int i = 0; i < spikes; i++) {
            double a = i * 2.399963, d = (radius - .3) * Math.sqrt((i + .45) / spikes);
            double hgt = (.7 + (i % 5) * .3) * smooth((t - (i % 4) * .6) / 3.2) * fade * (plated ? 1.15 : 1);
            double px = x + Math.cos(a) * d, pz = z + Math.sin(a) * d;
            for (int s = 0; s < 4; s++) {
                double y0 = y + hgt * s / 4, y1 = y + hgt * (s + 1) / 4, w = .13 * (1 - s / 4.0);
                seg(o, new double[]{px, y0, pz}, new double[]{px, y1, pz}, w, s < 2 ? 0x3b3330 : 0x6b5f57, .95);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ flame

    private static void flame(boolean plated, int seed, double x, double y, double z, double t, ThunderShape.Sink o) {
        double fade = 1 - smooth((t - 17) / 9), grow = smooth(t / 5);
        if (fade < .02) return;
        int tongues = plated ? 5 : 3;
        for (int k = 0; k < tongues; k++) {
            double phase = k * Math.PI * 2 / tongues + t * .33;
            helix(o, x, y + .05, z, 1.95, .6, .22, .75, phase, 0, grow, .1, 0xd9360b, 0xff6a1f, plated ? 0xfff1b0 : 0xffd24a, fade);
        }
        ring(o, x, y + .06, z, (plated ? 1.15 : .85) + .06 * Math.sin(t * 1.3), 26, .05, 0xff7a1f, fade * .8, t * .1);
        if (plated) ring(o, x, y + .08, z, .55, 18, .04, 0xffd24a, fade * .8, -t * .12);
        Random r = new Random(seed * 17L + 5);
        int embers = plated ? 14 : 6;
        for (int i = 0; i < embers; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = .3 + r.nextDouble() * .7, ph = r.nextDouble();
            double rise = ((t * .05 + ph) % 1.0) * 2.1;
            double ex = x + Math.cos(a) * d + Math.sin(t * .3 + i) * .08, ez = z + Math.sin(a) * d;
            seg(o, new double[]{ex, y + rise, ez}, new double[]{ex, y + rise + .13, ez}, .028, i % 2 == 0 ? 0xffd24a : 0xff8a2a, fade * (1 - rise / 2.3));
        }
    }

    // ------------------------------------------------------------------------------------------------ blood

    private static void blood(boolean plated, int seed, double ax, double ay, double az, double bx, double by, double bz, double t, ThunderShape.Sink o) {
        double head = smooth(t / 9), tail = smooth((t - 4) / 12);
        double dx = bx - ax, dy = by - ay, dz = bz - az, len = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
        double px = -dz / len, pz = dx / len; // horizontal perpendicular
        int strands = plated ? 3 : 2;
        for (int k = 0; k < strands; k++) {
            int steps = 20;
            for (int i = 0; i < steps; i++) {
                double u = tail + (head - tail) * i / steps, v = tail + (head - tail) * (i + 1) / steps;
                if (v <= u) continue;
                double[] p = bp(ax, ay, az, dx, dy, dz, px, pz, u, t, k, strands, plated), q = bp(ax, ay, az, dx, dy, dz, px, pz, v, t, k, strands, plated);
                double edge = Math.sin(Math.PI * (i + .5) / steps);
                seg(o, p, q, (plated ? .105 : .075) * (.4 + .6 * edge), 0x8a1024, .5);
                seg(o, p, q, (plated ? .06 : .042) * (.4 + .6 * edge), 0xd8344f, .95);
            }
        }
        // drops that leave the thread and fall
        int drops = plated ? 9 : 5;
        for (int i = 0; i < drops; i++) {
            double u = head - (i + .5) / drops * (head - tail);
            if (u <= tail) continue;
            double[] c = bp(ax, ay, az, dx, dy, dz, px, pz, u, t, 0, 1, plated);
            double fall = ((t * .06 + i * .37) % 1.0) * .45;
            seg(o, new double[]{c[0], c[1] - fall, c[2]}, new double[]{c[0], c[1] - fall - .1, c[2]}, .022, 0xff5b6e, .8 * (1 - fall / .5));
        }
        if (t < 6) for (int k = 0; k < (plated ? 9 : 6); k++) {
            double a = k * Math.PI * 2 / (plated ? 9 : 6), s = smooth(t / 3) * (plated ? .75 : .55);
            seg(o, new double[]{ax + Math.cos(a) * .15, ay, az + Math.sin(a) * .15}, new double[]{ax + Math.cos(a) * s, ay + (k % 2) * .12, az + Math.sin(a) * s}, .03, 0xd8344f, 1 - t / 6);
        }
        if (t > 8) {
            double f = (t - 8) / 8;
            ring(o, bx, by - .2, bz, smooth(f) * (plated ? 1.1 : .8), 24, .04, 0xff6a7c, Math.max(0, 1 - f) * .9, 0);
            if (plated) ring(o, bx, by - .2, bz, smooth(f * .8) * .6, 20, .03, 0xffb0ba, Math.max(0, 1 - f) * .9, .2);
        }
    }

    private static double[] bp(double ax, double ay, double az, double dx, double dy, double dz, double px, double pz, double u, double t, int k, int n, boolean plated) {
        double sag = .45 * Math.sin(Math.PI * u), th = u * 6 * Math.PI + t * .4 + k * Math.PI * 2 / n, r = (plated ? .12 : .08) * Math.sin(Math.PI * u);
        return new double[]{ax + dx * u + px * Math.cos(th) * r, ay + dy * u + sag + Math.sin(th) * r, az + dz * u + pz * Math.cos(th) * r};
    }

    // ------------------------------------------------------------------------------------------------ shadow

    private static void shadow(boolean plated, int seed, double x, double y, double z, double t, ThunderShape.Sink o) {
        double fade = 1 - smooth((t - 20) / 10), grow = smooth(t / 8), implode = smooth((t - 14) / 8);
        if (fade < .02) return;
        int arms = plated ? 5 : 3;
        for (int k = 0; k < arms; k++) {
            double ph = k * Math.PI * 2 / arms + t * .22;
            helix(o, x, y + .05, z, (plated ? 3.1 : 2.4) * (1 - .3 * implode), 1.1 * (1 - .6 * implode), .25, 1.1, ph, 0, grow, .11, 0x2a0f4a, 0x7a3fd0, 0xc481ff, fade);
        }
        double rr = (plated ? 1.55 : 1.15) * (1 - .35 * implode);
        ring(o, x, y + .06, z, rr, 40, .05, 0x7a3fd0, fade * .9, t * .06);
        ring(o, x, y + .07, z, rr * .8, 32, .03, 0xc481ff, fade * .7, -t * .08);
        if (plated) ring(o, x, y + .08, z, rr * 1.25, 44, .03, 0x4a1f80, fade * .8, t * .04);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + t * .06;
            seg(o, new double[]{x + Math.cos(a) * rr * .8, y + .07, z + Math.sin(a) * rr * .8}, new double[]{x + Math.cos(a) * rr * 1.05, y + .07, z + Math.sin(a) * rr * 1.05}, .035, 0xc481ff, fade);
        }
        if (plated) for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 - t * .14, d = rr * (.55 + .2 * Math.sin(t * .2 + i)), h = .5 + (i % 3) * .5 + .4 * grow;
            seg(o, new double[]{x + Math.cos(a) * d, y + h, z + Math.sin(a) * d}, new double[]{x + Math.cos(a) * d, y + h + .45, z + Math.sin(a) * d}, .045, 0xc481ff, fade * .8);
        }
        // the column folds into the ground and a flash marks the end
        if (t > 16) {
            double f = (t - 16) / 6;
            sparkle(o, x, y + .5, z, .5 * Math.sin(Math.PI * Math.min(1, f)) * (plated ? 1.4 : 1), 0xe9d0ff, 1 - f * .6);
        }
    }

    // ------------------------------------------------------------------------------------------------ greed

    private static void greed(boolean plated, int seed, double x, double y, double z, double t, ThunderShape.Sink o) {
        double fade = 1 - smooth((t - 14) / 10), grow = smooth(t / 6);
        if (fade < .02) return;
        for (int k = 0; k < 2; k++)
            helix(o, x, y + .05, z, 1.5, .55, .12, 1.3, k * Math.PI + t * .3, 0, grow, .045, 0x0f7f45, k == 0 ? 0x2fd67a : 0xffd84a, k == 0 ? 0xc9ffe0 : 0xfff3b0, fade);
        ring(o, x, y + .06, z, .35 + .55 * smooth(t / 8), 22, .03, 0xffd84a, fade * (1 - smooth(t / 10)) , 0);
        if (plated) ring(o, x, y + .06, z, .2 + 1.0 * smooth((t - 2) / 8), 28, .03, 0x2fd67a, fade * (1 - smooth((t - 2) / 10)), .2);
        Random r = new Random(seed * 41L + 3);
        int glints = plated ? 9 : 4;
        for (int i = 0; i < glints; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = .3 + r.nextDouble() * .7, ph = r.nextDouble() * 8;
            double s = Math.max(0, Math.sin((t - ph) * .5)), rise = .3 + r.nextDouble() * 1.1;
            sparkle(o, x + Math.cos(a) * d, y + rise, z + Math.sin(a) * d, .13 * s * (plated ? 1.3 : 1), i % 2 == 0 ? 0xfff3b0 : 0xc9ffe0, fade * s);
        }
    }

    // ------------------------------------------------------------------------------------------------ recovery

    private static void recovery(boolean plated, int seed, double x, double y, double z, double t, ThunderShape.Sink o) {
        double open = smooth(t / 6), fade = 1 - smooth((t - 34) / 10), r = 3.5 * open; // the healing circle's real radius
        if (fade < .02) return;
        ring(o, x, y + .06, z, r, 56, .06, 0x54fabc, fade * .85, 0);
        ring(o, x, y + .07, z, r * .72, 44, .035, 0xb8ffe6, fade * .8, t * .03);
        if (plated) ring(o, x, y + .08, z, r * .4, 30, .03, 0xe6fff5, fade * .8, -t * .05);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + t * .03;
            seg(o, new double[]{x + Math.cos(a) * r * .72, y + .07, z + Math.sin(a) * r * .72}, new double[]{x + Math.cos(a) * r, y + .07, z + Math.sin(a) * r}, .04, 0xb8ffe6, fade);
        }
        // a cross glyph in the middle
        double c = r * .22;
        seg(o, new double[]{x - c, y + .07, z}, new double[]{x + c, y + .07, z}, .06, 0xb8ffe6, fade * open);
        seg(o, new double[]{x, y + .07, z - c}, new double[]{x, y + .07, z + c}, .06, 0xb8ffe6, fade * open);
        Random rr = new Random(seed * 23L + 9);
        int motes = plated ? 20 : 11;
        for (int i = 0; i < motes; i++) {
            double a = rr.nextDouble() * Math.PI * 2, d = Math.sqrt(rr.nextDouble()) * r * .95, ph = rr.nextDouble();
            double rise = ((t * .028 + ph) % 1.0) * 2.2;
            double mx = x + Math.cos(a) * d, mz = z + Math.sin(a) * d;
            seg(o, new double[]{mx, y + rise, mz}, new double[]{mx, y + rise + .22, mz}, .04, i % 3 == 0 ? 0xe6fff5 : 0x54fabc, fade * open * (1 - rise / 2.4));
        }
        if (plated) {
            double beam = fade * open * (.5 + .1 * Math.sin(t * .4));
            o.ribbon(x, y + .05, z, x, y + 3.2, z, .5, 0x54fabc, (int) (50 * beam));
            o.ribbon(x, y + .05, z, x, y + 3.2, z, .22, 0xe6fff5, (int) (90 * beam));
        }
    }
}