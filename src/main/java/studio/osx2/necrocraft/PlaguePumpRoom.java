package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

/** Two latched banks of valves; the original two-valve rooms retain their saved layout. */
final class PlaguePumpRoom {
    static final int FIRST = 0, DRAINED = 1, COMPLETE = 2;
    static final int MOAT_FIRST = 11, MOAT_LAST = 14, MOAT_EDGE = 7;
    final BlockPos origin;
    final EnumFacing forward;
    final boolean branched, mirrored;
    int stage;
    long finish = -1;
    int pending = -1;
    private int closed, applied = -1;

    private PlaguePumpRoom(BlockPos origin, EnumFacing forward, boolean branched, boolean mirrored) {
        this.origin = origin;
        this.forward = forward;
        this.branched = branched;
        this.mirrored = mirrored;
    }

    static PlaguePumpRoom create(BlockPos origin, EnumFacing forward) {
        return new PlaguePumpRoom(origin, forward, true, (((origin.getX() >> 4) ^ (origin.getZ() >> 4)) & 1) != 0);
    }

    BlockPos at(int x, int y, int z) { return SpiderLairLayout.at(origin, forward, x, y, z); }
    static int branch(int side, int bank) { return 2 * bank + (side > 0 ? 1 : 0); }
    int target(int bank) { return 2 * bank + (((bank == 1) ^ mirrored) ? 1 : 0); }
    int valveCount() { return branched ? 4 : 2; }
    BlockPos valve(int i) {
        return branched ? at((i & 1) == 0 ? -9 : 9, 2, i < 2 ? 7 : 19)
                : at(i == 0 ? -9 : 9, 2, i == 0 ? 7 : 19);
    }
    int valveAt(BlockPos pos) {
        for (int i=0; i<valveCount(); i++) if (pos.equals(valve(i))) return i;
        return -1;
    }
    int bank(int i) { return branched ? i / 2 : i; }
    boolean isClosed(int i) { return (closed & (1 << i)) != 0; }
    boolean pendingPose() { return !isClosed(pending); }
    boolean begin(int i, long now) {
        if (i < 0 || i >= valveCount() || stage >= COMPLETE || bank(i) != stage || pending >= 0) return false;
        pending = i;
        finish = now + PumpMotion.DURATION;
        return true;
    }
    boolean advance(long now) {
        if (pending < 0 || now < finish) return false;
        if (branched) {
            closed ^= 1 << pending;
            if ((closed & (3 << (2*stage))) == (1 << target(stage))) stage++;
        } else stage++;
        pending = -1;
        finish = -1;
        return true;
    }

    static int flow(int stage, int x, int y, int z) {
        if (stage >= COMPLETE || stage == DRAINED && x <= 0) return 0;
        return 1 + Math.floorMod(Math.abs(x) + (9 - y) + z - 2, 4);
    }

    int pipeFlow(int x, int y, int z) {
        if (!branched) return flow(stage,x,y,z);
        if (stage >= COMPLETE) return 0;
        if (y <= 3) {
            int bank = z <= 11 ? 0 : 1;
            if (isClosed(branch(x,bank))) return 0;
            int distance = Math.abs(z - (bank == 0 ? 7 : 19)) + Math.abs(Math.abs(x) - 10) + 4-y;
            return 1 + Math.floorMod(distance,4);
        }
        return flow(FIRST,x,y,z);
    }

    void apply(WorldServer world) {
        int key = stage * 16 + closed;
        int radius = branched ? 14 : 10;
        BlockPos center = at(0,0,12);
        if (applied == key || !world.isAreaLoaded(center.add(-radius,0,-radius), center.add(radius,9,radius), false)) return;
        for (int z = 2; z <= (branched ? 24 : 21); z++) for (int y = 2; y <= 9; y++) for (int x = -radius; x <= radius; x++) {
            BlockPos pos = at(x,y,z);
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() == LairDecor.PLAGUE_PIPE) {
                int phase = pipeFlow(x,y,z);
                if (state.getValue(PlaguePipe.FLOW) != phase) world.setBlockState(pos,state.withProperty(PlaguePipe.FLOW,phase),2);
            } else if (LairDecor.isPumpIndicator(state)) {
                boolean active = pipeFlow(x,branched ? 2 : y,z) != 0;
                if (state.getValue(LairDecor.PUMP_ACTIVE) != active) world.setBlockState(pos,state.withProperty(LairDecor.PUMP_ACTIVE,active),2);
            }
        }
        if (stage >= DRAINED) {
            for (int z = MOAT_FIRST; z <= MOAT_LAST; z++) for (int x = -MOAT_EDGE; x <= MOAT_EDGE; x++) {
                BlockPos pos = at(x,1,z);
                if (world.getBlockState(pos).getBlock() == LairDecor.PLAGUE_MOAT) world.setBlockState(pos,Blocks.AIR.getDefaultState(),2);
            }
        }
        for (int i = 0; i < valveCount(); i++) {
            if (world.getTileEntity(valve(i)) instanceof PumpValveTile) {
                boolean pose = i == pending ? pendingPose() : branched ? isClosed(i) : i < stage;
                ((PumpValveTile)world.getTileEntity(valve(i))).restore(pose, i == pending ? finish : -1);
            }
        }
        applied = key;
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Facing",forward.getHorizontalIndex());
        tag.setInteger("Stage",stage);
        tag.setLong("Finish",finish);
        if (branched) {
            tag.setBoolean("Branched",true);
            tag.setBoolean("Mirrored",mirrored);
            tag.setInteger("Closed",closed);
            tag.setInteger("Pending",pending);
        }
        return tag;
    }

    static PlaguePumpRoom read(NBTTagCompound tag) {
        PlaguePumpRoom room = new PlaguePumpRoom(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Facing")),
                tag.getBoolean("Branched"),tag.getBoolean("Mirrored"));
        room.stage = Math.max(FIRST,Math.min(COMPLETE,tag.getInteger("Stage")));
        room.closed = room.branched ? tag.getInteger("Closed") & 15 : 0;
        if (room.stage < COMPLETE && tag.hasKey("Finish") && tag.getLong("Finish") >= 0) {
            int i = room.branched ? tag.getInteger("Pending") : room.stage;
            if (i >= 0 && i < room.valveCount() && room.bank(i) == room.stage) {
                room.finish = tag.getLong("Finish");
                room.pending = i;
            }
        }
        return room;
    }
}
