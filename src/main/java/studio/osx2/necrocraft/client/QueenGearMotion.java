package studio.osx2.necrocraft.client;

/** Render-only curves; no changes to swing timing, hitboxes or equipment stats. */
final class QueenGearMotion {
    private QueenGearMotion() {}

    static float bladeRoll(float swing) {
        if (swing <= 0 || swing >= 1) return 0;
        double envelope = Math.sin(Math.PI * swing);
        return (float) (.30 * envelope * envelope * Math.cos(Math.PI * (swing - .12)));
    }

    static float guardOut(float armPitch, float age) {
        float lift = Math.min(1, Math.abs(armPitch) / 1.4F);
        lift = lift * lift * (3 - 2 * lift);
        return .13F * lift + .014F * (float) Math.sin(age * .15F);
    }

    static float chestGlow(float age, int motif) {
        double wave = .5 + .5 * Math.cos(age * (.14 + .022 * motif));
        return (float) (.48 + .52 * wave * wave);
    }
}
