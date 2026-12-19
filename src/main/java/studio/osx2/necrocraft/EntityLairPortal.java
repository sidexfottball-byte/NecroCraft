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
    private static final DataParameter<Boolean> BACK = EntityDataManager.createKey(EntityLairPortal.class, DataSerializers.BOOLEAN);
    /** 0 an ordinary portal, 1 the one a rune map opens beside a rune stone, 2 its twin at the temple that leads home. */
    private static final DataParameter<Integer> TEMPLE = EntityDataManager.createKey(EntityLairPortal.class, DataSerializers.VARINT);
    private EnumFacing facing = EnumFacing.NORTH;
    private EnumFacing arrivalFacing = EnumFacing.NORTH;
    @Nullable private BlockPos landing;
    private long expiresAt;
    @Nullable private BlockPos siteEntry;
    private boolean outbound;
    @Nullable private BlockPos returnLanding;
    private EnumFacing returnFacing = EnumFacing.NORTH;
    /** The dimension this portal leads to, or HERE for the one it stands in. */
    static final int HERE = Integer.MIN_VALUE;
    private int targetDim = HERE;
    /** Opened where a boss fell: it takes everyone straight back to the overworld, to where they came in from. */
    private boolean homeward;
    /** A temple portal whose temple is not finished yet: the one who comes through is told to wait. */
    private boolean rising;

    void rising(boolean value) { rising = value; }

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

    /** The portal inside a lair, or on the surface to go back: not the way in. */
    public boolean back() { return dataManager.get(BACK); }

    void route(boolean outbound, BlockPos siteEntry) {
        this.outbound = outbound;
        dataManager.set(BACK, !outbound);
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

    void temple(int mode) { dataManager.set(TEMPLE, mode); }

    public int templeMode() { return dataManager.get(TEMPLE); }

    void toDimension(int dimension) { targetDim = dimension; }

    /** The dimension of the lair: where this portal leads when it is the way in, where it stands when it is the way out. */
    private int lairDimension() { return outbound && targetDim != HERE ? targetDim : world.provider.getDimension(); }

    @Nullable
    private WorldServer destination(WorldServer here) {
        if (targetDim == HERE || targetDim == here.provider.getDimension()) return here;
        return here.getMinecraftServer().getWorld(targetDim);
    }

    private static void send(EntityPlayerMP player, WorldServer to, BlockPos at, float yaw) {
        if (player.world != to) PenaltyZone.move(player, to.provider.getDimension(), at.getX() + .5, at.getY(), at.getZ() + .5);
        player.connection.setPlayerLocation(at.getX() + .5, at.getY(), at.getZ() + .5, yaw, 0);
    }

    void expireAt(long tick) { expiresAt = tick; }

    /** The world tick the portal closes at, or 0 when it stays. */
    long expiresAt() { return expiresAt; }

    void homeward() {
        homeward = true;
        dataManager.set(BACK, true);
    }

    boolean isHomeward() { return homeward; }

    /** Back to the overworld: to the spot the player left for this world of lairs, or to the world spawn. */
    private void goHome(EntityPlayerMP player) {
        WorldServer home = player.getServer().getWorld(0);
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound tickets = persisted.getCompoundTag(TICKETS);
        String prefix = world.provider.getDimension() + ":", used = null;
        BlockPos at = null;
        EnumFacing face = facing;
        for (String key : tickets.getKeySet()) {
            NBTTagCompound ticket = tickets.getCompoundTag(key);
            if ((siteEntry == null ? !key.startsWith(prefix) : !key.equals(prefix+siteEntry.toLong()))
                    || !ticket.hasKey("Landing", NBT.TAG_LONG)) continue;
            BlockPos found = findReturnLanding(home, BlockPos.fromLong(ticket.getLong("Landing")), player);
            if (found == null) continue;
            at = found;
            face = EnumFacing.getHorizontal(ticket.getInteger("Facing"));
            used = key;
            break;
        }
        if (at == null) at = home.getTopSolidOrLiquidBlock(home.getSpawnPoint());
        playSound(SoundEvents.BLOCK_PORTAL_TRAVEL, .42F, .93F);
        send(player, home, at, face.getHorizontalAngle());
        player.motionX = player.motionY = player.motionZ = 0;
        player.fallDistance = 0;
        if (used != null) {
            tickets.removeTag(used);
            persisted.setTag(TICKETS, tickets);
            player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        }
    }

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
            if (homeward) {
                goHome(player);
                continue;
            }
            if (landing == null && (siteEntry == null || outbound)) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair_portal.unlinked"), true);
                continue;
            }
            // A portal into a Queen's lair is a gate of the rank of that Queen.
            if (outbound && NecroCraftConfig.GATES.lairsNeedRank && !GateSystem.mayEnter(player, kind().rank())) continue;
            BlockPos destination = null;
            EnumFacing destinationFacing = arrivalFacing;
            WorldServer destWorld = destination(serverWorld);
            if (destWorld == null) continue;
            String ticketKey = siteEntry == null ? null : lairDimension() + ":" + siteEntry.toLong();
            NBTTagCompound tickets = null;
            if (ticketKey != null && !outbound) {
                tickets = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getCompoundTag(TICKETS);
                NBTTagCompound ticket = tickets.getCompoundTag(ticketKey);
                if (ticket.hasKey("Landing", NBT.TAG_LONG)) {
                    BlockPos point = BlockPos.fromLong(ticket.getLong("Landing"));
                    destination = findReturnLanding(destWorld, point, player);
                    if (destination != null) destinationFacing = EnumFacing.getHorizontal(ticket.getInteger("Facing"));
                }
            }
            if (destination == null) {
                if (landing == null || !canLand(destWorld, landing, player)) {
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair_portal.blocked"), true);
                    continue;
                }
                destination = landing;
            }
            // The road to a temple is paid for at every crossing, in both directions.
            boolean fare = templeMode() != 0 && !player.isCreative();
            if (fare && RuneAmethyst.count(player) < TemplePortals.FARE) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune_portal.temple_fare", TemplePortals.FARE), true);
                continue;
            }
            playSound(SoundEvents.BLOCK_PORTAL_TRAVEL, .42F, .93F);
            send(player, destWorld, destination, destinationFacing.getHorizontalAngle());
            if (fare) RuneAmethyst.take(player, TemplePortals.FARE);
            if (templeMode() != 0)
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune_portal.temple_" + (templeMode() == 1 ? (rising ? "rising" : "arrived") : "home"),
                        fare ? TemplePortals.FARE : 0), true);
            if (outbound && serverWorld.provider.getDimension() == 0 && player.world == destWorld)
                BestiaryProgressNetwork.enteredTrackedGate(player, 1, getEntityId());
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
    protected void entityInit() {
        dataManager.register(KIND, LairPortalKind.STANDARD.ordinal());
        dataManager.register(BACK, false);
        dataManager.register(TEMPLE, 0);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) {
        facing = EnumFacing.getHorizontal(nbt.getInteger("Facing"));
        arrivalFacing = EnumFacing.getHorizontal(nbt.getInteger("ArrivalFacing"));
        landing = nbt.hasKey("Landing") ? BlockPos.fromLong(nbt.getLong("Landing")) : null;
        expiresAt = nbt.getLong("ExpiresAt");
        setKind(LairPortalKind.fromOrdinal(nbt.getInteger("Kind")));
        siteEntry = nbt.hasKey("SiteEntry", NBT.TAG_LONG) ? BlockPos.fromLong(nbt.getLong("SiteEntry")) : null;
        outbound = nbt.getBoolean("Outbound");
        targetDim = nbt.hasKey("TargetDim") ? nbt.getInteger("TargetDim") : HERE;
        if (siteEntry != null) dataManager.set(BACK, !outbound);
        returnLanding = nbt.hasKey("ReturnLanding", NBT.TAG_LONG) ? BlockPos.fromLong(nbt.getLong("ReturnLanding")) : null;
        returnFacing = EnumFacing.getHorizontal(nbt.getInteger("ReturnFacing"));
        homeward = nbt.getBoolean("Homeward");
        rising = nbt.getBoolean("Rising");
        if (homeward) dataManager.set(BACK, true);
        temple(nbt.getInteger("Temple"));
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {
        nbt.setInteger("Facing", facing.getHorizontalIndex());
        nbt.setInteger("ArrivalFacing", arrivalFacing.getHorizontalIndex());
        if (landing != null) nbt.setLong("Landing", landing.toLong());
        nbt.setLong("ExpiresAt", expiresAt);
        nbt.setInteger("Kind", kind().ordinal());
        if (targetDim != HERE) nbt.setInteger("TargetDim", targetDim);
        if (siteEntry != null) {
            nbt.setLong("SiteEntry", siteEntry.toLong());
            nbt.setBoolean("Outbound", outbound);
        }
        if (homeward) nbt.setBoolean("Homeward", true);
        if (templeMode() != 0) nbt.setInteger("Temple", templeMode());
        if (rising) nbt.setBoolean("Rising", true);
        if (returnLanding != null) {
            nbt.setLong("ReturnLanding", returnLanding.toLong());
            nbt.setInteger("ReturnFacing", returnFacing.getHorizontalIndex());
        }
    }
}
