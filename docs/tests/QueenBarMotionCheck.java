package studio.osx2.necrocraft.client;

public final class QueenBarMotionCheck {
    private static void require(boolean ok) { if (!ok) throw new AssertionError("Boss bar motion"); }
    private static QueenBarMotion simulate(int fps) {
        QueenBarMotion m=new QueenBarMotion(1,0);
        m.update(.36,0);
        for(int i=1;i<=fps/2;i++) m.update(.36,(double)i/fps);
        return m;
    }
    public static void main(String[] args) {
        QueenBarMotion slow=simulate(30), fast=simulate(144);
        require(Math.abs(slow.fill()-fast.fill())<1e-6 && Math.abs(slow.trail()-fast.trail())<1e-6);
        QueenBarMotion m=new QueenBarMotion(1,0);
        m.update(.4,0);
        m.update(.4,.10);
        require(m.fill()<1 && m.fill()>.4 && m.trail()==1);
        m.update(.4,.20);
        require(m.trail()<1 && m.trail()>m.fill());
        m.update(.9,.25);
        require(m.fill()>.4 && m.trail()>=m.fill());
        m.update(4,2);
        require(m.fill()==1 && m.trail()==1);
        m.update(-1,4);
        require(m.fill()==0 && m.trail()==0);
        QueenBarMotion fx=new QueenBarMotion(.9,0);
        require(fx.entrance(0)==0 && fx.entrance(.18)==.5 && fx.entrance(.4)==1);
        fx.phase(1,0); require(fx.phaseGlow(.1)==0);
        fx.update(.4,.4); fx.phase(2,.4);
        require(fx.impact(.4)==1 && fx.impact(.6)<1 && fx.impact(.9)==0);
        require(fx.phaseGlow(.4)==0 && fx.phaseGlow(.5)>.8 && fx.phaseGlow(.9)<fx.phaseGlow(.5) && fx.phaseGlow(1.3)==0);
        fx.phase(2,1.3); require(fx.phaseGlow(1.4)==0);
        System.out.println("Boss fill and damage trail, entrance, impact, and phase flash verified.");
    }
}
