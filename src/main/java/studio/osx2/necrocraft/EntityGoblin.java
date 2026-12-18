package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import java.util.List;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A goblin of the tribe. It tells the client which of its Blockbench movements it is playing; the blows land on the tick
 * where the picture shows them.
 */
public abstract class EntityGoblin extends EntityMob {
    public static final int NONE = 0, ATTACK = 1, ATTACK2 = 2, BLOCK = 3, WARCRY = 4, GRAB = 5, CHEER = 6, SET_TRAP = 7, GLOAT = 8, THROW = 9, PICKUP = 10;
    public static final int HEAVE = 11, FLY = 12, CLING = 13, LEAP = 14, CROUCH = 15, NETTHROW = 16, HEAL = 17, DRUM = 18, ORDER = 19, SLAM = 20, GREET = 21;
    public static final int EAT = 22, HURL = 23, CURL = 24, ROLL = 25, DIZZY = 26, BELCH = 27;
    public static final int SWEEP = 28, KICK = 29, CLUB = 30, STOMP = 31, SMACK = 32;
    /** The king's fork hurled, his cage thrown, his coins scattered. */
    public static final int FORK_THROW = 33, CAGE_DROP = 34, COINS = 35;
    /** The clip of each movement and its length in ticks. */
    public static final String[] CLIPS = {null, "attack", "attack2", "block", "warcry", "grab", "cheer", "set_trap", "gloat", "throw", "pickup",
            "heave", "fly", "cling", "leap", "crouch", "netthrow", "heal", "drum", "order", "slam", "greet",
            "eat", "throw", "curl", "roll", "dizzy", "belch", "sweep", "kick", "club", "stomp", "smack", "fork_throw", "cage_drop", "coins"};
    private static final int[] LENGTH = {0, 15, 18, 12, 30, 34, 28, 32, 24, 18, 16, 22, 40, 70, 20, 32, 18, 30, 36, 22, 26, 32, 64, 32, 14, 44, 60, 40, 28, 26, 56, 36, 24, 30, 40, 32};
    private static final DataParameter<Integer> MOVE = EntityDataManager.createKey(EntityGoblin.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> SNEAK = EntityDataManager.createKey(EntityGoblin.class, DataSerializers.BOOLEAN);

    private static final DataParameter<Boolean> ALERT = EntityDataManager.createKey(EntityGoblin.class, DataSerializers.BOOLEAN);

    private static final DataParameter<Boolean> HAMLET_SLEEP = EntityDataManager.createKey(EntityGoblin.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> HAMLET_STIR = EntityDataManager.createKey(EntityGoblin.class, DataSerializers.BOOLEAN);
    private boolean atNightPost;
    private int sleepNoise;
    private long noiseExpires, investigateUntil;
    private BlockPos noiseAt;
    private EntityPlayer noiseSource;
    private BlockPos drumAt;
    private long drumUntil, drumReturnUntil;

    private int counter, moveStarted, moveUntil, rest;
    /** The middle of the camp it belongs to; null for those met elsewhere. */
    private BlockPos camp, hamletRoom;
    private int fearUntil;
    /** The next tick on which it may start a trick with the others. */
    int nextTrick = 60;
    /** Flung or sprung through the air along an arc, ending on the target. */
    private Vec3d arcFrom, arcTo;
    private int arcTick, arcTicks;
    private double arcHeight;
    private boolean arcClings;
    private EntityLivingBase arcAt;
    /** Held up over the head of a thrower, or hanging on an enemy. */
    private EntityGoblin carrier;
    private EntityLivingBase host;
    private int hostAngle, hostUntil;
    /** Leading a throw or a leap. */
    private EntityGoblin passenger, step;
    private EntityLivingBase trickTarget;
    private int stepTicks;
    /** Leading a heap on a player. */
    private long pileId, lastClick;
    private int clicks, pileTicks;
    private List<EntityGoblin> heap;

    BlockPos camp() { return camp; }

    /** How long a movement lasts, in ticks. */
    int length(int move) { return LENGTH[move]; }

    /** Whether the movement is done standing: the old path is dropped while it plays. */
    boolean planted(int move) {
        return move == GRAB || move == SET_TRAP || move == WARCRY || move == CHEER || move == GLOAT || move == THROW || move == PICKUP
                || move == HEAVE || move == CROUCH || move == NETTHROW || move == HEAL || move == DRUM || move == ORDER || move == SLAM || move == GREET;
    }

    void settle(BlockPos camp) { settle(camp, 24); }

    /** Ties it to its post: it strolls only within {@code radius} blocks of {@code camp}. */
    void settle(BlockPos camp, int radius) {
        this.camp = camp;
        setHomePosAndDistance(camp, radius);
    }

    void settleWithRoom(BlockPos post, BlockPos room) {
        settle(post, 5);
        hamletRoom = room;
    }

    boolean hasHamletRoom() { return hamletRoom != null; }

    /** Whether it is in the air, in somebody's hands or on somebody's back. */
    boolean held() { return arcTo != null || carrier != null || host != null; }

    boolean leading() { return passenger != null || step != null || pileId != 0; }

    boolean afraid() { return ticksExisted < fearUntil; }

    void frighten(int ticks) { fearUntil = ticksExisted + ticks; }

    void toss(EntityGoblin small, EntityLivingBase target) {
        passenger = small;
        trickTarget = target;
        small.carrier = this;
        small.getNavigator().clearPath();
        small.perform(FLY);
        faceEntity(target, 180, 40);
        perform(HEAVE);
    }

    void springFrom(EntityGoblinDefender defender, EntityLivingBase target) {
        step = defender;
        stepTicks = 0;
        trickTarget = target;
        defender.getNavigator().clearPath();
        defender.faceEntity(target, 180, 40);
        defender.perform(CROUCH);
    }

    void fling(EntityLivingBase target, double height, boolean clings) {
        carrier = null;
        arcFrom = getPositionVector();
        arcTo = target.getPositionVector();
        arcAt = target;
        arcTick = 0;
        arcTicks = Math.max(9, (int) (getDistance(target) * 1.5));
        arcHeight = height;
        arcClings = clings;
    }

    void cling(EntityLivingBase on, int angle, int ticks) {
        arcTo = null;
        carrier = null;
        host = on;
        hostAngle = angle;
        hostUntil = ticksExisted + ticks;
        perform(CLING);
    }

    /** Lets go of whatever holds it and drops. */
    private void release(boolean hop) {
        boolean was = held();
        arcTo = null;
        carrier = null;
        host = null;
        if (!was) return;
        dataManager.set(MOVE, counter << 6);
        moveUntil = ticksExisted;
        fallDistance = 0;
        if (hop) {
            motionY = .3;
            velocityChanged = true;
        }
    }

    void pile(long id, List<EntityGoblin> heap) {
        pileId = id;
        this.heap = heap;
        clicks = pileTicks = 0;
    }

    boolean pileClick(EntityPlayerMP player, long id) {
        if (pileId != id || host != player || ticksExisted == lastClick) return false;
        lastClick = ticksExisted;
        if (++clicks >= GoblinTactics.PILE_CLICKS) endPile(true);
        return true;
    }

    /** Thrown off in all directions, or climbing down by themselves. */
    private void endPile(boolean shaken) {
        if (host instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) host;
            if (player.connection != null) BestiaryProgressNetwork.sendQueenGrip(player, pileId, shaken ? 100 : 0, -1, false);
            player.removePotionEffect(MobEffects.SLOWNESS);
        }
        EntityLivingBase from = host;
        long id = pileId;
        pileId = 0;
        for (EntityGoblin one : heap) {
            if (one.host != from || id == 0) continue;
            one.release(true);
            if (shaken && from != null) {
                one.knockBack(from, .9F, from.posX - one.posX, from.posZ - one.posZ);
                one.rest(30);
            }
        }
        heap = null;
    }

    private void tricks() {
        if (passenger != null) {
            if (!passenger.isEntityAlive() || passenger.carrier != this || trickTarget == null || !trickTarget.isEntityAlive()) {
                if (passenger.carrier == this) passenger.release(false);
                passenger = null;
            } else if (move() != HEAVE) {
                passenger.release(false);
                passenger = null;
            } else if (since() >= 14) {
                passenger.fling(trickTarget, 2, true);
                playSound(SoundEvents.ENTITY_SNOWBALL_THROW, 1.5F, .5F);
                passenger = null;
            }
        }
        if (step != null) {
            if (!step.isEntityAlive() || step.move() != CROUCH || trickTarget == null || !trickTarget.isEntityAlive() || ++stepTicks > 30) {
                step = null;
            } else if (getDistance(step) < 1.7) {
                playSound(SoundEvents.ITEM_SHIELD_BLOCK, 1.2F, .6F);
                perform(LEAP);
                fling(trickTarget, 2.8, false);
                step = null;
            } else getNavigator().tryMoveToEntityLiving(step, 1.5);
        }
        if (pileId != 0 && host != null) {
            pileTicks++;
            if (pileTicks >= GoblinTactics.PILE_TICKS) endPile(false);
            else if (host instanceof EntityPlayerMP)
                BestiaryProgressNetwork.sendQueenGrip((EntityPlayerMP) host, pileId, clicks * 100 / GoblinTactics.PILE_CLICKS,
                        GoblinTactics.PILE_TICKS - pileTicks, ticksExisted - lastClick <= 7);
        } else if (pileId != 0) endPile(false);
        if (carrier != null) {
            if (!carrier.isEntityAlive() || carrier.passenger != this) release(false);
            else {
                setPosition(carrier.posX, carrier.posY + carrier.height + .15, carrier.posZ);
                rotationYaw = renderYawOffset = carrier.renderYawOffset;
                motionX = motionY = motionZ = 0;
                fallDistance = 0;
            }
        } else if (arcTo != null) flight();
        else if (host != null) hang();
    }

    private void flight() {
        if (arcAt != null && arcAt.isEntityAlive()) arcTo = arcAt.getPositionVector();
        float t = ++arcTick / (float) arcTicks;
        double x = arcFrom.x + (arcTo.x - arcFrom.x) * t, z = arcFrom.z + (arcTo.z - arcFrom.z) * t;
        double y = arcFrom.y + (arcTo.y - arcFrom.y) * t + Math.sin(Math.PI * t) * arcHeight;
        faceVector(arcTo);
        motionX = motionY = motionZ = 0;
        fallDistance = 0;
        // A wall in the way stops them short.
        if (!world.getCollisionBoxes(this, getEntityBoundingBox().offset(x - posX, y - posY, z - posZ).shrink(.1)).isEmpty() && t < .9F) {
            release(false);
            return;
        }
        boolean there = arcAt != null && arcAt.isEntityAlive() && arcTick > 4 && getDistance(arcAt) < 1.4;
        setPosition(x, y, z);
        if (t < 1 && !there) return;
        EntityLivingBase at = arcAt;
        boolean clings = arcClings;
        release(false);
        if (at == null || !at.isEntityAlive() || getDistance(at) > 2.2) return;
        if (clings) {
            at.attackEntityFrom(DamageSource.causeMobDamage(this), 3);
            cling(at, 180, 60);
        } else {
            strike(at, 2.4, 1.8F);
            playSound(SoundEvents.ENTITY_GENERIC_BIG_FALL, 1F, 1F);
        }
    }

    private boolean isInHeap() {
        for (EntityGoblin lead : world.getEntitiesWithinAABB(EntityGoblin.class, getEntityBoundingBox().grow(4)))
            if (lead.pileId != 0 && lead.heap != null && lead.heap.contains(this)) return true;
        return false;
    }

    @Override public void onDeath(DamageSource source) {
        if (!world.isRemote && pileId != 0) endPile(false);
        release(false);
        super.onDeath(source);
    }

    private void faceVector(Vec3d to) {
        rotationYaw = renderYawOffset = rotationYawHead = (float) Math.toDegrees(Math.atan2(to.z - posZ, to.x - posX)) - 90;
    }

    private void hang() {
        if (!host.isEntityAlive() || ticksExisted >= hostUntil || getDistance(host) > 6
                || host instanceof EntityPlayer && (((EntityPlayer) host).isCreative() || ((EntityPlayer) host).isSpectator())) {
            if (pileId != 0) endPile(false);
            release(true);
            return;
        }
        double angle = Math.toRadians(host.rotationYaw + hostAngle);
        setPosition(host.posX - Math.sin(angle) * .75, host.posY + .15, host.posZ + Math.cos(angle) * .75);
        faceVector(host.getPositionVector());
        motionX = motionY = motionZ = 0;
        fallDistance = 0;
        getNavigator().clearPath();
        if (ticksExisted % 20 == 0) host.attackEntityFrom(DamageSource.causeMobDamage(this), 1.5F);
    }

    /** A player with an emerald in the hand comes to trade: the camp lets them be, unless they have drawn blood. */
    boolean truce(EntityLivingBase other) {
        return camp != null && other instanceof EntityPlayer && ((EntityPlayer) other).getHeldItemMainhand().getItem() == Items.EMERALD
                && world.getTotalWorldTime() >= other.getEntityData().getLong(FEUD);
    }

    private static final String FEUD = "NecroCraftGoblinFeud";

    /** A blow remembered for two minutes: no emerald helps meanwhile. */
    private void feud(Entity from) {
        if (camp != null && from instanceof EntityPlayer) from.getEntityData().setLong(FEUD, world.getTotalWorldTime() + 2400);
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (camp != null) tag.setLong("GoblinCamp", camp.toLong());
        if (hamletRoom != null) {
            tag.setLong("GoblinHamletRoom", hamletRoom.toLong());
            if(hamletSleeping())tag.setBoolean("GoblinHamletAsleep",true);
        }
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        hamletRoom = null;
        if (tag.hasKey("GoblinCamp", 4)) {
            BlockPos post = BlockPos.fromLong(tag.getLong("GoblinCamp"));
            if (tag.hasKey("GoblinHamletRoom", 4))
                settleWithRoom(post, BlockPos.fromLong(tag.getLong("GoblinHamletRoom")));
            else settle(post);
        }
        dataManager.set(HAMLET_SLEEP,hasHamletRoom()&&tag.getBoolean("GoblinHamletAsleep"));
    }

    /** Runs from the enemy: the king has fallen. */
    private class Panic extends EntityAIBase {
        Panic() { setMutexBits(3); }

        @Override public boolean shouldExecute() { return afraid() && !held(); }

        @Override public void updateTask() {
            if (!getNavigator().noPath()) return;
            EntityPlayer from = world.getClosestPlayerToEntity(EntityGoblin.this, 32);
            Vec3d spot = from == null ? RandomPositionGenerator.findRandomTarget(EntityGoblin.this, 10, 4)
                    : RandomPositionGenerator.findRandomTargetBlockAwayFrom(EntityGoblin.this, 14, 5, from.getPositionVector());
            if (spot != null) getNavigator().tryMoveToXYZ(spot.x, spot.y, spot.z, 1.4);
        }
    }

    EntityGoblin(World world) {
        super(world);
        setSize(.7F, 1.4F);
        experienceValue = 7;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(MOVE, 0);
        dataManager.register(SNEAK, false);
        dataManager.register(ALERT, false);
        dataManager.register(HAMLET_SLEEP, false);
        dataManager.register(HAMLET_STIR, false);
    }

    /** The movement and how often one has been started: a new value on the client means it starts again. */
    public int moveWord() { return dataManager.get(MOVE); }

    public int move() { return dataManager.get(MOVE) & 63; }

    /** Whether it has an enemy: the warrior then stands with the spear levelled. */
    public boolean alert() { return dataManager.get(ALERT); }

    public boolean sneaking() { return dataManager.get(SNEAK); }

    void sneak(boolean on) { dataManager.set(SNEAK, on); }

    boolean busy() { return ticksExisted < moveUntil || step != null; }

    /** Ticks since the movement being played began. */
    int since() { return ticksExisted - moveStarted; }

    void perform(int move) {
        counter++;
        dataManager.set(MOVE, move | counter << 6);
        moveStarted = ticksExisted;
        moveUntil = ticksExisted + length(move);
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || getHealth() <= 0) return;
        if(hamletSleeping()) {
            if(!restingHere()||getAttackTarget()!=null||afraid()||held()||isRiding()||isBeingRidden()
                    ||Servants.ownerOf(this)!=null||!hasBedroll()) wakeHamlet();
            else {
                if(dataManager.get(HAMLET_STIR)&&world.getTotalWorldTime()>noiseExpires)dataManager.set(HAMLET_STIR,false);
                getNavigator().clearPath(); motionX=motionZ=0; return;
            }
        }
        if(this instanceof EntityGoblinKing&&((EntityGoblinKing)this).mineIntroActive())return;
        // Behind a gate the tribe fights as one: when one has seen the hunter, all of them have (the king waits on his throne).
        if (dimension == GateSystem.ID && getAttackTarget() instanceof EntityPlayer && (ticksExisted + getEntityId()) % 20 == 0 && Servants.ownerOf(this) == null)
            for (EntityGoblin kin : world.getEntitiesWithinAABB(EntityGoblin.class, getEntityBoundingBox().grow(20, 8, 20)))
                if (kin != this && kin.getAttackTarget() == null && Servants.ownerOf(kin) == null
                        && !(kin instanceof EntityGoblinKing) && !(kin instanceof EntityGoblinTrader)) kin.setAttackTarget(getAttackTarget());
        if (rest > 0) rest--;
        if (getAttackTarget() != null && (truce(getAttackTarget())||GoblinBrews.hidesFrom(this,getAttackTarget()))) {
            setAttackTarget(null);
            getNavigator().clearPath();
        }
        dataManager.set(ALERT, getAttackTarget() != null);
        if (ticksExisted >= nextTrick && ticksExisted % 5 == 0 && !held() && !leading()) GoblinTactics.consider(this);
        tricks();
        int move = move();
        if (move != NONE) {
            if (busy()) during(move, since());
            else dataManager.set(MOVE, counter << 6);
        }
        // Standing to work: no sliding along the old path.
        if (planted(move)) getNavigator().clearPath();
    }

