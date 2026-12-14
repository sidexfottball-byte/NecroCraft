package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.ExecutionerMotion;

/** Foot placement and follow-through are client-side only. */
final class ExecutionerWeight {
    private static final double UPPER=17,LOWER=21,SUPPORT_AT=3.0;
    private ExecutionerWeight(){}

    static double plant(double t){
        return ExecutionerMotion.smooth((t-1.6)/.85)*(1-ExecutionerMotion.smooth((t-3.65)/1.30));
    }
    static double carry(double t){return pulse(t,6.65,8.35,12.5)-.28*pulse(t,11,13,16.3);}
    static double armor(double t){return pulse(t,7.3,9.1,13.2)-.20*pulse(t,11.9,14,17);}
    static double slip(double t){return pulse(t,10.4,12.1,16.2);}
    static double step(double t,int row,boolean pivotSide){
        double start=3.35+row*.43+(pivotSide?.68:0);
        return pulse(t,start,start+1.32,start+3.15);
    }
    static double pulse(double t,double a,double b,double c){
        if(t<=a||t>=c)return 0;
        return t<=b?ExecutionerMotion.smooth((t-a)/(b-a)):1-ExecutionerMotion.smooth((t-b)/(c-b));
    }

    /** Matches ModelRenderer's Rz * Ry for the upper joint and Rz for the shin. */
    static double[] foot(int side,double yaw,double upper,double lower){
        double x0=side*(UPPER+LOWER*Math.cos(lower)),y0=side*LOWER*Math.sin(lower);
        double x=x0*Math.cos(yaw);
        return new double[]{x*Math.cos(upper)-y0*Math.sin(upper),
                x*Math.sin(upper)+y0*Math.cos(upper),-x0*Math.sin(yaw)};
    }
    static double[] solve(int side,double[] v){
        double x=v[0],y=v[1],z=v[2],d2=x*x+y*y+z*z;
        double lower=side*Math.acos(clamp((d2-UPPER*UPPER-LOWER*LOWER)/(2*UPPER*LOWER),-.95,.99));
        double x0=side*(UPPER+LOWER*Math.cos(lower)),y0=side*LOWER*Math.sin(lower);
        double yaw=Math.asin(clamp(-z/x0,-.999,.999));
        double upper=Math.atan2(y,x)-Math.atan2(y0,x0*Math.cos(yaw));
        return new double[]{yaw,Math.atan2(Math.sin(upper),Math.cos(upper)),lower};
    }
    static double[] localAnchor(int side,double age,boolean mirrored){
        double b=ExecutionerMotion.brace(ExecutionerMotion.SWEEP,SUPPORT_AT),pivot=side*11;
        double[] target=foot(side,side*(-.66+.13*b),side*(-.59+.17*b),side*(1.34-.17*b));
        double t=Math.toRadians((mirrored?-1:1)*(ExecutionerMotion.spin(ExecutionerMotion.SWEEP,age)
                -ExecutionerMotion.spin(ExecutionerMotion.SWEEP,SUPPORT_AT)));
        double x=target[0]+pivot,z=target[2]+10;
        target[1]=10.55;
        target[0]=x*Math.cos(t)-z*Math.sin(t)-pivot;
        target[2]=x*Math.sin(t)+z*Math.cos(t)-10;
        return target;
    }
    static double[] sweepLeg(int side,int row,double age,boolean mirrored,boolean support,double yaw,double upper,double lower){
        double w=support?plant(age):0;
        double lift=step(age,row,support)*(1-w);
        if(w<=0&&lift<=0)return new double[]{yaw,upper,lower};
        double[] v=foot(side,yaw,upper,lower);
        if(w>0){
            double[] pin=localAnchor(side,age,mirrored);
            for(int i=0;i<3;i++)v[i]+=(pin[i]-v[i])*w;
        }
        v[1]-=4.2*lift;
        v[2]+=side*(mirrored?-1:1)*3*lift;
        return solve(side,v);
    }
    /** Matches across the last sweep frame and idle's first frame. */
    static double blendIntoWalk(double age){
        return pulse(age,-3.3,-.25,4.7);
    }

    static double[] exitLeg(int side,int row,boolean leading,double age,double yaw,double upper,double lower){
        double blend=blendIntoWalk(age);
        if(blend<=0)return new double[]{yaw,upper,lower};
        double[] toe=foot(side,yaw,upper,lower);
        if(leading&&row==0){
            toe[1]-=3.0*pulse(age,-3.3,-.9,1.35);
            toe[2]-=4.4*blend;
        }else if(!leading&&row==2){
            toe[1]+=(10.55-toe[1])*blend;
            toe[2]+=1.7*blend;
        }else if(row==1){
            toe[1]-=1.6*pulse(age,-.1,2.1,4.7);
            toe[2]-=1.95*pulse(age,-.4,2.2,4.7);
        }
        return solve(side,toe);
    }
    private static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
}
