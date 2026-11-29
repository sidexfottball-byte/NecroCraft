package studio.osx2.necrocraft.client;

import java.util.Arrays;
import studio.osx2.necrocraft.SummonLayout;

public final class SummonWheelCheck {
    private static void check(boolean b) { if(!b) throw new AssertionError(); }
    private static long ms(long n) { return 1_000_000L*n; }
    public static void main(String[] args) {
        int[] layout=new int[SummonLayout.SLOTS];
        SummonLayout.assign(layout,0,17); SummonLayout.assign(layout,4,49);
        SummonLayout.assign(layout,4,17);
        check(Arrays.equals(layout,new int[]{49,0,0,0,17}));
        SummonLayout.assign(layout,1,17);
        SummonLayout.assign(layout,0,0);
        SummonLayout.assign(layout,-1,32); SummonLayout.assign(layout,5,32);
        check(Arrays.equals(layout,new int[]{0,17,0,0,0}));
        WheelMotion m=new WheelMotion(0);
        check(m.amount(0)==0 && Math.abs(m.amount(ms(115))-.5)<1e-9 && m.amount(ms(240))==1);
        m.close(ms(115));
        check(m.closing() && Math.abs(m.amount(ms(115))-.5)<1e-9);
        check(Math.abs(m.amount(ms(180))-.25)<1e-9 && m.done(ms(245)) && m.amount(ms(245))==0);
        m.select(4,5); double start=m.angle(0); m.select(0,5);
        double intermediate=m.angle(.04);
        check(intermediate>start && intermediate<2*Math.PI);
        check(Math.abs(m.angle(2)-2*Math.PI)<1e-9);
        WheelMotion a=new WheelMotion(0), b=new WheelMotion(0);
        a.select(0,5); b.select(0,5); a.select(1,5); b.select(1,5);
        double fast=0,slow=0;
        for(int i=0;i<6;i++) fast=a.angle(1.0/60);
        for(int i=0;i<3;i++) slow=b.angle(1.0/30);
        check(Math.abs(fast-slow)<1e-9);
        System.out.println("Summon slot swap/clear/bounds, wheel opening/closing, and shortest-path frame-independent selection passed.");
    }
}
