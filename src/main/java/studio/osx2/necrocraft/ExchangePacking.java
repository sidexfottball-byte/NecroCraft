package studio.osx2.necrocraft;

final class ExchangePacking {
    private ExchangePacking() {}
    static int[] plan(int[] capacity,int remaining) {
        if(remaining<=0) return null;
        int[] result=new int[capacity.length];
        for(int i=0;i<capacity.length && remaining>0;i++) {
            result[i]=Math.min(Math.max(0,capacity[i]),remaining);
            remaining-=result[i];
        }
        return remaining==0?result:null;
    }
}
