package studio.osx2.necrocraft;

import net.minecraft.util.math.Vec3d;

/** The locked circular sweep about the actual ice peg, shared by collision, cues and the client trail. */
public final class WhiteTrapperArc {
    private WhiteTrapperArc() {}

    public static double sweep(Vec3d origin, Vec3d peg, Vec3d landing) {
        double a = Math.atan2(origin.z - peg.z, origin.x - peg.x);
        double b = Math.atan2(landing.z - peg.z, landing.x - peg.x);
        return Math.atan2(Math.sin(b - a), Math.cos(b - a));
    }

    /** At 0/1 this returns the exact physical origin/landing; only the real boss follows the arc. */
    public static Vec3d sample(Vec3d origin, Vec3d peg, Vec3d landing, double progress) {
        if (progress <= 0) return origin;
        if (progress >= 1) return landing;
        double a = Math.atan2(origin.z - peg.z, origin.x - peg.x);
        double r0 = Math.hypot(origin.x - peg.x, origin.z - peg.z);
        double r1 = Math.hypot(landing.x - peg.x, landing.z - peg.z);
        double phi = a + sweep(origin, peg, landing) * progress;
        double r = r0 + (r1 - r0) * progress;
        double lift = .86 * smooth(progress / .22) * (1 - smooth((progress - .70) / .30));
        return new Vec3d(peg.x + r * Math.cos(phi),
                origin.y + (landing.y - origin.y) * progress + lift,
                peg.z + r * Math.sin(phi));
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
