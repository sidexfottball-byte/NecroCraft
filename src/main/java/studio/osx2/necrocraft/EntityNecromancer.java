package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.List;

/**
 * The Necromancer Overlord: a tall armoured figure with an iron mask, a green cloak and a skull staff. Away from his
 * tower he is an animated showpiece. The one that stands on the top floor of a tower fights in three phases, and his
 * own mechanic is the Echo: he reads the past of the fighters.
 *
 * <ul>
 * <li>Echoes: a shadow follows every fighter along the path they walked a few seconds ago and bursts on touch, so
 * nobody can circle in one place or retrace their steps. An echo that reaches the Necromancer himself strikes him.</li>
 * <li>Moves: soul blasts on marked patches of floor that burst one after another, a shockwave that only hurts those
 * standing on the ground, and a call of the dead. Each kind of move has its own pause, he never fires without a break.</li>
 * <li>The bone ward: while his minions live he takes only a third of the damage.</li>
 * <li>Rituals: at 70% and 35% he stands in the middle and cannot be hurt, and he shrouds the room in echoes. He falls
 * open only when the echoes of the fighters are led through him: two strikes the first time, three the second. Every
 * strike stuns him and leaves him taking half as much damage again for a few seconds.</li>
 * </ul>
 */
public final class EntityNecromancer extends EntityCreature {
    public static final int IDLE = 0, CAST = 1, SUMMON = 2, SLAM = 3, RITUAL = 4, STUN = 5, ROAR = 6,
            CLEAVE = 7, BEAM = 8, BLINK = 9, SPIN = 10, FLOAT = 11, CROWN_RIFT = 12, CROWN_SHADOW = 13, CROWN_SEAL = 14,
            CROWN_DRAIN = 15, CROWN_CALL = 16;
    /** Lengths of the poses in ticks; they match the animations in models/blockbench/necromancer.bbmodel. */
    public static final int[] DURATION = {0, 32, 48, 24, 60, 50, 40, 28, 36, 12, 40, 40, 36, 39, 45, 84, 48};
    static final String MINION_TAG = "necrocraft.necro_minion";
    /** Health fractions at which the rituals start. */
    static final float[] RITUALS = {.70F, .35F};
    private static final DataParameter<Boolean> SHADOW = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.BOOLEAN);
    private java.util.UUID shadowTarget;
    private static final DataParameter<Integer> POSE = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> POSE_START = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> LANDING_VIS = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> RITUAL_WARD = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.BOOLEAN);

    private static final DataParameter<Integer> SOUL_TARGET = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> SOUL_PULSE = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> LAMP_WARD = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);

    private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.necrocraft.necromancer.name"),
            BossInfo.Color.PURPLE, BossInfo.Overlay.NOTCHED_6);
    private final NecromancerCrownCombat crownCombat = new NecromancerCrownCombat();
    private final NecromancerCrownSoul crownSoul = new NecromancerCrownSoul();
    private long nextMove, nextCast, nextEcho, stunnedUntil, nextBeam, nextBlink, nextSpin, nextFly, nextRitual;
    /** The flight: he hovers above the hall while steps of soul stone climb to him; the fighters must reach him and bring him down. */
    private boolean flying;
    private long flightStart;
    private float flightDamage;
    private double hoverY;
    private final List<BlockPos> steps = new ArrayList<>();
    private final List<Vec3d> bolts = new ArrayList<>();
    private long boltAt;
    /** A move that follows the current one at once, which makes the combos. */
    private int queued = IDLE;
    private final List<Vec3d> beamLines = new ArrayList<>();
    private Vec3d beamAim = new Vec3d(0, 0, 1);
    private final List<Vec3d> marks = new ArrayList<>();
    private int ritual, ward, minionCount, lastPhase = 1;
    /** Where each fighter stood every second tick, newest last. */
    private final Map<UUID, List<Vec3d>> trails = new HashMap<>();
    private final List<Echo> echoes = new ArrayList<>();
    private static final java.util.concurrent.atomic.AtomicInteger ECHO_IDS = new java.util.concurrent.atomic.AtomicInteger();

    /** A shadow that walks the path of a fighter, {@code delay} ticks behind. */
    private static final class Echo {
        final UUID owner;
        final int delay;
        final int visualId = ECHO_IDS.incrementAndGet();
        int life = 320;
        boolean readyToBreakWard;
        float heading;

        Echo(UUID owner, int delay) {
            this.owner = owner;
            this.delay = delay;
        }
    }

    public EntityNecromancer(World world) {
        super(world);
        setSize(.9F, 2.8F);
        experienceValue = 0;
        enablePersistence();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(POSE, IDLE);
        dataManager.register(SHADOW, false);
        dataManager.register(POSE_START, 0);
        dataManager.register(LANDING_VIS, 0);
        dataManager.register(RITUAL_WARD, false);
        dataManager.register(SOUL_TARGET, -1);
        dataManager.register(SOUL_PULSE, 0);
        dataManager.register(LAMP_WARD, 0);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(5, new EntityAIWatchClosest(this, EntityPlayer.class, 24F));
        tasks.addTask(6, new EntityAILookIdle(this));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(650);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.26);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.9);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
    }

    @Override protected boolean canDespawn() { return false; }

    public int pose() { return dataManager.get(POSE); }
    public int crownSoulTarget() { return dataManager.get(SOUL_TARGET); }
    public int crownSoulPulse() { return dataManager.get(SOUL_PULSE); }
    public int crownLampWard() { return dataManager.get(LAMP_WARD); }
    void setCrownSoulTarget(int value) { dataManager.set(SOUL_TARGET, value); }
    void setCrownSoulPulse(int value) { dataManager.set(SOUL_PULSE, value); }
    void setCrownLampWard(int value) { dataManager.set(LAMP_WARD, value); }

    public boolean isDiving() { return dataManager.get(LANDING_VIS) < 0; }
    public float touchdownSeconds(float partial) {
        int start = dataManager.get(LANDING_VIS);
        return start > 0 ? ((int) world.getTotalWorldTime() - start + partial) / 20F : -1;
    }

    /** Seconds the current pose has been playing, including the partial tick. */
    public float poseSeconds(float partial) {
        return Math.max(0, (int) world.getTotalWorldTime() - dataManager.get(POSE_START) + partial) / 20F;
    }

    public void play(int pose) {
        dataManager.set(POSE, pose);
        dataManager.set(POSE_START, (int) world.getTotalWorldTime());
    }

    static final String PREVIEW = "necrocraft.necromancer_preview";
    static final String PREVIEW_MANUAL = "necrocraft.necromancer_manual";
    public boolean isShadow() { return dataManager.get(SHADOW); }
    void markShadow() { dataManager.set(SHADOW, true); }
    boolean yieldsShadow() {
        return !isPreview() && getEntityData().hasKey(NecromancerTower.BOSS_TAG, Constants.NBT.TAG_LONG);
    }
    boolean isPreview() { return getEntityData().getBoolean(PREVIEW); }
    private boolean manual() { return isPreview() && getEntityData().getBoolean(PREVIEW_MANUAL); }
    private boolean fighting() { return isPreview() || getEntityData().hasKey(NecromancerTower.BOSS_TAG, Constants.NBT.TAG_LONG); }

    private void fx(int effect, double dy, float size) {
        NecromancerFx.emit(world, effect, posX, posY + dy, posZ, rotationYaw, size);
    }
    private void fxAt(int effect, Vec3d pos, float size) {
        NecromancerFx.emit(world, effect, pos.x, pos.y, pos.z, rotationYaw, size);
    }
    private void cue(String sound, float volume) { NecromancerSounds.play(world, getPosition(), sound, volume); }

    @Override protected net.minecraft.util.SoundEvent getHurtSound(DamageSource source) {
        return NecromancerSounds.event("hurt");
    }
    @Override protected net.minecraft.util.SoundEvent getDeathSound() {
        return NecromancerSounds.event("death");
    }
    @Override protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
        NecromancerSounds.play(world, pos, "step", .48F);
    }

    void removePreview(WorldServer server) {
        if (!isPreview()) return;
        String id = getUniqueID().toString();
        for (EntityLiving mob : server.getEntities(EntityLiving.class,
                e -> id.equals(e.getEntityData().getString(MINION_TAG)))) mob.setDead();
        setDead();
    }

    void playPreview(WorldServer server, EntityPlayerMP player, String move) {
        if (!isPreview()) return;
        getEntityData().setBoolean(PREVIEW_MANUAL, true);
        if (flying) {
            clearSteps(server);
            flying = false;
            landingFx = false;
            setNoGravity(false);
        }
        landingFx = false;
        dataManager.set(LANDING_VIS, 0);
        boltAt = 0;
        bolts.clear();
        marks.clear();
        setWard(0);
        echoes.clear();
        queued = IDLE;
        stunnedUntil = 0;
        face(player, 360);
        long now = server.getTotalWorldTime();
        switch (move) {
            case "cleave": startMove(server, CLEAVE, phase(), now); break;
            case "slam": startMove(server, SLAM, phase(), now); break;
            case "spin": startMove(server, SPIN, phase(), now); break;
            case "cast": startMove(server, CAST, phase(), now); break;
            case "beam": startMove(server, BEAM, phase(), now); break;
            case "blink": startMove(server, BLINK, phase(), now); break;
            case "summon": startMove(server, SUMMON, phase(), now); break;
            case "flight": startMove(server, FLOAT, phase(), now); break;
            case "crownrift": startMove(server, CROWN_RIFT, phase(), now); break;
            case "crownshadow": startMove(server, CROWN_SHADOW, phase(), now); break;
            case "crownseal": startMove(server, CROWN_SEAL, phase(), now); break;
            case "echo":
                play(IDLE);
                echoes.add(new Echo(player.getUniqueID(), 50));
                cue("echo_call", .86F);
                break;
            case "ritual":
                ritual = 0;
                beginRitual(server);
                break;
            case "roar": roar(server); break;
            case "stun":
                stunnedUntil = now + 50;
                play(STUN);
                cue("stun", 1.05F);
                fx(NecromancerFx.STUN, 2.3, 1.5F);
                break;
            case "death": attackEntityFrom(DamageSource.OUT_OF_WORLD, 100000F); break;
            default: break;
        }
    }

    private void setWard(int value) {
        ward = Math.max(0, value);
        dataManager.set(RITUAL_WARD, ward > 0);
    }

    @Override public boolean canBePushed() { return !dataManager.get(RITUAL_WARD) && super.canBePushed(); }

    @Override public void applyEntityCollision(Entity other) {
        if (dataManager.get(RITUAL_WARD) && other instanceof EntityPlayer) return;
        super.applyEntityCollision(other);
    }

    private long poseAge() { return world.getTotalWorldTime() - dataManager.get(POSE_START); }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Ritual", ritual);
        tag.setInteger("Ward", ward);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        ritual = tag.getInteger("Ritual");
        setWard(tag.getInteger("Ward"));
        setNoGravity(false);
    }

    @Override
    public void addTrackingPlayer(EntityPlayerMP player) {
        super.addTrackingPlayer(player);
        if (fighting()) bar.addPlayer(player);
    }

    @Override
    public void removeTrackingPlayer(EntityPlayerMP player) {
        super.removeTrackingPlayer(player);
        bar.removePlayer(player);
    }

    /** The ward: nothing hurts him while soul crystals stand, and his minions take most of each blow away. */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!world.isRemote && fighting() && source != DamageSource.OUT_OF_WORLD) {
            NecromancerTower.Tower crown = tower((WorldServer) world);
            if (NecromancerCrownSoul.duel(crown) && NecromancerCrownSoul.guarded(crown)) {
                cue("armored", .74F);
                return false;
            }
            if (crown != null && crown.sky() && crown.crownStage > 0 && crown.crownStage < NecromancerCrown.DUEL) {
                cue("armored", .74F);
                fx(NecromancerFx.WARD, 1.25, 1.2F);
                return false;
            }
            if (ward > 0) {
                cue("armored", .74F);
                fx(NecromancerFx.WARD, 1.25, 1.2F);
                return false;
            }
            if (minionCount > 0) amount *= .35F;
            if (world.getTotalWorldTime() < stunnedUntil) amount *= 1.5F;
        }
        boolean hurt = super.attackEntityFrom(source, amount);
        if (hurt && flying && source != DamageSource.OUT_OF_WORLD) flightDamage += amount;
        return hurt;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) {
            if (isEntityAlive()) aura();
            return;
        }
        if (!isEntityAlive()) return;
        tickTouchdown();
        int pose = pose();
        if (pose != IDLE && !(pose == FLOAT && flying) && poseAge() >= DURATION[pose] + 8 + (pose == CAST ? 10 * Math.max(0, marks.size() - 1) : 0)) {
            dataManager.set(POSE, IDLE);
            pose = IDLE;
        }
        if (Servants.ownerOf(this) != null) {
            tickShadow(pose);
        } else if (fighting()) {
            WorldServer server = (WorldServer) world;
            NecromancerTower.Tower tower = tower(server);
            if (!tickCrown(server,tower)) tickFight(server, pose());
        } else if (pose == IDLE && ticksExisted % 100 == 0) {
            // Away from a tower he shows his moves to anyone who comes close.
            EntityPlayer near = world.getNearestPlayerNotCreative(this, 18);
            if (near != null) play(new int[]{CAST, SUMMON, SLAM, CLEAVE, BEAM, BLINK, SPIN}[rand.nextInt(7)]);
        }
    }

    /** Squad orders supply the target; tower phases never run on an owned shadow. */
    private void tickShadow(int pose) {
        EntityLivingBase target = getAttackTarget();
        if (target == null || !ServantAi.isAttackable(target) || target.world != world
                || world.getEntityByID(target.getEntityId()) != target || PetOrders.order(this) == PetOrders.STAY) {
            shadowTarget = null;
            if (pose != IDLE) play(IDLE);
            return;
        }
        double distance = getDistanceSq(target);
        boolean visible = getEntitySenses().canSee(target);
        if (pose == IDLE) {
            if (!visible || distance > 12 * 12) {
                if (ticksExisted % 8 == 0) getNavigator().tryMoveToEntityLiving(target, 1.15);
                return;
            }
            getNavigator().clearPath();
            shadowTarget = target.getUniqueID();
            play(distance <= 4.5 * 4.5 ? CLEAVE : BEAM);
            return;
        }
        getNavigator().clearPath();
        if (!target.getUniqueID().equals(shadowTarget)) { play(IDLE); return; }
        long age = poseAge();
        if (pose == CLEAVE || pose == BEAM && age <= 14) face(target, 28F);
        if (pose == CLEAVE) {
            if (age == 2) cue("cleave_windup", .75F);
            if (age == 14 || age == 23) {
                float reach = age == 14 ? 4.6F : 5.2F;
                cue(age == 14 ? "cleave" : "cleave_finish", 1.02F);
                fx(NecromancerFx.SLASH, age == 14 ? 1.27 : 1.45, reach);
                if (visible && distance <= reach * reach)
                    target.attackEntityFrom(DamageSource.causeMobDamage(this), age == 14 ? 8F : 7F);
            }
        } else if (pose == BEAM) {
            if (age == 14) {
                cue("beam_charge", .85F);
                fx(NecromancerFx.BEAM_CHARGE, 2.2, 12F);
            }
            if (age == 22) {
                cue("beam_fire", .92F);
                fx(NecromancerFx.BEAM_FIRE, 2.2, 12F);
                Vec3d front = forward();
                Vec3d offset = new Vec3d(target.posX - posX, 0, target.posZ - posZ);
                double along = offset.dotProduct(front);
                if (visible && distance <= 12 * 12 && along > 0
                        && offset.subtract(front.scale(along)).lengthSquared() <= 2.25)
                    target.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 9F);
            }
        }
    }

    /** Local ambient motes keep the network clear; telegraphs and impacts are server events. */
    private void aura() {
        if (ticksExisted % 7 == 0) fx(NecromancerFx.AURA, .32, pose() == IDLE ? .65F : 1F);
    }

    // ------------------------------------------------------------------------------------------------ the fight

    @Nullable
    private EntityPlayer target() {
        EntityPlayer best = null;
        double distance = 30 * 30;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || !player.isEntityAlive() || !crownTarget(player)) continue;
            double d = getDistanceSq(player);
            if (d < distance) {
                distance = d;
                best = player;
            }
        }
        return best;
    }

    private List<EntityPlayer> fighters() {
        List<EntityPlayer> list = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities)
            if (!player.isSpectator() && player.isEntityAlive() && getDistanceSq(player) < 30 * 30 && crownTarget(player)) list.add(player);
        return list;
    }

    /** New actions may prefer a real assailant; a running action never switches actors. */
    @Nullable private EntityLivingBase actionAim;

    private java.util.function.Predicate<EntityLivingBase> combatRoom() {
        return NecromancerTower.retaliationRoom(this);
    }

    @Nullable private EntityLivingBase currentAim(@Nullable EntityLivingBase e) {
        java.util.function.Predicate<EntityLivingBase> room=combatRoom();
        return e!=null && e.isEntityAlive() && e.world==world && getDistanceSq(e)<30*30
                && (room==null || DungeonRetaliation.legal(this,e) && room.test(e)) ? e : null;
    }

    /** Preserve all original eligible player hits; add only the locked non-player aggressor. */
    private List<EntityLivingBase> combatVictims(boolean allPlayers) {
        List<EntityLivingBase> out=new ArrayList<>(allPlayers ? world.playerEntities : fighters());
        EntityLivingBase additional=currentAim(actionAim);
        if(additional!=null && !(additional instanceof EntityPlayer)) out.add(additional);
        return out;
    }

    private boolean crownTarget(EntityPlayer player) {
        if (world.isRemote || !fighting()) return true;
        NecromancerTower.Tower crown = tower((WorldServer) world);
        return crown == null || !crown.sky() || crown.crownStage < NecromancerCrown.DUEL
                || NecromancerCrown.upstairs(crown, player.getPositionVector(), 0);
    }

    private static BlockPos fightCentre(NecromancerTower.Tower tower) {
        return tower.sky() && tower.crownStage == NecromancerCrown.DUEL ? NecromancerCrown.home(tower) : tower.bossPos();
    }

    private int count(String tag) {
        String boss = getUniqueID().toString();
        return world.getEntities(Entity.class, e -> e.isEntityAlive() && boss.equals(e.getEntityData().getString(tag))).size();
    }

    @Nullable
    private NecromancerTower.Tower tower(WorldServer server) {
        return isPreview() ? null : NecromancerTower.get(server).at(BlockPos.fromLong(getEntityData().getLong(NecromancerTower.BOSS_TAG)));
    }

    private void announce(String key) {
        for (EntityPlayer player : fighters()) player.sendStatusMessage(new TextComponentTranslation(key), true);
    }

    private int phase() {
        float ratio = getHealth() / getMaxHealth();
        return ratio > RITUALS[0] ? 1 : ratio > RITUALS[1] ? 2 : 3;
    }

    private void tickFight(WorldServer server, int pose) {
        float ratio = getHealth() / getMaxHealth();
        bar.setPercent(ratio);
        int phase = phase();
        long now = server.getTotalWorldTime();
        if (ticksExisted % 10 == 0) {
            minionCount = count(MINION_TAG);
            bar.setColor(ward > 0 ? BossInfo.Color.PURPLE : minionCount > 0 && ritual < 2 ? BossInfo.Color.BLUE : phase == 3 ? BossInfo.Color.RED : BossInfo.Color.GREEN);
        }
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(phase == 3 ? .33 : .26);
        NecromancerTower.Tower crown = tower(server);
        boolean roofDuel = NecromancerCrownSoul.duel(crown);
        if (roofDuel) {
            EntityPlayer player = crownSoul.nearestFighter(server,crown,this);
            crownSoul.prepare(server,crown,player);
            if (NecromancerCrownSoul.guarded(crown)) {
                crownSoul.clearDrain(this);
                holdForSoulAction();
                setAttackTarget(null);
                bar.setColor(BossInfo.Color.BLUE);
                crownSoul.hold(server,crown,this,player);
                return;
            }
            if (pose == CROWN_DRAIN) {
                holdForSoulAction();
                long age = poseAge();
                EntityPlayer locked = crownSoul.drainingPlayer(world);
                if (locked != null) face(locked,16F);
                if (age >= DURATION[CROWN_DRAIN]) {
                    crownSoul.clearDrain(this);
                    play(IDLE);
                } else if (!crownSoul.drain(server,crown,this,age)) {
                    nextMove = Math.max(now + 34, nextMove - (DURATION[CROWN_DRAIN] - age));
                    play(IDLE);
                }
                return;
            }
        }
        tickEchoes(server, phase, now);
        EntityPlayer playerTarget = target();
        if (nextFly == 0) nextFly = now + 400;
        // Don't cut off the parkour phase if health crosses a ritual threshold mid-flight.
        if (flying) {
            setAttackTarget(playerTarget);
            tickFlight(server, playerTarget, phase, now);
            return;
        }
        if (now < stunnedUntil) {
            getNavigator().clearPath();
            if (pose != STUN && now < stunnedUntil - 6) play(STUN);
            if ((stunnedUntil - now) % 12 == 0) fx(NecromancerFx.STUN, 2.35, .9F);
            return;
        }
        if (ward > 0) {
            // The ward is a positioning puzzle. The boss holds his ground without attacking.
            getNavigator().clearPath();
            moveForward = 0;
            moveStrafing = 0;
            motionX = 0;
            motionZ = 0;
            if (pose != RITUAL) play(RITUAL);
            return;
        }
        // The vulnerable window from the last echo takes priority over the next phase.
        java.util.function.Predicate<EntityLivingBase> room=combatRoom();
        EntityLivingBase target=room==null ? playerTarget : pose==IDLE
                ? DungeonRetaliation.prefer(this,playerTarget,e -> room.test(e)&&getDistanceSq(e)<30*30)
                : currentAim(actionAim);
        if(getAttackTarget()!=target) setAttackTarget(target);
        boolean lower = crown != null && crown.sky() && crown.crownStage == 0;
        boolean threshold = lower && getHealth() <= getMaxHealth() * RITUALS[0] + .02F;
        if (lower && playerTarget != null && pose == IDLE && (threshold || now >= nextFly && now >= nextMove)) {
            startCrown(server, crown, now);
            return;
        }
        if (!threshold && !manual() && now >= nextRitual && ritual < RITUALS.length && ratio <= RITUALS[ritual]) {
            beginRitual(server);
            return;
        }
        if (!manual() && phase == 3 && lastPhase < 3) {
            lastPhase = phase;
            roar(server);
            return;
        }
        if (pose == IDLE) {
            if (target == null || manual() && queued == IDLE) {
                getNavigator().clearPath();
                return;
            }
            NecromancerTower.Tower tower = tower(server);
            BlockPos middle = tower == null ? getPosition() : fightCentre(tower);
            double fromMiddle = (posX - middle.getX() - .5) * (posX - middle.getX() - .5) + (posZ - middle.getZ() - .5) * (posZ - middle.getZ() - .5);
            double distance = Math.sqrt(getDistanceSq(target));
            face(target, 18F);
            if (fromMiddle > 13 * 13) {
                getNavigator().tryMoveToXYZ(middle.getX() + .5, middle.getY(), middle.getZ() + .5, 1.1);
            } else if (distance > 3.4) {
                // The king walks down his prey instead of waiting for it.
                getNavigator().tryMoveToEntityLiving(target, phase == 3 ? 1.35 : phase == 2 ? 1.2 : 1.05);
            } else {
                getNavigator().clearPath();
            }
            if (queued != IDLE) {
                int next = queued;
                queued = IDLE;
                actionAim=target;
                startMove(server, next, phase, now);
            } else if (now >= nextMove) {
                if (roofDuel) {
                    EntityPlayer player = crownSoul.nearestFighter(server,crown,this);
                    if (player != null && crownSoul.shouldCall(crown,server,this,player)) {
                        beginSoulAction(now);
                        crownSoul.call(server,crown,this);
                        return;
                    }
                    EntityPlayer drainAim=target instanceof EntityPlayer
                            ? (DungeonRetaliation.recent(this,e -> e==target)!=null ? (EntityPlayer)target : player) : null;
                    if (drainAim != null && crownSoul.canDrain(server,crown,this,drainAim,now)) {
                        beginSoulAction(now);
                        face(drainAim,32F);
                        crownSoul.startDrain(server,this,drainAim,now);
                        nextMove = now + DURATION[CROWN_DRAIN] + 30;
                        return;
                    }
                    crownSoul.noteOriginalMove();
                }
                int next = roofDuel ? crownCombat.choose() : chooseMove(phase, now, distance);
                if (next == IDLE) nextMove = now + 8;
                else {
                    actionAim=target;
                    startMove(server, next, phase, now);
                }
            }
            return;
        }
        getNavigator().clearPath();
        long age = poseAge();
        if (target != null && facing(pose, age)) face(target, 32F);
        if (pose == CAST) cast(server, target, phase, age);
        else if (pose == SLAM) slam(server, phase, age);
        else if (pose == SUMMON && age == 28) summon(server, target, phase);
        else if (pose == CLEAVE) cleave(server, target, phase, age);
        else if (pose == BEAM) beam(server, target, phase, age);
        else if (pose == BLINK) blink(server, target, age);
        else if (pose == SPIN) spin(server, phase, age);
        else if (NecromancerCrownCombat.isCrown(pose)) crownCombat.tick(server,this,crown,combatVictims(false),pose,age);
    }

    /** Hold the palm or protective stance, rather than sliding while an old chase expires. */
    private void holdForSoulAction() {
        getNavigator().clearPath();
        moveForward = moveStrafing = 0;
        motionX = motionZ = 0;
    }

    private void beginSoulAction(long now) {
        holdForSoulAction();
        echoes.clear();
        trails.clear();
        marks.clear();
        beamLines.clear();
        bolts.clear();
        boltAt = 0;
        nextEcho = Math.max(nextEcho, now + 112);
    }

    // ------------------------------------------------------------------------------------------------ choosing moves

    private static boolean facing(int pose, long age) {
        switch (pose) {
            case CAST: return age < 24;
            case SUMMON: return age < 26;
            case SLAM: return age < 10;
            case CLEAVE: return age < 10 || age >= 14 && age < 18;
            case BEAM: return age < 14;
            case BLINK: return age >= 10;
            case CROWN_RIFT: case CROWN_SHADOW: case CROWN_SEAL: return age < 8;
            default: return false;
        }
    }

    /** Turns him towards a fighter, a little every tick so that the turn reads as a movement and not a snap. */
    private void face(EntityLivingBase target, float limit) {
        float want = (float) (MathHelper.atan2(target.posZ - posZ, target.posX - posX) * 180 / Math.PI) - 90F;
        float turn = MathHelper.clamp(MathHelper.wrapDegrees(want - rotationYaw), -limit, limit);
        rotationYaw += turn;
        rotationYawHead = rotationYaw;
        renderYawOffset = rotationYaw;
    }

    private Vec3d forward() {
        float r = rotationYaw * .017453292F;
        return new Vec3d(-MathHelper.sin(r), 0, MathHelper.cos(r));
    }

    /** Close up he cuts and spins, at range he blinks, fires beams and casts, and he calls the dead when there are few. */
    private int chooseMove(int phase, long now, double distance) {
        int limit = phase == 1 ? 3 : phase == 2 ? 5 : 7;
        boolean summonOk = phase >= 2 && minionCount < limit;
        List<Integer> bag = new ArrayList<>();
        if (distance < 5.2) {
            for (int i = 0; i < 5; i++) bag.add(CLEAVE);
            for (int i = 0; i < 2; i++) bag.add(SLAM);
            if (now >= nextFly) for (int i = 0; i < 3; i++) bag.add(FLOAT);
            if (phase >= 2 && now >= nextSpin) for (int i = 0; i < 4; i++) bag.add(SPIN);
        } else {
            if (now >= nextBlink) for (int i = 0; i < 5; i++) bag.add(BLINK);
            if (now >= nextBeam) for (int i = 0; i < 3; i++) bag.add(BEAM);
            if (now >= nextCast) for (int i = 0; i < 3; i++) bag.add(CAST);
            if (summonOk) for (int i = 0; i < 2; i++) bag.add(SUMMON);
            if (distance < 8) bag.add(SLAM);
            if (now >= nextFly) for (int i = 0; i < 4; i++) bag.add(FLOAT);
        }
        return bag.isEmpty() ? IDLE : bag.get(rand.nextInt(bag.size()));
    }

    private void startMove(WorldServer server, int move, int phase, long now) {
        if (move == FLOAT) {
            actionAim=null;
            takeOff(server, phase, now);
            return;
        }
        play(move);
        marks.clear();
        beamLines.clear();
        int p = phase - 1;
        if (move == CAST) nextCast = now + DURATION[CAST] + new int[]{150, 120, 90}[p];
        if (move == BEAM) nextBeam = now + DURATION[BEAM] + new int[]{150, 110, 80}[p];
        if (move == BLINK) nextBlink = now + DURATION[BLINK] + new int[]{190, 140, 100}[p];
        if (move == SPIN) nextSpin = now + DURATION[SPIN] + new int[]{240, 180, 130}[p];
        if (NecromancerCrownCombat.isCrown(move)) {
            crownCombat.charge(server,this,move);
            nextMove = now + DURATION[move] + 30;
        } else nextMove = now + DURATION[move] + new int[]{30, 18, 8}[p];
        if (move == CAST || move == SUMMON || move == BEAM) {
            cue(move == BEAM ? "beam_focus" : "cast_charge", .95F);
            Vec3d f = forward().scale(.62);
            fxAt(NecromancerFx.CAST_CHARGE, new Vec3d(posX + f.x, posY + 2.0, posZ + f.z),
                    move == BEAM ? 1.35F : move == SUMMON ? .9F : 1F);
        }
    }

    // ------------------------------------------------------------------------------------------------ the flight

    private static final int STEP_COUNT = 9;
    private BlockPos flightMiddle = BlockPos.ORIGIN;
    private double flightAngle;
    private final java.util.Set<BlockPos> ownedSteps = new java.util.HashSet<>();
    private boolean landingFx;
    private void startCrown(WorldServer server, NecromancerTower.Tower tower, long now) {
        BlockPos at = tower.bossPos();
        setPositionAndUpdate(at.getX()+.5, at.getY(), at.getZ()+.5);
        getNavigator().clearPath();
        setAttackTarget(null);
        motionX = motionY = motionZ = 0;
        marks.clear();
        beamLines.clear();
        echoes.clear();
        trails.clear();
        bolts.clear();
        boltAt = 0;
        queued = IDLE;
        flying = true;
        landingFx = false;
        setNoGravity(true);
        dataManager.set(LANDING_VIS, 0);
        play(FLOAT);
        cue("flight_start", 1.18F);
        fx(NecromancerFx.FLIGHT, .12, 3.6F);
        announce("necrocraft.tower.crown_rise");
        NecromancerCrown.start(server,tower,now);
    }

    private boolean tickCrown(WorldServer server, @Nullable NecromancerTower.Tower tower) {
        if (tower == null || !tower.sky() || tower.crownStage == 0) return false;
        long now = server.getTotalWorldTime();
        BlockPos home = NecromancerCrown.home(tower);
        if (tower.crownStage == NecromancerCrown.DUEL) {
            // The original fight continues, without restarting its climb. A knocked-off boss returns to the arena.
            nextFly = Long.MAX_VALUE;
            if (posY < home.getY() - 1) {
                fx(NecromancerFx.BLINK_OUT, .05, 1.05F);
                setPositionAndUpdate(home.getX()+.5,home.getY(),home.getZ()+.5);
                motionX = motionY = motionZ = 0;
                fallDistance = 0;
                fx(NecromancerFx.BLINK_IN, .05, 1.05F);
            }
            return false;
        }
        getNavigator().clearPath();
        setAttackTarget(null);
        motionX = motionY = motionZ = 0;
        moveForward = moveStrafing = 0;
        fallDistance = 0;
        if (tower.crownStage == NecromancerCrown.RISING) {
            int age = (int)Math.max(0, Math.min(180L, now - tower.crownStart));
            boolean ready = NecromancerCrown.grow(server,tower,age);
            flying = true;
            if (pose() != FLOAT) play(FLOAT);
            setNoGravity(true);
            Vec3d aim = NecromancerCrown.flight(tower, ready ? age : Math.min(age,69));
            setPosition(aim.x,aim.y,aim.z);
            EntityPlayer player = target();
            if (player != null) face(player,12F);
            if (now % 12 == 0) fx(NecromancerFx.FLIGHT, .13, 1.35F);
            if (ready && age >= NecromancerCrown.LAND_AT) {
                tower.crownStage = NecromancerCrown.WAITING;
                flying = false;
                setNoGravity(false);
                setPositionAndUpdate(home.getX()+.5, home.getY(), home.getZ()+.5);
                play(STUN);
                dataManager.set(LANDING_VIS, (int) now);
                cue("landing", 1.03F);
                fx(NecromancerFx.LAND, .03, 3.1F);
                announce("necrocraft.tower.crown_wait");
                NecromancerTower.get(server).markDirty();
            }
            return true;
        }
        if (getDistanceSq(home.getX()+.5, home.getY(), home.getZ()+.5) > 1.0) {
            setNoGravity(false);
            setPositionAndUpdate(home.getX()+.5, home.getY(), home.getZ()+.5);
        }
        long waitAge = now - tower.crownStart - NecromancerCrown.LAND_AT;
        if (waitAge >= 12 && pose() != IDLE) play(IDLE);
        EntityPlayer player = target();
        if (player != null) face(player,8F);
        if (waitAge >= 12) {
            for (EntityPlayer fighter : fighters()) {
                if (!NecromancerCrown.arrived(tower,fighter)) continue;
                tower.crownStage = NecromancerCrown.DUEL;
                nextMove = now + 22;
                nextEcho = now + 72;
                nextFly = Long.MAX_VALUE;
                nextRitual = Math.max(nextRitual, now + 28);
                setAttackTarget(fighter);
                play(IDLE);
                announce("necrocraft.tower.crown_duel");
                NecromancerTower.get(server).markDirty();
                break;
            }
        }
        return true;
    }

    private void tickTouchdown() {
        if (landingFx && (onGround || isInWater() || isInLava())) {
            landingFx = false;
            dataManager.set(LANDING_VIS, (int) world.getTotalWorldTime());
            cue("landing", 1.18F);
            fx(NecromancerFx.LAND, .03, 4.7F);
        }
    }

    /** Where step {@code i} of the stair stands: a spiral round the middle that climbs a block at a time and tightens towards him. */
    private BlockPos stepPos(int i) {
        double angle = flightAngle + i * 2 * Math.PI / STEP_COUNT, radius = 5.4 - i * .36;
        return flightMiddle.add((int) Math.round(Math.cos(angle) * radius), i, (int) Math.round(Math.sin(angle) * radius));
    }

    /** He rises above the hall and soul stone climbs to him; while he floats he is open to blows but rains bolts on the fighters. */
    private void takeOff(WorldServer server, int phase, long now) {
        NecromancerTower.Tower tower = tower(server);
        if (tower != null && tower.sky() && tower.crownStage == 0) {
            startCrown(server,tower,now);
            return;
        }
        flightMiddle = tower == null ? getPosition() : tower.bossPos();
        flightAngle = rand.nextDouble() * Math.PI * 2;
        setPositionAndUpdate(flightMiddle.getX() + .5, flightMiddle.getY(), flightMiddle.getZ() + .5);
        getNavigator().clearPath();
        queued = IDLE;
        flying = true;
        flightStart = now;
        flightDamage = 0;
        hoverY = flightMiddle.getY() + 8;
        bolts.clear();
        boltAt = 0;
        setNoGravity(true);
        play(FLOAT);
        landingFx = false;
        dataManager.set(LANDING_VIS, 0);
        cue("flight_start", 1.18F);
        fx(NecromancerFx.FLIGHT, .12, 3.6F);
        announce("necrocraft.tower.boss_fly");
        for (EntityPlayer player : fighters()) {
            Vec3d push = new Vec3d(player.posX - posX, 0, player.posZ - posZ);
            if (push.lengthSquared() > 9) continue;
            push = push.lengthSquared() < .01 ? new Vec3d(1, 0, 0) : push.normalize();
            player.motionX = push.x * 1.0;
            player.motionZ = push.z * 1.0;
            player.motionY = .4;
            player.velocityChanged = true;
        }
    }

    private void tickFlight(WorldServer server, @Nullable EntityPlayer target, int phase, long now) {
        long age = now - flightStart;
        getNavigator().clearPath();
        motionX = 0;
        motionZ = 0;
        motionY = posY < hoverY ? Math.min(.32, hoverY - posY + .05) : 0;
        fallDistance = 0;
        if (target != null) face(target, 14F);
        // Soul stone grows out of the floor, one step every four ticks, and shines.
        if (age % 4 == 0 && steps.size() < STEP_COUNT) {
            BlockPos pos = stepPos(steps.size());
            if (world.isAirBlock(pos)) {
                if (world.setBlockState(pos, NecromancerStep.BLOCK.getDefaultState())) {
                    ownedSteps.add(pos);
                    fxAt(NecromancerFx.STEP, new Vec3d(pos.getX() + .5, pos.getY() + 1.08, pos.getZ() + .5), .7F);
                    NecromancerSounds.play(world, pos, "flight_step", .76F, .78F + steps.size() * .055F);
                }
            }
            steps.add(pos);
        }
        if (age % 14 == 0) fx(NecromancerFx.FLIGHT, .18, 1.32F);
        // Bolts: marks appear under the fighters and burst 1.1 seconds later; a blow from one throws the fighter off the stair.
        if (age >= 50 && boltAt == 0 && age % 56 == 50) {
            for (EntityPlayer player : fighters()) {
                bolts.add(player.getPositionVector());
                if (phase == 3) {
                    double a = rand.nextDouble() * Math.PI * 2;
                    bolts.add(player.getPositionVector().addVector(Math.cos(a) * 3, 0, Math.sin(a) * 3));
                }
            }
            boltAt = now + 22;
            cue("bolt_charge", 1.12F);
            for (Vec3d mark : bolts) fxAt(NecromancerFx.BOLT_MARK, mark.addVector(0, .05, 0), 2.3F);
        }
        if (boltAt != 0) {
            if (now >= boltAt) {
                for (Vec3d mark : bolts) {
                    NecromancerSounds.play(world, new BlockPos(mark), "bolt_hit", 1.05F);
                    fxAt(NecromancerFx.BOLT_HIT, mark, 12F);
                    for (EntityPlayer player : fighters()) {
                        double dx = player.posX - mark.x, dz = player.posZ - mark.z;
                        if (dx * dx + dz * dz > 2.3 * 2.3 || Math.abs(player.posY - mark.y) > 2.5) continue;
                        player.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 5F + phase);
                        Vec3d out = new Vec3d(dx, 0, dz);
                        out = out.lengthSquared() < .01 ? new Vec3d(1, 0, 0) : out.normalize();
                        player.motionX = out.x * .7;
                        player.motionZ = out.z * .7;
                        player.motionY = .3;
                        player.velocityChanged = true;
                    }
                }
                bolts.clear();
                boltAt = 0;
            }
        }
        boolean brought = flightDamage >= 28F + 6F * phase;
        if (brought || age >= 400 || fighters().isEmpty()) land(server, phase, now, brought);
    }

    /** He drops. Brought down by the fighters he lies stunned and takes more damage; if he is left up there he dives and the hall shakes. */
    private void land(WorldServer server, int phase, long now, boolean brought) {
        flying = false;
        setNoGravity(false);
        bolts.clear();
        boltAt = 0;
        clearSteps(server);
        nextFly = now + new int[]{700, 560, 440}[phase - 1];
        for (EntityPlayer player : fighters()) player.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 90, 4, false, false));
        landingFx = true;
        dataManager.set(LANDING_VIS, -1);
        fx(NecromancerFx.DESCENT, .3, 1.5F);
        motionY = -1.2;
        if (brought) {
            stunnedUntil = now + 90;
            announce("necrocraft.tower.boss_fly_down");
            play(STUN);
        } else {
            nextMove = now + 40;
            play(SLAM);
        }
    }

    private void clearSteps(WorldServer server) {
        for (BlockPos pos : ownedSteps) {
            if (world.getBlockState(pos).getBlock() != NecromancerStep.BLOCK) continue;
            world.setBlockToAir(pos);
            fxAt(NecromancerFx.STEP, new Vec3d(pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5), .43F);
        }
        ownedSteps.clear();
        steps.clear();
    }

    @Override
    public void setDead() {
        if (!world.isRemote && !steps.isEmpty()) clearSteps((WorldServer) world);
        super.setDead();
    }
    // ------------------------------------------------------------------------------------------------ the echoes

    /** Records the fighters, moves their echoes, bursts the ones that touch and calls new ones. */
    private void tickEchoes(WorldServer server, int phase, long now) {
        List<EntityPlayer> fighters = fighters();
        if (ticksExisted % 2 == 0) {
            for (EntityPlayer player : fighters) {
                List<Vec3d> trail = trails.computeIfAbsent(player.getUniqueID(), id -> new ArrayList<>());
                trail.add(player.getPositionVector());
                while (trail.size() > 170) trail.remove(0);
            }
        }
        if (fighters.isEmpty()) {
            trails.clear();
            echoes.clear();
            return;
        }
        if ((!manual() || ward > 0) && now >= nextEcho) {
            int before = echoes.size();
            int calls = ward > 0 ? fighters.size() : phase == 3 ? 2 : 1;
            for (int i = 0; i < calls && echoes.size() < 6; i++) {
                EntityPlayer owner = ward > 0 ? fighters.get(i) : fighters.get(rand.nextInt(fighters.size()));
                if (ward > 0 && echoes.stream().anyMatch(e -> e.owner.equals(owner.getUniqueID()))) continue;
                echoes.add(new Echo(owner.getUniqueID(), ward > 0 ? 44 : rand.nextBoolean() ? 50 : 76));
            }
            nextEcho = now + (ward > 0 ? 56 : phase == 1 ? 260 : phase == 2 ? 200 : 150);
            if (echoes.size() > before) cue("echo_call", .86F);
        }
        for (int i = echoes.size() - 1; i >= 0; i--) {
            // A strike or a burst can end the ritual and clear the whole list in the middle of the walk.
            if (i >= echoes.size()) continue;
            Echo echo = echoes.get(i);
            List<Vec3d> trail = trails.get(echo.owner);
            int index = trail == null ? -1 : trail.size() - 1 - echo.delay / 2;
            boolean ownerPresent = fighters.stream().anyMatch(f -> f.getUniqueID().equals(echo.owner));
            if (--echo.life <= 0 || !ownerPresent) {
                echoes.remove(i);
                if (ward > 0) nextEcho = Math.min(nextEcho, now + 24);
                continue;
            }
            if (index < 0) continue; // Wait for enough history if the fighter just entered.
            Vec3d at = trail.get(index);
            if ((ticksExisted + echo.visualId) % 3 == 0) {
                Vec3d ahead = trail.get(Math.min(index + 1, trail.size() - 1));
                double dx = ahead.x - at.x, dz = ahead.z - at.z;
                if (dx * dx + dz * dz > .0009) echo.heading = (float) Math.toDegrees(Math.atan2(-dx, dz));
                NecromancerFx.emitTracked(world, NecromancerFx.ECHO, at.x, at.y, at.z,
                        echo.heading, .96F, echo.visualId, now - (ticksExisted & 1));
                if ((ticksExisted + echo.visualId) % 6 == 0) {
                    Vec3d path = trail.get(Math.min(index + 5, trail.size() - 1));
                    fxAt(NecromancerFx.ECHO_TRAIL, path.addVector(0, .06, 0), ward > 0 ? .54F : .43F);
                }
            }
            double bx = at.x - posX, bz = at.z - posZ;
            double radiusSq = bx * bx + bz * bz;
            boolean sameFloor = Math.abs(at.y - posY) < 3;
            if (radiusSq > 2.8 * 2.8 || !sameFloor) echo.readyToBreakWard = true;
            if (sameFloor && (ward > 0 ? echo.readyToBreakWard && radiusSq <= 2.55 * 2.55 : radiusSq <= 1.9 * 1.9)) {
                echoes.remove(i);
                fxAt(NecromancerFx.ECHO_BURST, at, .86F);
                if (ward > 0) nextEcho = Math.min(nextEcho, now + 24);
                echoStruck(server);
                continue;
            }
            // Let the player run through the marked landing area without body-blocking their own echo.
            if (ward > 0 && sameFloor && radiusSq <= 2.8 * 2.8) continue;
            boolean burst = false;
            for (EntityPlayer player : fighters) {
                double dx = player.posX - at.x, dz = player.posZ - at.z;
                if (dx * dx + dz * dz > 1.3 * 1.3 || Math.abs(player.posY - at.y) > 2) continue;
                // In the positioning phase, a bad route still hurts but cannot throw the player away.
                player.attackEntityFrom(ward > 0 ? DamageSource.MAGIC : DamageSource.causeMobDamage(this).setMagicDamage(), 5F + phase * 1.5F);
                player.addPotionEffect(new PotionEffect(MobEffects.WITHER, 50, 0, false, false));
                burst = true;
            }
            if (burst) {
                NecromancerSounds.play(world, new BlockPos(at), "echo_burst", .92F);
                fxAt(NecromancerFx.ECHO_BURST, at, 1.3F);
                // The blow can start a ritual or end the fight (thorns, a servant, a death), which empties the list under us.
                echoes.remove(echo);
                if (ward > 0) nextEcho = Math.min(nextEcho, now + 24);
            }
        }
    }

    /** An echo reached him: he reels, takes a slice of his health and for a while takes more damage from every blow. */
    private void echoStruck(WorldServer server) {
        queued = IDLE;
        stunnedUntil = server.getTotalWorldTime() + 60;
        hurtResistantTime = 0;
        super.attackEntityFrom(DamageSource.OUT_OF_WORLD, getMaxHealth() * .035F);
        cue("stun", 1.05F);
        fx(NecromancerFx.STUN, 2.3, 1.5F);
        if (ward > 0) {
            setWard(ward - 1);
            if (ward == 0) {
                echoes.clear();
                nextRitual = server.getTotalWorldTime() + 100;
                nextEcho = Math.max(nextEcho, nextRitual);
                announce("necrocraft.tower.boss_ritual_done");
            } else announce("necrocraft.tower.boss_ritual_hit");
        }
    }

    private void cast(WorldServer server, @Nullable EntityLivingBase target, int phase, long age) {
        int patches = phase + 1;
        if (age == 10 && target != null) {
            marks.add(target.getPositionVector());
            List<EntityPlayer> others = fighters();
            for (int i = 1; i < patches; i++) {
                // Extra patches fall near the other fighters or, when alone, around the target.
                Vec3d around = others.isEmpty() ? target.getPositionVector() : others.get(rand.nextInt(others.size())).getPositionVector();
                double a = rand.nextDouble() * Math.PI * 2;
                marks.add(around.addVector(Math.cos(a) * 3.6, 0, Math.sin(a) * 3.6));
            }
        }
        if (age == 10) for (int m = 0; m < marks.size(); m++) {
            Vec3d mark = marks.get(m);
            NecromancerFx.emit(world, NecromancerFx.CAST_MARK, mark.x, mark.y + .045, mark.z,
                    rotationYaw, 2.45F, 18 + 10 * m);
        }
        // The patches burst one after another, ten ticks apart, so that each blast can be read and dodged on its own.
        for (int m = 0; m < marks.size(); m++) {
            if (age != 28 + 10L * m) continue;
            Vec3d mark = marks.get(m);
            NecromancerSounds.play(world, new BlockPos(mark), "cast_burst", .98F);
            fxAt(NecromancerFx.CAST_BURST, mark, 2.5F);
            for (EntityLivingBase player : combatVictims(true)) {
                if (player instanceof EntityPlayer && ((EntityPlayer)player).isSpectator()) continue;
                double dx = player.posX - mark.x, dz = player.posZ - mark.z;
                if (dx * dx + dz * dz <= 2.5 * 2.5 && Math.abs(player.posY - mark.y) < 2.5) {
                    player.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 6F + phase);
                    player.addPotionEffect(new PotionEffect(MobEffects.WITHER, 60, 0, false, false));
                }
            }
        }
    }
    private void slam(WorldServer server, int phase, long age) {
        if (age == 14) {
            if (phase == 3 && rand.nextInt(3) > 0) queued = CLEAVE;
            cue("slam", 1.26F);
            fx(NecromancerFx.SHOCKWAVE, .05, 9.5F);
            for (EntityLivingBase player : combatVictims(true)) {
                if (player instanceof EntityPlayer && ((EntityPlayer)player).isSpectator()) continue;
                double dx = player.posX - posX, dz = player.posZ - posZ;
                if (dx * dx + dz * dz > 9.5 * 9.5 || Math.abs(player.posY - posY) > 2.5 || !player.onGround) continue;
                player.attackEntityFrom(DamageSource.causeMobDamage(this), 7F + phase);
                Vec3d push = new Vec3d(dx, 0, dz).normalize();
                player.motionX = push.x * 1.2;
                player.motionZ = push.z * 1.2;
                player.motionY = .5;
                player.velocityChanged = true;
            }
        }
    }

    /** Fighters inside a cone in front of him (or all round when {@code halfAngle} is 180). */
    private void sweep(WorldServer server, double range, double halfAngle, float damage, double push, int wither) {
        Vec3d front = forward();
        double least = Math.cos(Math.toRadians(halfAngle));
        for (EntityLivingBase player : combatVictims(false)) {
            double dx = player.posX - posX, dz = player.posZ - posZ, d = Math.sqrt(dx * dx + dz * dz);
            if (d > range + .4 || Math.abs(player.posY - posY) > 2.6) continue;
            if (d > 1 && halfAngle < 180 && (front.x * dx + front.z * dz) / d < least) continue;
            player.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
            Vec3d away = d < .01 ? front : new Vec3d(dx / d, 0, dz / d);
            player.motionX = away.x * push;
            player.motionZ = away.z * push;
            player.motionY = .32;
            player.velocityChanged = true;
            if (wither > 0) player.addPotionEffect(new PotionEffect(MobEffects.WITHER, wither, 0, false, false));
        }
    }

    /** Close combat: a lunging cut, and from the second phase a backhand that follows it at once. */
    private void cleave(WorldServer server, @Nullable EntityLivingBase target, int phase, long age) {
        if (age == 2) cue("cleave_windup", .75F);
        if (age == 9 && target != null && getDistanceSq(target) > 6) {
            // The first cut comes with a stride, so that stepping back one pace does not dodge it.
            Vec3d f = forward();
            motionX = f.x * .75;
            motionZ = f.z * .75;
            velocityChanged = true;
        }
        if (age == 14) {
            cue("cleave", 1.12F);
            fx(NecromancerFx.SLASH, 1.27, 4.6F);
            sweep(server, 4.6, 75, 7F + phase * 1.5F, .9, 0);
        }
        if (age == 23) {
            cue("cleave_finish", 1.17F);
            fx(NecromancerFx.SLASH, 1.45, 5.2F);
            sweep(server, 5.2, 90, 6F + phase * 1.2F, 1.3, phase == 3 ? 40 : 0);
            if (phase == 3 && rand.nextInt(3) == 0) queued = SLAM;
        }
    }

    /** A whirlwind of the sword: three hits round him. The way out is away from him, not along the floor. */
    private void spin(WorldServer server, int phase, long age) {
        if (age == 4) cue("spin_windup", .95F);
        if (age == 16 || age == 22 || age == 28) {
            NecromancerSounds.play(world, getPosition(), "spin", 1.05F, .86F + (age - 16) * .022F);
            fx(NecromancerFx.SPIN, 1.02 + (age - 16) * .034, 5.15F);
            sweep(server, 5, 180, 4F + phase * 1.5F, age == 28 ? 1.3 : .35, 0);
        }
    }

    /**
     * The soul beam. The beam you see is the one in the model (fx_beam: a charged orb in his hand, a spinning sigil, then
     * a column of soul fire along the way he faces), so it is the same line that cuts. He tracks the target until 0.7 s,
     * then the line is locked; at 1.1 s it fires. In the last phase a second beam follows at once.
     */
    private void beam(WorldServer server, @Nullable EntityLivingBase target, int phase, long age) {
        Vec3d front = forward();
        Vec3d origin = new Vec3d(posX, posY + 2.2, posZ);
        if (age == 14) {
            cue("beam_charge", 1.03F);
            fx(NecromancerFx.BEAM_CHARGE, 2.2, 27F);
        }
        if (age == 22) {
            cue("beam_fire", 1.18F);
            fx(NecromancerFx.BEAM_FIRE, 2.2, 27F);
            for (EntityLivingBase player : combatVictims(false)) {
                Vec3d p = new Vec3d(player.posX, player.posY + .9, player.posZ).subtract(origin);
                double along = p.dotProduct(front);
                if (along < 0 || along > 27) continue;
                if (p.subtract(front.scale(along)).lengthVector() > 1.5) continue;
                player.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 8F + phase * 1.5F);
                player.addPotionEffect(new PotionEffect(MobEffects.WITHER, 80, 0, false, false));
            }
            if (phase == 3 && rand.nextInt(2) == 0) queued = BEAM;
        }
    }
    /** He falls to shadow and steps out behind the target, and the cut follows at once. */
    private void blink(WorldServer server, @Nullable EntityLivingBase target, long age) {
        if (age == 5) {
            cue("blink_out", 1F);
            fx(NecromancerFx.BLINK_OUT, .05, 1.25F);
        }
        if (age == 7 && target != null) {
            NecromancerTower.Tower tower = tower(server);
            BlockPos middle = tower == null ? getPosition() : fightCentre(tower);
            Vec3d look = target.getLookVec();
            Vec3d flat = new Vec3d(look.x, 0, look.z);
            flat = flat.lengthSquared() < .01 ? new Vec3d(0, 0, 1) : flat.normalize();
            for (double[] c : new double[][]{{-2.6, 0}, {-2.6, 1.8}, {-2.6, -1.8}, {2.6, 0}, {0, 2.6}, {0, -2.6}}) {
                // c = (behind, aside) relative to where the target looks.
                double x = target.posX + flat.x * c[0] - flat.z * c[1], z = target.posZ + flat.z * c[0] + flat.x * c[1];
                double fromMiddle = (x - middle.getX() - .5) * (x - middle.getX() - .5) + (z - middle.getZ() - .5) * (z - middle.getZ() - .5);
                AxisAlignedBB box = new AxisAlignedBB(x - .45, target.posY + .05, z - .45, x + .45, target.posY + 2.75, z + .45);
                if (fromMiddle > 14 * 14 || !world.getCollisionBoxes(this, box).isEmpty()) continue;
                if (tower != null && tower.sky() && tower.crownStage == NecromancerCrown.DUEL
                        && !NecromancerCrown.upstairs(tower, new Vec3d(x,target.posY,z), 1.05)) continue;
                setPositionAndUpdate(x, target.posY, z);
                break;
            }
            face(target, 180F);
            queued = CLEAVE;
        }
        if (age == 10) {
            cue("blink_in", 1F);
            fx(NecromancerFx.BLINK_IN, .05, 1.25F);
        }
    }

    private void summon(WorldServer server, @Nullable EntityLivingBase target, int phase) {
        int count = phase + 1;
        for (int i = 0; i < count; i++) {
            double a = i * 2 * Math.PI / count + rand.nextDouble();
            EntityLiving minion = i % 2 == 0 ? new EntitySkeleton(world) : new EntityZombie(world);
            minion.setPosition(posX + Math.cos(a) * 3, posY, posZ + Math.sin(a) * 3);
            minion.enablePersistence();
            minion.getEntityData().setString(MINION_TAG, getUniqueID().toString());
            if (minion instanceof EntitySkeleton) minion.onInitialSpawn(world.getDifficultyForLocation(getPosition()), null);
            if (server.spawnEntity(minion)) {
                minion.setAttackTarget(target);
                fxAt(NecromancerFx.SUMMON, minion.getPositionVector().addVector(0, .04, 0), 1.15F);
            }
        }
        cue("summon", 1.06F);
    }

    /** He steps to the middle of the hall and cannot be hurt until the echoes of the fighters have been led through him. */
    private void beginRitual(WorldServer server) {
        ritual++;
        queued = IDLE;
        NecromancerTower.Tower tower = tower(server);
        BlockPos middle = tower == null ? getPosition() : fightCentre(tower);
        setPositionAndUpdate(middle.getX() + .5, middle.getY(), middle.getZ() + .5);
        getNavigator().clearPath();
        play(RITUAL);
        marks.clear();
        echoes.clear();
        nextMove = server.getTotalWorldTime() + DURATION[RITUAL] + 30;
        nextEcho = server.getTotalWorldTime() + 24;
        setWard(ritual == 1 ? 2 : 3);
        cue("ritual", 1.12F);
        fx(NecromancerFx.RITUAL, .045, 4.2F);
        announce("necrocraft.tower.boss_ritual");
        // No knockback here: the player needs to be able to cross the boss's position.
    }

    /** The last phase begins with a roar that throws the fighters back. */
    private void roar(WorldServer server) {
        queued = IDLE;
        play(ROAR);
        getNavigator().clearPath();
        marks.clear();
        nextMove = server.getTotalWorldTime() + DURATION[ROAR] + 20;
        cue("roar", 1.18F);
        fx(NecromancerFx.ROAR, .1, 8F);
        announce("necrocraft.tower.boss_roar");
        for (EntityPlayer player : fighters()) {
            Vec3d push = new Vec3d(player.posX - posX, 0, player.posZ - posZ);
            if (push.lengthSquared() > 144) continue;
            push = push.lengthSquared() < .01 ? new Vec3d(1, 0, 0) : push.normalize();
            player.motionX = push.x * 1.3;
            player.motionZ = push.z * 1.3;
            player.motionY = .55;
            player.velocityChanged = true;
            player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 40, 1, false, false));
        }
    }

    @Override
    public void onDeath(DamageSource source) {
        if (!world.isRemote && !steps.isEmpty()) clearSteps((WorldServer) world);
        flying = false;
        setNoGravity(false);
        boolean tower = fighting() && !world.isRemote && !dead;
        if (!world.isRemote) fx(NecromancerFx.DEATH, .08, 2.5F);
        super.onDeath(source);
        if (!tower || !dead) return;
        WorldServer server = (WorldServer) world;
        String boss = getUniqueID().toString();
        for (EntityLiving mob : server.getEntities(EntityLiving.class, e -> boss.equals(e.getEntityData().getString(MINION_TAG)))) mob.setDead();
        echoes.clear();
        if (isPreview() || !NecromancerTower.bossKilled(server, getEntityData().getLong(NecromancerTower.BOSS_TAG), getUniqueID()))
            return; // Only the first real victory pays any quest credit, loot or XP.
        NecromancerCrownSoul.bossFinished(server,tower(server));
        for (EntityPlayer player : server.playerEntities) {
            if (getDistanceSq(player) > 40 * 40) continue;
            player.addExperience(600);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.boss_dead"), true);
            if (player instanceof EntityPlayerMP) SystemQuests.event((EntityPlayerMP) player, SystemQuests.Kind.TOWER_BOSS, 1);
        }
    }
}
