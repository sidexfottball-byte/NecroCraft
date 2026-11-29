package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.PersonalSkill;

/** Stateless line art shared by the world renderer and the preview/test harness. */
final class RuneGeometry {
    private static final double TAU = Math.PI * 2;
    // Invented strokes, not characters borrowed from a real script.
    private static final int[][] GLYPHS = {{0,2,4,7,8,4,6}, {6,1,8,4,3}, {0,4,2,5,7,3},
            {6,3,1,5,8,7,4}, {0,6,4,8,2}, {7,1,2,4,6,7}, {6,0,4,2,8,5}};
    interface Ink { void line(double x, double z, double u, double v, int rgb, float opacity, double width); }

    private RuneGeometry() {}
    static double smooth(double t) { t = Math.max(0, Math.min(1,t)); return t*t*(3-2*t); }

    static void draw(PersonalSkill skill, double age, int duration, Ink ink) {
        double p=age/duration;
        if (p<=0 || p>=1) return;
        double intro=Math.min(17,duration*.54);
        double appear=smooth(age/(intro*.51)), fade=smooth((duration-age)/Math.min(18,duration*.36));
        float light=(float)(appear*fade);
        double trace=smooth(age/(intro*.70));
        double forms=smooth((age-intro*.19)/(intro*.66));
        float letters=(float)smooth((age-intro*.44)/(intro*.56));
        double rot=age*.023;
        int color=skill.color & 0xffffff;
        int gold=0xffcf80;
        double r=.51+.49*smooth(age/(intro*.89));
        switch (skill) {
            case CIRCLE:
                ring(ink,r,0,TAU*trace,64,color,light,.012);
                ring(ink,r*.84,0,-TAU*forms,64,gold,light*.86F,.010);
                polygon(ink,r*.64,3,-rot,forms,color,light*.84F);
                polygon(ink,r*.64,3,-rot+Math.PI,forms,gold,light*.76F);
                runes(ink,12,r*.92,rot*.40,gold,light*letters,age,0);
                break;
            case CLEANSE:
                double burst=smooth((p-.38)/.62);
                for (int i=0;i<8;i++) {
                    double a=i*TAU/8;
                    ring(ink,r*(.87+.31*burst),a+burst*.12,.65*trace*(1-.52*burst),9,gold,light,.020);
                    glyph(ink,i,a+.32,r*(.64+.48*burst),.10,gold,light*letters);
                }
                polygon(ink,r*.49,4,Math.PI/4,forms,0xffefa6,light);
                break;
            case EXCHANGE:
                ring(ink,r,.3-rot*1.9,TAU*.71*trace,44,color,light,.018);
                ring(ink,r*.78,Math.PI+rot*1.6,TAU*.71*forms,44,0xead1ff,light,.012);
                for(int i=0;i<3;i++) {
                    double a=rot+i*TAU/3;
                    if (forms>0) {
                        link(ink,.46,a-.36,.85,a,color,light*(float)forms,.026);
                        link(ink,.85,a,.58,a+.33,color,light*(float)forms,.026);
                    }
                }
                break;
            case BLOOD:
                r*=.87+.13*Math.sin(age*.23)*Math.sin(age*.23);
                ring(ink,r,rot,TAU*trace,60,color,light,.018);
                polygon(ink,r*.73,3,-rot,forms,0xff576a,light);
                runes(ink,3,r*.86,rot,0xffadb2,light*letters,age,3);
                break;
            case DOMAIN:
                ring(ink,r,0,TAU*trace,64,gold,light,.008);
                ring(ink,r*.93,0,-TAU*forms,64,color,light,.006);
                polygon(ink,r*.83,6,-rot*.75,forms,gold,light*.60F);
                runes(ink,12,r*.87,rot*.25,0xffe4af,light*letters,age,4);
                break;
            case SLASH:
                for (int i=0;i<3;i++) {
                    double head=rot+i*.29+p*1.35;
                    ring(ink,r*(.77+i*.12),head,(2.1-.24*i)*(i==0 ? trace : forms),28,i==0 ? 0xe7fcff : color,light*(1-.19F*i),.022-.004*i);
                }
                polygon(ink,r*.62,3,rot,forms,0xd2f1ff,light*.67F);
                break;
            case DECOY:
                for (int i=0;i<4;i++) ring(ink,r,rot+i*TAU/4,1.18*trace,16,color,light,.020);
                polygon(ink,r*.69,3,-rot,forms,0xc2a0fb,light);
                polygon(ink,r*.41,4,rot*.6,forms*letters,0x9678dd,light*.88F);
                runes(ink,6,r*.83,-rot*.46,0xe0bbff,light*letters,age,6);
                break;
            case KNIFE:
                for (int i=0;i<3;i++) {
                    double a=i*TAU/3+rot;
                    polygonAtShard(ink,a,1.04-.76*forms,color,light*(float)trace);
                }
                if (forms>0) {
                    ink.line(-.18,-.11,.65,0,0xf2dbff,light*(float)forms,.024);
                    ink.line(.65,0,-.18,.11,color,light*(float)forms,.018);
                    ink.line(-.18,.11,-.18,-.11,color,light*(float)forms,.018);
                }
                break;
            case STEP:
                for(int i=0;i<3;i++) {
                    double x=-.55+i*.43+p*.20;
                    float a=light*(float)trace*(.45F+i*.23F);
                    ink.line(x-.2,-.37,x+.09,0,color,a,.021);
                    ink.line(x+.09,0,x-.2,.37,color,a,.021);
                }
                break;
            case VOID_SENSE:
                for (int i=0;i<4;i++) ring(ink,r,rot+i*TAU/4,1.0*trace,15,color,light*.72F,.019);
                ring(ink,r*(.62+.14*Math.sin(age*.13)),.45-rot,TAU*forms*.78,44,0xfbe1ff,light*.52F,.016);
                for(int i=0;i<4;i++) {
                    double a=rot+i*TAU/4+.5;
                    link(ink,r*.74,a,r*.94,a,color,light*.71F,.014);
                }
                break;
        }
    }

