package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A hunter for hire. Seven kinds, each fighting its own way: the guard holds the front behind a shield, charges and
 * slams the ground; the mage throws bolts and blinks away; the healer mends one or all; the assassin leaps behind and
 * fades from sight; the archer keeps its distance and looses volleys; the berserker leaps in and rages when hurt; the
 * alchemist throws flasks and shares tonics. None of them raises anything. The same body serves a hired hand, a
 * traveller met in the wilds, a traitor turning on its leader and a shadow raised from one.
 */
public abstract class EntityMercenary extends EntityCreature {
    public enum Kind {
        GUARD(52, 6, .29), MAGE(26, 7, .29), HEALER(32, 0, .3), ASSASSIN(30, 6, .4), ARCHER(28, 5, .31), BERSERK(46, 8, .31),
        ALCHEMIST(30, 5, .29);

        final double health, damage, speed;

        Kind(double health, double damage, double speed) { this.health = health; this.damage = damage; this.speed = speed; }

        public String id() { return "merc_" + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** WAITING offers itself, HIRED follows, TRAITOR attacks its leader, ROBBER runs off with the loot. */
    public static final int WAITING = 0, HIRED = 1, TRAITOR = 2, ROBBER = 3;
    public static final int NONE = 0, ATTACK = 1, ATTACK2 = 2, VEIL = 3;
    /** A living hunter is this many times tougher than the shadow raised from one. */
    private static final double TOUGH = 3;

    private static final DataParameter<Integer> ACT = EntityDataManager.createKey(EntityMercenary.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> START = EntityDataManager.createKey(EntityMercenary.class, DataSerializers.VARINT);

    private int state = WAITING, slot = -1, cooldown, second, skill = 60, flash, provoked, forgetBlows, casts, hidden;
    private boolean group, raging, slam;
    private UUID leader, squad;
    /** What a robber carries away; dropped when it is cut down. */
    private final NBTTagList pack = new NBTTagList();
    private BlockPos escape;
    private int escapeTicks;
    private EntityLivingBase aim;

    EntityMercenary(World world) {
        super(world);
        setSize(.6F, 1.95F);
        experienceValue = 12;
        if (kind() == Kind.HEALER) skill = 0;
    }

    public abstract Kind kind();

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(ACT, NONE);
        dataManager.register(START, 0);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(kind().health);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(kind().damage);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(kind().speed);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32);
        setHealth(getMaxHealth());
    }

    @Override protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(8, new EntityAIWatchClosest(this, EntityPlayer.class, 8));
        if (kind() != Kind.HEALER) targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
    }

    // ------------------------------------------------------------------------------------------------ who it is

    public int act() { return dataManager.get(ACT); }

    public float actTicks(float partial) { return Math.max(0, (int) world.getTotalWorldTime() - dataManager.get(START) + partial); }

    int state() { return state; }

    boolean traitor() { return state == TRAITOR || state == ROBBER; }

    int slot() { return slot; }

    UUID leader() { return leader; }

    UUID squad() { return squad; }

    /** A waiting hunter: one of a squad that offers itself. */
    void waitAt(UUID squad, UUID forWhom, int slot) {
        this.squad = squad;
        this.leader = forWhom;
        this.slot = slot;
        this.state = WAITING;
    }

    void serve(UUID leader, int slot) {
        this.leader = leader;
        this.slot = slot;
        this.state = HIRED;
        this.squad = null;
    }

    /** Makes the hunter as strong as the gate it is to clear. */
    void rank(int rank) {
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(kind().health * TOUGH * (1 + rank * .35));
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(kind().damage * (1 + rank * .18));
        setHealth(getMaxHealth());
    }

    void turnTraitor(@Nullable EntityLivingBase victim) {
        state = TRAITOR;
        aim = null;
        group = false;
        dataManager.set(ACT, NONE);
        getNavigator().clearPath();
        setRevengeTarget(null);
        setAttackTarget(victim);
        // a moment to see the blades come out
        cooldown = second = 30;
        skill = 60;
    }

    void takeLoot(NBTTagList loot) {
        for (int i = 0; i < loot.tagCount(); i++) pack.appendTag(loot.get(i));
    }

    private boolean shadow() { return Servants.ownerOf(this) != null; }

    /** Met out in the world, not at a gate: it walks about, keeps the monsters off and comes over to talk. */
    boolean wild() { return getEntityData().getBoolean("MercWild"); }

    /** No one who has not turned raises a hand against its own leader, however it was struck. */
    @Override public void setAttackTarget(@Nullable EntityLivingBase target) {
        if (leader != null && !shadow()) {
            if (state == TRAITOR) {
                EntityPlayer owner = world.getPlayerEntityByUUID(leader);
                target = owner != null && owner.isEntityAlive() && !owner.isCreative() && !owner.isSpectator()
                        && getDistanceSq(owner) < 96 * 96 ? owner : null;
            } else if (target instanceof EntityPlayer && !traitor()) target = null;
        }
        super.setAttackTarget(kind() == Kind.HEALER ? null : target);
    }

