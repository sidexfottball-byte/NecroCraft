package studio.osx2.necrocraft;

import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;

/** An upper circuit and suspended workshops around the open central excavation. */
final class GoblinOverworks {
    interface Read { IBlockState get(int x,int y,int z); }
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    private static final IBlockState P=Blocks.PLANKS.getStateFromMeta(5);
    private static final IBlockState PATCH=Blocks.PLANKS.getStateFromMeta(1);
    private static final IBlockState LOG=Blocks.LOG2.getStateFromMeta(1);
    private static final IBlockState X=LOG.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.X);
    private static final IBlockState Z=LOG.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.Z);
    private static final IBlockState FENCE=Blocks.DARK_OAK_FENCE.getDefaultState();
    private static final IBlockState STONE=GoblinRavine.DARK_SLATE;
    private static final IBlockState IRON=Blocks.IRON_BARS.getDefaultState();
    private static final IBlockState TORCH=Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING,EnumFacing.UP);
    private static final IBlockState CHAIN=GoblinChain.axis(EnumFacing.Axis.Y);
    private final GoblinDeepWard.Sink sink;
    private final Read read;
    private GoblinOverworks(GoblinDeepWard.Sink sink,Read read){this.sink=sink;this.read=read;}
    static void build(GoblinDeepWard.Sink sink,Read read){
        GoblinOverworks w=new GoblinOverworks(sink,read);
        w.ring();
        w.workBalcony(-1,-10);
        w.workBalcony(1,-12);
        w.roofBeam(-11,44,-6);
        w.roofBeam(12,46,7);
        w.lookoutNook();
    }
    private void p(int x,int y,int z,IBlockState s){sink.put(x,y,z,s);}
    private void box(int a,int b,int c,int d,int e,int f,IBlockState s){
        for(int x=a;x<=d;x++)for(int y=b;y<=e;y++)for(int z=c;z<=f;z++)p(x,y,z,s);
    }
    private void floor(int x,int z){
        p(x,33,z,((x*13+z*17)&15)<3?PATCH:P);
        for(int y=34;y<=36;y++)p(x,y,z,AIR);
    }
    private void ring(){
        for(int sign:new int[]{-1,1}){
            for(int z=-22;z<=22;z++){
                for(int r=19;r<=23;r++){
                    // Leave the original crossbridge and its ladder opening unchanged.
                    if(sign==1&&r==22&&z==0)continue;
                    if(sign==1&&r==23&&z==0)continue;
                    floor(sign*r,z);
                    if(r==23&&z%6==0&&z!=0)p(sign*r,34,z,FENCE);
                    if(r==19&&Math.abs(z)<18&&Math.abs(z)>4)p(sign*r,34,z,FENCE);
                }
            }
            for(int x=-23;x<=23;x++){
                for(int r=19;r<=22;r++)floor(x,sign*r);
                if(Math.abs(x)<18){
                    p(x,34,sign*19,FENCE);
                    p(x,34,sign*22,FENCE);
                    if(x%8==0)p(x,35,sign*22,TORCH);
                }
            }
            for(int z:new int[]{-16,-7,7,16}){
                box(sign<0?-24:18,32,z,sign<0?-18:24,32,z,X);
                p(sign*18,33,z,GoblinRig.part(GoblinRig.Kind.SHOE));
                p(sign*18,34,z,GoblinRig.part(GoblinRig.Kind.BRIDLE));
                roofChain(sign*18,z,35);
                for(int h=0;h<4;h++)p(sign*(25-h),28+h,z,LOG);
            }
            for(int x:new int[]{-13,-5,5,13}){
                box(x,32,sign<0?-23:18,x,32,sign<0?-18:23,Z);
                p(x,33,sign*18,GoblinRig.part(GoblinRig.Kind.SHOE));
                roofChain(x,sign*18,34);
            }
        }
        // Three open links to the old crosswalk; these are not dead-end scenery.
        for(int x=-21;x<=-15;x++)for(int z=-1;z<=1;z++)floor(x,z);
        for(int x=18;x<=21;x++)for(int z=-2;z<=2;z++)floor(x,z);
        for(int z:new int[]{-22,22})for(int x:new int[]{-22,22}){
            p(x,34,z,FENCE);p(x,35,z,TORCH);
        }
    }
    private int anchor(int x,int z,int minY){
        for(int y=Math.max(43,minY);y<=61;y++){
            IBlockState b=read.get(x,y,z), above=read.get(x,y+1,z);
            if(b.getMaterial().blocksMovement()&&above.getMaterial().blocksMovement())return y;
        }
        return -1;
    }
    private void roofChain(int x,int z,int start){
        int top=anchor(x,z,start+2);
        if(top<0)return;
        // A forged socket replaces only the lowest roof cell and meets continuous rock.
        p(x,top,z,GoblinRig.part(GoblinRig.Kind.CROSSHEAD));
        p(x,top-1,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
        for(int y=start;y<top-1;y++)p(x,y,z,CHAIN);
    }
    private void workBalcony(int side,int z){
        int inside=side*15,outside=side*18;
        for(int x=Math.min(inside,outside);x<=Math.max(inside,outside);x++)
            for(int dz=-3;dz<=3;dz++){
                floor(x,z+dz);
                if(x==inside||Math.abs(dz)==3)p(x,34,z+dz,FENCE);
            }
        for(int dz:new int[]{-3,3}){
            for(int x=Math.min(inside,outside);x<=Math.max(inside,outside);x++)p(x,32,z+dz,X);
            p(inside,33,z+dz,GoblinRig.part(GoblinRig.Kind.SHOE));
            p(inside,34,z+dz,GoblinRig.part(GoblinRig.Kind.BRIDLE));
            roofChain(inside,z+dz,35);
        }
        for(int dz=-1;dz<=1;dz++)p(side*19,34,z+dz,AIR);
        p(inside,35,z,TORCH);
        p(side*16,34,z+1,Blocks.CRAFTING_TABLE.getDefaultState());
        p(side*17,34,z+1,Z);
    }
    private void roofBeam(int z,int requestedHeight,int load){
        int left=-16,right=16;
        int lh=anchor(left,z,44),rh=anchor(right,z,44);
        if(lh<0||rh<0)return;
        int y=Math.min(requestedHeight,Math.min(lh,rh)-4);
        if(y<41)return;
        for(int x=left;x<=right;x++)p(x,y,z,X);
        for(int x:new int[]{left,right}){
            p(x,y+1,z,GoblinRig.part(GoblinRig.Kind.SHOE));
            roofChain(x,z,y+2);
        }
        // A bundle in the south, a half-empty ore screen in the north.
        for(int x:new int[]{load-2,load+2}){
            p(x,y-1,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
            for(int h=y-2;h>=y-6;h--)p(x,h,z,CHAIN);
            p(x,y-7,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
        }
        for(int x=load-3;x<=load+3;x++){
            p(x,y-8,z,X);
            p(x,y-8,z+(z>0?1:-1),z>0?X:P);
            if(z<0){p(x,y-7,z-1,IRON);p(x,y-7,z+1,IRON);}
        }
    }
    private void lookoutNook(){
        // Scale study only: do not move the king or add a new entity encounter.
        // Clear opening five blocks wide, six high, and a short chamber behind it.
        for(int x=24;x<=33;x++)for(int z=13;z<=19;z++){
            p(x,33,z,(x<28?P:STONE));
            if(x<33)for(int y=34;y<=(x<29?39:40);y++)p(x,y,z,AIR);
        }
        box(33,34,13,33,40,19,STONE);
        for(int z:new int[]{13,19}){
            box(26,34,z,26,40,z,LOG);
            box(24,34,z,25,34,z,FENCE);
            p(25,35,z,TORCH);
            p(26,39,z,GoblinRig.part(GoblinRig.Kind.CROSSHEAD));
        }
        box(26,40,14,26,40,18,Z);
        for(int z=14;z<=18;z++)if(z%2==0)p(27,40,z,X);
    }
}
