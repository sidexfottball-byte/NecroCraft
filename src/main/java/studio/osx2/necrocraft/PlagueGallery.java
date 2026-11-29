package studio.osx2.necrocraft;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

/** Nine sockets in three lanes, with one gate tether in each lane. */
final class PlagueGallery {
    static final int COUNT = 9, END = 23;
    final BlockPos origin;
    final EnumFacing forward;
    final int active;
    private int used, applied = -1;

    private PlagueGallery(BlockPos origin, EnumFacing forward, int active) {
        this.origin = origin;
        this.forward = forward;
        this.active = active;
    }

    static PlagueGallery create(BlockPos origin, EnumFacing forward) {
        int shift = Math.floorMod((origin.getX() >> 4) + 2 * (origin.getZ() >> 4), 3);
        int mask = 0;
        for (int lane=0;lane<3;lane++) mask |= 1 << (3*lane + (lane+shift)%3);
        return new PlagueGallery(origin,forward,mask);
    }

    static int x(int i) { return (i/3-1)*7; }
    static int z(int i) { return 6+6*(i%3); }
    BlockPos at(int x,int y,int z) { return SpiderLairLayout.at(origin,forward,x,y,z); }
    BlockPos socket(int i) { return at(x(i),2,z(i)); }
    int index(BlockPos pos) {
        for (int i=0;i<COUNT;i++) if (socket(i).equals(pos)) return i;
        return -1;
    }
    boolean active(int i) { return (active & 1 << i) != 0; }
    boolean used(int i) { return (used & 1 << i) != 0; }
    boolean touch(int i) {
        if (i < 0 || i >= COUNT || used(i)) return false;
        used |= 1 << i;
        return true;
    }
    boolean trap(int i) { return i == (active(0) ? 1 : 0) || i == (active(6) ? 7 : 6); }
    int progress() { return Integer.bitCount(used & active); }
    boolean complete() { return (used & active) == active; }

    void apply(WorldServer world) {
        BlockPos center = at(0,0,13);
        if (applied == used || !world.isAreaLoaded(center.add(-10,0,-10),center.add(10,5,10),false)) return;
        for (int i=0;i<COUNT;i++) if (used(i)) {
            slack(world,socket(i),LairDecor.GALLERY_COCOON);
            if (active(i)) {
                slack(world,at(x(i),3,z(i)),LairDecor.GALLERY_THREAD);
                for (int z=z(i);z<=END;z++) slack(world,at(x(i),4,z),LairDecor.GALLERY_THREAD);
            }
        }
        applied = used;
    }

    private void slack(WorldServer world, BlockPos pos, net.minecraft.block.Block block) {
        net.minecraft.block.state.IBlockState s=world.getBlockState(pos);
        if (s.getBlock()==block && !s.getValue(LairDecor.GALLERY_LOOSE)) world.setBlockState(pos,s.withProperty(LairDecor.GALLERY_LOOSE,true),2);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Facing",forward.getHorizontalIndex());
        tag.setInteger("Active",active);
        tag.setInteger("Used",used);
        return tag;
    }

    static PlagueGallery read(NBTTagCompound tag) {
        int mask = tag.getInteger("Active") & 511;
        BlockPos pos = BlockPos.fromLong(tag.getLong("Origin"));
        EnumFacing face = EnumFacing.getHorizontal(tag.getInteger("Facing"));
        PlagueGallery room = create(pos,face);
        if (Integer.bitCount(mask&7)==1 && Integer.bitCount(mask&56)==1 && Integer.bitCount(mask&448)==1) room = new PlagueGallery(pos,face,mask);
        room.used = tag.getInteger("Used") & 511;
        return room;
    }
}
