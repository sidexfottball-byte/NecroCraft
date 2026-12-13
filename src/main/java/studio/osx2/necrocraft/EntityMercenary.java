package studio.osx2.necrocraft;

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
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A hunter for hire. Four kinds, each fighting its own way: the guard holds the front behind a shield, the mage throws
 * bolts from afar, the healer mends the others and its leader, the assassin darts behind the enemy. None of them raises
 * anything. The same body serves a hired hand, a traitor turning on its leader and a shadow raised from one.
 */
public abstract class EntityMercenary extends EntityCreature {
    public enum Kind {
        GUARD(48, 5, .29), MAGE(24, 6, .28), HEALER(30, 3, .29), ASSASSIN(30, 5, .34);

        final double health, damage, speed;

        Kind(double health, double damage, double speed) { this.health = health; this.damage = damage; this.speed = speed; }

        public String id() { return "merc_" + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** WAITING offers itself at a gate, HIRED follows, TRAITOR attacks its leader, ROBBER runs off with the loot. */
    public static final int WAITING = 0, HIRED = 1, TRAITOR = 2, ROBBER = 3;
    public static final int NONE = 0, ATTACK = 1, ATTACK2 = 2;

    private static final DataParameter<Integer> ACT = EntityDataManager.createKey(EntityMercenary.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> START = EntityDataManager.createKey(EntityMercenary.class, DataSerializers.VARINT);

    private int state = WAITING, slot = -1, cooldown, second, flash, provoked;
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
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
    }

    // ------------------------------------------------------------------------------------------------ who it is

    public int act() { return dataManager.get(ACT); }

    public float actTicks(float partial) { return Math.max(0, (int) world.getTotalWorldTime() - dataManager.get(START) + partial); }

    int state() { return state; }

    boolean traitor() { return state == TRAITOR || state == ROBBER; }

    int slot() { return slot; }

    UUID leader() { return leader; }

    UUID squad() { return squad; }

    /** A waiting hunter: one of a squad that offers itself at a gate. */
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
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(kind().health * (1 + rank * .35));
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(kind().damage * (1 + rank * .18));
        setHealth(getMaxHealth());
    }

    void turnTraitor(@Nullable EntityLivingBase victim) {
        state = TRAITOR;
        setAttackTarget(victim);
        // a moment to see the blades come out
        cooldown = second = 30;
    }

    void rob(NBTTagList loot, BlockPos way) {
        state = ROBBER;
        for (int i = 0; i < loot.tagCount(); i++) pack.appendTag(loot.get(i));
        escape = way;
        escapeTicks = 0;
        setAttackTarget(null);
    }

    private boolean shadow() { return Servants.ownerOf(this) != null; }

    // ------------------------------------------------------------------------------------------------ living

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (cooldown > 0) cooldown--;
        if (second > 0) second--;
        if (flash > 0 && --flash == 0) setGlowing(false);
        EntityPlayer master = leader == null ? null : world.getPlayerEntityByUUID(leader);
        if (!shadow() && squad == null && state == HIRED && ticksExisted % 40 == 0 && (master == null || !master.isEntityAlive())) {
            setDead();
            return;
        }
        if (state == WAITING && !shadow()) {
            if (ticksExisted > 6000) setDead();
            return;
        }
        if (state == ROBBER) {
            flee();
            return;
        }
        if (act() != NONE) {
            perform((int) world.getTotalWorldTime() - dataManager.get(START));
            return;
        }
        if (ticksExisted % 10 == 0) choose(master);
        EntityLivingBase target = getAttackTarget();
        if (kind() == Kind.HEALER && cooldown == 0) {
            EntityLivingBase hurt = wounded();
            if (hurt != null) {
                aim = hurt;
                start(ATTACK);
                cooldown = 110;
                return;
            }
        }
        if (target != null && target.isEntityAlive()) fight(target);
        else if (state == HIRED && !shadow() && master != null) follow(master);
    }

    private boolean friend(EntityLivingBase one) {
        if (one == this || one instanceof EntityPlayer && leader != null && one.getUniqueID().equals(leader)) return true;
        return one instanceof EntityMercenary && leader != null && leader.equals(((EntityMercenary) one).leader)
                && ((EntityMercenary) one).traitor() == traitor();
    }

