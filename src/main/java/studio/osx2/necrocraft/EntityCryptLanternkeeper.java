package studio.osx2.necrocraft;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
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
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;

/**
 * Crypt Lanternkeeper: a hooded skeleton that floats a hand's width above the ground and carries a soul lantern.
 * It comes out at night on the surface, more often near the entrances of the Queens' lairs, and melts away at dawn.
 * Wild, it swings the lantern, throws a homing soul wisp and once, when badly hurt, drains souls around it.
 * As a shadow it fights on its own (a catalog mob); its five skills open at the soul levels of the bestiary
 * (1, 5, 10, 15, 20). While the servant skills are being redone ({@link SoulProgress#REDOING}) the level alone counts.
 * All numbers here are a first draft.
 */
@SummonableMob(id = "crypt_lanternkeeper", mana = 45, slots = 1, level = 1)
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class EntityCryptLanternkeeper extends EntityMob {
    public static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "crypt_lanternkeeper");
    /** Animation lengths in ticks; the client model plays the Blockbench keyframes over these. */
    public static final int ATTACK_TICKS = 16, ATTACK_HIT = 9, HARVEST_TICKS = 48;

    /** Off: they stay in the B gates; a broken gate lets them out. Turn on to have them roam the Overworld at night again. */
    public static final boolean WILD_SPAWN = false;

    // draft numbers
    static final float HEALTH = 26, DAMAGE = 5, ARMOR = 2;
    static final int ATTACK_PAUSE = 30, WISP_PAUSE = 100, HARVEST_PAUSE = 600;
    static final double REACH = 2.9, WISP_MIN = 5, WISP_MAX = 12, HARVEST_RADIUS = 5, LIGHT_RADIUS = 10;

    /** Skill slots, in the order of the bestiary card. */
    static final int SOUL_LIGHT = 0, CHILL_STRIKE = 1, SOUL_GATHER = 2, WISP = 3, HARVEST = 4;

    private static final DataParameter<Integer> ATTACK = EntityDataManager.createKey(EntityCryptLanternkeeper.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> HARVESTING = EntityDataManager.createKey(EntityCryptLanternkeeper.class, DataSerializers.VARINT);

    private int attackPause, wispPause = 40, harvestPause;
    private boolean harvestUsed;
    private EntityLivingBase harvestTarget;

    public EntityCryptLanternkeeper(World world) {
        super(world);
        setSize(0.7F, 1.95F);
        experienceValue = 8;
    }

    // ------------------------------------------------------------------ registration

    static void register(Object mod) {
        EntityRegistry.registerModEntity(ID, EntityCryptLanternkeeper.class, "crypt_lanternkeeper", 200, mod, 80, 2, true, 0x3a3348, 0x7ff4ff);
        EntityRegistry.registerModEntity(new ResourceLocation(NecroCraft.ID, "soul_wisp"), EntitySoulWisp.class, "soul_wisp", 201, mod, 64, 1, true);
    }

    /** Rare night spawn on the surface of ordinary overworld biomes; the lair entrances add more, see {@link #nearLairs}. */
    static void addNaturalSpawns() {
        for (Biome biome : Biome.REGISTRY) {
            if (biome == null || biome == Biomes.HELL || biome == Biomes.SKY || biome == Biomes.VOID) continue;
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.NETHER) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.END)
                    || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MUSHROOM) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN)
                    || BiomeDictionary.hasType(biome, BiomeDictionary.Type.RIVER)) continue;
            if (biome.getSpawnableList(net.minecraft.entity.EnumCreatureType.MONSTER).isEmpty()) continue;
            EntityRegistry.addSpawn(EntityCryptLanternkeeper.class, 3, 1, 1, net.minecraft.entity.EnumCreatureType.MONSTER, biome);
        }
    }

    // ------------------------------------------------------------------ basics

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(ATTACK, -1);
        dataManager.register(HARVESTING, -1);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(HEALTH);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(DAMAGE);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(ARMOR);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.23);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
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
    /** -1 when not harvesting, otherwise ticks since the harvest began. */
    public int harvestTick() { return dataManager.get(HARVESTING); }

    @Override public boolean attackEntityAsMob(Entity target) { return false; }
    @Override public void fall(float distance, float multiplier) {}
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_STRAY_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_STRAY_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_STRAY_DEATH; }
    @Override protected float getSoundPitch() { return 0.75F + rand.nextFloat() * 0.1F; }
    @Override public float getEyeHeight() { return 1.62F; }

    @Override protected void dropFewItems(boolean byPlayer, int looting) {
        dropItem(Items.BONE, rand.nextInt(3 + looting));
        if (rand.nextInt(2) == 0) dropItem(Items.GLOWSTONE_DUST, 1 + rand.nextInt(1 + looting));
        if (byPlayer && rand.nextInt(20) == 0) dropItem(Items.EXPERIENCE_BOTTLE, 1);
    }

    @Override public boolean getCanSpawnHere() {
        BlockPos pos = new BlockPos(posX, getEntityBoundingBox().minY, posZ);
        return world.provider.getDimension() == 0 && !world.isDaytime() && world.canSeeSky(pos) && super.getCanSpawnHere();
    }

    @Override public int getMaxSpawnedInChunk() { return 1; }

    // ------------------------------------------------------------------ who is a foe

    boolean servant() { return Servants.ownerOf(this) != null; }

    boolean enemy(EntityLivingBase e) {
        if (e == null || e == this || !e.isEntityAlive() || e.world != world || isOnSameTeam(e)) return false;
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

    /** A wild Lanternkeeper knows its tricks; a shadow learns them with soul levels (1, 5, 10, 15, 20). */
    boolean knows(int skill) {
        if (!servant()) return skill == CHILL_STRIKE || skill == WISP || skill == HARVEST;
        EntityPlayerMP owner = owner();
        BestiaryProgress progress = owner == null ? null : BestiaryProgress.get(owner);
        return progress != null && progress.hasUnlocked(ID) && progress.soul(ID).level() >= SoulProgress.requiredLevel(skill);
    }

    // ------------------------------------------------------------------ combat

    @Override protected void updateAITasks() {
        super.updateAITasks();
        if (attackPause > 0) attackPause--;
        if (wispPause > 0) wispPause--;
        if (harvestPause > 0) harvestPause--;
        if (servant() && ticksExisted % 40 == 0 && knows(SOUL_LIGHT)) soulLight();

        int harvest = harvestTick();
        if (harvest >= 0) { harvesting(harvest + 1); return; }
        int attack = attackTick();
        EntityLivingBase target = getAttackTarget();
        if (attack >= 0) { swinging(attack + 1, target); return; }
        if (!enemy(target)) return;

        getLookHelper().setLookPositionWithEntity(target, 30, 30);
        double d = getDistance(target);
        boolean seen = canEntityBeSeen(target);
        if (shouldHarvest()) { beginHarvest(target); return; }
        if (d <= REACH && seen && attackPause == 0) {
            dataManager.set(ATTACK, 0);
            getNavigator().clearPath();
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.6F);
            return;
        }
        if (d >= WISP_MIN && d <= WISP_MAX && seen && wispPause == 0 && knows(WISP)) {
            throwWisp(target);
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
                if (knows(CHILL_STRIKE)) target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 60, 1));
                playSound(SoundEvents.BLOCK_NOTE_BELL, 0.7F, 0.5F);
                sparks(target.posX, target.posY + target.height * 0.6, target.posZ, 8);
            }
        }
        if (tick >= ATTACK_TICKS) { dataManager.set(ATTACK, -1); attackPause = ATTACK_PAUSE; }
    }

    private boolean shouldHarvest() {
        if (!knows(HARVEST) || harvestPause > 0) return false;
        if (!servant()) return !harvestUsed && getHealth() < getMaxHealth() * 0.4F;
        return !foes(HARVEST_RADIUS).isEmpty();
    }

    private void beginHarvest(EntityLivingBase target) {
        harvestUsed = true;
        harvestTarget = target;
        dataManager.set(HARVESTING, 0);
        getNavigator().clearPath();
        playSound(SoundEvents.EVOCATION_ILLAGER_PREPARE_SUMMON, 1.2F, 0.7F);
    }

    /** Ticks 10..40: every 10 ticks one point of damage to each foe in reach (2 a second), half of it heals allies. */
    private void harvesting(int tick) {
        getNavigator().clearPath();
        motionX = motionZ = 0;
        dataManager.set(HARVESTING, tick);
        if (harvestTarget != null) getLookHelper().setLookPositionWithEntity(harvestTarget, 30, 30);
        if (tick >= 10 && tick <= 40 && tick % 10 == 0) {
            float drained = 0;
            for (EntityLivingBase foe : foes(HARVEST_RADIUS)) {
                if (getDistance(foe) > HARVEST_RADIUS) continue;
                if (foe.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, this), 1.0F)) {
                    drained += 1.0F;
                    sparks(foe.posX, foe.posY + foe.height * 0.5, foe.posZ, 4);
                }
            }
            if (drained > 0) healAllies(drained * 0.5F);
        }
        if (tick >= HARVEST_TICKS) {
            dataManager.set(HARVESTING, -1);
            harvestPause = HARVEST_PAUSE;
            harvestTarget = null;
        }
    }

    private void healAllies(float amount) {
        if (!servant()) { heal(amount); return; }
        EntityPlayerMP owner = owner();
        heal(amount);
        if (owner != null && owner.getDistance(this) <= 8) owner.heal(amount);
        if (owner == null) return;
        for (EntityLiving ally : Servants.servantsOf(owner))
            if (ally != this && ally.world == world && ally.getDistance(this) <= 6) ally.heal(amount);
    }

    private void throwWisp(EntityLivingBase target) {
        wispPause = WISP_PAUSE;
        EntitySoulWisp wisp = new EntitySoulWisp(world, this, target);
        world.spawnEntity(wisp);
        playSound(SoundEvents.ENTITY_VEX_CHARGE, 0.9F, 0.8F);
    }

    private void soulLight() {
        for (EntityLivingBase foe : foes(LIGHT_RADIUS))
            if (getDistance(foe) <= LIGHT_RADIUS && !(foe instanceof EntityPlayer))
                foe.addPotionEffect(new PotionEffect(MobEffects.GLOWING, 60, 0, true, false));
    }

    void sparks(double x, double y, double z, int count) {
        if (world instanceof WorldServer)
            ((WorldServer) world).spawnParticle(EnumParticleTypes.END_ROD, x, y, z, count, 0.25, 0.3, 0.25, 0.02);
    }

    // ------------------------------------------------------------------ ticking: dawn, lantern light

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) {
            if (rand.nextInt(6) == 0) {
                float yaw = renderYawOffset * 0.017453292F;
                double side = 0.36, x = posX - MathHelper.cos(yaw) * side, z = posZ - MathHelper.sin(yaw) * side;
                world.spawnParticle(EnumParticleTypes.END_ROD, x, posY + 0.3, z, 0, 0.015, 0);
            }
            return;
        }
        // Wild ones melt away at dawn under the open sky, leaving nothing behind.
        if (!servant() && !getEntityData().hasKey(GateDungeon.TAG) && !getEntityData().hasKey("NecroCraftSiege") && world.isDaytime() && !world.isRaining() && ticksExisted % 20 == 0
                && world.canSeeSky(new BlockPos(posX, posY + getEyeHeight(), posZ))) {
            sparks(posX, posY + 1, posZ, 20);
            playSound(SoundEvents.ENTITY_STRAY_DEATH, 0.6F, 1.4F);
            setDead();
        }
    }

    @Override public boolean canBePushed() { return harvestTick() < 0 && super.canBePushed(); }

    // ------------------------------------------------------------------ events

    /** Soul Gather: a foe that falls near a shadow Lanternkeeper gives its owner one point of health. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim.world.isRemote || victim instanceof EntityPlayer || Servants.ownerOf(victim) != null) return;
        if (!(victim instanceof IMob)) return;
        AxisAlignedBB box = victim.getEntityBoundingBox().grow(8, 4, 8);
        for (EntityCryptLanternkeeper keeper : victim.world.getEntitiesWithinAABB(EntityCryptLanternkeeper.class, box)) {
            if (!keeper.servant() || !keeper.knows(SOUL_GATHER)) continue;
            EntityPlayerMP owner = keeper.owner();
            if (owner == null || owner.getDistance(keeper) > 24) continue;
            owner.heal(1.0F);
            keeper.sparks(victim.posX, victim.posY + victim.height * 0.5, victim.posZ, 6);
            break;
        }
    }

    /** Near a Queen's lair entrance at night a Lanternkeeper sometimes rises: 1 in 3 every 20 seconds, at most 2 around. */
    @SubscribeEvent
    public static void nearLairs(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.world;
        if (!WILD_SPAWN || world.provider.getDimension() != 0 || world.isDaytime() || world.getTotalWorldTime() % 400 != 0
                || world.getDifficulty() == net.minecraft.world.EnumDifficulty.PEACEFUL) return;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || world.rand.nextInt(3) != 0) continue;
            List<EntityLairPortal> portals = world.getEntitiesWithinAABB(EntityLairPortal.class, player.getEntityBoundingBox().grow(48, 24, 48));
            if (portals.isEmpty()) continue;
            EntityLairPortal portal = portals.get(world.rand.nextInt(portals.size()));
            if (world.getEntitiesWithinAABB(EntityCryptLanternkeeper.class, portal.getEntityBoundingBox().grow(32, 16, 32)).size() >= 2) continue;
            for (int attempt = 0; attempt < 8; attempt++) {
                double a = world.rand.nextDouble() * Math.PI * 2, r = 6 + world.rand.nextDouble() * 10;
                BlockPos top = world.getTopSolidOrLiquidBlock(new BlockPos(portal.posX + Math.cos(a) * r, 0, portal.posZ + Math.sin(a) * r));
                if (player.getDistanceSq(top) < 10 * 10 || !world.getBlockState(top.down()).isSideSolid(world, top.down(), net.minecraft.util.EnumFacing.UP)
                        || !world.isAirBlock(top) || !world.isAirBlock(top.up())) continue;
                EntityCryptLanternkeeper keeper = new EntityCryptLanternkeeper(world);
                keeper.setLocationAndAngles(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, world.rand.nextFloat() * 360, 0);
                if (!world.getCollisionBoxes(keeper, keeper.getEntityBoundingBox()).isEmpty()) continue;
                keeper.onInitialSpawn(world.getDifficultyForLocation(top), null);
                world.spawnEntity(keeper);
                keeper.sparks(keeper.posX, keeper.posY + 0.5, keeper.posZ, 12);
                world.playSound(null, top, SoundEvents.ENTITY_STRAY_AMBIENT, SoundCategory.HOSTILE, 1, 0.6F);
                break;
            }
        }
    }

    @Override public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("HarvestUsed", harvestUsed);
    }

    @Override public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        harvestUsed = tag.getBoolean("HarvestUsed");
    }
}
