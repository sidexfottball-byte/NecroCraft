package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;

public final class PumpValveTile extends TileEntity implements ITickable {
    private long start = Long.MIN_VALUE;
    private boolean open;

    private long age() { return start == Long.MIN_VALUE ? PumpMotion.DURATION : Math.max(0, world.getTotalWorldTime() - start); }

    public float angle(float partial) { return PumpMotion.angle(age() + partial, open); }

    void restore(boolean opened, long finish) {
        long desired = finish < 0 ? Long.MIN_VALUE : finish - PumpMotion.DURATION;
        if (open == opened && (start == desired || finish < 0 && age() >= PumpMotion.DURATION)) return;
        start = desired;
        open = opened;
        markDirty();
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 2);
    }

    void startTurn(boolean pose, long finish) {
        restore(pose, finish);
        playTurn();
    }

    void turn() {
        if (world.isRemote || age() < PumpMotion.DURATION) return;
        restore(!open, world.getTotalWorldTime() + PumpMotion.DURATION);
        playTurn();
    }

    private void playTurn() {
        world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS, .36F, .73F);
    }

    @Override public void update() {
        if (!world.isRemote && start != Long.MIN_VALUE && age() == PumpMotion.DURATION) {
            world.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, .63F, .65F);
            if (world instanceof net.minecraft.world.WorldServer) QueenDungeons.finishPump((net.minecraft.world.WorldServer)world, pos);
        }
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setBoolean("OpenPose", open);
        tag.setLong("TurnStart", start);
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        open = tag.getBoolean("OpenPose");
        start = tag.hasKey("TurnStart") ? tag.getLong("TurnStart") : Long.MIN_VALUE;
    }

    @Override public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = writeToNBT(new NBTTagCompound());
        tag.setInteger("TurnAge", (int)Math.min(PumpMotion.DURATION, age()));
        return tag;
    }

    @Override public void handleUpdateTag(NBTTagCompound tag) {
        readFromNBT(tag);
        if (world != null && tag.hasKey("TurnAge")) {
            int age = Math.max(0, tag.getInteger("TurnAge"));
            start = age >= PumpMotion.DURATION ? Long.MIN_VALUE : world.getTotalWorldTime() - age;
        }
    }

    @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
    @Override public void onDataPacket(NetworkManager manager, SPacketUpdateTileEntity packet) { handleUpdateTag(packet.getNbtCompound()); }
}
