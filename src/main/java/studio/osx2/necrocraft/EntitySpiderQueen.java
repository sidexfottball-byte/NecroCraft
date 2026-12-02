package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.EntityPlayer;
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
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
    private static final DataParameter<Integer> VARIANT = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> DECOY = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> AMBUSH_HIDDEN = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> BLACKOUT_HIDDEN = EntityDataManager.createKey(EntitySpiderQueen.class, DataSerializers.BOOLEAN);
    private static final QueenPose[] POSES = QueenPose.values();
    private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.necrocraft.spider_queen.name"),
            BossInfo.Color.PURPLE, BossInfo.Overlay.PROGRESS);
    private final Set<UUID> party = new HashSet<>();
    private final Map<UUID, Long> brood = new HashMap<>();
    private final List<WebPool> pools = new ArrayList<>();
    private final Map<BlockPos, AcidTarget> acidTargets = new LinkedHashMap<>();
    private BlockPos home;
    private boolean arenaBoss;
    private final SpiderQueenTaming taming = new SpiderQueenTaming();
    private long nextTamingWindow, tameCounterUntil;
    private EntityPlayerMP tameCounterTarget;
    private boolean dungeonBoss;
    private long decoyUntil;
    @Nullable private QueenVariantCombat decoyOwner;
    @Nullable private QueenVariantCombat variantCombat;
    @Nullable private PlagueWallFight wallFight;
    private boolean shadowLeap;
    private boolean qaScreamCocoon;
    private boolean qaBoss, qaAutomatic;
    @Nullable private Vec3d qaHome;
    @Nullable private List<Entity> qaArtifacts;
    private int phase = 1;
    /** Set when a wounded boss was loaded from disk, so the next encounter continues from its health. */
    private boolean resumeWounds;
    private int barPhase;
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
    private UUID lastGrabVictim;
    private long nextHeal;
    private int lastImpact = Integer.MIN_VALUE;
    private boolean doubleLeap;
    private boolean leapHit;
    private boolean ruinNext = true;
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
        dataManager.register(VARIANT, QueenVariant.CRIMSON.ordinal());
        dataManager.register(DECOY, false);
        dataManager.register(AMBUSH_HIDDEN, false);
        dataManager.register(BLACKOUT_HIDDEN, false);
    }

    public QueenVariant variant() { return QueenVariant.fromOrdinal(dataManager.get(VARIANT)); }

    @Override
    public String getName() {
        return hasCustomName() ? getCustomNameTag() : I18n.translateToLocal(variant().nameKey());
    }

    public void setVariant(QueenVariant variant) {
        dataManager.set(VARIANT, variant.ordinal());
        updateBarTitle();
        switch (variant) {
            case PLAGUE: bar.setColor(BossInfo.Color.GREEN); break;
            case ABYSS: bar.setColor(BossInfo.Color.WHITE); break;
            default: bar.setColor(BossInfo.Color.PURPLE); break;
        }
    }

    public void setDungeonHome(BlockPos home, QueenVariant variant) {
        setArenaHome(home);
        dungeonBoss = true;
        setVariant(variant);
        if (variant == QueenVariant.ABYSS) setPose(QueenPose.STONE_DORMANT, 0);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(baseBossHealth());
        setHealth(getMaxHealth());
    }

    private int baseBossHealth() { return dungeonBoss ? CONFIG.health : CONFIG.bossHealth(); }

    public boolean isDecoy() { return dataManager.get(DECOY); }
    public boolean ambushHidden() { return dataManager.get(AMBUSH_HIDDEN); }
    void hideForAmbush(boolean hidden) { dataManager.set(AMBUSH_HIDDEN,hidden); }
    public boolean blackoutHidden() { return dataManager.get(BLACKOUT_HIDDEN); }
    void requestBlackoutQuake() { if (stoneCombat != null) stoneCombat.requestQuake(); }
    boolean blackoutSlamVisible() {
        return stoneCombat != null && (stoneCombat.quakePending() && pose() == QueenPose.IDLE || pose() == QueenPose.STONE_QUAKE
                && poseAge(0) < QueenPose.STONE_QUAKE_HIT + 2);
    }
    void setBlackoutHidden(boolean hidden) { dataManager.set(BLACKOUT_HIDDEN, hidden); }
    @Override public boolean isInvisible() { return blackoutHidden() || ambushHidden() || super.isInvisible(); }

    void prepareDecoy(QueenVariantCombat owner, Vec3d position, float yaw, long until) {
        setVariant(QueenVariant.VOID);
        dataManager.set(DECOY, true);
        setNoAI(true);
        setNoGravity(true);
        decoyOwner = owner;
        setPosition(position.x, position.y, position.z);
        prevRotationYaw = prevRotationYawHead = prevRenderYawOffset = rotationYaw = rotationYawHead = renderYawOffset = yaw;
        decoyUntil = until;
        setPose(QueenPose.IDLE);
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound nbt) {
        return !isDecoy() && super.writeToNBTOptional(nbt);
    }

    @Override public boolean canBePushed() { return pose()!=QueenPose.STONE_DORMANT && !isDecoy() && !ambushHidden() && super.canBePushed(); }
    @Override public boolean canBeCollidedWith() { return pose()!=QueenPose.STONE_DORMANT && !ambushHidden() && super.canBeCollidedWith(); }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox() {
        return pose()==QueenPose.STONE_DORMANT || ambushHidden() ? null : super.getCollisionBoundingBox();
    }
    @Nullable @Override public AxisAlignedBB getCollisionBox(Entity other) {
        return pose()==QueenPose.STONE_DORMANT || ambushHidden() ? null : super.getCollisionBox(other);
    }
    @Override protected void collideWithNearbyEntities() {
        if (pose() != QueenPose.STONE_DORMANT) super.collideWithNearbyEntities();
    }
    @Override public void applyEntityCollision(Entity other) {
        if (pose()!=QueenPose.STONE_DORMANT && !ambushHidden() && !isDecoy()) super.applyEntityCollision(other);
    }
    @Override public void travel(float strafe, float vertical, float forward) {
        if (!isDecoy() && !ambushHidden()) super.travel(strafe,vertical,forward);
    }

    void setArenaHome(BlockPos home) {
        this.home = home;
        arenaBoss = true;
        setPosition(home.getX() + .5, home.getY(), home.getZ() + .5);
    }

    /** Keeps a sleeping Gray Queen exactly on her floor stone so players can walk onto her back. */
    void settleDormant() {
        if (home == null || !arenaBoss) return;
        double x = home.getX() + .5, z = home.getZ() + .5;
        if (Math.abs(posX - x) > .05 || Math.abs(posY - home.getY()) > .05 || Math.abs(posZ - z) > .05) {
            setPositionAndUpdate(x, home.getY(), z);
        }
        motionX = motionY = motionZ = 0;
    }

    void prepareQa() {
        qaBoss = true;
        qaAutomatic = false;
        arenaBoss = false;
        dungeonBoss = false;
        home = getPosition();
        qaHome = getPositionVector();
        enablePersistence();
    }

    boolean isQaBoss() { return qaBoss; }

    void qaAutomatic(boolean value) {
        if (!qaBoss || qaAutomatic == value) return;
        qaAutomatic = value;
        if (!value && pose() == QueenPose.IDLE) {
            getNavigator().clearPath();
            motionX = motionZ = 0;
        }
    }

    void qaReset() {
        if (!qaBoss || !isEntityAlive()) return;
        if (home == null) home = getPosition();
        resetFight();
    }

    void qaRemove() {
        if (qaBoss) setDead();
    }

    String qaStatus() {
        EntityLivingBase target = getAttackTarget();
        return String.format(Locale.ROOT, "mode=%s phase=%d pose=%s health=%.1f/%.1f target=%s brood=%d pools=%d",
                qaAutomatic ? "auto" : "manual", phase, pose().name().toLowerCase(Locale.ROOT), getHealth(),
                getMaxHealth(), target == null ? "none" : target.getName(), brood.size(), pools.size());
    }

    void qaPhase(int requested) throws CommandException {
        if (requested < 1 || requested > 3) throw new CommandException("Queen phase must be 1, 2, or 3.");
        requireQaIdle();
        phase = requested;
        setHealth(getMaxHealth() * (phase == 1 ? 1F : thresholdRatio(phase - 1)));
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
    }

    void qaAttack(String action, EntityPlayerMP target) throws CommandException {
        requireQaIdle();
        String attackId = action.toLowerCase(Locale.ROOT);
        if (attackId.equals("special") || QueenVariantCombat.isQaAttack(attackId)) {
            qaVariantAttack(attackId, target);
            return;
        }
        QueenPose requested;
        double range;
        switch (attackId) {
            case "scream": requested = QueenPose.SCREAM; range = CONFIG.encounterRange; break;
            case "bite": requested = QueenPose.BITE; range = 5; break;
            case "sweep": requested = QueenPose.SWEEP; range = 5.5; break;
            case "toss": requested = QueenPose.TOSS; range = 5.5; break;
            case "claw_strike": requested = QueenPose.CLAW_WINDUP; range = 5.25; break;
            case "ruin_slam": requested = QueenPose.RUIN_WINDUP; range = 6.2; break;
            case "leap": requested = QueenPose.AIM_LEAP; range = 15; break;
            case "web": requested = QueenPose.WEB; range = 12; break;
            case "web_shot": requested = QueenPose.WEB_SHOT; range = 16; break;
            case "venom": requested = QueenPose.VENOM; range = 15; break;
            case "harpoon": requested = QueenPose.HARPOON; range = CONFIG.grappleRange; break;
            case "brood": requested = QueenPose.BROOD; range = 16; break;
            case "grab": requested = QueenPose.GRAB_WINDUP; range = CONFIG.grabRange; break;
            case "blink": requested = QueenPose.BLINK_WINDUP; range = 24; break;
            case "cocoon": requested = QueenPose.COCOON; range = CONFIG.encounterRange; break;
            default: throw new CommandException("Unknown Queen QA attack: " + action);
        }
        if (!QueenGrapple.valid(this, target)) {
            throw new CommandException("Choose a living Survival or Adventure player in this world.");
        }
        if (insideRealLair(getEntityBoundingBox()) || insideRealLair(target.getEntityBoundingBox())) {
            throw new CommandException("Queen QA attacks cannot take place in the real Spider Lair.");
        }
        if (home == null) home = getPosition();
        if (!withinEncounter(target)) throw new CommandException("Target is outside the QA Queen's encounter area.");
        if (getDistanceSq(target) > range * range) {
            throw new CommandException("Target is out of range for " + action + " (maximum " + range + " blocks).");
        }
        if (requested != QueenPose.SCREAM && requested != QueenPose.COCOON && requested != QueenPose.BLINK_WINDUP
                && !canEntityBeSeen(target)) throw new CommandException("Queen needs a clear line of sight to the target.");
        if (requested == QueenPose.AIM_LEAP || requested == QueenPose.GRAB_WINDUP
                || requested == QueenPose.BLINK_WINDUP || requested == QueenPose.BROOD || requested == QueenPose.COCOON
                || requested == QueenPose.CLAW_WINDUP || requested == QueenPose.RUIN_WINDUP) {
            if (!onGround) throw new CommandException("Queen must be on the ground for " + action + ".");
            if (squeezed() && (requested == QueenPose.AIM_LEAP || requested == QueenPose.GRAB_WINDUP
                    || requested == QueenPose.CLAW_WINDUP || requested == QueenPose.RUIN_WINDUP)) {
                throw new CommandException("Queen needs space to stand at full size for " + action + ".");
            }
        }
        if (requested == QueenPose.GRAB_WINDUP && !QueenGrapple.available(target)) {
            throw new CommandException("Target is mounted, carrying a rider, or already in a Queen grapple.");
        }
        if (requested == QueenPose.BLINK_WINDUP && isInvisible()) {
            throw new CommandException("Queen cannot blink while invisible.");
        }
        if (requested == QueenPose.BROOD && !hasHelperSlot()) {
            throw new CommandException("Queen already has the maximum number of brood helpers.");
        }

        long now = world.getTotalWorldTime();
        party.add(target.getUniqueID());
        setAttackTarget(target);
        lastTarget = target.getUniqueID();
        switchTargetAt = now + 160;
        getNavigator().clearPath();
        switch (requested) {
            case SCREAM:
                setPose(QueenPose.SCREAM);
                qaScreamCocoon = true;
                break;
            case GRAB_WINDUP:
                beginGrab(target, now);
                break;
            case BLINK_WINDUP:
                beginBlink(now);
                break;
            case COCOON:
                beginHealingCocoon((WorldServer) world, now);
                break;
            default:
                startPatternAttack(requested, target);
        }
    }

    private void qaVariantAttack(String action, EntityPlayerMP target) throws CommandException {
        if (variant() == QueenVariant.CRIMSON) throw new CommandException("Choose a themed Queen for this attack.");
        if (!QueenGrapple.valid(this, target) || !withinEncounter(target) || insideRealLair(getEntityBoundingBox())) {
            throw new CommandException("Choose a living Survival or Adventure player within the QA encounter area.");
        }
        WorldServer server = (WorldServer) world;
        long now = server.getTotalWorldTime();
        if (!variantAttacks().qaAttack(server, action, target, nearbyPlayers(), phase, now)) {
            throw new CommandException("Attack unavailable for this Queen, phase or position: " + action);
        }
        party.add(target.getUniqueID());
        setAttackTarget(target);
        lastTarget = target.getUniqueID();
        switchTargetAt = now + 160;
    }

    private void requireQaIdle() throws CommandException {
        if (!qaBoss || !(world instanceof WorldServer) || !isEntityAlive()) {
            throw new CommandException("A living QA Queen is required.");
        }
        if (variantCombat != null && variantCombat.isCasting()) {
            throw new CommandException("Queen is busy with a variant attack; wait or reset it.");
        }
        if (pose() != QueenPose.IDLE) {
            throw new CommandException("Queen is busy (" + pose().name().toLowerCase(Locale.ROOT) + "); wait or reset it.");
        }
    }

    private boolean automaticFight() { return !qaBoss || qaAutomatic; }

    private boolean variantAutopilot() { return automaticFight() && variant() != QueenVariant.CRIMSON; }

    private QueenVariantCombat variantAttacks() {
        if (variantCombat == null) variantCombat = new QueenVariantCombat(this);
        return variantCombat;
    }

    @Nullable QueenVariantCombat variantCombat() { return variantCombat; }

    boolean canFightAt(Entity entity) {
        return inFightArea(entity.getPositionVector())
                && (!qaBoss || !insideRealLair(entity.getEntityBoundingBox()));
    }

    private boolean insideRealLair(AxisAlignedBB bounds) {
        return world instanceof WorldServer && QueenDungeons.intersectsExisting((WorldServer) world, bounds);
    }

    public boolean isSummonedQueen() { return dataManager.get(SUMMONED); }

    void prepareServant() {
        dataManager.set(SUMMONED, true);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.servantArmor);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(CONFIG.servantHealth);
        setHealth(getMaxHealth());
    }

    @Override public boolean isNonBoss() { return isSummonedQueen() || isDecoy(); }
    @Override public double getMountedYOffset() { return height * .77; }

    @Override public boolean processInteract(EntityPlayer player, EnumHand hand) {
        if (tamingInteraction()) {
            if (player instanceof EntityPlayerMP) tryTameMount((EntityPlayerMP) player);
            return true;
        }
        return super.processInteract(player, hand);
    }

    boolean tamingInteraction() {
        return isEntityAlive() && !isNonBoss() && pose() == QueenPose.TAME_DIZZY;
    }

    void tryTameMount(EntityPlayerMP player) {
        if (tamingInteraction() && player.world == world && getDistanceSq(player) < 36 && player.isEntityAlive())
            taming.start(this, player);
    }

    float tamingThreshold() {
        if (isNonBoss() || qaBoss || !fighting() || getHealth() <= getMaxHealth() * .15F + .001F
                || world.getTotalWorldTime() < nextTamingWindow) return 0;
        return getMaxHealth() * .15F;
    }

    private void beginTameWindow(WorldServer server) {
        releaseGrab();
        clearWallFight();
        if (variantCombat != null) variantCombat.cancelWindup();
        if (stoneCombat != null) stoneCombat.clear();
        removePotionEffect(MobEffects.INVISIBILITY);
        getNavigator().clearPath();
        nextTamingWindow = server.getTotalWorldTime() + 180;
        setPose(QueenPose.TAME_DIZZY, QueenPose.TAME_DIZZY.warningTicks);
        for (EntityPlayerMP player : nearbyPlayers()) {
            if (getDistanceSq(player) < 144)
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.mount"), true);
        }
    }

    private boolean tickTameFight(WorldServer server, long now) {
        if (taming.active() || pose() == QueenPose.TAME_DIZZY) {
            getNavigator().clearPath();
            motionX = motionZ = 0;
            if (taming.active()) taming.tick(this, now);
            else if (poseAge(0) >= poseDuration()) idle();
            else if (now % 4 == 0) {
                double angle = now * .30;
                Vec3d head = getPositionVector().add(Vec3d.fromPitchYaw(0, renderYawOffset).scale(width * .29));
                server.spawnParticle(EnumParticleTypes.CRIT_MAGIC, head.x + Math.cos(angle), head.y + height * .82,
                        head.z + Math.sin(angle), 1, 0D, 0D, 0D, 0D);
            }
            return true;
        }
        if (tameCounterTarget != null) {
            EntityPlayerMP target = tameCounterTarget;
            if (now > tameCounterUntil || !target.isEntityAlive() || target.world != world) {
                tameCounterTarget = null;
                idle();
            } else if (getDistanceSq(target) < 20 && canEntityBeSeen(target) && poseAge(0) >= 5) {
                target.attackEntityFrom(DamageSource.causeMobDamage(this), (float) CONFIG.biteDamage);
                tameCounterTarget = null;
                idle();
            }
            return true;
        }
        return false;
    }

    void endTameRide(@Nullable EntityPlayerMP player) {
        if (player == null) { idle(); return; }
        Vec3d heading = Vec3d.fromPitchYaw(0, renderYawOffset);
        player.velocityChanged = true;
        player.motionX = heading.x * 1.65;
        player.motionY = .85;
        player.motionZ = heading.z * 1.65;
        player.fallDistance = 0;
        motionX = heading.x * 1.20;
        motionY = .65;
        motionZ = heading.z * 1.20;
        tameCounterTarget = player;
        tameCounterUntil = world.getTotalWorldTime() + 20;
        nextTamingWindow = tameCounterUntil + 100;
        setAttackTarget(player);
        setPose(QueenPose.LEAP, 20);
    }

    void completeTameRide() {
        WorldServer server = (WorldServer) world;
        if (dungeonBoss && home != null) QueenDungeons.defeated(server, home, getUniqueID());
        else if (arenaBoss) SpiderQueenEvents.defeated(server, getUniqueID());
        discardBrood(server);
        bar.setVisible(false);
        setDead();
    }

    @Override
    public void setDead() {
        if (!world.isRemote) {
            taming.close();
            releaseGrab();
            if (stoneCombat != null) stoneCombat.clear();
            clearWallFight();
            if (variantCombat != null) variantCombat.clear();
            if (qaBoss) clearQaArtifacts((WorldServer) world);
        }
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
        if (!isNonBoss()) bar.addPlayer(player);
    }
    @Override public void removeTrackingPlayer(EntityPlayerMP player) { super.removeTrackingPlayer(player); bar.removePlayer(player); }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!world.isRemote && isEntityAlive()) {
            if (isDecoy()) {
                if (decoyOwner == null || !decoyOwner.baitAlive(this) || world.getTotalWorldTime() >= decoyUntil)
                    QueenVariantCombat.dispel(this);
            } else if (isSummonedQueen()) {
                if (ticksExisted % 20 == 0) {
                    QueenArmyData.get((WorldServer) world).update(Servants.ownerOf(this), this);
                    brood.entrySet().removeIf(entry -> entry.getValue() <= world.getTotalWorldTime());
                }
                servantSkills.tick(this);
            } else {
                tickFight((WorldServer) world);
            }
        }
    }

    @Nullable private StoneQueenCombat stoneCombat;

    private boolean stoneFight() {
        return variant() == QueenVariant.ABYSS && automaticFight() && !isNonBoss();
    }

    private void tickFight(WorldServer server) {
        if (home == null) home = getPosition();
        long now = server.getTotalWorldTime();
        bar.setPercent(getHealth() / getMaxHealth());
        if (tickTameFight(server, now)) return;
        if (barPhase!=phase) updateBarTitle();
        if (now % 10 == 0) {
            if (pose() != QueenPose.COCOON) brood.entrySet().removeIf(entry -> entry.getValue() <= now);
            if (qaArtifacts != null) qaArtifacts.removeIf(entity -> entity.isDead);
        }
        boolean automatic = automaticFight();
        boolean stone = stoneFight();
        if (stone && stoneCombat == null) stoneCombat = new StoneQueenCombat(this);
        if (stone) bar.setVisible(fighting() && pose() != QueenPose.STONE_WAKE);
        if (party.isEmpty() && (!automatic || (!stone && now % 10 != 0))) return;
        List<EntityPlayerMP> alive = nearbyPlayers();
        EntityLivingBase servant = automatic && (pose() == QueenPose.IDLE || alive.isEmpty()) ? enemyServant(server) : null;
        if (automatic && alive.isEmpty() && (stone || servant == null)) {
            if (fighting()) resetFight();
            if (stone) stoneCombat.awaken(alive);
            return;
        }
        if (automatic && party.isEmpty()) {
            if (stone && !stoneCombat.awaken(alive)) return;
            float healthRatio = qaBoss || resumeWounds ? getHealth() / getMaxHealth() : 1;
            resumeWounds = false;
            for (EntityPlayerMP player : alive) party.add(player.getUniqueID());
            if (servant != null) party.add(Servants.ownerOf(servant));
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(Math.min(1024,
                    baseBossHealth() + CONFIG.extraHealthPerPlayer * (Math.min(4, party.size()) - 1)));
            setHealth(getMaxHealth() * healthRatio);
            selectTarget(alive, now);
            nextGrab = now + 45;
            if (stone) stoneCombat.begin();
            else setPose(QueenPose.SCREAM);
        }
        if (automatic) {
            for (EntityPlayerMP player : alive) rememberRitualParty(player);
            // Health scales once, but every eligible entrant earns participation credit.
            for (EntityPlayerMP player : alive) party.add(player.getUniqueID());
        }
        EntityPlayerMP target = automatic && pose() == QueenPose.IDLE ? selectTarget(alive, now)
                : alive.contains(getAttackTarget()) ? (EntityPlayerMP) getAttackTarget() : null;
        PotionEffect veil = getActivePotionEffect(MobEffects.INVISIBILITY);
        if (veil != null && veil.getDuration() == 14) {
            playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, 1.2F, .46F);
        }
        if (veil != null && veil.getDuration() <= 14 && veil.getDuration() % 3 == 0) {
            veilGlints(server);
        }
        if (variantCombat != null) variantCombat.tickEffects(server, now);
        if (wallFight!=null) {
            if (wallFight.tick(this,server,alive,now)) return;
            clearWallFight();
            idle();
            return;
        }
        PlagueArena ring=plagueRing();
        if (ring!=null && posY<home.getY()-.7) {
            getNavigator().clearPath();
            motionX=motionY=motionZ=0;
            setPositionAndUpdate(home.getX()+.5,home.getY(),home.getZ()+.5);
        }
        if (variant() == QueenVariant.CRIMSON || qaBoss && !automatic) tickPools(server, alive, now);
        if (variant() != QueenVariant.ABYSS && !ambushHidden() && isInvisible() && now % 8 == 0 && onGround
                && (posX - prevPosX) * (posX - prevPosX) + (posZ - prevPosZ) * (posZ - prevPosZ) > .004) {
            hiddenFootstep(server);
        }
        if (automatic && phase < 3 && pose() != QueenPose.SCREAM && getHealth() <= phaseThreshold() + .001F) {
            phase++;
            getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
            cancelThread();
            releaseGrab();
            if (variantCombat != null) variantCombat.cancelWindup();
            if (stone) stoneCombat.clear();
            shadowLeap = false;
            attacks = 0;
            nextGrab = now + 30;
            nextBlink = now + 80;
            setPose(QueenPose.SCREAM);
        }
        if (personalWindow() && (poseDuration() - (now - started)) % 2 == 0) {
            PersonalSkills.ring(server, getPositionVector().addVector(0,height + .25,0), .8, 10, .35,.8,1);
        }
        if (variantCombat != null && variantCombat.tickWindup(server, now)) return;
        if (tickShadowAttack(now)) return;
        if (stone && stoneCombat.tick(target, now, now >= readyAt, phase)) return;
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
            if (!automatic) return;
            if (servant != null && (target == null || servant == getRevengeTarget()
                    || getDistanceSq(servant) < Math.min(49, getDistanceSq(target)))) {
                party.add(Servants.ownerOf(servant));
                if (now >= readyAt && getDistanceSq(servant) <= 5.25 * 5.25 && canEntityBeSeen(servant)) {
                    turnToward(servant.posX, servant.posZ);
                    getNavigator().clearPath();
                    setPose(QueenPose.CLAW_WINDUP);
                } else seek(servant, now);
                return;
            }
            if (stone) {
                if (target != null) seek(target, now);
                return;
            }
            if (now >= readyAt && specialAttack(target, now)) return;
            if (variantAutopilot()) {
                if (now >= readyAt) {
                    if (variantAttacks().choose(server, target, alive, phase, now)) return;
                    readyAt = now + 4;
                }
            } else {
                if (aimAcid(server, alive, now)) return;
                if (now >= readyAt) chooseAttack(target);
            }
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
        if (state == QueenPose.CLAW_WINDUP || state == QueenPose.CLAW_STRIKE
                || state == QueenPose.RUIN_WINDUP || state == QueenPose.RUIN_STRIKE) {
            motionX = motionZ = 0;
            if (state == QueenPose.RUIN_WINDUP && elapsed > 0 && elapsed < poseDuration()) QueenImpact.warn(this, server, elapsed);
            if (state == QueenPose.CLAW_STRIKE && elapsed == QueenPose.CLAW_IMPACT_TICK) QueenImpact.land(this, server, false);
            if (state == QueenPose.RUIN_STRIKE && elapsed == QueenPose.RUIN_IMPACT_TICK) QueenImpact.land(this, server, true);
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
        if ((!qaBoss || !insideRealLair(shell.getEntityBoundingBox())) && server.spawnEntity(shell)) {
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
        return fighting() && player.isEntityAlive() && !player.isSpectator() && !player.isCreative() && withinEncounter(player);
    }

    void markAcidTarget(BlockPos pos, IBlockState placed, IBlockState previous) {
        if (variantAutopilot() || !validAttackPoint(new Vec3d(pos).addVector(.5, .5, .5))) return;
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
                || !inFightArea(new Vec3d(pos).addVector(.5, .5, .5))
                || (qaBoss && insideRealLair(new AxisAlignedBB(pos)))
                || !server.setBlockState(pos, cover.previous, 3)) return false;
        acidTargets.remove(pos, cover);
        if (!qaBoss) SpiderLairProtection.forgetPlacement(server, pos);
        return true;
    }

    boolean destroySlamBlock(WorldServer server, BlockPos pos) {
        if (!server.isBlockLoaded(pos) || !validAttackPoint(new Vec3d(pos).addVector(.5, .5, .5))) return false;
        IBlockState state = server.getBlockState(pos);
        float hardness = state.getBlockHardness(server, pos);
        if (hardness <= 0 || hardness > 5 || state.getMaterial().isLiquid()
                || state.getBlock().hasTileEntity(state) || !SpiderLairProtection.mayShatter(server, pos)
                || !ForgeEventFactory.getMobGriefingEvent(server, this)
                || !state.getBlock().canEntityDestroy(state, server, pos, this)
                || !ForgeEventFactory.onEntityDestroyBlock(this, pos, state)
                || !server.destroyBlock(pos, false)) return false;
        acidTargets.remove(pos);
        SpiderLairProtection.forgetPlacement(server, pos);
        return true;
    }

    List<EntityPlayerMP> nearbyPlayers() {
        AxisAlignedBB arena = arenaBounds();
        if (dungeonBoss && arena == null) return Collections.emptyList();
        double r = CONFIG.encounterRange;
        return world.getEntitiesWithinAABB(EntityPlayerMP.class, arena == null ? new AxisAlignedBB(home).grow(r) : arena,
                p -> p.isEntityAlive() && !p.isSpectator() && !p.isCreative()
                        && (arena == null ? withinEncounter(p) : containsArenaPoint(arena, p.getPositionVector())));
    }

    @Nullable
    private AxisAlignedBB arenaBounds() {
        if (qaBoss || !arenaBoss || home == null || !(world instanceof WorldServer)) return null;
        WorldServer server = (WorldServer) world;
        if (dungeonBoss) return QueenDungeons.arena(server, home);
        LairEntranceData lair = LairEntranceData.get(server);
        return lair.entrance != null && lair.layout.bossHome(lair).equals(home) ? lair.layout.arena.bounds(lair) : null;
    }

    private PlagueArena plagueRing() {
        return dungeonBoss && home!=null && variant()==QueenVariant.PLAGUE && world instanceof WorldServer
                ? QueenDungeons.plagueArena((WorldServer)world,home) : null;
    }

    private void clearWallFight() {
        if (wallFight!=null) {
            wallFight.clear(this);
            wallFight=null;
        }
    }

    private boolean inFightArea(Vec3d point) {
        AxisAlignedBB arena = arenaBounds();
        if (arena != null) return containsArenaPoint(arena, point);
        if (dungeonBoss) return false;
        if (home == null) return true;
        double dx = point.x - home.getX() - .5, dy = point.y - home.getY() - .5, dz = point.z - home.getZ() - .5;
        return dx * dx + dy * dy + dz * dz <= CONFIG.encounterRange * CONFIG.encounterRange;
    }

    private static boolean containsArenaPoint(AxisAlignedBB box, Vec3d point) {
        return point.x >= box.minX && point.x < box.maxX && point.y >= box.minY && point.y < box.maxY
                && point.z >= box.minZ && point.z < box.maxZ;
    }

    boolean validAttackPoint(Vec3d point) {
        return inFightArea(point) && (!qaBoss || !insideRealLair(new AxisAlignedBB(new BlockPos(point))));
    }

    boolean validAttackBody(AxisAlignedBB body, Vec3d point) {
        AxisAlignedBB arena = arenaBounds();
        if (arena != null) {
            return body.minX >= arena.minX && body.maxX <= arena.maxX && body.minY >= arena.minY
                    && body.maxY <= arena.maxY && body.minZ >= arena.minZ && body.maxZ <= arena.maxZ;
        }
        return !dungeonBoss && validAttackPoint(point) && (!qaBoss || !insideRealLair(body));
    }

    Vec3d boundedLanding(Vec3d point) {
        AxisAlignedBB arena = arenaBounds();
        if (arena == null) return point;
        double margin = WIDTH / 2.0 + .05;
        return new Vec3d(MathHelper.clamp(point.x, arena.minX + margin, arena.maxX - margin), point.y,
                MathHelper.clamp(point.z, arena.minZ + margin, arena.maxZ - margin));
    }

    private boolean withinEncounter(EntityPlayerMP player) {
        return canFightAt(player);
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

    private EntityLivingBase enemyServant(WorldServer server) {
        AxisAlignedBB arena=arenaBounds();
        AxisAlignedBB search=getEntityBoundingBox().grow(13,5,13);
        return server.getEntitiesWithinAABB(EntityLivingBase.class,search,entity->{
            UUID owner=Servants.ownerOf(entity);
            if(owner==null || entity==this || !entity.isEntityAlive()
                    || arena!=null && !arena.contains(entity.getPositionVector())) return false;
            EntityPlayerMP player=server.getMinecraftServer().getPlayerList().getPlayerByUUID(owner);
            return player!=null && player.world==server && SpiderCombat.targetable(player) && canFightAt(entity);
        }).stream().min(java.util.Comparator.comparingDouble(entity->SpiderCombat.priority(this,entity))).orElse(null);
    }

    private void seek(EntityLivingBase target, long now) {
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
        PlagueArena ring=plagueRing();
        if (ring!=null) {
            Vec3d point=ring.inside(target.getPositionVector(),PlagueArena.RADIUS-3.5);
            getNavigator().tryMoveToXYZ(point.x,home.getY(),point.z,phase >= 3 ? 1.65 : 1.48);
        } else if (stoneFight() && distance > 22 * 22) {
            double approach = Math.min(15, Math.sqrt(distance) - 8);
            getNavigator().tryMoveToXYZ(posX + step.x * approach, posY, posZ + step.z * approach, 1.14);
        } else getNavigator().tryMoveToEntityLiving(target, 1.14);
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
        Vec3d current = getPositionVector();
        Vec3d across = new Vec3d(-toward.z, 0, toward.x);
        for (int side : new int[]{1, -1}) {
            for (double distance : new double[]{2, 4}) {
                Vec3d candidate = current.add(across.scale(side * distance)).subtract(toward.scale(.8));
                if (!validAttackPoint(candidate)) continue;
                BlockPos block = new BlockPos(candidate);
                if (world.isBlockLoaded(block) && ServantAi.safeGround((WorldServer) world, block)
                        && getNavigator().tryMoveToXYZ(block.getX() + .5, block.getY(), block.getZ() + .5, 1.18)
                        && !getNavigator().noPath()) return true;
            }
        }
        return false;
    }

    void turnToward(EntityPlayerMP target) {
        turnToward(target.posX, target.posZ);
    }

    void turnToward(double x, double z) {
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
        if (target == null) return false;
        if (now >= nextGrab && onGround && !squeezed() && !isInvisible()) {
            EntityPlayerMP victim = nearbyPlayers().stream().filter(this::canGrab)
                    .min(java.util.Comparator.<EntityPlayerMP,Boolean>comparing(p -> lastGrabVictim!=null
                                    && p.getUniqueID().compareTo(lastGrabVictim)<=0)
                            .thenComparing(EntityPlayerMP::getUniqueID)).orElse(null);
            if (victim != null) {
                beginGrab(victim, now);
                return true;
            }
        }
        if (!variantAutopilot() && phase == 3 && now >= nextBlink && getDistanceSq(target) <= 24 * 24 && !isInvisible() && onGround) {
            beginBlink(now);
            return true;
        }
        return false;
    }

    private boolean canGrab(EntityPlayerMP player) {
        return withinEncounter(player) && QueenGrapple.grabbable(this,player) && canEntityBeSeen(player)
                && getDistanceSq(player)<=CONFIG.grabRange*CONFIG.grabRange;
    }

    private void beginGrab(EntityPlayerMP target, long now) {
        grabTarget = target;
        lastGrabVictim = target.getUniqueID();
        getNavigator().clearPath();
        turnToward(target);
        nextPursuitAt = now;
        setPose(QueenPose.GRAB_WINDUP);
        nextGrab = now + CONFIG.grabCooldownSeconds * 20L;
        playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, 1.3F, .62F);
    }

    private void beginBlink(long now) {
        getNavigator().clearPath();
        setPose(QueenPose.BLINK_WINDUP);
        nextBlink = now + CONFIG.blinkCooldownSeconds * 20L;
        playSound(SoundEvents.ENTITY_ENDERMEN_STARE, .58F, .73F);
    }

    private void approachGrab(long now, int elapsed) {
        EntityPlayerMP victim = grabTarget;
        if (QueenGrapple.grabbable(this, victim) && withinEncounter(victim)) {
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
                if (elapsed >= QueenPose.GRAB_LIFT_TICKS) {
                    QueenGrapple.escape(this, victim);
                    grabTarget = null;
                    setPose(QueenPose.RECOVER);
                }
            } else if (elapsed >= poseDuration()) {
                setPose(QueenPose.GRAB_CRUSH);
            }
        } else if (state == QueenPose.GRAB_CRUSH) {
            if (elapsed == QueenPose.GRAB_CRUSH_TICK) {
                QueenGrapple.crush(this, victim);
                if (!victim.isEntityAlive()) releaseGrab();
            } else if (elapsed >= poseDuration()) {
                setPose(QueenPose.GRAB_THROW);
            }
        } else if (state == QueenPose.GRAB_THROW && elapsed >= QueenPose.GRAB_RELEASE_TICK) {
            QueenGrapple.launch(this, victim);
            grabTarget = null;
        }
    }

    private void releaseGrab() {
        QueenGrapple.release(this, grabTarget);
        grabTarget = null;
    }

    private boolean blink(WorldServer server, EntityPlayerMP target) {
        AxisAlignedBB bounds = arenaBounds();
        AxisAlignedBB arena = bounds == null ? null : bounds.grow(-3, 0, -3);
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
                if (!validAttackBody(body, to) || !server.getCollisionBoxes(this, body).isEmpty()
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
        QueenPose attack;
        if (pattern == 0 && distance <= 256 && visible) {
            attack = QueenPose.WEB_SHOT;
        } else if (phase >= 2 && pattern == 6 && visible && distance <= 256 && hasHelperSlot()) {
            attack = QueenPose.BROOD;
        } else if (phase >= 2 && pattern == 5 && distance <= 225 && visible) {
            attack = QueenPose.VENOM;
        } else if (visible && (phase >= 2 && pattern == 3 || target.posY - posY > 2.5)
                && distance <= CONFIG.grappleRange * CONFIG.grappleRange) {
            attack = QueenPose.HARPOON;
        } else if (visible && phase >= 2 && pattern == 4 && distance < 144) {
            attack = QueenPose.WEB;
        } else if (visible && pattern == 1 && distance <= 38.44 && onGround && !squeezed()) {
            attack = ruinNext || distance > 5.25 * 5.25 ? QueenPose.RUIN_WINDUP : QueenPose.CLAW_WINDUP;
            ruinNext = attack == QueenPose.CLAW_WINDUP;
        } else if (visible && (pattern == 2 || distance > 25) && distance <= 225 && onGround && !squeezed()) {
            attack = QueenPose.AIM_LEAP;
        } else if (distance <= 25 && visible) {
            attack = QueenPose.BITE;
        } else if (visible && distance <= 256) {
            attack = QueenPose.WEB_SHOT;
        } else {
            return;
        }
        attacks++;
        startPatternAttack(attack, target);
    }

    private void startPatternAttack(QueenPose attack, EntityPlayerMP target) {
        if (attack == QueenPose.AIM_LEAP) {
            doubleLeap = phase == 3;
            aimLeap(target);
        } else {
            if (attack == QueenPose.WEB) landing = target.getPositionVector();
            setPose(attack);
            if (attack == QueenPose.CLAW_WINDUP || attack == QueenPose.RUIN_WINDUP) {
                float facing = (float) Math.toDegrees(MathHelper.atan2(target.posZ - posZ, target.posX - posX)) - 90;
                rotationYaw = rotationYawHead = renderYawOffset = facing;
                motionX = motionZ = 0;
                if (attack == QueenPose.RUIN_WINDUP) QueenImpact.warn(this, (WorldServer) world, 0);
            }
            if (attack == QueenPose.HARPOON) {
                thread = QueenMarker.thread(this, target);
                if (!world.spawnEntity(thread)) thread = null;
            } else if (attack == QueenPose.TOSS || attack == QueenPose.SWEEP) {
                playSound(SoundEvents.BLOCK_STONE_HIT, .86F, attack == QueenPose.TOSS ? 1.19F : .62F);
            }
        }
        playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, .9F, pose() == QueenPose.BITE ? .87F : .54F);
    }

    private void aimLeap(EntityPlayerMP target) {
        landing = boundedLanding(target.getPositionVector());
        getNavigator().clearPath();
        motionX = motionZ = 0;
        turnToward(landing.x, landing.z);
        setPose(QueenPose.AIM_LEAP);
    }

    private void telegraphLeap(WorldServer world, @Nullable EntityPlayerMP target, int elapsed) {
        if (target != null && elapsed <= QueenPose.LEAP_LOCK_TICK) {
            landing = boundedLanding(target.getPositionVector());
        }
        turnToward(landing.x, landing.z);
        if (elapsed == QueenPose.LEAP_LOCK_TICK) {
            dodgeTarget = variant() == QueenVariant.CRIMSON && target != null && ritualParticipant(target)
                    && insideLeap(target, landing) ? target : null;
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

    void launchShadowLeap(Vec3d mark) {
        landing = boundedLanding(mark);
        doubleLeap = false;
        shadowLeap = true;
        launchLeap();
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
            shadowLeap = false;
            if (variantCombat != null) variantCombat.cancelWindup();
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
            case CLAW_WINDUP:
                setPose(QueenPose.CLAW_STRIKE);
                return;
            case RUIN_WINDUP:
                setPose(QueenPose.RUIN_STRIKE);
                return;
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
                    spawnAttackEntity(new QueenWebShot(world, this, target));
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
                PlagueArena ring=plagueRing();
                if (ring!=null) {
                    if (variantCombat!=null) variantCombat.clear();
                    clearWallHelpers(world);
                    wallFight=new PlagueWallFight(this,ring,phase);
                    return;
                }
                if (phase == 3 && (variant() == QueenVariant.CRIMSON || qaScreamCocoon)) {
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
        int color = variant() == QueenVariant.CRIMSON ? (phase == 3 ? 0xFF121C : 0xFF4F1C) : variant().color;
        Vec3d center = getPositionVector();
        for (int i = 0; i < 18; i++) {
            double angle = i * Math.PI / 9;
            double radius = 2.9 + i % 3;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            server.spawnParticle(EnumParticleTypes.REDSTONE, x, center.y + .13 + i % 3 * .38, z, 0,
                    (color >> 16 & 255) / 255D, (color >> 8 & 255) / 255D, (color & 255) / 255D, 1);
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
        leapHit = hitArea(LEAP_RADIUS, (float) CONFIG.leapDamage * (shadowLeap ? .85F : 1F), 1.65, .58);
        EntityPlayerMP dodger = dodgeTarget;
        if (dodger != null && combatant(dodger) && dodger.world == world && dodger.isEntityAlive()
                && !insideLeap(dodger, landing) && getDistanceSq(dodger) > LEAP_RADIUS * LEAP_RADIUS) {
            int count = Math.min(3, ritualDodges.getOrDefault(dodger, 0) + 1);
            ritualDodges.put(dodger, count);
            PersonalTrials.tell(dodger, "dodges", count);
        }
        setPose(QueenPose.LAND);
    }

    private void finishLanding(@Nullable EntityPlayerMP target) {
        if (shadowLeap) {
            shadowLeap = false;
            if (variantCombat != null && variantCombat.continueShadow((WorldServer) world, target)) return;
            setPose(QueenPose.RECOVER);
            return;
        }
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
                if (shadowLeap) QueenVariantCombat.abyssBiteEffect(victim);
            }
        }
        return hit;
    }

    boolean combatant(EntityLivingBase entity) {
        if (entity.world != world || !entity.isEntityAlive() || !canFightAt(entity)) return false;
        if (!(entity instanceof EntityPlayerMP)) return party.contains(Servants.ownerOf(entity));
        EntityPlayerMP player = (EntityPlayerMP) entity;
        return !player.isSpectator() && !player.isCreative();
    }

    boolean partyContains(EntityPlayerMP player) {return party.contains(player.getUniqueID());}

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

    private void callBrood(WorldServer world) { callBrood(world, false); }

    void callBrood(WorldServer world, boolean themed) {
        if (variant() == QueenVariant.PLAGUE && !isSummonedQueen()) return;
        int cocoons = 0;
        int limit = themed ? 3 : 5;
        for (double radius : new double[]{5.5, 7.5}) {
            for (int i = 0; i < 8 && cocoons < limit; i++) {
                double angle = i * Math.PI / 4;
                BlockPos spot = new BlockPos(posX + Math.cos(angle) * radius, posY, posZ + Math.sin(angle) * radius);
                if (!validAttackPoint(new Vec3d(spot).addVector(.5, .5, .5))) continue;
                if (!world.isBlockLoaded(spot.up()) || !ServantAi.safeGround(world, spot)
                        || !world.isAirBlock(spot) || !world.isAirBlock(spot.up())
                        || !world.getEntitiesWithinAABB(QueenMarker.class, new AxisAlignedBB(spot).grow(.65),
                                marker -> !marker.isHealing() && !marker.isThread()).isEmpty()) continue;
                QueenMarker egg = QueenMarker.cocoon(this, spot, themed ? 42 + 8 * cocoons : CONFIG.cocoonSeconds * 20 + 6 * cocoons,
                        themed);
                if (canFightAt(egg)
                        && !LairDecor.overlapsHeap(world, egg.getEntityBoundingBox())
                        && world.getEntitiesWithinAABB(QueenMarker.class, egg.getEntityBoundingBox().grow(.25)).isEmpty()
                        && spawnAttackEntity(egg)) cocoons++;
            }
            if (cocoons == limit) return;
        }
    }

    boolean spawnAttackEntity(Entity entity) {
        if (!world.spawnEntity(entity)) return false;
        if (qaBoss) {
            if (qaArtifacts == null) qaArtifacts = new ArrayList<>();
            qaArtifacts.add(entity);
        }
        return true;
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
            if (validAttackPoint(new Vec3d(pos).addVector(.5, .5, .5))
                    && server.isBlockLoaded(pos.up()) && ServantAi.safeGround(server, pos) && server.isAirBlock(pos)) return pos;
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
        return spawnHelper(pos, height, false);
    }

    boolean spawnHelper(BlockPos pos, double height, boolean themed) {
        if ((!isSummonedQueen() && !fighting()) || !hasHelperSlot() || !world.isAirBlock(pos)) return false;
        if (!isSummonedQueen() && !validAttackPoint(new Vec3d(pos).addVector(.5, .5, .5))) return false;
        EntityCaveSpider spider = new EntityCaveSpider(world);
        spider.setPosition(pos.getX() + .5, pos.getY() + height, pos.getZ() + .5);
        if ((!isSummonedQueen() && !validAttackBody(spider.getEntityBoundingBox(), spider.getPositionVector()))
                || !world.getCollisionBoxes(spider, spider.getEntityBoundingBox()).isEmpty()
                || !world.checkNoEntityCollision(spider.getEntityBoundingBox(), spider)) return false;
        long expires = world.getTotalWorldTime() + 20L * CONFIG.broodSeconds;
        SpiderQueenEvents.markHelper(spider, getUniqueID(), expires, themed);
        if (themed || isSummonedQueen()) {
            if (isSummonedQueen()) spider.getEntityData().setUniqueId(BestiaryKills.SERVANT_OWNER_TAG, Servants.ownerOf(this));
            for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.targetTasks.taskEntries)) {
                spider.targetTasks.removeTask(task.action);
            }
        }
        spider.setAttackTarget(getAttackTarget());
        if (!world.spawnEntity(spider)) return false;
        brood.put(spider.getUniqueID(), expires);
        return true;
    }

    boolean spawnWallHelper(BlockPos pos) { return wallFight != null && spawnWallHelper(pos, false); }

    boolean spawnWallHelper(BlockPos pos, boolean parasite) {
        if (!(world instanceof WorldServer) || !fighting() || !world.isAirBlock(pos)
                || !validAttackPoint(new Vec3d(pos).addVector(.5, .5, .5))) return false;
        WorldServer server = (WorldServer) world;
        EntityLiving helper = parasite ? new EntityParasiteSpider(world) : new EntityScorpionSpider(world);
        helper.setPosition(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        if (!ServantAi.safeGround(server, pos) || !Servants.hasRoom(helper, server, helper.getEntityBoundingBox())
                || !world.getEntitiesWithinAABB(EntityLivingBase.class,helper.getEntityBoundingBox()).isEmpty()) return false;
        long expires = Long.MAX_VALUE;
        SpiderQueenEvents.markHelper(helper, getUniqueID(), expires, false);
        helper.getEntityData().setBoolean(PlagueArena.WALL_BROOD, true);
        helper.setAttackTarget(getAttackTarget());
        if (!world.spawnEntity(helper)) return false;
        brood.put(helper.getUniqueID(), expires);
        world.playEvent(2001, pos, Block.getStateId(LairDecor.PLAGUE_SAC.getDefaultState()));
        return true;
    }

    boolean hasWallHelpers(WorldServer world) {
        for (UUID id : brood.keySet()) {
            Entity helper = world.getEntityFromUuid(id);
            if (helper != null && helper.isEntityAlive() && helper.getEntityData().getBoolean(PlagueArena.WALL_BROOD)) return true;
        }
        return false;
    }

    private void clearWallHelpers(WorldServer world) {
        brood.keySet().removeIf(id -> {
            Entity helper = world.getEntityFromUuid(id);
            if (helper == null || !helper.getEntityData().getBoolean(PlagueArena.WALL_BROOD)) return false;
            helper.setDead();
            return true;
        });
    }

    void variantBroodDied(EntityLivingBase helper) {
        if (variantCombat != null && variant() == QueenVariant.PLAGUE && fighting() && canFightAt(helper)) {
            variantCombat.broodPool((WorldServer) world, helper.getPositionVector());
        }
    }

    void variantAcidImpact(Vec3d impact) {
        if (variantCombat != null && variant() == QueenVariant.PLAGUE && fighting()) {
            variantCombat.acidImpact((WorldServer) world, impact);
        }
    }

    void removeHelper(UUID id) { brood.remove(id); }

    boolean qaOwnsHelper(EntityLivingBase helper) {
        return brood.containsKey(helper.getUniqueID());
    }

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

    private final java.util.Map<UUID, java.util.Set<UUID>> ritualParty = new java.util.HashMap<>();
    private final java.util.Set<UUID> ritualPoison = new java.util.HashSet<>(), ritualEscape = new java.util.HashSet<>();
    private final java.util.Map<EntityPlayerMP, Integer> ritualDodges = new java.util.HashMap<>();
    private final java.util.Set<EntityPlayerMP> ritualEndurance = new java.util.HashSet<>();
    private EntityPlayerMP dodgeTarget;

    private boolean insideLeap(EntityPlayerMP p, Vec3d center) {
        double x = p.posX - center.x, z = p.posZ - center.z;
        return x*x + z*z <= LEAP_RADIUS * LEAP_RADIUS;
    }

    void rememberEndurance(EntityPlayerMP p) {
        if (variant() == QueenVariant.ABYSS && !isNonBoss() && ritualParticipant(p)) ritualEndurance.add(p);
    }
    private EntityShadowDouble shadowTarget;
    private boolean shadowSwing;
    private long shadowReady, slashReady;

    private void rememberRitualParty(EntityPlayerMP player) {
        ritualParty.computeIfAbsent(player.getUniqueID(), id -> {
            java.util.Set<UUID> servants = new java.util.HashSet<>();
            for (Entity e : Servants.servantsOf(player)) if (e.isEntityAlive() && e.world == world && e.getDistanceSq(player) <= 144) servants.add(e.getUniqueID());
            return servants;
        });
    }

    void ritualPoison(EntityLivingBase target) {
        if (!isNonBoss() && variant() == QueenVariant.PLAGUE && target instanceof EntityPlayerMP) ritualPoison.add(target.getUniqueID());
    }
    void ritualEscape(EntityPlayerMP target) {
        if (!isNonBoss() && variant() == QueenVariant.ABYSS) ritualEscape.add(target.getUniqueID());
    }
    boolean divertPersonalAttack(EntityPlayerMP owner, EntityShadowDouble shadow) {
        long now = world.getTotalWorldTime();
        if (isNonBoss() || !isEntityAlive() || now < shadowReady || !party.contains(owner.getUniqueID())
                || getDistanceSq(shadow) > 100 || !canEntityBeSeen(shadow)) return false;
        shadowTarget = shadow;
        shadowReady = now + 340;
        return true;
    }
    private boolean tickShadowAttack(long now) {
        if (shadowSwing && pose() != QueenPose.BITE) shadowSwing = false;
        if (shadowSwing) {
            getNavigator().clearPath();
            motionX *= .3; motionZ *= .3;
            if (now - started >= poseDuration()) {
                if (shadowTarget != null && shadowTarget.isEntityAlive() && getDistanceSq(shadowTarget) <= 30 && canEntityBeSeen(shadowTarget)) {
                    shadowTarget.attackEntityFrom(DamageSource.causeMobDamage(this), (float) CONFIG.biteDamage);
                    playSound(SoundEvents.ENTITY_SPIDER_HURT, 1, .8F);
                }
                shadowSwing = false;
                // This strike is handled here, not by the normal player-target path.
                setPose(QueenPose.RECOVER);
            }
            return true;
        }
        if (shadowTarget == null || !shadowTarget.isEntityAlive()) { shadowTarget = null; return false; }
        if (pose() != QueenPose.IDLE || now < readyAt || !canEntityBeSeen(shadowTarget)) return false;
        turnToward(shadowTarget.posX, shadowTarget.posZ);
        if (getDistanceSq(shadowTarget) > 25) getNavigator().tryMoveToEntityLiving(shadowTarget, 1.15);
        else { shadowSwing = true; setPose(QueenPose.BITE); }
        return true;
    }
    boolean personalWindow() {
        if (isNonBoss() || !isEntityAlive()) return false;
        long now = world.getTotalWorldTime(), left = poseDuration() - (now - started);
        return left >= 1 && left <= 8 && (pose() == QueenPose.RUIN_WINDUP || pose() == QueenPose.CLAW_WINDUP
                || variantCombat != null && variantCombat.personalWindow());
    }
    boolean ritualParticipant(EntityPlayerMP player) { return !qaBoss && party.contains(player.getUniqueID()); }
    boolean interruptPersonalAttack(EntityPlayerMP player) {
        long now = world.getTotalWorldTime();
        if (!personalWindow() || now < slashReady || !party.contains(player.getUniqueID())) return false;
        if (variantCombat != null) variantCombat.cancelWindup();
        slashReady = now + 360;
        setPose(QueenPose.RECOVER);
        return true;
    }

    void setPose(QueenPose pose) {
        setPose(pose, isSummonedQueen() ? pose.warningTicks : pose.bossTicks());
    }

    void setPose(QueenPose pose, int duration) {
        if (pose != QueenPose.LEAP) dodgeTarget = null;
        started = world.getTotalWorldTime();
        if (pose != QueenPose.SCREAM) qaScreamCocoon = false;
        if (pose == QueenPose.IDLE) {
            nextPursuitAt = started;
            pursuitSample = null;
            stalledPursuit = 0;
        }
        dataManager.set(POSE_START, (int) started);
        dataManager.set(POSE_DURATION, duration);
        dataManager.set(POSE, (byte) pose.ordinal());
    }

    private void idle() {
        setPose(QueenPose.IDLE);
        int downtime = variant() == QueenVariant.PLAGUE ? (phase == 3 ? 7 : phase == 2 ? 11 : 15)
                : variantAutopilot() ? (phase == 3 ? 14 : phase == 2 ? 21 : 27) : phase == 3 ? 20 : 28;
        readyAt = world.getTotalWorldTime() + (int) Math.ceil(downtime / QueenPose.combatPace());
    }

    private void resetFight() {
        clearWallFight();
        if (stoneCombat != null) stoneCombat.reset();
        if (variantCombat != null) {
            variantCombat.clear();
            if (!qaBoss) discardBrood((WorldServer) world);
        }
        if (qaBoss) {
            clearQaArtifacts((WorldServer) world);
            motionX = motionY = motionZ = 0;
            fallDistance = 0;
        }
        releaseGrab();
        party.clear();
        ritualParty.clear(); ritualPoison.clear(); ritualEscape.clear();
        ritualEndurance.clear(); ritualDodges.clear(); dodgeTarget = null;
        shadowTarget = null; shadowSwing = false; shadowReady = slashReady = 0;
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
        ruinNext = true;
        doubleLeap = leapHit = shadowLeap = false;
        cancelThread();
        pools.clear();
        getNavigator().clearPath();
        setAttackTarget(null);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(baseBossHealth());
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
        setHealth(getMaxHealth());
        if (world.isBlockLoaded(home)) {
            if (qaHome != null) setPositionAndUpdate(qaHome.x, qaHome.y, qaHome.z);
            else setPositionAndUpdate(home.getX() + .5, home.getY(), home.getZ() + .5);
        }
        size(false);
        idle();
    }

    private void clearQaArtifacts(WorldServer server) {
        cancelThread();
        if (healingCocoon != null) healingCocoon.setDead();
        healingCocoon = null;
        QueenGrapple.clearFlights(this);
        if (qaArtifacts != null) {
            for (Entity entity : qaArtifacts) entity.setDead();
            qaArtifacts.clear();
        }
        discardBrood(server);
        pools.clear();
        QueenWeb.clearQaWebs(server, getUniqueID());
    }

    private void discardBrood(WorldServer server) {
        for (UUID id : brood.keySet()) {
            Entity helper = server.getEntityFromUuid(id);
            if (helper != null && SpiderQueenEvents.isHelperOf(helper, this)) helper.setDead();
        }
        brood.clear();
    }

    float phaseThreshold() {
        return isNonBoss() || !automaticFight() ? 0 : getMaxHealth() * thresholdRatio(phase);
    }

    private void updateBarTitle() {
        // Name translations do not interpolate arguments; carry the real phase in vanilla UPDATE_NAME.
        bar.setName(new TextComponentTranslation(variant().nameKey(),Integer.toString(phase)));
        barPhase=phase;
    }

    private float thresholdRatio(int stage) {
        if (variant() == QueenVariant.CRIMSON) return stage == 1 ? .50F : stage == 2 ? .25F : 0;
        return stage == 1 ? .60F : stage == 2 ? .25F : 0;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (isDecoy()) {
            if (!world.isRemote && amount > 0) {
                if (source == DamageSource.OUT_OF_WORLD) QueenVariantCombat.dispel(this);
                else if (decoyOwner != null && source.getTrueSource() instanceof EntityPlayerMP)
                    decoyOwner.springBait(this,(EntityPlayerMP)source.getTrueSource());
            }
            return false;
        }
        if (ambushHidden() && source != DamageSource.OUT_OF_WORLD) return false;
        if (!world.isRemote && taming.active() && source != DamageSource.OUT_OF_WORLD) return false;
        if (!isSummonedQueen() && !world.isRemote && source != DamageSource.OUT_OF_WORLD) {
            if (stoneFight()) {
                if (!fighting() || stoneCombat != null && stoneCombat.shielded()) return false;
                if (pose() == QueenPose.STONE_STAGGER) amount *= 1.35F;
            }
            if (pose() == QueenPose.COCOON) {
                return healingCocoon != null && healingCocoon.attackEntityFrom(source, amount);
            }
            if (pose() == QueenPose.SCREAM && (phase == 3 || phase == 2 && poseAge(0) < 21)) return false;
            Entity attacker = source.getTrueSource();
            if (variant() == QueenVariant.CRIMSON && automaticFight() && attacker instanceof EntityPlayerMP && source.getImmediateSource() == attacker
                    && tryDodge(attacker)) return false;
            if (wallFight!=null && pose()!=QueenPose.WALL_BRACE && pose()!=QueenPose.WALL_PREP) {
                if (!wallFight.arrowWindow(this) || !(source.getImmediateSource() instanceof net.minecraft.entity.projectile.EntityArrow)
                        || !(attacker instanceof EntityPlayerMP) || !combatant((EntityPlayerMP)attacker)) return false;
                float hp=getHealth();
                boolean took=super.attackEntityFrom(source,amount);
                if (took && getHealth()<hp && wallFight!=null) wallFight.hit(nearbyPlayers().size());
                return took;
            }
            if (source.isProjectile() && attacker != null && getDistanceSq(attacker) > CONFIG.fullArrowRange * CONFIG.fullArrowRange) {
                amount *= .5F;
            }
            if (!fighting() && home != null && nearbyPlayers().isEmpty()) return false;
        }
        boolean damaged = super.attackEntityFrom(source, amount);
        if (damaged && world instanceof WorldServer && !isNonBoss() && !qaBoss && isEntityAlive()
                && source.getTrueSource() instanceof EntityPlayerMP && getHealth() <= getMaxHealth() * .15F + .001F
                && pose() != QueenPose.TAME_DIZZY && tameCounterTarget == null
                && world.getTotalWorldTime() >= nextTamingWindow) beginTameWindow((WorldServer) world);
        return damaged;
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
        if (!world.isRemote) taming.close();
        boolean alreadyDead = dead;
        super.onDeath(source);
        if (!isNonBoss() && !world.isRemote && !alreadyDead && dead) {
            cancelThread();
            releaseGrab();
            if (stoneCombat != null) stoneCombat.clear();
            clearWallFight();
            WorldServer server = (WorldServer) world;
            if (variantCombat != null) {
                variantCombat.clear();
                if (!qaBoss) discardBrood(server);
            }
            if (qaBoss) {
                clearQaArtifacts(server);
                return;
            }
            boolean rematch = dungeonBoss ? home != null && QueenDungeons.defeated(server, home, getUniqueID())
                    : arenaBoss && SpiderQueenEvents.defeated(server, getUniqueID());
            java.util.Set<UUID> fighters = new java.util.HashSet<>(party);
            if (home != null) for (EntityPlayerMP player : nearbyPlayers()) party.add(player.getUniqueID());
            if (party.isEmpty() && source.getTrueSource() instanceof EntityPlayerMP
                    && combatant((EntityPlayerMP) source.getTrueSource())) {
                party.add(source.getTrueSource().getUniqueID());
            }
            for (UUID id : party) {
                EntityPlayerMP player = server.getMinecraftServer().getPlayerList().getPlayerByUUID(id);
                if (player != null) {
                    BestiaryKills.recordQueenVictory(player, variant());
                    if (player.world == world && player.isEntityAlive()) {
                        if (fighters.contains(id) && combatant(player)) {
                            if (variant() == QueenVariant.VOID && dungeonBoss) PersonalTrials.mark(player, PersonalTrials.VOID_WIN);
                            if (ritualEndurance.contains(player)) PersonalTrials.mark(player, PersonalTrials.ENDURED);
                            if (ritualDodges.getOrDefault(player, 0) >= 3) PersonalSkills.unlock(player, PersonalSkill.STEP);
                        }
                        if (ritualPoison.contains(id)) PersonalSkills.unlock(player, PersonalSkill.CLEANSE);
                        if (ritualEscape.contains(id)) PersonalSkills.unlock(player, PersonalSkill.DECOY);
                        java.util.Set<UUID> original = ritualParty.get(id);
                        if (original != null && Servants.servantsOf(player).stream().filter(e -> e.isEntityAlive() && e.world == world
                                && original.contains(e.getUniqueID())).limit(2).count() == 2) PersonalSkills.unlock(player, PersonalSkill.DOMAIN);
                    }
                    SpiderQueenLoot.rewardEssence(player, variant());
                    if (world.getGameRules().getBoolean("doMobLoot")) {
                        player.addExperienceLevel(CONFIG.victoryLevels);
                        SpiderQueenLoot.rewardLoot(player, variant(), rand);
                    }
                    if (rematch) {
                        if (dungeonBoss) player.sendMessage(new TextComponentTranslation("necrocraft.dungeon.rematch.hint"));
                        else SpiderQueenEvents.explainRematch(player);
                    }
                }
            }
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        if (home != null) nbt.setLong("QueenHome", home.toLong());
        nbt.setBoolean("ArenaBoss", arenaBoss);
        if (dungeonBoss) nbt.setBoolean("DungeonBoss", true);
        nbt.setString("QueenVariant", variant().id);
        nbt.setBoolean("SummonedQueen", isSummonedQueen());
        if (qaBoss) {
            nbt.setBoolean("QaBoss", true);
            nbt.setBoolean("QaAutomatic", qaAutomatic);
            nbt.setInteger("QaPhase", phase);
            if (qaHome != null) {
                nbt.setDouble("QaHomeX", qaHome.x);
                nbt.setDouble("QaHomeZ", qaHome.z);
            }
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        home = nbt.hasKey("QueenHome") ? BlockPos.fromLong(nbt.getLong("QueenHome")) : null;
        arenaBoss = nbt.getBoolean("ArenaBoss");
        dungeonBoss = nbt.getBoolean("DungeonBoss");
        if (dungeonBoss && hasNoGravity() && home!=null) {
            setNoGravity(false);
            setPosition(home.getX()+.5,home.getY(),home.getZ()+.5);
        }
        QueenVariant loadedVariant = QueenVariant.byId(nbt.getString("QueenVariant"));
        setVariant(loadedVariant == null ? QueenVariant.CRIMSON : loadedVariant);
        qaBoss = nbt.getBoolean("QaBoss");
        if (qaBoss) {
            arenaBoss = false;
            dungeonBoss = false;
            qaAutomatic = nbt.getBoolean("QaAutomatic");
            phase = MathHelper.clamp(nbt.getInteger("QaPhase"), 1, 3);
            if (home != null && nbt.hasKey("QaHomeX", 99) && nbt.hasKey("QaHomeZ", 99)) {
                qaHome = new Vec3d(nbt.getDouble("QaHomeX"), home.getY(), nbt.getDouble("QaHomeZ"));
            }
            enablePersistence();
        }
        dataManager.set(SUMMONED, nbt.getBoolean("SummonedQueen"));
        if (isSummonedQueen()) {
            float health = getHealth();
            prepareServant();
            setHealth(health);
            return;
        }
        if (qaBoss) {
            getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
            return;
        }
        if (isEntityAlive()) {
            getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(CONFIG.armor);
            // super.readEntityFromNBT has already restored the saved maximum and health. A wounded boss keeps both,
            // so unloading the chunk is no longer a free full heal.
            float saved = getHealth();
            double savedMax = getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).getBaseValue();
            if (saved > 0 && saved < savedMax - .01 && savedMax >= baseBossHealth()) {
                getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(savedMax);
                setHealth(Math.min(saved, getMaxHealth()));
                resumeWounds = true;
                phase = 1;
                if (getHealth() <= getMaxHealth() * thresholdRatio(2)) phase = 3;
                else if (getHealth() <= getMaxHealth() * thresholdRatio(1)) phase = 2;
            } else {
                getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(baseBossHealth());
                setHealth(getMaxHealth());
            }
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
