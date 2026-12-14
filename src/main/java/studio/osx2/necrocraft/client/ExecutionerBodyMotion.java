package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.ExecutionerMotion;

/** Cosmetic effects. No change to world position, attack timing or damage. */
final class ExecutionerBodyMotion {
    private ExecutionerBodyMotion() {}

    static double armAge(int clip, double age, boolean planted) {
        return clip==ExecutionerMotion.JAMMED&&planted&&age<=30 ? 0 : age;
    }
    static double strain(double age) {
        return .62*pulse(age,4,10,15)+pulse(age,16,23,28)+.42*pulse(age,27,30.5,33);
    }
    static double release(double age) {return pulse(age,31.5,34.5,39.5);}
    private static double settle(double age) {return pulse(age,37,40,44);}
    private static double hold(double age) {
        return ExecutionerMotion.smooth(age/5)*(1-ExecutionerMotion.smooth((age-34)/10));
    }
    static double retreat(double age) {
        return 1.15*hold(age)+2.45*strain(age)+4.65*release(age)-.45*settle(age)-1.5*ExecutionerWeight.slip(age);
    }
    static double shoulderCompensation(double age) {
        return retreat(age)*(1-ExecutionerMotion.smooth((age-31)/5));
    }
    static double footCompensation(double age,int row) {
        return retreat(age)*(.20+.30*row)*(1-ExecutionerMotion.smooth((age-29)/7));
    }
    static double windup(int clip,double age) {
        return clip==ExecutionerMotion.EXECUTION?pulse(age,0,1.3,3)
                :clip==ExecutionerMotion.LUNGE?pulse(age,2,7.8,11):0;
    }
    static double whip(int clip,double age) {
        return clip==ExecutionerMotion.EXECUTION?pulse(age,2.7,4.1,5)
                :clip==ExecutionerMotion.LUNGE?pulse(age,10.4,12,13):0;
    }
    private static double pulse(double age,double start,double peak,double end) {
        if(age<=start||age>=end)return 0;
        return age<=peak?ExecutionerMotion.smooth((age-start)/(peak-start))
                :ExecutionerMotion.smooth((end-age)/(end-peak));
    }
}
