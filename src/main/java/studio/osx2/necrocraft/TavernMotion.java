package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** State-driven motion; no update() or per-piece ticks. */
public class TavernMotion extends TileEntity{
    public static final int TIME=15;
    private long began=-100;
    private float from, to;
    private long activity=-100;
    private float signal;
    public void pulse(float value){
        activity=world.getTotalWorldTime();signal=value;
        markDirty();
        IBlockState s=world.getBlockState(pos);
        world.notifyBlockUpdate(pos,s,s,3);
    }
    public double age(double time){return time-activity;}
    public float signal(){return signal;}

    public void retarget(float end){
        long now=world.getTotalWorldTime();
        from=progress(now);
        to=end;
        began=now;
        markDirty();
        IBlockState s=world.getBlockState(pos);
        world.notifyBlockUpdate(pos,s,s,3);
    }
    public float progress(double now){
        float p=(float)Math.max(0,Math.min(1,(now-began)/TIME));
        p=p*p*(3-2*p);
        return from+(to-from)*p;
    }
    @Override public AxisAlignedBB getRenderBoundingBox(){return new AxisAlignedBB(pos).grow(getBlockType()==TavernFurniture.QUEST_BOARD?3.3:1.5,getBlockType()==TavernFurniture.QUEST_BOARD?3.3:2.1,getBlockType()==TavernFurniture.QUEST_BOARD?3.3:1.5);}
    @Override public boolean shouldRefresh(World w,BlockPos p,IBlockState a,IBlockState b){return a.getBlock()!=b.getBlock();}
    @Override public NBTTagCompound writeToNBT(NBTTagCompound n){super.writeToNBT(n);n.setLong("Active",activity);n.setFloat("Signal",signal);n.setLong("Since",began);n.setFloat("From",from);n.setFloat("To",to);return n;}
    @Override public void readFromNBT(NBTTagCompound n){super.readFromNBT(n);activity=n.hasKey("Active")?n.getLong("Active"):-100;signal=n.getFloat("Signal");began=n.getLong("Since");from=n.getFloat("From");to=n.getFloat("To");}
    @Override public NBTTagCompound getUpdateTag(){return writeToNBT(new NBTTagCompound());}
    @Override public SPacketUpdateTileEntity getUpdatePacket(){return new SPacketUpdateTileEntity(pos,0,getUpdateTag());}
    @Override public void onDataPacket(NetworkManager m,SPacketUpdateTileEntity p){readFromNBT(p.getNbtCompound());}
}
