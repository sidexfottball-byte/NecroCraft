package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Bellion, the Grand Marshal, as an opponent. His blade comes apart into a chain: he throws it across the hall and drags
 * back whoever it catches, whirls it round himself, drives it into the floor so that it bursts out under the feet, leaps
 * from far off and calls the dead to stand with him.
 *
 * Raised as a shadow he keeps every one of these moves and uses them on his owner's enemies.
 */
public class EntityBellion extends EntityWitherSkeleton {
    public static final int NONE = 0, CLEAVE = 1, BACK = 2, TEMPEST = 3, LASH = 4, ERUPT = 5, LEAP = 6, RALLY = 7,
            STAGGER = 8, KNEEL = 9, STAND = 10;
    /** Ticks each move lasts, and the tick at which it strikes. */
    private static final int[] LASTS = {0, 14, 14, 24, 28, 34, 30, 40, 32, 0, 44};
    private static final int[] LANDS = {0, 5, 5, 7, 10, 12, 18, 20, 0, 0, 0};
    /** How far the chain reaches when thrown and when whirled. */
    public static final float LASH_REACH = 14, TEMPEST_REACH = 7;
    private static final double WAKES = 22;

    private static final DataParameter<Integer> MOVE = EntityDataManager.createKey(EntityBellion.class, DataSerializers.VARINT);
    private static final DataParameter<Float> CHAIN = EntityDataManager.createKey(EntityBellion.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> SERVES = EntityDataManager.createKey(EntityBellion.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> FURY = EntityDataManager.createKey(EntityBellion.class, DataSerializers.BOOLEAN);

    private final ShadowHunt hunt = new ShadowHunt();
    private EntityLivingBase retaliationVictim;
    private final Set<EntityLivingBase> caught = new HashSet<>();
    private int sequence, moveTicks, rest = 30, lashRest = 40, eruptRest = 100, leapRest = 60, tempestRest = 80, rallyRest;
    /** How many of his two calls to the dead have been made. */
    private int calls;
    private Vec3d from, to;

    public EntityBellion(World world) {
        super(world);
        experienceValue = 90;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(MOVE, 0);
        dataManager.register(CHAIN, 0F);
        dataManager.register(SERVES, false);
        dataManager.register(FURY, false);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.31);
    }

    public boolean serves() { return dataManager.get(SERVES); }
    /** Below half of his life he hurries. */
    public boolean fury() { return dataManager.get(FURY); }
    public int moveWord() { return dataManager.get(MOVE); }
    public int move() { return moveWord() & 31; }
    /** How far the thrown chain goes before a wall stops it. */
    public float chain() { return dataManager.get(CHAIN); }
    public boolean kneeling() { return move() == KNEEL; }

    /** He is driven from onLivingUpdate; the skeleton's own habits are left out. */
    @Override public void setCombatTask() {}

    @Override public boolean attackEntityAsMob(Entity target) { return false; }

    /** Called when he is made a servant. */
    void servantTasks() {
        for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(tasks.taskEntries))
            if (entry.action instanceof net.minecraft.entity.ai.EntityAIAttackMelee) tasks.removeTask(entry.action);
        dataManager.set(SERVES, true);
        experienceValue = 0;
        if (kneeling()) play(NONE);
    }

    private void play(int move) {
        sequence++;
        moveTicks = 0;
        caught.clear();
        setNoGravity(false);
        dataManager.set(MOVE, sequence << 5 | move);
    }

    // ------------------------------------------------------------------------------------------------ waiting

    /** He waits on one knee before the empty throne, his back to whoever comes in. */
    void kneel() {
        play(KNEEL);
        turn(0);
    }

