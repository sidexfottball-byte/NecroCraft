package studio.osx2.necrocraft;

import static studio.osx2.necrocraft.EchoVaultSequence.*;

public final class EchoVaultSequenceCheck {
    static void check(boolean ok) { if (!ok) throw new AssertionError("Echo vault"); }
    public static void main(String[] args) {
        int[] order={SUN,MOON,STAR};
        for (int s=0;s<COMPLETE;s++) for(int choice=SUN;choice<=MOON;choice++)
            check(press(s,choice)==(choice==order[s]?s+1:0));
        for(int s=0;s<=COMPLETE;s++) for(int seal=SUN;seal<=MOON;seal++) {
            boolean want=false;
            for(int i=0;i<s;i++) want|=order[i]==seal;
            check(lit(s,seal)==want);
            if(s==COMPLETE) check(press(s,seal)==COMPLETE);
        }
        check(press(1,ENTRY)==1 && press(1,EXIT)==1);
        int chosen=0;
        for(long p=-5000;p<5000;p++) {
            boolean a=selected(8123L,p);
            check(a==selected(8123L,p));
            if(a) chosen++;
        }
        check(chosen>3000 && chosen<3700);
        check(ease(-1)==0 && ease(0)==0 && ease(.5)==.5 && ease(1)==1 && ease(2)==1);
        System.out.println("Seal order, mistakes, completion lock, fade boundaries and stable rarity: verified; selected " + chosen + "/10000.");
    }
}