    /** Whom to fight: a traitor its leader; a hired hand what threatens the leader or stands near. */
    private void choose(@Nullable EntityPlayer master) {
        EntityLivingBase target = getAttackTarget();
        if (state == TRAITOR && !shadow()) {
            if (master != null && master.isEntityAlive() && !master.isCreative() && getDistanceSq(master) < 40 * 40) setAttackTarget(master);
            else if (target == null || !target.isEntityAlive()) setAttackTarget(null);
            return;
        }
        if (shadow()) return; // the army's own orders choose for a shadow
        if (target != null && (!target.isEntityAlive() || friend(target) || getDistanceSq(target) > 24 * 24)) setAttackTarget(null);
        if (state != HIRED || master == null) return;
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

    private void fight(EntityLivingBase target) {
        getLookHelper().setLookPositionWithEntity(target, 30, 30);
        double range = getDistanceSq(target);
        boolean sees = canEntityBeSeen(target);
        double reach = 1.8 + target.width * .5 + (kind() == Kind.GUARD ? .4 : 0);
        switch (kind()) {
            case MAGE:
                if (range < 5 * 5 && ticksExisted % 8 == 0) retreat(target, 7);
                else if (range > 13 * 13 || !sees) getNavigator().tryMoveToEntityLiving(target, 1);
                else if (range >= 5 * 5) getNavigator().clearPath();
                if (cooldown == 0 && sees && range < 16 * 16) { aim = target; start(ATTACK); cooldown = 46; }
                return;
            case HEALER:
                // keeps out of the thick of it and only strikes what reaches it
                if (range < 4 * 4 && ticksExisted % 8 == 0) retreat(target, 6);
                else if (range > 10 * 10) getNavigator().tryMoveToEntityLiving(target, 1);
                if (second == 0 && sees && range < 12 * 12) { aim = target; start(ATTACK2); second = 60; }
                return;
            case ASSASSIN:
                if (second == 0 && onGround && sees && range > 3 * 3 && range < 9 * 9) {
                    // a low leap to the far side of the target
                    Vec3d behind = target.getPositionVector().subtract(Vec3d.fromPitchYaw(0, target.rotationYaw).scale(1.6));
                    Vec3d jump = behind.subtract(getPositionVector());
                    motionX = jump.x * .19;
                    motionY = .36;
                    motionZ = jump.z * .19;
                    second = 90;
                    cooldown = 8;
                    playSound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, .35F, 1.8F);
                    return;
                }
                break;
            case GUARD:
                if (second == 0 && target instanceof EntityLiving && !shadow()) {
                    // it calls the enemies round it onto its shield
                    for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, getEntityBoundingBox().grow(7, 3, 7)))
                        if (mob != this && !friend(mob) && mob.getAttackTarget() != null && friend(mob.getAttackTarget())) mob.setAttackTarget(this);
                    second = 80;
                }
                break;
            default:
        }
        if (range > reach * reach) {
            if (ticksExisted % 4 == 0 || getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(target, 1.15);
        } else {
            getNavigator().clearPath();
            if (cooldown == 0 && sees) {
                aim = target;
                boolean other = kind() == Kind.GUARD && rand.nextBoolean();
                start(other ? ATTACK2 : ATTACK);
                cooldown = kind() == Kind.ASSASSIN ? 22 : 30;
            }
        }
    }

    private void retreat(EntityLivingBase from, double to) {
        Vec3d away = getPositionVector().subtract(from.getPositionVector()).normalize().scale(to * .7);
        getNavigator().tryMoveToXYZ(posX + away.x, posY, posZ + away.z, 1.15);
    }

    @Nullable
    private EntityLivingBase wounded() {
        EntityLivingBase worst = null;
        float lowest = .75F;
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(12, 4, 12))) {
            if (!one.isEntityAlive() || !friend(one) && !(shadow() && one.getUniqueID().equals(Servants.ownerOf(this)))) continue;
            // a traitor tends only its fellows
            if (traitor() && one instanceof EntityPlayer) continue;
            float left = one.getHealth() / one.getMaxHealth();
            if (left < lowest) {
                lowest = left;
                worst = one;
            }
        }
        return worst;
    }

    private void start(int act) {
        dataManager.set(START, (int) world.getTotalWorldTime());
        dataManager.set(ACT, act);
        getNavigator().clearPath();
    }

    /** The blows and spells land on fixed ticks of their clips. */
    private void perform(int age) {
        int act = act(), length = kind() == Kind.MAGE ? 26 : kind() == Kind.HEALER ? (act == ATTACK ? 30 : 26) : kind() == Kind.ASSASSIN ? 16 : 20;
        getNavigator().clearPath();
        motionX *= .6;
        motionZ *= .6;
        if (aim != null && aim != this && age < 14) {
            float wanted = SpiderAim.yaw(posX, posZ, aim.getPositionVector());
            rotationYaw = renderYawOffset = rotationYawHead = SpiderAim.turn(rotationYaw, wanted, 24);
        }
        float damage = (float) getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        switch (kind()) {
            case MAGE:
                if (age == 16 && aim != null && aim.isEntityAlive()) EntityMercFx.bolt(this, aim, damage);
                break;
            case HEALER:
                if (act == ATTACK && age == 18 && aim != null && aim.isEntityAlive()) {
                    aim.heal(4 + aim.getMaxHealth() * .15F);
                    EntityMercFx.show(world, EntityMercFx.HEAL, aim);
                    playSound(SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, .9F, 1.5F);
                } else if (act == ATTACK2 && age == 16 && aim != null && aim.isEntityAlive()) EntityMercFx.bolt(this, aim, damage);
                break;
            case GUARD:
                if (age == 10) strike(act == ATTACK ? damage * .8F : damage, 2.9, act == ATTACK ? 1.1F : .4F,
                        act == ATTACK ? EntityMercFx.BASH : EntityMercFx.SLASH);
                break;
            default:
                if (age == 6 || age == 11) strike(damage * (behind(aim) ? 1.1F : .7F), 2.4, .15F, EntityMercFx.SLASH);
        }
        if (age >= length) {
            dataManager.set(ACT, NONE);
            aim = null;
        }
    }

    private boolean behind(@Nullable EntityLivingBase target) {
        if (target == null) return false;
        Vec3d look = Vec3d.fromPitchYaw(0, target.renderYawOffset), to = getPositionVector().subtract(target.getPositionVector());
        return look.x * to.x + look.z * to.z < 0;
    }

    private void strike(float damage, double reach, float push, int effect) {
        Vec3d course = Vec3d.fromPitchYaw(0, rotationYaw);
        EntityMercFx.show(world, effect, this);
        playSound(effect == EntityMercFx.BASH ? SoundEvents.ITEM_SHIELD_BLOCK : SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .9F,
                .9F + rand.nextFloat() * .2F);
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(reach, 1, reach))) {
            if (one == this || one != aim && (friend(one) || !(one instanceof IMob))) continue;
            double x = one.posX - posX, z = one.posZ - posZ, away = Math.sqrt(x * x + z * z);
            if (away > reach + one.width * .5 || away > .7 && (x * course.x + z * course.z) / away < .35) continue;
            // a player keeps the usual moment of grace and takes less: two or three traitors at once must be survivable
            boolean player = one instanceof EntityPlayer;
            if (!player) one.hurtResistantTime = 0;
            if (one.attackEntityFrom(DamageSource.causeMobDamage(this), player ? damage * .55F : damage))
                one.knockBack(this, push, -course.x, -course.z);
        }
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
        if (!world.isRemote && !shadow()) {
            net.minecraft.entity.Entity by = source.getTrueSource();
            boolean leaders = by != null && leader != null && by.getUniqueID().equals(leader);
            if (by instanceof EntityMercenary && leader != null && leader.equals(((EntityMercenary) by).leader)
                    && ((EntityMercenary) by).traitor() == traitor()) return false;
            if (state == WAITING && by != null && !(by instanceof EntityPlayer)) return false;
            if (state == HIRED && leaders && by instanceof EntityPlayerMP) MercenaryCompany.struck(this, (EntityPlayerMP) by, ++provoked);
        }
        // the shield stops most of what comes from the front
        if (kind() == Kind.GUARD && source.getImmediateSource() != null && !source.isUnblockable()) {
            Vec3d look = Vec3d.fromPitchYaw(0, renderYawOffset), to = source.getImmediateSource().getPositionVector().subtract(getPositionVector());
            if (look.x * to.x + look.z * to.z > 0) {
                amount *= .45F;
                playSound(SoundEvents.ITEM_SHIELD_BLOCK, .5F, 1.2F);
            }
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override protected boolean processInteract(EntityPlayer player, EnumHand hand) {
        if (hand != EnumHand.MAIN_HAND || shadow() || state != WAITING) return super.processInteract(player, hand);
        if (!world.isRemote && player instanceof EntityPlayerMP) MercenaryCompany.talk((EntityPlayerMP) player, this);
        return true;
    }

    @Override public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (world.isRemote) return;
        for (int i = 0; i < pack.tagCount(); i++) entityDropItem(new ItemStack(pack.getCompoundTagAt(i)), .5F);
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
        tag.setInteger("MercState", state);
        tag.setInteger("MercSlot", slot);
        if (leader != null) tag.setUniqueId("MercLeader", leader);
        tag.setTag("MercPack", pack.copy());
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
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
        switch (MathHelper.clamp(kind, 0, 3)) {
            case 0: return new Guard(world);
            case 1: return new Mage(world);
            case 2: return new Healer(world);
            default: return new Assassin(world);
        }
    }

    public static final class Guard extends EntityMercenary {
        public Guard(World world) { super(world); }
        @Override public Kind kind() { return Kind.GUARD; }
    }

    public static final class Mage extends EntityMercenary {
        public Mage(World world) { super(world); }
        @Override public Kind kind() { return Kind.MAGE; }
    }

    public static final class Healer extends EntityMercenary {
        public Healer(World world) { super(world); }
        @Override public Kind kind() { return Kind.HEALER; }
    }

    public static final class Assassin extends EntityMercenary {
        public Assassin(World world) { super(world); }
        @Override public Kind kind() { return Kind.ASSASSIN; }
    }
}
