package studio.osx2.necrocraft;

import java.util.Random;

/**
 * The look of the Thunder rune's strikes, as plain geometry with no game classes. The game draws it every frame and
 * the preview tool draws the very same segments into GIFs, so what is shown is what the game does.
 * Three styles: a pillar with ground arcs, a chain link between two bodies, and a thin bolt out of the sky.
 */
final class ThunderShape {
    interface Sink { void ribbon(double x0, double y0, double z0, double x1, double y1, double z1, double half, int rgb, int alpha); }

    static final int PILLAR = 0, CHAIN = 1, BOLTS = 2, SKY = 3, LIFE = 14;
    private static final int GLOW = 0x8f6bff, MID = 0xb9a2ff, CORE = 0xf4f9ff;

    private ThunderShape() {}

    /** Brightness over the life of one strike: a flash, a held bolt, a flicker, a second stroke, then a fade. */
    static double envelope(double t) {
        if (t < 0 || t >= LIFE) return 0;
        if (t < .6) return t / .6;
        if (t < 4) return 1 - .18 * ((t - .6) / 3.4);
        if (t < 5.6) return .22 + .12 * Math.sin(t * 9);
        if (t < 8.2) return .95;
        return Math.max(0, (LIFE - t) / (LIFE - 8.2)) * .95;
    }

    private static double smooth(double f) {
        f = Math.max(0, Math.min(1, f));
        return f * f * (3 - 2 * f);
    }

    /**
     * {@code a} is the ground point (the start of a chain link), {@code b} the point in the sky (the end of a chain link).
     * {@code t} is the age in ticks.
     */
    static void build(int seed, int style, boolean plated, double ax, double ay, double az, double bx, double by, double bz, double t, Sink out) {
        double env = envelope(t);
        if (env < .01) return;
        int variant = (int) (t * .5);
        switch (style) {
            case CHAIN: link(seed, variant, plated, ax, ay, az, bx, by, bz, t, env, out); break;
            case SKY: sky(seed, variant, plated ? .095 : .07, ax, ay, az, bx, by, bz, t, env, out, 1.0); break;
            case BOLTS: bolt(seed, variant, plated, ax, ay, az, bx, by, bz, t, env, out); break;
            default: pillar(seed, variant, plated, ax, ay, az, bx, by, bz, t, env, out);
        }
    }

    // ------------------------------------------------------------------------------------------------ paths

