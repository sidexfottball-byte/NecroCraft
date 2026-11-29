package studio.osx2.necrocraft;

import static studio.osx2.necrocraft.FinalSelection.*;
import static studio.osx2.necrocraft.TrialHallLayout.*;

public final class TrialHallCheck {
    private static void check(boolean ok,String msg) { if(!ok) throw new AssertionError(msg); }
    private static void point(int lane,int facing,double side,double depth) {
        if(facing==1) {double a=side;side=depth;depth=-a;}
        else if(facing==2) {side=-side;depth=-depth;}
        else if(facing==3) {double a=side;side=-depth;depth=a;}
        check(laneAt(x(lane)+.5+side,0,z(lane)+.5+depth)==lane,"point crossed a boundary");
    }
    public static void main(String[] args) {
        int[] cells=new int[LANES];
        for(int x=-HALF;x<HALF;x++) for(int z=-HALF;z<HALF;z++) {
            int lane=laneAt(x+.5,0,z+.5);
            check((lane<0)==divider(x,z),"divider disagrees with lane ownership");
            if(lane>=0) cells[lane]++;
        }
        int total=0;
        for(int lane=0;lane<LANES;lane++) {
            total+=cells[lane];
            for(int f=0;f<4;f++) {
                for(int role=START;role<=LAST;role++) point(lane,f,hallSide(role),hallDepth(role));
                for(int d:new int[]{-18,-15,-12,-5,0,3}) point(lane,f,0,d);
                for(int h=0;h<HAZARDS;h++) for(int t=0;t<LIMIT;t++) {
                    double s=hallShadowSide(h,t),d=hallShadowDepth(h);
                    check(inHallShadow(s,d,t) && !inHallShadow(s,d+SHADOW_RADIUS+.01,t),"hazard hit radius");
                    point(lane,f,s-SHADOW_RADIUS,d);point(lane,f,s+SHADOW_RADIUS,d);
                    for(int role=START;role<=LAST;role++)
                        check(!inHallShadow(hallSide(role),hallDepth(role),t),"a seal sits in a hazard");
                }
            }
        }
        check(total>=50*8*13,"usable area is below 50x the old trial area");
        check(laneAt(-20,-.01,20)==-1 && laneAt(20,HEIGHT,-20)==-1,"floor and roof are not part of play space");
        System.out.println("Trial halls: " + total + " usable floor blocks, four disjoint sectors; all rotations, fixtures and enlarged sweeps fit.");
    }
}
