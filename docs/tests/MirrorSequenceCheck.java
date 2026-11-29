import studio.osx2.necrocraft.MirrorSequence;

public final class MirrorSequenceCheck {
    private static void check(boolean condition) { if (!condition) throw new AssertionError("Mirror sequence"); }
    public static void main(String[] args) {
        int facets=0;
        for (int side : new int[]{-1,1,-1}) {
            check(MirrorSequence.pad(facets)==side);
            check(MirrorSequence.resolve(facets,false)==facets);
            facets=MirrorSequence.resolve(facets,true);
        }
        check(facets==MirrorSequence.FACETS && MirrorSequence.resolve(facets,true)==facets);
        check(MirrorSequence.onPad(.77,0) && !MirrorSequence.onPad(.78,0) && !MirrorSequence.onPad(0,1.9));
        double last=MirrorSequence.sweep(-MirrorSequence.WINDUP);
        for(double t=-MirrorSequence.WINDUP+.025;t<=MirrorSequence.AFTER;t+=.025) {
            double next=MirrorSequence.sweep(t);
            check(Double.isFinite(next) && next>=-1 && next<=.85 && Math.abs(next-last)<.016);
            last=next;
        }
        check(MirrorSequence.sweep(MirrorSequence.AFTER)==0);
        check(MirrorSequence.signal(MirrorSequence.WARN,0)==0);
        check(MirrorSequence.signal(MirrorSequence.WARN,MirrorSequence.WINDUP)==MirrorSequence.signal(MirrorSequence.IMPACT,0));
        check(MirrorSequence.signal(MirrorSequence.IMPACT,MirrorSequence.AFTER)==0);
        check(MirrorSequence.fragmentAge(MirrorSequence.IMPACT,MirrorSequence.AFTER,true)==MirrorSequence.fragmentAge(MirrorSequence.FINISH,0,true));
        check(MirrorSequence.fragmentAge(MirrorSequence.FINISH,MirrorSequence.OUTRO,true)==1);
        System.out.println("Mirror pads, three-facet progression, and continuous sub-tick strike curve verified.");
    }
}
