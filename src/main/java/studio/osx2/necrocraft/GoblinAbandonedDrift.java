package studio.osx2.necrocraft;

import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockRail;
import net.minecraft.block.BlockRailBase.EnumRailDirection;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;

/** Optional abandoned spur off the hoist landing. No entities or furnishing placements. */
final class GoblinAbandonedDrift {
    static final int LOW=7;
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    private static final IBlockState BOARD=Blocks.PLANKS.getStateFromMeta(5);
    private static final IBlockState PATCH=Blocks.PLANKS.getStateFromMeta(1);
    private static final IBlockState LOG=Blocks.LOG2.getStateFromMeta(1);
    private static final IBlockState X=LOG.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.X);
    private static final IBlockState Z=LOG.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.Z);
    private static final IBlockState FENCE=Blocks.DARK_OAK_FENCE.getDefaultState();
    private static final IBlockState TORCH=Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING,EnumFacing.UP);
    private static final IBlockState IRON=GoblinVeins.IRON.getDefaultState();
    private static final IBlockState COAL=GoblinVeins.COAL.getDefaultState();
    private static final IBlockState GOLD=GoblinVeins.GOLD.getDefaultState();
    private static final IBlockState CHAIN=GoblinChain.axis(EnumFacing.Axis.Y);
    private static final IBlockState NORTH_DOWN=Blocks.DARK_OAK_STAIRS.getDefaultState()
            .withProperty(BlockStairs.FACING,EnumFacing.SOUTH);
    private final GoblinDeepWard.Sink out;

    private GoblinAbandonedDrift(GoblinDeepWard.Sink sink){out=sink;}
    static void build(GoblinDeepWard.Sink sink){
        GoblinAbandonedDrift d=new GoblinAbandonedDrift(sink);
        d.collapsedShaft();
        d.face();
        d.arrival();
        d.returnLadder();
    }
    private void p(int x,int y,int z,IBlockState s){out.put(x,y,z,s);}
    private void fill(int a,int b,int c,int d,int e,int f,IBlockState s){
        for(int x=a;x<=d;x++)for(int y=b;y<=e;y++)for(int z=c;z<=f;z++)p(x,y,z,s);
    }
    private static IBlockState rock(int x,int y,int z){
        int n=(y+Math.floorMod(x+z/2,4))%7;
        return n==0?GoblinRavine.SLATE:n==3?GoblinRavine.SCREE:GoblinRavine.DARK_SLATE;
    }
    // Line the excavated volume so natural flooded caves do not open into the walk.
    private void chamber(int a,int b,int c,int d,int e,int f){
        for(int x=a;x<=d;x++)for(int y=b;y<=e;y++)for(int z=c;z<=f;z++){
            boolean seal=x==a||x==d||y==b||y==e||z==c||z==f;
            p(x,y,z,seal?rock(x,y,z):AIR);
        }
    }
    private void rail(int x,int y,int z,EnumRailDirection shape){
        p(x,y,z,Blocks.RAIL.getDefaultState().withProperty(BlockRail.SHAPE,shape));
    }
    private void arrival(){
        chamber(-34,16,2,-26,21,12);
        chamber(-33,16,9,-23,21,15);
        fill(-32,17,9,-28,20,11,AIR);
        fill(-23,17,11,-23,19,13,AIR);
        fill(-32,17,2,-27,20,2,AIR);
        // An open timber portal faces the already walkable lower hoist catwalk.
        for(int z:new int[]{10,14}){
            fill(-23,17,z,-23,20,z,LOG);
            p(-23,20,z,TORCH);
        }
        fill(-23,21,10,-23,21,14,Z);
        for(int x=-30;x<=-23;x++){
            p(x,16,12,Z);
            rail(x,17,12,x==-30?EnumRailDirection.NORTH_EAST:EnumRailDirection.EAST_WEST);
        }
        for(int z=2;z<12;z++){
            p(-30,16,z,z%2==0?X:BOARD);
            rail(-30,17,z,EnumRailDirection.NORTH_SOUTH);
        }
        for(int z:new int[]{4,8}){
            fill(-33,17,z,-33,20,z,LOG);
            fill(-27,17,z,-27,20,z,LOG);
            fill(-33,20,z,-27,20,z,X);
            p(-32,17,z,TORCH);
        }
        p(-29,17,2,FENCE);p(-31,17,2,FENCE);p(-32,17,2,TORCH);
    }
    private void collapsedShaft(){
        chamber(-34,LOW,-8,-26,24,3);
        // Angled ledges and rubble, with one full block of backing around the new cut.
        for(int z=-7;z<=1;z++){
            p(-33,8,z,rock(-33,8,z));
            if(z%3==0)fill(-33,9,z,-33,10,z,GoblinRavine.SCREE);
            p(-32,23,z,GoblinRavine.DARK_SLATE);
            if((z&1)==0)p(-33,22,z,GoblinRavine.SLATE);
        }
        // The break is real: no rail or floor under the old gauge between the two stubs.
        for(int x=-32;x<=-29;x++)for(int z=-7;z<=-6;z++)p(x,16,z,x==-30?X:rock(x,16,z));
        rail(-30,17,-7,EnumRailDirection.NORTH_SOUTH);
        rail(-30,17,-6,EnumRailDirection.NORTH_SOUTH);
        p(-31,17,-7,GoblinRavine.SCREE);
        p(-32,17,-6,Z);p(-32,18,-6,TORCH);
        p(-31,8,-2,X);p(-32,9,-4,GoblinRavine.SCREE);
        p(-31,8,-5,Z);p(-30,8,-5,Blocks.IRON_BARS.getDefaultState());
        // Narrow two-wide west-mine stair; both the first and last steps have a landing.
        for(int z=1;z>=-6;z--){
            int y=15+z;
            for(int x=-28;x<=-27;x++){
                p(x,y-1,z,BOARD);
                p(x,y,z,NORTH_DOWN);
                fill(x,y+1,z,x,y+3,z,AIR);
            }
            p(-29,y,z,(z%3==0?PATCH:BOARD));
            p(-29,y+1,z,FENCE);
            if(z==1||z==-2||z==-5){
                fill(-29,Math.max(8,y-4),z,-29,y-1,z,LOG);
                p(-29,y+2,z,TORCH);
            }
        }
        // Recessed overhead crossbeams and a derailed sleeper, not a second bridge.
        fill(-33,21,-2,-27,21,-2,X);
        fill(-33,22,-2,-33,23,-2,LOG);
        fill(-27,22,-2,-27,23,-2,LOG);
        fill(-32,17,-2,-32,20,-2,CHAIN);
        p(-32,16,-2,GoblinRig.part(GoblinRig.Kind.TACKLE));
        p(-32,15,-2,Z);
        for(int x=-30;x<=-27;x++)for(int z=-8;z<=-7;z++){
            p(x,8,z,BOARD);fill(x,9,z,x,12,z,AIR);
        }
    }
    private void face(){
        // Lined low room with an open mining face; small veins, not a loot shower.
        chamber(-34,7,-16,-24,15,-7);
        fill(-33,8,-15,-25,8,-8,GoblinRavine.DARK_SLATE);
        fill(-30,9,-7,-27,12,-7,AIR);
        fill(-30,9,-8,-27,12,-8,AIR);
        fill(-30,8,-8,-27,8,-7,BOARD);
        for(int z=-14;z<=-9;z++){
            p(-32,8,z,(z%2==0?X:BOARD));
            if(z>=-12)rail(-32,9,z,EnumRailDirection.NORTH_SOUTH);
        }
        fill(-33,14,-10,-25,14,-10,X);
        for(int x:new int[]{-33,-25})fill(x,9,-10,x,13,-10,LOG);
        p(-32,9,-13,TORCH);p(-26,9,-14,TORCH);
        p(-26,9,-9,TORCH);p(-33,9,-8,TORCH);
        for(int[] q:new int[][]{{-33,9,-14},{-34,10,-14},{-34,11,-13},{-33,11,-15},{-32,12,-16},{-33,10,-16}})
            p(q[0],q[1],q[2],IRON);
        for(int[] q:new int[][]{{-34,9,-11},{-34,10,-12},{-33,12,-14},{-32,12,-15},{-34,12,-15}})
            p(q[0],q[1],q[2],COAL);
        p(-33,10,-15,GOLD);p(-34,10,-15,GOLD);
        p(-31,9,-14,GoblinRavine.SCREE);
    }
    private void returnLadder(){
        IBlockState ladder=Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING,EnumFacing.SOUTH);
        for(int y=9;y<=15;y++){
            p(-27,y,-16,LOG);
            p(-27,y,-15,ladder);
        }
        // Step off onto the existing side lane, not into the track gauge at Z -18.
        fill(-27,16,-16,-27,19,-15,AIR);
        p(-28,15,-15,BOARD);p(-26,15,-15,BOARD);
        p(-28,16,-15,FENCE);p(-26,16,-15,FENCE);
        p(-26,17,-15,TORCH);
    }
}
