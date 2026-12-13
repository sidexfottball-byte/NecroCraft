package studio.osx2.necrocraft;

import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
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
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * A goblin's trap. It is no block, so it damages nothing. A jaw trap thrown down in a fight rusts away after a minute.
 * The traps a tamed goblin builds round a base stay, set themselves again, catch monsters only and are taken up by a
 * blow of their owner.
 */
public final class EntityGoblinTrap extends Entity {
    public static final int JAW = 0, SPIKES = 1, FIRE = 2, NET = 3, BOMB = 4, SPRING = 5, DARTS = 6;
    public static final String[] KINDS = {"jaw", "spikes", "fire", "net", "bomb", "spring", "darts"};
    private static final float[][] SIZE = {{.8F, .2F}, {1F, .25F}, {.9F, .3F}, {1F, .2F}, {.7F, .35F}, {.9F, .2F}, {.5F, 1.6F}};
    /** Ticks from going off until ready again. */
    private static final int[] AGAIN = {60, 30, 100, 160, 600, 60, 30};
    private static final DataParameter<Boolean> SNAPPED = EntityDataManager.createKey(EntityGoblinTrap.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(EntityGoblinTrap.class, DataSerializers.VARINT);
    private int age, snappedAge;
    /** Set for a trap laid by a tamed goblin: it then waits for monsters instead of people. */
    private UUID owner;
    /** Part of the defences of a base: it does not rust and sets itself again. */
    private boolean stays;
    /** A post of darts a player set down: it goes back into the pocket when they take it up. */
    private boolean carried;
    /** On the client: the tick on which it was seen to go off. */
    public int shownSnap = -1;

    public EntityGoblinTrap(World world) {
        super(world);
        setSize(.8F, .2F);
    }

    @Override protected void entityInit() {
        dataManager.register(SNAPPED, false);
        dataManager.register(KIND, JAW);
    }

    public boolean snapped() { return dataManager.get(SNAPPED); }

    public int kind() { return Math.max(0, Math.min(KINDS.length - 1, dataManager.get(KIND))); }

    void setOwner(UUID owner) { this.owner = owner; }

    boolean belongsTo(UUID player) { return stays && player.equals(owner); }

    /** Makes it a piece of the defences of a base. */
    void fortify(int kind, UUID owner) {
        this.owner = owner;
        stays = true;
        dataManager.set(KIND, kind);
        resize();
    }

    boolean carried() { return carried; }

    /** A post of darts set down by a player. */
    void plant(UUID owner) {
        fortify(DARTS, owner);
        carried = true;
    }

    /** Only the posts of the wilds and those a player set down give a turret; a servant's defences do not, or they would be a farm of them. */
    private void giveBack() {
        if (kind() == DARTS && (owner == null || carried)) entityDropItem(new net.minecraft.item.ItemStack(GoblinDecor.TURRET), .3F);
    }

    /** A trap of the wilds: it keeps its place for good and catches whoever is no goblin; a blow of a player takes it apart. */
    void lay(int kind) {
        stays = true;
        dataManager.set(KIND, kind);
        resize();
    }

    /** Thrown by hand: it opens over the enemy at once and holds for a short while. */
    void throwNet(EntityLivingBase victim) {
        dataManager.set(KIND, NET);
        resize();
        spring();
        victim.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 50, 5));
        victim.motionX = victim.motionZ = 0;
        victim.velocityChanged = true;
        sound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1.4F, .5F);
        burst(EnumParticleTypes.SNOWBALL, 30, 1, .6);
    }

    private void resize() {
        setSize(SIZE[kind()][0], SIZE[kind()][1]);
        setPosition(posX, posY, posZ);
    }

    @Override public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (KIND.equals(key)) resize();
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            if (!snapped()) shownSnap = -1;
            else if (shownSnap < 0) shownSnap = ticksExisted;
            if (kind() == FIRE && ticksExisted % 8 == 0)
                world.spawnParticle(EnumParticleTypes.FLAME, posX + (rand.nextDouble() - .5) * .3, posY + .3, posZ + (rand.nextDouble() - .5) * .3, 0, .01, 0);
            return;
        }
        age++;
        if (!world.getBlockState(getPosition().down()).getMaterial().blocksMovement() || !stays && age > 1200) {
            if (carried) giveBack();
            setDead();
            return;
        }
        if (snapped()) {
            if (!stays) {
                if (age - snappedAge > 50) setDead();
            } else if (age - snappedAge > AGAIN[kind()]) dataManager.set(SNAPPED, false);
            return;
        }
        // Half a second to take hold before it is armed.
        if (age < 10 || age % 2 != 0) return;
        if (kind() == DARTS) {
            shoot();
            return;
        }
        for (EntityLivingBase victim : near(0)) {
            if (!prey(victim)) continue;
            trigger(victim);
            break;
        }
    }

    private List<EntityLivingBase> near(double reach) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(reach, reach > 0 ? 1.5 : 0, reach));
    }

    private boolean prey(EntityLivingBase victim) {
        if (!victim.isEntityAlive()) return false;
        boolean wild = victim instanceof IMob && Servants.ownerOf(victim) == null;
        // A wild trap spares the tribe and other monsters; a tamed one catches nothing else.
        if (owner != null) return wild;
        if (wild || victim instanceof EntityGoblin) return false;
        return !(victim instanceof EntityPlayer) || !((EntityPlayer) victim).isCreative() && !((EntityPlayer) victim).isSpectator();
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        world.playSound(null, posX, posY, posZ, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    private void burst(EnumParticleTypes what, int count, double wide, double high) {
        ((WorldServer) world).spawnParticle(what, posX, posY + .4, posZ, count, wide, high, wide, .02D);
    }

    private void hurt(EntityLivingBase victim, float damage) {
        victim.hurtResistantTime = 0;
        victim.attackEntityFrom(DamageSource.GENERIC, damage);
    }

    private void spring() {
        dataManager.set(SNAPPED, true);
        snappedAge = age;
    }

    private void trigger(EntityLivingBase victim) {
        spring();
        switch (kind()) {
            case SPIKES:
                for (EntityLivingBase one : near(.2)) if (prey(one)) {
                    hurt(one, 7);
                    one.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 40, 1));
                }
                sound(SoundEvents.BLOCK_IRON_DOOR_OPEN, 1F, 1.6F);
                burst(EnumParticleTypes.CRIT, 12, .4, .3);
                break;
            case FIRE:
                for (EntityLivingBase one : near(1.2)) if (prey(one)) {
                    hurt(one, 3);
                    one.setFire(8);
                }
                sound(SoundEvents.ITEM_FIRECHARGE_USE, 1.2F, .8F);
                burst(EnumParticleTypes.FLAME, 60, .8, .6);
                break;
            case NET:
                for (EntityLivingBase one : near(1.6)) if (prey(one)) {
                    one.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 140, 6));
                    one.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 140, 1));
                    one.motionX = one.motionZ = 0;
                    one.velocityChanged = true;
                }
                sound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1.4F, .5F);
                burst(EnumParticleTypes.SNOWBALL, 30, 1, .2);
                break;
            case BOMB:
                for (EntityLivingBase one : near(2.8)) if (prey(one)) {
                    hurt(one, one.getDistanceSq(this) < 4 ? 16 : 9);
                    Vec3d off = new Vec3d(one.posX - posX, 0, one.posZ - posZ).normalize();
                    one.motionX = off.x * .8;
                    one.motionZ = off.z * .8;
                    one.motionY = .45;
                    one.velocityChanged = true;
                }
                // Only the noise and the smoke of a blast: no block is touched.
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1F, 1.1F);
                burst(EnumParticleTypes.EXPLOSION_LARGE, 6, 1, .5);
                burst(EnumParticleTypes.SMOKE_LARGE, 30, 1, .5);
                break;
            case SPRING:
                hurt(victim, 3);
                victim.motionY = 1.25;
                victim.velocityChanged = true;
                sound(SoundEvents.BLOCK_PISTON_EXTEND, 1.2F, 1.5F);
                burst(EnumParticleTypes.CLOUD, 12, .3, .1);
                break;
            default:
                hurt(victim, owner != null ? 8 : 4);
                victim.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 60, 5));
                victim.motionX = victim.motionZ = 0;
                victim.velocityChanged = true;
                sound(SoundEvents.BLOCK_ANVIL_LAND, .6F, 1.7F);
                sound(SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 1F, .8F);
                if (owner != null) return;
                for (EntityGoblinTrapper trapper : world.getEntitiesWithinAABB(EntityGoblinTrapper.class, getEntityBoundingBox().grow(16))) {
                    trapper.caught();
                    break;
                }
        }
    }

    /** The post of darts picks the nearest monster it can see within eight blocks. */
    private void shoot() {
        Vec3d from = new Vec3d(posX, posY + 1.35, posZ);
        EntityLivingBase target = null;
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(8, 6, 8))) {
            if (!prey(one) || one.getDistanceSq(this) > 64 || target != null && one.getDistanceSq(this) >= target.getDistanceSq(this)) continue;
            if (world.rayTraceBlocks(from, new Vec3d(one.posX, one.posY + one.height * .6, one.posZ), false, true, false) == null) target = one;
        }
        if (target == null) return;
        spring();
        rotationYaw = (float) Math.toDegrees(Math.atan2(target.posZ - posZ, target.posX - posX)) - 90;
        Vec3d way = new Vec3d(target.posX, target.posY + target.height * .6, target.posZ).subtract(from);
        for (int i = 1; i < 12; i++) {
            Vec3d at = from.add(way.scale(i / 12.0));
            ((WorldServer) world).spawnParticle(EnumParticleTypes.CRIT, at.x, at.y, at.z, 1, 0, 0, 0, 0D);
        }
        hurt(target, 4);
        target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 30, 0));
        sound(SoundEvents.ENTITY_ARROW_SHOOT, 1F, 1.4F);
    }

    @Override public boolean canBeCollidedWith() { return stays && !isDead; }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        Entity by = source.getTrueSource();
        if (world.isRemote || isDead || !(by instanceof EntityPlayer) || !(owner == null ? stays : belongsTo(by.getUniqueID()))) return false;
        sound(SoundEvents.ENTITY_ITEM_PICKUP, 1F, .7F);
        burst(EnumParticleTypes.SMOKE_NORMAL, 10, .3, .2);
        if (!((EntityPlayer) by).isCreative()) giveBack();
        setDead();
        return true;
    }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {
        age = tag.getInteger("Age");
        dataManager.set(SNAPPED, tag.getBoolean("Snapped"));
        snappedAge = age;
        owner = tag.hasUniqueId("Owner") ? tag.getUniqueId("Owner") : null;
        stays = tag.getBoolean("Stays");
        carried = tag.getBoolean("Carried");
        dataManager.set(KIND, tag.getInteger("Kind"));
        resize();
    }

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setInteger("Age", age);
        if (owner != null) tag.setUniqueId("Owner", owner);
        tag.setBoolean("Snapped", snapped());
        tag.setBoolean("Stays", stays);
        tag.setBoolean("Carried", carried);
        tag.setInteger("Kind", kind());
    }
}
