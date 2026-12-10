package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.ChunkPrimer;

/** One tall open excavation with irregular ledges, plus lateral exploratory adits. */
final class GoblinRoyalCave {
    static final int FLOOR=15;
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    private GoblinRoyalCave(){}
    private static double fourth(double t){double q=t*t;return q*q;}
    private static double radius(int x,int z){
        double shift=2.2*Math.sin(z*.09)+.8*Math.sin(z*.25);
        return fourth((x-shift)/33.2)+fourth((z+4)/38.0);
    }
    static int roof(int x,int z){
        double r=radius(x,z);
        if(r>=1)return 0;
        double grain=2.6*Math.sin(x*.29+z*.13)+1.4*Math.sin(z*.27-x*.11);
        return (int)Math.round(58-14*r+grain);
    }
    static int floor(int x,int z){
        double r=radius(x,z);
        if(r>=.99)return 50;
        int lip=r>.86?11:r>.71?6:r>.53?3:r>.40?1:0;
        // Stepped exposed beds at the edge, with broad cut floor in the middle.
        return FLOOR+lip+(lip==0?0:(int)Math.round(Math.sin(x*.27+z*.16)));
    }
    private static double bay(int x,int z,int center){
        return fourth((x+1.9*Math.sin(z*.28))/23.5)+fourth((z-center)/17.0);
    }
    static void cut(ChunkPrimer p,int lx,int lz,long seed,int x,int z,int worldX,int worldZ,int upper,boolean south){
        if(upper<61)return; // keep at least five blocks under the river
        int roof=Math.min(upper-5,roof(x,z));
        double band=Math.min(bay(x,z,-38),south?bay(x,z,38):2);
        int floor=floor(x,z);
        if(band<1){
            int bayRoof=(int)Math.round(47-8*band+2.2*Math.sin(x*.32-z*.16));
            roof=Math.max(roof,Math.min(upper-5,bayRoof));
            int bayFloor=FLOOR+(band>.92?5:band>.76?2:0);
            if(floor>bayFloor)floor=bayFloor;
        }
        double outer=Math.min(radius(x,z),band);
        if(roof<=0){
            if(outer>1.58)return;
            for(int y=15;y<=43;y++){
                if(p.getBlockState(lx,y,lz).getBlock()!=Blocks.STONE)continue;
                IBlockState ore=GoblinVeins.choose(seed,worldX,y,worldZ);
                p.setBlockState(lx,y,lz,ore!=null?ore:GoblinRavine.stratum(seed,x+177,y,z-55,Math.abs(x)));
            }
            return;
        }
        for(int y=Math.min(floor,roof-2)-2;y<=roof+1;y++){
            IBlockState state=GoblinRavine.stratum(seed,x+177,y,z-55,Math.abs(x));
            if(y>floor&&y<roof)state=AIR;
            else {
                IBlockState ore=GoblinVeins.choose(seed,worldX,y,worldZ);
                if(ore!=null)state=ore;
            }
            p.setBlockState(lx,y,lz,state);
        }
    }
}
