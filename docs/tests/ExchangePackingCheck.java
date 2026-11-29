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
        for(int reward:new int[]{2,4,12}) {
            purchase(new int[]{8,0,1},new int[]{0,0,0},reward,2,new int[]{0,0,reward});
            purchase(new int[]{8,0,1},new int[]{0,64,0},reward,0,new int[]{0,reward,0});
            purchase(new int[]{1,0,8},new int[]{0,0,0},reward,0,new int[]{reward,0,0});
            purchase(new int[]{8,0,4},new int[]{0,0,0},reward,0,null);
            purchase(new int[]{0,0,0},new int[]{64,0,0},reward,-1,null);
        }
        System.out.println("Verified "+cases+" packing scenarios plus payment-slot fallback and refusal for all three rewards.");
    }

    private static void purchase(int[] essence,int[] capacity,int reward,int slot,int[] placements) {
        int[] beforeEssence=essence.clone(), beforeCapacity=capacity.clone();
        ExchangePacking.Purchase p=ExchangePacking.purchase(essence,1,capacity,reward,64);
        if(p.paymentSlot!=slot || !Arrays.equals(p.placements,placements)) throw new AssertionError("Wrong payment or placement");
        if(!Arrays.equals(essence,beforeEssence) || !Arrays.equals(capacity,beforeCapacity)) throw new AssertionError("Purchase mutated inputs");
    }
}