    // ------------------------------------------------------------------------------------------------ living

    private int offerLifetime() { return wild() ? 12000 : 6000; }

    int offerTicksLeft() { return Math.max(0, offerLifetime() - ticksExisted + 1); }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (cooldown > 0) cooldown--;
        if (second > 0) second--;
        if (skill > 0) skill--;
        if (forgetBlows > 0 && --forgetBlows == 0) provoked = 0;
        if (hidden > 0 && --hidden == 0) setInvisible(false);
        if (flash > 0 && --flash == 0) setGlowing(false);
        if (kind() == Kind.BERSERK) rage();
        EntityPlayer master = leader == null ? null : world.getPlayerEntityByUUID(leader);
        if (!shadow() && squad == null && state == HIRED && ticksExisted % 40 == 0 && (master == null || !master.isEntityAlive())) {
            setDead();
            return;
        }
        if (state == WAITING && !shadow()) {
            if (!getEntityData().getBoolean("TavernResident") && ticksExisted > offerLifetime()) setDead();
            else if (wild()) {
                if (kind() == Kind.HEALER) healerTick(master, true);
                else roam(master);
            }
            return;
        }
        if (state == ROBBER) {
            flee();
            return;
        }
        if (kind() != Kind.HEALER && state == TRAITOR && !shadow() && (getAttackTarget() != master || master == null
                || !master.isEntityAlive() || master.isCreative() || master.isSpectator())) {
            setAttackTarget(master);
            if (getAttackTarget() == null) {
                dataManager.set(ACT, NONE);
                aim = null;
                getNavigator().clearPath();
                return;
            }
        }
        if (act() != NONE) {
            perform((int) world.getTotalWorldTime() - dataManager.get(START));
            return;
        }
        if (kind() == Kind.HEALER) {
            healerTick(master, false);
            return;
        }
        if (ticksExisted % 10 == 0) choose(master);
        if (support()) return;
        EntityLivingBase target = getAttackTarget();
        if (target != null && target.isEntityAlive()) fight(target);
        else if (state == HIRED && !shadow() && master != null) follow(master);
    }

    /** Travellers on the road: they stroll, keep the monsters off, and drift towards the one they might serve. */
    private void roam(@Nullable EntityPlayer guest) {
        if (act() != NONE) {
            perform((int) world.getTotalWorldTime() - dataManager.get(START));
            return;
        }
        EntityLivingBase target = getAttackTarget();
        if (ticksExisted % 10 == 0 && (target == null || !target.isEntityAlive())) {
            target = null;
            for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(10, 4, 10)))
                if (mob.isEntityAlive() && mob instanceof IMob && !(mob instanceof EntityMercenary) && Servants.ownerOf(mob) == null
                        && canEntityBeSeen(mob) && (target == null || getDistanceSq(mob) < getDistanceSq(target))) target = mob;
            setAttackTarget(target);
        }
        if (support()) return;
        if (target != null && target.isEntityAlive()) {
            fight(target);
            return;
        }
        stroll(guest);
    }

    private void stroll(@Nullable EntityPlayer guest) {
        double far = guest == null ? 1000 : getDistanceSq(guest);
        if (slot == 0 && far < 7 * 7 && guest instanceof EntityPlayerMP && !getEntityData().getBoolean("MercGreeted")) {
            getEntityData().setBoolean("MercGreeted", true);
            MercenaryCompany.talk((EntityPlayerMP) guest, this);
        }
        if (far < 4 * 4) {
            getNavigator().clearPath();
            getLookHelper().setLookPositionWithEntity(guest, 30, 30);
        } else if (far < 16 * 16) {
            if (ticksExisted % 20 == 0) getNavigator().tryMoveToEntityLiving(guest, .8);
        } else if (ticksExisted % 100 == slot * 7 % 100 && rand.nextBoolean())
            getNavigator().tryMoveToXYZ(posX + rand.nextInt(13) - 6, posY, posZ + rand.nextInt(13) - 6, .8);
    }

    private boolean friend(EntityLivingBase one) {
        if (one == this || one instanceof EntityPlayer && leader != null && !traitor() && one.getUniqueID().equals(leader)) return true;
        return one instanceof EntityMercenary && leader != null && leader.equals(((EntityMercenary) one).leader)
                && ((EntityMercenary) one).traitor() == traitor();
    }

    /** Whom to fight: a traitor its leader; a hired hand what threatens the leader or stands near. */
    private void choose(@Nullable EntityPlayer master) {
        EntityLivingBase target = getAttackTarget();
        if (state == TRAITOR && !shadow()) {
            setAttackTarget(master);
            return;
        }
        if (shadow()) return; // the army's own orders choose for a shadow
        if (target != null && (!target.isEntityAlive() || friend(target) || getDistanceSq(target) > 24 * 24)) setAttackTarget(null);
        if (state != HIRED || master == null) return;
        EntityLivingBase recent = DungeonRetaliation.recent(this, e -> !(e instanceof EntityPlayer)
                && !friend(e) && getDistanceSq(e) <= 24 * 24);
        if (recent != null) {
            if (getAttackTarget() != recent) setAttackTarget(recent);
            return;
        }
        EntityLivingBase worst = master.getRevengeTarget() != null ? master.getRevengeTarget() : master.getLastAttackedEntity();
        if (worst != null && worst.isEntityAlive() && !friend(worst) && !(worst instanceof EntityPlayer)
                && master.ticksExisted - Math.max(master.getRevengeTimer(), master.getLastAttackedEntityTime()) < 100 && getDistanceSq(worst) < 20 * 20) {
            setAttackTarget(worst);
            return;
        }
        if (getAttackTarget() != null) return;
        EntityLivingBase best = null;
        for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(14, 4, 14))) {
            if (!mob.isEntityAlive() || Servants.ownerOf(mob) != null || friend(mob)) continue;
            boolean foe = mob instanceof IMob || mob.getAttackTarget() == master || mob.getEntityData().hasKey(GateDungeon.TAG)
                    || mob instanceof EntityMercenary && ((EntityMercenary) mob).traitor();
            if (foe && canEntityBeSeen(mob) && (best == null || getDistanceSq(mob) < getDistanceSq(best))) best = mob;
        }
        setAttackTarget(best);
    }

    private void follow(EntityPlayer master) {
        double far = getDistanceSq(master);
        // one with treason in mind hangs back
        double near = MercenaryCompany.plots(this) ? 7 : 3.5;
        if (far > 26 * 26) {
            Vec3d back = Vec3d.fromPitchYaw(0, master.rotationYaw).scale(-2);
            if (!attemptTeleport(master.posX + back.x, master.posY + .5, master.posZ + back.z))
                setPositionAndUpdate(master.posX, master.posY, master.posZ);
        } else if (far > near * near) {
            if (ticksExisted % 5 == 0 || getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(master, far > 90 ? 1.3 : 1);
        } else getNavigator().clearPath();
    }

    // ------------------------------------------------------------------------------------------------ the trades

    /** What a supporter does before any blow: true when it has started on it. */
    private boolean support() {
        if (kind() == Kind.ALCHEMIST && skill == 0 && getAttackTarget() != null) {
            group = true;
            start(ATTACK);
            skill = 300;
            return true;
        }
        return false;
    }

    /** The berserker, hurt past half, stops holding anything back. */
    private void rage() {
        if (raging || shadow() || getHealth() > getMaxHealth() * .5F) return;
        raging = true;
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(kind().speed * 1.3);
        EntityMercFx.show(world, EntityMercFx.RAGE, this);
        playSound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, .5F, 1.6F);
    }

    private void fight(EntityLivingBase target) {
        getLookHelper().setLookPositionWithEntity(target, 30, 30);
        double range = getDistanceSq(target);
        boolean sees = canEntityBeSeen(target);
        double reach = 1.8 + target.width * .5 + (kind() == Kind.GUARD || kind() == Kind.BERSERK ? .5 : 0);
        switch (kind()) {
            case MAGE:
                // too close: gone in a flicker to the other side
                if (range < 4 * 4 && skill == 0 && blink(target)) return;
                keepAway(target, range, sees, 5, 13);
                if (cooldown == 0 && sees && range < 18 * 18) { aim = target; start(ATTACK); cooldown = 36; }
                return;
            case ARCHER:
                if (range < 5 * 5 && second == 0 && onGround) {
                    leap(getPositionVector().subtract(target.getPositionVector()).normalize().scale(6), .4);
                    second = 70;
                    return;
                }
                keepAway(target, range, sees, 7, 16);
                if (cooldown == 0 && sees && range < 22 * 22) {
                    aim = target;
                    boolean volley = skill == 0;
                    start(volley ? ATTACK2 : ATTACK);
                    if (volley) skill = 140;
                    cooldown = 30;
                }
                return;
            case ALCHEMIST:
                keepAway(target, range, sees, 5, 11);
                if (cooldown == 0 && sees && range < 14 * 14) { aim = target; group = false; start(ATTACK); cooldown = 50; }
                return;
            case HEALER: return; // never convert an order into an attack
            case ASSASSIN:
                if (second == 0 && onGround && sees && range > 2.5 * 2.5 && range < 11 * 11) {
                    // a low leap to the far side of the target, out of sight on the way
                    Vec3d behind = target.getPositionVector().subtract(Vec3d.fromPitchYaw(0, target.rotationYaw).scale(1.6));
                    EntityMercFx.show(world, EntityMercFx.BLINK, this);
                    leap(behind.subtract(getPositionVector()), .36);
                    setInvisible(true);
                    hidden = 30;
                    second = 70;
                    cooldown = 8;
                    return;
                }
                break;
            case BERSERK:
                if (slam && onGround) {
                    slam = false;
                    aim = target;
                    start(ATTACK2);
                    return;
                }
                if (skill == 0 && onGround && sees && range > 3.5 * 3.5 && range < 11 * 11) {
                    leap(target.getPositionVector().subtract(getPositionVector()), .5);
                    slam = true;
                    skill = raging ? 80 : 140;
                    return;
                }
                break;
            case GUARD:
                if (second == 0 && target instanceof EntityLiving && !shadow()) {
                    // it calls the enemies round it onto its shield
                    for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(8, 3, 8)))
                        if (mob != this && !friend(mob) && mob.getAttackTarget() != null && friend(mob.getAttackTarget())) mob.setAttackTarget(this);
                    second = 60;
                }
                if (skill == 0 && sees && onGround && range < 3.5 * 3.5) {
                    aim = target;
                    start(ATTACK2);
                    skill = 150;
                    return;
                }
                if (cooldown == 0 && sees && onGround && range > 4 * 4 && range < 10 * 10) {
                    // the shield charge
                    aim = target;
                    start(ATTACK);
                    leap(target.getPositionVector().subtract(getPositionVector()), .2);
                    cooldown = 50;
                    return;
                }
                break;
            default:
        }
        if (range > reach * reach) {
            if (ticksExisted % 4 == 0 || getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(target, raging ? 1.3 : 1.15);
        } else {
            getNavigator().clearPath();
            if (cooldown == 0 && sees) {
                aim = target;
                start(ATTACK);
                cooldown = kind() == Kind.ASSASSIN ? 17 : kind() == Kind.BERSERK && raging ? 18 : 26;
            }
        }
    }

    private void keepAway(EntityLivingBase target, double range, boolean sees, double least, double most) {
        if (range < least * least && ticksExisted % 8 == 0) retreat(target, 7);
        else if (range > most * most || !sees) getNavigator().tryMoveToEntityLiving(target, 1.1);
        else if (range >= least * least) getNavigator().clearPath();
    }

    private void leap(Vec3d way, double up) {
        motionX = way.x * .19;
        motionY = up;
        motionZ = way.z * .19;
        velocityChanged = true;
        playSound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, .35F, 1.8F);
    }

    private boolean blink(EntityLivingBase from) {
        Vec3d away = getPositionVector().subtract(from.getPositionVector()).normalize();
        for (int i = 0; i < 4; i++) {
            Vec3d to = getPositionVector().add(away.rotateYaw((float) (i * .7 * (i % 2 == 0 ? 1 : -1))).scale(8));
            EntityMercFx.show(world, EntityMercFx.BLINK, this);
            if (attemptTeleport(to.x, posY + 1, to.z)) {
                EntityMercFx.show(world, EntityMercFx.BLINK, this);
                playSound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, .6F, 1.6F);
                skill = 110;
                return true;
            }
        }
        skill = 30;
        return false;
    }

    private void retreat(EntityLivingBase from, double to) {
        Vec3d away = getPositionVector().subtract(from.getPositionVector()).normalize().scale(to * .7);
        getNavigator().tryMoveToXYZ(posX + away.x, posY, posZ + away.z, 1.2);
    }

    private boolean tends(EntityLivingBase one) {
        if (!one.isEntityAlive() || !friend(one) && !(shadow() && one.getUniqueID().equals(Servants.ownerOf(this)))) return false;
        // a traitor tends only its fellows
        return !(traitor() && one instanceof EntityPlayer);
    }

    // A medic tracks danger independently of attack orders. No combat target is ever set.
    private EntityLivingBase danger;
    private static final int CIRCLE_RANGE = 8, VEIL_TICKS = 60, VEIL_COOLDOWN = 360;

    private boolean patient(EntityLivingBase one) {
        if (!one.isEntityAlive() || one instanceof EntityPlayer && ((EntityPlayer) one).isSpectator() || one.world != world || one.getHealth() >= one.getMaxHealth()) return false;
        if (one == this) return true;
        UUID owner = Servants.ownerOf(this);
        if (owner != null) {
            if (owner.equals(one.getUniqueID()) || owner.equals(Servants.ownerOf(one))) return true;
            if (!(one instanceof EntityMercenary)) return false;
            EntityMercenary other = (EntityMercenary) one;
            return !other.traitor() && other.state == HIRED && owner.equals(other.leader);
        }
        if (one instanceof EntityMercenary && squad != null && squad.equals(((EntityMercenary) one).squad))
            return traitor() == ((EntityMercenary) one).traitor();
        if (Servants.ownerOf(one) != null) return !traitor() && state == HIRED && Servants.ownerOf(one).equals(leader);
        return tends(one);
    }

    @Nullable private EntityLivingBase nearestDanger(@Nullable EntityPlayer master) {
        EntityLivingBase threat = traitor() && !shadow() && master != null && !master.isCreative() && !master.isSpectator()
                && master.isEntityAlive() && getDistanceSq(master) <= 49 ? master : null;
        EntityLivingBase recent = getRevengeTarget();
        if (recent != null && recent.isEntityAlive() && ticksExisted - getRevengeTimer() < 80
                && getDistanceSq(recent) <= 49 && !friend(recent) && !recent.getUniqueID().equals(Servants.ownerOf(this))) threat = recent;
        for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(7, 4, 7))) {
            if (!mob.isEntityAlive() || friend(mob) || getDistanceSq(mob) > 49 || Servants.ownerOf(mob) != null) continue;
            if ((mob instanceof IMob || mob.getAttackTarget() == this || mob instanceof EntityMercenary && ((EntityMercenary) mob).traitor() != traitor())
                    && (threat == null || getDistanceSq(mob) < getDistanceSq(threat)) && canEntityBeSeen(mob)) threat = mob;
        }
        return threat;
    }

    private void losePursuit() {
        for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(24, 10, 24))) {
            if (mob.getRevengeTarget() == this) mob.setRevengeTarget(null);
            if (mob.getAttackTarget() == this) {
                mob.setAttackTarget(null);
                mob.getNavigator().clearPath();
            }
        }
    }

    private void healerTick(@Nullable EntityPlayer master, boolean travelling) {
        if (act() != NONE) { // travelling healers run before the common action dispatch
            perform((int) world.getTotalWorldTime() - dataManager.get(START));
            return;
        }
        if (ticksExisted % 5 == 0 || ticksExisted == 1 || hurtTime == maxHurtTime - 1) danger = nearestDanger(master);
        if (danger != null && (!danger.isEntityAlive() || danger.world != world || getDistanceSq(danger) > 64)) danger = null;
        if (hidden > 0) {
            if (hidden % 4 == 0) losePursuit();
            if (danger != null && ticksExisted % 6 == 0) retreat(danger, 7);
            return;
        }
        if (danger != null && second == 0 && getDistanceSq(danger) < 25 && (hurtTime > 0 || getHealth() < getMaxHealth() * .65F)) {
            aim = this;
            start(VEIL);
            second = VEIL_COOLDOWN;
            return;
        }
        if ((cooldown == 0 || skill == 0) && (ticksExisted % 5 == 0 || ticksExisted == 1)) {
            EntityLivingBase worst = null;
            int nearby = 0;
            for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(14, 4, 14))) {
                if (!patient(one) || getDistanceSq(one) > 196 || (one != this && !canEntityBeSeen(one))) continue;
                if (getDistanceSq(one) <= CIRCLE_RANGE * CIRCLE_RANGE) nearby++;
                if (worst == null || one.getHealth() / one.getMaxHealth() < worst.getHealth() / worst.getMaxHealth()) worst = one;
            }
            if (nearby >= 2 && skill == 0) {
                aim = this;
                start(ATTACK2);
                skill = 240;
                cooldown = Math.max(cooldown, 60);
                return;
            }
            if (worst != null && cooldown == 0) {
                aim = worst;
                start(ATTACK);
                cooldown = 80;
                return;
            }
        }
        if (danger != null && getDistanceSq(danger) < 25) {
            if (ticksExisted % 6 == 0 || getNavigator().noPath()) retreat(danger, 7);
        } else if (travelling) stroll(master);
        else if (state == HIRED && !shadow() && master != null) follow(master);
    }

    private void healingCast(int act, int age, boolean there) {
        if (act == VEIL && age == 7) {
            heal(3);
            EntityMercFx.show(world, EntityMercFx.VEIL, this);
            hidden = VEIL_TICKS;
            setInvisible(true);
            losePursuit();
        } else if (act == ATTACK && age == 9) {
            if (!there || !patient(aim) || getDistanceSq(aim) > 196 || (aim != this && !canEntityBeSeen(aim))) return;
            aim.heal(5 + aim.getMaxHealth() * .12F);
            EntityMercFx.show(world, EntityMercFx.MEND, aim);
        } else if (act == ATTACK2 && age == 18) {
            for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(CIRCLE_RANGE, 4, CIRCLE_RANGE)))
                if (patient(one) && getDistanceSq(one) <= CIRCLE_RANGE * CIRCLE_RANGE && (one == this || canEntityBeSeen(one)))
                    mend(one, 4 + one.getMaxHealth() * .10F);
            EntityMercFx.show(world, EntityMercFx.GROVE, this);
        } else return;
        playSound(SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, .9F, act == VEIL ? .75F : act == ATTACK ? 1.65F : 1.15F);
    }

    private void start(int act) {
        dataManager.set(START, (int) world.getTotalWorldTime());
        dataManager.set(ACT, act);
        getNavigator().clearPath();
    }

    /** Ticks each movement takes; the clips in docs/art/mercenaries.js are as long. */
    private int length(int act) {
        switch (kind()) {
            case MAGE: return 26;
            case HEALER: return act == VEIL ? 8 : act == ATTACK ? 16 : 30;
            case ASSASSIN: return 16;
            case ARCHER: return act == ATTACK ? 22 : 28;
            case BERSERK: return act == ATTACK ? 20 : 18;
            case ALCHEMIST: return 22;
            default: return 20;
        }
    }

    /** The blows and spells land on fixed ticks of their clips. */
    private void perform(int age) {
        int act = act(), length = length(act);
        getNavigator().clearPath();
        // a charging shield keeps its speed
        if (kind() != Kind.GUARD || act != ATTACK || age > 9) {
            motionX *= .6;
            motionZ *= .6;
        }
        if (aim != null && aim != this && age < 14) {
            float wanted = SpiderAim.yaw(posX, posZ, aim.getPositionVector());
            rotationYaw = renderYawOffset = rotationYawHead = SpiderAim.turn(rotationYaw, wanted, 24);
        }
        float damage = (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        boolean there = aim != null && aim.isEntityAlive();
        switch (kind()) {
            case MAGE:
                // every third cast is three bolts at once
                if (age == 16 && there) {
                    boolean fan = ++casts % 3 == 0;
                    for (int i = fan ? -1 : 0; i <= (fan ? 1 : 0); i++) EntityMercFx.bolt(this, aim, fan ? damage * .7F : damage, i * 35);
                }
                break;
            case HEALER:
                healingCast(act, age, there);
                break;
            case ARCHER:
                if (there && (act == ATTACK ? age == 13 : age == 13 || age == 18 || age == 23)) EntityMercFx.arrow(this, aim, damage);
                break;
            case ALCHEMIST:
                if (age == 12) {
                    if (group) tonic();
                    else if (there) EntityMercFx.flask(this, aim, damage);
                }
                break;
            case BERSERK:
                if (age == (act == ATTACK ? 9 : 5)) {
                    float hard = raging ? damage * 1.4F : damage;
                    if (act == ATTACK) strike(hard, 3.2, .7F, EntityMercFx.SLASH, false);
                    else strike(hard * 1.2F, 3.6, 1F, EntityMercFx.WAVE, true);
                }
                break;
            case GUARD:
                if (act == ATTACK) {
                    if (age == 9) strike(damage * .8F, 2.9, 1.3F, EntityMercFx.BASH, false);
                } else if (age == 10) {
                    // the shield into the ground: everyone round it reels
                    for (EntityLivingBase one : strike(damage, 4.2, 1.1F, EntityMercFx.WAVE, true))
                        one.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 50, 2));
                }
                break;
            default:
                if (age == 6 || age == 11) {
                    boolean back = behind(aim);
                    for (EntityLivingBase one : strike(damage * (back ? 1.2F : .75F), 2.5, .15F, EntityMercFx.SLASH, false))
                        if (back) one.addPotionEffect(new PotionEffect(MobEffects.POISON, 70, 0));
                }
        }
        if (age >= length) {
            dataManager.set(ACT, NONE);
            aim = null;
            group = false;
        }
    }

    private void mend(EntityLivingBase one, float much) {
        one.heal(much);
        EntityMercFx.show(world, EntityMercFx.HEAL, one);
    }

    /** A flask shared round: its friends strike harder and run faster for a while. */
    private void tonic() {
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(10, 4, 10))) {
            if (!tends(one)) continue;
            one.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 200, 0));
            one.addPotionEffect(new PotionEffect(MobEffects.SPEED, 200, 0));
            EntityMercFx.show(world, EntityMercFx.HEAL, one);
        }
        playSound(SoundEvents.ENTITY_SPLASH_POTION_BREAK, .8F, 1.3F);
    }

    private boolean behind(@Nullable EntityLivingBase target) {
        if (target == null) return false;
        Vec3d look = Vec3d.fromPitchYaw(0, target.renderYawOffset), to = getPositionVector().subtract(target.getPositionVector());
        return look.x * to.x + look.z * to.z < 0;
    }

    /** A blow in front, or all round; returns whom it hurt. */
    private List<EntityLivingBase> strike(float damage, double reach, float push, int effect, boolean round) {
        Vec3d course = Vec3d.fromPitchYaw(0, rotationYaw);
        List<EntityLivingBase> hurt = new ArrayList<>();
        EntityMercFx.show(world, effect, this);
        playSound(effect == EntityMercFx.BASH || effect == EntityMercFx.WAVE ? SoundEvents.ITEM_SHIELD_BLOCK
                : SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .9F, .9F + rand.nextFloat() * .2F);
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(reach, 1, reach))) {
            if (one == this || one != aim && (friend(one) || !(one instanceof IMob) && !(traitor() && one.getUniqueID().equals(leader)))) continue;
            double x = one.posX - posX, z = one.posZ - posZ, away = Math.sqrt(x * x + z * z);
            if (away > reach + one.width * .5 || !round && away > .7 && (x * course.x + z * course.z) / away < .35) continue;
            // a player keeps the usual moment of grace and takes a little less: several traitors at once stay survivable
            boolean player = one instanceof EntityPlayer;
            if (!player) one.hurtResistantTime = 0;
            if (one.attackEntityFrom(DamageSource.causeMobDamage(this), player ? damage * .75F : damage)) {
                one.knockBack(this, push, round ? -x : -course.x, round ? -z : -course.z);
                hurt.add(one);
            }
        }
        return hurt;
    }

    private void flee() {
        escapeTicks++;
        if (escape == null) { setDead(); return; }
        if (escapeTicks % 10 == 1 || getNavigator().noPath()) getNavigator().tryMoveToXYZ(escape.getX() + .5, escape.getY(), escape.getZ() + .5, 1.25);
        boolean there = getDistanceSq(escape) < 4;
        if (there || escapeTicks > 500) {
            playSound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, .7F, .8F);
            MercenaryCompany.escaped(this);
            setDead();
        }
    }

    // ------------------------------------------------------------------------------------------------ harm and talk

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        net.minecraft.entity.Entity by = source.getTrueSource();
        if (!world.isRemote && !shadow()) {
            if (by instanceof EntityMercenary && leader != null && leader.equals(((EntityMercenary) by).leader)
                    && ((EntityMercenary) by).traitor() == traitor()) return false;
            // tavern raiders are the one enemy a waiting host cannot be shielded from
            if (state == WAITING && !wild() && by != null && !(by instanceof EntityPlayer) && !by.getEntityData().hasKey("TavernRaiderOf")) return false;
        }
        // the shield stops most of what comes from the front
        if (kind() == Kind.GUARD && source.getImmediateSource() != null && !source.isUnblockable()) {
            Vec3d look = Vec3d.fromPitchYaw(0, renderYawOffset), to = source.getImmediateSource().getPositionVector().subtract(getPositionVector());
            if (look.x * to.x + look.z * to.z > 0) {
                amount *= .3F;
                playSound(SoundEvents.ITEM_SHIELD_BLOCK, .5F, 1.2F);
            }
        }
        // a hunter does not fall to one blow, whatever it is dealt with
        if (!shadow() && !source.canHarmInCreative()) amount = Math.min(amount, getMaxHealth() * (kind() == Kind.GUARD ? .14F : .22F));
        boolean hit = super.attackEntityFrom(source, amount);
        // a stray blow is forgiven; only one after another, without a pause, is taken to heart
        if (hit && !world.isRemote && !shadow() && !traitor() && isEntityAlive() && by instanceof EntityPlayerMP
                && leader != null && by.getUniqueID().equals(leader)) {
            forgetBlows = 200;
            MercenaryCompany.struck(this, (EntityPlayerMP) by, ++provoked);
        }
        return hit;
    }

    @Override protected boolean processInteract(EntityPlayer player, EnumHand hand) {
        if (hand != EnumHand.MAIN_HAND || shadow() || state != WAITING) return super.processInteract(player, hand);
        if (!world.isRemote && player instanceof EntityPlayerMP) MercenaryCompany.talk((EntityPlayerMP) player, this, true);
        return true;
    }

    @Override public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (world.isRemote) return;
        for (int i = 0; i < pack.tagCount(); i++) entityDropItem(new ItemStack(pack.getCompoundTagAt(i)), .5F);
        while (pack.tagCount() > 0) pack.removeTag(pack.tagCount() - 1);
        MercenaryCompany.fell(this);
    }

    @Override protected boolean canDespawn() { return false; }

    @Override protected net.minecraft.util.SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PLAYER_HURT; }

    // ------------------------------------------------------------------------------------------------ keeping

    /** The bodies of a squad are remade from the leader's record, so they are not saved with the world. */
    @Override public boolean writeToNBTOptional(NBTTagCompound tag) {
        if (!shadow() && (state == HIRED || state == WAITING) && leader != null) return false;
        return super.writeToNBTOptional(tag);
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (kind() == Kind.HEALER) {
            tag.setInteger("MercVeilCD", second);
            tag.setInteger("MercMendCD", cooldown);
            tag.setInteger("MercCircleCD", skill);
            if (hidden > 0) tag.setBoolean("MercVeiled", true);
        }
        tag.setInteger("MercState", state);
        tag.setInteger("MercSlot", slot);
        if (leader != null) tag.setUniqueId("MercLeader", leader);
        tag.setTag("MercPack", pack.copy());
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (kind() == Kind.HEALER) {
            getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(0);
            second = MathHelper.clamp(tag.getInteger("MercVeilCD"), 0, VEIL_COOLDOWN);
            cooldown = MathHelper.clamp(tag.getInteger("MercMendCD"), 0, 80);
            skill = MathHelper.clamp(tag.getInteger("MercCircleCD"), 0, 240);
            if (tag.getBoolean("MercVeiled")) { hidden = 0; setInvisible(false); }
        }
        state = tag.getInteger("MercState");
        slot = tag.getInteger("MercSlot");
        if (tag.hasUniqueId("MercLeader")) leader = tag.getUniqueId("MercLeader");
        NBTTagList saved = tag.getTagList("MercPack", 10);
        for (int i = 0; i < saved.tagCount(); i++) pack.appendTag(saved.get(i));
    }

    /** A glint for a moment, when the hunter is picked out. */
    void flash(int ticks) {
        setGlowing(true);
        flash = ticks;
    }

    @Nullable
    static EntityMercenary create(World world, int kind) {
        switch (MathHelper.clamp(kind, 0, Kind.values().length - 1)) {
            case 0: return new Guard(world);
            case 1: return new Mage(world);
            case 2: return new Healer(world);
            case 3: return new Assassin(world);
            case 4: return new Archer(world);
            case 5: return new Berserk(world);
            default: return new Alchemist(world);
        }
    }

    public static final class Guard extends EntityMercenary implements IEntityAdditionalSpawnData {
        private static final int HOST_APPEARANCE = 1;
        private boolean clientTavernHost;

        public Guard(World world) { super(world); }
        @Override public Kind kind() { return Kind.GUARD; }

        public boolean tavernHostAppearance() {
            return world.isRemote ? clientTavernHost : getEntityData().getBoolean("TavernHost");
        }

        // The tavern assigns this permanent role before spawning. Old saves already have the ForgeData flag.
        // Transmit only an optional trailing display byte, not the tag, UUID, equipment or a new registry entry.
        @Override public void writeSpawnData(ByteBuf buffer) {
            if (tavernHostAppearance()) buffer.writeByte(HOST_APPEARANCE);
        }

        @Override public void readSpawnData(ByteBuf buffer) {
            clientTavernHost = buffer.readableBytes() == 1 && buffer.readUnsignedByte() == HOST_APPEARANCE;
        }
    }

    public static final class Mage extends EntityMercenary {
        public Mage(World world) { super(world); }
        @Override public Kind kind() { return Kind.MAGE; }
    }

    public static final class Healer extends EntityMercenary {
        public Healer(World world) { super(world); }
        @Override public boolean attackEntityAsMob(net.minecraft.entity.Entity target) { return false; }
        @Override public Kind kind() { return Kind.HEALER; }
    }

    public static final class Assassin extends EntityMercenary {
        public Assassin(World world) { super(world); }
        @Override public Kind kind() { return Kind.ASSASSIN; }
    }

    public static final class Archer extends EntityMercenary {
        public Archer(World world) { super(world); }
        @Override public Kind kind() { return Kind.ARCHER; }
    }

    public static final class Berserk extends EntityMercenary implements IEntityAdditionalSpawnData {
        private static final int BARD_APPEARANCE = 1;
        private boolean clientTavernBard;

        public Berserk(World world) { super(world); }
        @Override public Kind kind() { return Kind.BERSERK; }

        public boolean tavernBardAppearance() {
            if (world.isRemote) return clientTavernBard;
            NBTTagCompound data = getEntityData();
            return data.getBoolean("TavernBard") && data.getBoolean("TavernResident") && !data.getBoolean("TavernHost");
        }

        // Only the existing role set before spawn gets an optional appearance byte.
        @Override public void writeSpawnData(ByteBuf buffer) {
            if (tavernBardAppearance()) buffer.writeByte(BARD_APPEARANCE);
        }

        @Override public void readSpawnData(ByteBuf buffer) {
            clientTavernBard = buffer.readableBytes() == 1 && buffer.readUnsignedByte() == BARD_APPEARANCE;
        }
    }

    public static final class Alchemist extends EntityMercenary {
        public Alchemist(World world) { super(world); }
        @Override public Kind kind() { return Kind.ALCHEMIST; }
    }
}
