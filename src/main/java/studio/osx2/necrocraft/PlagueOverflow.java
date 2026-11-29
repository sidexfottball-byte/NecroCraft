package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

/** Three independent channels. Only the far-side cutoff is persistent. */
final class PlagueOverflow {
    static final int COUNT=3, EDGE=20, DEPTH=3, END=25, LATCH_X=5;
    static final int DRY=0, WARNING=1, FLOODED=2;
    static final int CYCLE=160, WARN_AT=60, FLOOD_AT=100;
    final BlockPos origin;
    final EnumFacing forward;
    private final int[] last={-1,-1,-1};
    private boolean stopped;

    PlagueOverflow(BlockPos origin, EnumFacing forward) {
        this.origin=origin;
        this.forward=forward;
    }

    static int start(int row) { return 5+row*6; }
    static int channel(int z) {
        for (int i=0;i<COUNT;i++) if (z>=start(i) && z<start(i)+DEPTH) return i;
        return -1;
    }
    int phase(long time, int row) {
        if (stopped) return DRY;
        int age=(int)Math.floorMod(time+row*60L,CYCLE);
        return age<FLOOD_AT ? (age<WARN_AT ? DRY : WARNING) : FLOODED;
    }
    boolean complete() { return stopped; }
    boolean stop() {
        if (stopped) return false;
        stopped=true;
        return true;
    }
    BlockPos at(int x,int y,int z) { return origin.offset(forward,z).offset(forward.rotateY(),x).up(y); }
    BlockPos latch() { return at(LATCH_X,2,END-1); }
    IBlockState latchState() {
        return LairDecor.onWall(LairDecor.OVERFLOW_LATCH,forward.getOpposite()).withProperty(LairDecor.LIT,stopped);
    }
    static IBlockState state(int phase) {
        return LairDecor.OVERFLOW_CHANNEL.getDefaultState().withProperty(LairDecor.OVERFLOW_PHASE,phase);
    }

    void apply(WorldServer world) {
        long time=world.getTotalWorldTime();
        for (int row=0;row<COUNT;row++) {
            int phase=phase(time,row);
            IBlockState desired=state(phase);
            for (int z=start(row);z<start(row)+DEPTH;z++) for (int x=-EDGE;x<=EDGE;x++) {
                BlockPos p=at(x,1,z);
                if (!world.isBlockLoaded(p)) continue;
                IBlockState current=world.getBlockState(p);
                if (current.getBlock()==LairDecor.OVERFLOW_CHANNEL && current!=desired) world.setBlockState(p,desired,2);
            }
            if (phase==WARNING && last[row]!=phase) {
                world.playSound(null,at(0,1,start(row)+1),SoundEvents.BLOCK_FIRE_EXTINGUISH,SoundCategory.BLOCKS,1.7F,.65F);
            }
            last[row]=phase;
        }
        BlockPos p=latch();
        if (world.isBlockLoaded(p) && world.getBlockState(p).getBlock()==LairDecor.OVERFLOW_LATCH
                && world.getBlockState(p)!=latchState()) world.setBlockState(p,latchState(),2);
    }

    NBTTagCompound write() {
        NBTTagCompound tag=new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Forward",forward.getHorizontalIndex());
        tag.setBoolean("Cutoff",stopped);
        return tag;
    }
    static PlagueOverflow read(NBTTagCompound tag) {
        PlagueOverflow room=new PlagueOverflow(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Forward")));
        room.stopped=tag.getBoolean("Cutoff");
        return room;
    }
}
