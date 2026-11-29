package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

/** Logical pump for one generated room; neither player keys nor arbitrary pipe placements control it. */
final class PlaguePumpRoom {
    static final int FIRST = 0, DRAINED = 1, COMPLETE = 2;
    static final int MOAT_FIRST = 11, MOAT_LAST = 14, MOAT_EDGE = 7;
    final BlockPos origin;
    final EnumFacing forward;
    int stage;
    long finish = -1;
    private int applied = -1;

    PlaguePumpRoom(BlockPos origin, EnumFacing forward) {
        this.origin = origin;
        this.forward = forward;
    }

    BlockPos at(int x, int y, int z) { return SpiderLairLayout.at(origin, forward, x, y, z); }
    BlockPos valve(int index) { return at(index == 0 ? -9 : 9, 2, index == 0 ? 7 : 19); }
    int valveAt(BlockPos pos) { return pos.equals(valve(0)) ? 0 : pos.equals(valve(1)) ? 1 : -1; }
    boolean begin(int index, long now) {
        if (index != stage || stage >= COMPLETE || finish >= 0) return false;
        finish = now + PumpMotion.DURATION;
        return true;
    }
    boolean advance(long now) {
        if (finish < 0 || now < finish) return false;
        finish = -1;
        stage++;
        return true;
    }

    static int flow(int stage, int x, int y, int z) {
        if (stage >= COMPLETE || stage == DRAINED && x <= 0) return 0;
        // Offset successive indicators from the overhead manifold down each branch.
        return 1 + Math.floorMod(Math.abs(x) + (9 - y) + z - 2, 4);
    }

    void apply(WorldServer world) {
        if (applied == stage || !world.isAreaLoaded(at(0,0,12).add(-10,0,-10), at(0,0,12).add(10,9,10), false)) return;
        for (int z = 2; z <= 21; z++) for (int y = 2; y <= 9; y++) for (int x = -10; x <= 10; x++) {
            BlockPos pos = at(x,y,z);
            IBlockState state = world.getBlockState(pos);
            int phase = flow(stage,x,y,z);
            if (state.getBlock() == LairDecor.PLAGUE_PIPE) {
                if (state.getValue(PlaguePipe.FLOW) != phase) world.setBlockState(pos,state.withProperty(PlaguePipe.FLOW,phase),2);
            } else if (LairDecor.isPumpIndicator(state)) {
                if (state.getValue(LairDecor.PUMP_ACTIVE) != (phase != 0)) {
                    world.setBlockState(pos,state.withProperty(LairDecor.PUMP_ACTIVE,phase != 0),2);
                }
            }
        }
        if (stage >= DRAINED) {
            for (int z = MOAT_FIRST; z <= MOAT_LAST; z++) for (int x = -MOAT_EDGE; x <= MOAT_EDGE; x++) {
                BlockPos pos = at(x,1,z);
                if (world.getBlockState(pos).getBlock() == LairDecor.PLAGUE_MOAT) world.setBlockState(pos,Blocks.AIR.getDefaultState(),2);
            }
        }
        for (int i = 0; i < COMPLETE; i++) {
            if (world.getTileEntity(valve(i)) instanceof PumpValveTile) {
                ((PumpValveTile)world.getTileEntity(valve(i))).restore(i < stage || i == stage && finish >= 0, i == stage ? finish : -1);
            }
        }
        applied = stage;
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Facing",forward.getHorizontalIndex());
        tag.setInteger("Stage",stage);
        tag.setLong("Finish",finish);
        return tag;
    }

    static PlaguePumpRoom read(NBTTagCompound tag) {
        PlaguePumpRoom room = new PlaguePumpRoom(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Facing")));
        room.stage = Math.max(FIRST,Math.min(COMPLETE,tag.getInteger("Stage")));
        if (room.stage < COMPLETE && tag.hasKey("Finish")) room.finish = tag.getLong("Finish");
        return room;
    }
}
