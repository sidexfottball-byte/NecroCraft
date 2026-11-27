package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.UUID;

public final class SpiderGateTile extends TileEntity implements ITickable {
    private static final int TRAVEL_TICKS = 28;
    private BlockPos root;
    private EnumFacing forward = EnumFacing.NORTH;
    private long moveStart;
    private float from;
    private float destination;
    private UUID entrant;
    private int approachSide = -1;
    private boolean crossed;
    private int design = -1;
    private boolean lightPending = true;
    boolean removing;

    void link(BlockPos anchor, EnumFacing direction) {
        root = anchor;
        forward = direction;
        lightPending = true;
        markDirty();
    }

    public boolean isMaster() { return root != null && root.equals(pos); }

    boolean linked() { return root != null; }

    BlockPos root() { return root; }

    public EnumFacing forward() { return forward; }

    public int design() { return Math.max(0, design); }

    int column() {
        EnumFacing right = forward.rotateY();
        return (pos.getX() - root.getX()) * right.getFrontOffsetX()
                + (pos.getZ() - root.getZ()) * right.getFrontOffsetZ();
    }

    int fixtureLight() {
        if (root == null) return 0;
        int row = pos.getY() - root.getY();
        int column = column();
        if (row == SpiderGate.HEIGHT - 1 && (column == 1 || column == 2)) return 12;
        if (row == 0 && (column == 0 || column == SpiderGate.WIDTH - 1)) return 8;
        return 0;
    }

    private void refreshLight() {
        if (!lightPending) return;
        if (fixtureLight() == 0 || world.checkLightFor(EnumSkyBlock.BLOCK, pos)) lightPending = false;
    }

    @Nullable
    SpiderGateTile master() {
        if (root == null || world == null || !world.isBlockLoaded(root)) return null;
        SpiderGateTile tile = SpiderGate.tile(world, root);
        return tile != null && tile.isMaster() ? tile : null;
    }

    public float progress(float partialTicks) {
        if (world == null || from == destination) return destination;
        double ticks = Math.max(0, world.getTotalWorldTime() - moveStart + partialTicks);
        float t = (float) MathHelper.clamp(ticks / Math.max(1, TRAVEL_TICKS * Math.abs(destination - from)), 0, 1);
        return from + (destination - from) * t * t * (3 - 2 * t);
    }

    void openFor(EntityPlayer player) {
        if (destination != 0 || progress(0) > 0 || player.isSpectator()) return;
        if (sideOf(player) < 0 && !LairRoomEncounters.canPass(world, pos, player)) return;
        entrant = player.getUniqueID();
        approachSide = sideOf(player) > 0 ? 1 : -1;
        crossed = false;
        moveTo(1);
        if (world instanceof net.minecraft.world.WorldServer && approachSide < 0) {
            LairTorchSequence.onGateOpened((net.minecraft.world.WorldServer) world, pos);
        }
    }

    private double sideOf(EntityPlayer player) {
        return (player.posX - pos.getX() - .5) * forward.getDirectionVec().getX()
                + (player.posZ - pos.getZ() - .5) * forward.getDirectionVec().getZ();
    }

    @Override
    public void update() {
        if (world.isRemote || root == null || removing) return;
        if (lightPending && (world.getTotalWorldTime() + pos.getX() + pos.getZ()) % 10 == 0) refreshLight();
        if (!isMaster()) {
            if (world.getTotalWorldTime() % 20 == 0 && world.isBlockLoaded(root) && master() == null) {
                removing = true;
                world.setBlockToAir(pos);
            }
            return;
        }
        if (design < 0 && world instanceof WorldServer) selectDesign((WorldServer) world);
        float current = progress(0);
        if (destination == 1) {
            if (!crossed && entrant != null) {
                EntityPlayer player = world.getPlayerEntityByUUID(entrant);
                if (player == null || !player.isEntityAlive() || sideOf(player) * approachSide < -.65) {
                    crossed = true;
                    markDirty();
                }
            }
            if (crossed && current >= 1 && !occupied()) moveTo(0);
        } else if (current > 0 && occupied()) {
            crossed = true;
            moveTo(1);
        }
    }

