package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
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
    private static final int GRAND_TRAVEL_TICKS = 40;
    private static final int HOLD_TICKS = 8 * 20;
    private static final int CLEAR_TICKS = 10;
    private BlockPos root;
    private EnumFacing forward = EnumFacing.NORTH;
    private long moveStart;
    private long clearSince = -1;
    private float clientElapsed;
    private float from;
    private float destination;
    private UUID entrant;
    private int approachSide = -1;
    private boolean crossed;
    private int design = -1;
    private boolean grand;
    private boolean lightPending = true;
    boolean removing;

    void link(BlockPos anchor, EnumFacing direction) {
        link(anchor, direction, 0, false);
    }

    void link(BlockPos anchor, EnumFacing direction, int design, boolean grand) {
        root = anchor;
        forward = direction;
        this.design = design;
        this.grand = grand;
        lightPending = true;
        markDirty();
    }

    public boolean isMaster() { return root != null && root.equals(pos); }

    boolean linked() { return root != null; }

    BlockPos root() { return root; }

    public EnumFacing forward() { return forward; }

    public int design() { return Math.max(0, design); }

    public boolean grand() { return grand; }
    public int width() { return grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH; }
    public int height() { return grand ? SpiderGate.BOSS_HEIGHT : SpiderGate.HEIGHT; }

    int column() {
        EnumFacing right = forward.rotateY();
        return (pos.getX() - root.getX()) * right.getFrontOffsetX()
                + (pos.getZ() - root.getZ()) * right.getFrontOffsetZ();
    }

    int fixtureLight() {
        if (root == null) return 0;
        int row = pos.getY() - root.getY();
        int column = column();
        int width = width();
        if (row == height() - 1 && (column == width / 2 - 1 || column == width / 2)) return grand ? 15 : 12;
        if ((row == 0 || grand && row == height() / 2) && (column == 0 || column == width - 1)) return grand ? 12 : 8;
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
        double elapsed = (world.isRemote ? clientElapsed : world.getTotalWorldTime() - moveStart) + partialTicks;
        float t = (float) MathHelper.clamp(elapsed / travelTicks(), 0, 1);
        return from + (destination - from) * t * t * (3 - 2 * t);
    }

    public float swingAngle(float partialTicks) { return 90 * progress(partialTicks); }

    private float travelTicks() {
        return Math.max(1, (grand ? GRAND_TRAVEL_TICKS : TRAVEL_TICKS) * Math.abs(destination - from));
    }

    void openFor(EntityPlayer player) {
        if (player.isSpectator()) return;
        int side = sideOf(player) > 0 ? 1 : -1;
        if (destination == 1) {
            if (!crossed) {
                crossed = true;
                markDirty();
            }
            return;
        }
        if (side < 0 && !LairRoomEncounters.canPass(world, pos, player)) return;
        entrant = player.getUniqueID();
        approachSide = side;
        crossed = false;
        moveTo(1);
        if (world instanceof WorldServer && approachSide < 0) {
            LairTorchSequence.onGateOpened((WorldServer) world, pos);
        }
    }

    private double sideOf(EntityPlayer player) {
        return (player.posX - pos.getX() - .5) * forward.getDirectionVec().getX()
                + (player.posZ - pos.getZ() - .5) * forward.getDirectionVec().getZ();
    }

    @Override
    public void update() {
        if (root == null || removing) return;
        if (world.isRemote) {
            if (isMaster() && from != destination && clientElapsed < travelTicks()) clientElapsed++;
            return;
        }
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
            if (current >= 1 && (crossed || world.getTotalWorldTime() - moveStart >= HOLD_TICKS)) {
                long now = world.getTotalWorldTime();
                if (occupied()) clearSince = -1;
                else if (clearSince < 0) clearSince = now;
                else if (now - clearSince >= CLEAR_TICKS) moveTo(0);
            }
        } else if (current > 0 && occupied()) {
            crossed = true;
            moveTo(1);
        }
    }

    private void selectDesign(WorldServer server) {
        LairEntranceData lair = LairEntranceData.get(server);
        if (lair.entrance == null) {
            design = 0;
            markDirty();
            return;
        }
        design = 0;
        if (pos.equals(lair.layout.arenaGateRoot(lair))) {
            design = 4;
        } else {
            for (int i = 0; i < lair.layout.gates.length; i++) {
                if (pos.equals(SpiderLairLayout.at(lair, -2, 0, lair.layout.gates[i]))) {
                    design = i;
                    break;
                }
            }
        }
        if (design == 0) markDirty();
        else sync();
    }

    private boolean occupied() {
        return !world.getEntitiesWithinAABB(EntityLivingBase.class, openingBounds(.5),
                entity -> entity.isEntityAlive() && (!(entity instanceof EntityPlayer) || !((EntityPlayer) entity).isSpectator()))
                .isEmpty();
    }

    private AxisAlignedBB openingBounds(double depth) {
        BlockPos last = pos.offset(forward.rotateY(), width() - 1);
        double sweep = width() / 2.0 + .25;
        double x1 = Math.min(pos.getX(), last.getX());
        double x2 = Math.max(pos.getX(), last.getX()) + 1;
        double z1 = Math.min(pos.getZ(), last.getZ());
        double z2 = Math.max(pos.getZ(), last.getZ()) + 1;
        switch (forward) {
            case NORTH: z1 = pos.getZ() + .5 - sweep; z2 = pos.getZ() + .5 + depth; break;
            case SOUTH: z1 = pos.getZ() + .5 - depth; z2 = pos.getZ() + .5 + sweep; break;
            case WEST: x1 = pos.getX() + .5 - sweep; x2 = pos.getX() + .5 + depth; break;
            case EAST: x1 = pos.getX() + .5 - depth; x2 = pos.getX() + .5 + sweep; break;
            default: break;
        }
        return new AxisAlignedBB(x1, pos.getY(), z1, x2, pos.getY() + height(), z2);
    }

    private void moveTo(float target) {
        from = progress(0);
        destination = target;
        moveStart = world.getTotalWorldTime();
        clearSince = -1;
        BlockPos soundAt = pos.offset(forward.rotateY(), width() / 2 - 1).up(height() / 2);
        world.playSound(null, soundAt, target == 1 ? LairSoundscape.GATE_OPEN : LairSoundscape.GATE_CLOSE,
                SoundCategory.BLOCKS, grand ? 1.3F : .9F, grand ? .70F : 1F);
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
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound data = writeToNBT(new NBTTagCompound());
        if (world != null && from != destination) {
            data.setFloat("MotionAge", MathHelper.clamp(world.getTotalWorldTime() - moveStart, 0, travelTicks()));
        }
        return data;
    }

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
        if (grand) data.setBoolean("Grand", true);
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
        grand = data.getBoolean("Grand");
        clientElapsed = data.getFloat("MotionAge");
        lightPending = true;
        entrant = data.hasUniqueId("Entrant") ? data.getUniqueId("Entrant") : null;
    }
}
