package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;

/** Two latched banks of valves; the original two-valve rooms retain their saved layout. */
final class PlaguePumpRoom {
    static final int FIRST = 0, DRAINED = 1, COMPLETE = 2;
    static final int MOAT_FIRST = 11, MOAT_LAST = 14, MOAT_EDGE = 7;
    final BlockPos origin;
    final EnumFacing forward;
    static final int BURST_DELAY = 140;
    final boolean branched, mirrored;
    /** Hard rooms burst when the wrong valve of the current bank stays shut. Older rooms never do. */
    private boolean hard;
    private long wrongSince = -1;
    int stage;
    long finish = -1;
    int pending = -1;
    private int closed, applied = -1;
    private int queued = -1, cursor;
    private List<BlockPos> fixtures;
    private long checked = Long.MIN_VALUE;

    private PlaguePumpRoom(BlockPos origin, EnumFacing forward, boolean branched, boolean mirrored) {
        this.origin = origin;
        this.forward = forward;
        this.branched = branched;
        this.mirrored = mirrored;
    }

    static PlaguePumpRoom create(BlockPos origin, EnumFacing forward) {
        PlaguePumpRoom room = new PlaguePumpRoom(origin, forward, true, (((origin.getX() >> 4) ^ (origin.getZ() >> 4)) & 1) != 0);
        room.hard = true;
        return room;
    }

    boolean hard() { return hard; }

    private long lastSpurt = -1000;

    /** Open valves of the current bank that spit acid now. Empty when not due. */
    java.util.List<BlockPos> spurting(long now) {
        java.util.List<BlockPos> result = new ArrayList<>();
        if (!hard || !branched || stage >= COMPLETE || now - lastSpurt < 60) return result;
        lastSpurt = now;
        for (int i = 2 * stage; i < 2 * stage + 2; i++) if (!isClosed(i) && pending != i) result.add(valve(i));
        return result;
    }

    /**
     * Over-pressure: the decoy valve of the current bank has been closed for too long while the right one is still
     * open. The decoy valve springs open again. Returns true when that happened.
     */
    boolean burst(long now) {
        if (!hard || !branched || stage >= COMPLETE || pending >= 0) { wrongSince = -1; return false; }
        int right = target(stage), wrong = right ^ 1;
        if (isClosed(wrong) && !isClosed(right)) {
            if (wrongSince < 0) wrongSince = now;
            if (now - wrongSince >= BURST_DELAY) {
                closed &= ~(1 << wrong);
                wrongSince = -1;
                return true;
            }
        } else wrongSince = -1;
        return false;
    }

    int lastBurstValve() { return branched ? target(Math.min(stage, 1)) ^ 1 : 0; }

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
        long now = world.getTotalWorldTime();
        if (applied == key || checked == now) return;
        int radius = branched ? 14 : 10;
        BlockPos center = at(0,0,12);
        if (!world.isAreaLoaded(center.add(-radius,0,-radius), center.add(radius,9,radius), false)) return;
        checked = now;
        if (fixtures == null) {
            fixtures = new ArrayList<>();
            for (int z=2; z<=(branched?24:21); z++) for (int y=2; y<=9; y++) for (int x=-radius; x<=radius; x++) {
                IBlockState state = world.getBlockState(at(x,y,z));
                if (state.getBlock()==LairDecor.PLAGUE_PIPE || LairDecor.isPumpIndicator(state)) fixtures.add(new BlockPos(x,y,z));
            }
            for (int z=MOAT_FIRST; z<=MOAT_LAST; z++) for (int x=-MOAT_EDGE; x<=MOAT_EDGE; x++)
                fixtures.add(new BlockPos(x,1,z));
        }
        if (queued != key) {
            queued = key;
            cursor = 0;
        }
        for (int budget=16; cursor<fixtures.size() && budget>0; cursor++) {
            BlockPos local = fixtures.get(cursor);
            int x=local.getX(), y=local.getY(), z=local.getZ();
            BlockPos pos = at(x,y,z);
            IBlockState state = world.getBlockState(pos);
            IBlockState next = state;
            if (state.getBlock() == LairDecor.PLAGUE_PIPE) {
                next = state.withProperty(PlaguePipe.FLOW,pipeFlow(x,y,z));
            } else if (LairDecor.isPumpIndicator(state)) {
                next = state.withProperty(LairDecor.PUMP_ACTIVE,pipeFlow(x,branched?2:y,z)!=0);
            } else if (stage >= DRAINED && y==1 && state.getBlock()==LairDecor.PLAGUE_MOAT) next=Blocks.AIR.getDefaultState();
            if (next != state) {
                world.setBlockState(pos,next,2|16);
                budget--;
            }
        }
        if (cursor<fixtures.size()) return;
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
            if (hard) tag.setBoolean("Hard",true);
            tag.setInteger("Pending",pending);
        }
        return tag;
    }

    static PlaguePumpRoom read(NBTTagCompound tag) {
        PlaguePumpRoom room = new PlaguePumpRoom(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Facing")),
                tag.getBoolean("Branched"),tag.getBoolean("Mirrored"));
        room.hard = room.branched && tag.getBoolean("Hard");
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