    private void wake(EntityPlayer by) {
        play(STAND);
        rest = LASTS[STAND] + 10;
        if (by != null && !by.isSpectator()) setAttackTarget(by);
        sound(NecroSounds.WAKE, 3F, .75F);
        sound(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 2F, .4F);
        if (by != null) by.sendStatusMessage(new TextComponentTranslation("necrocraft.bellion.wakes"), true);
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        // Off balance he is open.
        float before = getHealth() + getAbsorptionAmount();
        boolean hurt = super.attackEntityFrom(source, move() == STAGGER ? amount * 1.5F : amount);
        if (!world.isRemote && !serves() && hurt && getHealth() + getAbsorptionAmount() < before)
            DungeonRetaliation.remember(this, source);
        if (hurt && !world.isRemote && kneeling())
            wake(source.getTrueSource() instanceof EntityPlayer ? (EntityPlayer) source.getTrueSource() : null);
        return hurt;
    }

    // ------------------------------------------------------------------------------------------------ choosing

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (kneeling()) {
            getNavigator().clearPath();
            setAttackTarget(null);
            motionX = motionZ = 0;
            turn(0);
            if (ticksExisted % 5 != 0) return;
            EntityPlayer near = world.getClosestPlayerToEntity(this, WAKES);
            if (near != null && !near.isSpectator()) wake(near);
            return;
        }
        if (move() == STAND) {
            getNavigator().clearPath();
            motionX = motionZ = 0;
            moveTicks++;
            // He rises first, and only then turns round.
            if (moveTicks > 18 && moveTicks <= 30) turn((moveTicks - 18) * 15);
            if (moveTicks >= LASTS[STAND]) play(NONE);
            return;
        }
        if (!serves()) SpiderCombat.noticeCreative(this);
        if (rest > 0) rest--;
        if (lashRest > 0) lashRest--;
        if (eruptRest > 0) eruptRest--;
        if (leapRest > 0) leapRest--;
        if (tempestRest > 0) tempestRest--;
        if (rallyRest > 0) rallyRest--;
        if (!serves() && !fury() && getHealth() < getMaxHealth() / 2) dataManager.set(FURY, true);
        if (serves() && ticksExisted % 5 == 0) hunt.look(this);
        EntityLivingBase target = getAttackTarget(), selected = null;
        if (!serves() && move() == NONE) {
            retaliationVictim = null;
            boolean gateBoss = dimension == GateSystem.ID && getEntityData().getInteger(GateDungeon.TAG) > 0
                    && getEntityData().getBoolean("NecroCraftGateBoss");
            selected = DungeonRetaliation.recent(this, e -> gateBoss || !(e instanceof EntityPlayer));
            if (selected != null) target = selected;
        } else if (retaliationVictim != null) {
            target = DungeonRetaliation.legal(this, retaliationVictim) ? retaliationVictim : null;
        }
        if (move() != NONE) {
            act(target);
            return;
        }
        if (target == null || !target.isEntityAlive()) return;
        pursue(target);
        if (selected != null && move() != NONE && move() != RALLY) retaliationVictim = selected;
    }

    private void pursue(EntityLivingBase target) {
        double distance = getDistance(target);
        face(target.posX, target.posZ);
        boolean sees = canEntityBeSeen(target);
        if (rest == 0 && mayCall()) {
            play(RALLY);
            sound(NecroSounds.WAKE, 2.5F, .9F);
            return;
        }
        if (rest == 0 && sees && Math.abs(target.posY - posY) < 4) {
            if (distance <= 4.5) {
                if (tempestRest == 0 && (crowd(TEMPEST_REACH - 1) > 1 || rand.nextInt(4) == 0)) tempest();
                else play(CLEAVE);
                return;
            }
            if (distance > 7 && distance < 24 && eruptRest == 0 && rand.nextBoolean()) {
                eruptRest = fury() ? 110 : 180;
                play(ERUPT);
                return;
            }
            if (distance > 6 && distance < 18 && leapRest == 0 && rand.nextBoolean()) {
                leapRest = fury() ? 90 : 150;
                play(LEAP);
                return;
            }
            if (distance < LASH_REACH - 1 && lashRest == 0) {
                lashRest = fury() ? 55 : 90;
                dataManager.set(CHAIN, LASH_REACH);
                play(LASH);
                sound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 2F, .5F);
                return;
            }
        }
        if (distance > 3) {
            if (ticksExisted % 4 == 0 || getNavigator().noPath()) getNavigator().tryMoveToEntityLiving(target, fury() ? 1.25 : 1.05);
        } else getNavigator().clearPath();
    }

    /** His own call comes twice in a fight; a shadow calls its comrades whenever there are some to hear. */
    private boolean mayCall() {
        if (rallyRest > 0) return false;
        if (serves()) return !comrades().isEmpty();
        return calls < 2 && getHealth() < getMaxHealth() * (calls == 0 ? .7F : .35F);
    }

    private void tempest() {
        tempestRest = fury() ? 80 : 140;
        dataManager.set(CHAIN, TEMPEST_REACH);
        play(TEMPEST);
        sound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 2F, .4F);
    }

    // ------------------------------------------------------------------------------------------------ acting

    private void act(EntityLivingBase target) {
        int move = move();
        moveTicks++;
        getNavigator().clearPath();
        if (move != LEAP) motionX = motionZ = 0;
        // He turns with the enemy until the blow is on its way; the chain is aimed a little earlier, so it can be dodged.
        if (target != null && target.isEntityAlive() && moveTicks < (move == LASH ? 6 : LANDS[move] - 1)) face(target.posX, target.posZ);
        switch (move) {
            case CLEAVE:
            case BACK:
                if (moveTicks == LANDS[move]) swing();
                break;
            case TEMPEST:
                if (moveTicks == LANDS[TEMPEST] || moveTicks == 10 || moveTicks == 13) whirl(moveTicks == 13);
                break;
            case LASH:
                if (moveTicks == LANDS[LASH]) lash();
                if (moveTicks == 19) drag();
                break;
            case ERUPT:
                if (moveTicks == LANDS[ERUPT] || moveTicks == 18 || moveTicks == 24) erupt(target);
                break;
            case LEAP:
                leap(target);
                break;
            case RALLY:
                if (moveTicks == LANDS[RALLY]) rally();
                break;
            default:
        }
        if (move() != move || moveTicks < LASTS[move]) return;
        // One blow leads into the next: there, back again, and sometimes the whirl on top.
        if (move == CLEAVE && target != null && getDistance(target) < 5.5) {
            play(BACK);
        } else if (move == BACK && target != null && getDistance(target) < 6 && tempestRest == 0 && (fury() || rand.nextBoolean())) {
            tempest();
        } else {
            play(NONE);
            rest = move == STAGGER ? 10 : serves() ? 6 : fury() ? 12 : 22;
        }
    }

    // ------------------------------------------------------------------------------------------------ blows

    /** A servant's blows weigh what its training has made them; as an opponent he has weights of his own. */
    private float weight(double share, float own) {
        return serves() ? (float) (getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() * share) : own;
    }

    /** Whom the wide moves may touch. */
    boolean prey(EntityLivingBase one) {
        if (one == this || !one.isEntityAlive()) return false;
        if (serves()) return one instanceof IMob && ServantAi.isAttackable(one);
        if (one instanceof EntityPlayer) return !((EntityPlayer) one).isSpectator();
        return Servants.ownerOf(one) != null || one == getAttackTarget()
                || one == retaliationVictim && DungeonRetaliation.legal(this, one);
    }

    private List<EntityLivingBase> around(Vec3d at, double reach) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class,
                new net.minecraft.util.math.AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(reach, 3, reach), this::prey);
    }

    private int crowd(double reach) {
        int count = 0;
        for (EntityLivingBase one : around(getPositionVector(), reach)) if (getDistance(one) <= reach) count++;
        return count;
    }

    boolean harm(EntityLivingBase one, float damage) {
        one.hurtResistantTime = 0;
        NamedShadows.sweeping = serves();
        try {
            return one.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
        } finally {
            NamedShadows.sweeping = false;
        }
    }

    private void fling(EntityLivingBase one, double side, double up) {
        Vec3d away = new Vec3d(one.posX - posX, 0, one.posZ - posZ).normalize();
        one.motionX = away.x * side;
        one.motionZ = away.z * side;
        one.motionY = up;
        one.velocityChanged = true;
    }

    private void struck(EntityLivingBase one, boolean heavy) {
        WorldServer server = (WorldServer) world;
        server.spawnParticle(EnumParticleTypes.CRIT_MAGIC, one.posX, one.posY + 1, one.posZ, 18, .3, .4, .3, .4D);
        server.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, one.posX, one.posY + 1, one.posZ, 1, 0, 0, 0, 0D);
        world.setEntityState(this, heavy ? EntityIgris.HEAVY : EntityIgris.HIT);
    }

    private void swing() {
        sound(NecroSounds.SLASH, 1.5F, .75F);
        Vec3d look = Vec3d.fromPitchYaw(0, rotationYaw);
        for (EntityLivingBase one : around(getPositionVector(), 5)) {
            Vec3d to = new Vec3d(one.posX - posX, 0, one.posZ - posZ);
            if (to.lengthVector() > 5 || to.lengthVector() > .5 && to.normalize().dotProduct(look) < .15 || !canEntityBeSeen(one)) continue;
            if (!harm(one, weight(.8, 7))) continue;
            fling(one, .8, .3);
            struck(one, false);
        }
    }

    /** The whirling chain passes at the height of the knees and chest: a jump clears it. */
    private void whirl(boolean last) {
        sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 2F, last ? .5F : .7F);
        for (EntityLivingBase one : around(getPositionVector(), TEMPEST_REACH)) {
            if (getDistance(one) > TEMPEST_REACH || one.posY - posY > .9 || !canEntityBeSeen(one)) continue;
            // Each is caught twice at most: once by the turning chain and once by its landing.
            if (!last && !caught.add(one)) continue;
            if (!harm(one, weight(.6, 5))) continue;
            fling(one, last ? 1.3 : .35, last ? .5 : .2);
            struck(one, last);
        }
        if (last) sound(NecroSounds.SLAM, 1.6F, .8F);
    }

    private void lash() {
        Vec3d eye = new Vec3d(posX, posY + 1.3, posZ), look = Vec3d.fromPitchYaw(0, rotationYaw);
        RayTraceResult wall = world.rayTraceBlocks(eye, eye.add(look.scale(LASH_REACH)), false, true, false);
        double reach = wall == null ? LASH_REACH : eye.distanceTo(wall.hitVec);
        dataManager.set(CHAIN, (float) reach);
        sound(NecroSounds.SLASH, 2F, .55F);
        sound(SoundEvents.ENTITY_ARROW_SHOOT, 2F, .5F);
        for (EntityLivingBase one : around(eye.add(look.scale(reach / 2)), reach / 2 + 2)) {
            double dx = one.posX - posX, dz = one.posZ - posZ, along = dx * look.x + dz * look.z;
            if (along < 0 || along > reach + .5 || Math.abs(dx * look.z - dz * look.x) > 1.1 || Math.abs(one.posY - posY) > 2) continue;
            boolean shield = one instanceof EntityPlayer && ((EntityPlayer) one).isActiveItemStackBlocking();
            if (!harm(one, weight(.9, 7))) {
                // A raised shield that catches the chain throws him off balance.
                if (shield && !serves()) {
                    play(STAGGER);
                    sound(SoundEvents.ITEM_SHIELD_BREAK, 1.4F, .6F);
                    return;
                }
                continue;
            }
            caught.add(one);
            struck(one, false);
        }
    }

    /** Whoever the chain holds is dragged to his feet. */
    private void drag() {
        for (EntityLivingBase one : caught) {
            if (!one.isEntityAlive() || !one.isNonBoss()) continue;
            Vec3d back = new Vec3d(posX - one.posX, 0, posZ - one.posZ);
            double distance = back.lengthVector();
            if (distance < 2.5) continue;
            Vec3d way = back.normalize().scale(Math.min(2.2, distance * .24));
            one.motionX = way.x;
            one.motionZ = way.z;
            one.motionY = .42;
            one.velocityChanged = true;
        }
        if (!caught.isEmpty()) sound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 2F, .7F);
        caught.clear();
    }

    /** The blade comes out of the floor under his target and under two more of the others. */
    private void erupt(EntityLivingBase target) {
        List<EntityLivingBase> marks = around(getPositionVector(), 24);
        if (target != null && target.isEntityAlive()) {
            marks.remove(target);
            marks.add(0, target);
        }
        for (int i = 0; i < Math.min(fury() ? 4 : 3, marks.size()); i++) spike(marks.get(i).posX, marks.get(i).posY, marks.get(i).posZ);
        if (fury() && target != null) for (int i = 0; i < 2; i++)
            spike(target.posX + rand.nextGaussian() * 2.5, target.posY, target.posZ + rand.nextGaussian() * 2.5);
        sound(SoundEvents.BLOCK_ANVIL_LAND, .8F, .5F);
    }

    private void spike(double x, double y, double z) {
        // Onto the floor under the mark, so that a jump does not leave it in the air.
        BlockPos below = new BlockPos(x, y - .1, z);
        for (int i = 0; i < 6 && !world.getBlockState(below).getMaterial().blocksMovement(); i++) below = below.down();
        EntityBellionSpike spike = new EntityBellionSpike(world);
        spike.setPosition(x, below.getY() + 1, z);
        spike.cast(this, weight(.8, 8));
        world.spawnEntity(spike);
    }

    /** Off the ground at the sixth tick, down on the marked place at the eighteenth. */
    private void leap(EntityLivingBase target) {
        if (moveTicks == 6) {
            from = to = getPositionVector();
            if (target != null && target.isEntityAlive()) {
                Vec3d mark = target.getPositionVector();
                Vec3d short1 = mark.subtract(from).normalize().scale(1.5);
                Vec3d end = new Vec3d(mark.x - short1.x, mark.y, mark.z - short1.z);
                if (world.getCollisionBoxes(this, getEntityBoundingBox().offset(end.subtract(from))).isEmpty()) to = end;
            }
            setNoGravity(true);
            sound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, 1.6F, .7F);
        }
        if (moveTicks >= 6 && moveTicks <= LANDS[LEAP] && from != null) {
            double t = (moveTicks - 6) / (double) (LANDS[LEAP] - 6);
            motionX = motionY = motionZ = 0;
            fallDistance = 0;
            setPosition(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t + Math.sin(t * Math.PI) * 3.5, from.z + (to.z - from.z) * t);
        } else motionX = motionZ = 0;
        if (moveTicks != LANDS[LEAP]) return;
        setNoGravity(false);
        sound(NecroSounds.SLAM, 2F, .7F);
        WorldServer server = (WorldServer) world;
        server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, posX, posY + .3, posZ, 6, 1.5, .1, 1.5, 0D);
        server.spawnParticle(EnumParticleTypes.DRAGON_BREATH, posX, posY + .1, posZ, 80, 2, .1, 2, .08D);
        world.setEntityState(this, EntityIgris.HEAVY);
        for (EntityLivingBase one : around(getPositionVector(), 4.5)) {
            double distance = getDistance(one);
            if (distance > 4.5 || one.posY - posY > 1.5) continue;
            if (!harm(one, weight(distance < 2.5 ? 1.3 : .8, distance < 2.5 ? 11 : 7))) continue;
            fling(one, 1, .6);
        }
    }

    private List<EntityLiving> comrades() {
        List<EntityLiving> out = new ArrayList<>();
        java.util.UUID owner = Servants.ownerOf(this);
        if (owner == null || !(world.getPlayerEntityByUUID(owner) instanceof net.minecraft.entity.player.EntityPlayerMP)) return out;
        if (getAttackTarget() == null) return out;
        for (EntityLiving ally : Servants.servantsOf((net.minecraft.entity.player.EntityPlayerMP) world.getPlayerEntityByUUID(owner)))
            if (ally != this && ally.world == world && ally.getDistanceSq(this) < 24 * 24) out.add(ally);
        return out;
    }

    private void rally() {
        sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 1.6F, .6F);
        WorldServer server = (WorldServer) world;
        server.spawnParticle(EnumParticleTypes.DRAGON_BREATH, posX, posY + 1.5, posZ, 150, 1.2, 1.2, 1.2, .1D);
        if (serves()) {
            rallyRest = 600;
            for (EntityLiving ally : comrades()) {
                ally.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 200, 1));
                ally.addPotionEffect(new PotionEffect(MobEffects.SPEED, 200, 1));
                ally.heal(ally.getMaxHealth() * .25F);
                server.spawnParticle(EnumParticleTypes.SPELL_WITCH, ally.posX, ally.posY + 1, ally.posZ, 20, .4, .6, .4, 0D);
            }
            return;
        }
        calls++;
        rallyRest = 200;
        for (EntityPlayer player : world.playerEntities)
            if (player.getDistanceSq(this) < 40 * 40) player.sendStatusMessage(new TextComponentTranslation("necrocraft.bellion.rally"), true);
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 4 + i * Math.PI / 2, x = posX + Math.cos(angle) * 4, z = posZ + Math.sin(angle) * 4;
            EntityLiving shadow = GateDungeon.keeperShadow(world);
            shadow.setLocationAndAngles(x, posY, z, rotationYaw, 0);
            if (!world.getCollisionBoxes(shadow, shadow.getEntityBoundingBox()).isEmpty()) shadow.setLocationAndAngles(posX, posY, posZ, rotationYaw, 0);
            if (getEntityData().hasKey(GateDungeon.TAG)) shadow.getEntityData().setInteger(GateDungeon.TAG, getEntityData().getInteger(GateDungeon.TAG));
            shadow.enablePersistence();
            if (world.spawnEntity(shadow)) shadow.setAttackTarget(getAttackTarget());
            server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, posY + 1, z, 20, .3, .7, .3, .01D);
        }
    }

    // ------------------------------------------------------------------------------------------------ small things

    private void turn(float yaw) { rotationYaw = renderYawOffset = rotationYawHead = yaw; }

    private void face(double x, double z) { turn((float) Math.toDegrees(Math.atan2(z - posZ, x - posX)) - 90); }

    private void sound(SoundEvent sound, float volume, float pitch) {
        world.playSound(null, posX, posY + 1, posZ, sound, getSoundCategory(), volume, pitch);
    }

    @Override public void onDeath(DamageSource cause) {
        super.onDeath(cause);
        if (!world.isRemote && Servants.ownerOf(this) == null) NamedShadows.fallen(this, ServantType.BELLION);
    }

    @Override public boolean canBePushed() { return !kneeling() && move() != LEAP; }

    @Override public void fall(float distance, float multiplier) {}

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        calls = tag.getInteger("BellionCalls");
        dataManager.set(FURY, tag.getBoolean("BellionFury"));
        if (tag.getBoolean("BellionKneels")) play(KNEEL);
        // A leap broken off by saving must not leave him floating.
        setNoGravity(false);
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("BellionCalls", calls);
        tag.setBoolean("BellionFury", !serves() && fury());
        tag.setBoolean("BellionKneels", kneeling());
    }

    @SideOnly(Side.CLIENT)
    @Override public void handleStatusUpdate(byte id) {
        if (id >= EntityIgris.HIT && id <= EntityIgris.SEIZE) studio.osx2.necrocraft.client.IgrisEffects.status(this, serves(), id);
        else super.handleStatusUpdate(id);
    }
}
