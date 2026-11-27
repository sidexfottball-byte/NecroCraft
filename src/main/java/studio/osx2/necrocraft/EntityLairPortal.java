package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;

public final class EntityLairPortal extends Entity {
    public static final float WIDTH = 2.2F;
    public static final float HEIGHT = 3.15F;
    private static final String DELAY = "necrocraft.lair_portal_ready";
    private EnumFacing facing = EnumFacing.NORTH;
    private EnumFacing arrivalFacing = EnumFacing.NORTH;
    @Nullable private BlockPos landing;
    private long expiresAt;

    public EntityLairPortal(World world) {
        super(world);
        setSize(WIDTH, HEIGHT);
        setNoGravity(true);
        noClip = true;
    }

    void prepare(BlockPos base, EnumFacing facing, @Nullable BlockPos landing, EnumFacing arrivalFacing) {
        this.facing = facing;
        this.landing = landing;
        this.arrivalFacing = arrivalFacing;
        setLocationAndAngles(base.getX() + .5, base.getY(), base.getZ() + .5, facing.getHorizontalAngle(), 0);
    }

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
            if (landing == null) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair_portal.unlinked"), true);
                continue;
            }
            if (!LairPortals.loadExistingArea(serverWorld, landing, 1) || !clearLanding(serverWorld, landing, player)) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair_portal.blocked"), true);
                continue;
            }
            playSound(SoundEvents.BLOCK_PORTAL_TRAVEL, .42F, .93F);
            player.connection.setPlayerLocation(landing.getX() + .5, landing.getY(), landing.getZ() + .5,
                    arrivalFacing.getHorizontalAngle(), 0);
            player.motionX = player.motionY = player.motionZ = 0;
            player.fallDistance = 0;
        }
    }

    static boolean clearLanding(WorldServer world, BlockPos point, Entity entity) {
        AxisAlignedBB bounds = new AxisAlignedBB(point.getX() + .18, point.getY(), point.getZ() + .18,
                point.getX() + .82, point.getY() + 1.82, point.getZ() + .82);
        return world.isBlockLoaded(point.up()) && ServantAi.safeGround(world, point)
                && Servants.hasRoom(entity, world, bounds);
    }

    @Override
    protected void entityInit() {}

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) {
        facing = EnumFacing.getHorizontal(nbt.getInteger("Facing"));
        arrivalFacing = EnumFacing.getHorizontal(nbt.getInteger("ArrivalFacing"));
        landing = nbt.hasKey("Landing") ? BlockPos.fromLong(nbt.getLong("Landing")) : null;
        expiresAt = nbt.getLong("ExpiresAt");
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {
        nbt.setInteger("Facing", facing.getHorizontalIndex());
        nbt.setInteger("ArrivalFacing", arrivalFacing.getHorizontalIndex());
        if (landing != null) nbt.setLong("Landing", landing.toLong());
        nbt.setLong("ExpiresAt", expiresAt);
    }
}
