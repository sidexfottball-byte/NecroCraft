package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateClimber;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class EntitySpiderQueen extends EntitySpider {
    public static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "spider_queen");
    static final NecroCraftConfig.SpiderQueen CONFIG = NecroCraftConfig.SPIDER_QUEEN;
    private static final float WIDTH = 5.5F, HEIGHT = 3.2F;
    private static final double LEAP_RADIUS = 4;
    private static final DataParameter<Byte> POSE = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.BYTE);
    private static final DataParameter<Integer> POSE_START = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> POSE_DURATION = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> CROUCH = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SUMMONED = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.BOOLEAN);
    private static final QueenPose[] POSES = QueenPose.values();
    private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.necrocraft.spider_queen.name"),
            BossInfo.Color.PURPLE, BossInfo.Overlay.PROGRESS);
    private final Set<UUID> party = new HashSet<>();
    private final Map<UUID, Long> brood = new HashMap<>();
    private final List<WebPool> pools = new ArrayList<>();
    private final Map<BlockPos, AcidTarget> acidTargets = new LinkedHashMap<>();
    private BlockPos home;
    private boolean arenaBoss;
    private int phase = 1;
    private int attacks;
    private long started;
    private long readyAt;
    private long switchTargetAt;
    @Nullable private UUID lastTarget;
    private long nextPursuitAt;
    private long expandAfter;
    private Vec3d pursuitSample;
    private int stalledPursuit;
    private Vec3d landing;
    private QueenMarker thread;
    private QueenMarker healingCocoon;
    private long nextAcid;
    @Nullable private Vec3d acidAim;
    @Nullable private BlockPos acidBlock;
    @Nullable private AcidTarget acidCover;
    @Nullable private QueenAcidShot acidShot;
    private long nextDodge;
    private long nextGrab, nextBlink;
    @Nullable private EntityPlayerMP grabTarget;
    private long nextHeal;
    private int lastImpact = Integer.MIN_VALUE;
    private boolean doubleLeap;
    private boolean leapHit;
    private boolean tossNext = true;
    private Vec3d leapHeading = Vec3d.ZERO;
    private double leapSpeed;
    private final QueenServantSkills servantSkills = new QueenServantSkills();

    public EntitySpiderQueen(World world) {
        super(world);
        setSize(WIDTH, HEIGHT);
        setHealth(getMaxHealth());
        enablePersistence();
        experienceValue = 0;
    }

    @Override
    protected void initEntityAI() { tasks.addTask(0, new EntityAISwimming(this)); }

    @Override
    protected PathNavigate createNavigator(World world) {
        return new PathNavigateClimber(this, world) {
            @Override
            protected boolean isDirectPathBetweenPoints(Vec3d from, Vec3d to, int xSize, int ySize, int zSize) {
                // The ground navigator's wide shortcut scan can stall a server tick. The path already has valid waypoints.
                return (xSize <= 2 || isSummonedQueen()) && super.isDirectPathBetweenPoints(from, to, xSize, ySize, zSize);
            }
        };
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(CONFIG.bossHealth());
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.31);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(POSE, (byte) 0);
        dataManager.register(POSE_START, 0);
        dataManager.register(POSE_DURATION, 0);
        dataManager.register(CROUCH, false);
        dataManager.register(SUMMONED, false);
    }

    void setArenaHome(BlockPos home) {
        this.home = home;
        arenaBoss = true;
        setPosition(home.getX() + .5, home.getY(), home.getZ() + .5);
    }

    public boolean isSummonedQueen() { return dataManager.get(SUMMONED); }

    void prepareServant() {
        dataManager.set(SUMMONED, true);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.servantArmor);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(CONFIG.servantHealth);
        setHealth(getMaxHealth());
    }

    @Override public boolean isNonBoss() { return isSummonedQueen(); }
    @Override public double getMountedYOffset() { return height * .77; }

    @Override
    public void setDead() {
        if (!world.isRemote) releaseGrab();
        if (world instanceof WorldServer && isSummonedQueen()) {
            UUID owner = Servants.ownerOf(this);
            QueenArmyData queens = QueenArmyData.get((WorldServer) world);
            if (queens.matches(owner, getUniqueID())) queens.recall(owner);
        }
        super.setDead();
    }
    @Override protected boolean canDespawn() { return false; }
    @Override @Nullable protected ResourceLocation getLootTable() { return null; }
    @Override public boolean attackEntityAsMob(Entity target) {
        return isSummonedQueen() && target.attackEntityFrom(DamageSource.causeMobDamage(this),
                (float) (CONFIG.biteDamage * CONFIG.servantDamageRatio));
    }

    public QueenPose pose() { return POSES[dataManager.get(POSE)]; }
    public int poseDuration() { return dataManager.get(POSE_DURATION); }
    public boolean squeezed() { return dataManager.get(CROUCH); }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (world.isRemote && CROUCH.equals(key)) resize(squeezed());
    }

    public float poseAge(float partial) {
        return Math.max(0, (int) world.getTotalWorldTime() - dataManager.get(POSE_START) + partial);
    }

    public float landingShake(float partial) {
        if (lastImpact == Integer.MIN_VALUE) return Float.MAX_VALUE;
        return ticksExisted - lastImpact + partial;
    }

    @Override public void handleStatusUpdate(byte id) {
        if (id == 63) lastImpact = ticksExisted;
        else super.handleStatusUpdate(id);
    }

    @Override public void addTrackingPlayer(EntityPlayerMP player) {
        super.addTrackingPlayer(player);
        if (!isSummonedQueen()) bar.addPlayer(player);
    }
    @Override public void removeTrackingPlayer(EntityPlayerMP player) { super.removeTrackingPlayer(player); bar.removePlayer(player); }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!world.isRemote && isEntityAlive()) {
            if (isSummonedQueen()) {
                if (ticksExisted % 20 == 0) {
                    QueenArmyData.get((WorldServer) world).update(Servants.ownerOf(this), this);
                    brood.entrySet().removeIf(entry -> entry.getValue() <= world.getTotalWorldTime());
                }
                servantSkills.tick(this);
            }
            else tickFight((WorldServer) world);
        }
    }

    private void tickFight(WorldServer server) {
        if (home == null) home = getPosition();
        long now = server.getTotalWorldTime();
        bar.setPercent(getHealth() / getMaxHealth());
        if (now % 10 == 0 && pose() != QueenPose.COCOON) brood.entrySet().removeIf(entry -> entry.getValue() <= now);
        if (party.isEmpty() && now % 10 != 0) return;
        List<EntityPlayerMP> alive = nearbyPlayers();
        if (alive.isEmpty()) {
            if (fighting()) resetFight();
            return;
        }
        if (party.isEmpty()) {
            for (EntityPlayerMP player : alive) party.add(player.getUniqueID());
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(Math.min(1024,
                    CONFIG.bossHealth() + CONFIG.extraHealthPerPlayer * (Math.min(4, party.size()) - 1)));
            setHealth(getMaxHealth());
            selectTarget(alive, now);
            setPose(QueenPose.SCREAM);
        }
        EntityPlayerMP target = pose() == QueenPose.IDLE ? selectTarget(alive, now)
                : alive.contains(getAttackTarget()) ? (EntityPlayerMP) getAttackTarget() : null;
        PotionEffect veil = getActivePotionEffect(MobEffects.INVISIBILITY);
        if (veil != null && veil.getDuration() == 14) {
            playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, 1.2F, .46F);
        }
        if (veil != null && veil.getDuration() <= 14 && veil.getDuration() % 3 == 0) {
            veilGlints(server);
        }
        tickPools(server, alive, now);
        if (isInvisible() && now % 8 == 0 && onGround
                && (posX - prevPosX) * (posX - prevPosX) + (posZ - prevPosZ) * (posZ - prevPosZ) > .004) {
            hiddenFootstep(server);
        }
        if (phase < 3 && pose() != QueenPose.SCREAM && getHealth() <= phaseThreshold() + .001F) {
            phase++;
            getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
            cancelThread();
            releaseGrab();
            attacks = 0;
            nextGrab = now + 30;
            nextBlink = now + 80;
            setPose(QueenPose.SCREAM);
        }
        QueenPose state = pose();
        if (state == QueenPose.COCOON) {
            getNavigator().clearPath();
            motionX = motionZ = 0;
            if (healingCocoon == null || healingCocoon.isDead) {
                healingCocoon = null;
                leaveHealingCocoon();
            } else if (now >= nextHeal) {
                heal((float) (getMaxHealth() * CONFIG.cocoonHealPercentPerSecond / 100));
                nextHeal = now + 20;
            }
            return;
        }
        if (state == QueenPose.IDLE) {
            if (aimAcid(server, alive, now)) return;
            if (now >= readyAt && !specialAttack(target, now)) chooseAttack(target);
            if (pose() == QueenPose.IDLE) seek(target, now);
            return;
        }
        int elapsed = (int) (now - started);
        if (state != QueenPose.LEAP && state != QueenPose.DODGE
                && state != QueenPose.SHIELD_RECOIL && state != QueenPose.SHIELD_STEP && state != QueenPose.GRAB_WINDUP) {
            getNavigator().clearPath();
            motionX *= .45;
            motionZ *= .45;
        }
        if (state == QueenPose.SCREAM) {
            motionX = motionZ = 0;
            if (target != null && elapsed < QueenPose.SCREAM_ONSET_TICK) turnToward(target);
            if (elapsed == QueenPose.SCREAM_ONSET_TICK) {
                roar();
                if (phase > 1) pushWave(server, 8);
                phaseBurst(server);
            }
        } else if (state == QueenPose.ACID_CHARGE && acidAim != null) {
            turnToward(acidAim.x, acidAim.z);
            if (elapsed == Math.max(2, poseDuration() - 5)) {
                playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, .58F, .62F);
                Vec3d mouth = acidMouth(acidAim);
                server.spawnParticle(EnumParticleTypes.SLIME, mouth.x, mouth.y, mouth.z, 8, .19, .13, .19, .02);
            }
        } else if (state == QueenPose.BITE || state == QueenPose.SWEEP || state == QueenPose.TOSS
                || state == QueenPose.WEB_SHOT || state == QueenPose.VENOM || state == QueenPose.HARPOON) {
            if (target == null) {
                cancelThread();
                setPose(QueenPose.RECOVER);
                return;
            }
            turnToward(target);
        }
        if (state == QueenPose.GRAB_WINDUP) {
            approachGrab(now, elapsed);
            return;
        }
        if (state == QueenPose.GRAB_HOLD || state == QueenPose.GRAB_THROW || state == QueenPose.GRAB_CRUSH) {
            tickGrab(state, elapsed);
            return;
        }
        if (state == QueenPose.LEAP) {
            advanceLeap(server, elapsed);
        } else if (state == QueenPose.AIM_LEAP && elapsed < poseDuration()) {
            telegraphLeap(server, target, elapsed);
        } else if (elapsed >= poseDuration()) {
            release(state, server, target);
        }
    }

    private void beginHealingCocoon(WorldServer server, long now) {
        getNavigator().clearPath();
        motionX = motionY = motionZ = 0;
        int count = Math.min(CONFIG.broodLimit, Math.min(4, party.size()) + 2);
        for (int i = 0; i < 8 && brood.size() < count; i++) {
            BlockPos spot = nearbyGround(i);
            if (spot != null) spawnHelper(spot);
        }
        QueenMarker shell = QueenMarker.healing(this);
        if (server.spawnEntity(shell)) {
            healingCocoon = shell;
            nextHeal = now + 20;
            setPose(QueenPose.COCOON);
        } else {
            leaveHealingCocoon();
        }
    }

    private void leaveHealingCocoon() {
        addPotionEffect(new PotionEffect(MobEffects.INVISIBILITY, CONFIG.cocoonVeilSeconds * 20, 0, false, false));
        setPose(QueenPose.RECOVER);
    }

    boolean canCounterPlacement(EntityPlayerMP player) {
        return fighting() && player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                && withinEncounter(player);
    }

    void markAcidTarget(BlockPos pos, IBlockState placed, IBlockState previous) {
        if (acidTargets.size() >= 512 && !acidTargets.containsKey(pos)) acidTargets.remove(acidTargets.keySet().iterator().next());
        acidTargets.put(pos.toImmutable(), new AcidTarget(placed, previous));
    }

    void forgetAcidTarget(BlockPos pos) { acidTargets.remove(pos); }

    private boolean aimAcid(WorldServer server, List<EntityPlayerMP> players, long now) {
        if (acidTargets.isEmpty() || now < nextAcid || (acidShot != null && acidShot.isEntityAlive())
                || !ForgeEventFactory.getMobGriefingEvent(server, this)) return false;
        for (EntityPlayerMP player : players) {
            if (getDistanceSq(player) > 24 * 24 || canEntityBeSeen(player)) continue;
            RayTraceResult hit = server.rayTraceBlocks(getPositionEyes(1), player.getPositionEyes(1), false, true, false);
            if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) continue;
            BlockPos pos = hit.getBlockPos();
            AcidTarget target = acidTargets.get(pos);
            if (target == null || !validAcidCover(pos, target)) continue;
            Vec3d aim = hit.hitVec.subtract(new Vec3d(hit.sideHit.getDirectionVec()).scale(.085));
            RayTraceResult line = server.rayTraceBlocks(acidMouth(aim), aim, false, true, false);
            if (line == null || !pos.equals(line.getBlockPos())) continue;
            acidAim = aim;
            acidBlock = pos;
            acidCover = target;
            getNavigator().clearPath();
            turnToward(aim.x, aim.z);
            setPose(QueenPose.ACID_CHARGE);
            playSound(SoundEvents.ENTITY_SLIME_SQUISH, .67F, .61F);
            return true;
        }
        return false;
    }

    private Vec3d acidMouth(Vec3d aim) {
        Vec3d center = getPositionVector().addVector(0, height * .47, 0);
        Vec3d toward = aim.subtract(center);
        Vec3d forward = new Vec3d(toward.x, 0, toward.z).normalize();
        return center.add(forward.scale(Math.min(width * .32, toward.lengthVector() * .40)));
    }

    private void spitAcid(WorldServer server) {
        if (acidAim != null && acidBlock != null && acidCover != null && validAcidCover(acidBlock, acidCover)
                && ForgeEventFactory.getMobGriefingEvent(server, this)) {
            Vec3d mouth = acidMouth(acidAim);
            QueenAcidShot shot = new QueenAcidShot(server, this, mouth, acidAim, acidBlock, acidCover);
            if (server.spawnEntity(shot)) {
                acidShot = shot;
                playSound(SoundEvents.ENTITY_LLAMA_SPIT, 1.10F, .64F);
                playSound(SoundEvents.ENTITY_SLIME_JUMP, .67F, 1.16F);
                server.spawnParticle(EnumParticleTypes.SLIME, mouth.x, mouth.y, mouth.z, 12, .17, .17, .17, .085);
            }
        }
        acidAim = null;
        acidBlock = null;
        acidCover = null;
        nextAcid = server.getTotalWorldTime() + CONFIG.acidCooldownTicks;
    }

    private boolean validAcidCover(BlockPos pos, AcidTarget cover) {
        return world.isBlockLoaded(pos) && acidTargets.get(pos) == cover && world.getBlockState(pos).equals(cover.placed)
                && !cover.placed.getBlock().hasTileEntity(cover.placed);
    }

    boolean corrode(WorldServer server, BlockPos pos, AcidTarget cover) {
        if (!validAcidCover(pos, cover) || !ForgeEventFactory.getMobGriefingEvent(server, this)
                || !server.setBlockState(pos, cover.previous, 3)) return false;
        acidTargets.remove(pos, cover);
        SpiderLairProtection.forgetPlacement(server, pos);
        return true;
    }

    private List<EntityPlayerMP> nearbyPlayers() {
        LairEntranceData lair = activeArena();
        if (lair != null) {
            return world.getEntitiesWithinAABB(EntityPlayerMP.class, lair.layout.arena.bounds(lair), p ->
                    p.isEntityAlive() && !p.isSpectator() && !p.isCreative() && lair.layout.insideArena(lair, p));
        }
        double r = CONFIG.encounterRange;
        return world.getEntitiesWithinAABB(EntityPlayerMP.class, new AxisAlignedBB(home).grow(r), p ->
                p.isEntityAlive() && !p.isSpectator() && !p.isCreative() && p.getDistanceSqToCenter(home) <= r * r);
    }

    private LairEntranceData activeArena() {
        if (!arenaBoss || !(world instanceof WorldServer)) return null;
        LairEntranceData lair = LairEntranceData.get((WorldServer) world);
        return lair.entrance != null && lair.layout.bossHome(lair).equals(home) ? lair : null;
    }

    private boolean withinEncounter(EntityPlayerMP player) {
        LairEntranceData lair = activeArena();
        return lair != null ? lair.layout.insideArena(lair, player)
                : home != null && player.getDistanceSqToCenter(home) <= CONFIG.encounterRange * CONFIG.encounterRange;
    }

    private EntityPlayerMP selectTarget(List<EntityPlayerMP> players, long now) {
        EntityLivingBase current = getAttackTarget();
        if (players.contains(current) && (players.size() == 1 || now < switchTargetAt)) return (EntityPlayerMP) current;

        // Walk the UUID ring without sorting or tying the rotation to range/visibility.
        EntityPlayerMP first = null, next = null;
        for (EntityPlayerMP player : players) {
            UUID id = player.getUniqueID();
            if (first == null || id.compareTo(first.getUniqueID()) < 0) first = player;
            if ((lastTarget == null || id.compareTo(lastTarget) > 0)
                    && (next == null || id.compareTo(next.getUniqueID()) < 0)) next = player;
        }
        EntityPlayerMP target = next == null ? first : next;
        lastTarget = target.getUniqueID();
        setAttackTarget(target);
        nextPursuitAt = now;
        pursuitSample = null;
        stalledPursuit = 0;
        switchTargetAt = now + 160 + rand.nextInt(41);
        return target;
    }

    private void seek(EntityPlayerMP target, long now) {
        if (now < nextPursuitAt) return;
        nextPursuitAt = now + 6;
        getLookHelper().setLookPositionWithEntity(target, 25, 18);
        double distance = getDistanceSq(target);
        boolean visible = canEntityBeSeen(target);
        Vec3d step = new Vec3d(target.posX - posX, 0, target.posZ - posZ).normalize();
        if (arenaBoss && squeezed() && canExpand(Vec3d.ZERO)) {
            size(false);
        } else if (squeezed() && visible && distance < 36 && now >= expandAfter
                && canExpand(Vec3d.ZERO) && canExpand(step)) {
            size(false);
        }
        if (visible && distance <= 9) {
            getNavigator().clearPath();
            pursuitSample = null;
            stalledPursuit = 0;
            return;
        }
        Vec3d current = getPositionVector();
        stalledPursuit = pursuitSample != null && current.squareDistanceTo(pursuitSample) < .035
                ? stalledPursuit + 1 : 0;
        pursuitSample = current;
        getNavigator().tryMoveToEntityLiving(target, 1.14);
        // The spider navigator also returns true when it only remembers a destination.
        if (!arenaBoss && !squeezed()
                && (stalledPursuit >= 2 || getNavigator().noPath() && (!visible || distance > 36))) {
            size(true);
            expandAfter = now + 36;
            getNavigator().tryMoveToEntityLiving(target, 1.14);
            stalledPursuit = 0;
        } else if ((arenaBoss || squeezed()) && stalledPursuit >= 2 && step.lengthSquared() != 0) {
            if (tryFlank(step)) nextPursuitAt = now + 14;
            stalledPursuit = 0;
        }
    }

    private boolean tryFlank(Vec3d toward) {
        LairEntranceData lair = activeArena();
        Vec3d across = new Vec3d(-toward.z, 0, toward.x);
        for (int side : new int[]{1, -1}) {
            for (double distance : new double[]{2, 4}) {
                Vec3d candidate = getPositionVector().add(across.scale(side * distance)).subtract(toward.scale(.8));
                if (lair != null && !lair.layout.arena.bounds(lair).contains(candidate)) continue;
                BlockPos block = new BlockPos(candidate);
                if (world.isBlockLoaded(block) && ServantAi.safeGround((WorldServer) world, block)
                        && getNavigator().tryMoveToXYZ(block.getX() + .5, block.getY(), block.getZ() + .5, 1.18)
                        && !getNavigator().noPath()) return true;
            }
        }
        return false;
    }

    private void turnToward(EntityPlayerMP target) {
        turnToward(target.posX, target.posZ);
    }

    private void turnToward(double x, double z) {
        double dx = x - posX;
        double dz = z - posZ;
        if (dx * dx + dz * dz < .001) return;
        float desired = (float) (MathHelper.atan2(dz, dx) * (180 / Math.PI)) - 90;
        rotationYaw += MathHelper.clamp(MathHelper.wrapDegrees(desired - rotationYaw), -26, 26);
        rotationYawHead = rotationYaw;
        renderYawOffset = rotationYaw;
    }

    private boolean canExpand(Vec3d offset) {
        AxisAlignedBB desired = new AxisAlignedBB(posX - WIDTH / 2, posY, posZ - WIDTH / 2,
                posX + WIDTH / 2, posY + HEIGHT, posZ + WIDTH / 2);
        return world.getCollisionBoxes(this, desired.offset(offset.x, 0, offset.z)).isEmpty();
    }

    private void size(boolean narrow) {
        if (squeezed() == narrow) return;
        resize(narrow);
        dataManager.set(CROUCH, narrow);
        getNavigator().clearPath();
    }

    private void resize(boolean narrow) {
        setSize(narrow ? 1.2F : WIDTH, narrow ? .92F : HEIGHT);
        setPosition(posX, posY, posZ);
    }

    private boolean specialAttack(EntityPlayerMP target, long now) {
        if (phase == 2 && now >= nextGrab && onGround && !squeezed()
                && getDistanceSq(target) <= CONFIG.grabRange * CONFIG.grabRange
                && QueenGrapple.available(target) && canEntityBeSeen(target)) {
            grabTarget = target;
            getNavigator().clearPath();
            turnToward(target);
            nextPursuitAt = now;
            setPose(QueenPose.GRAB_WINDUP);
            nextGrab = now + CONFIG.grabCooldownSeconds * 20L;
            playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, 1.3F, .62F);
            return true;
        }
        if (phase == 3 && now >= nextBlink && getDistanceSq(target) <= 24 * 24 && !isInvisible() && onGround) {
            getNavigator().clearPath();
            setPose(QueenPose.BLINK_WINDUP);
            nextBlink = now + CONFIG.blinkCooldownSeconds * 20L;
            playSound(SoundEvents.ENTITY_ENDERMEN_STARE, .58F, .73F);
            return true;
        }
        return false;
    }

    private void approachGrab(long now, int elapsed) {
        EntityPlayerMP victim = grabTarget;
        if (QueenGrapple.valid(this, victim) && withinEncounter(victim) && QueenGrapple.available(victim)) {
            turnToward(victim);
            boolean inReach = onGround && QueenGrapple.inReach(this, victim) && canEntityBeSeen(victim);
            if (inReach) {
                getNavigator().clearPath();
                motionX *= .45;
                motionZ *= .45;
                nextPursuitAt = now;
                if (elapsed >= poseDuration() && QueenGrapple.catchPlayer(this, victim)) {
                    motionX = motionZ = 0;
                    setPose(QueenPose.GRAB_HOLD);
                    return;
                }
            } else if (elapsed < poseDuration() && now >= nextPursuitAt) {
                getNavigator().tryMoveToEntityLiving(victim, 1.16);
                nextPursuitAt = now + 6;
            }
            if (elapsed < poseDuration()) return;
        }
        getNavigator().clearPath();
        releaseGrab();
        setPose(QueenPose.RECOVER);
    }

    private void tickGrab(QueenPose state, int elapsed) {
        EntityPlayerMP victim = grabTarget;
        if (victim == null) {
            if (elapsed >= poseDuration()) setPose(QueenPose.RECOVER);
            return;
        }
        int liftAge = state == QueenPose.GRAB_HOLD ? elapsed : QueenPose.GRAB_LIFT_TICKS;
        if (!QueenGrapple.valid(this, victim) || !withinEncounter(victim) || !QueenGrapple.pin(this, victim, liftAge)) {
            releaseGrab();
            setPose(QueenPose.RECOVER);
        } else if (state == QueenPose.GRAB_HOLD) {
            if (QueenGrapple.escaped(victim)) {
                if (elapsed >= QueenPose.GRAB_LIFT_TICKS) setPose(QueenPose.GRAB_THROW);
            } else if (elapsed >= poseDuration()) {
                setPose(QueenPose.GRAB_CRUSH);
            }
        } else if (state == QueenPose.GRAB_THROW && elapsed >= QueenPose.GRAB_RELEASE_TICK) {
            QueenGrapple.launch(this, victim);
            grabTarget = null;
        } else if (state == QueenPose.GRAB_CRUSH && elapsed >= QueenPose.GRAB_CRUSH_TICK) {
            QueenGrapple.crush(this, victim);
            grabTarget = null;
        }
    }

    private void releaseGrab() {
        QueenGrapple.release(this, grabTarget);
        grabTarget = null;
    }

    private boolean blink(WorldServer server, EntityPlayerMP target) {
        LairEntranceData lair = activeArena();
        AxisAlignedBB arena = lair == null ? null : lair.layout.arena.bounds(lair).grow(-3, 0, -3);
        double start = rand.nextDouble() * Math.PI * 2;
        for (int point = 0; point < 12; point++) {
            double angle = start + point * Math.PI / 6;
            double range = CONFIG.blinkDistance + (point % 3 - 1) * 1.35;
            int x = MathHelper.floor(target.posX + Math.cos(angle) * range);
            int z = MathHelper.floor(target.posZ + Math.sin(angle) * range);
            for (int y : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                BlockPos ground = new BlockPos(x, MathHelper.floor(target.posY) + y, z);
                Vec3d to = new Vec3d(x + .5, ground.getY(), z + .5);
                if (!server.isBlockLoaded(ground) || arena != null && !arena.contains(to)
                        || arena == null && home.distanceSq(ground) > CONFIG.encounterRange * CONFIG.encounterRange
                        || getPositionVector().squareDistanceTo(to) < 16 || !ServantAi.safeGround(server, ground)) continue;
                AxisAlignedBB body = new AxisAlignedBB(to.x - WIDTH / 2, to.y, to.z - WIDTH / 2,
                        to.x + WIDTH / 2, to.y + HEIGHT, to.z + WIDTH / 2);
                if (!server.getCollisionBoxes(this, body).isEmpty()
                        || !server.getEntitiesWithinAABB(EntityLivingBase.class, body, entity -> entity != this && entity.isEntityAlive()).isEmpty()) continue;

                blinkParticles(server);
                size(false);
                setPositionAndUpdate(to.x, to.y, to.z);
                getNavigator().clearPath();
                motionX = motionY = motionZ = 0;
                turnToward(target);
                blinkParticles(server);
                return true;
            }
        }
        return false;
    }

    private void blinkParticles(WorldServer server) {
        server.spawnParticle(EnumParticleTypes.PORTAL, posX, posY + height * .5, posZ, 48, 1.9, .7, 1.9, .27);
        playSound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, 1.15F, .64F);
    }

    private void roar() {
        playSound(LairSoundscape.QUEEN_ROAR, 3.0F, phase == 1 ? 1.04F : phase == 2 ? .98F : .93F);
    }

    private void chooseAttack(EntityPlayerMP target) {
        double distance = getDistanceSq(target);
        boolean visible = canEntityBeSeen(target);
        int pattern = attacks % (phase == 1 ? 4 : 7);
        if (pattern == 0 && distance <= 256 && visible) {
            setPose(QueenPose.WEB_SHOT);
        } else if (phase >= 2 && pattern == 6 && visible && distance <= 256 && hasHelperSlot()) {
            setPose(QueenPose.BROOD);
        } else if (phase >= 2 && pattern == 5 && distance <= 225 && visible) {
            setPose(QueenPose.VENOM);
        } else if (visible && (phase >= 2 && pattern == 3 || target.posY - posY > 2.5)
                && distance <= CONFIG.grappleRange * CONFIG.grappleRange) {
            setPose(QueenPose.HARPOON);
            thread = QueenMarker.thread(this, target);
            if (!world.spawnEntity(thread)) thread = null;
        } else if (visible && phase >= 2 && pattern == 4 && distance < 144) {
            landing = target.getPositionVector();
            setPose(QueenPose.WEB);
        } else if (visible && pattern == 1 && distance <= 30.25) {
            setPose(tossNext ? QueenPose.TOSS : QueenPose.SWEEP);
            tossNext = !tossNext;
            playSound(SoundEvents.BLOCK_STONE_HIT, .86F, pose() == QueenPose.TOSS ? 1.19F : .62F);
        } else if (visible && (pattern == 2 || distance > 25) && distance <= 225 && onGround && !squeezed()) {
            doubleLeap = phase == 3;
            aimLeap(target);
        } else if (distance <= 25 && visible) {
            setPose(QueenPose.BITE);
        } else if (visible && distance <= 256) {
            setPose(QueenPose.WEB_SHOT);
        } else {
            return;
        }
        attacks++;
        playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, .9F, pose() == QueenPose.BITE ? .87F : .54F);
    }

    private void aimLeap(EntityPlayerMP target) {
        landing = new Vec3d(target.posX, target.getEntityBoundingBox().minY, target.posZ);
        getNavigator().clearPath();
        motionX = motionZ = 0;
        turnToward(landing.x, landing.z);
        setPose(QueenPose.AIM_LEAP);
    }

    private void telegraphLeap(WorldServer world, @Nullable EntityPlayerMP target, int elapsed) {
        if (target != null && elapsed <= QueenPose.LEAP_LOCK_TICK) {
            landing = new Vec3d(target.posX, target.getEntityBoundingBox().minY, target.posZ);
        }
        turnToward(landing.x, landing.z);
        if (elapsed == QueenPose.LEAP_LOCK_TICK) {
            playSound(SoundEvents.BLOCK_GRAVEL_STEP, 1.25F, .59F);
            playSound(SoundEvents.BLOCK_STONE_HIT, .92F, .72F);
            Vec3d forward = new Vec3d(landing.x - posX, 0, landing.z - posZ).normalize();
            Vec3d right = new Vec3d(-forward.z, 0, forward.x);
            for (int side : new int[]{-1, 1}) {
                Vec3d foot = getPositionVector().add(forward.scale(width * .44)).add(right.scale(side * width * .37));
                world.spawnParticle(EnumParticleTypes.CLOUD, foot.x, foot.y + .15, foot.z, 8, .32, .10, .32, .035);
            }
        }
        if (elapsed >= QueenPose.LEAP_LOCK_TICK && (elapsed - QueenPose.LEAP_LOCK_TICK) % 3 == 0) {
            for (int i = 0; i < 16; i++) {
                double angle = 2 * Math.PI * i / 16;
                double x = landing.x + Math.cos(angle) * LEAP_RADIUS;
                double z = landing.z + Math.sin(angle) * LEAP_RADIUS;
                world.spawnParticle(EnumParticleTypes.REDSTONE, x, landing.y + .13, z, 0, 1, .43, .07, 1);
            }
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, landing.x, landing.y + .09, landing.z, 3, .19, .04, .19, .012);
        }
    }

    private void launchLeap() {
        Vec3d course = new Vec3d(landing.x - posX, 0, landing.z - posZ);
        leapHeading = course.normalize();
        leapSpeed = Math.min(1.62, course.lengthVector() / 9);
        setLeapMotion(Math.min(leapSpeed, course.lengthVector()));
        motionY = .51;
        onGround = false;
        velocityChanged = true;
        setPose(QueenPose.LEAP);
    }

    private void advanceLeap(WorldServer server, int elapsed) {
        if (elapsed > 2 && onGround) {
            land(server);
            return;
        }
        if (elapsed >= poseDuration() + 20) {
            doubleLeap = false;
            setLeapMotion(0);
            setPose(QueenPose.RECOVER);
            return;
        }
        if (collidedHorizontally) leapSpeed = 0;
        // Hold the original heading. Stop advancing at the mark even if still in the air.
        double remaining = (landing.x - posX) * leapHeading.x + (landing.z - posZ) * leapHeading.z;
        setLeapMotion(MathHelper.clamp(remaining, 0, leapSpeed));
    }

    private void setLeapMotion(double speed) {
        motionX = leapHeading.x * speed;
        motionZ = leapHeading.z * speed;
    }

    private void release(QueenPose state, WorldServer world, @Nullable EntityPlayerMP target) {
        switch (state) {
            case BLINK_WINDUP:
                if (target != null && blink(world, target)) {
                    setPose(QueenPose.BLINK_ARRIVAL);
                    return;
                }
                break;
            case BITE:
                if (getDistanceSq(target) <= 25 && canEntityBeSeen(target)) {
                    boolean guarded = blocking(target);
                    if (target.attackEntityFrom(DamageSource.causeMobDamage(this), (float) CONFIG.biteDamage)) {
                        target.addPotionEffect(new PotionEffect(MobEffects.POISON, 20 * CONFIG.poisonSeconds));
                        world.spawnParticle(EnumParticleTypes.SPELL_MOB, target.posX, target.posY + .8, target.posZ,
                                0, .26, .74, .09, 1);
                    } else if (guarded) {
                        recoilFromShield(world, target);
                        return;
                    }
                }
                setPose(QueenPose.BITE_STRIKE);
                return;
            case SWEEP:
                armStrike(world, target, false);
                setPose(QueenPose.SWEEP_STRIKE);
                return;
            case TOSS:
                armStrike(world, target, true);
                setPose(QueenPose.TOSS_STRIKE);
                return;
            case AIM_LEAP:
                launchLeap();
                return;
            case HARPOON:
                if (thread != null && !thread.isDead) {
                    EntityPlayerMP victim = thread.target();
                    if (victim != null && victim.isEntityAlive() && !blocking(victim) && canEntityBeSeen(victim)) {
                        Vec3d pull = getPositionVector().subtract(victim.getPositionVector()).normalize();
                        victim.motionX = pull.x * 1.1;
                        victim.motionZ = pull.z * 1.1;
                        victim.motionY = Math.max(.1, pull.y * .75);
                        victim.velocityChanged = true;
                    }
                }
                cancelThread();
                break;
            case WEB:
                pools.add(new WebPool(landing, world.getTotalWorldTime() + 20L * CONFIG.poolSeconds));
                circle(world, landing, CONFIG.poolRadius, EnumParticleTypes.SPELL_WITCH);
                break;
            case WEB_SHOT:
                if (canEntityBeSeen(target) && getDistanceSq(target) <= 256) {
                    world.spawnEntity(new QueenWebShot(world, this, target));
                    playSound(SoundEvents.ENTITY_LLAMA_SPIT, .9F, 1.1F);
                }
                setPose(QueenPose.SPIT_RECOIL);
                return;
            case ACID_CHARGE:
                spitAcid(world);
                setPose(QueenPose.ACID_RELEASE);
                return;
            case ACID_RELEASE:
                idle();
                return;
            case VENOM:
                if (canEntityBeSeen(target) && getDistanceSq(target) <= 225) {
                    target.addPotionEffect(new PotionEffect(MobEffects.POISON, 20 * CONFIG.poisonSeconds));
                    Vec3d to = target.getPositionVector().addVector(0, .7, 0);
                    Vec3d from = getPositionVector().addVector(0, height * .5, 0);
                    Vec3d path = to.subtract(from);
                    for (int i = 0; i <= 18; i++) {
                        Vec3d point = from.add(path.scale(i / 18D));
                        world.spawnParticle(EnumParticleTypes.SLIME, point.x, point.y, point.z, 1, .09, .09, .09, .025);
                    }
                }
                setPose(QueenPose.SPIT_RECOIL);
                return;
            case LAND:
                finishLanding(target);
                return;
            case SHIELD_RECOIL:
                if (target != null) {
                    stepAroundShield(target);
                    return;
                }
                break;
            case SHIELD_STEP:
                setPose(QueenPose.IDLE);
                readyAt = world.getTotalWorldTime() + 3;
                return;
            case SCREAM:
                if (phase == 3) {
                    beginHealingCocoon(world, world.getTotalWorldTime());
                    return;
                }
                break;
            case BROOD:
                callBrood(world);
                break;
            case EXPOSED:
                getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
                break;
            case RECOVER:
                idle();
                return;
            default: break;
        }
        setPose(QueenPose.RECOVER);
    }

    private boolean blocking(EntityPlayerMP target) {
        Vec3d direction = new Vec3d(posX - target.posX, 0, posZ - target.posZ).normalize();
        Vec3d look = target.getLook(1);
        return target.isActiveItemStackBlocking() && direction.dotProduct(new Vec3d(look.x, 0, look.z).normalize()) > 0;
    }

    private void recoilFromShield(WorldServer server, EntityPlayerMP target) {
        Vec3d away = new Vec3d(posX - target.posX, 0, posZ - target.posZ).normalize();
        getNavigator().clearPath();
        if (world.getCollisionBoxes(this, getEntityBoundingBox().offset(away.x * .9, .12, away.z * .9)).isEmpty()) {
            motionX = away.x * .56;
            motionZ = away.z * .56;
            motionY = Math.max(motionY, .24);
            velocityChanged = true;
        }
        server.spawnParticle(EnumParticleTypes.CRIT, target.posX, target.posY + 1.05, target.posZ, 12, .35, .28, .35, .12);
        if (isInvisible()) hiddenFootstep(server);
        setPose(QueenPose.SHIELD_RECOIL);
    }

    private void stepAroundShield(EntityPlayerMP target) {
        Vec3d toward = new Vec3d(target.posX - posX, 0, target.posZ - posZ).normalize();
        Vec3d sideways = new Vec3d(-toward.z, 0, toward.x).scale(rand.nextBoolean() ? 1 : -1);
        for (int i = 0; i < 2; i++) {
            Vec3d step = sideways.add(toward.scale(.28)).normalize();
            if (world.getCollisionBoxes(this, getEntityBoundingBox().offset(step.x * 1.2, .1, step.z * 1.2)).isEmpty()) {
                motionX = step.x * .46;
                motionZ = step.z * .46;
                motionY = Math.max(motionY, .14);
                velocityChanged = true;
                Vec3d scrape = getPositionVector().add(step.scale(width * .50));
                WorldServer server = (WorldServer) world;
                server.playSound(null, scrape.x, scrape.y, scrape.z, SoundEvents.BLOCK_GRAVEL_STEP,
                        SoundCategory.HOSTILE, .95F, .61F);
                server.spawnParticle(EnumParticleTypes.CLOUD, scrape.x, scrape.y + .12, scrape.z, 11, .29, .09, .29, .04);
                setPose(QueenPose.SHIELD_STEP);
                return;
            }
            sideways = sideways.scale(-1);
        }
        setPose(QueenPose.RECOVER);
    }

    private void hiddenFootstep(WorldServer server) {
        server.spawnParticle(EnumParticleTypes.CLOUD, posX, posY + .15, posZ, 8, width * .33, .12, width * .33, .023);
        playSound(SoundEvents.BLOCK_STONE_STEP, 1.05F, .57F + rand.nextFloat() * .12F);
    }

    private void veilGlints(WorldServer server) {
        Vec3d look = getLookVec();
        Vec3d forward = new Vec3d(look.x, 0, look.z).normalize();
        Vec3d side = new Vec3d(-forward.z, 0, forward.x);
        Vec3d face = getPositionVector().add(forward.scale(width * .32)).addVector(0, height * .51, 0);
        for (int direction : new int[]{-1, 1}) {
            Vec3d eye = face.add(side.scale(width * .066 * direction));
            server.spawnParticle(EnumParticleTypes.REDSTONE, eye.x, eye.y, eye.z, 0, 1, .04, .08, 1);
        }
    }

    private void phaseBurst(WorldServer server) {
        Vec3d center = getPositionVector();
        for (int i = 0; i < 18; i++) {
            double angle = i * Math.PI / 9;
            double radius = 2.9 + i % 3;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            server.spawnParticle(EnumParticleTypes.REDSTONE, x, center.y + .13 + i % 3 * .38, z, 0,
                    1, phase == 3 ? .07 : .31, .11, 1);
        }
        server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, center.x, center.y + .9, center.z,
                21, 2.1, .45, 2.1, .018);
        int floor = Block.getStateId(server.getBlockState(getPosition().down()));
        server.spawnParticle(EnumParticleTypes.BLOCK_DUST, posX, posY + .12, posZ,
                19, 2.25, .12, 2.25, .07, floor);
    }

    private void land(WorldServer world) {
        setLeapMotion(0);
        circle(world, getPositionVector(), LEAP_RADIUS, EnumParticleTypes.CLOUD);
        int dust = Block.getStateId(world.getBlockState(getPosition().down()));
        world.spawnParticle(EnumParticleTypes.BLOCK_DUST, posX, posY + .18, posZ, 28, 1.3, .25, 1.3, .09, dust);
        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX, posY + .24, posZ, 18, 1.65, .14, 1.65, .05);
        world.setEntityState(this, (byte) 63);
        playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, .85F, .66F);
        playSound(SoundEvents.BLOCK_ANVIL_LAND, .50F, .50F);
        leapHit = hitArea(LEAP_RADIUS, (float) CONFIG.leapDamage, 1.65, .58);
        setPose(QueenPose.LAND);
    }

    private void finishLanding(@Nullable EntityPlayerMP target) {
        boolean followUp = doubleLeap && leapHit && target != null && target.isEntityAlive() && canEntityBeSeen(target);
        doubleLeap = false;
        if (!leapHit) {
            getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(0);
            playSound(SoundEvents.ENTITY_SPIDER_HURT, .85F, .56F);
            setPose(QueenPose.EXPOSED);
        } else if (followUp) {
            aimLeap(target);
        } else {
            setPose(QueenPose.RECOVER);
        }
    }

    private void armStrike(WorldServer server, EntityPlayerMP target, boolean toss) {
        boolean hit = hitArea(5.5, (float) CONFIG.sweepDamage, toss ? .10 : 2.05, toss ? .60 : .27);
        Vec3d forward = Vec3d.fromPitchYaw(0, renderYawOffset);
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        if (toss) {
            Vec3d impact = getPositionVector().add(forward.scale(Math.min(4.8, getDistance(target))));
            playSound(SoundEvents.BLOCK_ANVIL_LAND, hit ? .72F : .36F, 1.34F);
            for (int step = 0; step < 5; step++) {
                server.spawnParticle(EnumParticleTypes.CLOUD, impact.x, impact.y + .20 + step * .41, impact.z,
                        5, .26, .16, .26, .025);
            }
        } else {
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.15F, .58F);
            for (int step = -3; step <= 3; step++) {
                Vec3d point = getPositionVector().add(forward.scale(4 - Math.abs(step) * .36)).add(right.scale(step * .86));
                server.spawnParticle(EnumParticleTypes.CLOUD, point.x, point.y + .4, point.z, 5, .32, .13, .32, .045);
            }
        }
    }

    private boolean hitArea(double range, float damage, double horizontal, double rise) {
        boolean hit = false;
        for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(range),
                e -> combatant(e) && getDistanceSq(e) <= range * range && canEntityBeSeen(e))) {
            if (victim.attackEntityFrom(DamageSource.causeMobDamage(this), damage)) {
                hit = true;
                knockBackFromQueen(victim, horizontal, rise);
            }
        }
        return hit;
    }

    private boolean combatant(EntityLivingBase entity) {
        if (!entity.isEntityAlive()) return false;
        if (!(entity instanceof EntityPlayerMP)) return party.contains(Servants.ownerOf(entity));
        EntityPlayerMP player = (EntityPlayerMP) entity;
        return !player.isSpectator() && !player.isCreative() && withinEncounter(player);
    }

    private void pushWave(WorldServer world, double radius) {
        circle(world, getPositionVector(), radius, EnumParticleTypes.SPELL_WITCH);
        for (EntityPlayerMP player : nearbyPlayers()) {
            if (player.getDistanceSq(this) > radius * radius) continue;
            knockBackFromQueen(player, 1.85, .58);
        }
    }

    private void knockBackFromQueen(EntityLivingBase victim, double strength, double rise) {
        Vec3d away = new Vec3d(victim.posX - posX, 0, victim.posZ - posZ).normalize();
        victim.motionX = away.x * strength;
        victim.motionZ = away.z * strength;
        victim.motionY = Math.max(rise, victim.motionY);
        victim.velocityChanged = true;
    }

    private void tickPools(WorldServer world, List<EntityPlayerMP> players, long now) {
        if (now % 10 != 0) return;
        Iterator<WebPool> iterator = pools.iterator();
        while (iterator.hasNext()) {
            WebPool pool = iterator.next();
            if (now >= pool.until) { iterator.remove(); continue; }
            circle(world, pool.center, CONFIG.poolRadius, EnumParticleTypes.CLOUD);
            for (EntityPlayerMP player : players) {
                if (player.getPositionVector().squareDistanceTo(pool.center) < CONFIG.poolRadius * CONFIG.poolRadius) {
                    player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 22, 1, false, true));
                }
            }
        }
        if (isInWater()) {
            circle(world, getPositionVector(), 4.5, EnumParticleTypes.SLIME);
            for (EntityPlayerMP player : players) {
                if (player.isInWater() && player.getDistanceSq(this) <= 36) {
                    player.addPotionEffect(new PotionEffect(MobEffects.POISON, 32));
                }
            }
        }
    }

    void circle(WorldServer world, Vec3d center, double radius, EnumParticleTypes particle) {
        for (int i = 0; i < 19; i++) {
            double angle = i * Math.PI * 2 / 19;
            world.spawnParticle(particle, center.x + radius * Math.cos(angle), center.y + .12,
                    center.z + radius * Math.sin(angle), 1, .04, .03, .04, .005);
        }
    }

    private void callBrood(WorldServer world) {
        int cocoons = 0;
        LairEntranceData lair = activeArena();
        for (double radius : new double[]{5.5, 7.5}) {
            for (int i = 0; i < 8 && cocoons < 5; i++) {
                double angle = i * Math.PI / 4;
                BlockPos spot = new BlockPos(posX + Math.cos(angle) * radius, posY, posZ + Math.sin(angle) * radius);
                if (lair != null && !lair.layout.arena.bounds(lair).contains(new Vec3d(spot).addVector(.5, .5, .5))) continue;
                if (!world.isBlockLoaded(spot.up()) || !ServantAi.safeGround(world, spot)
                        || !world.isAirBlock(spot) || !world.isAirBlock(spot.up())
                        || !world.getEntitiesWithinAABB(QueenMarker.class, new AxisAlignedBB(spot).grow(.65),
                                marker -> !marker.isHealing() && !marker.isThread()).isEmpty()) continue;
                QueenMarker egg = QueenMarker.cocoon(this, spot, CONFIG.cocoonSeconds * 20 + 6 * cocoons);
                if (!LairDecor.overlapsHeap(world, egg.getEntityBoundingBox())
                        && world.getEntitiesWithinAABB(QueenMarker.class, egg.getEntityBoundingBox().grow(.25)).isEmpty()
                        && world.spawnEntity(egg)) cocoons++;
            }
            if (cocoons == 5) return;
        }
    }

    @Nullable
    BlockPos nearbyGround(int start) {
        return nearbyGround(start, 3.25);
    }

    @Nullable
    private BlockPos nearbyGround(int start, double radius) {
        WorldServer server = (WorldServer) world;
        for (int i = start; i < start + 8; i++) {
            double a = i * Math.PI / 4;
            BlockPos pos = new BlockPos(posX + Math.cos(a) * radius, posY, posZ + Math.sin(a) * radius);
            if (server.isBlockLoaded(pos.up()) && ServantAi.safeGround(server, pos) && server.isAirBlock(pos)) return pos;
        }
        return null;
    }

    boolean hasHelperSlot() {
        return brood.size() < (isSummonedQueen() ? 3 : CONFIG.broodLimit);
    }

    boolean spawnHelper(BlockPos pos) {
        return spawnHelper(pos, 0);
    }

    boolean spawnHelper(BlockPos pos, double height) {
        if ((!isSummonedQueen() && !fighting()) || !hasHelperSlot() || !world.isAirBlock(pos)) return false;
        net.minecraft.entity.monster.EntityCaveSpider spider = new net.minecraft.entity.monster.EntityCaveSpider(world);
        spider.setPosition(pos.getX() + .5, pos.getY() + height, pos.getZ() + .5);
        if (!world.getCollisionBoxes(spider, spider.getEntityBoundingBox()).isEmpty()
                || !world.checkNoEntityCollision(spider.getEntityBoundingBox(), spider)) return false;
        long expires = world.getTotalWorldTime() + 20L * CONFIG.broodSeconds;
        SpiderQueenEvents.markHelper(spider, getUniqueID(), expires);
        if (isSummonedQueen()) {
            spider.getEntityData().setUniqueId(BestiaryKills.SERVANT_OWNER_TAG, Servants.ownerOf(this));
            for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.targetTasks.taskEntries)) {
                spider.targetTasks.removeTask(task.action);
            }
        }
        spider.setAttackTarget(getAttackTarget());
        if (!world.spawnEntity(spider)) return false;
        brood.put(spider.getUniqueID(), expires);
        return true;
    }

    void removeHelper(UUID id) { brood.remove(id); }

    boolean fighting() { return isEntityAlive() && !party.isEmpty(); }

    LairSoundscape.Scene soundScene(EntityPlayerMP player) {
        if (!fighting() || !party.contains(player.getUniqueID())) return LairSoundscape.Scene.ARENA;
        if (isInvisible()) return LairSoundscape.Scene.VEIL;
        return phase >= 2 ? LairSoundscape.Scene.PERCUSSION : LairSoundscape.Scene.MATRIARCH;
    }

    private void cancelThread() {
        if (thread != null) thread.setDead();
        thread = null;
    }

    void setPose(QueenPose pose) {
        started = world.getTotalWorldTime();
        if (pose == QueenPose.IDLE) {
            nextPursuitAt = started;
            pursuitSample = null;
            stalledPursuit = 0;
        }
        dataManager.set(POSE_START, (int) started);
        dataManager.set(POSE_DURATION, isSummonedQueen() ? pose.warningTicks : pose.bossTicks());
        dataManager.set(POSE, (byte) pose.ordinal());
    }

    private void idle() {
        setPose(QueenPose.IDLE);
        readyAt = world.getTotalWorldTime() + (int) Math.ceil((phase == 3 ? 20 : 28) / QueenPose.combatPace());
    }

    private void resetFight() {
        releaseGrab();
        party.clear();
        lastTarget = null;
        removePotionEffect(MobEffects.INVISIBILITY);
        setInvisible(false);
        acidTargets.clear();
        acidAim = null;
        acidBlock = null;
        acidCover = null;
        if (acidShot != null) acidShot.setDead();
        acidShot = null;
        nextAcid = nextDodge = nextGrab = nextBlink = 0;
        expandAfter = 0;
        if (healingCocoon != null) healingCocoon.setDead();
        healingCocoon = null;
        phase = 1;
        attacks = 0;
        tossNext = true;
        doubleLeap = leapHit = false;
        cancelThread();
        pools.clear();
        getNavigator().clearPath();
        setAttackTarget(null);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(CONFIG.bossHealth());
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
        setHealth(getMaxHealth());
        if (world.isBlockLoaded(home)) setPositionAndUpdate(home.getX() + .5, home.getY(), home.getZ() + .5);
        size(false);
        idle();
    }

    float phaseThreshold() { return isSummonedQueen() ? 0 : getMaxHealth() * (phase == 1 ? .50F : phase == 2 ? .40F : 0); }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!isSummonedQueen() && !world.isRemote && source != DamageSource.OUT_OF_WORLD) {
            if (pose() == QueenPose.COCOON) {
                return healingCocoon != null && healingCocoon.attackEntityFrom(source, amount);
            }
            if (pose() == QueenPose.SCREAM && (phase == 3 || phase == 2 && poseAge(0) < 21)) return false;
            Entity attacker = source.getTrueSource();
            if (attacker instanceof EntityPlayerMP && source.getImmediateSource() == attacker
                    && tryDodge(attacker)) return false;
            if (source.isProjectile() && attacker != null && getDistanceSq(attacker) > CONFIG.fullArrowRange * CONFIG.fullArrowRange) {
                amount *= .5F;
            }
            if (!fighting() && home != null && nearbyPlayers().isEmpty()) return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    private boolean tryDodge(Entity attacker) {
        long now = world.getTotalWorldTime();
        if (phase != 3 || getHealth() > getMaxHealth() * .20F || now < nextDodge || !onGround
                || (pose() != QueenPose.IDLE && pose() != QueenPose.RECOVER) || getDistanceSq(attacker) > 36
                || rand.nextFloat() >= .32F) return false;
        Vec3d escape = new Vec3d(posX - attacker.posX, 0, posZ - attacker.posZ).normalize();
        if (escape.lengthSquared() == 0 || !world.getCollisionBoxes(this,
                getEntityBoundingBox().offset(escape.x * 2, .25, escape.z * 2)).isEmpty()) return false;
        motionX = escape.x * 1.05;
        motionZ = escape.z * 1.05;
        motionY = .38;
        velocityChanged = true;
        nextDodge = now + 80;
        getNavigator().clearPath();
        setPose(QueenPose.DODGE);
        return true;
    }

    @Override
    public void onDeath(DamageSource source) {
        boolean alreadyDead = dead;
        super.onDeath(source);
        if (!isSummonedQueen() && !world.isRemote && !alreadyDead && dead) {
            cancelThread();
            releaseGrab();
            WorldServer server = (WorldServer) world;
            boolean rematch = arenaBoss && SpiderQueenEvents.defeated(server, getUniqueID());
            if (party.isEmpty() && source.getTrueSource() instanceof EntityPlayerMP) {
                party.add(source.getTrueSource().getUniqueID());
            }
            for (UUID id : party) {
                EntityPlayerMP player = server.getMinecraftServer().getPlayerList().getPlayerByUUID(id);
                if (player != null && player.world == server) {
                    BestiaryKills.recordQueenVictory(player);
                    SpiderQueenLoot.rewardEssence(player);
                    if (world.getGameRules().getBoolean("doMobLoot")) {
                        player.addExperienceLevel(CONFIG.victoryLevels);
                        SpiderQueenLoot.rewardLoot(player, rand);
                    }
                    if (rematch) SpiderQueenEvents.explainRematch(player);
                }
            }
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        if (home != null) nbt.setLong("QueenHome", home.toLong());
        nbt.setBoolean("ArenaBoss", arenaBoss);
        nbt.setBoolean("SummonedQueen", isSummonedQueen());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        home = nbt.hasKey("QueenHome") ? BlockPos.fromLong(nbt.getLong("QueenHome")) : null;
        arenaBoss = nbt.getBoolean("ArenaBoss");
        dataManager.set(SUMMONED, nbt.getBoolean("SummonedQueen"));
        if (isSummonedQueen()) {
            float health = getHealth();
            prepareServant();
            setHealth(health);
            return;
        }
        if (isEntityAlive()) {
            getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(CONFIG.bossHealth());
            setHealth(getMaxHealth());
        }
    }

    static final class AcidTarget {
        final IBlockState placed;
        final IBlockState previous;

        AcidTarget(IBlockState placed, IBlockState previous) {
            this.placed = placed;
            this.previous = previous;
        }
    }

    private static final class WebPool {
        final Vec3d center;
        final long until;
        WebPool(Vec3d center, long until) { this.center = center; this.until = until; }
    }
}
