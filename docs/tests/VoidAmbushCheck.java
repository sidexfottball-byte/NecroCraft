package studio.osx2.necrocraft;

public final class VoidAmbushCheck {
    public static void main(String[] args) {
        for(int dt=0;dt<=VoidAmbush.WAIT+1;dt++) {
            VoidAmbush ambush=new VoidAmbush(100);
            boolean allowed=dt<VoidAmbush.WAIT;
            if(ambush.waiting(100+dt)!=allowed || ambush.spring(100+dt)!=allowed || ambush.spring(100+dt))
                throw new AssertionError("bait strike at " + dt);
        }
        for(int i=0;i<360;i++) {
            double angle=Math.toRadians(i),x=Math.cos(angle),z=Math.sin(angle);
            if(!VoidAmbush.behind(x*4.25,z*4.25,x,z) || VoidAmbush.behind(-x*4.25,-z*4.25,x,z)
                    || VoidAmbush.behind(-z*4.25,x*4.25,x,z) || VoidAmbush.behind(x*2,z*2,x,z))
                throw new AssertionError("rear arc at " + i);
        }
        if(!VoidAmbush.withinMark(2.25,1.6,0) || VoidAmbush.withinMark(2.26,0,0)
                || VoidAmbush.withinMark(0,1.61,0) || VoidAmbush.withinMark(2,0,2)) throw new AssertionError("locked dodge zone");
        System.out.println("Void ambush: single trigger, expiry, all 360 rear headings and dodge bounds verified.");
    }
}
