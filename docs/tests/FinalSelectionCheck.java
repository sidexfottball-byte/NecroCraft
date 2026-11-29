import static studio.osx2.necrocraft.FinalSelection.*;

public final class FinalSelectionCheck {
    private static void require(boolean ok) { if(!ok) throw new AssertionError("Final Selection invariant"); }
    public static void main(String[] args) {
        for(int s=0;s<=READY;s++) for(int role=START-1;role<=LAST+1;role++)
            require(advance(s,role)==(s<READY && role==FIRST+s?s+1:s));
        require(seconds(LIMIT)==45 && seconds(LIMIT-LOSS)==43 && seconds(1)==1 && seconds(0)==0);
        for(double t=0;t<LIMIT;t+=.25) {
            for(int lane=0;lane<HAZARDS;lane++) {
                double x=shadowSide(lane,t), z=shadowDepth(lane);
                require(inHall(x-SHADOW_RADIUS,z,0) && inHall(x+SHADOW_RADIUS,z,0));
                require(inShadow(x,z,t) && !inShadow(x,z+.9,t));
                require(Math.abs(shadowSide(lane,t+.25)-x)<.037);
            }
            for(int role=START;role<=LAST;role++) {
                require(inHall(side(role),depth(role),0));
                require(!inShadow(side(role),depth(role),t));
            }
        }
        require(!inHall(-4,0,0) && !inHall(0,7,0) && !inHall(0,0,6));
        if(args.length>0) {
            for(int role=START;role<=LAST;role++) System.out.printf(java.util.Locale.ROOT,"%d,%d,%d%n",role,side(role),depth(role));
            for(int tick:new int[]{20,110,225}) for(int lane=0;lane<HAZARDS;lane++)
                System.out.printf(java.util.Locale.ROOT,"%d,%.6f,%.6f%n",tick,shadowSide(lane,tick),shadowDepth(lane));
        } else System.out.println("Final Selection: order, timer, sweep continuity, collision and safe station centers verified.");
    }
}
