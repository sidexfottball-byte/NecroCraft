package studio.osx2.necrocraft;

/** Shared geometry, in blocks relative to the saved hall origin. */
final class TrialHallLayout {
    static final int HALF=40, HEIGHT=8, LANES=4;
    static int x(int lane) { return (lane&1)==0?-20:20; }
    static int z(int lane) { return (lane&2)==0?-20:20; }
    static boolean contains(double x,double y,double z) {
        return x>=-HALF && x<HALF && z>=-HALF && z<HALF && y>=-1 && y<HEIGHT+1;
    }
    static int laneAt(double x,double y,double z) {
        if (!contains(x,y,z) || x<-39 || x>=39 || z<-39 || z>=39 || y<0 || y>=HEIGHT
                || x>=0 && x<1 || z>=0 && z<1) return -1;
        return (x>=1?1:0) | (z>=1?2:0);
    }
    static boolean divider(int x,int z) { return x==-HALF || z==-HALF || x==HALF-1 || z==HALF-1 || x==0 || z==0; }
    private TrialHallLayout() {}
}
