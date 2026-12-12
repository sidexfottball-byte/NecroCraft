package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityMinecartContainer;
import net.minecraft.entity.monster.IMob;
import net.minecraft.tileentity.TileEntityLockable;
import net.minecraft.tileentity.TileEntityLockableLoot;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.LockCode;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * The underground vagrant: a hooded thief. In the wild he is not a fighter: he stalks a player who is not looking, takes
 * part of a stack from the inventory, throws a smoke pellet and runs, without any teleporting, then goes home with the
 * loot and puts it in a chest there. The loot is not duplicated: it drops when he dies. Hit him and he answers with stones.
 */
public final class EntityThief extends EntityMob {
    /** True while the dagger is drawn: from the moment he is spotted or hit until he has been left alone for a while. */
    private static final DataParameter<Boolean> ARMED = EntityDataManager.createKey(EntityThief.class, DataSerializers.BOOLEAN);
    private static final int KEEP_DRAWN = 100, ALARM_DRAWN = 200;
    public static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "thief");
    /** True while he sleeps in his bed. */
    private static final DataParameter<Boolean> SLEEP = EntityDataManager.createKey(EntityThief.class, DataSerializers.BOOLEAN);
    /** What the hands are doing, for the animations: 0 nothing, 1 picking a lock, 2 throwing the smoke pellet, 3 grabbing. */
    private static final DataParameter<Integer> ACT = EntityDataManager.createKey(EntityThief.class, DataSerializers.VARINT);
    private int actUntil, smokeUntil;
    /** Where the pellet burst: the cloud hangs there for a moment. */
    private Vec3d smokeAt;
    private int drawnUntil, fleeUntil, stealPause, stashTimer;
    private BlockPos home, bed;
    private EnumFacing bedHead = EnumFacing.NORTH;
    final List<ItemStack> loot = new ArrayList<>();

    public EntityThief(World world) {
        super(world);
        setSize(.6F, 1.95F);
        experienceValue = 8;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(ARMED, false);
        dataManager.register(SLEEP, false);
        dataManager.register(ACT, 0);
    }

    public int act() { return dataManager.get(ACT); }

    private void act(int code, int ticks) {
        dataManager.set(ACT, code);
        actUntil = ticksExisted + ticks;
    }

    public boolean resting() { return dataManager.get(SLEEP); }

    /** A servant of a necromancer: none of the wild habits then apply. */
    boolean tame() { return Servants.ownerOf(this) != null; }

    /** Set by the Use button of his skills: the next scan for work happens at once. */
    boolean forceScan, forceGather;

    /** The rank of one of his skills; a wild vagrant knows everything. */
    int rank(int slot) {
        if (!tame()) return 1;
        EntityPlayer owner = ownerPlayer();
        BestiaryProgress progress = owner instanceof net.minecraft.entity.player.EntityPlayerMP ? BestiaryProgress.get((net.minecraft.entity.player.EntityPlayerMP) owner) : null;
        return progress == null ? 0 : progress.soul(ID).thiefRank(slot);
    }

    private boolean ownerSafe(EntityPlayer owner) {
        for (EntityLivingBase near : world.getEntitiesWithinAABB(EntityLivingBase.class, owner.getEntityBoundingBox().grow(12, 5, 12))) {
            if (near instanceof IMob && near.isEntityAlive() && Servants.ownerOf(near) == null) return false;
        }
        return true;
    }

    private EntityPlayer ownerPlayer() {
        UUID id = Servants.ownerOf(this);
        return id == null ? null : world.getPlayerEntityByUUID(id);
    }

    /** His bed: the foot block and the direction of the pillow. */
    public void setBed(BlockPos foot, EnumFacing head) {
        bed = foot;
        bedHead = head;
    }

    /** Bedtime and nobody right next to him: the bed wins over stalking. */
    private boolean sleepy() {
        return wantsRest() && world.getClosestPlayer(posX, posY, posZ, 5, false) == null;
    }

    private boolean wantsRest() {
        return !tame() && bed != null && !world.isDaytime() && loot.isEmpty() && getAttackTarget() == null && ticksExisted >= fleeUntil;
    }

    private void rest() {
        float yaw = bedHead.getOpposite().getHorizontalAngle();
        setLocationAndAngles(bed.getX() + .5 + bedHead.getFrontOffsetX() * .5, bed.getY() + .5625, bed.getZ() + .5 + bedHead.getFrontOffsetZ() * .5, yaw, 0);
        rotationYawHead = renderYawOffset = yaw;
        getNavigator().clearPath();
        dataManager.set(SLEEP, true);
    }

    private void wake() {
        dataManager.set(SLEEP, false);
        setPosition(posX, bed == null ? posY : bed.getY() + 1, posZ);
    }

    public boolean isArmed() { return dataManager.get(ARMED); }

    /** Where he lives and brings his loot; he wanders within a few blocks of it. */
    public void setHome(BlockPos pos) {
        home = pos;
        setHomePosAndDistance(pos, 12);
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) return;
        if (act() != 0 && ticksExisted >= actUntil) dataManager.set(ACT, 0);
        if (smokeAt != null && ticksExisted % 3 == 0 && world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, smokeAt.x, smokeAt.y + .7, smokeAt.z, 12, .7, .5, .7, .005);
            if (ticksExisted >= smokeUntil) smokeAt = null;
        }
        // He never draws the blade: he fights with stones.
        if (isArmed()) dataManager.set(ARMED, false);
        if (tame()) {
            if (resting()) dataManager.set(SLEEP, false);
            return;
        }
        if (home == null) home = getPosition();
        if (!hasHome()) setHomePosAndDistance(home, 12);
        if (stealPause > 0) stealPause--;
        if (bed != null) {
            if (resting()) {
                motionX = motionZ = 0;
                getNavigator().clearPath();
                if (!wantsRest() || world.getClosestPlayer(posX, posY, posZ, 5, false) != null) wake();
            } else if (wantsRest() && getDistanceSq(bed) <= 2.5) {
                rest();
            }
        }
        if (!loot.isEmpty() && ++stashTimer >= 40) {
            stashTimer = 0;
            stash();
        }
    }

    /** Parkour: he scrambles up whatever he runs into while fighting or fleeing, and always lands on his feet. */
    @Override public boolean isOnLadder() {
        return super.isOnLadder() || collidedHorizontally && loot != null && (getAttackTarget() != null || !loot.isEmpty());
    }

    @Override public void fall(float distance, float multiplier) {}

    /** A springing jump away from (or around) somebody. */
    private void leapFrom(Entity from) {
        if (!onGround) return;
        double x = posX - from.posX, z = posZ - from.posZ, length = Math.max(.1, Math.sqrt(x * x + z * z));
        double side = rand.nextBoolean() ? .35 : -.35;
        motionX = (x / length - z / length * side) * .55;
        motionZ = (z / length + x / length * side) * .55;
        motionY = .52;
        velocityChanged = true;
        getNavigator().clearPath();
    }

    /** Keeps his distance and throws stones; leaps away when somebody gets close. */
    private final class Pelt extends EntityAIBase {
        private int pause;

        Pelt() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            EntityLivingBase target = getAttackTarget();
            return target != null && target.isEntityAlive() && !resting();
        }

        @Override public void updateTask() {
            EntityLivingBase target = getAttackTarget();
            if (target == null) return;
            getLookHelper().setLookPositionWithEntity(target, 30, 30);
            double distance = getDistance(target);
            if (distance < 4.5) {
                if (rand.nextInt(4) == 0) leapFrom(target);
                if (onGround && getNavigator().noPath()) {
                    Vec3d away = net.minecraft.entity.ai.RandomPositionGenerator.findRandomTargetBlockAwayFrom(
                            EntityThief.this, 12, 5, target.getPositionVector());
                    if (away != null) getNavigator().tryMoveToXYZ(away.x, away.y, away.z, 1.3);
                }
            } else if (distance > 13 || !canEntityBeSeen(target)) {
                getNavigator().tryMoveToEntityLiving(target, 1.1);
            } else if (distance > 7) {
                getNavigator().clearPath();
            }
            if (pause > 0) pause--;
            if (pause == 0 && distance <= 15 && canEntityBeSeen(target)) {
                pause = 30;
                act(2, 10);
                EntityPebble pebble = new EntityPebble(world, EntityThief.this);
                double x = target.posX - posX, z = target.posZ - posZ;
                double y = target.posY + target.height * .6 - pebble.posY;
                pebble.shoot(x, y + Math.sqrt(x * x + z * z) * .09, z, 1.35F, 4F);
                world.spawnEntity(pebble);
                playSound(SoundEvents.ENTITY_SNOWBALL_THROW, .8F, .7F);
            }
        }
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (resting() && !world.isRemote) wake();
        boolean hurt = super.attackEntityFrom(source, amount);
        if (hurt && !world.isRemote && source.getTrueSource() != null) drawnUntil = ticksExisted + ALARM_DRAWN;
        return hurt;
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
    }

    @Override protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new Flee());
        tasks.addTask(2, new Pelt());
        tasks.addTask(3, new GoHome());
        tasks.addTask(3, new Looting());
        tasks.addTask(4, new Stalk());
        tasks.addTask(4, new GoBed());
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, .8));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8));
        tasks.addTask(7, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
    }

    private static boolean watching(EntityPlayer player, Entity thief) {
        Vec3d look = player.getLook(1).normalize();
        Vec3d to = new Vec3d(thief.posX - player.posX, thief.posY + thief.height * .6 - player.posY - player.getEyeHeight(),
                thief.posZ - player.posZ).normalize();
        return look.dotProduct(to) > .45;
    }

    /** Puts what he carries into a chest near his home, if there is one. */
    private void stash() {
        if (home == null || getDistanceSq(home) > 36) return;
        for (BlockPos pos : BlockPos.getAllInBoxMutable(home.add(-5, -2, -5), home.add(5, 2, 5))) {
            TileEntity tile = world.getTileEntity(pos);
            if (!(tile instanceof TileEntityChest)) continue;
            IInventory chest = (IInventory) tile;
            for (int i = 0; i < loot.size(); i++) {
                ItemStack left = TileEntityHopper.putStackInInventoryAllSlots(null, chest, loot.get(i).copy(), null);
                if (left.isEmpty()) loot.remove(i--);
                else loot.set(i, left);
            }
            return;
        }
    }

    void steal(EntityPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < player.inventory.mainInventory.size(); i++) {
            if (!player.inventory.mainInventory.get(i).isEmpty()) slots.add(i);
        }
        stalkTarget = null;
        if (slots.isEmpty()) {
            stealPause = 600;
            return;
        }
        int slot = slots.get(rand.nextInt(slots.size()));
        ItemStack stack = player.inventory.mainInventory.get(slot);
        ItemStack taken = stack.splitStack(Math.min(16, Math.max(1, (stack.getCount() + 1) / 2)));
        if (stack.isEmpty()) player.inventory.setInventorySlotContents(slot, ItemStack.EMPTY);
        player.inventoryContainer.detectAndSendChanges();
        loot.add(taken);
        stealPause = 2400;
        fleeUntil = ticksExisted + 240;
        drawnUntil = 0;
        addPotionEffect(new PotionEffect(MobEffects.SPEED, 260, 1));
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.thief.stolen", taken.getCount(), taken.getDisplayName()), true);
        act(3, 14);
        playSound(SoundEvents.ENTITY_ITEM_PICKUP, .8F, .6F);
        smoke(true);
    }

    /**
     * The smoke pellet: a cloud for everybody to see. Thrown at a victim it blinds the players close by; thrown for a
     * necromancer it blinds hostile creatures around, who then lose sight of the owner.
     */
    void smoke(boolean blindPlayers) {
        if (!blindPlayers || act() != 3) act(2, 16);
        if (world instanceof WorldServer) {
            WorldServer server = (WorldServer) world;
            // The ninja puff: a flash and bang, a ring racing outwards, a column, and he is gone from sight.
            server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, posX, posY + .9, posZ, 3, .3, .4, .3, 0);
            for (int i = 0; i < 36; i++) {
                double angle = i * Math.PI / 18, x = Math.cos(angle), z = Math.sin(angle);
                server.spawnParticle(EnumParticleTypes.CLOUD, posX + x * .4, posY + .15, posZ + z * .4, 0, x, .05, z, .35);
                server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX + x * .3, posY + 1, posZ + z * .3, 0, x, .15, z, .12);
            }
            server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX, posY + 1, posZ, 90, .5, .9, .5, .01);
            server.spawnParticle(EnumParticleTypes.CLOUD, posX, posY + .8, posZ, 40, .4, .7, .4, .02);
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, .45F, 1.9F);
            world.playSound(null, posX, posY, posZ, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, 1F, .7F);
            addPotionEffect(new PotionEffect(MobEffects.INVISIBILITY, 40, 0, false, false));
            smokeUntil = ticksExisted + 30;
            smokeAt = new Vec3d(posX, posY, posZ);
        }
        for (EntityLivingBase near : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(blindPlayers ? 3.5 : 6))) {
            if (near == this) continue;
            if (blindPlayers && near instanceof EntityPlayer) near.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 50));
            else if (!blindPlayers && near instanceof IMob && Servants.ownerOf(near) == null) near.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 100));
        }
    }

    @Override public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!world.isRemote) {
            for (ItemStack stack : loot) entityDropItem(stack, .3F);
            loot.clear();
        }
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (home != null) tag.setLong("ThiefHome", home.toLong());
        if (bed != null) {
            tag.setLong("ThiefBed", bed.toLong());
            tag.setInteger("ThiefBedHead", bedHead.getHorizontalIndex());
        }
        NBTTagList list = new NBTTagList();
        for (ItemStack stack : loot) list.appendTag(stack.writeToNBT(new NBTTagCompound()));
        tag.setTag("ThiefLoot", list);
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("ThiefHome")) home = BlockPos.fromLong(tag.getLong("ThiefHome"));
        if (tag.hasKey("ThiefBed")) {
            bed = BlockPos.fromLong(tag.getLong("ThiefBed"));
            bedHead = EnumFacing.getHorizontal(tag.getInteger("ThiefBedHead"));
        }
        loot.clear();
        NBTTagList list = tag.getTagList("ThiefLoot", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            ItemStack stack = new ItemStack(list.getCompoundTagAt(i));
            if (!stack.isEmpty()) loot.add(stack);
        }
    }

    private EntityPlayer stalkTarget;

    private final class Stalk extends EntityAIBase {
        Stalk() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (!loot.isEmpty() || stealPause > 0 || getAttackTarget() != null || resting() || sleepy()) return false;
            EntityPlayer best = null;
            for (EntityPlayer player : world.getEntitiesWithinAABB(EntityPlayer.class, getEntityBoundingBox().grow(20, 6, 20))) {
                if (player.isCreative() || player.isSpectator() || !canEntityBeSeen(player)) continue;
                if (best == null || getDistanceSq(player) < getDistanceSq(best)) best = player;
            }
            stalkTarget = best;
            return best != null;
        }

        @Override public boolean shouldContinueExecuting() {
            return stalkTarget != null && stalkTarget.isEntityAlive() && loot.isEmpty() && stealPause <= 0
                    && getAttackTarget() == null && getDistanceSq(stalkTarget) < 28 * 28 && !sleepy();
        }

        @Override public void resetTask() { stalkTarget = null; getNavigator().clearPath(); }

        @Override public void updateTask() {
            EntityPlayer target = stalkTarget;
            double distance = getDistance(target);
            boolean seen = watching(target, EntityThief.this);
            getLookHelper().setLookPositionWithEntity(target, 30, 30);
            if (seen && distance < 8) {
                getNavigator().clearPath();
                return;
            }
            if (distance < 1.8 && !seen) {
                steal(target);
                return;
            }
            Vec3d look = target.getLook(1);
            Vec3d behind = new Vec3d(target.posX - look.x * 1.2, target.posY, target.posZ - look.z * 1.2);
            getNavigator().tryMoveToXYZ(behind.x, behind.y, behind.z, distance > 7 ? .95 : .8);
        }
    }

    private final class Flee extends EntityAIBase {
        private EntityPlayer from;

        Flee() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (loot.isEmpty() || ticksExisted >= fleeUntil) return false;
            from = world.getClosestPlayerToEntity(EntityThief.this, 24);
            return from != null;
        }

        @Override public boolean shouldContinueExecuting() { return shouldExecute(); }

        @Override public void updateTask() {
            if (!getNavigator().noPath()) return;
            Vec3d spot = RandomPositionGenerator.findRandomTargetBlockAwayFrom(EntityThief.this, 14, 6, from.getPositionVector());
            if (spot != null) getNavigator().tryMoveToXYZ(spot.x, spot.y, spot.z, 1.15);
        }
    }

    /** The tasks of a servant: opening chests for the owner and bringing the loot over. Called when he is made a servant. */
    void servantTasks() {
        // The shared servant setup hands every monster a melee attack; the vagrant throws stones instead.
        for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(tasks.taskEntries)) {
            if (entry.action instanceof net.minecraft.entity.ai.EntityAIAttackMelee) tasks.removeTask(entry.action);
        }
        tasks.addTask(1, new Pelt());
        tasks.addTask(1, new Deliver());
        tasks.addTask(3, new Looting());
        tasks.addTask(3, new Gather());
    }

    /** Picks up items that have lain around near the owner and brings them over. */
    private final class Gather extends EntityAIBase {
        private EntityItem item;

        Gather() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (!forceGather || !tame() || !loot.isEmpty() || getAttackTarget() != null || rank(2) == 0) return false;
            forceGather = false;
            EntityPlayer owner = ownerPlayer();
            if (owner == null) return false;
            item = null;
            for (EntityItem candidate : world.getEntitiesWithinAABB(EntityItem.class, owner.getEntityBoundingBox().grow(16, 6, 16))) {
                if (!candidate.isEntityAlive() || candidate.getAge() < 40 || candidate.getDistanceSq(owner) < 4) continue;
                if (item == null || candidate.getDistanceSq(EntityThief.this) < item.getDistanceSq(EntityThief.this)) item = candidate;
            }
            EntityPlayer asker = ownerPlayer();
            if (item == null && asker != null) asker.sendStatusMessage(new TextComponentTranslation("necrocraft.thief.skill.nothing"), true);
            return item != null;
        }

        @Override public boolean shouldContinueExecuting() { return item != null && item.isEntityAlive() && loot.isEmpty() && getAttackTarget() == null; }

        @Override public void resetTask() {
            item = null;
            getNavigator().clearPath();
        }

        @Override public void updateTask() {
            if (getDistanceSq(item) > 2.5) {
                if (getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(item, 1.3);
                return;
            }
            loot.add(item.getItem().copy());
            item.setDead();
            playSound(SoundEvents.ENTITY_ITEM_PICKUP, .5F, 1.4F);
            item = null;
        }
    }

    private final class GoBed extends EntityAIBase {
        GoBed() { setMutexBits(1); }

        @Override public boolean shouldExecute() { return wantsRest() && !resting() && getDistanceSq(bed) > 2.5; }

        @Override public boolean shouldContinueExecuting() { return shouldExecute(); }

        @Override public void updateTask() {
            if (getNavigator().noPath()) getNavigator().tryMoveToXYZ(bed.getX() + .5, bed.getY(), bed.getZ() + .5, .9);
        }
    }

    /** Takes what lies in an unlooted or locked chest within reach. Servants work around the owner, wild ones around home. */
    private final class Looting extends EntityAIBase {
        private TileEntity tile;
        private EntityMinecartContainer cart;
        private int work, scan;

        Looting() { setMutexBits(3); }

        private boolean calm(EntityPlayer owner) { return ownerSafe(owner); }

        private boolean unlooted(TileEntity chest) {
            if (SpiderNests.get(world).at(chest.getPos()) != null) return false;
            if (PlayerChests.get(world).has(chest.getPos())) return false;
            if (!tame() && home != null && chest.getPos().distanceSq(home) <= 36) return false;
            if (chest.writeToNBT(new NBTTagCompound()).hasKey("LootTable")) return true;
            return chest instanceof IInventory && !((IInventory) chest).isEmpty();
        }

        private boolean find(BlockPos center) {
            double best = Double.MAX_VALUE;
            tile = null;
            cart = null;
            for (TileEntity candidate : world.loadedTileEntityList) {
                if (!(candidate instanceof net.minecraft.tileentity.TileEntityChest)) continue;
                double d = candidate.getPos().distanceSq(center);
                if (d < best && d <= 18 * 18 && unlooted(candidate)) {
                    best = d;
                    tile = candidate;
                }
            }
            for (EntityMinecartContainer minecart : world.getEntitiesWithinAABB(EntityMinecartContainer.class, new AxisAlignedBB(center).grow(18))) {
                double d = minecart.getDistanceSq(center);
                if (d < best && minecart instanceof net.minecraft.entity.item.EntityMinecartChest
                        && (minecart.writeToNBT(new NBTTagCompound()).hasKey("LootTable") || !minecart.isEmpty())) {
                    best = d;
                    cart = minecart;
                    tile = null;
                }
            }
            return tile != null || cart != null;
        }

        @Override public boolean shouldExecute() {
            if (!loot.isEmpty() || getAttackTarget() != null || resting()) return false;
            if (tame()) {
                // A servant opens chests only when told to.
                if (!forceScan) return false;
                forceScan = false;
                EntityPlayer owner = ownerPlayer();
                if (owner == null) return false;
                if (calm(owner) && find(owner.getPosition())) return true;
                owner.sendStatusMessage(new TextComponentTranslation("necrocraft.thief.skill.nothing"), true);
                return false;
            }
            if (--scan > 0) return false;
            scan = 300;
            return home != null && stalkTarget == null && ticksExisted >= fleeUntil && find(home);
        }

        @Override public boolean shouldContinueExecuting() {
            if (!loot.isEmpty() || getAttackTarget() != null || resting()) return false;
            if (tile != null ? tile.isInvalid() : cart == null || !cart.isEntityAlive()) return false;
            if (!tame()) return true;
            EntityPlayer owner = ownerPlayer();
            return owner != null && calm(owner);
        }

        @Override public void startExecuting() { work = 0; }

        @Override public void resetTask() { getNavigator().clearPath(); }

        @Override public void updateTask() {
            double x = tile != null ? tile.getPos().getX() + .5 : cart.posX;
            double y = tile != null ? tile.getPos().getY() : cart.posY;
            double z = tile != null ? tile.getPos().getZ() + .5 : cart.posZ;
            if (getDistanceSq(x, y, z) > 5.5) {
                if (getNavigator().noPath()) getNavigator().tryMoveToXYZ(x, y, z, 1.1);
                return;
            }
            getNavigator().clearPath();
            getLookHelper().setLookPosition(x, y + .5, z, 30, 30);
            boolean locked = tile instanceof TileEntityLockable && ((TileEntityLockable) tile).isLocked();
            act(1, 5);
            if (work % 8 == 0) playSound(SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, .5F, 1.6F);
            work++;
            if (work < (locked ? 80 : 30) / (1 + .4 * rank(3))) return;
            IInventory inventory;
            if (tile != null) {
                if (locked) ((TileEntityLockable) tile).setLockCode(LockCode.EMPTY_CODE);
                ((TileEntityLockableLoot) tile).fillWithLoot(null);
                inventory = (IInventory) tile;
            } else {
                cart.addLoot(null);
                inventory = cart;
            }
            for (int i = 0; i < inventory.getSizeInventory(); i++) {
                ItemStack stack = inventory.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                loot.add(stack.copy());
                inventory.setInventorySlotContents(i, ItemStack.EMPTY);
            }
            inventory.markDirty();
            playSound(SoundEvents.BLOCK_CHEST_OPEN, .6F, 1.2F);
            UUID master = Servants.ownerOf(EntityThief.this);
            if (master != null && getServer() != null)
                SystemQuests.event(getServer().getPlayerList().getPlayerByUUID(master), SystemQuests.Kind.THIEF, 1);
            tile = null;
            cart = null;
        }
    }

    /** A servant brings what he took from a chest to the owner. */
    private final class Deliver extends EntityAIBase {
        Deliver() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            return tame() && !loot.isEmpty() && getAttackTarget() == null && ownerPlayer() != null;
        }

        @Override public boolean shouldContinueExecuting() { return shouldExecute(); }

        @Override public void updateTask() {
            EntityPlayer owner = ownerPlayer();
            if (getDistanceSq(owner) > 6) {
                if (getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(owner, 1.3);
                return;
            }
            int count = 0;
            for (ItemStack stack : loot) {
                count += stack.getCount();
                if (!owner.inventory.addItemStackToInventory(stack)) owner.dropItem(stack, false);
            }
            loot.clear();
            owner.sendStatusMessage(new TextComponentTranslation("necrocraft.thief.delivered", count), true);
        }
    }

    private final class GoHome extends EntityAIBase {
        GoHome() { setMutexBits(1); }

        @Override public boolean shouldExecute() {
            return !loot.isEmpty() && ticksExisted >= fleeUntil && home != null && getDistanceSq(home) > 9;
        }

        @Override public boolean shouldContinueExecuting() { return shouldExecute(); }

        @Override public void updateTask() {
            if (getNavigator().noPath()) getNavigator().tryMoveToXYZ(home.getX() + .5, home.getY(), home.getZ() + .5, 1.0);
        }
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_VILLAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_VILLAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_VILLAGER_DEATH; }
}
