package studio.osx2.necrocraft;
import java.util.ArrayList;
import java.util.List;
public final class RuneTempleLargeSpacingCheck {
    public static void main(String[] args){
        int theoretical=(RuneTemplePlacement.SIZE+RuneTemplePlacement.LOW-RuneTemplePlacement.HIGH)*16-63;
        if(theoretical!=2193||theoretical<2000)throw new AssertionError("Minimum physical edges");
        int n=0; double min=Double.MAX_VALUE;
        for(long seed:new long[]{0L,1L,123L,240L,-2186L,Long.MAX_VALUE,Long.MIN_VALUE}){
            List<RuneTemplePlacement.Candidate> p=new ArrayList<>();
            for(int x=-9;x<=9;x++)for(int z=-9;z<=9;z++){
                RuneTemplePlacement.Candidate a=RuneTemplePlacement.pick(seed,x,z,(m,cx,cz)->Math.floorMod(cx*13+cz*31+m,27));
                for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
                    if((dx!=0||dz!=0)&&a.meta==RuneTemplePlacement.meta(seed,x+dx,z+dz))throw new AssertionError("Neighbor rune");
                for(RuneTemplePlacement.Candidate b:p) {
                    double d=Math.hypot(Math.max(0,Math.abs(a.cx-b.cx)*16-63),Math.max(0,Math.abs(a.cz-b.cz)*16-63));
                    if(d<theoretical)throw new AssertionError(d);
                    min=Math.min(min,d);
                }
                p.add(a);n++;
            }
        }
        System.out.println("PASS "+n+" cells, adjacent including diagonals unique, nearest measured="+min+", guarantee="+theoretical);
    }
}
