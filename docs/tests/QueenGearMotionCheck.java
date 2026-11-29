package studio.osx2.necrocraft.client;

public final class QueenGearMotionCheck {
    public static void main(String[] args) {
        check(QueenGearMotion.bladeRoll(0) == 0 && QueenGearMotion.bladeRoll(1) == 0);
        check(QueenGearMotion.bladeRoll(.32F) > 0 && QueenGearMotion.bladeRoll(.75F) < 0);
        for (int i=1; i<=1000; i++) {
            float a=(i-1)/1000F,b=i/1000F;
            check(Math.abs(QueenGearMotion.bladeRoll(b)-QueenGearMotion.bladeRoll(a)) < .003F);
        }
        check(QueenGearMotion.guardOut(1.4F,0) > QueenGearMotion.guardOut(.2F,0));
        for (int motif=0; motif<4; motif++) {
            float min=1, max=0;
            for (int i=0; i<2000; i++) {
                float t=i*.1F, pulse=QueenGearMotion.chestGlow(t,motif);
                min=Math.min(min,pulse); max=Math.max(max,pulse);
                check(Math.abs(pulse-QueenGearMotion.chestGlow(t+.1F,motif)) < .02F);
            }
            check(min>=.479F && min<.5F && max==1);
        }
        System.out.println("Blade swing continuity, shoulder articulation and four armor pulses verified");
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Unexpected gear animation curve");
    }
}
