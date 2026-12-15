package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

/**
 * Drags a leather bag about and stuffs into it whatever it can: things lying on the ground, a stack out of a chest, a
 * handful from the pocket of whoever it can reach. It carries no blade and hurts nobody. Then it runs. Nothing is lost: it all drops when it dies.
 * Behind a gate it takes nothing from the player, who could not get it back after being thrown out.
 */
public final class EntityGoblinGatherer extends EntityGoblin {
    public static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "goblin_gatherer");
    private static final int FULL = 9;
    private int trapsLeft;
    /** The places of the defences still to be built, and what goes into each. */
    private final List<BlockPos> posts = new ArrayList<>();
    private final List<Integer> postKinds = new ArrayList<>();
    private int built;
    final List<ItemStack> bag = new ArrayList<>();
    private int fleeUntil, pause;
    private EntityItem wanted;
    private BlockPos chest;

    public EntityGoblinGatherer(World world) { super(world); }

    @Override void hunt() {
        targetTasks.addTask(2, new net.minecraft.entity.ai.EntityAINearestAttackableTarget<>(
                this, EntityPlayer.class, 10, true, false, player -> !hasHamletRoom() && !truce(player) && !GoblinBrews.hidesFrom(this,player)));
    }

    private boolean inGate() { return world.provider.getDimension() == GateSystem.ID; }

    @Override void habits() {
        tasks.addTask(2, new Flee());
        tasks.addTask(3, new Collect());
        tasks.addTask(4, new Rob());
    }

    /** Puts a stack into the bag and sets off with it. */
    private void keep(ItemStack stack) {
        if (stack.isEmpty()) return;
        bag.add(stack);
        enablePersistence();
        playSound(SoundEvents.ENTITY_ITEM_PICKUP, .8F, .6F);
    }

    @Override void during(int move, int tick) {
        if (move == ATTACK && tick == hitTick() && !getEntityData().hasKey(GoblinInvasion.TAG)) snatch(getAttackTarget());
        if (move == SET_TRAP) {
            if (tick == 10 || tick == 16 || tick == 22) playSound(SoundEvents.BLOCK_ANVIL_PLACE, .25F, 1.9F);
            if (tick == 22 && Servants.ownerOf(this) != null) {
                if (!posts.isEmpty()) buildPost();
                else placeTrap();
            }
        }
        if (move != GRAB) return;
        // The hands go into the bag twice; the thing is in it at the second.
        if (tick == 18 || tick == 23) playSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, .9F, .8F);
        if (tick == 23) {
            if (wanted != null && wanted.isEntityAlive() && getDistanceSq(wanted) < 6) {
                keep(wanted.getItem().copy());
                onItemPickup(wanted, wanted.getItem().getCount());
                wanted.setDead();
            } else if (chest != null) takeFrom(chest);
            wanted = null;
            chest = null;
        }
        if (tick == LAST_OF_GRAB) pause = 40;
    }

    private static final int LAST_OF_GRAB = 33;

    // ------------------------------------------------------------------------------------------------ in service

    /** A tamed one keeps its habits to itself and only does what it is told. */
    void servantTasks() { tasks.addTask(1, new LayTraps()); }

    /** Three jaw traps for the owner's enemies; false while it is still at it. */
    boolean layTraps() {
        if (trapsLeft > 0 || !posts.isEmpty() || Servants.ownerOf(this) == null) return false;
        trapsLeft = 3;
        return true;
    }

    /**
     * Rings the place where the order was given with traps: twelve of six sorts at seven blocks and four posts of darts
     * at four. What this owner had built there before is taken up first. False while it is still at some work.
     */
    boolean fortify(EntityPlayer owner) {
        if (trapsLeft > 0 || !posts.isEmpty() || Servants.ownerOf(this) == null) return false;
        BlockPos middle = new BlockPos(owner.posX, owner.posY, owner.posZ);
        for (EntityGoblinTrap old : world.getEntitiesWithinAABB(EntityGoblinTrap.class, new net.minecraft.util.math.AxisAlignedBB(middle).grow(16, 6, 16)))
            if (old.belongsTo(owner.getUniqueID()) && !old.carried()) old.setDead();
        int[] ring = {EntityGoblinTrap.SPIKES, EntityGoblinTrap.JAW, EntityGoblinTrap.FIRE,
                EntityGoblinTrap.NET, EntityGoblinTrap.SPRING, EntityGoblinTrap.BOMB};
        for (int i = 0; i < 16; i++) {
            boolean post = i >= 12;
            double angle = post ? Math.PI / 4 + (i - 12) * Math.PI / 2 : i * Math.PI / 6;
            double far = post ? 4 : 7;
            BlockPos at = ground(middle.add(Math.round(Math.cos(angle) * far), 0, Math.round(Math.sin(angle) * far)));
            if (at == null) continue;
            posts.add(at);
            postKinds.add(post ? EntityGoblinTrap.DARTS : ring[i % ring.length]);
        }
        built = 0;
        return !posts.isEmpty();
    }

    /** A free place on firm ground within three blocks above or below, or null. */
    private BlockPos ground(BlockPos around) {
        for (int step = 0; step <= 6; step++) {
            BlockPos at = around.up((step + 1) / 2 * (step % 2 == 0 ? -1 : 1));
            if (world.getBlockState(at.down()).isSideSolid(world, at.down(), net.minecraft.util.EnumFacing.UP)
                    && !world.getBlockState(at).getMaterial().blocksMovement() && !world.getBlockState(at).getMaterial().isLiquid()) return at;
        }
        return null;
    }

    private void buildPost() {
        BlockPos at = posts.remove(0);
        int kind = postKinds.remove(0);
        EntityGoblinTrap trap = new EntityGoblinTrap(world);
        trap.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, renderYawOffset, 0);
        trap.fortify(kind, Servants.ownerOf(this));
        world.spawnEntity(trap);
        ((net.minecraft.world.WorldServer) world).spawnParticle(net.minecraft.util.EnumParticleTypes.CLOUD,
                at.getX() + .5, at.getY() + .3, at.getZ() + .5, 10, .3, .2, .3, .02D);
        built++;
        if (!posts.isEmpty()) return;
        EntityPlayer owner = world.getPlayerEntityByUUID(Servants.ownerOf(this));
        if (owner != null) owner.sendStatusMessage(new TextComponentTranslation("necrocraft.goblin.raid.fort_done", built), false);
    }

    private class LayTraps extends EntityAIBase {
        private int walk;

        LayTraps() { setMutexBits(3); }

        @Override public boolean shouldExecute() { return trapsLeft > 0 || !posts.isEmpty() || move() == SET_TRAP; }

        @Override public void startExecuting() { walk = 0; }

        @Override public void updateTask() {
            if (move() == SET_TRAP || !onGround) return;
            if (!posts.isEmpty()) {
                // Walks to the next place; where it cannot get close in five seconds it throws the thing there anyway.
                BlockPos at = posts.get(0);
                double distance = getDistanceSq(at.getX() + .5, at.getY(), at.getZ() + .5);
                if (distance > 3 && ++walk < 100) {
                    if (walk % 10 == 1) getNavigator().tryMoveToXYZ(at.getX() + .5, at.getY(), at.getZ() + .5, 1.3);
                    return;
                }
                getNavigator().clearPath();
                getLookHelper().setLookPosition(at.getX() + .5, at.getY(), at.getZ() + .5, 30, 30);
                walk = 0;
                perform(SET_TRAP);
                return;
            }
            if (trapsLeft <= 0) return;
            // A few steps aside between one trap and the next.
            if (walk == 0) {
                Vec3d spot = RandomPositionGenerator.findRandomTarget(EntityGoblinGatherer.this, 4, 2);
                if (spot != null) getNavigator().tryMoveToXYZ(spot.x, spot.y, spot.z, 1);
            }
            if (++walk > 8 && (getNavigator().noPath() || walk > 60)) {
                getNavigator().clearPath();
                walk = 0;
                perform(SET_TRAP);
            }
        }
    }

    private void placeTrap() {
        double yaw = Math.toRadians(renderYawOffset);
        BlockPos at = new BlockPos(posX - Math.sin(yaw) * .8, posY, posZ + Math.cos(yaw) * .8);
        if (!world.getBlockState(at.down()).getMaterial().blocksMovement() || world.getBlockState(at).getMaterial().blocksMovement())
            at = getPosition();
        EntityGoblinTrap trap = new EntityGoblinTrap(world);
        trap.setOwner(Servants.ownerOf(this));
        trap.setLocationAndAngles(at.getX() + .5, posY, at.getZ() + .5, renderYawOffset, 0);
        world.spawnEntity(trap);
        trapsLeft--;
    }

    private void takeFrom(BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEntityChest) || getDistanceSq(pos) > 9) return;
        IInventory inventory = (IInventory) tile;
        List<Integer> full = new ArrayList<>();
        for (int i = 0; i < inventory.getSizeInventory(); i++) if (!inventory.getStackInSlot(i).isEmpty()) full.add(i);
        if (full.isEmpty()) return;
        keep(inventory.removeStackFromSlot(full.get(rand.nextInt(full.size()))));
        inventory.markDirty();
        playSound(SoundEvents.BLOCK_CHEST_OPEN, .6F, 1.3F);
        fleeUntil = ticksExisted + 200;
    }

    /** The hand shoots into the pocket; half the time it comes back with something. */
    private void snatch(EntityLivingBase target) {
        if (!(target instanceof EntityPlayer) || !target.isEntityAlive() || getDistance(target) > reach() + .4
                || !getEntitySenses().canSee(target) || inGate() || bag.size() >= FULL || rand.nextInt(2) != 0) return;
        EntityPlayer player = (EntityPlayer) target;
        if (player.isCreative()) return;
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < player.inventory.mainInventory.size(); i++)
            // Not the thing in the hand.
            if (i != player.inventory.currentItem && !player.inventory.mainInventory.get(i).isEmpty()) slots.add(i);
        if (slots.isEmpty()) return;
        ItemStack stack = player.inventory.mainInventory.get(slots.get(rand.nextInt(slots.size())));
        ItemStack taken = stack.splitStack(Math.max(1, Math.min(16, stack.getCount() / 2)));
        keep(taken);
        player.inventoryContainer.detectAndSendChanges();
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.goblin.stolen", taken.getCount(), taken.getDisplayName()), true);
        fleeUntil = ticksExisted + 220;
        perform(CHEER);
    }

    /** Everything in the bag falls out. */
    void spill() {
        for (ItemStack stack : bag) entityDropItem(stack, .4F);
        bag.clear();
    }

    @Override public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!world.isRemote) spill();
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        NBTTagList list = new NBTTagList();
        for (ItemStack stack : bag) list.appendTag(stack.writeToNBT(new NBTTagCompound()));
        tag.setTag("GoblinBag", list);
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        bag.clear();
        NBTTagList list = tag.getTagList("GoblinBag", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            ItemStack stack = new ItemStack(list.getCompoundTagAt(i));
            if (!stack.isEmpty()) bag.add(stack);
        }
    }

    private class Flee extends EntityAIBase {
        Flee() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            return ticksExisted < fleeUntil && !busy() && world.getClosestPlayerToEntity(EntityGoblinGatherer.this, 20) != null;
        }

        @Override public void updateTask() {
            if (!getNavigator().noPath()) return;
            EntityPlayer from = world.getClosestPlayerToEntity(EntityGoblinGatherer.this, 20);
            if (from == null) return;
            Vec3d spot = RandomPositionGenerator.findRandomTargetBlockAwayFrom(EntityGoblinGatherer.this, 14, 5, from.getPositionVector());
            if (spot != null) getNavigator().tryMoveToXYZ(spot.x, spot.y, spot.z, 1.3);
        }
    }

    /** Whether there is leisure to rummage: nobody to fight right here. */
    private boolean leisure() {
        EntityLivingBase target = getAttackTarget();
        return !hasHamletRoom() && pause <= 0 && bag.size() < FULL && (target == null || getDistance(target) > 5);
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!world.isRemote && pause > 0) pause--;
    }

    /** Goes to a thing on the ground and packs it away. */
    private class Collect extends EntityAIBase {
        private int tried;

        Collect() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (move() == GRAB) return true;
            if (!leisure() || ticksExisted % 10 != 0) return false;
            wanted = null;
            for (EntityItem item : world.getEntitiesWithinAABB(EntityItem.class, getEntityBoundingBox().grow(12, 3, 12)))
                if (item.isEntityAlive() && !item.cannotPickup() && (wanted == null || getDistanceSq(item) < getDistanceSq(wanted))) wanted = item;
            return wanted != null;
        }

        @Override public boolean shouldContinueExecuting() {
            return move() == GRAB || wanted != null && wanted.isEntityAlive() && leisure() && tried < 160;
        }

        @Override public void startExecuting() { tried = 0; }

        @Override public void resetTask() {
            sneak(false);
            getNavigator().clearPath();
        }

        @Override public void updateTask() {
            tried++;
            if (move() == GRAB || wanted == null) return;
            getLookHelper().setLookPositionWithEntity(wanted, 30, 30);
            if (getDistanceSq(wanted) > 1.8) {
                sneak(getAttackTarget() == null);
                if (getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(wanted, 1);
                return;
            }
            sneak(false);
            getNavigator().clearPath();
            perform(GRAB);
        }
    }

    /** A wild one helps itself from a chest, where mobs are allowed to touch the world. */
    private class Rob extends EntityAIBase {
        private int tried;

        Rob() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (move() == GRAB) return true;
            if (!leisure() || inGate() || ticksExisted % 60 != 0 || !world.getGameRules().getBoolean("mobGriefing")) return false;
            chest = null;
            for (TileEntity tile : world.loadedTileEntityList)
                if (tile instanceof TileEntityChest && getDistanceSq(tile.getPos()) < 100 && !((IInventory) tile).isEmpty()
                        && !GoblinCamp.owns(tile)) chest = tile.getPos();
            return chest != null;
        }

        @Override public boolean shouldContinueExecuting() { return move() == GRAB || chest != null && leisure() && tried < 160; }

        @Override public void startExecuting() { tried = 0; }

        @Override public void resetTask() {
            sneak(false);
            getNavigator().clearPath();
        }

        @Override public void updateTask() {
            tried++;
            if (move() == GRAB || chest == null) return;
            getLookHelper().setLookPosition(chest.getX() + .5, chest.getY() + .5, chest.getZ() + .5, 30, 30);
            if (getDistanceSq(chest) > 4.5) {
                sneak(true);
                if (getNavigator().noPath()) getNavigator().tryMoveToXYZ(chest.getX() + .5, chest.getY(), chest.getZ() + .5, 1);
                return;
            }
            sneak(false);
            getNavigator().clearPath();
            perform(GRAB);
        }
    }
}
