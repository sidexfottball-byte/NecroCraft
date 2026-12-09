package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The power of a relic while it plays: the client draws the Blockbench movement, the server deals the blows. */
public final class EntityWeaponSkill extends Entity {
    private static final DataParameter<Integer> RELIC = EntityDataManager.createKey(EntityWeaponSkill.class, DataSerializers.VARINT);
    /** True while one of these deals damage, so that it is not weighed as a sword swing. */
    static boolean striking;
    private EntityPlayer owner;
    private final Set<Integer> struck = new HashSet<>();
    private int delay, healed;

    public EntityWeaponSkill(World world) {
        super(world);
        setSize(1F, 1F);
        noClip = true;
        ignoreFrustumCheck = true;
    }

    static void cast(EntityPlayer player, Relic relic) {
        if (relic == Relic.STORM) {
            storm(player);
            return;
        }
        EntityWeaponSkill skill = new EntityWeaponSkill(player.world);
        skill.begin(player, relic, player.posX, player.posY, player.posZ, 0);
        SoundEvent sound = relic == Relic.FANG ? SoundEvents.BLOCK_GRAVEL_BREAK : relic == Relic.FROST ? SoundEvents.BLOCK_GLASS_BREAK
                : relic == Relic.SHADOW ? SoundEvents.ENTITY_ENDERMEN_TELEPORT : SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP;
        player.world.playSound(null, player.posX, player.posY, player.posZ, sound, SoundCategory.PLAYERS, 1.4F, .6F);
    }

    /** Lightning takes the one looked at, then leaps to up to three more. */
    private static void storm(EntityPlayer player) {
        Vec3d eyes = player.getPositionEyes(1), look = player.getLookVec();
        List<EntityLivingBase> found = enemies(player, new AxisAlignedBB(player.posX, player.posY, player.posZ, player.posX, player.posY, player.posZ).grow(24, 10, 24));
        found.removeIf(e -> e.getPositionVector().addVector(0, e.height / 2, 0).subtract(eyes).normalize().dotProduct(look) < .9);
        found.sort(Comparator.comparingDouble(e -> e.getDistanceSq(player)));
        Vec3d at = found.isEmpty() ? player.getPositionVector().add(new Vec3d(look.x, 0, look.z).normalize().scale(6)) : found.get(0).getPositionVector();
        bolt(player, at, 0);
        Set<EntityLivingBase> used = new HashSet<>();
        if (!found.isEmpty()) used.add(found.get(0));
        List<EntityLivingBase> chain = enemies(player, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(7, 4, 7));
        chain.removeAll(used);
        for (int i = 0; i < Math.min(3, chain.size()); i++) bolt(player, chain.get(i).getPositionVector(), 5 * (i + 1));
    }

    private static void bolt(EntityPlayer player, Vec3d at, int delay) {
        EntityWeaponSkill skill = new EntityWeaponSkill(player.world);
        skill.begin(player, Relic.STORM, at.x, at.y, at.z, delay);
    }

    private void begin(EntityPlayer player, Relic relic, double x, double y, double z, int wait) {
        owner = player;
        delay = wait;
        dataManager.set(RELIC, relic.ordinal());
        setLocationAndAngles(x, y, z, player.rotationYaw, 0);
        if (wait == 0) world.spawnEntity(this);
        else WAITING.add(this);
    }

    /** Bolts of the chain that have not fallen yet. */
    private static final List<EntityWeaponSkill> WAITING = new ArrayList<>();

    static void tickWaiting(World world) {
        for (int i = WAITING.size() - 1; i >= 0; i--) {
            EntityWeaponSkill skill = WAITING.get(i);
            if (skill.world != world || --skill.delay > 0) continue;
            WAITING.remove(i);
            world.spawnEntity(skill);
        }
    }

    public Relic relic() { return Relic.values()[Math.floorMod(dataManager.get(RELIC), Relic.values().length)]; }

    /** The second of the Blockbench movement that is showing now. */
    public float time(float partial) { return relic().from + (ticksExisted + partial) / 20F; }

    @Override protected void entityInit() { dataManager.register(RELIC, 0); }

