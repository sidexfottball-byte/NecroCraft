package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

/** The covered wall panels are stable within one room, but their contents vary between rooms. */
final class PlagueOssuary {
    static final int COUNT = 12, TARGETS = 3;
    enum Result { REVEALED, WRONG, ALREADY, MATCH }
    final BlockPos origin;
    final EnumFacing forward;
    private final int[] glyphs = {0,1,2,3,4,5,3,4,5,3,4,5};
    private int uncovered, step;

    PlagueOssuary(BlockPos origin, EnumFacing forward) {
        this.origin = origin;
        this.forward = forward;
        Random random = new Random(origin.toLong() ^ 0x51D3C72BL);
        for (int i=COUNT-1; i>0; i--) {
            int j=random.nextInt(i+1), temp=glyphs[i];
            glyphs[i]=glyphs[j]; glyphs[j]=temp;
        }
    }

    static int x(int i) { return i < 4 ? -18 : i < 8 ? 18 : (i-8)*4+(i<10 ? -8 : -4); }
    static int z(int i) { return i<8 ? 4+5*(i%4) : 24; }
    EnumFacing facing(int i) { return i<4 ? forward.rotateY() : i<8 ? forward.rotateYCCW() : forward.getOpposite(); }
    BlockPos panel(int i) { return SpiderLairLayout.at(origin,forward,x(i),2,z(i)); }
    int index(BlockPos pos) {
        for (int i=0; i<COUNT; i++) if (panel(i).equals(pos)) return i;
        return -1;
    }
    int glyph(int i) { return glyphs[i]; }
    boolean revealed(int i) { return (uncovered & 1<<i) != 0; }
    boolean accepted(int i) { return glyph(i)<step; }
    int progress() { return step; }
    boolean complete() { return step==TARGETS; }

    Result touch(int i) {
        if (!revealed(i)) { uncovered |= 1<<i; return Result.REVEALED; }
        if (accepted(i) || complete()) return Result.ALREADY;
        if (glyph(i)!=step) return Result.WRONG;
        step++;
        return Result.MATCH;
    }

    IBlockState state(int i) {
        return LairDecor.onWall(LairDecor.glyph(glyph(i)),facing(i)).withProperty(LairDecor.MURAL_STATE,
                !revealed(i) ? 1 : accepted(i) ? 2 : 0);
    }

    void apply(WorldServer world) {
        for (int i=0;i<COUNT;i++) {
            BlockPos pos=panel(i);
            if (!world.isBlockLoaded(pos,false)) continue;
            IBlockState expected=state(i), current=world.getBlockState(pos);
            Block glyph=expected.getBlock();
            if (current!=expected && current.getBlock()==glyph) world.setBlockState(pos,expected,2);
        }
    }

    NBTTagCompound write() {
        NBTTagCompound tag=new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Facing",forward.getHorizontalIndex());
        tag.setInteger("Uncovered",uncovered);
        tag.setInteger("Step",step);
        return tag;
    }
    static PlagueOssuary read(NBTTagCompound tag) {
        PlagueOssuary room=new PlagueOssuary(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Facing")));
        room.uncovered=tag.getInteger("Uncovered") & ((1<<COUNT)-1);
        room.step=Math.max(0,Math.min(TARGETS,tag.getInteger("Step")));
        return room;
    }
}
