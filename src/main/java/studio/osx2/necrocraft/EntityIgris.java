package studio.osx2.necrocraft;

import java.util.EnumSet;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.network.play.server.SPacketPlayerPosLook;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Igris as an opponent. Fast: a blow throws the player aside, a step puts him on the far side to meet them with the
 * next one. He lifts them by the throat until they click themselves free, and when they put their weapon away he puts
 * away his own and fights with his hands.
 *
 * Raised as a shadow he keeps every one of these moves, uses them on his owner's enemies and picks the next one himself.
 */
public class EntityIgris extends EntityWitherSkeleton {
    public static final int NONE = 0, SLASH = 1, RISE = 2, SLAM = 3, PUNCH = 4, HOOK = 5, KICK = 6, REACH = 7,
            CHOKE = 8, THROW = 9, CHANGE = 10, DASH = 11, STAGGER = 12, SIT = 13, STAND = 14;
    /** Ticks each move lasts, and the tick at which a blow lands. */
    private static final int[] LASTS = {0, 11, 11, 20, 8, 8, 11, 9, 70, 13, 14, 5, 30, 0, 36};
    private static final int[] LANDS = {0, 5, 5, 8, 3, 3, 5, 5, 0, 5, 0, 0, 0, 0, 0};
    /** Status bytes for the client's effects. */
    public static final byte HIT = 70, HEAVY = 71, STEP = 72, SEIZE = 73;

    public static final long CHOKE_INPUT = 1L << 60;
    public static final int CHOKE_CLICKS = 18, CHOKE_TICKS = 70;
    private static long nextChoke;

    private static final DataParameter<Integer> MOVE = EntityDataManager.createKey(EntityIgris.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> BARE = EntityDataManager.createKey(EntityIgris.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SERVES = EntityDataManager.createKey(EntityIgris.class, DataSerializers.BOOLEAN);
    /** In service: the one lifted by the throat, and how he chooses whom to fight. */
    private EntityLivingBase prey;
    /** Only attacks begun against a recorded retaliator pin an additional victim. */
    private EntityLivingBase retaliationVictim;
    private final ShadowHunt hunt = new ShadowHunt();
    private int stance;

    private int sequence, moveTicks, rest = 45, chokeRest = 120, dashRest, unarmed, armed;
    /** Which blow of the chain is playing: 0, 1, 2; and whether the one before it landed. */
    private int chain;
    private boolean landed;
    private Vec3d thrown = Vec3d.ZERO;
    private EntityPlayerMP held;
    private long chokeId, lastClick;
    private int clicks;

    public EntityIgris(World world) {
        super(world);
        experienceValue = 60;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(MOVE, 0);
        dataManager.register(BARE, false);
        dataManager.register(SERVES, false);
    }

    public boolean serves() { return dataManager.get(SERVES); }

    /** Called when he is made a servant: he moves himself, so the plain melee habit given to every monster goes. */
    void servantTasks() {
        for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry : new java.util.ArrayList<>(tasks.taskEntries))
            if (entry.action instanceof net.minecraft.entity.ai.EntityAIAttackMelee) tasks.removeTask(entry.action);
        dataManager.set(SERVES, true);
        experienceValue = 0;
        if (enthroned()) play(NONE);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.34);
    }

    /** He is driven from onLivingUpdate; the skeleton's own sword and bow habits are left out. */
    @Override public void setCombatTask() {}

    @Override public boolean attackEntityAsMob(Entity target) { return false; }

    /** The move in the low five bits; the rest counts, so that the same move twice in a row is seen as new. */
    public int moveWord() { return dataManager.get(MOVE); }
    public int move() { return moveWord() & 31; }
    public boolean bare() { return dataManager.get(BARE); }

    private void play(int move) {
        sequence++;
        moveTicks = 0;
        dataManager.set(MOVE, sequence << 5 | move);
    }

    // ------------------------------------------------------------------------------------------------ on the throne

