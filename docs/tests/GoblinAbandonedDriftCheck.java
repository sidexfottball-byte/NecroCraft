package studio.osx2.necrocraft;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/** Standalone check with the same Forge Java 8 classpath as GoblinRavineCheck. */
public final class GoblinAbandonedDriftCheck {
    public static void main(String[] args){
        Bootstrap.register();
        Map<BlockPos,IBlockState> map=new HashMap<>(), prior=new HashMap<>();
        GoblinDeepWard.build((x,y,z,s)->prior.put(new BlockPos(x,y,z),s));
        GoblinMineWorks.build((x,y,z,s)->prior.put(new BlockPos(x,y,z),s),true);
        GoblinMineLift.build((x,y,z,s)->prior.put(new BlockPos(x,y,z),s),(x,y,z)->prior.get(new BlockPos(x,y,z)));
        GoblinAbandonedDrift.build((x,y,z,s)->map.put(new BlockPos(x,y,z),s));
        for(Map.Entry<BlockPos,IBlockState> e:prior.entrySet()){
            BlockPos p=e.getKey();
            if(e.getValue().getBlock() instanceof BlockRailBase||p.getX()>=-22&&p.getZ()>=5&&p.getZ()<=22)
                require(!map.containsKey(p),"original track or hoist landing changed "+p);
        }
        require(at(map,-23,17,12).getBlock()==Blocks.RAIL,"entrance rail");
        for(int z=-5;z<=1;z++){
            require(at(map,-30,17,z).getBlock()==Blocks.AIR,"rail gap closed");
            require(at(map,-30,16,z).getBlock()==Blocks.AIR,"pit filled");
        }
        for(int z=1;z>=-6;z--)for(int x=-28;x<=-27;x++){
            int y=15+z;
            require(at(map,x,y,z).getBlock()==Blocks.DARK_OAK_STAIRS,"stair interrupted");
            require(at(map,x,y,z).getValue(BlockStairs.FACING)==EnumFacing.SOUTH,"stair orientation");
            require(at(map,x,y+1,z).getBlock()==Blocks.AIR&&at(map,x,y+2,z).getBlock()==Blocks.AIR,"headroom");
        }
        for(int y=9;y<=15;y++){
            require(at(map,-27,y,-15).getBlock()==Blocks.LADDER,"shortcut ladder");
            require(at(map,-27,y,-16).getMaterial().blocksMovement(),"ladder not supported");
        }
        require(at(map,-27,16,-16).getBlock()==Blocks.AIR,"shortcut exit closed");
        require(at(map,-33,10,-15).getBlock()==GoblinVeins.GOLD,"ore missing");
        for(BlockPos p:map.keySet())require(p.getY()>=7&&Math.abs(p.getX())<=34,"optional ward bounds");
        System.out.println("Abandoned drift: "+map.size()+" planned cells, old rails preserved, stair and ladder checked.");
    }
    private static IBlockState at(Map<BlockPos,IBlockState> m,int x,int y,int z){return m.get(new BlockPos(x,y,z));}
    private static void require(boolean good,String what){if(!good)throw new AssertionError(what);}
}
