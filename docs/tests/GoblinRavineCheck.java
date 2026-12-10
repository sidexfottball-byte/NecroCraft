package studio.osx2.necrocraft;

import net.minecraft.init.Bootstrap;

/** Verifies terrain/bridge alignment and stability across positive and negative site coordinates. */
public final class GoblinRavineCheck {
    public static void main(String[] args) {
        Bootstrap.register();
        int n=0;
        for(long seed:new long[]{240,-1976,452119})
            for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++){
                int x=i*GoblinRavine.GRID, z=GoblinRavine.ANCHOR_Z+j*GoblinRavine.GRID;
                require(GoblinRavine.centerX(x)==x && GoblinRavine.centerZ(z)==z);
                require(GoblinRavine.cut(seed,x,z)==64);
                for(int s:new int[]{-1,1}){
                    require(GoblinRavine.cut(seed,x+s*14,z)==78);
                    require(GoblinRavine.cut(seed,x+s*26,z+4)==91);
                    require(GoblinRavine.cut(seed,x+s*34,z)>91);
                    for(int wing:new int[]{-1,1}){
                        require(GoblinRavine.cut(seed,x+s*26,z+wing*36)==91);
                        require(GoblinRavine.cut(seed,x+s*14,z+wing*45)==78);
                    }
                }
                n++;
            }
        java.util.Set<net.minecraft.block.state.IBlockState> palette=new java.util.HashSet<>();
        for(int z=-128;z<=128;z+=4)for(int y=74;y<=101;y++)palette.add(GoblinRavine.stratum(240,27,y,z,27));
        require(palette.size()==5);
        for(net.minecraft.block.state.IBlockState state:palette) {
            require(GoblinSlate.isSlate(state.getBlock()));
        }
        System.out.println("Passed "+n+" ravine/bridge alignments and "+palette.size()+" distinct strata.");
    }
    private static void require(boolean good){if(!good)throw new AssertionError("ravine / structure profile mismatch");}
}
