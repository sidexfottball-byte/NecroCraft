package studio.osx2.necrocraft;

import java.util.*;

public final class RuneTemplePlacementCheck {
    private static void ok(boolean value) { if (!value) throw new AssertionError(); }
    private static long key(int x, int z) { return ((long)x << 32) | Integer.toUnsignedLong(z); }
    private static long key(RuneTemplePlacement.Candidate a) { return key(a.cx,a.cz); }
    public static void main(String[] args) {
        long[] seeds={0,1,-1,42,-932,Long.MIN_VALUE,Long.MAX_VALUE,48121643123L,-879616451412L};
        int[] cells={-1172,-1171,-99,-2,-1,0,1,2,101,1171,1172};
        Set<Integer> valid=new HashSet<>(Arrays.asList(4,5,6,7,8,9,12,15));
        Set<Long> positions=new HashSet<>();
        Set<Integer> runes=new HashSet<>();
        int count=0;
        for(long seed:seeds){
            Map<Long,Long> expected=new HashMap<>();
            for(int x:cells) for(int z:cells){
                int rune=RuneTemplePlacement.meta(seed,x,z);
                ok(valid.contains(rune));
                Set<Long> probes=new LinkedHashSet<>();
                RuneTemplePlacement.Candidate a=RuneTemplePlacement.pick(seed,x,z,(m,cx,cz)->{
                    ok(m==rune && probes.add(key(cx,cz)));
                    ok(RuneTemplePlacement.cellForChunk(cx)==x && RuneTemplePlacement.cellForChunk(cz)==z);
                    ok(RuneTemplePlacement.nearBand(cx) && RuneTemplePlacement.nearBand(cx+1));
                    ok(RuneTemplePlacement.nearBand(cz) && RuneTemplePlacement.nearBand(cz+1));
                    return 0;
                });
                ok(a!=null && probes.size()==80);
                expected.put(key(x,z),key(a));
                long dry=probes.stream().filter(p->p!=key(a)).findFirst().get();
                ok(key(RuneTemplePlacement.pick(seed,x,z,(m,cx,cz)->key(cx,cz)==dry?0:-1))==dry);
                ok(key(RuneTemplePlacement.pick(seed,x,z,(m,cx,cz)->key(cx,cz)==dry?5:0))==dry);
                ok(RuneTemplePlacement.pick(seed,x,z,(m,cx,cz)->-1)==null);
                if(x==0&&z==0){ positions.add(key(a));runes.add(a.meta); }
                count++;
            }
            for(int i=cells.length-1;i>=0;i--) for(int j=cells.length-1;j>=0;j--){
                int x=cells[i],z=cells[j];
                RuneTemplePlacement.Candidate a=RuneTemplePlacement.pick(seed,x,z,(m,cx,cz)->0);
                ok(key(a)==expected.get(key(x,z)));
                for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++){
                    if(dx==0&&dz==0)continue;
                    RuneTemplePlacement.Candidate b=RuneTemplePlacement.pick(seed,x+dx,z+dz,(m,cx,cz)->0);
                    ok(a.meta!=b.meta);
                    long gx=Math.max(0,16L*Math.abs(a.cx-b.cx)-31), gz=Math.max(0,16L*Math.abs(a.cz-b.cz)-31);
                    ok(gx*gx+gz*gz>=4_000_000L);
                }
            }
        }
        int gap=(RuneTemplePlacement.SIZE+RuneTemplePlacement.LOW-RuneTemplePlacement.HIGH)*16-31;
        ok(gap==2225 && positions.size()>=7 && runes.size()>=4);
        for(int c:new int[]{Integer.MIN_VALUE,-161,-160,-159,-1,0,1,159,160,Integer.MAX_VALUE}){
            long from=(long)RuneTemplePlacement.cellForChunk(c)*RuneTemplePlacement.SIZE;
            ok(from<=c&&c<from+RuneTemplePlacement.SIZE);
        }
        ok(!RuneTemplePlacement.nearBand(-91)&&RuneTemplePlacement.nearBand(-90));
        ok(RuneTemplePlacement.nearBand(-70)&&!RuneTemplePlacement.nearBand(-69));
        System.out.println("PASS: "+count+" seeded signed/border cells, 80 unique probes/cell, dry/null/priority, reversed cell order, adjacent rune exclusion, theoretical gap "+gap);
    }
}
