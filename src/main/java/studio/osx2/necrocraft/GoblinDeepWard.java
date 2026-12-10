package studio.osx2.necrocraft;

import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockRail;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;

/** The disused quarry the goblins moved into: two levels, timber sets, tracks and loading bays. */
final class GoblinDeepWard {
    interface Sink { void put(int x,int y,int z,IBlockState s); }
    static final int KING_X=21, KING_Y=17, KING_Z=23;
    private static final IBlockState SLATE=GoblinRavine.DARK_SLATE;
    private static final IBlockState RUBBLE=GoblinRavine.SCREE;
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    private static final IBlockState WOOD=Blocks.LOG2.getStateFromMeta(1);
    private static final IBlockState X=WOOD.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.X);
    private static final IBlockState Z=WOOD.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.Z);
    private static final IBlockState BOARD=Blocks.PLANKS.getStateFromMeta(5);
    private static final IBlockState LIGHT_BOARD=Blocks.PLANKS.getStateFromMeta(1);
    private static final IBlockState RAIL=Blocks.DARK_OAK_FENCE.getDefaultState();
    private static final IBlockState TORCH=Blocks.TORCH.getDefaultState();
    private static final IBlockState IRON=Blocks.IRON_BARS.getDefaultState();
    private static final IBlockState CHAIN=GoblinChain.axis(EnumFacing.Axis.Y);
    private static final IBlockState LEAF=Blocks.LEAVES2.getStateFromMeta(1)
      .withProperty(BlockLeaves.DECAYABLE,false).withProperty(BlockLeaves.CHECK_DECAY,false);
    private static final IBlockState STEP=Blocks.DARK_OAK_STAIRS.getDefaultState()
      .withProperty(BlockStairs.FACING,EnumFacing.NORTH);
    private final Sink sink;
    private GoblinDeepWard(Sink sink){this.sink=sink;}
    static void build(Sink sink){
        GoblinDeepWard mine=new GoblinDeepWard(sink);
        mine.trackBed();
        mine.adit(-1,-18,16,30);
        mine.adit(1,-12,16,31);
        mine.adit(-1,23,16,32);
        mine.buttress(-23,-21);
        mine.buttress(24,-14);
        mine.buttress(-25,22);
        mine.buttress(25,26);
        mine.oreDeck();
        mine.catwalk();
        mine.lowerStair();
        mine.roots(-24,-2,1);
        mine.roots(24,12,-1);
        mine.roots(-22,29,1);
    }
    private void p(int x,int y,int z,IBlockState s){sink.put(x,y,z,s);}
    private void box(int a,int b,int c,int d,int e,int f,IBlockState s){
        for(int x=a;x<=d;x++)for(int y=b;y<=e;y++)for(int z=c;z<=f;z++)p(x,y,z,s);
    }
    private void trackBed(){
        // Real flat rail beds and a loop around the loading deck. The older eastern line ends in rubble.
        for(int z=-29;z<=28;z++){
            for(int x=-4;x<=13;x++){
                p(x,15,z,z%4==0&&x%3==0?RUBBLE:SLATE);
                if(x>=0&&x<=12)for(int y=16;y<=18;y++)p(x,y,z,AIR);
            }
            for(int x:new int[]{3,10}){
                if(z>=-27&&(x==3||z>=-15))rail(x,16,z,BlockRailBase.EnumRailDirection.NORTH_SOUTH);
                else if(x==10&&z==-17)p(x,16,z,RUBBLE);
                if((z+30)%7==0){
                    p(x-2,16,z,RAIL);
                    p(x-2,17,z,TORCH);
                }
            }
        }
        rail(3,16,28,BlockRailBase.EnumRailDirection.NORTH_EAST);
        for(int x=4;x<10;x++)rail(x,16,28,BlockRailBase.EnumRailDirection.EAST_WEST);
        rail(10,16,28,BlockRailBase.EnumRailDirection.NORTH_WEST);
        for(int z:new int[]{-24,-10,5,20,27}){
            for(int x:new int[]{-8,15}){
                p(x,15,z,SLATE);
                p(x,16,z,RAIL);p(x,17,z,TORCH);
            }
        }
        for(int x:new int[]{3,10}){
            int z=x==3?-28:-16;
            p(x,16,z,X);p(x,17,z,Blocks.COBBLESTONE_WALL.getDefaultState());
        }
    }
    private void rail(int x,int y,int z,BlockRailBase.EnumRailDirection direction){
        p(x,y,z,Blocks.RAIL.getDefaultState().withProperty(BlockRail.SHAPE,direction));
    }
    private void adit(int sign,int z,int y,int end){
        // Narrow workings cut at right angles to the big trench; each has shoring and old sleepers.
        for(int r=15;r<=end;r++){
            int x=sign*r;
            for(int dz=-2;dz<=2;dz++){
                p(x,y-1,z+dz,dz==0&&r%2==0?Z:SLATE);
                for(int h=0;h<=3;h++)p(x,y+h,z+dz,AIR);
                if(r%5==1){
                    if(Math.abs(dz)==2)for(int h=0;h<=3;h++)p(x,y+h,z+dz,WOOD);
                    p(x,y+4,z+dz,Z);
                }
            }
            if(r<end)rail(x,y,z,BlockRailBase.EnumRailDirection.EAST_WEST);
            if(r%6==4){p(x,y,z+1,RAIL);p(x,y+1,z+1,TORCH);}
        }
        for(int dz=-2;dz<=2;dz++)for(int h=0;h<3;h++)
            if((dz+3)*2+h<10)p(sign*end,y+h,z+dz,RUBBLE);
    }
    private void buttress(int x,int z){
        int inward=x<0?1:-1;
        // Asymmetric timber sets anchored in the stepped slate, not polished arches.
        for(int dz:new int[]{0,3}){
            int zz=z+dz;
            for(int xx:new int[]{x,x+5*inward}){
                for(int y=16;y<=31;y++)p(xx,y,zz,WOOD);
                for(int y:new int[]{18,24,30})p(xx,y,zz,GoblinRig.part(GoblinRig.Kind.CROSSHEAD));
            }
            for(int d=0;d<=6;d++)p(x+d*inward,32,zz,X);
            for(int h=0;h<4;h++)p(x+(h+1)*inward,26+h,zz,WOOD);
        }
        for(int dz=0;dz<=3;dz++)p(x+5*inward,31,z+dz,Z);
        p(x+6*inward,31,z+1,GoblinRig.part(GoblinRig.Kind.TACKLE));
        for(int y=24;y<=30;y++)p(x+6*inward,y,z+1,CHAIN);
        p(x+6*inward,23,z+1,IRON);
    }
    private void catwalk(){
        // First overlook above the excavation. A span over the rails, with a mining ladder near its far end.
        box(-15,33,-4,23,33,3,BOARD);
        for(int x=-15;x<=23;x++){
            if(x%6==0)for(int z=-5;z<=4;z++)p(x,32,z,Z);
            for(int z:new int[]{-4,3})if(x!=-14&&x!=-13&&x!=-12){
                p(x,34,z,RAIL);
                if(x%6==0)p(x,35,z,TORCH);
            }
        }
        for(int x:new int[]{-15,22})for(int z:new int[]{-4,3})
            for(int y=17;y<=32;y++)p(x,y,z,WOOD);
        for(int y=17;y<=35;y++){
            p(23,y,0,WOOD);
            p(22,y,0,Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING,EnumFacing.WEST));
            if(y<34)for(int xx=20;xx<=21;xx++)p(xx,y,0,AIR);
        }
        for(int x=19;x<=24;x++)for(int z=-2;z<=2;z++)p(x,16,z,BOARD);
        p(23,36,0,TORCH);
        p(0,43,2,X); // socket for the overhead pulley
        p(0,42,2,GoblinRig.part(GoblinRig.Kind.TACKLE));
        for(int y=36;y<=41;y++)p(0,y,2,CHAIN);
    }
    private void lowerStair(){
        for(int i=1;i<=17;i++){
            int z=3+i,y=33-i;
            for(int x=-14;x<=-12;x++){
                p(x,y-1,z,SLATE);p(x,y,z,STEP);
                for(int k=1;k<=4;k++)p(x,y+k,z,AIR);
            }
            for(int x:new int[]{-15,-11}){
                p(x,y,z,X);p(x,y+1,z,RAIL);
                if(i%4==1)p(x,y+2,z,TORCH);
                if(i%4==1)for(int k=16;k<y;k++)p(x,k,z,WOOD);
            }
        }
        for(int x=-14;x<=-4;x++)for(int z=21;z<=24;z++){
            p(x,16,z,(x%3==0?LIGHT_BOARD:BOARD));
            for(int y=17;y<=20;y++)p(x,y,z,AIR);
        }
    }
    private void oreDeck(){
        // The goblin king occupies a commandeered loading office, not a throne room.
        for(int x=15;x<=25;x++)for(int z=15;z<=27;z++){
            p(x,16,z,x%4==0?LIGHT_BOARD:BOARD);
            for(int y=17;y<=22;y++)p(x,y,z,AIR);
            if(x>=18&&(z==15||z==27))p(x,17,z,RAIL);
        }
        for(int z:new int[]{17,26})for(int x:new int[]{18,25})for(int y=17;y<=23;y++)p(x,y,z,WOOD);
        for(int x=18;x<=25;x++)for(int z=17;z<=26;z++){
            p(x,23,z,z%4==1?X:BOARD);
            if(x==25){p(x,18,z,BOARD);p(x,19,z,IRON);}
        }
        for(int z:new int[]{18,25}){
            p(18,18,z,RAIL);p(18,19,z,TORCH);
        }
        for(int x=16;x<=17;x++)for(int z=22;z<=24;z++)p(x,16,z,STEP.withProperty(BlockStairs.FACING,EnumFacing.EAST));
        p(24,17,19,Blocks.FURNACE.getDefaultState());
        p(23,17,19,Blocks.CRAFTING_TABLE.getDefaultState());
        p(24,17,25,Blocks.IRON_ORE.getDefaultState());
        p(23,17,25,Blocks.COAL_BLOCK.getDefaultState());
        p(24,18,24,Blocks.IRON_ORE.getDefaultState());
        p(24,17,24,RUBBLE);
        for(int z=6;z<=14;z++)p(18,15,z,RUBBLE);
        p(16,16,10,Blocks.COAL_ORE.getDefaultState());
        p(17,16,10,Blocks.IRON_ORE.getDefaultState());
        p(17,16,11,RUBBLE);p(19,16,11,RUBBLE);
        p(18,16,11,RUBBLE);p(18,17,11,Blocks.IRON_ORE.getDefaultState());
        // Shared beam and twin forged chains holding the existing solid cradle.
        for(int x=15;x<=23;x++)p(x,30,10,X);
        for(int z:new int[]{8,10}){
            p(18,29,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
            for(int y=23;y<=28;y++)p(18,y,z,CHAIN);
            p(18,22,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
            p(18,21,z,GoblinRig.part(GoblinRig.Kind.CRADLE));
        }
        box(17,21,8,19,21,10,BOARD);
        p(18,22,9,Blocks.IRON_ORE.getDefaultState());
        for(int y=17;y<=30;y++){p(23,y,10,WOOD);p(15,y,10,WOOD);}
        p(15,27,11,X);p(15,28,11,TORCH);
    }
    private void roots(int x,int z,int inward){
        int y=GoblinRoyalCave.floor(x,z)+1;
        for(int h=0;h<8;h++)p(x+(h>4?inward:0),y+h,z,WOOD);
        for(int d=0;d<4;d++){
            p(x+inward*d,y,z+(d>2?1:0),X);
            p(x+inward*(d/2),y+7+d,z,WOOD);
            p(x+inward*(d/2),y+8,z-d,Z);
        }
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
            if(Math.abs(dx)+Math.abs(dz)<4&&(dx*3+dz)%4!=0)p(x+inward+dx,y+10,z+dz,LEAF);
        p(x+2*inward,y+1,z+1,RAIL);p(x+2*inward,y+2,z+1,TORCH);
    }
}