    private static double[][] path(int seed, int variant, double fx, double fy, double fz, double tx, double ty, double tz, int steps, double jag) {
        Random r = new Random(seed * 7919L + 13), shimmer = new Random(seed * 31L + variant * 104729L + 5);
        double dx = tx - fx, dy = ty - fy, dz = tz - fz, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) len = 1e-6;
        double nx = dx / len, ny = dy / len, nz = dz / len;
        double hx = Math.abs(ny) > .95 ? 1 : 0, hy = Math.abs(ny) > .95 ? 0 : 1;
        double ux = ny * 0 - nz * hy, uy = nz * hx - nx * 0, uz = nx * hy - ny * hx;
        double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= ul; uy /= ul; uz /= ul;
        double vx = ny * uz - nz * uy, vy = nz * ux - nx * uz, vz = nx * uy - ny * ux;
        double[][] pts = new double[steps + 1][3];
        double ou = 0, ov = 0;
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps, taper = Math.min(1, Math.sin(Math.PI * f) * 2.2);
            ou = ou * .5 + (r.nextDouble() - .5) * jag;
            ov = ov * .5 + (r.nextDouble() - .5) * jag;
            double su = ou + (shimmer.nextDouble() - .5) * jag * .3, sv = ov + (shimmer.nextDouble() - .5) * jag * .3;
            pts[i][0] = fx + dx * f + (ux * su + vx * sv) * taper;
            pts[i][1] = fy + dy * f + (uy * su + vy * sv) * taper;
            pts[i][2] = fz + dz * f + (uz * su + vz * sv) * taper;
        }
        return pts;
    }

    private static void draw(Sink out, double[][] pts, double reach, double w, double env) {
        int n = pts.length - 1, last = (int) Math.ceil(n * Math.max(0, Math.min(1, reach)));
        for (int i = 0; i < last; i++) {
            double[] p = pts[i], q = pts[i + 1];
            out.ribbon(p[0], p[1], p[2], q[0], q[1], q[2], w * 2.8, GLOW, (int) (70 * env));
            out.ribbon(p[0], p[1], p[2], q[0], q[1], q[2], w * 1.6, MID, (int) (150 * env));
            out.ribbon(p[0], p[1], p[2], q[0], q[1], q[2], w * .7, CORE, (int) (255 * env));
        }
    }

    private static void sky(int seed, int variant, double w, double ax, double ay, double az, double bx, double by, double bz, double t,
                            double env, Sink out, double jagScale) {
        double len = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int steps = Math.max(5, (int) (len / 1.15));
        double[][] main = path(seed, variant, bx, by, bz, ax, ay, az, steps, .95 * jagScale);
        double reach = Math.min(1, t / 1.3);
        draw(out, main, reach, w, env);
        Random r = new Random(seed * 17L + 3);
        int branches = w > .09 ? 4 : 2;
        for (int j = 0; j < branches; j++) {
            int idx = 2 + r.nextInt(Math.max(1, steps - 4));
            if (reach * steps < idx || idx >= main.length) continue;
            double[] s = main[idx];
            double side = r.nextBoolean() ? 1 : -1, side2 = r.nextBoolean() ? 1 : -1;
            double ex = s[0] + side * (1.5 + r.nextDouble() * 2), ey = s[1] - (2 + r.nextDouble() * 2.5), ez = s[2] + side2 * (1 + r.nextDouble() * 2);
            draw(out, path(seed * 5 + j, variant, s[0], s[1], s[2], ex, ey, ez, 4, .5), Math.min(1, (t - .6) / 1.2), w * .5, env * .8);
        }
    }

    // ------------------------------------------------------------------------------------------------ styles

    private static void pillar(int seed, int variant, boolean plated, double ax, double ay, double az, double bx, double by, double bz,
                               double t, double env, Sink out) {
        sky(seed, variant, plated ? .2 : .14, ax, ay, az, bx, by, bz, t, env, out, 1.0);
        Random r = new Random(seed * 101L + 9);
        double radius = plated ? 2.8 : 2.0;
        // a column of light around the stroke, strongest in the flash
        if (t < 5) {
            double glow = (1 - t / 5) * env;
            out.ribbon(ax, ay + .1, az, ax, ay + 3.4, az, (plated ? .6 : .45), GLOW, (int) (60 * glow));
            out.ribbon(ax, ay + .1, az, ax, ay + 3.4, az, (plated ? .3 : .22), MID, (int) (95 * glow));
        }
        // arcs crawling over the ground
        int arcs = plated ? 9 : 6;
        double grow = Math.min(1, (t - .4) / 2.2), fade = env * Math.max(0, 1 - (t - .4) / 9.5);
        if (grow > 0 && fade > .02) for (int k = 0; k < arcs; k++) {
            double angle = Math.PI * 2 * k / arcs + (r.nextDouble() - .5) * .5, len = radius * (.72 + .28 * r.nextDouble());
            double[][] pts = path(seed * 13 + k, variant, ax, ay + .07, az, ax + Math.cos(angle) * len, ay + .07, az + Math.sin(angle) * len, 6, .45);
            draw(out, pts, grow, .05, fade);
        }
        // the shock ring
        if (t < 7) {
            double ring = radius * smooth(t / 4.5), a = env * (1 - t / 7);
            int n = 28;
            for (int i = 0; i < n; i++) {
                double u = Math.PI * 2 * i / n, v = Math.PI * 2 * (i + 1) / n;
                out.ribbon(ax + Math.cos(u) * ring, ay + .06, az + Math.sin(u) * ring, ax + Math.cos(v) * ring, ay + .06, az + Math.sin(v) * ring,
                        .045, MID, (int) (170 * a));
            }
        }
    }

    private static void link(int seed, int variant, boolean plated, double ax, double ay, double az, double bx, double by, double bz,
                             double t, double env, Sink out) {
        double dist = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int steps = Math.max(4, Math.min(14, (int) (dist / .55)));
        double w = plated ? .075 : .055, reach = Math.min(1, t / 1.0);
        draw(out, path(seed, variant, ax, ay, az, bx, by, bz, steps, .34), reach, w, env);
        draw(out, path(seed + 77, variant, ax, ay, az, bx, by, bz, steps, .5), reach, w * .55, env * .7);
        if (t < 4.5) {
            double a = (1 - t / 4.5) * env;
            star(out, ax, ay, az, plated ? .5 : .38, seed, a);
            star(out, bx, by, bz, plated ? .5 : .38, seed + 1, a);
        }
    }

    private static void star(Sink out, double x, double y, double z, double r, int seed, double a) {
        Random rr = new Random(seed * 53L + 1);
        for (int i = 0; i < 4; i++) {
            double dx = rr.nextDouble() - .5, dy = rr.nextDouble() - .5, dz = rr.nextDouble() - .5;
            double l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
            double len = r * (.6 + rr.nextDouble() * .5) / l;
            out.ribbon(x - dx * len, y - dy * len, z - dz * len, x + dx * len, y + dy * len, z + dz * len, .03, CORE, (int) (235 * a));
        }
    }

    private static void bolt(int seed, int variant, boolean plated, double ax, double ay, double az, double bx, double by, double bz,
                             double t, double env, Sink out) {
        sky(seed, variant, plated ? .062 : .045, ax, ay, az, bx, by, bz, t, env, out, .8);
        double radius = plated ? 1.25 : .9;
        if (t < 6) {
            double ring = radius * smooth(t / 3.5), a = env * (1 - t / 6);
            int n = 16;
            for (int i = 0; i < n; i++) {
                double u = Math.PI * 2 * i / n, v = Math.PI * 2 * (i + 1) / n;
                out.ribbon(ax + Math.cos(u) * ring, ay + .06, az + Math.sin(u) * ring, ax + Math.cos(v) * ring, ay + .06, az + Math.sin(v) * ring,
                        .032, MID, (int) (170 * a));
            }
        }
        Random r = new Random(seed * 211L + 4);
        double grow = Math.min(1, (t - .4) / 1.8), fade = env * Math.max(0, 1 - (t - .4) / 7);
        if (grow > 0 && fade > .02) for (int k = 0; k < 4; k++) {
            double angle = Math.PI * .5 * k + r.nextDouble();
            draw(out, path(seed * 3 + k, variant, ax, ay + .06, az, ax + Math.cos(angle) * radius * .85, ay + .06, az + Math.sin(angle) * radius * .85, 4, .25),
                    grow, .03, fade);
        }
    }
}