package studio.osx2.necrocraft;

import net.minecraft.block.BlockDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class DoorBreachSkill implements ZombieSkill {
    private static final String DATA_ID = "necrocraft_zombie_doors";
    private static final Map<EntityCreature, Order> ORDERS = new WeakHashMap<>();

    @Override
    public int slot() { return 0; }

    @Override
    public int cooldownSeconds() { return 0; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityZombie zombie, EntityLivingBase target, int rank) {
        NecroCraftConfig.ZombieSkills config = NecroCraftConfig.ZOMBIE_SKILLS;
        RayTraceResult hit = owner.rayTrace(config.doorAimRange, 1.0F);
        WorldServer world = owner.getServerWorld();
        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) {
            BlockPos position = hit.getBlockPos();
            IBlockState state = world.getBlockState(position);
            if (state.getBlock() instanceof BlockDoor && state.getMaterial() == Material.WOOD) {
                BlockPos lower = state.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.LOWER ? position : position.down();
                IBlockState bottom = world.getBlockState(lower);
                IBlockState top = world.getBlockState(lower.up());
                if (bottom.getBlock() == state.getBlock() && top.getBlock() == state.getBlock()
                        && bottom.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.LOWER
                        && top.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.UPPER
                        && mayEdit(owner, lower, hit.sideHit) && mayEdit(owner, lower.up(), hit.sideHit)) {
                    long duration = ServantSkills.durationTicks(config.doorRankOneSeconds, config.doorRankSixSeconds, rank);
                    zombie.setAttackTarget(null);
                    zombie.getNavigator().clearPath();
                    ORDERS.put(zombie, new Order(lower, bottom, top, world.getTotalWorldTime()
                            + 20L * config.doorApproachSeconds, duration, hit.sideHit));
                    ZombieSkills.status(owner, "door_started");
                    return true;
                }
            }
        }
        ZombieSkills.status(owner, "door_target");
        return false;
    }

    private static boolean mayEdit(EntityPlayerMP owner, BlockPos pos, EnumFacing face) {
        return owner.world.isBlockModifiable(owner, pos)
                && owner.canPlayerEdit(pos, face == null ? EnumFacing.UP : face, ItemStack.EMPTY);
    }

    boolean tick(EntityZombie zombie, EntityPlayerMP owner) {
        Order order = ORDERS.get(zombie);
        if (order == null) {
            return false;
        }
        WorldServer world = (WorldServer) zombie.world;
        long now = world.getTotalWorldTime();
        if (owner == null || !owner.isEntityAlive() || owner.world != world || !world.isBlockLoaded(order.pos)
                || !world.isBlockLoaded(order.pos.up()) || !order.bottom.equals(world.getBlockState(order.pos))
                || !order.top.equals(world.getBlockState(order.pos.up()))
                || !mayEdit(owner, order.pos, order.face) || !mayEdit(owner, order.pos.up(), order.face)) {
            ORDERS.remove(zombie);
            zombie.getNavigator().clearPath();
            return false;
        }
        NecroCraftConfig.ZombieSkills config = NecroCraftConfig.ZOMBIE_SKILLS;
        zombie.setAttackTarget(null);
        if (zombie.getDistanceSqToCenter(order.pos) > config.doorWorkRange * config.doorWorkRange || !canReachDoor(zombie, order.pos)) {
            if (now >= order.approachDeadline) {
                ORDERS.remove(zombie);
                zombie.getNavigator().clearPath();
                ZombieSkills.status(owner, "door_unreachable");
                return false;
            }
            order.finishAt = 0;
            if (zombie.ticksExisted % 10 == 0 || zombie.getNavigator().noPath()) {
                zombie.getNavigator().tryMoveToXYZ(order.pos.getX() + .5, order.pos.getY(), order.pos.getZ() + .5, 1.15);
            }
            return true;
        }
        zombie.getNavigator().clearPath();
        zombie.getLookHelper().setLookPosition(order.pos.getX() + .5, order.pos.getY() + 1, order.pos.getZ() + .5, 30, 30);
        if (order.finishAt == 0) {
            order.finishAt = now + order.duration;
        }
        if (now < order.finishAt) {
            if (zombie.ticksExisted % 12 == 0) zombie.swingArm(EnumHand.MAIN_HAND);
            return true;
        }
        ORDERS.remove(zombie);
        if (MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(world, order.pos, order.bottom, owner))
                || !order.bottom.equals(world.getBlockState(order.pos)) || !order.top.equals(world.getBlockState(order.pos.up()))) {
            ZombieSkills.status(owner, "door_target");
            return false;
        }
        RestoreData data = storage(world);
        data.doors.put(order.pos, new Restoration(order.bottom, order.top, now + 20L * config.doorAbsentSeconds));
        data.markDirty();
        IBlockState air = Blocks.AIR.getDefaultState();
        if (world.setBlockState(order.pos.up(), air, 2) && !world.setBlockState(order.pos, air, 2)) {
            world.setBlockState(order.pos.up(), order.top, 2);
        }
        return false;
    }

    private static boolean canReachDoor(EntityZombie zombie, BlockPos lower) {
        Vec3d center = new Vec3d(lower.getX() + .5, lower.getY() + 1, lower.getZ() + .5);
        RayTraceResult hit = zombie.world.rayTraceBlocks(zombie.getPositionEyes(1), center, false, true, false);
        return hit == null || lower.equals(hit.getBlockPos()) || lower.up().equals(hit.getBlockPos());
    }

    @SubscribeEvent
    public static void restoreDoors(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
        WorldServer world = (WorldServer) event.world;
        RestoreData data = storage(world);
        if (data.doors.isEmpty()) return;
        Iterator<Map.Entry<BlockPos, Restoration>> iterator = data.doors.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, Restoration> entry = iterator.next();
            Restoration door = entry.getValue();
            BlockPos lower = entry.getKey();
            BlockPos upper = lower.up();
            if (world.getTotalWorldTime() < door.restoreAt || !world.isBlockLoaded(lower)
                    || !world.isBlockLoaded(upper) || !world.isBlockLoaded(lower.down())) continue;
            if (world.isAirBlock(lower) && world.isAirBlock(upper)
                    && world.getBlockState(lower.down()).isSideSolid(world, lower.down(), EnumFacing.UP)) {
                if (!world.checkNoEntityCollision(new AxisAlignedBB(lower, upper.add(1, 1, 1)))) continue;
                if (!world.setBlockState(lower, door.bottom, 2)) continue;
                if (!world.setBlockState(upper, door.top, 2)) {
                    world.setBlockState(lower, Blocks.AIR.getDefaultState(), 2);
                    continue;
                }
            }
            iterator.remove();
            data.markDirty();
        }
    }

    private static RestoreData storage(WorldServer world) {
        RestoreData data = (RestoreData) world.getPerWorldStorage().getOrLoadData(RestoreData.class, DATA_ID);
        if (data == null) {
            data = new RestoreData(DATA_ID);
            world.getPerWorldStorage().setData(DATA_ID, data);
        }
        return data;
    }

    static boolean isWorking(EntityCreature zombie) { return ORDERS.containsKey(zombie); }

    static void clearSession() { ORDERS.clear(); }

    private static final class Order {
        final BlockPos pos;
        final IBlockState bottom;
        final IBlockState top;
        final long approachDeadline;
        final long duration;
        final EnumFacing face;
        long finishAt;

        Order(BlockPos pos, IBlockState bottom, IBlockState top, long approachDeadline, long duration, EnumFacing face) {
            this.pos = pos;
            this.bottom = bottom;
            this.top = top;
            this.approachDeadline = approachDeadline;
            this.duration = duration;
            this.face = face;
        }
    }

    private static final class Restoration {
        final IBlockState bottom;
        final IBlockState top;
        final long restoreAt;

        Restoration(IBlockState bottom, IBlockState top, long restoreAt) {
            this.bottom = bottom;
            this.top = top;
            this.restoreAt = restoreAt;
        }
    }

    public static final class RestoreData extends WorldSavedData {
        private final Map<BlockPos, Restoration> doors = new HashMap<>();

        public RestoreData(String name) { super(name); }

        @Override
        public void readFromNBT(NBTTagCompound nbt) {
            doors.clear();
            NBTTagList entries = nbt.getTagList("Doors", 10);
            for (int i = 0; i < entries.tagCount(); i++) {
                NBTTagCompound entry = entries.getCompoundTagAt(i);
                IBlockState bottom = NBTUtil.readBlockState(entry.getCompoundTag("Bottom"));
                IBlockState top = NBTUtil.readBlockState(entry.getCompoundTag("Top"));
                if (bottom.getBlock() instanceof BlockDoor && bottom.getBlock() == top.getBlock()) {
                    doors.put(BlockPos.fromLong(entry.getLong("Pos")), new Restoration(bottom, top, entry.getLong("At")));
                }
            }
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
            NBTTagList entries = new NBTTagList();
            doors.forEach((pos, door) -> {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setLong("Pos", pos.toLong());
                entry.setTag("Bottom", NBTUtil.writeBlockState(new NBTTagCompound(), door.bottom));
                entry.setTag("Top", NBTUtil.writeBlockState(new NBTTagCompound(), door.top));
                entry.setLong("At", door.restoreAt);
                entries.appendTag(entry);
            });
            nbt.setTag("Doors", entries);
            return nbt;
        }
    }
}
