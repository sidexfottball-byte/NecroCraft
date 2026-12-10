package studio.osx2.necrocraft;

import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/** Geometry of the west ore hoist; all coordinates are relative to the hamlet. */
final class GoblinMineLift {
    static final int TOP=33, LOW=16, ROOF=39;
    static final int X=-17, Z=6, GATE_X=-19, BUTTON_X=-20, BUTTON_Z=5;
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    private static final IBlockState WOOD=Blocks.LOG2.getStateFromMeta(1);
    private static final IBlockState BEAM=WOOD.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.X);
    private static final IBlockState SLEEPER=WOOD.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.Z);
    private static final IBlockState IRON=Blocks.IRON_BARS.getDefaultState();
    private static final IBlockState BOARD=Blocks.PLANKS.getStateFromMeta(5);
    private static final IBlockState STRIPE=Blocks.PLANKS.getStateFromMeta(1);
    private static final IBlockState BUTTON=Blocks.STONE_BUTTON.getDefaultState()
            .withProperty(BlockButton.FACING,EnumFacing.SOUTH);
    static final IBlockState LINK=GoblinChain.hoist();
    static boolean isHoistLink(IBlockState state){
        // Previously generated mines used the standard vertical chain. Upgrade only
        // this hoist's links when it next sets the car down at a landing.
        return state==LINK||state==GoblinChain.axis(EnumFacing.Axis.Y);
    }

    private GoblinMineLift(){}
    static boolean dock(int y){return y==TOP||y==LOW;}
    static BlockPos console(BlockPos origin,int y){return origin.add(BUTTON_X,y+1,BUTTON_Z);}
    static BlockPos gate(BlockPos origin,int y){return origin.add(GATE_X,y+1,Z);}
    static BlockPos plate(BlockPos origin,int y){return origin.add(X,y,Z);}
    static boolean rope(int dx,int dz){return dx==0&&Math.abs(dz)==1;}
    static IBlockState gateState(boolean open){
        return Blocks.DARK_OAK_FENCE_GATE.getDefaultState().withProperty(BlockFenceGate.FACING,EnumFacing.WEST)
                .withProperty(BlockFenceGate.OPEN,open);
    }
    static IBlockState deck(int dx,int dz){
        if(rope(dx,dz))return GoblinRig.part(GoblinRig.Kind.HOIST_SHOE);
        return dx==0&&dz==0?STRIPE:Math.abs(dz)==1?BEAM:BOARD;
    }

    static boolean isHoistDeck(IBlockState state,int x,int z){
        return state==deck(x,z)||(rope(x,z)&&state==GoblinRig.part(GoblinRig.Kind.SHOE));
    }

    static void build(GoblinDeepWard.Sink out,GoblinOverworks.Read prior){
        // Never cut through the existing western stairs, the east boss route, or a rail.
        for(int x=X-1;x<=X+1;x++)for(int z=Z-1;z<=Z+1;z++){
            out.put(x,LOW-1,z,GoblinRavine.DARK_SLATE);
            for(int y=LOW;y<ROOF;y++)out.put(x,y,z,AIR);
        }
        for(int y=LOW;y<=ROOF;y++){
            for(int x=X-2;x<=X+2;x++)for(int z=Z-2;z<=Z+2;z++){
                if(Math.abs(x-X)!=2&&Math.abs(z-Z)!=2)continue;
                if(x==GATE_X&&dock(y)&&Math.abs(z-Z)<=1){out.put(x,y,z,BEAM);continue;}
                if(x==GATE_X&&(y==TOP+1||y==LOW+1)&&z==Z){
                    out.put(x,y,z,gateState(y==TOP+1));continue;
                }
                if(x==GATE_X&&(y==TOP+2||y==LOW+2)&&z==Z){out.put(x,y,z,AIR);continue;}
                IBlockState old=prior.get(x,y,z);
                if(old!=null&&old.getMaterial().blocksMovement()&&x==X+2)continue;
                boolean corner=Math.abs(x-X)==2&&Math.abs(z-Z)==2;
                out.put(x,y,z,corner?WOOD:IRON);
            }
        }
        // West gallery above, disused workings below; connect the latter to the old stairs.
        for(int y:new int[]{LOW,TOP}){
            for(int x=-22;x<=-20;x++)for(int z=5;z<=7;z++){
                out.put(x,y,z,z==Z?STRIPE:BOARD);
                for(int dy=1;dy<=3;dy++)out.put(x,y+dy,z,AIR);
            }
            out.put(BUTTON_X,y+1,BUTTON_Z-1,WOOD);
            out.put(BUTTON_X,y+1,BUTTON_Z,BUTTON);
            out.put(BUTTON_X,y+2,BUTTON_Z-1,Blocks.TORCH.getDefaultState());
        }
        for(int z=8;z<=22;z++)for(int x=-22;x<=-20;x++)walk(out,x,z);
        for(int x=-22;x<=-14;x++)for(int z=21;z<=22;z++)walk(out,x,z);
        for(int z:new int[]{Z-1,Z+1}){
            for(int x=X-2;x<=X+2;x++)out.put(x,ROOF,z,BEAM);
            out.put(X,ROOF-1,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
            for(int y=TOP+1;y<ROOF-1;y++)out.put(X,y,z,LINK);
        }
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)out.put(X+dx,TOP,Z+dz,deck(dx,dz));
    }
    private static void walk(GoblinDeepWard.Sink out,int x,int z){
        out.put(x,LOW,z,z%4==0?SLEEPER:BOARD);
        for(int h=1;h<=3;h++)out.put(x,LOW+h,z,AIR);
        if(x==-22&&z%5==0)out.put(x,LOW+1,z,Blocks.TORCH.getDefaultState());
    }
}