    private static void polygonAtShard(Ink ink,double a,double r,int color,float alpha) {
        link(ink,r,a-.12,r+.19,a,color,alpha,.018);
        link(ink,r+.19,a,r,a+.12,color,alpha,.018);
        link(ink,r,a+.12,r,a-.12,color,alpha,.012);
    }

    private static void runes(Ink ink,int count,double r,double angle,int color,float light,double age,int offset) {
        for (int i=0;i<count;i++) {
            float glow=(float)(.60+.40*Math.pow(.5+.5*Math.cos(age*.20-i*.75),2));
            glyph(ink,i+offset,angle+TAU*i/count,r,count>8 ? .066 : .11,color,light*glow);
        }
    }
    private static void glyph(Ink ink,int id,double a,double r,double size,int color,float light) {
        if (light<=0) return;
        double c=Math.cos(a),s=Math.sin(a);
        int[] glyph=GLYPHS[id%GLYPHS.length];
        for (int j=1;j<glyph.length;j++) {
            int k=glyph[j-1],m=glyph[j];
            double x=(k%3-1)*size*.63,z=(k/3-1)*size;
            double u=(m%3-1)*size*.63,v=(m/3-1)*size;
            ink.line((r+z)*c-x*s,(r+z)*s+x*c,(r+v)*c-u*s,(r+v)*s+u*c,color,light,.011);
        }
    }
    private static void ring(Ink ink,double r,double a,double sweep,int steps,int col,float light,double width) {
        if (Math.abs(sweep)<1e-5 || light<=0) return;
        for(int i=0;i<steps;i++) link(ink,r,a+sweep*i/steps,r,a+sweep*(i+1)/steps,col,light,width);
    }
    private static void polygon(Ink ink,double r,int n,double a,double reveal,int col,float light) {
        for (int i=0;i<n;i++) {
            double f=Math.min(1,reveal*n-i);
            if (f<=0) break;
            double h=a+TAU*i/n,k=h+TAU/n;
            double x=r*Math.cos(h),z=r*Math.sin(h);
            ink.line(x,z,x+(r*Math.cos(k)-x)*f,z+(r*Math.sin(k)-z)*f,col,light,.013);
        }
    }
    private static void link(Ink ink,double r,double a,double q,double b,int col,float light,double width) {
        ink.line(r*Math.cos(a),r*Math.sin(a),q*Math.cos(b),q*Math.sin(b),col,light,width);
    }
}
