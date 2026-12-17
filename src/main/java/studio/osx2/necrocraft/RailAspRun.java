package studio.osx2.necrocraft;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** The track bed is a long oval with actual rounded, slowly banked turns. The controller still sweeps real collision boxes. */
final class RailAspRun {
    private static final double LOW=65.0,HIGH=101.55,R=4.10,LONG=HIGH-LOW,
            BEND=Math.PI*R, LOOP=2*(LONG+BEND);
    private final double centre,y;
    private double along, entryX, entryZ, entered;
    private int direction;

    RailAspRun(Vec3d origin){
        centre=RailAspStation.centre(origin.x);
        y=origin.y;
        boolean left=origin.x<centre;
        double z=MathHelper.clamp(origin.z,LOW,HIGH);
        boolean towardNorth=z<=(LOW+HIGH)*.5;
        direction=left==towardNorth?1:-1;
        along=left?z-LOW:LONG+BEND+HIGH-z;
        enter(origin);
    }

    private void enter(Vec3d actual){
        Vec3d track=track(along);
        entryX=actual.x-track.x;entryZ=actual.z-track.z;
        entered=0;
    }
    void turnBack(Vec3d actual){direction=-direction;enter(actual);}

    private Vec3d track(double s){
        s-=Math.floor(s/LOOP)*LOOP;
        if(s<LONG)return new Vec3d(centre-R,y,LOW+s);
        s-=LONG;
        if(s<BEND){double a=s/R;return new Vec3d(centre-R*Math.cos(a),y,HIGH+R*Math.sin(a));}
        s-=BEND;
        if(s<LONG)return new Vec3d(centre+R,y,HIGH-s);
        double a=(s-LONG)/R;
        return new Vec3d(centre+R*Math.cos(a),y,LOW-R*Math.sin(a));
    }

    Vec3d lookAhead(double advance){
        Vec3d track=track(along+direction*advance);
        double entry=1-RailAspPose.smooth((entered+advance)/11.5);
        // Joining the track is a blend from the actual collision-safe position, not a jump to a rail.
        return track.addVector(entryX*entry,0,entryZ*entry);
    }

    int cue(){
        Vec3d a=track(along+direction*.3),b=track(along+direction*2.7),c=track(along+direction*7.6);
        float h=EntityRailAsp.heading(b.x-a.x,b.z-a.z);
        double d=MathHelper.wrapDegrees(EntityRailAsp.heading(c.x-b.x,c.z-b.z)-h);
        return Math.abs(d)>8?(d>0?1:-1):0;
    }
    double speed(double age){return (.48+.94*RailAspPose.smooth(age/10.5))*(cue()==0?1:.73);}
    void advance(double distance){along+=direction*distance;entered+=distance;}
}
