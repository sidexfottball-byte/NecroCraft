package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The hunters' own effects, drawn by hand on the client: a flying bolt, a ring of healing, a blade arc, a shock. */
public final class EntityMercFx extends Entity {
    public static final int BOLT = 0, HEAL = 1, SLASH = 2, BASH = 3, ARROW = 4, FLASK = 5, SPLASH = 6, WAVE = 7, WAVE_HEAL = 8,
            BLINK = 9, RAGE = 10, MEND = 11, GROVE = 12, VEIL = 13,
            ROOT = 14, KNIFE = 15, RAIN = 16, QUAKE = 17;
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(EntityMercFx.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> DELAY = EntityDataManager.createKey(EntityMercFx.class, DataSerializers.VARINT);
    private final java.util.Set<Integer> caught = new java.util.HashSet<>();

    private EntityLivingBase thrower, target;
    private float damage;

    public EntityMercFx(World world) {
        super(world);
        setSize(.3F, .3F);
        noClip = true;
        // the wide effects must not vanish when their middle is off the screen
        ignoreFrustumCheck = true;
    }

    public int kind() { return dataManager.get(KIND); }

    static void show(World world, int kind, EntityLivingBase at) {
        EntityMercFx fx = new EntityMercFx(world);
        fx.dataManager.set(KIND, kind);
        fx.setLocationAndAngles(at.posX, at.posY, at.posZ, at.rotationYaw, 0);
        world.spawnEntity(fx);
    }

    private static EntityMercFx shoot(EntityLivingBase from, EntityLivingBase to, int kind, float damage, float aside) {
        EntityMercFx fx = new EntityMercFx(from.world);
        fx.dataManager.set(KIND, kind);
        fx.thrower = from;
        fx.target = to;
        fx.damage = damage;
        Vec3d out = Vec3d.fromPitchYaw(0, from.rotationYaw + aside);
        fx.setLocationAndAngles(from.posX + out.x * .8, from.posY + 1.6, from.posZ + out.z * .8, from.rotationYaw, 0);
        return fx;
    }

    static void bolt(EntityLivingBase from, EntityLivingBase to, float damage, float aside) {
        EntityMercFx fx = shoot(from, to, BOLT, damage, aside);
        // one thrown wide swings out first and curves back in
        if (aside == 0) fx.aim(.55);
        else {
            Vec3d out = Vec3d.fromPitchYaw(-10, from.rotationYaw + aside * 2).scale(.55);
            fx.motionX = out.x;
            fx.motionY = out.y;
            fx.motionZ = out.z;
        }
        from.world.spawnEntity(fx);
        from.world.playSound(null, from.posX, from.posY, from.posZ, SoundEvents.ENTITY_ILLAGER_CAST_SPELL,
                from.getSoundCategory(), .7F, 1.6F);
    }

    static void arrow(EntityLivingBase from, EntityLivingBase to, float damage) {
        EntityMercFx fx = shoot(from, to, ARROW, damage, 0);
        fx.aim(1.3);
        from.world.spawnEntity(fx);
        from.world.playSound(null, from.posX, from.posY, from.posZ, SoundEvents.ENTITY_ARROW_SHOOT, from.getSoundCategory(), 1F, 1.1F);
    }

    /** An elf's arrow or knife, sent at a point (where the target is going to be) and turned aside by so many degrees. */
    static void aimed(EntityLivingBase from, EntityLivingBase to, int kind, float damage, Vec3d at, float turn, double speed) {
        EntityMercFx fx = shoot(from, to, kind, damage, 0);
        Vec3d way = at.addVector(0, to.height * .6, 0).subtract(fx.getPositionVector()).normalize().scale(speed);
        double a = Math.toRadians(turn), c = Math.cos(a), s = Math.sin(a);
        fx.motionX = way.x * c - way.z * s;
        fx.motionY = way.y;
        fx.motionZ = way.x * s + way.z * c;
        fx.velocityChanged = true;
        from.world.spawnEntity(fx);
        if (turn == 0) from.world.playSound(null, from.posX, from.posY, from.posZ,
                kind == KNIFE ? SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP : SoundEvents.ENTITY_ARROW_SHOOT, from.getSoundCategory(), 1F, 1.3F);
    }

    /** A patch of ground that glows for a second and then drives roots up through whoever is still on it. */
    static void root(EntityLivingBase from, double x, double y, double z, float damage, int delay) {
        place(from, ROOT, x, y, z, damage, delay);
    }

    /** A marked circle that a shaft of arrows comes down into a second later; no shield is held over the head. */
    static void rain(EntityLivingBase from, double x, double y, double z, float damage, int delay) {
        place(from, RAIN, x, y, z, damage, delay);
    }

    /** A ring that runs out along the ground from under the one who struck it: jump over it. */
    static void quake(EntityLivingBase from, float damage) {
        place(from, QUAKE, from.posX, from.posY, from.posZ, damage, 0);
    }

    private static void place(EntityLivingBase from, int kind, double x, double y, double z, float damage, int delay) {
        EntityMercFx fx = new EntityMercFx(from.world);
        fx.dataManager.set(KIND, kind);
        fx.dataManager.set(DELAY, delay);
        fx.thrower = from;
        fx.damage = damage;
        fx.setLocationAndAngles(x, y, z, 0, 0);
        from.world.spawnEntity(fx);
    }

    public int delay() { return dataManager.get(DELAY); }

    private boolean spares(EntityLivingBase one) {
        if (one == thrower || one instanceof EntityElf) return true;
        if (thrower instanceof net.minecraft.entity.EntityLiving && ((net.minecraft.entity.EntityLiving) thrower).getAttackTarget() == one) return false;
        return one instanceof net.minecraft.entity.monster.IMob
                && !(one instanceof net.minecraft.entity.EntityLiving && Servants.ownerOf((net.minecraft.entity.EntityLiving) one) != null);
    }

    private void erupt() {
        boolean rain = kind() == RAIN;
        world.playSound(null, posX, posY, posZ, rain ? SoundEvents.ENTITY_ARROW_HIT : SoundEvents.EVOCATION_FANGS_ATTACK, net.minecraft.util.SoundCategory.HOSTILE, .9F, .8F);
        if (thrower == null || !thrower.isEntityAlive()) return;
        DamageSource source = !rain ? DamageSource.causeMobDamage(thrower) : new net.minecraft.util.EntityDamageSource("mob", thrower) {
            @Override public Vec3d getDamageLocation() { return null; }
        };
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(posX - 1.3, posY - .5, posZ - 1.3, posX + 1.3, posY + 2.2, posZ + 1.3))) {
            if (spares(one)) continue;
            if (one.attackEntityFrom(source, damage) && !rain)
                one.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SLOWNESS, 40, 2));
        }
    }

    private void rumble() {
        if (thrower == null || !thrower.isEntityAlive() || ticksExisted > 18) return;
        double front = .8 + ticksExisted * .48;
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(front + 1, 2.5, front + 1))) {
            if (spares(one) || !one.onGround || Math.abs(one.posY - posY) > 1.6 || caught.contains(one.getEntityId())) continue;
            double dx = one.posX - posX, dz = one.posZ - posZ;
            if (Math.abs(Math.sqrt(dx * dx + dz * dz) - front) > .75 + one.width / 2) continue;
            caught.add(one.getEntityId());
            if (one.attackEntityFrom(DamageSource.causeMobDamage(thrower), damage)) {
                one.motionY = .55;
                one.velocityChanged = true;
            }
        }
    }

    static void flask(EntityLivingBase from, EntityLivingBase to, float damage) {
        EntityMercFx fx = shoot(from, to, FLASK, damage, 0);
        // lobbed, to come down where the target stands
        int flight = Math.max(10, Math.min(24, (int) from.getDistance(to) * 2));
        fx.motionX = (to.posX - fx.posX) / flight;
        fx.motionZ = (to.posZ - fx.posZ) / flight;
        fx.motionY = (to.posY + .2 - fx.posY) / flight + .025 * flight;
        from.world.spawnEntity(fx);
        from.world.playSound(null, from.posX, from.posY, from.posZ, SoundEvents.ENTITY_SPLASH_POTION_THROW, from.getSoundCategory(), .8F, .9F);
    }

    private void aim(double speed) {
        Vec3d way = target.getPositionVector().addVector(0, target.height * .6, 0).subtract(getPositionVector()).normalize().scale(speed);
        motionX = way.x;
        motionY = way.y;
        motionZ = way.z;
        velocityChanged = true;
    }

    @Override protected void entityInit() {
        dataManager.register(KIND, BOLT);
        dataManager.register(DELAY, 0);
    }

    private boolean flies() { return kind() == BOLT || kind() == ARROW || kind() == FLASK || kind() == KNIFE; }

    private float against(EntityLivingBase one, float share) {
        boolean player = one instanceof net.minecraft.entity.player.EntityPlayer;
        if (!player) one.hurtResistantTime = 0;
        return player ? share * .7F : share;
    }

    /** The flask breaks: the one it was thrown at and every monster beside are burned, slowed and poisoned. */
    private void burst() {
        show(world, SPLASH, getPositionVector());
        world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_SPLASH_POTION_BREAK, net.minecraft.util.SoundCategory.HOSTILE, 1F, .8F);
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(3, 2, 3))) {
            if (one != target && (one == thrower || !(one instanceof net.minecraft.entity.monster.IMob))) continue;
            one.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, thrower), against(one, damage));
            one.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.POISON, 80, 0));
            one.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SLOWNESS, 80, 1));
        }
        setDead();
    }

    private static void show(World world, int kind, Vec3d at) {
        EntityMercFx fx = new EntityMercFx(world);
        fx.dataManager.set(KIND, kind);
        fx.setLocationAndAngles(at.x, at.y, at.z, 0, 0);
        world.spawnEntity(fx);
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (!flies()) {
            if (kind() == ROOT || kind() == RAIN) {
                int hit = (kind() == RAIN ? 22 : 20) + delay();
                if (!world.isRemote && ticksExisted == hit) erupt();
                if (ticksExisted > hit + (kind() == RAIN ? 14 : 22)) setDead();
                return;
            }
            if (kind() == QUAKE) {
                if (!world.isRemote) rumble();
                if (ticksExisted > 22) setDead();
                return;
            }
            if (kind() == MEND || kind() == GROVE || kind() == VEIL) {
                if (ticksExisted > (kind() == GROVE ? 32 : 22)) setDead();
                return;
            }
            if (ticksExisted > (kind() == HEAL || kind() == WAVE_HEAL || kind() == RAGE ? 20 : kind() == SPLASH ? 30 : 9)) setDead();
            return;
        }
        if (kind() == FLASK) motionY -= .05;
        if (!world.isRemote) {
            if (target == null || kind() != FLASK && !target.isEntityAlive() || ticksExisted > 60) {
                setDead();
                return;
            }
            if (kind() == BOLT && ticksExisted < 30 && ticksExisted > 4) aim(.6);
            boolean shaft = kind() == ARROW || kind() == KNIFE;
            boolean reached = getEntityBoundingBox().grow(shaft ? .5 : .2).intersects(target.getEntityBoundingBox())
                    // a fast one must not step clean over its mark between two ticks
                    || shaft && target.getEntityBoundingBox().grow(.3).calculateIntercept(getPositionVector(), getPositionVector().addVector(motionX, motionY, motionZ)) != null;
            boolean wall = world.getBlockState(getPosition()).getMaterial().blocksMovement();
            if (kind() == FLASK) {
                if (reached || wall) {
                    burst();
                    return;
                }
            } else if (reached) {
                target.attackEntityFrom(shaft ? DamageSource.causeMobDamage(thrower) : DamageSource.causeIndirectMagicDamage(this, thrower),
                        against(target, damage));
                setDead();
                return;
            } else if (wall) {
                setDead();
                return;
            }
        }
        setPosition(posX + motionX, posY + motionY, posZ + motionZ);
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
