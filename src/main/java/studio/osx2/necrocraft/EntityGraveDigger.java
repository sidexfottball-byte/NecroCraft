package studio.osx2.necrocraft;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;

/**
 * Grave Digger: a hunched ghoul in a wide hat with a rusty shovel and a coffin strapped to its back.
 * It climbs out of the ground at night on plains and in forests, more often near villages and the Queens' lairs.
 * The hat keeps the sun off; at dawn a wild one burrows back down and is gone.
 * Wild, it slams with the shovel, burrows under a far or perched target and, once, when badly hurt,
 * lets the Coffin Dweller out. As a shadow it fights on its own (a catalog mob); its five skills open at the
 * soul levels of the bestiary (1, 5, 10, 15, 20). All numbers here are a first draft.
 */
@SummonableMob(id = "grave_digger", mana = 50, slots = 1, level = 1)
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class EntityGraveDigger extends EntityMob {
    public static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "grave_digger");
    /** Animation lengths in ticks; the client model plays the Blockbench keyframes over these. */
    public static final int ATTACK_TICKS = 20, ATTACK_HIT = 10, BURROW_TICKS = 64;
    /** Burrow timing: digging, fully underground (teleport), the burst out. */
    static final int DIG_FROM = 14, DIG_TO = 31, UNDER_FROM = 28, MOVE_AT = 36, UNDER_TO = 44, BURST_AT = 47;

    // draft numbers
    static final float HEALTH = 36, DAMAGE = 6, ARMOR = 4, BURST_DAMAGE = 6;
    static final int ATTACK_PAUSE = 30, BURROW_PAUSE = 300, DWELLER_PAUSE = 1800, BURIAL_PAUSE = 400;
    static final double REACH = 3.0, BURROW_MIN = 6, BURROW_MAX = 16;

    /** Skill slots, in the order of the bestiary card. */
    static final int HEAVY_SHOVEL = 0, BURROW = 1, DIGGER = 2, DWELLER = 3, BURIAL = 4;

    private static final DataParameter<Integer> ATTACK = EntityDataManager.createKey(EntityGraveDigger.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> BURROWING = EntityDataManager.createKey(EntityGraveDigger.class, DataSerializers.VARINT);

    private int attackPause, burrowPause = 60, dwellerPause, burialPause, digPause;
    private boolean dwellerUsed, sleeping;
    private EntityLivingBase burrowTarget;

    public EntityGraveDigger(World world) {
        super(world);
        setSize(0.9F, 1.7F);
        experienceValue = 9;
    }

    // ------------------------------------------------------------------ registration

    static void register(Object mod) {
        EntityRegistry.registerModEntity(ID, EntityGraveDigger.class, "grave_digger", 202, mod, 80, 2, true, 0x4a382a, 0x9cf25c);
        EntityRegistry.registerModEntity(EntityCoffinDweller.ID, EntityCoffinDweller.class, "coffin_dweller", 203, mod, 64, 2, true);
    }

    /** Off: they stay in the B gates; a broken gate lets them out. Turn on to have them roam the Overworld at night again. */
    public static final boolean WILD_SPAWN = false;

    /** Night spawn on plains and in forests; villages and lair entrances add more, see {@link #nearPlaces}. */
    static void addNaturalSpawns() {
        for (Biome biome : Biome.REGISTRY) {
            if (biome == null || biome == Biomes.HELL || biome == Biomes.SKY || biome == Biomes.VOID) continue;
            if (!BiomeDictionary.hasType(biome, BiomeDictionary.Type.PLAINS) && !BiomeDictionary.hasType(biome, BiomeDictionary.Type.FOREST)) continue;
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.NETHER) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.END)
                    || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MUSHROOM)) continue;
            if (biome.getSpawnableList(net.minecraft.entity.EnumCreatureType.MONSTER).isEmpty()) continue;
            EntityRegistry.addSpawn(EntityGraveDigger.class, 3, 1, 1, net.minecraft.entity.EnumCreatureType.MONSTER, biome);
        }
    }

    // ------------------------------------------------------------------ basics

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(ATTACK, -1);
        dataManager.register(BURROWING, -1);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(HEALTH);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(DAMAGE);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(ARMOR);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.21);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.4);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
    }

    @Override protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(6, new EntityAIWanderAvoidWater(this, 0.8));
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8));
        tasks.addTask(8, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    /** -1 when not attacking, otherwise ticks since the swing began. */
    public int attackTick() { return dataManager.get(ATTACK); }
    /** -1 when not burrowing, otherwise ticks since the burrow began. */
    public int burrowTick() { return dataManager.get(BURROWING); }

    boolean underground() {
        int b = burrowTick();
        return b >= UNDER_FROM && b < UNDER_TO;
    }

    @Override public boolean attackEntityAsMob(Entity target) { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_ZOMBIE_VILLAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_ZOMBIE_VILLAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_ZOMBIE_VILLAGER_DEATH; }
    @Override protected float getSoundPitch() { return 0.6F + rand.nextFloat() * 0.1F; }
    @Override public float getEyeHeight() { return 1.25F; }
    @Override public boolean canBePushed() { return burrowTick() < 0 && super.canBePushed(); }
    @Override public boolean canBeCollidedWith() { return !underground() && super.canBeCollidedWith(); }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (underground() && source != DamageSource.OUT_OF_WORLD) return false;
        return super.attackEntityFrom(source, amount);
    }

    @Override protected void dropFewItems(boolean byPlayer, int looting) {
        dropItem(Items.ROTTEN_FLESH, rand.nextInt(3 + looting));
        if (rand.nextInt(2) == 0) dropItem(Items.BONE, 1);
        if (byPlayer && rand.nextInt(100) < 4 + looting) entityDropItem(shovelLoot(), 0);
    }

    /** "Grave Digger's Shovel": an iron shovel that digs fast and knocks back. */
    static ItemStack shovelLoot() {
        ItemStack stack = new ItemStack(Items.IRON_SHOVEL);
        stack.addEnchantment(Enchantments.EFFICIENCY, 3);
        stack.addEnchantment(Enchantments.KNOCKBACK, 1);
        NBTTagCompound display = stack.getOrCreateSubCompound("display");
        display.setString("LocName", "item.necrocraft.grave_digger_shovel.name");
        return stack;
    }

    @Override public boolean getCanSpawnHere() {
        BlockPos pos = new BlockPos(posX, getEntityBoundingBox().minY, posZ);
        return world.provider.getDimension() == 0 && !world.isDaytime() && world.canSeeSky(pos) && super.getCanSpawnHere();
    }

    @Override public int getMaxSpawnedInChunk() { return 1; }

    @Override @Nullable public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance difficulty, @Nullable net.minecraft.entity.IEntityLivingData data) {
        data = super.onInitialSpawn(difficulty, data);
        if (!world.isRemote) dirt(posX, posY + 0.2, posZ, 30);
        return data;
    }

    // ------------------------------------------------------------------ who is a foe

    boolean servant() { return Servants.ownerOf(this) != null; }

    /** One of a gate's own: it stays and fights in its hall, it does not go back under the earth at dawn. */
    boolean ofGate() { return getEntityData().hasKey(GateDungeon.TAG) || getEntityData().hasKey("NecroCraftSiege"); }

    boolean enemy(EntityLivingBase e) {
        if (e == null || e == this || !e.isEntityAlive() || e.world != world || isOnSameTeam(e)) return false;
        if (e instanceof EntityCoffinDweller && ((EntityCoffinDweller) e).digger() == this) return false;
        UUID owner = Servants.ownerOf(this);
        if (owner != null) {
            if (e instanceof EntityPlayer || owner.equals(e.getUniqueID()) || owner.equals(Servants.ownerOf(e))) return false;
            return e == getAttackTarget() || e instanceof IMob && ServantAi.isAttackable(e) && Servants.ownerOf(e) == null;
        }
        if (e instanceof EntityPlayer) return !((EntityPlayer) e).isSpectator() && !((EntityPlayer) e).isCreative();
        if (Servants.ownerOf(e) != null) return true;
        return e == getAttackTarget();
    }

    List<EntityLivingBase> foes(double r) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(r, 3, r), this::enemy);
    }

    @Nullable EntityPlayerMP owner() {
        UUID id = Servants.ownerOf(this);
        EntityPlayer p = id == null ? null : world.getPlayerEntityByUUID(id);
        return p instanceof EntityPlayerMP ? (EntityPlayerMP) p : null;
    }

    /** A wild Grave Digger knows its tricks; a shadow learns them with soul levels (1, 5, 10, 15, 20). */
    boolean knows(int skill) {
        if (!servant()) return skill == HEAVY_SHOVEL || skill == BURROW || skill == DWELLER;
        EntityPlayerMP owner = owner();
        BestiaryProgress progress = owner == null ? null : BestiaryProgress.get(owner);
        return progress != null && progress.hasUnlocked(ID) && progress.soul(ID).level() >= SoulProgress.requiredLevel(skill);
    }

    // ------------------------------------------------------------------ combat

    @Override protected void updateAITasks() {
        super.updateAITasks();
        if (attackPause > 0) attackPause--;
        if (burrowPause > 0) burrowPause--;
        if (dwellerPause > 0) dwellerPause--;
        if (burialPause > 0) burialPause--;
        if (digPause > 0) digPause--;

        int burrow = burrowTick();
        if (burrow >= 0) { burrowing(burrow + 1); return; }
        int attack = attackTick();
        EntityLivingBase target = getAttackTarget();
        if (attack >= 0) { swinging(attack + 1, target); return; }
        if (shouldLetDwellerOut()) letDwellerOut(target);
        if (!enemy(target)) {
            if (!servant() && !ofGate() && world.isDaytime() && world.canSeeSky(new BlockPos(posX, posY + 1.5, posZ)) && ticksExisted % 40 == 0) beginSleep();
            else if (servant() && knows(DIGGER)) digForOwner();
            return;
        }

        getLookHelper().setLookPositionWithEntity(target, 30, 30);
        double d = getDistance(target);
        boolean seen = canEntityBeSeen(target);
        if (d <= REACH && seen && attackPause == 0 && Math.abs(target.posY - posY) < 2.2) {
            dataManager.set(ATTACK, 0);
            getNavigator().clearPath();
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.5F);
            return;
        }
        boolean perched = target.posY - posY > 2.5 && d < BURROW_MAX;
        if (knows(BURROW) && burrowPause == 0 && onGround && (perched || d >= BURROW_MIN && d <= BURROW_MAX)) {
            beginBurrow(target);
            return;
        }
        if (d > REACH - 0.6 && ticksExisted % 5 == 0) getNavigator().tryMoveToEntityLiving(target, 1.1);
    }

    private void swinging(int tick, EntityLivingBase target) {
        getNavigator().clearPath();
        dataManager.set(ATTACK, tick);
        if (tick == ATTACK_HIT && enemy(target) && getDistance(target) <= REACH + 0.4) {
            float damage = (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
            if (target.attackEntityFrom(DamageSource.causeMobDamage(this), damage)) {
                float push = knows(HEAVY_SHOVEL) ? 1.2F : 0.5F;
                target.knockBack(this, push, MathHelper.sin(rotationYaw * 0.017453292F), -MathHelper.cos(rotationYaw * 0.017453292F));
                playSound(SoundEvents.BLOCK_ANVIL_LAND, 0.4F, 0.6F);
                dirt(target.posX, target.posY + 0.1, target.posZ, 10);
                if (knows(BURIAL) && burialPause == 0 && target.isEntityAlive() && target.getHealth() < target.getMaxHealth() * 0.25F) bury(target);
            }
        }
        if (tick >= ATTACK_TICKS) { dataManager.set(ATTACK, -1); attackPause = ATTACK_PAUSE; }
    }

    /** Burial: the foe is heaped with earth, it cannot move and sees nothing for 2 s. */
    private void bury(EntityLivingBase target) {
        burialPause = BURIAL_PAUSE;
        target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 40, 9));
        target.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 40, 0));
        target.addPotionEffect(new PotionEffect(MobEffects.JUMP_BOOST, 40, 128, false, false));
        dirt(target.posX, target.posY + target.height * 0.6, target.posZ, 40);
        playSound(SoundEvents.BLOCK_GRAVEL_BREAK, 1.0F, 0.6F);
    }

    // ------------------------------------------------------------------ the burrow

    private void beginBurrow(EntityLivingBase target) {
        burrowTarget = target;
        sleeping = false;
        dataManager.set(BURROWING, 0);
        getNavigator().clearPath();
        playSound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_AMBIENT, 1.2F, 0.5F);
    }

    /** At dawn a wild one goes back under the earth. */
    private void beginSleep() {
        burrowTarget = null;
        sleeping = true;
        dataManager.set(BURROWING, 0);
        getNavigator().clearPath();
    }

    private void burrowing(int tick) {
        getNavigator().clearPath();
        motionX = motionZ = 0;
        dataManager.set(BURROWING, tick);
        if (burrowTarget != null && tick < UNDER_FROM) getLookHelper().setLookPositionWithEntity(burrowTarget, 30, 30);
        if (tick >= DIG_FROM && tick <= DIG_TO && tick % 3 == 0) {
            dirt(posX, posY + 0.2, posZ, 14);
            playSound(SoundEvents.BLOCK_GRAVEL_BREAK, 0.8F, 0.7F + rand.nextFloat() * 0.2F);
        }
        if (sleeping && tick >= DIG_TO) { setDead(); return; }
        if (tick == MOVE_AT) {
            BlockPos spot = burrowTarget != null && burrowTarget.isEntityAlive() && burrowTarget.world == world ? emergeSpot(burrowTarget) : null;
            if (spot != null) setPositionAndUpdate(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        }
        if (tick == UNDER_TO - 2) dirt(posX, posY + 0.2, posZ, 20);
        if (tick == BURST_AT) {
            dirt(posX, posY + 0.3, posZ, 50);
            playSound(SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, 0.9F, 0.6F);
            for (EntityLivingBase foe : foes(1.6)) {
                if (getDistance(foe) > 2.2) continue;
                if (foe.attackEntityFrom(DamageSource.causeMobDamage(this), BURST_DAMAGE)) {
                    foe.motionY = 0.85;
                    foe.velocityChanged = true;
                }
            }
        }
        if (tick >= BURROW_TICKS) {
            dataManager.set(BURROWING, -1);
            burrowPause = BURROW_PAUSE;
            burrowTarget = null;
            if (getAttackTarget() != null && !enemy(getAttackTarget())) setAttackTarget(null);
        }
    }

    /** Where to come up: right under the target if there is room, otherwise next to it. */
    @Nullable private BlockPos emergeSpot(EntityLivingBase target) {
        BlockPos feet = new BlockPos(target.posX, target.getEntityBoundingBox().minY + 0.1, target.posZ);
        int[][] around = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int dy = 0; dy >= -2; dy--) {
            for (int[] o : around) {
                BlockPos p = feet.add(o[0], dy, o[1]);
                if (!world.getBlockState(p.down()).isSideSolid(world, p.down(), EnumFacing.UP)) continue;
                double x = p.getX() + 0.5, y = p.getY(), z = p.getZ() + 0.5;
                if (world.getCollisionBoxes(this, getEntityBoundingBox().offset(x - posX, y - posY, z - posZ)).isEmpty()
                        && !world.containsAnyLiquid(getEntityBoundingBox().offset(x - posX, y - posY, z - posZ))) return p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ the coffin dweller

    private boolean shouldLetDwellerOut() {
        if (!knows(DWELLER) || getHealth() >= getMaxHealth() * 0.3F || !enemy(getAttackTarget())) return false;
        return servant() ? dwellerPause == 0 : !dwellerUsed;
    }

    private void letDwellerOut(EntityLivingBase target) {
        dwellerUsed = true;
        dwellerPause = DWELLER_PAUSE;
        float yaw = renderYawOffset * 0.017453292F;
        EntityCoffinDweller dweller = new EntityCoffinDweller(world, this);
        dweller.setLocationAndAngles(posX + MathHelper.sin(yaw) * 0.7, posY + 0.2, posZ - MathHelper.cos(yaw) * 0.7, rotationYaw + 180, 0);
        dweller.setAttackTarget(target);
        world.spawnEntity(dweller);
        playSound(SoundEvents.BLOCK_WOODEN_DOOR_OPEN, 1.0F, 0.5F);
        playSound(SoundEvents.ENTITY_SKELETON_AMBIENT, 1.0F, 1.5F);
    }

    // ------------------------------------------------------------------ the digger (a shadow's chore)

    /** While the owner crouches and looks at earth, sand or gravel near by, the shadow digs a 3x3 patch there for them. */
    private void digForOwner() {
        if (digPause > 0 || ticksExisted % 4 != 0) return;
        EntityPlayerMP owner = owner();
        if (owner == null || !owner.isSneaking() || owner.getDistance(this) > 16) return;
        Vec3d eye = owner.getPositionEyes(1), end = eye.add(owner.getLook(1).scale(6));
        RayTraceResult hit = world.rayTraceBlocks(eye, end, false, true, false);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || !diggable(hit.getBlockPos())) return;
        BlockPos center = hit.getBlockPos();
        if (getDistanceSq(center) > 3.2 * 3.2) {
            getNavigator().tryMoveToXYZ(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5, 1.0);
            return;
        }
        getNavigator().clearPath();
        getLookHelper().setLookPosition(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 30, 30);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = center.add(dx, 0, dz);
                if (!diggable(p)) continue;
                IBlockState state = world.getBlockState(p);
                NonNullList<ItemStack> drops = NonNullList.create();
                state.getBlock().getDrops(drops, world, p, state, 0);
                world.destroyBlock(p, false);
                for (ItemStack stack : drops)
                    if (!owner.inventory.addItemStackToInventory(stack))
                        world.spawnEntity(new EntityItem(world, owner.posX, owner.posY + 0.5, owner.posZ, stack));
                swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
                digPause = 8;
                return;
            }
    }

    private boolean diggable(BlockPos p) {
        IBlockState state = world.getBlockState(p);
        Material m = state.getMaterial();
        if (m != Material.GROUND && m != Material.GRASS && m != Material.SAND && m != Material.CLAY && m != Material.CRAFTED_SNOW) return false;
        Block block = state.getBlock();
        return !block.hasTileEntity(state) && state.getBlockHardness(world, p) >= 0 && state.getBlockHardness(world, p) < 1.0F;
    }

    // ------------------------------------------------------------------ effects

    void dirt(double x, double y, double z, int count) {
        if (!(world instanceof WorldServer)) return;
        BlockPos below = new BlockPos(x, y - 0.5, z);
        IBlockState state = world.getBlockState(below);
        if (state.getMaterial() == Material.AIR) state = net.minecraft.init.Blocks.DIRT.getDefaultState();
        ((WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_DUST, x, y, z, count, 0.4, 0.2, 0.4, 0.15, Block.getStateId(state));
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote && rand.nextInt(10) == 0 && burrowTick() < 0) {
            // a green glow leaking from the coffin cracks
            float yaw = renderYawOffset * 0.017453292F;
            double x = posX + MathHelper.sin(yaw) * 0.35, z = posZ - MathHelper.cos(yaw) * 0.35;
            world.spawnParticle(EnumParticleTypes.SPELL_MOB, x, posY + 1.1 + rand.nextDouble() * 0.4, z, 0.45, 0.95, 0.35);
        }
    }

    // ------------------------------------------------------------------ villages and lairs

    /** Near a village or a Queen's lair entrance at night a Grave Digger sometimes climbs out: 1 in 4 every 20 s, at most 2 around. */
    @SubscribeEvent
    public static void nearPlaces(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.world;
        if (!WILD_SPAWN || world.provider.getDimension() != 0 || world.isDaytime() || world.getTotalWorldTime() % 400 != 200
                || world.getDifficulty() == net.minecraft.world.EnumDifficulty.PEACEFUL) return;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || world.rand.nextInt(4) != 0) continue;
            BlockPos center = null;
            List<EntityLairPortal> portals = world.getEntitiesWithinAABB(EntityLairPortal.class, player.getEntityBoundingBox().grow(48, 24, 48));
            if (!portals.isEmpty()) center = portals.get(world.rand.nextInt(portals.size())).getPosition();
            else {
                net.minecraft.village.Village village = world.getVillageCollection().getNearestVillage(player.getPosition(), 48);
                if (village != null) center = village.getCenter();
            }
            if (center == null) continue;
            if (world.getEntitiesWithinAABB(EntityGraveDigger.class, new net.minecraft.util.math.AxisAlignedBB(center).grow(40, 20, 40)).size() >= 2) continue;
            for (int attempt = 0; attempt < 8; attempt++) {
                double a = world.rand.nextDouble() * Math.PI * 2, r = 8 + world.rand.nextDouble() * 16;
                BlockPos top = world.getTopSolidOrLiquidBlock(new BlockPos(center.getX() + Math.cos(a) * r, 0, center.getZ() + Math.sin(a) * r));
                if (player.getDistanceSq(top) < 12 * 12 || !world.getBlockState(top.down()).isSideSolid(world, top.down(), EnumFacing.UP)
                        || !world.isAirBlock(top) || !world.isAirBlock(top.up()) || !world.canSeeSky(top)) continue;
                EntityGraveDigger digger = new EntityGraveDigger(world);
                digger.setLocationAndAngles(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, world.rand.nextFloat() * 360, 0);
                if (!world.getCollisionBoxes(digger, digger.getEntityBoundingBox()).isEmpty()) continue;
                digger.onInitialSpawn(world.getDifficultyForLocation(top), null);
                world.spawnEntity(digger);
                world.playSound(null, top, SoundEvents.BLOCK_GRAVEL_BREAK, SoundCategory.HOSTILE, 1, 0.6F);
                break;
            }
        }
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("DwellerUsed", dwellerUsed);
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        dwellerUsed = tag.getBoolean("DwellerUsed");
    }
}
