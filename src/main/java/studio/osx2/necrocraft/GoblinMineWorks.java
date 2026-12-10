package studio.osx2.necrocraft;

import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockRail;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRailPowered;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;

/** The working ends of the old mine. All beams are static; rails and ladders are ordinary blocks. */
final class GoblinMineWorks {
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    private static final IBlockState P=Blocks.PLANKS.getStateFromMeta(5);
    private static final IBlockState LIGHT=Blocks.PLANKS.getStateFromMeta(1);
    private static final IBlockState POST=Blocks.LOG2.getStateFromMeta(1);
    private static final IBlockState X=POST.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.X);
    private static final IBlockState Z=POST.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.Z);
    private static final IBlockState FENCE=Blocks.DARK_OAK_FENCE.getDefaultState();
    private static final IBlockState TORCH=Blocks.TORCH.getDefaultState();
    private static final IBlockState STONE=GoblinRavine.DARK_SLATE;
    private static final IBlockState STRING=GoblinChain.axis(EnumFacing.Axis.Y);
    private static final IBlockState RAIL=Blocks.RAIL.getDefaultState()
            .withProperty(BlockRail.SHAPE,BlockRailBase.EnumRailDirection.NORTH_SOUTH);
    private final GoblinDeepWard.Sink sink;
    private GoblinMineWorks(GoblinDeepWard.Sink sink){this.sink=sink;}
    static void build(GoblinDeepWard.Sink sink,boolean south){
        GoblinMineWorks w=new GoblinMineWorks(sink);
        w.loadingTracks(-1,3);
        w.carpenter(-1,12,-40);
        w.scaffold(-14,-42,-1);
        w.lift(-3,-40,-1);
        if(south){
            w.loadingTracks(1,-2);
            w.carpenter(1,-16,42);
            w.scaffold(11,43,1);
            w.lift(4,43,1);
        }
    }
    private void p(int x,int y,int z,IBlockState b){sink.put(x,y,z,b);}
    private void box(int a,int b,int c,int d,int e,int f,IBlockState s){
        for(int x=a;x<=d;x++)for(int y=b;y<=e;y++)for(int z=c;z<=f;z++)p(x,y,z,s);
    }
    private void loadingTracks(int sign,int x){
        for(int r=28;r<=49;r++){
            int z=sign*r;
            for(int d=-2;d<=2;d++){
                p(x+d,15,z,d==0&&r%2==0?X:STONE);
                if(r<49)for(int y=16;y<=19;y++)p(x+d,y,z,AIR);
            }
            if(r==49){
                for(int d=-2;d<=2;d++)p(x+d,16,z,d==0?X:STONE);
                p(x,17,z,Blocks.COBBLESTONE_WALL.getDefaultState());
            }else if(r==36||r==43){
                p(x,15,z,Blocks.REDSTONE_BLOCK.getDefaultState());
                p(x,16,z,Blocks.GOLDEN_RAIL.getDefaultState()
                    .withProperty(BlockRailPowered.SHAPE,BlockRailBase.EnumRailDirection.NORTH_SOUTH)
                    .withProperty(BlockRailPowered.POWERED,true));
            }else p(x,16,z,RAIL);
            if(r%5==1){
                int q=x-3*sign;
                p(q,15,z,STONE);p(q,16,z,FENCE);p(q,17,z,TORCH);
            }
        }
        // Open timber portals over the tracks. No part intrudes into the gauge.
        for(int r:new int[]{34,45}){
            int z=sign*r;
            for(int d:new int[]{-3,3}){
                p(x+d,15,z,STONE);
                for(int y=16;y<=22;y++)p(x+d,y,z,POST);
                p(x+d-Integer.signum(d),21,z,POST);
            }
            for(int d=-3;d<=3;d++)p(x+d,22,z,X);
            p(x+3,23,z,TORCH);
        }
    }
    private void carpenter(int sign,int x,int z){
        int l=x-4,r=x+4;
        box(l,15,z-5,r,15,z+5,P);
        for(int xx:new int[]{l,r})for(int zz:new int[]{z-4,z+4}){
            box(xx,16,zz,xx,23,zz,POST);
            p(xx,22,zz,GoblinRig.part(GoblinRig.Kind.CROSSHEAD));
        }
        for(int zz:new int[]{z-4,z+4})box(l,23,zz,r,23,zz,X);
        // Only half the roof is boarded; the open rafters face the rail line.
        for(int xx=l;xx<=r;xx++)for(int zz=z-4;zz<=z+4;zz++){
            if(zz==z||zz==z+3)p(xx,23,zz,X);
            if((zz-z)*sign>=1)p(xx,24,zz,(xx%4==0?LIGHT:P));
        }
        for(int zz=z-3;zz<=z+2;zz++){p(x,16,zz,X);p(x+1,16,zz,Z);}
        p(x,17,z-2,LIGHT);p(x+1,17,z-1,P);
        p(x+2,16,z+3,Blocks.CRAFTING_TABLE.getDefaultState());
        p(x-2,16,z+3,Blocks.ANVIL.getDefaultState());
        for(int xx:new int[]{l+1,r-1})for(int zz:new int[]{z-3,z+3}){
            p(xx,16,zz,FENCE);p(xx,17,zz,TORCH);
        }
    }
    private void scaffold(int x,int z,int towards){
        int x0=x-3,x1=x+3,z0=z-4,z1=z+4;
        for(int xx:new int[]{x0,x1})for(int zz:new int[]{z0,z1}){
            p(xx,15,zz,STONE);
            box(xx,16,zz,xx,32,zz,POST);
            for(int y:new int[]{22,28,32})p(xx,y,zz,GoblinRig.part(GoblinRig.Kind.CROSSHEAD));
        }
        for(int y:new int[]{22,28}){
            for(int zz=z0;zz<=z1;zz++)for(int xx=x0;xx<=x1;xx++){
                boolean opening=(xx==x1-1&&zz==z0+1);
                boolean unfinished=y==28&&xx<=x0+2&&(zz-z)*towards>0;
                if(!opening&&!unfinished&&!(xx==x0||xx==x1)&&(zz!=z0&&zz!=z1))
                    p(xx,y,zz,(zz%3==0?LIGHT:P));
            }
            for(int zz:new int[]{z0,z1})box(x0+1,y,zz,x1-1,y,zz,X);
            for(int xx:new int[]{x0,x1})box(xx,y,z0+1,xx,y,z1-1,Z);
            for(int h=0;h<4;h++){
                p(x0+1+h,y-1-h,z0,POST);p(x1-1-h,y-1-h,z1,POST);
            }
            for(int zz=z0+1;zz<z1;zz++){
                p(x1,y+1,zz,FENCE);
                if(y==22||(zz-z)*towards<0)p(x0,y+1,zz,FENCE);
            }
            p(x1,y+2,z,TORCH);p(x0,y+2,z,TORCH);
        }
        for(int y=16;y<=29;y++){
            p(x1,y,z0+1,POST);
            p(x1-1,y,z0+1,Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING,EnumFacing.WEST));
            if(y!=22&&y!=28)p(x1-2,y,z0+1,AIR);
        }
        // Short catwalk to the work face ends at stacked timbers, not a second bridge over the king.
        for(int i=1;i<=5;i++){
            int zz=z+towards*(4+i);
            for(int xx=x-1;xx<=x+1;xx++)p(xx,28,zz,(i%3==1?LIGHT:P));
            if(i<4){p(x-1,29,zz,FENCE);p(x+1,29,zz,FENCE);}
        }
        p(x,29,z+towards*9,Z);
    }
    private void lift(int x,int z,int sign){
        // Sawn timber hung from two hoists; separate chains connect socket, load and beam shoes.
        for(int zz:new int[]{z-3,z+3}){
            for(int xx:new int[]{x-5,x+5}){
                p(xx,15,zz,STONE);
                box(xx,16,zz,xx,35,zz,POST);
                for(int h=0;h<4;h++)p(xx+(xx<x?h:-h),30+h,zz,POST);
                p(xx,27,zz,GoblinRig.part(GoblinRig.Kind.CROSSHEAD));
            }
            box(x-5,35,zz,x+5,35,zz,X);
        }
        for(int xx:new int[]{x-3,x+3}){
            for(int zz=z-3;zz<=z+3;zz++)p(xx,35,zz,Z);
            p(xx,34,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
            for(int y=29;y<=33;y++)p(xx,y,z,STRING);
            p(xx,28,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
            p(xx,27,z,GoblinRig.part(GoblinRig.Kind.SHOE));
        }
        for(int xx=x-4;xx<=x+4;xx++){
            p(xx,26,z,X);p(xx,25,z+sign,X);
            if(xx%3==0)p(xx,25,z,Blocks.IRON_BARS.getDefaultState());
        }
        for(int zz:new int[]{z-3,z+3}){
            p(x-5,36,zz,TORCH);p(x+5,36,zz,TORCH);
        }
    }
}
