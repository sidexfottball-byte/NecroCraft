package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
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
    static final int CYCLE=104, WARN_AT=29, FLOOD_AT=44;
    private static final int WIDTH=2*EDGE+1, CELLS=WIDTH*DEPTH, BATCH=24;
    static final int CROSSING_HALF_WIDTH=7;
    final BlockPos origin;
    final EnumFacing forward;
    private final int[] last={-1,-1,-1};
    private final int[] cursor=new int[COUNT];
    private long checked=Long.MIN_VALUE;
    private boolean stopped;
    /** Hard rooms flood the channels out of step, so the rhythm of one channel says nothing about the next. */
    private boolean desync=true;
    private long[] offsets;
    private int installedPendulums, barrierCursor;

    PlagueOverflow(BlockPos origin, EnumFacing forward) {
        this.origin=origin;
        this.forward=forward;
    }

    boolean desync() { return desync; }

    /** Time offset of a channel: a steady 33-tick wave for old rooms, a room-specific scatter for new ones. */
    long offset(int row) {
        if (!desync) return row*33L;
        if (offsets==null) offsets=scatter();
        return offsets[row];
    }

    private long[] scatter() {
        java.util.Random random=new java.util.Random(origin.toLong()^0x0F10ADL);
        long[] offsets=new long[COUNT];
        for (int attempt=0;attempt<64;attempt++) {
            boolean spread=true;
            for (int i=0;i<COUNT;i++) offsets[i]=random.nextInt(CYCLE);
            for (int i=0;i<COUNT;i++) for (int j=i+1;j<COUNT;j++) {
                long gap=Math.abs(offsets[i]-offsets[j]);
                if (Math.min(gap,CYCLE-gap)<24) spread=false;
            }
            if (spread) break;
        }
        return offsets;
    }

    static int start(int row) { return 5+row*6; }
    static int crossing(int row) { return (row-1)*3; }
    static int channel(int z) {
        for (int i=0;i<COUNT;i++) if (z>=start(i) && z<start(i)+DEPTH) return i;
        return -1;
    }
    int phase(long time, int row) {
        if (stopped) return DRY;
        int age=(int)Math.floorMod(time+offset(row),CYCLE);
        return age<FLOOD_AT ? (age<WARN_AT ? DRY : WARNING) : FLOODED;
    }
    boolean complete() { return stopped; }
    boolean canStop(long time) { return !stopped && phase(time,COUNT-1)==DRY; }
    boolean contains(BlockPos pos) {
        BlockPos d=pos.subtract(origin);
        EnumFacing right=forward.rotateY();
        int z=d.getX()*forward.getFrontOffsetX()+d.getZ()*forward.getFrontOffsetZ();
        int x=d.getX()*right.getFrontOffsetX()+d.getZ()*right.getFrontOffsetZ();
        return z>=0 && z<=END && Math.abs(x)<=EDGE+1 && d.getY()>=0 && d.getY()<=16;
    }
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
        if (checked==time) return;
        if (checked!=time-1) java.util.Arrays.fill(last,-1);
        checked=time;
        int budget=BATCH;
        for (int row=0;row<COUNT;row++) {
            int phase=phase(time,row);
            IBlockState desired=state(phase);
            if (phase!=last[row]) {
                cursor[row]=0;
                if (phase==WARNING) world.playSound(null,at(0,1,start(row)+1),
                        SoundEvents.BLOCK_FIRE_EXTINGUISH,SoundCategory.BLOCKS,1.7F,.65F);
                last[row]=phase;
            }
            while (cursor[row]<CELLS && budget>0) {
                int cell=cursor[row]++;
                int x=cell%WIDTH-EDGE, z=start(row)+cell/WIDTH;
                BlockPos p=at(x,1,z);
                budget--;
                if (!world.isBlockLoaded(p)) continue;
                IBlockState current=world.getBlockState(p);
                if (current.getBlock()==LairDecor.OVERFLOW_CHANNEL && current!=desired) world.setBlockState(p,desired,2|16);
            }
        }
        BlockPos p=latch();
        if (world.isBlockLoaded(p) && world.getBlockState(p).getBlock()==LairDecor.OVERFLOW_LATCH
                && world.getBlockState(p)!=latchState()) world.setBlockState(p,latchState(),2);
    }

    void installPendulums(WorldServer world) {
        for (int row=0; row<COUNT; row++) {
            int bit=1<<row;
            if ((installedPendulums&bit)!=0) continue;
            BlockPos pivot=at(crossing(row),10,start(row)+1);
            if (!world.isBlockLoaded(pivot,false)) continue;
            if (!world.getEntitiesWithinAABB(OverflowPendulum.class,new AxisAlignedBB(pivot)).isEmpty()
                    || world.spawnEntity(new OverflowPendulum(world,pivot,forward,row))) installedPendulums|=bit;
        }
    }

    void installCrossings(WorldServer world) {
        if (stopped) return;
        int layers=4, total=COUNT*WIDTH*layers, changed=0;
        while (barrierCursor<total && changed<8) {
            int row=barrierCursor/(WIDTH*layers), x=barrierCursor%WIDTH-EDGE;
            int y=2+barrierCursor/WIDTH%layers;
            int distance=Math.abs(x-crossing(row));
            if (distance<CROSSING_HALF_WIDTH) {barrierCursor++;continue;}
            BlockPos pos=at(x,y,start(row)+1);
            if (!world.isBlockLoaded(pos,false)) return;
            barrierCursor++;
            if (world.getBlockState(pos).getBlock()!=Blocks.AIR || !world.checkNoEntityCollision(new AxisAlignedBB(pos))) continue;
            IBlockState state=distance==CROSSING_HALF_WIDTH && y==3
                    ? LairDecor.PLAGUE_LIGHT.getDefaultState() : LairDecor.PLAGUE_CRACKED.getDefaultState();
            if (world.setBlockState(pos,state,2|16)) changed++;
        }
    }

    NBTTagCompound write() {
        NBTTagCompound tag=new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Forward",forward.getHorizontalIndex());
        tag.setBoolean("Cutoff",stopped);
        if (desync) tag.setBoolean("Desync",true);
        return tag;
    }
    static PlagueOverflow read(NBTTagCompound tag) {
        PlagueOverflow room=new PlagueOverflow(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Forward")));
        room.stopped=tag.getBoolean("Cutoff");
        room.desync=tag.getBoolean("Desync");
        return room;
    }
}
