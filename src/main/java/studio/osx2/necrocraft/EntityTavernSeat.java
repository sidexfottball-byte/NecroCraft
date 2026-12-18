package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.EntityRegistry;

/** An invisible seat that holds one rider on a chair, stool or bench. It never outlives its rider and is never saved. */
public final class EntityTavernSeat extends Entity {
    private BlockPos anchor = BlockPos.ORIGIN;

    public EntityTavernSeat(World world) {
        super(world);
        noClip = true;
        // The height is where a rider who stands up is put back: just above the cushion.
        setSize(0.01F, 0.6F);
    }

    public EntityTavernSeat(World world, BlockPos block, double x, double y, double z) {
        this(world);
        anchor = block;
        setPosition(x, y, z);
    }

    /** The block this seat belongs to. */
    BlockPos anchor() { return anchor; }

    public static void register(Object mod) {
        EntityRegistry.registerModEntity(new ResourceLocation(NecroCraft.ID, "tavern_seat"), EntityTavernSeat.class, "tavern_seat", 141, mod, 64, 20, false);
    }

    @Override protected void entityInit() {}

    @Override public double getMountedYOffset() { return 0; }

    @Override protected boolean canFitPassenger(Entity passenger) { return getPassengers().isEmpty(); }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (getPassengers().isEmpty() || world.isAirBlock(anchor) || ticksExisted > 2 && anchor.equals(BlockPos.ORIGIN)) setDead();
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }

    @Override public boolean writeToNBTAtomically(NBTTagCompound tag) { return false; }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) { setDead(); }

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
