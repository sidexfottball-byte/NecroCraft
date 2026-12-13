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
    public static final int FIRST_THEMED_DESIGN = 5;
    private static final int LAST_THEMED_DESIGN = 8;
    private BlockPos root;
    private EnumFacing forward = EnumFacing.NORTH;
    private long legacyMoveStart = -1;
    private long openedAt = -1;
    private long clearSince = -1;
    private float motionAge;
    private boolean obstructed;
    private boolean motionSounded;
    private float from;
    private float destination;
    private UUID entrant;
    private int approachSide = -1;
    private boolean crossed;
    private int design = -1;
    private boolean grand;
    private boolean qa;
    private boolean externalLighting;
    private boolean lightPending = true;
    boolean removing;

    void link(BlockPos anchor, EnumFacing direction) {
        link(anchor, direction, 0, false);
    }

    void link(BlockPos anchor, EnumFacing direction, int design, boolean grand) {
        link(anchor, direction, design, grand, false);
    }

    void link(BlockPos anchor, EnumFacing direction, int design, boolean grand, boolean qa) {
        link(anchor, direction, design, grand, qa, false);
    }

    void link(BlockPos anchor, EnumFacing direction, int design, boolean grand, boolean qa, boolean externalLighting) {
        root = anchor;
        forward = direction;
        this.design = design;
        this.grand = grand;
        this.qa = qa;
        this.externalLighting = externalLighting;
        lightPending = true;
        markDirty();
    }

    public boolean isMaster() { return root != null && root.equals(pos); }

    boolean linked() { return root != null; }

    BlockPos root() { return root; }

    public EnumFacing forward() { return forward; }

    public int design() { return Math.max(0, design); }

    public boolean grand() { return grand; }
    boolean isQa() { return qa; }
    public int width() { return grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH; }
    public int height() { return grand ? SpiderGate.BOSS_HEIGHT : SpiderGate.HEIGHT; }

    int column() {
        EnumFacing right = forward.rotateY();
        return (pos.getX() - root.getX()) * right.getFrontOffsetX()
                + (pos.getZ() - root.getZ()) * right.getFrontOffsetZ();
    }

    int fixtureLight() {
        if (root == null || externalLighting) return 0;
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
        float age = age();
        if (world.isRemote && !obstructed) age += partialTicks;
        return progressAt(age);
    }

    private float age() {
        return legacyMoveStart < 0 || world == null || world.isRemote ? motionAge
                : MathHelper.clamp(world.getTotalWorldTime() - legacyMoveStart, 0, travelTicks());
    }

    private float progressAt(float age) {
        float duration = travelTicks();
        if (age >= duration) return destination;
        float t = age / duration;
        return from + (destination - from) * t * t * (3 - 2 * t);
    }

    public float swingAngle(float partialTicks) { return 90 * progress(partialTicks); }

    private float travelTicks() {
        return Math.max(1, (grand ? GRAND_TRAVEL_TICKS : TRAVEL_TICKS) * Math.abs(destination - from));
    }

    void openFor(EntityPlayer player) {
        if (player.isSpectator() || destination == 1) return;
        int side = sideOf(player) > 0 ? 1 : -1;
        if (!qa && side < 0 && (design >= FIRST_THEMED_DESIGN
                ? world instanceof WorldServer && !QueenDungeons.canPass((WorldServer) world, pos, player)
                : !LairRoomEncounters.canPass(world, pos, player))) return;
        if (!qa && side < 0 && design < FIRST_THEMED_DESIGN && world instanceof WorldServer)
            CrimsonCocoonRoom.onExit((WorldServer) world, pos, player);
        entrant = player.getUniqueID();
        approachSide = side;
        crossed = false;
        moveTo(1);
    }

    void openQa() {
        if (!qa || !isMaster() || destination == 1) return;
        entrant = null;
        crossed = false;
        moveTo(1);
    }

    boolean closeQa() {
        if (!qa || !isMaster() || occupied()) return false;
        if (destination != 0) moveTo(0);
        return true;
    }

    String qaState() {
        float current = progress(0);
        String motion = destination == 1 ? current == 1 ? "open" : "opening"
                : current == 0 ? "closed" : "closing";
        return motion + " " + Math.round(current * 100) + "%" + (obstructed ? " (paused)" : "")
                + ", sweep " + (occupied() ? "occupied" : "clear");
    }

    private double sideOf(EntityPlayer player) {
        return (player.posX - pos.getX() - .5) * forward.getDirectionVec().getX()
                + (player.posZ - pos.getZ() - .5) * forward.getDirectionVec().getZ();
    }

    @Override
    public void update() {
        if (root == null || removing) return;
        if (world.isRemote) {
            if (isMaster() && from != destination && !obstructed && motionAge < travelTicks()) motionAge++;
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
        if (!qa && design < 0 && world instanceof WorldServer) selectDesign((WorldServer) world);
        if (legacyMoveStart >= 0) {
            motionAge = age();
            if (destination == 1 && (from == destination || motionAge >= travelTicks())) openedAt = legacyMoveStart;
            legacyMoveStart = -1;
            markDirty();
        }
        long now = world.getTotalWorldTime();
        boolean puzzleGate = !qa && design >= FIRST_THEMED_DESIGN && world instanceof WorldServer
                && QueenDungeons.puzzleGateOpen((WorldServer) world, pos);
        if (puzzleGate && destination != 1) {
            entrant = null;
            moveTo(1);
        }
        if (from != destination && motionAge < travelTicks()) advance(now);
        if (!puzzleGate && destination == 1) {
            if (!crossed && entrant != null) {
                EntityPlayer player = world.getPlayerEntityByUUID(entrant);
                if (player == null || !player.isEntityAlive() || sideOf(player) * approachSide < -.65) {
                    crossed = true;
                    markDirty();
                }
            }
            if (openedAt >= 0 && (crossed || now - openedAt >= HOLD_TICKS)) {
                if (occupied()) clearSince = -1;
                else if (clearSince < 0) clearSince = now;
                else if (now - clearSince >= CLEAR_TICKS) moveTo(0);
            }
        }
    }

    private void advance(long now) {
        float nextAge = Math.min(motionAge + 1, travelTicks());
        if (blocked(nextAge)) {
            clearSince = -1;
            if (!obstructed) {
                obstructed = true;
                sync();
            }
            return;
        }
        boolean resumed = obstructed;
        if (obstructed) {
            if (clearSince < 0) clearSince = now;
            if (now - clearSince < CLEAR_TICKS) return;
            obstructed = false;
            clearSince = -1;
        }
        motionAge = nextAge;
        if (!motionSounded) {
            motionSounded = true;
            playMotionSound();
            if (destination == 1 && !qa && design < FIRST_THEMED_DESIGN && entrant != null
                    && approachSide < 0 && world instanceof WorldServer) {
                LairTorchSequence.onGateOpened((WorldServer) world, pos);
            }
        }
        if (destination == 1 && motionAge >= travelTicks()) openedAt = now;
        // Progress is tick-authoritative; only pause/resume transitions need a network update.
        if (resumed) sync();
        else world.markChunkDirty(pos, this);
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
        return !world.getEntitiesWithinAABB(EntityLivingBase.class, openingBounds(.5), SpiderGateTile::canObstruct)
                .isEmpty();
    }

    private static boolean canObstruct(EntityLivingBase entity) {
        return entity.isEntityAlive() && (!(entity instanceof EntityPlayer) || !((EntityPlayer) entity).isSpectator());
    }

    private boolean blocked(float nextAge) {
        if (destination == 0) return occupied();
        EnumFacing right = forward.rotateY();
        int width = width();
        double top = pos.getY() + height() - SpiderGate.TOP;
        double span = width / 2.0 - SpiderGate.POST;
        double thickness = SpiderGate.HINGE_DEPTH - SpiderGate.FRONT;
        double start = progressAt(motionAge), end = progressAt(nextAge);
        double halfAngle = (end - start) * Math.PI / 4;
        double angle = (start + end) * Math.PI / 4;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        // Expand the midpoint rectangle by an upper bound on travel over half the angular step.
        double pad = (span + thickness) * halfAngle;
        double centerX = (span * cos - thickness * sin) * .5;
        double centerZ = (span * sin + thickness * cos) * .5;
        double x = pos.getX() + .5, z = pos.getZ() + .5;
        return !world.getEntitiesWithinAABB(EntityLivingBase.class, openingBounds(.5), entity -> {
            if (!canObstruct(entity)) return false;
            AxisAlignedBB box = entity.getEntityBoundingBox();
            if (box.minY >= top) return false;
            double dx = (box.minX + box.maxX) * .5 - x, dz = (box.minZ + box.maxZ) * .5 - z;
            double depth = dx * forward.getFrontOffsetX() + dz * forward.getFrontOffsetZ() + SpiderGate.HINGE_DEPTH - .5;
            double hx = (box.maxX - box.minX) * .5, hz = (box.maxZ - box.minZ) * .5;
            boolean alongX = right.getAxis() == EnumFacing.Axis.X;
            double acrossRadius = alongX ? hx : hz, depthRadius = alongX ? hz : hx;
            // The leaves never go behind the hinge. Let players open from that side without backing off.
            if (depth + depthRadius <= 1e-7) return false;
            double across = .5 + dx * right.getFrontOffsetX() + dz * right.getFrontOffsetZ();
            double depthOffset = depth - centerZ;
            return touchesLeaf(across - SpiderGate.POST - centerX, depthOffset, acrossRadius, depthRadius,
                    cos, sin, span * .5, thickness * .5, pad)
                    || touchesLeaf(width - across - SpiderGate.POST - centerX, depthOffset, acrossRadius, depthRadius,
                    cos, sin, span * .5, thickness * .5, pad);
        }).isEmpty();
    }

    private static boolean touchesLeaf(double x, double z, double hx, double hz,
                                       double cos, double sin, double halfSpan, double halfDepth, double pad) {
        // Separating axes of the entity's AABB and the rotated leaf, in hinge-local coordinates.
        return Math.abs(x) < hx + halfSpan * cos + halfDepth * sin + pad
                && Math.abs(z) < hz + halfSpan * sin + halfDepth * cos + pad
                && Math.abs(x * cos + z * sin) < halfSpan + hx * cos + hz * sin + pad
                && Math.abs(z * cos - x * sin) < halfDepth + hx * sin + hz * cos + pad;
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
        legacyMoveStart = -1;
        openedAt = target == 1 && from == target ? world.getTotalWorldTime() : -1;
        motionAge = 0;
        motionSounded = false;
        clearSince = -1;
        obstructed = from != destination && destination == 1 && blocked(Math.min(1, travelTicks()));
        sync();
    }

    private void playMotionSound() {
        BlockPos soundAt = pos.offset(forward.rotateY(), width() / 2 - 1).up(height() / 2);
        world.playSound(null, soundAt, destination == 1 ? LairSoundscape.GATE_OPEN : LairSoundscape.GATE_CLOSE,
                SoundCategory.BLOCKS, grand ? 1.3F : .9F, grand ? .70F : 1F);
    }

    void sync() {
        markDirty();
        IBlockState block = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, block, block, 2);
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() { return isMaster() ? openingBounds(width()*.6+1).grow(.5,.2,.5) : new AxisAlignedBB(pos); }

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
        data.setFloat("MotionAge", age());
        data.setLong("OpenedAt", openedAt);
        data.setBoolean("Obstructed", obstructed);
        data.setBoolean("MotionSounded", motionSounded);
        data.setFloat("From", from);
        data.setFloat("Destination", destination);
        data.setInteger("ApproachSide", approachSide);
        data.setBoolean("Crossed", crossed);
        if (design >= 0) data.setInteger("Design", design);
        if (grand) data.setBoolean("Grand", true);
        if (qa) data.setBoolean("QaGate", true);
        if (externalLighting) data.setBoolean("ExternalLighting", true);
        if (entrant != null) data.setUniqueId("Entrant", entrant);
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        root = data.hasKey("GateRoot") ? BlockPos.fromLong(data.getLong("GateRoot")) : null;
        forward = EnumFacing.getHorizontal(data.getInteger("Facing"));
        legacyMoveStart = data.hasKey("MotionAge") || !data.hasKey("MoveStart") ? -1 : data.getLong("MoveStart");
        motionAge = data.getFloat("MotionAge");
        openedAt = data.hasKey("OpenedAt") ? data.getLong("OpenedAt") : -1;
        obstructed = data.getBoolean("Obstructed");
        motionSounded = legacyMoveStart >= 0 || data.getBoolean("MotionSounded");
        clearSince = -1;
        from = data.getFloat("From");
        destination = data.getFloat("Destination");
        approachSide = data.getInteger("ApproachSide");
        crossed = data.getBoolean("Crossed");
        design = data.hasKey("Design") ? MathHelper.clamp(data.getInteger("Design"), 0, LAST_THEMED_DESIGN) : -1;
        grand = data.getBoolean("Grand");
        qa = data.getBoolean("QaGate");
        externalLighting = data.getBoolean("ExternalLighting");
        lightPending = true;
        entrant = data.hasUniqueId("Entrant") ? data.getUniqueId("Entrant") : null;
    }
}
