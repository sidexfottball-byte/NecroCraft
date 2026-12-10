package studio.osx2.necrocraft;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

/** Run with the Java 8 Forge development runtime classpath, as for GoblinRavineCheck. */
public final class GoblinMineLiftCheck {
    public static void main(String[] args) {
        Bootstrap.register();
        BlockPos a=new BlockPos(0,0,0);
        Map<BlockPos,IBlockState> lower=new HashMap<>(), change=new HashMap<>();
        GoblinDeepWard.build((x,y,z,s)->lower.put(a.add(x,y,z),s));
        GoblinMineWorks.build((x,y,z,s)->lower.put(a.add(x,y,z),s),true);
        GoblinMineLift.build((x,y,z,s)->change.put(a.add(x,y,z),s),(x,y,z)->lower.get(a.add(x,y,z)));
        for(Map.Entry<BlockPos,IBlockState> e:lower.entrySet()){
            if(e.getValue().getBlock() instanceof BlockRailBase)
                require(!change.containsKey(e.getKey()),"modified rail "+e.getKey());
        }
        int top=GoblinMineLift.TOP,low=GoblinMineLift.LOW;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            require(change.get(GoblinMineLift.plate(a,top).add(x,0,z))==GoblinMineLift.deck(x,z),"deck shape");
            for(int y=low;y<top;y++)
                require(change.get(GoblinMineLift.plate(a,y).add(x,0,z)).getBlock()==Blocks.AIR,"shaft clearance");
        }
        require(change.get(GoblinMineLift.gate(a,top)).getValue(BlockFenceGate.OPEN),"upper gate");
        require(!change.get(GoblinMineLift.gate(a,low)).getValue(BlockFenceGate.OPEN),"lower gate");
        for(int stop:new int[]{top,low})
            require(change.get(GoblinMineLift.console(a,stop)).getBlock()==Blocks.STONE_BUTTON,"call button");
        for(int z:new int[]{GoblinMineLift.Z-1,GoblinMineLift.Z+1})for(int y=top+1;y<GoblinMineLift.ROOF-1;y++)
            require(change.get(a.add(GoblinMineLift.X,y,z))==GoblinMineLift.LINK,"initial chain continuity");
        for(int y=low;y<=top;y++)for(int to:new int[]{low,top}){
            GoblinMineLiftControl.Lift l=new GoblinMineLiftControl.Lift(new BlockPos(-384,0,96),y,to);
            GoblinMineLiftControl.Lift restored=GoblinMineLiftControl.Lift.load(l.save());
            require(restored!=null&&restored.a.equals(l.a)&&restored.y==y&&restored.target==to,"save round-trip");
        }
        NBTTagCompound invalid=new NBTTagCompound();
        invalid.setInteger("Deck",top+4);invalid.setInteger("Target",top);
        require(GoblinMineLiftControl.Lift.load(invalid)==null,"invalid height");
        for(int start:new int[]{low,top}){
            int end=start==low?top:low, ticks=0;
            double height=start, direction=Integer.signum(end-start), previousSpeed=-1;
            while(height!=end){
                double next=GoblinMineLiftControl.Lift.nextHeight(height,start,end);
                double speed=(next-height)*direction;
                require(speed>0&&speed<.226&&((end-next)*direction)>=0,"bad motion");
                if(ticks==0)require(speed<.05,"abrupt departure");
                require(++ticks<140,"lift stuck");
                previousSpeed=speed;
                height=next;
            }
            require(previousSpeed<.10,"abrupt arrival");
        }
        GoblinMineLiftControl.Lift transit=new GoblinMineLiftControl.Lift(new BlockPos(-384,0,96),top,low);
        transit.moving=true;transit.height=23.75;
        GoblinMineLiftControl.Lift resumed=GoblinMineLiftControl.Lift.load(transit.save());
        require(resumed!=null&&resumed.moving&&resumed.height==23.75&&resumed.from==top&&resumed.target==low,
                "fractional motion save round-trip");
        for(net.minecraft.util.EnumFacing.Axis axis:net.minecraft.util.EnumFacing.Axis.values()){
            IBlockState legacy=GoblinChain.axis(axis);
            require(!legacy.getValue(GoblinChain.HOIST),"ordinary chain accidentally converted");
            require(GoblinChain.BLOCK.getStateFromMeta(GoblinChain.BLOCK.getMetaFromState(legacy))==legacy,
                    "legacy chain metadata changed");
        }
        require(GoblinChain.BLOCK.getStateFromMeta(0)==GoblinChain.axis(net.minecraft.util.EnumFacing.Axis.Y),
                "old vertical chain metadata changed");
        require(GoblinChain.BLOCK.getStateFromMeta(1)==GoblinMineLift.LINK,"hoist chain metadata");
        require(GoblinMineLift.isHoistLink(GoblinChain.BLOCK.getStateFromMeta(0)),"cannot start from old park state");
        require(GoblinMineLift.isHoistDeck(GoblinRig.part(GoblinRig.Kind.SHOE),0,1),"old shoe compatibility");
        require(!GoblinMineLift.isHoistDeck(GoblinRig.part(GoblinRig.Kind.SHOE),0,0),"shoe in wrong slot");
        require(GoblinMineLift.deck(0,1)==GoblinRig.part(GoblinRig.Kind.HOIST_SHOE),"hoist eye on deck");
        System.out.println("Hoist geometry, rail preservation, 36 saved deck/target states, fractional resume, eased trajectories and chain metadata passed.");
    }
    private static void require(boolean good,String detail){if(!good)throw new AssertionError(detail);}
}