    private void selectDesign(WorldServer server) {
        LairEntranceData lair = LairEntranceData.get(server);
        if (lair.entrance == null) return;
        if (pos.equals(SpiderLairLayout.at(lair, -2, 0, lair.layout.arena.start))) {
            design = 4;
        } else {
            for (int i = 0; i < lair.layout.gates.length; i++) {
                if (pos.equals(SpiderLairLayout.at(lair, -2, 0, lair.layout.gates[i]))) {
                    design = i;
                    break;
                }
            }
        }
        if (design >= 0) sync();
    }

    private boolean occupied() {
        return !world.getEntitiesWithinAABB(EntityLivingBase.class, openingBounds(.35),
                entity -> entity.isEntityAlive() && (!(entity instanceof EntityPlayer) || !((EntityPlayer) entity).isSpectator()))
                .isEmpty();
    }

    private AxisAlignedBB openingBounds(double depth) {
        BlockPos last = pos.offset(forward.rotateY(), SpiderGate.WIDTH - 1);
        double x1 = Math.min(pos.getX(), last.getX());
        double x2 = Math.max(pos.getX(), last.getX()) + 1;
        double z1 = Math.min(pos.getZ(), last.getZ());
        double z2 = Math.max(pos.getZ(), last.getZ()) + 1;
        if (forward.getAxis() == EnumFacing.Axis.Z) {
            z1 = pos.getZ() + .5 - depth;
            z2 = pos.getZ() + .5 + depth;
        } else {
            x1 = pos.getX() + .5 - depth;
            x2 = pos.getX() + .5 + depth;
        }
        return new AxisAlignedBB(x1, pos.getY(), z1, x2, pos.getY() + SpiderGate.HEIGHT, z2);
    }

    private void moveTo(float target) {
        from = progress(0);
        destination = target;
        moveStart = world.getTotalWorldTime();
        world.playSound(null, pos, target == 1 ? SoundEvents.BLOCK_IRON_DOOR_OPEN : SoundEvents.BLOCK_IRON_DOOR_CLOSE,
                SoundCategory.BLOCKS, .8F, .7F);
        sync();
    }

    void sync() {
        markDirty();
        IBlockState block = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, block, block, 2);
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() { return isMaster() ? openingBounds(.65) : new AxisAlignedBB(pos); }

    @Override
    public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }

    @Override
    public void onDataPacket(NetworkManager manager, SPacketUpdateTileEntity packet) { readFromNBT(packet.getNbtCompound()); }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        if (root != null) data.setLong("GateRoot", root.toLong());
        data.setInteger("Facing", forward.getHorizontalIndex());
        data.setLong("MoveStart", moveStart);
        data.setFloat("From", from);
        data.setFloat("Destination", destination);
        data.setInteger("ApproachSide", approachSide);
        data.setBoolean("Crossed", crossed);
        if (design >= 0) data.setInteger("Design", design);
        if (entrant != null) data.setUniqueId("Entrant", entrant);
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        root = data.hasKey("GateRoot") ? BlockPos.fromLong(data.getLong("GateRoot")) : null;
        forward = EnumFacing.getHorizontal(data.getInteger("Facing"));
        moveStart = data.getLong("MoveStart");
        from = data.getFloat("From");
        destination = data.getFloat("Destination");
        approachSide = data.getInteger("ApproachSide");
        crossed = data.getBoolean("Crossed");
        design = data.hasKey("Design") ? MathHelper.clamp(data.getInteger("Design"), 0, 4) : -1;
        entrant = data.hasUniqueId("Entrant") ? data.getUniqueId("Entrant") : null;
    }
}
