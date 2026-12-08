package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants.NBT;

import javax.annotation.Nullable;

public final class EntityLairPortal extends Entity {
    public static final float WIDTH = 2.2F;
    public static final float HEIGHT = 3.15F;
    private static final String DELAY = "necrocraft.lair_portal_ready";
    private static final String TICKETS = "necrocraft.lair_portal_tickets";
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(EntityLairPortal.class, DataSerializers.VARINT);
    private EnumFacing facing = EnumFacing.NORTH;
    private EnumFacing arrivalFacing = EnumFacing.NORTH;
    @Nullable private BlockPos landing;
    private long expiresAt;
    @Nullable private BlockPos siteEntry;
    private boolean outbound;
    @Nullable private BlockPos returnLanding;
    private EnumFacing returnFacing = EnumFacing.NORTH;

    public EntityLairPortal(World world) {
        super(world);
        setSize(WIDTH, HEIGHT);
        setNoGravity(true);
        noClip = true;
    }

    void prepare(BlockPos base, EnumFacing facing, @Nullable BlockPos landing, EnumFacing arrivalFacing) {
        this.facing = facing;
        fallbackTo(landing, arrivalFacing);
        setLocationAndAngles(base.getX() + .5, base.getY(), base.getZ() + .5, facing.getHorizontalAngle(), 0);
    }

    void fallbackTo(@Nullable BlockPos point, EnumFacing facing) {
        landing = point;
        arrivalFacing = facing;
    }

    public LairPortalKind kind() { return LairPortalKind.fromOrdinal(dataManager.get(KIND)); }

    void setKind(LairPortalKind kind) { dataManager.set(KIND, kind.ordinal()); }

    void route(boolean outbound, BlockPos siteEntry) {
        this.outbound = outbound;
        this.siteEntry = siteEntry.toImmutable();
    }

    void returnsTo(BlockPos point, EnumFacing facing) {
        returnLanding = point.toImmutable();
        returnFacing = facing;
    }

    boolean isReturnFor(BlockPos entry) { return !outbound && entry.equals(siteEntry); }

    AxisAlignedBB crossing() {
        double broad = WIDTH / 2.0;
        double thin = .21;
        double dx = facing.getAxis() == EnumFacing.Axis.X ? thin : broad;
        double dz = facing.getAxis() == EnumFacing.Axis.Z ? thin : broad;
        return new AxisAlignedBB(posX - dx, posY, posZ - dz, posX + dx, posY + HEIGHT, posZ + dz);
    }

    boolean linked() { return landing != null; }

    void expireAt(long tick) { expiresAt = tick; }

