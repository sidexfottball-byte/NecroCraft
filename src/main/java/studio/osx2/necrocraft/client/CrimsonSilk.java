package studio.osx2.necrocraft.client;
import studio.osx2.necrocraft.StitchSweep;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;

/** Client-only braided silk. Dimensions in model pixels. */
final class CrimsonSilk {
    static final int N=176;
    private static final double[] x=new double[N+1],y=x.clone(),z=x.clone(),shine=x.clone(),flutter=x.clone(),phase=x.clone();
    private static double smooth(double u){u=min(1,max(0,u));return u*u*(3-2*u);}
    private static double pulse(double u){return exp(-u*u);}
    private static boolean gold;
    private static double opacity=1;
    private static void color(double r,double g,double b){
        if(gold)glColor4d(1,.59+.41*g,.04+.34*b,opacity);
        else glColor4d(r,g,b,opacity);
    }
    static void draw(StitchSweep frame,int side,double end){
        gold=frame.high;
        double reach=frame.reach(side),t=frame.t,spin=frame.spin,angle=frame.angle,z0=frame.originZ(side);
        double dir=side==0?-1:1;
        double len=abs(end-z0)*reach;
        double tight=smooth(spin*1.6);
        double fire=t-.93-.23*side,kick=fire-.62;
        double flight=sin(PI*min(1,max(0,fire/.62)));
        double retract=smooth((t-6.89-side*.11)/.79);
        double snap=pulse((kick-.06)/.09);

        double swing=sin(5.1*t+side);
        for(int i=0;i<=N;i++){
            double q=(double)i/N,w=4*q*(1-q)*reach,d=len*q;
            x[i]=frame.bend(side,q);
            y[i]=frame.vertical(side,q);
            z[i]=z0+dir*d;
            phase[i]=dir*(d*.62+.37*sin(d*.21))+.65*swing;
            flutter[i]=w*(1-.66*tight)*(.76+.3*sin(7*t-8*q));
            shine[i]=max(pulse((t-1.79-q*.66-side*.17)/.12),
                max(.8*pulse((t-4.03-q*.65)/.105),pulse((t-6.20-(1-q)*.53)/.12)));
        }
        for(int i=0;i<=N;i++)shine[i]=max(shine[i],pulse((kick-(1.-(double)i/N)*.5)/.105));
        drawBraid(len,t,tight,reach);
        double bead=smooth(reach*12)*(1.02+.57*flight+.49*snap+.28*retract);
        knot(x[N],y[N],z[N],bead,flight+shine[N]);
        if(kick>0 && kick<.39){
            double age=kick/.39;
            for(int j=0;j<9;j++){
                double th=2*PI*j/9+.17;
                double rad=(3.4+j%3)*age;
                knot(cos(th)*rad,y[N]+sin(th)*rad+age*age*2.7,z[N]-dir*(rad+.85),.43*(1-age),1.);
            }
        }
        if(reach>.96){
            double spread=smooth((reach-.96)*25)*(.64+.36*smooth(kick/.12)+.21*snap);
            for(int v=0;v<6;v++){
                double theta=v*PI/3+.21;
                double ax=cos(theta)*5*spread,ay=sin(theta)*5*spread;
                double slope=abs(cos(angle))>abs(sin(angle))?tan(angle):-1/tan(angle);
                double az=ax*slope-dir*.22;
                glBegin(GL_TRIANGLE_STRIP);
                for(int k=0;k<=9;k++){
                    double u=k/9.,w=.24-.15*u;
                    color(1,.35+.45*u,.38+.39*u);
                    double zz=z[N]-dir*6*(1-u)*(1-u)+az*u;
                    glVertex3d(ax*u-w*sin(theta),y[N]+ay*u+w*cos(theta),zz);
                    glVertex3d(ax*u+w*sin(theta),y[N]+ay*u-w*cos(theta),zz);
                }
                glEnd();
            }
        }
        drawHalo(1);
    }
    private static void drawBraid(double len,double t,double tight,double reach){
        // Strands intertwine in model space. The outside filaments slacken between knots.
        for(int strand=0;strand<5;strand++){
            glBegin(GL_TRIANGLE_STRIP);
            for(int i=0;i<=N;i++){
                double q=(double)i/N,d=len*q;
                double ph=phase[i]+strand*2*PI/3;
                double r=.31-.055*tight;
                double a=x[i]+r*sin(ph), b=y[i]+r*cos(ph);
                double width=(strand==2?.172:.345)-.035*tight;
                double spec=.5+.5*cos(ph+.75),light=shine[i];
                if(strand>=3){
                    double s=strand==3?1:-1;
                    double lift=pow(sin(d*.098+.4*strand),2);
                    double loose=lift*flutter[i];
                    a=x[i]+s*(.41+loose*(.8+.51*sin(d*.19-t*4)));
                    b=y[i]+s*.4*cos(d*.19)+loose*(.53+s*.93*sin(d*.083+t*3));
                    width=.083+.028*lift;
                    color(1,.43+.23*spec+.32*light,.45+.25*spec+.3*light);
                }else if(strand==2)color(1,.47+.25*spec+.27*light,.39+.29*spec+.31*light);
                else if(strand==1)color(.62+.19*spec+.35*light,.035+.06*spec+.39*light,.13+.07*spec+.21*light);
                else color(1,.09+.13*spec+.6*light,.16+.12*spec+.31*light);
                width*=.72+.28*smooth(min(q,1-q)*18);
                // Square cross section with a second ribbon for edge-on views.
                glVertex3d(a-width,b-width,z[i]);glVertex3d(a+width,b+width,z[i]);
            }
            glEnd();
        }
        for(int pass=0;pass<2;pass++){
            glBegin(GL_TRIANGLE_STRIP);
            for(int i=0;i<=N;i++){
                double radius=.395-.055*tight+.12*shine[i];
                color(.85+.15*shine[i],.065+.36*shine[i],.16+.25*shine[i]);
                glVertex3d(x[i]-radius*pass,y[i]-radius*(1-pass),z[i]);
                glVertex3d(x[i]+radius*pass,y[i]+radius*(1-pass),z[i]);
            }
            glEnd();
        }
        // Tiny faceted knots spaced along the silk.
        for(int i=19;i<N-6;i+=31){
            double s=(.52+.22*shine[i])*reach;
            knot(x[i],y[i],z[i],s,shine[i]);
        }
    }
    private static void drawHalo(double opacity){
        glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE);glDisable(GL_ALPHA_TEST);glDepthMask(false);
        for(int p=0;p<2;p++)for(int j=1;j<=3;j++){
            glBegin(GL_TRIANGLE_STRIP);
            for(int i=0;i<=N;i++){
                double light=shine[i],r=.67+j*(.34+.5*light);
                glColor4d(1,gold?.68:.13+.24*light,.08,opacity*(.047+.135*light)/j);
                glVertex3d(x[i]-p*r,y[i]-(1-p)*r,z[i]);glVertex3d(x[i]+p*r,y[i]+(1-p)*r,z[i]);
            }
            glEnd();
        }
        glDepthMask(true);glEnable(GL_ALPHA_TEST);glDisable(GL_BLEND);
    }
    /** The same red braid as the Stitcher's sweep, between the lurker's tail and a roof block. */
    static void drawLift(double sx,double sy,double sz,double tx,double ty,double tz,double age,double fade,double slack){
        double dx=tx-sx,dy=ty-sy,dz=tz-sz;
        double len=sqrt(dx*dx+dy*dy+dz*dz)*16,t=age/20;
        double tight=smooth((age-3)/12),swing=sin(5.1*t);
        for(int i=0;i<=N;i++){
            double q=(double)i/N,d=len*q,w=sin(PI*q);
            x[i]=(dx*q+w*slack*sin(.4*age+2*q))*16;
            y[i]=-(dz*q+w*slack*cos(.4*age+2*q))*16;
            z[i]=dy*q*16;
            phase[i]=d*.62+.37*sin(d*.21)+.65*swing;
            flutter[i]=w*(1-.66*tight)*(.76+.3*sin(7*t-8*q));
            shine[i]=.33*pulse((q-.10-.62*t)/.095);
        }
        boolean wasGold=gold;
        gold=false;
        opacity=fade;
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glPushMatrix();
        try{
            glDisable(GL_LIGHTING);glDisable(GL_TEXTURE_2D);glDisable(GL_CULL_FACE);
            glTranslated(sx,sy,sz);
            glRotated(-90,1,0,0);
            glScaled(.0625,.0625,.0625);
            if(fade<.999){
                glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
                glDisable(GL_ALPHA_TEST);glDepthMask(false);
            }else{
                glDisable(GL_BLEND);glDepthMask(true);
            }
            drawBraid(len,t,tight,1);
            drawHalo(fade);
        }finally{
            glPopMatrix();glPopAttrib();
            gold=wasGold;
            opacity=1;
        }
    }
    static void knot(double x,double y,double z,double s,double light){
        for(int k=-1;k<=1;k+=2){
            glBegin(GL_TRIANGLE_FAN);color(1,.59+.38*light,.42+.45*light);glVertex3d(x,y,z+k*s*1.7);
            for(int i=0;i<=6;i++){
                double theta=i*PI/3;
                color(1,.28+.26*(1-cos(theta))+.31*light,.28+.19*(1-cos(theta))+.28*light);
                glVertex3d(x+s*sin(theta),y+s*cos(theta),z);
            }
            glEnd();
        }
    }
}
