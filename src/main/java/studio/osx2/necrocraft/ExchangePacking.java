package studio.osx2.necrocraft;

final class ExchangePacking {
    private ExchangePacking() {}
    static int[] plan(int[] capacity,int remaining) {
        return plan(capacity,remaining,-1,0);
    }

    static Purchase purchase(int[] essence,int price,int[] capacity,int remaining,int emptyCapacity) {
        int first=-1, freesSlot=-1;
        for(int i=0;i<essence.length;i++) {
            if(essence[i]<price) continue;
            if(first<0) first=i;
            if(essence[i]==price) { freesSlot=i; break; }
        }
        if(first<0) return new Purchase(-1,null);
        int[] placements=plan(capacity,remaining,first,essence[first]==price?emptyCapacity:capacity[first]);
        if(placements==null && freesSlot>=0 && freesSlot!=first) {
            placements=plan(capacity,remaining,freesSlot,emptyCapacity);
            if(placements!=null) return new Purchase(freesSlot,placements);
        }
        return new Purchase(first,placements);
    }

    private static int[] plan(int[] capacity,int remaining,int paymentSlot,int paymentCapacity) {
        if(remaining<=0) return null;
        int[] result=new int[capacity.length];
        for(int i=0;i<capacity.length && remaining>0;i++) {
            result[i]=Math.min(Math.max(0,i==paymentSlot?paymentCapacity:capacity[i]),remaining);
            remaining-=result[i];
        }
        return remaining==0?result:null;
    }

    static final class Purchase {
        final int paymentSlot;
        final int[] placements;

        private Purchase(int paymentSlot,int[] placements) {
            this.paymentSlot=paymentSlot;
            this.placements=placements;
        }
    }
}