    boolean available() { return isEntityAlive() && (expiresAt == 0 || world.getTotalWorldTime() < expiresAt); }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (!available()) {
            setDead();
            return;
        }
        WorldServer serverWorld = (WorldServer) world;
        if (ticksExisted % 46 == 1 && !LairSoundscape.inside(LairEntranceData.get(serverWorld), this)) {
            world.playSound(null, getPosition(), LairSoundscape.PORTAL_PULSE, SoundCategory.AMBIENT, .72F, 1);
        }
        if (ticksExisted % 3 != 0) return;
        for (EntityPlayerMP player : world.getEntitiesWithinAABB(EntityPlayerMP.class, crossing(),
                entity -> entity.isEntityAlive() && !entity.isSpectator() && !entity.isRiding() && !entity.isBeingRidden())) {
            long now = Servants.worldTime(player);
            if (player.getEntityData().getLong(DELAY) > now) continue;
            player.getEntityData().setLong(DELAY, now + 40);
            if (landing == null && (siteEntry == null || outbound)) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair_portal.unlinked"), true);
                continue;
            }
            // A portal into a Queen's lair is a gate of rank S.
            if (outbound && NecroCraftConfig.GATES.lairsNeedRank && !GateSystem.mayEnter(player, GateRules.COUNT - 1)) continue;
            BlockPos destination = null;
            EnumFacing destinationFacing = arrivalFacing;
            String ticketKey = siteEntry == null ? null : world.provider.getDimension() + ":" + siteEntry.toLong();
            NBTTagCompound tickets = null;
            if (ticketKey != null && !outbound) {
                tickets = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getCompoundTag(TICKETS);
                NBTTagCompound ticket = tickets.getCompoundTag(ticketKey);
                if (ticket.hasKey("Landing", NBT.TAG_LONG)) {
                    BlockPos point = BlockPos.fromLong(ticket.getLong("Landing"));
                    destination = findReturnLanding(serverWorld, point, player);
                    if (destination != null) destinationFacing = EnumFacing.getHorizontal(ticket.getInteger("Facing"));
                }
            }
            if (destination == null) {
                if (landing == null || !canLand(serverWorld, landing, player)) {
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair_portal.blocked"), true);
                    continue;
                }
                destination = landing;
            }
            playSound(SoundEvents.BLOCK_PORTAL_TRAVEL, .42F, .93F);
            player.connection.setPlayerLocation(destination.getX() + .5, destination.getY(), destination.getZ() + .5,
                    destinationFacing.getHorizontalAngle(), 0);
            player.motionX = player.motionY = player.motionZ = 0;
            player.fallDistance = 0;
            if (ticketKey != null) {
                if (outbound && returnLanding != null) {
                    storeTicket(player, ticketKey, returnLanding);
                } else if (tickets != null) {
                    tickets.removeTag(ticketKey);
                }
            }
        }
    }

    @Nullable
    private BlockPos findReturnLanding(WorldServer world, BlockPos point, EntityPlayerMP player) {
        if (canLand(world, point, player)) return point;
        for (BlockPos candidate : BlockPos.getAllInBoxMutable(point.add(-2, -1, -2), point.add(2, 1, 2))) {
            if (candidate.getX() == point.getX() && candidate.getZ() == point.getZ()) continue;
            if (canLand(world, candidate, player)
                    && world.getEntitiesWithinAABB(EntityLairPortal.class, new AxisAlignedBB(candidate).grow(1),
                            EntityLairPortal::available).isEmpty()) return candidate.toImmutable();
        }
        return null;
    }

    private boolean canLand(WorldServer world, BlockPos point, EntityPlayerMP player) {
        if (!LairPortals.loadExistingArea(world, point, 1)) return false;
        if (siteEntry == null) return clearLanding(world, point, player);
        return world.isBlockLoaded(point, false) && world.isBlockLoaded(point.up(), false)
                && ServantAi.safeGround(world, point)
                && Servants.hasRoom(player, world, player.getEntityBoundingBox()
                        .offset(point.getX() + .5 - player.posX, point.getY() - player.posY, point.getZ() + .5 - player.posZ));
    }

    private void storeTicket(EntityPlayerMP player, String key, BlockPos point) {
        NBTTagCompound entityData = player.getEntityData();
        NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound tickets = persisted.getCompoundTag(TICKETS);
        NBTTagCompound ticket = new NBTTagCompound();
        ticket.setLong("Landing", point.toLong());
        ticket.setInteger("Facing", returnFacing.getHorizontalIndex());
        tickets.setTag(key, ticket);
        persisted.setTag(TICKETS, tickets);
        entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    static boolean clearLanding(WorldServer world, BlockPos point, Entity entity) {
        AxisAlignedBB bounds = new AxisAlignedBB(point.getX() + .18, point.getY(), point.getZ() + .18,
                point.getX() + .82, point.getY() + 1.82, point.getZ() + .82);
        return world.isBlockLoaded(point.up()) && ServantAi.safeGround(world, point)
                && Servants.hasRoom(entity, world, bounds);
    }

    @Override
    protected void entityInit() { dataManager.register(KIND, LairPortalKind.STANDARD.ordinal()); }

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) {
        facing = EnumFacing.getHorizontal(nbt.getInteger("Facing"));
        arrivalFacing = EnumFacing.getHorizontal(nbt.getInteger("ArrivalFacing"));
        landing = nbt.hasKey("Landing") ? BlockPos.fromLong(nbt.getLong("Landing")) : null;
        expiresAt = nbt.getLong("ExpiresAt");
        setKind(LairPortalKind.fromOrdinal(nbt.getInteger("Kind")));
        siteEntry = nbt.hasKey("SiteEntry", NBT.TAG_LONG) ? BlockPos.fromLong(nbt.getLong("SiteEntry")) : null;
        outbound = nbt.getBoolean("Outbound");
        returnLanding = nbt.hasKey("ReturnLanding", NBT.TAG_LONG) ? BlockPos.fromLong(nbt.getLong("ReturnLanding")) : null;
        returnFacing = EnumFacing.getHorizontal(nbt.getInteger("ReturnFacing"));
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {
        nbt.setInteger("Facing", facing.getHorizontalIndex());
        nbt.setInteger("ArrivalFacing", arrivalFacing.getHorizontalIndex());
        if (landing != null) nbt.setLong("Landing", landing.toLong());
        nbt.setLong("ExpiresAt", expiresAt);
        nbt.setInteger("Kind", kind().ordinal());
        if (siteEntry != null) {
            nbt.setLong("SiteEntry", siteEntry.toLong());
            nbt.setBoolean("Outbound", outbound);
        }
        if (returnLanding != null) {
            nbt.setLong("ReturnLanding", returnLanding.toLong());
            nbt.setInteger("ReturnFacing", returnFacing.getHorizontalIndex());
        }
    }
}