    /** What happens at a tick of the movement being played. */
    void during(int move, int tick) {
        if (move == ATTACK && tick == hitTick()) strike(getAttackTarget(), reach(), 1F);
    }

    /** The tick on which the blade of the first attack arrives. */
    int hitTick() { return 6; }

    double reach() { return 2.1; }

    boolean strike(EntityLivingBase target, double reach, float share) {
        if (target == null || !target.isEntityAlive() || getDistance(target) > reach + .4 || !getEntitySenses().canSee(target)) return false;
        float damage = (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * share;
        boolean hit = target.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
        if (hit) {
            target.knockBack(this, .3F, posX - target.posX, posZ - target.posZ);
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .7F, 1.3F);
            struck(target);
        }
        return hit;
    }

    void struck(EntityLivingBase target) {}

    /** Starts the next blow when the target is in reach. */
    void attack() {
        perform(ATTACK);
        rest = 22;
    }

    boolean rested() { return rest <= 0 && !busy(); }

    void rest(int ticks) { rest = ticks; }

    /** Runs at the target and swings when close enough. */
    class Fight extends EntityAIBase {
        private int repath;

        Fight() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            return getAttackTarget() != null && getAttackTarget().isEntityAlive();
        }

        @Override public void resetTask() { getNavigator().clearPath(); }

