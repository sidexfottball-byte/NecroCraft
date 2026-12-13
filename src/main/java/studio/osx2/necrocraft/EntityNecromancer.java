package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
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
            CLEAVE = 7, BEAM = 8, BLINK = 9, SPIN = 10, FLOAT = 11;
    /** Lengths of the poses in ticks; they match the animations in models/blockbench/necromancer.bbmodel. */
    public static final int[] DURATION = {0, 32, 48, 24, 60, 50, 40, 28, 36, 12, 40, 40};
    static final String MINION_TAG = "necrocraft.necro_minion";
    /** Health fractions at which the rituals start. */
    static final float[] RITUALS = {.70F, .35F};
    private static final DataParameter<Integer> POSE = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> POSE_START = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);

    private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.necrocraft.necromancer.name"),
            BossInfo.Color.PURPLE, BossInfo.Overlay.NOTCHED_6);
    private long nextMove, nextCast, nextEcho, stunnedUntil, nextBeam, nextBlink, nextSpin, nextFly;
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

    /** A shadow that walks the path of a fighter, {@code delay} ticks behind. */
    private static final class Echo {
        final UUID owner;
        final int delay;
        int life = 320;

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
        dataManager.register(POSE_START, 0);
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

    /** Seconds the current pose has been playing, including the partial tick. */
    public float poseSeconds(float partial) {
        return Math.max(0, (int) world.getTotalWorldTime() - dataManager.get(POSE_START) + partial) / 20F;
    }

    public void play(int pose) {
        dataManager.set(POSE, pose);
        dataManager.set(POSE_START, (int) world.getTotalWorldTime());
    }

    private boolean fighting() { return getEntityData().hasKey(NecromancerTower.BOSS_TAG, Constants.NBT.TAG_LONG); }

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
        ward = tag.getInteger("Ward");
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
            if (ward > 0) {
                world.playSound(null, getPosition(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, .5F, 1.8F);
                ((WorldServer) world).spawnParticle(EnumParticleTypes.SPELL_WITCH, posX, posY + 1.6, posZ, 8, .5, .8, .5, .05);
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
        int pose = pose();
        if (pose != IDLE && !(pose == FLOAT && flying) && poseAge() >= DURATION[pose] + 8 + (pose == CAST ? 10 * Math.max(0, marks.size() - 1) : 0)) {
            dataManager.set(POSE, IDLE);
            pose = IDLE;
        }
        if (fighting()) {
            tickFight((WorldServer) world, pose);
        } else if (pose == IDLE && ticksExisted % 100 == 0) {
            // Away from a tower he shows his moves to anyone who comes close.
            EntityPlayer near = world.getNearestPlayerNotCreative(this, 18);
            if (near != null) play(new int[]{CAST, SUMMON, SLAM, CLEAVE, BEAM, BLINK, SPIN}[rand.nextInt(7)]);
        }
    }

    /** Client only: a spiral of soul fire round him, thicker when he casts or calls the dead. */
    private void aura() {
        if (ticksExisted % 2 != 0) return;
        double angle = ticksExisted * .16;
        int pose = pose();
        int wisps = pose == IDLE ? 2 : 5;
        for (int i = 0; i < wisps; i++) {
            double a = angle + i * Math.PI * 2 / wisps;
            double rise = (ticksExisted * .04 + i * .55) % 2.8;
            world.spawnParticle(EnumParticleTypes.REDSTONE, posX + Math.cos(a) * (1.1 - rise * .12), posY + .2 + rise, posZ + Math.sin(a) * (1.1 - rise * .12), .1, 1, .35);
        }
        if (pose == CAST || pose == SUMMON) {
            double head = posY + 2.9;
            for (int i = 0; i < 3; i++)
                world.spawnParticle(EnumParticleTypes.SPELL_WITCH, posX + (rand.nextDouble() - .5) * 1.2, head + rand.nextDouble() * .6, posZ + (rand.nextDouble() - .5) * 1.2, 0, .02, 0);
        }
        if (pose == SLAM && poseAge() > 8 && poseAge() < 18)
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX + (rand.nextDouble() - .5) * 2, posY + .1, posZ + (rand.nextDouble() - .5) * 2, 0, .02, 0);
        if (ticksExisted % 6 == 0) world.spawnParticle(EnumParticleTypes.SPELL_MOB, posX + (rand.nextDouble() - .5) * .5, posY + 3.1, posZ + (rand.nextDouble() - .5) * .5, .2, 1, .45);
    }
    // ------------------------------------------------------------------------------------------------ the fight

    @Nullable
    private EntityPlayer target() {
        EntityPlayer best = null;
        double distance = 30 * 30;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || !player.isEntityAlive()) continue;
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
            if (!player.isSpectator() && player.isEntityAlive() && getDistanceSq(player) < 30 * 30) list.add(player);
        return list;
    }

    private int count(String tag) {
        String boss = getUniqueID().toString();
        return world.getEntities(Entity.class, e -> e.isEntityAlive() && boss.equals(e.getEntityData().getString(tag))).size();
    }

    @Nullable
    private NecromancerTower.Tower tower(WorldServer server) {
        return NecromancerTower.get(server).at(BlockPos.fromLong(getEntityData().getLong(NecromancerTower.BOSS_TAG)));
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
        tickEchoes(server, phase, now);
        if (phase > lastPhase && phase == 3 && ward == 0) {
            lastPhase = phase;
            roar(server);
            return;
        }
        lastPhase = Math.max(lastPhase, phase);
        // A ritual begins when the health crosses its mark.
        if (ritual < RITUALS.length && ratio <= RITUALS[ritual] && ward == 0) {
            beginRitual(server);
            return;
        }
        EntityPlayer target = target();
        setAttackTarget(target);
        if (nextFly == 0) nextFly = now + 400;
        if (flying) {
            tickFlight(server, target, phase, now);
            return;
        }
        if (now < stunnedUntil) {
            getNavigator().clearPath();
            if (pose != STUN && now < stunnedUntil - 6) play(STUN);
            if (now % 4 == 0) server.spawnParticle(EnumParticleTypes.CRIT_MAGIC, posX, posY + 2.8, posZ, 6, .4, .1, .4, .02);
            return;
        }
        if (pose == IDLE) {
            if (target == null) {
                getNavigator().clearPath();
                return;
            }
            NecromancerTower.Tower tower = tower(server);
            BlockPos middle = tower == null ? getPosition() : tower.bossPos();
            double fromMiddle = (posX - middle.getX() - .5) * (posX - middle.getX() - .5) + (posZ - middle.getZ() - .5) * (posZ - middle.getZ() - .5);
            double distance = Math.sqrt(getDistanceSq(target));
            face(target, 18F);
            if (ward > 0) {
                // During a ritual he holds the middle of the hall.
                if (fromMiddle > 4) getNavigator().tryMoveToXYZ(middle.getX() + .5, middle.getY(), middle.getZ() + .5, 1.0);
                else getNavigator().clearPath();
            } else if (fromMiddle > 13 * 13) {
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
                startMove(server, next, phase, now);
            } else if (now >= nextMove) {
                int next = chooseMove(phase, now, distance);
                if (next == IDLE) nextMove = now + 8;
                else startMove(server, next, phase, now);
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
            default: return false;
        }
    }

    /** Turns him towards a fighter, a little every tick so that the turn reads as a movement and not a snap. */
    private void face(EntityPlayer target, float limit) {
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
        boolean summonOk = (phase >= 2 || ward > 0) && minionCount < limit;
        List<Integer> bag = new ArrayList<>();
        if (ward > 0) {
            for (int i = 0; i < 3; i++) bag.add(SLAM);
            if (summonOk) for (int i = 0; i < 4; i++) bag.add(SUMMON);
            if (now >= nextBeam) for (int i = 0; i < 3; i++) bag.add(BEAM);
        } else if (distance < 5.2) {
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
        nextMove = now + DURATION[move] + new int[]{30, 18, 8}[p];
        if (move == SUMMON || move == CAST || move == BEAM)
            server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 1.4F, .6F);
    }

    // ------------------------------------------------------------------------------------------------ the flight

    private static final int STEP_COUNT = 9;
    private BlockPos flightMiddle = BlockPos.ORIGIN;
    private double flightAngle;
    private static final net.minecraft.block.state.IBlockState STEP = net.minecraft.init.Blocks.SEA_LANTERN.getDefaultState();

    /** Where step {@code i} of the stair stands: a spiral round the middle that climbs a block at a time and tightens towards him. */
    private BlockPos stepPos(int i) {
        double angle = flightAngle + i * 2 * Math.PI / STEP_COUNT, radius = 5.4 - i * .36;
        return flightMiddle.add((int) Math.round(Math.cos(angle) * radius), i, (int) Math.round(Math.sin(angle) * radius));
    }

    /** He rises above the hall and soul stone climbs to him; while he floats he is open to blows but rains bolts on the fighters. */
    private void takeOff(WorldServer server, int phase, long now) {
        NecromancerTower.Tower tower = tower(server);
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
        server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 1.2F, 1.6F);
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
                world.setBlockState(pos, STEP);
                steps.add(pos);
                server.spawnParticle(EnumParticleTypes.SPELL_WITCH, pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, 12, .4, .2, .4, .02);
                server.playSound(null, pos, SoundEvents.BLOCK_GLASS_PLACE, SoundCategory.HOSTILE, .8F, .6F + steps.size() * .08F);
            } else steps.add(pos);
        }
        if (ticksExisted % 3 == 0)
            server.spawnParticle(EnumParticleTypes.SPELL_WITCH, posX, posY + .2, posZ, 6, .5, .1, .5, .02);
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
            server.playSound(null, getPosition(), SoundEvents.EVOCATION_ILLAGER_PREPARE_ATTACK, SoundCategory.HOSTILE, 1.4F, .8F);
        }
        if (boltAt != 0) {
            if (now % 2 == 0) for (Vec3d mark : bolts) {
                for (int i = 0; i < 10; i++) {
                    double a = i * Math.PI / 5;
                    server.spawnParticle(EnumParticleTypes.SPELL_WITCH, mark.x + Math.cos(a) * 2.2, mark.y + .1, mark.z + Math.sin(a) * 2.2, 1, 0D, 0D, 0D, 0D);
                }
                server.spawnParticle(EnumParticleTypes.END_ROD, mark.x, mark.y + 1, mark.z, 1, .1, .6, .1, 0D);
            }
            if (now >= boltAt) {
                for (Vec3d mark : bolts) {
                    server.playSound(null, new BlockPos(mark), SoundEvents.ENTITY_LIGHTNING_IMPACT, SoundCategory.HOSTILE, .9F, 1.6F);
                    for (double y = mark.y; y < mark.y + 12; y += .8)
                        server.spawnParticle(EnumParticleTypes.END_ROD, mark.x, y, mark.z, 2, .15, 0D, .15, 0D);
                    server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, mark.x, mark.y + .6, mark.z, 1, .4D, .2D, .4D, 0D);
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
        for (EntityPlayer player : fighters()) player.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 90, 4));
        server.playSound(null, getPosition(), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.2F, .7F);
        server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, posX, posY + 1, posZ, 3, .6D, .6D, .6D, 0D);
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
        for (BlockPos pos : steps) {
            if (world.getBlockState(pos).getBlock() != STEP.getBlock()) continue;
            world.setBlockToAir(pos);
            server.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 6, .3, .3, .3, .02);
        }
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
        if (now >= nextEcho) {
            int calls = ward > 0 ? fighters.size() : phase == 3 ? 2 : 1;
            for (int i = 0; i < calls && echoes.size() < 6; i++) {
                EntityPlayer owner = ward > 0 ? fighters.get(i % fighters.size()) : fighters.get(rand.nextInt(fighters.size()));
                echoes.add(new Echo(owner.getUniqueID(), ward > 0 ? 50 : rand.nextBoolean() ? 50 : 76));
            }
            nextEcho = now + (ward > 0 ? 90 : phase == 1 ? 260 : phase == 2 ? 200 : 150);
            if (!echoes.isEmpty()) server.playSound(null, getPosition(), SoundEvents.ENTITY_ELDER_GUARDIAN_AMBIENT, SoundCategory.HOSTILE, 1.2F, 1.4F);
        }
        for (int i = echoes.size() - 1; i >= 0; i--) {
            // A strike or a burst can end the ritual and clear the whole list in the middle of the walk.
            if (i >= echoes.size()) continue;
            Echo echo = echoes.get(i);
            List<Vec3d> trail = trails.get(echo.owner);
            int index = trail == null ? -1 : trail.size() - 1 - echo.delay / 2;
            if (--echo.life <= 0 || trail == null || index < 0) {
                if (echo.life <= 0 || trail == null) echoes.remove(i);
                continue;
            }
            Vec3d at = trail.get(index);
            if (ticksExisted % 2 == 0) {
                server.spawnParticle(EnumParticleTypes.SPELL_WITCH, at.x, at.y + .3, at.z, 4, .15, .1, .15, .0);
                server.spawnParticle(EnumParticleTypes.SPELL_MOB, at.x, at.y + 1.0, at.z, 0, .1, .9, .5, 1);
                server.spawnParticle(EnumParticleTypes.SPELL_MOB, at.x, at.y + 1.6, at.z, 0, .1, .9, .5, 1);
            }
            if (ticksExisted % 4 == 0) {
                // The path ahead of the echo, so that it can be read and led.
                for (int k = 1; k <= 8 && index + k < trail.size(); k++) {
                    Vec3d ahead = trail.get(index + k);
                    server.spawnParticle(EnumParticleTypes.SPELL_WITCH, ahead.x, ahead.y + .15, ahead.z, 1, 0D, 0D, 0D, 0D);
                }
            }
            double bx = at.x - posX, bz = at.z - posZ;
            if (bx * bx + bz * bz <= 1.9 * 1.9 && Math.abs(at.y - posY) < 3) {
                echoes.remove(i);
                echoStruck(server);
                continue;
            }
            boolean burst = false;
            for (EntityPlayer player : fighters) {
                double dx = player.posX - at.x, dz = player.posZ - at.z;
                if (dx * dx + dz * dz > 1.3 * 1.3 || Math.abs(player.posY - at.y) > 2) continue;
                player.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 5F + phase * 1.5F);
                player.addPotionEffect(new PotionEffect(MobEffects.WITHER, 50));
                burst = true;
            }
            if (burst) {
                server.playSound(null, new BlockPos(at.x, at.y, at.z), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, .7F, 1.6F);
                server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, at.x, at.y + .6, at.z, 1, 0D, 0D, 0D, 0D);
                // The blow can start a ritual or end the fight (thorns, a servant, a death), which empties the list under us.
                echoes.remove(echo);
            }
        }
    }

    /** An echo reached him: he reels, takes a slice of his health and for a while takes more damage from every blow. */
    private void echoStruck(WorldServer server) {
        queued = IDLE;
        stunnedUntil = server.getTotalWorldTime() + 60;
        hurtResistantTime = 0;
        super.attackEntityFrom(DamageSource.OUT_OF_WORLD, getMaxHealth() * .035F);
        server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_HURT, SoundCategory.HOSTILE, 1.5F, .6F);
        server.spawnParticle(EnumParticleTypes.CRIT_MAGIC, posX, posY + 1.8, posZ, 40, .6, 1, .6, .2);
        if (ward > 0 && --ward == 0) {
            echoes.clear();
            announce("necrocraft.tower.boss_ritual_done");
        } else if (ward > 0) announce("necrocraft.tower.boss_ritual_hit");
    }

    private void cast(WorldServer server, @Nullable EntityPlayer target, int phase, long age) {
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
        if (age >= 10 && age < 28 + 10L * patches && age % 2 == 0) {
            for (int m = 0; m < marks.size(); m++) {
                if (age >= 28 + 10L * m) continue;
                Vec3d mark = marks.get(m);
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6;
                    server.spawnParticle(EnumParticleTypes.SPELL_WITCH, mark.x + Math.cos(a) * 2.4, mark.y + .1, mark.z + Math.sin(a) * 2.4, 1, 0D, 0D, 0D, 0D);
                }
            }
        }
        // The patches burst one after another, ten ticks apart, so that each blast can be read and dodged on its own.
        for (int m = 0; m < marks.size(); m++) {
            if (age != 28 + 10L * m) continue;
            Vec3d mark = marks.get(m);
            server.playSound(null, new BlockPos(mark), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, .9F, 1.5F);
            server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, mark.x, mark.y + .6, mark.z, 2, .5D, .2D, .5D, 0D);
            for (EntityPlayer player : world.playerEntities) {
                if (player.isSpectator()) continue;
                double dx = player.posX - mark.x, dz = player.posZ - mark.z;
                if (dx * dx + dz * dz <= 2.5 * 2.5 && Math.abs(player.posY - mark.y) < 2.5) {
                    player.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 6F + phase);
                    player.addPotionEffect(new PotionEffect(MobEffects.WITHER, 60));
                }
            }
        }
    }
    private void slam(WorldServer server, int phase, long age) {
        if (age == 14) {
            if (phase == 3 && rand.nextInt(3) > 0) queued = CLEAVE;
            server.playSound(null, getPosition(), SoundEvents.ENTITY_IRONGOLEM_ATTACK, SoundCategory.HOSTILE, 1.5F, .5F);
            for (int ring = 1; ring <= 9; ring++)
                for (int i = 0; i < 6 + ring * 2; i++) {
                    double a = i * 2 * Math.PI / (6 + ring * 2);
                    server.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + Math.cos(a) * ring, posY + .1, posZ + Math.sin(a) * ring, 1, 0D, .1D, 0D, 0D,
                            net.minecraft.block.Block.getStateId(net.minecraft.init.Blocks.STONEBRICK.getDefaultState()));
                }
            for (EntityPlayer player : world.playerEntities) {
                if (player.isSpectator()) continue;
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
        for (EntityPlayer player : fighters()) {
            double dx = player.posX - posX, dz = player.posZ - posZ, d = Math.sqrt(dx * dx + dz * dz);
            if (d > range + .4 || Math.abs(player.posY - posY) > 2.6) continue;
            if (d > 1 && halfAngle < 180 && (front.x * dx + front.z * dz) / d < least) continue;
            player.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
            Vec3d away = d < .01 ? front : new Vec3d(dx / d, 0, dz / d);
            player.motionX = away.x * push;
            player.motionZ = away.z * push;
            player.motionY = .32;
            player.velocityChanged = true;
            if (wither > 0) player.addPotionEffect(new PotionEffect(MobEffects.WITHER, wither));
        }
    }

    private void arc(WorldServer server, double range, double halfAngle, int steps) {
        Vec3d front = forward();
        double base = Math.atan2(front.z, front.x);
        for (int i = 0; i <= steps; i++) {
            double a = base + Math.toRadians(-halfAngle + 2 * halfAngle * i / steps);
            server.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, posX + Math.cos(a) * range * .8, posY + 1.3, posZ + Math.sin(a) * range * .8, 1, 0D, 0D, 0D, 0D);
            server.spawnParticle(EnumParticleTypes.SPELL_MOB, posX + Math.cos(a) * range, posY + .3, posZ + Math.sin(a) * range, 0, .2, 1, .5, 1);
        }
    }

    /** Close combat: a lunging cut, and from the second phase a backhand that follows it at once. */
    private void cleave(WorldServer server, @Nullable EntityPlayer target, int phase, long age) {
        if (age == 2) server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_SHOOT, SoundCategory.HOSTILE, 1F, .6F);
        if (age == 9 && target != null && getDistanceSq(target) > 6) {
            // The first cut comes with a stride, so that stepping back one pace does not dodge it.
            Vec3d f = forward();
            motionX = f.x * .75;
            motionZ = f.z * .75;
            velocityChanged = true;
        }
        if (age == 14) {
            server.playSound(null, getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.6F, .55F);
            arc(server, 4.6, 75, 10);
            sweep(server, 4.6, 75, 7F + phase * 1.5F, .9, 0);
        }
        if (age == 23) {
            server.playSound(null, getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1.6F, .5F);
            arc(server, 5.2, 90, 12);
            sweep(server, 5.2, 90, 6F + phase * 1.2F, 1.3, phase == 3 ? 40 : 0);
            if (phase == 3 && rand.nextInt(3) == 0) queued = SLAM;
        }
    }

    /** A whirlwind of the sword: three hits round him. The way out is away from him, not along the floor. */
    private void spin(WorldServer server, int phase, long age) {
        if (age == 4) server.playSound(null, getPosition(), SoundEvents.ENTITY_ENDERDRAGON_FLAP, SoundCategory.HOSTILE, 1.4F, .6F);
        if (age == 16 || age == 22 || age == 28) {
            server.playSound(null, getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.5F, .7F + (age - 16) * .02F);
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                server.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, posX + Math.cos(a) * 3.6, posY + 1.2, posZ + Math.sin(a) * 3.6, 1, 0D, 0D, 0D, 0D);
                server.spawnParticle(EnumParticleTypes.SPELL_MOB, posX + Math.cos(a) * 5, posY + .3, posZ + Math.sin(a) * 5, 0, .2, 1, .5, 1);
            }
            sweep(server, 5, 180, 4F + phase * 1.5F, age == 28 ? 1.3 : .35, 0);
        }
    }

    /**
     * The soul beam. The beam you see is the one in the model (fx_beam: a charged orb in his hand, a spinning sigil, then
     * a column of soul fire along the way he faces), so it is the same line that cuts. He tracks the target until 0.7 s,
     * then the line is locked; at 1.1 s it fires. In the last phase a second beam follows at once.
     */
    private void beam(WorldServer server, @Nullable EntityPlayer target, int phase, long age) {
        Vec3d front = forward();
        Vec3d origin = new Vec3d(posX, posY + 2.2, posZ);
        if (age == 14) server.playSound(null, getPosition(), SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.HOSTILE, .6F, 2F);
        if (age == 22) {
            server.playSound(null, getPosition(), SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.HOSTILE, 1.1F, 1.8F);
            for (double d = 2; d <= 26; d += 3)
                server.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, origin.x + front.x * d, origin.y, origin.z + front.z * d, 2, .2, .2, .2, .02);
            for (EntityPlayer player : fighters()) {
                Vec3d p = new Vec3d(player.posX, player.posY + .9, player.posZ).subtract(origin);
                double along = p.dotProduct(front);
                if (along < 0 || along > 27) continue;
                if (p.subtract(front.scale(along)).lengthVector() > 1.5) continue;
                player.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 8F + phase * 1.5F);
                player.addPotionEffect(new PotionEffect(MobEffects.WITHER, 80));
            }
            if (phase == 3 && rand.nextInt(2) == 0) queued = BEAM;
        }
    }
    /** He falls to shadow and steps out behind the target, and the cut follows at once. */
    private void blink(WorldServer server, @Nullable EntityPlayer target, long age) {
        if (age == 5) {
            server.playSound(null, getPosition(), SoundEvents.ENTITY_ENDERMEN_TELEPORT, SoundCategory.HOSTILE, 1.4F, .5F);
            server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX, posY + 1.4, posZ, 30, .5, 1, .5, .04);
            server.spawnParticle(EnumParticleTypes.PORTAL, posX, posY + 1.4, posZ, 40, .5, 1, .5, .6);
        }
        if (age == 7 && target != null) {
            NecromancerTower.Tower tower = tower(server);
            BlockPos middle = tower == null ? getPosition() : tower.bossPos();
            Vec3d look = target.getLookVec();
            Vec3d flat = new Vec3d(look.x, 0, look.z);
            flat = flat.lengthSquared() < .01 ? new Vec3d(0, 0, 1) : flat.normalize();
            for (double[] c : new double[][]{{-2.6, 0}, {-2.6, 1.8}, {-2.6, -1.8}, {2.6, 0}, {0, 2.6}, {0, -2.6}}) {
                // c = (behind, aside) relative to where the target looks.
                double x = target.posX + flat.x * c[0] - flat.z * c[1], z = target.posZ + flat.z * c[0] + flat.x * c[1];
                double fromMiddle = (x - middle.getX() - .5) * (x - middle.getX() - .5) + (z - middle.getZ() - .5) * (z - middle.getZ() - .5);
                AxisAlignedBB box = new AxisAlignedBB(x - .45, target.posY + .05, z - .45, x + .45, target.posY + 2.75, z + .45);
                if (fromMiddle > 14 * 14 || !world.getCollisionBoxes(this, box).isEmpty()) continue;
                setPositionAndUpdate(x, target.posY, z);
                break;
            }
            face(target, 180F);
            queued = CLEAVE;
        }
        if (age == 10) {
            server.spawnParticle(EnumParticleTypes.PORTAL, posX, posY + 1.4, posZ, 40, .5, 1, .5, .6);
            server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX, posY + 1.4, posZ, 20, .5, 1, .5, .04);
            server.playSound(null, getPosition(), SoundEvents.ENTITY_ENDERMEN_TELEPORT, SoundCategory.HOSTILE, 1.2F, .7F);
        }
    }

    private void summon(WorldServer server, @Nullable EntityPlayer target, int phase) {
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
                server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, minion.posX, minion.posY + .5, minion.posZ, 10, .4, .4, .4, .05);
            }
        }
        server.playSound(null, getPosition(), SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 1.5F, .7F);
    }

    /** He steps to the middle of the hall and cannot be hurt until the echoes of the fighters have been led through him. */
    private void beginRitual(WorldServer server) {
        ritual++;
        queued = IDLE;
        NecromancerTower.Tower tower = tower(server);
        BlockPos middle = tower == null ? getPosition() : tower.bossPos();
        setPositionAndUpdate(middle.getX() + .5, middle.getY(), middle.getZ() + .5);
        getNavigator().clearPath();
        play(RITUAL);
        marks.clear();
        echoes.clear();
        nextMove = server.getTotalWorldTime() + DURATION[RITUAL] + 30;
        nextEcho = server.getTotalWorldTime() + 40;
        ward = ritual == 1 ? 2 : 3;
        server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 1.2F, 1.1F);
        announce("necrocraft.tower.boss_ritual");
        // The fighters are thrown back so that nobody stands on top of him when the ward goes up.
        for (EntityPlayer player : fighters()) {
            Vec3d push = new Vec3d(player.posX - posX, 0, player.posZ - posZ);
            if (push.lengthSquared() > 4) continue;
            push = push.lengthSquared() < .01 ? new Vec3d(1, 0, 0) : push.normalize();
            player.motionX = push.x * 1.1;
            player.motionZ = push.z * 1.1;
            player.motionY = .45;
            player.velocityChanged = true;
        }
    }
    /** The last phase begins with a roar that throws the fighters back. */
    private void roar(WorldServer server) {
        queued = IDLE;
        play(ROAR);
        getNavigator().clearPath();
        marks.clear();
        nextMove = server.getTotalWorldTime() + DURATION[ROAR] + 20;
        server.playSound(null, getPosition(), SoundEvents.ENTITY_ENDERDRAGON_GROWL, SoundCategory.HOSTILE, 1.8F, .7F);
        server.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE, posX, posY + 1.2, posZ, 3, 1.5, .3, 1.5, 0);
        announce("necrocraft.tower.boss_roar");
        for (EntityPlayer player : fighters()) {
            Vec3d push = new Vec3d(player.posX - posX, 0, player.posZ - posZ);
            if (push.lengthSquared() > 144) continue;
            push = push.lengthSquared() < .01 ? new Vec3d(1, 0, 0) : push.normalize();
            player.motionX = push.x * 1.3;
            player.motionZ = push.z * 1.3;
            player.motionY = .55;
            player.velocityChanged = true;
            player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 40, 1));
        }
    }

    @Override
    public void onDeath(DamageSource source) {
        if (!world.isRemote && !steps.isEmpty()) clearSteps((WorldServer) world);
        flying = false;
        setNoGravity(false);
        boolean tower = fighting() && !world.isRemote && !dead;
        super.onDeath(source);
        if (!tower) return;
        WorldServer server = (WorldServer) world;
        String boss = getUniqueID().toString();
        for (EntityLiving mob : server.getEntities(EntityLiving.class, e -> boss.equals(e.getEntityData().getString(MINION_TAG)))) mob.setDead();
        echoes.clear();
        for (EntityPlayer player : server.playerEntities) {
            if (getDistanceSq(player) > 40 * 40) continue;
            player.addExperience(600);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.boss_dead"), true);
            if (player instanceof EntityPlayerMP) SystemQuests.event((EntityPlayerMP) player, SystemQuests.Kind.TOWER_BOSS, 1);
        }
        NecromancerTower.bossKilled(server, getEntityData().getLong(NecromancerTower.BOSS_TAG));
    }
}
