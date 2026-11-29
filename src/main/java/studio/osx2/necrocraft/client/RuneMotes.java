package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.PersonalSkill;

/** Small, deterministic client-side particle paths. No entities or tick packets. */
final class RuneMotes {
    interface Light { void mote(double x,double y,double z,double size,int color,float alpha); }
    private static final double TAU=2*Math.PI;
    private RuneMotes() {}

    static void draw(PersonalSkill skill,double age,int duration,Light out) {
        if (age<=0 || age>=duration) return;
        double end=RuneGeometry.smooth((duration-age)/Math.min(12,duration*.34));
        int count=skill==PersonalSkill.DOMAIN ? 18 : 14;
        for (int i=0;i<count;i++) {
            double t=age-i%7*.62;
            double life=Math.min(22,duration*.79)+i%4*1.1;
            double period=life+7+i%5;
            if (duration>=70 && t>0) t%=period;
            double p=t/life;
            if (p<=0 || p>=1) continue;
            double phase=RuneGeometry.smooth(p);
            float alpha=(float)(end*RuneGeometry.smooth(p/.21)*RuneGeometry.smooth((1-p)/.42));
            double a=i*2.39996323;
            double radius=.62, rise=.36, spin=.5, drift=.26;
            int color=skill.color&0xffffff;
            switch (skill) {
                case CIRCLE: radius=.70; drift=.31; rise=.45; color=i%2==0 ? 0xffd58f : 0xd097fa; break;
                case CLEANSE: radius=.34; drift=.82; rise=.55; spin=.18; color=i%2==0 ? 0xffefb6 : 0xf5ad52; break;
                case EXCHANGE: radius=.96; drift=-.64; rise=1.06; spin=1.85; break;
                case BLOOD: radius=.68; drift=.27; rise=.31; spin=.34; color=i%2==0 ? 0xff5166 : 0xffaa9e; break;
                case DOMAIN: radius=.83; drift=.16; rise=.19; spin=.39; color=i%2==0 ? 0xffe19c : 0xf3ac5c; break;
                case SLASH: a=.45+i*.162; radius=.61; drift=.66; rise=.18; spin=1.23; color=i%2==0 ? 0xe1f9ff : 0x82cbff; break;
                case DECOY: radius=.71; drift=-.26; rise=1.28; spin=-1.43; color=i%2==0 ? 0xc193f9 : 0x8162be; break;
                case KNIFE: radius=.96; drift=-.82; rise=.55; spin=.75; color=i%2==0 ? 0xf3beff : 0xa563f6; break;
                case STEP: a=(i%3-1)*.7+Math.PI; radius=.28; drift=.85; rise=.72; spin=.11; color=i%2==0 ? 0xc5dfff : 0x86a1fb; break;
            }
            double r=radius+drift*phase;
            double size=(skill==PersonalSkill.DOMAIN ? .016 : .031)*(.72+(i%5)*.12)*(.7+.3*alpha);
            point(out,a,p,r,rise,spin,size,color,alpha*.85F);
            if ((skill==PersonalSkill.SLASH || skill==PersonalSkill.EXCHANGE || skill==PersonalSkill.DECOY) && p>.09)
                point(out,a,p-.09,r-drift*.09,rise,spin,size*.61,color,alpha*.30F*(float)RuneGeometry.smooth((p-.09)/.10));
        }
    }

    private static void point(Light out,double angle,double p,double r,double rise,double spin,double size,int color,float alpha) {
        double a=angle+spin*p*TAU*.45;
        double h=.018+rise*p*(1-.33*p);
        out.mote(r*Math.cos(a),h,r*Math.sin(a),size,color,alpha);
    }
}
