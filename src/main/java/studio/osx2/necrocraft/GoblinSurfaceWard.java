package studio.osx2.necrocraft;

import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;

/** The occupied lower approach: barricades, trades and a route to the mine. */
final class GoblinSurfaceWard {
    interface Sink { void put(int x,int y,int z,IBlockState state); }

    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    private static final IBlockState LOG=Blocks.LOG2.getStateFromMeta(1);
    private static final IBlockState OAK=Blocks.PLANKS.getStateFromMeta(5);
    private static final IBlockState BOARD=Blocks.PLANKS.getStateFromMeta(1);
    private static final IBlockState BRICK=Blocks.STONEBRICK.getDefaultState();
    private static final IBlockState CRACK=Blocks.STONEBRICK.getStateFromMeta(2);
    private static final IBlockState MOSS=Blocks.MOSSY_COBBLESTONE.getDefaultState();
    private static final IBlockState BARS=Blocks.IRON_BARS.getDefaultState();
    private static final IBlockState FENCE=Blocks.DARK_OAK_FENCE.getDefaultState();
    private static final IBlockState RED=Blocks.WOOL.getStateFromMeta(14);
    private static final IBlockState BLACK=Blocks.WOOL.getStateFromMeta(15);
    private static final IBlockState OCHRE=Blocks.WOOL.getStateFromMeta(4);
    private static final IBlockState STAIR=Blocks.DARK_OAK_STAIRS.getDefaultState();
    private static final IBlockState SLAB=Blocks.WOODEN_SLAB.getStateFromMeta(5);
    private static final IBlockState GATE=Blocks.DARK_OAK_FENCE_GATE.getDefaultState()
            .withProperty(BlockFenceGate.FACING,EnumFacing.NORTH);

    static void build(Sink s,boolean north,boolean south){
        smallSpan(s);
        if(north)camp(s,-1);
        else if(south)camp(s,1);
    }

    private static void box(Sink s,int x1,int x2,int y1,int y2,int z1,int z2,IBlockState block){
        for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)
            for(int y=y1;y<=y2;y++)
                for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)s.put(x,y,z,block);
    }
    private static void camp(Sink s,int d){
        // Keep the channel open, and leave the north mine approach down the western lane.
        box(s,-10,-6,70,70,d*41,d*51,OAK);
        box(s,-10,-6,71,74,d*41,d*51,AIR);
        box(s,4,10,70,70,d*31,d*50,BOARD);
        box(s,4,10,71,76,d*31,d*50,AIR);
        gate(s,-8,d*50,d);
        gate(s,7,d*50,d);
        sideStockade(s,-5,d*42,d*50);
        sideStockade(s,4,d*42,d*50);
        sideStockade(s,10,d*46,d*50);
        trader(s,d);
        miner(s,d);
        guard(s,d);
    }
    private static void sideStockade(Sink s,int x,int a,int b){
        int i=0;
        for(int z=Math.min(a,b);z<=Math.max(a,b);z++,i++){
            s.put(x,70,z,CRACK);
            if(i%2==0){
                box(s,x,x,71,73,z,z,LOG);
                s.put(x,74,z,STAIR.withProperty(BlockStairs.FACING,x<0?EnumFacing.WEST:EnumFacing.EAST));
            }else box(s,x,x,71,72,z,z,FENCE);
        }
    }
    private static void gate(Sink s,int x,int z,int d){
        for(int i=-2;i<=2;i+=4){
            box(s,x+i,x+i,67,74,z,z,LOG);
            s.put(x+i,75,z,SLAB);
        }
        box(s,x-2,x+2,74,74,z,z,LOG);
        s.put(x-1,71,z,GATE);s.put(x,71,z,GATE);s.put(x+1,71,z,GATE);
        s.put(x,73,z,BLACK);s.put(x-1,73,z,RED);s.put(x+1,73,z,RED);
        s.put(x,72,z+d,RED);
        s.put(x-2,70,z,MOSS);s.put(x+2,70,z,MOSS);
    }
    private static void trader(Sink s,int d){
        int z=d*42;
        for(int x:new int[]{5,9}){
            box(s,x,x,71,74,z-3,z-3,LOG);
            box(s,x,x,71,74,z+3,z+3,LOG);
        }
        box(s,9,10,71,73,z-2,z+2,BOARD);
        for(int x=5;x<=10;x++)
            box(s,x,x,x<7?74:75,x<7?74:75,z-4,z+4,x%2==0?OCHRE:RED);
        box(s,5,5,71,71,z-2,z+2,OAK);s.put(5,71,z,AIR);
        s.put(8,71,z-2,Blocks.CRAFTING_TABLE.getDefaultState());
        s.put(8,71,z+2,Blocks.CAULDRON.getDefaultState());
        s.put(7,71,z-1,Blocks.HAY_BLOCK.getDefaultState());
    }
    private static void miner(Sink s,int d){
        int z=d*33;
        box(s,6,10,71,71,z-2,z+2,BRICK);
        box(s,7,9,71,74,z-2,z+2,AIR);
        for(int e:new int[]{-2,2})box(s,6,10,71,73,z+e,z+e,CRACK);
        box(s,10,10,71,74,z-2,z+2,BRICK);
        box(s,6,10,75,75,z-3,z+3,BOARD);
        box(s,7,9,76,76,z-2,z+2,SLAB);
        for(int e:new int[]{-2,2}){box(s,6,6,71,74,z+e,z+e,LOG);s.put(6,72,z+e,BARS);}
        for(int x=5;x<=8;x++)s.put(x,71,z,Blocks.RAIL.getStateFromMeta(1));
        s.put(8,71,z-1,Blocks.FURNACE.getDefaultState());
        s.put(9,71,z+1,Blocks.COAL_BLOCK.getDefaultState());
        s.put(8,71,z+1,Blocks.ANVIL.getDefaultState());
    }
    private static void guard(Sink s,int d){
        int z=d*46;
        // Narrow watch hut to the left of the passage, with iron slits rather than a shop awning.
        for(int x:new int[]{-12,-10})for(int e:new int[]{-2,2})
            box(s,x,x,71,77,z+e,z+e,LOG);
        box(s,-12,-10,74,74,z-2,z+2,BRICK);
        box(s,-12,-10,77,77,z-2,z+2,OAK);
        box(s,-12,-12,75,76,z-1,z+1,CRACK);
        box(s,-10,-10,75,75,z-1,z+1,CRACK);
        s.put(-10,76,z,BARS);s.put(-10,76,z+1,BARS);
        for(int y=71;y<=74;y++){
            s.put(-12,y,z,LOG);
            s.put(-11,y,z,Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING,EnumFacing.EAST));
        }
        s.put(-11,78,z,RED);
    }
    private static void smallSpan(Sink s){
        // Distinct old trestle on the pre-existing lower footbridge, not the upper chain bridges.
        for(int side:new int[]{-1,1}){
            int x=5*side;
            box(s,x,x,66,70,-22,-22,CRACK);
            box(s,x,x,66,70,-18,-18,CRACK);
            box(s,x,x,70,70,-22,-18,LOG);
            s.put(x-side,69,-22,LOG);s.put(x-side,69,-18,LOG);
            s.put(x-2*side,70,-22,LOG);s.put(x-2*side,70,-18,LOG);
        }
    }
}
