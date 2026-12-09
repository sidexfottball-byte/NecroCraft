package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandException;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.function.Supplier;

final class LairBuildWork {
    static final int FLAGS = 2 | 16;

    interface Cursor {
        boolean advance();
        BlockPos position();
        IBlockState state();
    }

    interface EditCheck {
        void check(BlockPos pos) throws CommandException;
    }

    interface Finish {
        void run() throws CommandException;
    }

    private final WorldServer world;
    private final Supplier<Cursor> blocks;
    private final Cursor writing;
    private final EditCheck check;
    private final Finish finish;
    private final String failedKey;
    private final IBlockState undone;
    private Cursor rollback;
    private int written;

    LairBuildWork(WorldServer world, Supplier<Cursor> blocks, EditCheck check, Finish finish, String failedKey) {
        this(world, blocks, check, finish, failedKey, Blocks.AIR.getDefaultState());
    }

    /** "undone" is what a failed build leaves where it had written: air in the sky, stone underground. */
    LairBuildWork(WorldServer world, Supplier<Cursor> blocks, EditCheck check, Finish finish, String failedKey, IBlockState undone) {
        this.undone = undone;
        this.world = world;
        this.blocks = blocks;
        this.writing = blocks.get();
        this.check = check;
        this.finish = finish;
        this.failedKey = failedKey;
    }

    boolean advance(long deadline) throws CommandException {
        // Chunks of the empty world of the lairs cost almost nothing to make, and with nobody in them they are dropped again at once:
        // there a tick may meet many cold chunks, while ordinary terrain gets one.
        int coldLimit = LairWorld.is(world) ? 48 : 1, coldNow = 0;
        do {
            if (!writing.advance()) {
                finish.run();
                return true;
            }
            BlockPos pos = writing.position();
            // Writing into an unloaded chunk generates it on the server thread: allow one such chunk per tick, then stop.
            boolean cold = !world.isBlockLoaded(pos);
            check.check(pos);
            if (!world.getBlockState(pos).equals(writing.state()) && !world.setBlockState(pos, writing.state(), FLAGS)) {
                throw new CommandException(failedKey, pos.getX(), pos.getY(), pos.getZ());
            }
            written++;
            if (cold && ++coldNow >= coldLimit) return false;
        } while (System.nanoTime() < deadline);
        return false;
    }

    boolean undo(long deadline) {
        if (written == 0) return true;
        if (rollback == null) rollback = blocks.get();
        do {
            rollback.advance();
            BlockPos pos = rollback.position();
            if (!world.isBlockLoaded(pos)) {
                written--;
                continue;
            }
            if (world.getBlockState(pos).equals(rollback.state())) {
                world.setBlockState(pos, undone, FLAGS);
            }
            written--;
        } while (written > 0 && System.nanoTime() < deadline);
        return written == 0;
    }
}