        @Override public void updateTask() {
            EntityLivingBase target = getAttackTarget();
            // Busy with a trick: the legs belong to that.
            if (target == null || held() || leading()) return;
            getLookHelper().setLookPositionWithEntity(target, 40, 40);
            double distance = getDistance(target);
            if (distance > reach() - .3) {
                if (--repath <= 0 || getNavigator().noPath()) {
                    repath = 6;
                    getNavigator().tryMoveToEntityLiving(target, 1.15);
                }
            } else {
                getNavigator().clearPath();
                faceEntity(target, 40, 40);
            }
            if (rested() && distance <= reach() && getEntitySenses().canSee(target)) attack();
        }
    }

    static boolean hamletRestHours(long worldTime) {
        return Math.floorMod(worldTime,24000L)<12000;
    }

    public boolean hamletSleeping(){return dataManager.get(HAMLET_SLEEP);}
    public boolean hamletStirring(){return dataManager.get(HAMLET_STIR);}
    boolean restingHere(){return hasHamletRoom()&&hamletRestHours(world.getWorldTime());}

    private boolean hasBedroll(){
        return hasHamletRoom()&&world.isBlockLoaded(hamletRoom)
                &&!world.getEntitiesWithinAABB(EntityGoblinProp.class,
                new net.minecraft.util.math.AxisAlignedBB(hamletRoom.north()).grow(.1,.15,.1),
                prop->prop.kind()==EntityGoblinProp.BEDROLL&&!prop.isDead).isEmpty();
    }

    private void wakeHamlet(){
        dataManager.set(HAMLET_SLEEP,false);
        dataManager.set(HAMLET_STIR,false);
        sleepNoise=0;
    }

    void hearWarDrum(BlockPos where, boolean day) {
        if (!isEntityAlive() || getAttackTarget() != null || afraid() || held() || leading()
                || isRiding() || isBeingRidden() || Servants.ownerOf(this) != null) return;
        long now = world.getTotalWorldTime();
        if (day) {
            if (!hamletSleeping()) return;
            wakeHamlet();
            noiseAt = where;
            noiseSource = null;
            investigateUntil = now + 120;
            playSound(NecroSounds.GOBLIN_IDLE, .65F, 1.12F);
        } else if (camp != null && !busy() && (this instanceof EntityGoblinDefender || this instanceof EntityGoblinWarrior)) {
            drumAt = where;
            drumUntil = now + 140;
            drumReturnUntil = drumUntil + 160;
            atNightPost = false;
        }
    }

    void hearHamletNoise(EntityPlayer player,BlockPos where,int points){
        if(!hamletSleeping()||truce(player))return;
        long now=world.getTotalWorldTime();
        if(now>noiseExpires)sleepNoise=0;
        noiseExpires=now+45;
        sleepNoise+=points;
        if(sleepNoise<3){
            if(sleepNoise==points){
                dataManager.set(HAMLET_STIR,true);
                playSound(NecroSounds.GOBLIN_IDLE,.34F,.78F);
            }
            return;
        }
        wakeHamlet();
        noiseAt=where;
        noiseSource=player;
        investigateUntil=now+160;
        playSound(NecroSounds.GOBLIN_IDLE,.78F,1.17F);
    }

    @Override public void setAttackTarget(EntityLivingBase target) {
        if(GoblinBrews.hidesFrom(this,target))return;
        if(target instanceof EntityPlayer&&restingHere()&&world.getTotalWorldTime()>=investigateUntil
                &&getRevengeTarget()!=target)return;
        super.setAttackTarget(target);
    }

    /** Physical paths both ways. Ordinary camps and the goblin king have no room assignment. */
    private class HamletShift extends EntityAIBase {
        private int repath;
        private BlockPos lastDestination;

        HamletShift(){setMutexBits(3);}

        private boolean checkingDrum(){
            return drumAt != null && world.getTotalWorldTime() < drumUntil && !hamletRestHours(world.getWorldTime());
        }

        private boolean returningFromDrum(){
            return camp != null && !hasHamletRoom() && drumReturnUntil > world.getTotalWorldTime();
        }

        @Override public boolean shouldExecute(){
            if(isBeingRidden()||isRiding()||held()||busy()||leading()||afraid()
                    ||getAttackTarget()!=null||Servants.ownerOf(EntityGoblin.this)!=null
                    ||EntityGoblin.this instanceof EntityGoblinTrader&&((EntityGoblinTrader)EntityGoblin.this).getCustomer()!=null)return false;
            if(restingHere())atNightPost=false;
            return checkingDrum() || returningFromDrum() || hasHamletRoom() && (restingHere() || !atNightPost);
        }

        @Override public void startExecuting(){repath=0;lastDestination=null;}
        @Override public void resetTask(){getNavigator().clearPath();}

        @Override public void updateTask(){
            boolean day=restingHere();
            if(!day&&hamletSleeping())wakeHamlet();
            boolean daylightNoise = day && noiseAt != null && world.getTotalWorldTime() < investigateUntil;
            boolean drumNoise = checkingDrum();
            boolean check = daylightNoise || drumNoise;
            if(daylightNoise&&noiseSource!=null&&noiseSource.isEntityAlive()&&!noiseSource.isSneaking()&&!truce(noiseSource)
                    &&getDistanceSq(noiseSource)<22&&getEntitySenses().canSee(noiseSource)){
                if(!(EntityGoblin.this instanceof EntityGoblinTrader))setAttackTarget(noiseSource);
            }
            if(!daylightNoise){noiseAt=null;noiseSource=null;}
            if(!drumNoise)drumAt=null;
            BlockPos to=drumNoise?drumAt:daylightNoise?noiseAt:day?hamletRoom:camp;
            if(to==null||!world.isBlockLoaded(to)||getDistanceSqToCenter(to)>36*36)return;
            if(!to.equals(lastDestination)){lastDestination=to;repath=0;}
            double distance=getDistanceSq(to.getX()+.5,to.getY(),to.getZ()+.5);
            if(check&&distance<2.1){
                getNavigator().clearPath();
                getLookHelper().setLookPosition(to.getX()+.5,to.getY()+.9,to.getZ()+.5,35,30);
                return;
            }
            if(!check&&distance<.70){
                getNavigator().clearPath();
                if(!day){atNightPost=true;drumReturnUntil=0;return;}
                if(hasBedroll()&&!hamletSleeping()&&onGround){
                    // Once the last stride reaches the bed, square up the resting pose with it.
                    setPosition(to.getX()+.5,to.getY(),to.getZ()+.5);
                    motionX=motionZ=0;
                    dataManager.set(HAMLET_SLEEP,true);
                }
                return;
            }
            if(--repath<=0)repath=getNavigator().tryMoveToXYZ(to.getX()+.5,to.getY(),to.getZ()+.5,check?1.13:.92)?35:80;
        }
    }

    @Override protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new Panic());
        habits();
        tasks.addTask(5, new Fight());
        tasks.addTask(6, new HamletShift());
        tasks.addTask(7, new EntityAIWanderAvoidWater(this, .8) {
            /** A goblin with a post never strolls away from it. */
            @javax.annotation.Nullable @Override protected net.minecraft.util.math.Vec3d getPosition() {
                net.minecraft.util.math.Vec3d far = super.getPosition();
                if (!entity.hasHome() || far != null && entity.isWithinHomeDistanceFromPosition(new BlockPos(far))) return far;
                BlockPos home = entity.getHomePosition();
                return net.minecraft.entity.ai.RandomPositionGenerator.findRandomTargetBlockTowards(entity, 6, 3,
                        new net.minecraft.util.math.Vec3d(home.getX() + .5, home.getY(), home.getZ() + .5));
            }
        });
        tasks.addTask(8, new EntityAIWatchClosest(this, EntityPlayer.class, 10) {
            @Override public boolean shouldExecute(){
                return super.shouldExecute()&&!GoblinBrews.hidesFrom(EntityGoblin.this,closestEntity);
            }
            @Override public boolean shouldContinueExecuting(){
                return super.shouldContinueExecuting()&&!GoblinBrews.hidesFrom(EntityGoblin.this,closestEntity);
            }
        });
        tasks.addTask(9, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        hunt();
    }

    /** Whom it picks a fight with on sight. */
    void hunt() {
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, 10, true, false, player -> !restingHere() && !truce(player) && !GoblinBrews.hidesFrom(this,player)));
    }

    /** What this kind of goblin does besides fighting; tasks of priority below 5 go before the fight. */
    abstract void habits();

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(18);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.28);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(20);
    }

    @Override public float getEyeHeight() { return 1.15F; }

    /** Their camps are in the open, so daylight does not stop them. */
    @Override protected boolean isValidLightLevel() { return world.isDaytime() || super.isValidLightLevel(); }

    @Override public float getBlockPathWeight(net.minecraft.util.math.BlockPos pos) { return 0; }

    @Override protected void dropFewItems(boolean player, int looting) {
        int count = rand.nextInt(2 + looting);
        for (int i = 0; i < count; i++) dropItem(Items.LEATHER, 1);
        if (player && rand.nextInt(4) <= looting) dropItem(Items.EMERALD, 1);
    }

    @Override protected float getSoundPitch() { return 1F + (rand.nextFloat() - .5F) * .2F; }

    @Override protected SoundEvent getAmbientSound() { return NecroSounds.GOBLIN_IDLE; }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return NecroSounds.GOBLIN_HURT; }

    @Override protected SoundEvent getDeathSound() { return NecroSounds.GOBLIN_DEATH; }

    /** The tribe stands together, and so do the goblins of one master. */
    boolean sameSide(EntityGoblin other) { return java.util.Objects.equals(Servants.ownerOf(this), Servants.ownerOf(other)); }

    /** Whom it helps: the tribe in the wild, its master and the other servants in service. */
    boolean friend(Entity other) {
        java.util.UUID mine = Servants.ownerOf(this);
        if (mine == null) return other instanceof EntityGoblin && Servants.ownerOf(other) == null;
        return mine.equals(other.getUniqueID()) || mine.equals(Servants.ownerOf(other));
    }

    /** In service: the tricks of its kind and the tribe's own way of swinging instead of the plain servant attack. */
    void servantCombat() {
        for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry : new java.util.ArrayList<>(tasks.taskEntries))
            if (entry.action instanceof net.minecraft.entity.ai.EntityAIAttackMelee) tasks.removeTask(entry.action);
        if (!(this instanceof EntityGoblinKing)) habits();
        tasks.addTask(5, new Fight());
    }

    @Override public boolean isOnSameTeam(Entity other) {
        return other instanceof EntityGoblin && sameSide((EntityGoblin) other) || super.isOnSameTeam(other);
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        // The tribe does not quarrel over a stray blow.
        if (source.getTrueSource() instanceof EntityGoblin && sameSide((EntityGoblin) source.getTrueSource())) return false;
        boolean hit = super.attackEntityFrom(source, amount);
        if (hit && !world.isRemote) {
            if(hamletSleeping()){
                wakeHamlet();
                investigateUntil=world.getTotalWorldTime()+160;
            }
            feud(source.getTrueSource());
            // A blow knocks a hanger-on off; a heap holds until it is shaken.
            if (host != null && pileId == 0 && !isInHeap() && source.getTrueSource() != null) release(true);
        }
        return hit;
    }
}