    /** How near a player must come before he rises. */
    private static final double WAKES = 24;

    public boolean enthroned() { return move() == SIT; }

    void enthrone() {
        play(SIT);
        face(posX, posZ - 4);
    }

    private void sit() {
        getNavigator().clearPath();
        setAttackTarget(null);
        motionX = motionZ = 0;
        face(posX, posZ - 4);
        if (ticksExisted % 5 != 0) return;
        EntityPlayer near = world.getClosestPlayerToEntity(this, WAKES);
        if (near != null && !near.isSpectator()) rise(near);
    }

    private void rise(EntityPlayer by) {
        play(STAND);
        rest = LASTS[STAND] + 10;
        if (by != null && !by.isSpectator()) setAttackTarget(by);
        sound(NecroSounds.WAKE, 3F, 1F);
        sound(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 2F, .5F);
        if (by != null) by.sendStatusMessage(new TextComponentTranslation("necrocraft.igris.wakes"), true);
    }

    /** Struck where he sits, he rises at once. */
    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        float before = getHealth() + getAbsorptionAmount();
        boolean hurt = super.attackEntityFrom(source, amount);
        if (!world.isRemote && !serves() && hurt && getHealth() + getAbsorptionAmount() < before)
            DungeonRetaliation.remember(this, source);
        if (hurt && !world.isRemote && enthroned())
            rise(source.getTrueSource() instanceof EntityPlayer ? (EntityPlayer) source.getTrueSource() : null);
        return hurt;
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (enthroned()) {
            sit();
            return;
        }
        // He gets to his feet whether or not anybody still holds his attention.
        if (move() == STAND) {
            getNavigator().clearPath();
            motionX = motionZ = 0;
            if (++moveTicks >= LASTS[STAND]) play(NONE);
            return;
        }
        if (!serves()) SpiderCombat.noticeCreative(this);
        if (rest > 0) rest--;
        if (chokeRest > 0) chokeRest--;
        if (dashRest > 0) dashRest--;
        if (held != null) {
            choke();
            return;
        }
        if (prey != null) {
            hang();
            return;
        }
        if (serves() && ticksExisted % 5 == 0 && move() != REACH) hunt.look(this);
        EntityLivingBase target = getAttackTarget(), selected = null;
        if (!serves() && move() == NONE) {
            retaliationVictim = null;
            boolean gateBoss = dimension == GateSystem.ID && getEntityData().getInteger(GateDungeon.TAG) > 0
                    && getEntityData().getBoolean("NecroCraftGateBoss");
            selected = DungeonRetaliation.recent(this, e -> gateBoss || !(e instanceof EntityPlayer));
            if (selected != null) target = selected;
        } else if (retaliationVictim != null) {
            // Lost/friendly/removed target: finish the animation, never aim this blow at somebody else.
            target = DungeonRetaliation.legal(this, retaliationVictim) ? retaliationVictim : null;
        }
        if (target == null || !target.isEntityAlive()) {
            if (move() != NONE && ++moveTicks >= LASTS[move()]) play(NONE);
            return;
        }
        if (serves()) shift(target);
        else watchHands(target);
        if (move() != NONE) {
            act(target);
            return;
        }
        pursue(target);
        if (selected != null && move() != NONE) retaliationVictim = selected;
    }

    // ------------------------------------------------------------------------------------------------ hands or steel

    private static boolean weapon(EntityLivingBase target) {
        Item item = target.getHeldItemMainhand().getItem();
        return item instanceof ItemSword || item instanceof ItemAxe;
    }

    /** A player who stays without a weapon is answered in kind; a glance at the inventory is not enough. */
    private void watchHands(EntityLivingBase target) {
        if (!(target instanceof EntityPlayer)) return;
        if (weapon(target)) {
            unarmed = 0;
            armed++;
        } else {
            armed = 0;
            unarmed++;
        }
        if (move() != NONE) return;
        if (!bare() && unarmed >= 40 || bare() && armed >= 60) {
            dataManager.set(BARE, !bare());
            play(CHANGE);
            sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, .5F);
            sound(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1F, .6F);
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX, posY + 1.2, posZ, 24, .5, .6, .5, .02D);
            if (target instanceof EntityPlayer) ((EntityPlayer) target).sendStatusMessage(
                    new TextComponentTranslation(bare() ? "necrocraft.igris.bare" : "necrocraft.igris.armed"), true);
        }
    }

    // ------------------------------------------------------------------------------------------------ in service

    /** Mobs carry no sword to put away, so he changes between steel and hands of his own accord. */
    private void shift(EntityLivingBase target) {
        stance++;
        if (move() != NONE || stance < (bare() ? 160 : 360)) return;
        stance = 0;
        dataManager.set(BARE, !bare());
        play(CHANGE);
        sound(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1F, .6F);
        ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX, posY + 1.2, posZ, 24, .5, .6, .5, .02D);
    }

    private static boolean liftable(EntityLivingBase target) {
        return target instanceof EntityLiving && target.isNonBoss() && target.height <= 2.6F && target.width <= 1.5F && !target.isRiding();
    }

    /** A shadow's blows weigh what its training has made them. */
    private float strength(double share) {
        return (float) (getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * share);
    }

    private boolean harm(EntityLivingBase target, float damage) {
        target.hurtResistantTime = 0;
        return target.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
    }

    /** The throat of a monster: held up, squeezed and thrown away. */
    private void hang() {
        EntityLivingBase victim = prey;
        if (!victim.isEntityAlive() || victim.world != world || getDistanceSq(victim) > 36 || getAttackTarget() != victim) {
            prey = null;
            chokeRest = 100;
            play(NONE);
            return;
        }
        moveTicks++;
        getNavigator().clearPath();
        motionX = motionZ = 0;
        face(victim.posX, victim.posZ);
        Vec3d ahead = Vec3d.fromPitchYaw(0, rotationYaw);
        double x = posX + ahead.x * .98, y = posY + .85, z = posZ + ahead.z * .98;
        if (world.getCollisionBoxes(victim, victim.getEntityBoundingBox().offset(x - victim.posX, y - victim.posY, z - victim.posZ)).isEmpty())
            victim.setPositionAndUpdate(x, y, z);
        victim.motionX = victim.motionY = victim.motionZ = 0;
        victim.fallDistance = 0;
        if (moveTicks % 10 == 0) {
            harm(victim, strength(.35));
            sound(NecroSounds.CHOKE, 1.3F, 1F);
        }
        if (moveTicks < 32) return;
        prey = null;
        harm(victim, strength(1));
        victim.motionX = ahead.x * 1.6;
        victim.motionZ = ahead.z * 1.6;
        victim.motionY = .5;
        victim.velocityChanged = true;
        chokeRest = 160;
        play(THROW);
        world.setEntityState(this, HEAVY);
        sound(NecroSounds.SLAM, 1.4F, 1.2F);
    }

    // ------------------------------------------------------------------------------------------------ moving and choosing

    private void pursue(EntityLivingBase target) {
        double distance = getDistance(target);
        face(target.posX, target.posZ);
        if (distance > 3) {
            if (ticksExisted % 4 == 0 || getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(target, 1.25);
            if (distance > 5.5 && distance < 20 && dashRest == 0 && rest == 0 && canEntityBeSeen(target)) {
                Vec3d from = new Vec3d(posX - target.posX, 0, posZ - target.posZ).normalize();
                if (step(target.posX + from.x * 2, target.posY, target.posZ + from.z * 2, target)) {
                    dashRest = bare() ? 40 : 60;
                    play(DASH);
                }
            }
            return;
        }
        getNavigator().clearPath();
        if (rest > 0 || !canEntityBeSeen(target)) return;
        boolean throat = serves() ? liftable(target)
                : target instanceof EntityPlayerMP && !((EntityPlayer) target).isSpectator();
        if (throat && chokeRest == 0 && (bare() || rand.nextInt(3) == 0)) {
            play(REACH);
            sound(SoundEvents.ENTITY_WITHER_SKELETON_AMBIENT, 1.2F, .5F);
            return;
        }
        chain = 0;
        play(bare() ? PUNCH : SLASH);
    }

    private void act(EntityLivingBase target) {
        int move = move();
        moveTicks++;
        getNavigator().clearPath();
        motionX = motionZ = 0;
        // He turns with the player until the blow is on its way.
        if (moveTicks < LANDS[move] - 1) face(target.posX, target.posZ);
        if (LANDS[move] > 0 && moveTicks == LANDS[move]) {
            if (move == REACH) seize(target);
            else if (move != THROW) blow(target, move);
        }
        // The next of the chain begins while the player is still in the air.
        if (landed && chain < 2 && moveTicks == LANDS[move] + 4) {
            double x = target.posX + thrown.x * 2.1, z = target.posZ + thrown.z * 2.1;
            if (step(x, target.posY, z, target) || step(target.posX - thrown.x * 2.1, target.posY, target.posZ - thrown.z * 2.1, target)) {
                chain++;
                play(chain == 1 ? bare() ? HOOK : RISE : bare() ? KICK : SLAM);
                landed = false;
                return;
            }
            landed = false;
        }
        if (move() == move && moveTicks >= LASTS[move]) {
            play(NONE);
            if (move != DASH && move != CHANGE) rest = move == STAGGER ? 10 : serves() ? bare() ? 4 : 8 : bare() ? 14 : 20;
        }
    }

    // ------------------------------------------------------------------------------------------------ blows

    private void blow(EntityLivingBase target, int move) {
        boolean heavy = move == SLAM || move == KICK;
        sound(move >= PUNCH ? NecroSounds.BLOW : NecroSounds.SLASH, 1.4F, heavy ? .8F : .95F + rand.nextFloat() * .15F);
        Vec3d to = new Vec3d(target.posX - posX, 0, target.posZ - posZ);
        double reach = move == SLAM ? 4.6 : 4;
        if (to.lengthVector() > reach || Math.abs(target.posY - posY) > 2.5 || !canEntityBeSeen(target)) return;
        Vec3d away = to.lengthVector() < .05 ? getLookVec() : to.normalize();
        if (!heavy && away.dotProduct(Vec3d.fromPitchYaw(0, rotationYaw)) < .2) return;
        float damage = serves() ? strength(move == SLAM ? 1.4 : move == KICK ? 1.1 : move >= PUNCH ? .55 : .8)
                : move == SLAM ? 7 : move == KICK ? 6 : move >= PUNCH ? 3 : 4;
        // A raised shield stops the blow, and with it the rest of the chain.
        if (!harm(target, damage)) return;
        if (serves() && move == SLAM) cleave(target, damage * .6F);
        // The first two throw to the side, first one way and then back; the last one throws straight off.
        Vec3d side = new Vec3d(-away.z, 0, away.x).scale(chain == 1 ? -1 : 1);
        thrown = heavy ? away : side;
        double force = heavy ? 1.5 : 1.05;
        target.motionX = thrown.x * force;
        target.motionZ = thrown.z * force;
        target.motionY = heavy ? .55 : .36;
        target.velocityChanged = true;
        landed = !heavy;
        world.setEntityState(this, heavy ? HEAVY : HIT);
        sound(SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.2F, heavy ? .6F : 1.1F);
        WorldServer server = (WorldServer) world;
        server.spawnParticle(EnumParticleTypes.CRIT, target.posX, target.posY + 1, target.posZ, 24, .3, .4, .3, .6D);
        server.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, target.posX, target.posY + 1, target.posZ, 1, 0, 0, 0, 0D);
        if (heavy) {
            server.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, target.posX, target.posY + .2, target.posZ, 18, .6, .1, .6, .12D);
            sound(NecroSounds.SLAM, 1.4F, 1F);
        }
    }

    /** The great blow of a shadow also catches the monsters crowding round its mark. */
    private void cleave(EntityLivingBase mark, float damage) {
        NamedShadows.sweeping = true;
        try {
            for (EntityLiving near : world.getEntitiesWithinAABB(EntityLiving.class, mark.getEntityBoundingBox().grow(3, 1, 3))) {
                if (near == this || near == mark || !(near instanceof IMob) || !ServantAi.isAttackable(near)) continue;
                if (harm(near, damage)) near.knockBack(this, .8F, posX - near.posX, posZ - near.posZ);
            }
        } finally {
            NamedShadows.sweeping = false;
        }
    }

    /** A short step through the air to a free place with ground under it. */
    private boolean step(double x, double y, double z, EntityLivingBase target) {
        for (int lift = 0; lift >= -3; lift--) {
            BlockPos below = new BlockPos(x, y + lift - .5, z);
            if (!world.getBlockState(below).getMaterial().blocksMovement()) continue;
            double floor = below.getY() + 1;
            if (!world.getCollisionBoxes(this, getEntityBoundingBox().offset(x - posX, floor - posY, z - posZ)).isEmpty()) continue;
            WorldServer server = (WorldServer) world;
            Vec3d way = new Vec3d(x - posX, floor - posY, z - posZ);
            for (int i = 0; i < 10; i++) {
                Vec3d at = way.scale(i / 10.0);
                server.spawnParticle(EnumParticleTypes.REDSTONE, posX + at.x, posY + 1.1 + at.y, posZ + at.z, 2, .15, .45, .15, 0D);
            }
            world.setEntityState(this, STEP);
            setPositionAndUpdate(x, floor, z);
            face(target.posX, target.posZ);
            server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, floor + .3, z, 8, .3, .1, .3, .01D);
            sound(NecroSounds.STEP, 1F, 1.1F);
            return true;
        }
        return false;
    }

    private void face(double x, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(z - posZ, x - posX)) - 90;
        rotationYaw = renderYawOffset = rotationYawHead = yaw;
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        world.playSound(null, posX, posY + 1, posZ, sound, getSoundCategory(), volume, pitch);
    }

    // ------------------------------------------------------------------------------------------------ by the throat

    private void seize(EntityLivingBase target) {
        if (serves()) {
            if (!liftable(target) || getDistance(target) > 3.6 || !canEntityBeSeen(target)) {
                chokeRest = 40;
                return;
            }
            prey = target;
            play(CHOKE);
            sound(SoundEvents.ENTITY_PLAYER_BIG_FALL, 1.4F, .6F);
            return;
        }
        if (!(target instanceof EntityPlayerMP) || getDistance(target) > 3.6 || !canEntityBeSeen(target)
                || target.isRiding() || ((EntityPlayerMP) target).isSpectator()) {
            chokeRest = 60;
            return;
        }
        held = (EntityPlayerMP) target;
        chokeId = CHOKE_INPUT | ++nextChoke;
        clicks = 0;
        lastClick = 0;
        play(CHOKE);
        world.setEntityState(this, SEIZE);
        sound(SoundEvents.ENTITY_PLAYER_BIG_FALL, 1.4F, .6F);
        send();
    }

    /** One click of the button counts at most once a tick. */
    static void click(EntityPlayerMP player, long id) {
        for (Entity entity : player.world.loadedEntityList) {
            if (!(entity instanceof EntityIgris)) continue;
            EntityIgris igris = (EntityIgris) entity;
            long now = player.world.getTotalWorldTime();
            if (igris.held != player || igris.chokeId != id || now == igris.lastClick) continue;
            igris.lastClick = now;
            igris.clicks++;
            igris.send();
            return;
        }
    }

    public static boolean isChokeInput(long id) { return id > 0 && (id & CHOKE_INPUT) != 0; }

    private void send() {
        if (held == null || held.connection == null) return;
        BestiaryProgressNetwork.sendQueenGrip(held, chokeId, Math.min(100, clicks * 100 / CHOKE_CLICKS),
                Math.max(0, CHOKE_TICKS - moveTicks), world.getTotalWorldTime() - lastClick <= 7);
    }

    private void choke() {
        EntityPlayerMP player = held;
        if (!player.isEntityAlive() || player.world != world || player.connection == null || getDistanceSq(player) > 36
                || player.isSpectator()) {
            release();
            play(NONE);
            return;
        }
        moveTicks++;
        getNavigator().clearPath();
        motionX = motionZ = 0;
        Vec3d ahead = Vec3d.fromPitchYaw(0, rotationYaw);
        double x = posX + ahead.x * .98, y = posY + .85, z = posZ + ahead.z * .98;
        if (!world.getCollisionBoxes(player, player.getEntityBoundingBox().offset(x - player.posX, y - player.posY, z - player.posZ)).isEmpty()) {
            x = posX;
            z = posZ;
        }
        // The view is left to the player: only the place is set.
        player.connection.setPlayerLocation(x, y, z, 0, 0, EnumSet.of(SPacketPlayerPosLook.EnumFlags.X_ROT, SPacketPlayerPosLook.EnumFlags.Y_ROT));
        player.motionX = player.motionY = player.motionZ = 0;
        player.fallDistance = 0;
        if (moveTicks % 14 == 0) {
            player.hurtResistantTime = 0;
            player.attackEntityFrom(DamageSource.causeMobDamage(this).setDamageBypassesArmor(), 1.5F);
            sound(NecroSounds.CHOKE, 1.3F, 1F);
        }
        if (held == null) return;
        if (clicks >= CHOKE_CLICKS) {
            send();
            release();
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.igris.free"), true);
            player.motionX = ahead.x * .9;
            player.motionZ = ahead.z * .9;
            player.motionY = .3;
            player.velocityChanged = true;
            chokeRest = 240;
            play(STAGGER);
            sound(SoundEvents.ITEM_SHIELD_BREAK, 1F, .7F);
        } else if (moveTicks >= CHOKE_TICKS) {
            release();
            player.hurtResistantTime = 0;
            player.attackEntityFrom(DamageSource.causeMobDamage(this), 9);
            player.motionX = ahead.x * 1.7;
            player.motionZ = ahead.z * 1.7;
            player.motionY = .5;
            player.velocityChanged = true;
            chokeRest = 240;
            play(THROW);
            world.setEntityState(this, HEAVY);
            sound(NecroSounds.SLAM, 1.4F, 1.2F);
        } else if (moveTicks % 3 == 0) send();
    }

    private void release() {
        if (held != null && held.connection != null) BestiaryProgressNetwork.sendQueenGrip(held, chokeId, 0, -1, false);
        held = null;
    }

    @Override public void onDeath(DamageSource cause) {
        if (!world.isRemote) release();
        super.onDeath(cause);
        if (!world.isRemote && Servants.ownerOf(this) == null) NamedShadows.fallen(this, ServantType.IGRIS);
    }

    @Override public void setDead() {
        if (!world.isRemote) release();
        super.setDead();
    }

    @Override public void onRemovedFromWorld() {
        if (!world.isRemote) release();
        super.onRemovedFromWorld();
    }

    @Override public boolean canBePushed() { return held == null && !enthroned(); }

    @Override public void fall(float distance, float multiplier) {}

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        dataManager.set(BARE, tag.getBoolean("IgrisBare"));
        if (tag.getBoolean("IgrisThrone")) play(SIT);
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("IgrisBare", !serves() && bare());
        tag.setBoolean("IgrisThrone", enthroned());
    }

    @SideOnly(Side.CLIENT)
    @Override public void handleStatusUpdate(byte id) {
        if (id >= HIT && id <= SEIZE) studio.osx2.necrocraft.client.IgrisEffects.status(this, id);
        else super.handleStatusUpdate(id);
    }
}