    @Override public void onUpdate() {
        super.onUpdate();
        Relic relic = relic();
        float time = time(0);
        if (relic == Relic.SCYTHE && owner != null) setPosition(owner.posX, owner.posY, owner.posZ);
        if (world.isRemote) return;
        if (time >= relic.until || owner == null || owner.world != world) {
            setDead();
            return;
        }
        if (relic == Relic.FANG) {
            // Five groups of tusks break out one after another, further and further ahead.
            for (int k = 0; k < 5; k++) {
                if (!passed(.9F + k * .16F)) continue;
                Vec3d spot = ahead((14 + 11 * k) / 16.0 * relic.size);
                world.playSound(null, spot.x, spot.y, spot.z, SoundEvents.BLOCK_GRAVEL_BREAK, SoundCategory.PLAYERS, 1.2F, .5F);
                ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, spot.x, spot.y + .3, spot.z, 40, .8, .2, .8, .15D,
                        net.minecraft.block.Block.getStateId(net.minecraft.init.Blocks.SAND.getDefaultState()));
                burst(EnumParticleTypes.EXPLOSION_NORMAL, spot, 1.4, 8);
                for (EntityLivingBase enemy : near(spot, 1.9))
                    if (hurt(enemy, 12)) enemy.motionY = .7;
            }
        } else if (relic == Relic.FROST) {
            if (passed(.95F)) burst(EnumParticleTypes.SNOW_SHOVEL, getPositionVector(), 5, 90);
            if (passed(1.25F)) burst(EnumParticleTypes.CLOUD, getPositionVector(), 9, 50);
            if (passed(.95F)) for (EntityLivingBase enemy : near(getPositionVector(), 2.8)) freeze(enemy, 8);
            if (passed(1.25F)) for (EntityLivingBase enemy : near(getPositionVector(), 5)) freeze(enemy, 8);
        } else if (relic == Relic.SHADOW) {
            double front = (10 + 62 * Math.max(0, time - 1.75F)) / 16 * relic.size;
            Vec3d middle = ahead(front);
            Vec3d way = ahead(1).subtract(getPositionVector());
            burst(EnumParticleTypes.PORTAL, middle, 2.6, 24);
            burst(EnumParticleTypes.SMOKE_LARGE, middle, 2, 6);
            for (EntityLivingBase enemy : near(middle, 4.5)) {
                Vec3d off = enemy.getPositionVector().subtract(middle);
                if (Math.abs(off.x * way.x + off.z * way.z) < 1.8) hurt(enemy, 14);
            }
        } else if (relic == Relic.STORM) {
            if (passed(1.76F)) {
                world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.PLAYERS, .8F, 1.4F);
                burst(EnumParticleTypes.FIREWORKS_SPARK, getPositionVector(), 2.4, 45);
                burst(EnumParticleTypes.SMOKE_LARGE, getPositionVector(), 1.5, 12);
                for (EntityLivingBase enemy : near(getPositionVector(), 2))
                    if (hurt(enemy, 12)) enemy.setFire(2);
            }
        } else harvest(time);
    }

    /** The scythe: the wheeling crescents cut, the seal drags everybody in, and the great blade reaps them. */
    private void harvest(float time) {
        Vec3d middle = getPositionVector();
        if (passed(.75F)) world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_WITHER_SHOOT, SoundCategory.PLAYERS, .7F, .5F);
        if (time >= .8F && time < 1.7F) {
            for (EntityLivingBase enemy : near(middle, 7)) {
                if (near(middle, 3.8).contains(enemy) && hurt(enemy, 6)) drink();
                Vec3d to = middle.subtract(enemy.getPositionVector());
                if (to.lengthSquared() < 4 || !enemy.isNonBoss()) continue;
                to = to.normalize().scale(.16);
                enemy.motionX = to.x;
                enemy.motionZ = to.z;
                enemy.velocityChanged = true;
            }
            burst(EnumParticleTypes.REDSTONE, middle, 3.4, 10);
        }
        // the second cut counts anew for those already struck
        if (passed(1.75F)) struck.clear();
        if (passed(1.9F)) {
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 2F, .4F);
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, SoundCategory.PLAYERS, .8F, .7F);
            for (EntityLivingBase enemy : near(middle, 5.5)) {
                if (!hurt(enemy, 13)) continue;
                drink();
                enemy.motionY = .55;
                enemy.velocityChanged = true;
                burst(EnumParticleTypes.DAMAGE_INDICATOR, enemy.getPositionVector(), .5, 8);
            }
            burst(EnumParticleTypes.SWEEP_ATTACK, middle, 3, 14);
        }
        if (passed(2.2F)) burst(EnumParticleTypes.SPELL_WITCH, middle, 3, 40);
    }

    private void drink() {
        if (healed >= 12) return;
        healed += 2;
        owner.heal(2);
    }

    private void burst(EnumParticleTypes what, Vec3d at, double spread, int count) {
        if (what == null) return;
        ((net.minecraft.world.WorldServer) world).spawnParticle(what, at.x, at.y + 1, at.z, count, spread * .5, .4, spread * .5, .02D);
    }

    private boolean passed(float second) { return time(0) >= second && time(0) - .05F < second; }

    private Vec3d ahead(double distance) {
        double yaw = Math.toRadians(rotationYaw);
        return new Vec3d(posX - Math.sin(yaw) * distance, posY, posZ + Math.cos(yaw) * distance);
    }

    private List<EntityLivingBase> near(Vec3d at, double radius) {
        List<EntityLivingBase> list = enemies(owner, new AxisAlignedBB(at.x - radius, at.y - 2, at.z - radius, at.x + radius, at.y + 3, at.z + radius));
        list.removeIf(e -> Math.hypot(e.posX - at.x, e.posZ - at.z) > radius + e.width / 2);
        return list;
    }

    /** Monsters and whatever is attacking the owner; never the owner's own servants, other players or peaceful animals. */
    private static List<EntityLivingBase> enemies(EntityPlayer owner, AxisAlignedBB box) {
        return owner.world.getEntitiesWithinAABB(EntityLivingBase.class, box, e -> e != owner && e.isEntityAlive()
                && !(e instanceof EntityPlayer) && Servants.ownerOf(e) == null
                && (e instanceof IMob || e instanceof EntityWormGrowth || e instanceof EntitySandWorm || e.getRevengeTarget() == owner
                || e instanceof net.minecraft.entity.EntityLiving && ((net.minecraft.entity.EntityLiving) e).getAttackTarget() == owner));
    }

    private boolean hurt(EntityLivingBase enemy, float damage) {
        if (!struck.add(enemy.getEntityId())) return false;
        striking = true;
        try {
            // Above the owner's rank the power is as weak as the swing.
            float weight = RankLaw.weight(owner, relic().rank);
            return enemy.attackEntityFrom(DamageSource.causePlayerDamage(owner), damage * weight);
        } finally {
            striking = false;
        }
    }

    private void freeze(EntityLivingBase enemy, float damage) {
        if (hurt(enemy, damage)) enemy.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 100, 4));
    }

    @Override protected void readEntityFromNBT(NBTTagCompound compound) { setDead(); }
    @Override protected void writeEntityToNBT(NBTTagCompound compound) {}
    @Override public boolean writeToNBTOptional(NBTTagCompound compound) { return false; }
}
