package studio.osx2.necrocraft;

/** Server rules for the Void Queen's single-use bait window and locked counterattack. */
final class VoidAmbush {
    static final int WAIT=72, WARN=14;
    private static final double MIN_REAR_COS=.70, DODGE_RADIUS=2.25;
    final long expires;
    private boolean sprung;

    VoidAmbush(long now) { expires=now+WAIT; }
    boolean waiting(long now) { return !sprung && now<expires; }
    boolean spring(long now) {
        if(!waiting(now)) return false;
        sprung=true;
        return true;
    }
    static boolean behind(double dx,double dz,double rearX,double rearZ) {
        double distance=Math.hypot(dx,dz);
        return distance>=3.3 && distance<=4.85 && dx*rearX+dz*rearZ>=distance*MIN_REAR_COS;
    }
    static boolean withinMark(double dx,double dy,double dz) {
        return dx*dx+dz*dz<=DODGE_RADIUS*DODGE_RADIUS && Math.abs(dy)<=1.6;
    }
}
