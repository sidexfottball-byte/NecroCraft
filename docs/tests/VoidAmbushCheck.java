package studio.osx2.necrocraft;

import java.util.List;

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
        for(int i=0;i<360;i++) {
            double a=Math.toRadians(i);
            double hx=Math.floor(Math.cos(a+Math.PI/2)*10)+.5,hz=Math.floor(Math.sin(a+Math.PI/2)*10)+.5;
            List<double[]> spots=VoidAmbush.arrange(a,(dx,dz)->{
                double x=Math.floor(dx+.2)+.5,z=Math.floor(dz+.8)+.5;
                return Math.abs(x)<=9.25 && Math.abs(z)<=9.25 && VoidAmbush.separated(x-hx,z-hz)?new double[]{x,z}:null;
            },p->p[0],p->p[1]);
            if(spots.size()!=5) throw new AssertionError("five open-arena spots at "+i+": "+spots.size());
            for(int j=0;j<spots.size();j++) for(int k=0;k<j;k++)
                if(!VoidAmbush.separated(spots.get(j)[0]-spots.get(k)[0],spots.get(j)[1]-spots.get(k)[1]))
                    throw new AssertionError("overlapping spots");
        }
        if(!VoidAmbush.<double[]>arrange(0,(dx,dz)->null,p->p[0],p->p[1]).isEmpty()) throw new AssertionError("blocked arena");
        List<double[]> one=VoidAmbush.arrange(0,(dx,dz)->new double[]{3,4},p->p[0],p->p[1]);
        if(one.size()!=1) throw new AssertionError("duplicate position");
        System.out.println("Void ambush: five safe open-arena spots at all 360 angles, blocked layouts, single trigger, expiry, rear arc and dodge bounds verified.");
    }
}
