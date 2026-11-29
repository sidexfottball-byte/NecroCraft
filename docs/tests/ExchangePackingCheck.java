package studio.osx2.necrocraft;

import java.util.Arrays;

public final class ExchangePackingCheck {
    public static void main(String[] args) {
        int cases=0;
        for(int a=0;a<=16;a++) for(int b=0;b<=16;b++) for(int c=0;c<=16;c++) for(int n=1;n<=24;n++) {
            int[] slots={a,b,c};
            int[] plan=ExchangePacking.plan(slots,n);
            if(!Arrays.equals(slots,new int[]{a,b,c})) throw new AssertionError("Mutated input");
            if((plan!=null)!=(a+b+c>=n)) throw new AssertionError("Incorrect capacity");
            if(plan!=null) {
                if(Arrays.stream(plan).sum()!=n) throw new AssertionError("Incomplete delivery");
                for(int i=0;i<slots.length;i++) if(plan[i]<0 || plan[i]>slots[i]) throw new AssertionError("Slot overflow");
            }
            cases++;
        }
        if(ExchangePacking.plan(new int[]{0,64,0},12)[1]!=12 || ExchangePacking.plan(new int[]{0,0,0},12)!=null)
            throw new AssertionError("Freed payment slot or full inventory");
        System.out.println("Verified "+cases+" packing scenarios, including full inventory and a freed payment slot.");
    }
}
