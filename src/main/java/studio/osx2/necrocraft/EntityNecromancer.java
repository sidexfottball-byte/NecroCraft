package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityShulkerBullet;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * The Necromancer Overlord: a tall armoured figure with an iron mask, a green cloak and a skull staff. Away from his
 * tower he is an animated showpiece. The one that stands on the top floor of a tower fights in three phases:
 *
 * <ul>
 * <li>Moves: soul blasts on marked patches of floor (more patches as he weakens), a shockwave that only hurts those
 * standing on the ground (twice in the last phase), a call of the dead and, at the end, homing souls.</li>
 * <li>The bone ward: while his minions live he takes only a third of the damage.</li>
 * <li>Rituals: at 70% and 35% of his health he retreats to the middle, becomes untouchable and raises soul crystals.
 * They must be broken; every crystal that falls costs him health and stuns him for a moment.</li>
 * </ul>
 */
public final class EntityNecromancer extends EntityCreature {
    public static final int IDLE = 0, CAST = 1, SUMMON = 2, SLAM = 3;
    /** Lengths of the poses in ticks; they match the animations in models/blockbench/necromancer.bbmodel. */
    public static final int[] DURATION = {0, 32, 48, 24};
    static final String MINION_TAG = "necrocraft.necro_minion";
    static final String CRYSTAL_TAG = "necrocraft.necro_crystal";
    /** Health fractions at which the rituals start. */
    static final float[] RITUALS = {.70F, .35F};
    private static final DataParameter<Integer> POSE = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> POSE_START = EntityDataManager.createKey(EntityNecromancer.class, DataSerializers.VARINT);

    private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.necrocraft.necromancer.name"),
            BossInfo.Color.GREEN, BossInfo.Overlay.NOTCHED_6);
    private long nextMove, stunnedUntil;
    private final List<Vec3d> marks = new ArrayList<>();
    private int ritual, crystals, minionCount;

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
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(420);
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
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        ritual = tag.getInteger("Ritual");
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
            if (crystals > 0) {
                world.playSound(null, getPosition(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, .5F, 1.8F);
                ((WorldServer) world).spawnParticle(EnumParticleTypes.SPELL_WITCH, posX, posY + 1.6, posZ, 8, .5, .8, .5, .05);
                return false;
            }
            if (minionCount > 0) amount *= .35F;
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        int pose = pose();
        if (pose != IDLE && poseAge() >= DURATION[pose] + 8) {
            dataManager.set(POSE, IDLE);
            pose = IDLE;
        }
        if (fighting()) {
            tickFight((WorldServer) world, pose);
        } else if (pose == IDLE && ticksExisted % 100 == 0) {
            // Away from a tower he shows his moves to anyone who comes close.
            EntityPlayer near = world.getNearestPlayerNotCreative(this, 18);
            if (near != null) play(1 + rand.nextInt(3));
        }
    }

    // ------------------------------------------------------------------------------------------------ the fight

    @Nullable
    private EntityPlayer target() {
        EntityPlayer best = null;
        double distance = 30 * 30;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isCreative() || player.isSpectator() || !player.isEntityAlive()) continue;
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
            if (!player.isCreative() && !player.isSpectator() && player.isEntityAlive() && getDistanceSq(player) < 30 * 30) list.add(player);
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
            int before = crystals;
            crystals = count(CRYSTAL_TAG);
            minionCount = count(MINION_TAG);
            bar.setColor(crystals > 0 ? BossInfo.Color.PURPLE : minionCount > 0 && ritual < 2 ? BossInfo.Color.BLUE : phase == 3 ? BossInfo.Color.RED : BossInfo.Color.GREEN);
            if (before > crystals) crystalBroken(server, before - crystals);
        }
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(phase == 3 ? .33 : .26);
        // A ritual begins when the health crosses its mark.
        if (ritual < RITUALS.length && ratio <= RITUALS[ritual] && crystals == 0) {
            beginRitual(server);
            return;
        }
        EntityPlayer target = target();
        setAttackTarget(target);
        if (now < stunnedUntil) {
            getNavigator().clearPath();
            if (now % 4 == 0) server.spawnParticle(EnumParticleTypes.CRIT_MAGIC, posX, posY + 2.8, posZ, 6, .4, .1, .4, .02);
            return;
        }
        if (pose == IDLE) {
            if (target == null) {
                getNavigator().clearPath();
                return;
            }
            if (crystals > 0) {
                // Warded, he holds the middle of the room.
                getNavigator().clearPath();
            } else {
                double distance = getDistanceSq(target);
                if (distance > 100) getNavigator().tryMoveToEntityLiving(target, 1.0);
                else if (distance < 20) {
                    Vec3d away = new Vec3d(posX - target.posX, 0, posZ - target.posZ).normalize().scale(6);
                    getNavigator().tryMoveToXYZ(posX + away.x, posY, posZ + away.z, 1.15);
                } else getNavigator().clearPath();
            }
            if (now >= nextMove) {
                int move = SLAM;
                int roll = rand.nextInt(10);
                int limit = phase == 1 ? 3 : phase == 2 ? 5 : 7;
                if ((phase >= 2 || crystals > 0) && roll < 3 && minionCount < limit) move = SUMMON;
                else if (roll < 6 || crystals > 0 && roll < 8) move = CAST;
                play(move);
                marks.clear();
                nextMove = now + DURATION[move] + (phase == 1 ? 70 : phase == 2 ? 55 : 35) - (crystals > 0 ? 10 : 0);
                server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 1.4F, .6F);
            }
            return;
        }
        getNavigator().clearPath();
        long age = poseAge();
        if (pose == CAST) cast(server, target, phase, age);
        else if (pose == SLAM) slam(server, phase, age);
        else if (pose == SUMMON && age == 28) summon(server, target, phase);
    }

    private void cast(WorldServer server, @Nullable EntityPlayer target, int phase, long age) {
        int patches = phase + (crystals > 0 ? 1 : 0);
        if (age == 10 && target != null) {
            marks.add(target.getPositionVector());
            List<EntityPlayer> others = fighters();
            for (int i = 1; i < patches; i++) {
                // Extra patches fall near the other fighters or, when alone, around the target.
                Vec3d around = others.isEmpty() ? target.getPositionVector() : others.get(rand.nextInt(others.size())).getPositionVector();
                double a = rand.nextDouble() * Math.PI * 2;
                marks.add(around.addVector(Math.cos(a) * 3.2, 0, Math.sin(a) * 3.2));
            }
        }
        if (age >= 10 && age < 28 && age % 2 == 0) {
            for (Vec3d mark : marks)
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6;
                    server.spawnParticle(EnumParticleTypes.SPELL_WITCH, mark.x + Math.cos(a) * 2.4, mark.y + .1, mark.z + Math.sin(a) * 2.4, 1, 0D, 0D, 0D, 0D);
                }
        }
        if (age == 28) {
            for (Vec3d mark : marks) {
                server.playSound(null, new BlockPos(mark), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, .9F, 1.5F);
                server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, mark.x, mark.y + .6, mark.z, 2, .5D, .2D, .5D, 0D);
                for (EntityPlayer player : world.playerEntities) {
                    if (player.isCreative() || player.isSpectator()) continue;
                    double dx = player.posX - mark.x, dz = player.posZ - mark.z;
                    if (dx * dx + dz * dz <= 2.5 * 2.5 && Math.abs(player.posY - mark.y) < 2.5) {
                        player.attackEntityFrom(DamageSource.causeMobDamage(this).setMagicDamage(), 6F + phase);
                        player.addPotionEffect(new PotionEffect(MobEffects.WITHER, 60));
                    }
                }
            }
        }
        if (phase == 3 && age == 14 && target != null) {
            // Homing souls: they can be struck out of the air.
            for (int i = 0; i < 2; i++) {
                EntityShulkerBullet soul = new EntityShulkerBullet(world, this, target, EnumFacing.Axis.Y);
                soul.setPosition(posX + (i == 0 ? -.8 : .8), posY + 2.4, posZ);
                server.spawnEntity(soul);
            }
            server.playSound(null, getPosition(), SoundEvents.ENTITY_SHULKER_SHOOT, SoundCategory.HOSTILE, 1.2F, .6F);
        }
    }

    private void slam(WorldServer server, int phase, long age) {
        if (age == 14 || phase == 3 && age == 22) {
            server.playSound(null, getPosition(), SoundEvents.ENTITY_IRONGOLEM_ATTACK, SoundCategory.HOSTILE, 1.5F, .5F);
            for (int ring = 1; ring <= 9; ring++)
                for (int i = 0; i < 6 + ring * 2; i++) {
                    double a = i * 2 * Math.PI / (6 + ring * 2);
                    server.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + Math.cos(a) * ring, posY + .1, posZ + Math.sin(a) * ring, 1, 0D, .1D, 0D, 0D,
                            net.minecraft.block.Block.getStateId(net.minecraft.init.Blocks.STONEBRICK.getDefaultState()));
                }
            for (EntityPlayer player : world.playerEntities) {
                if (player.isCreative() || player.isSpectator()) continue;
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

    /** He retreats to the middle of the room and raises soul crystals that feed his ward. */
    private void beginRitual(WorldServer server) {
        ritual++;
        NecromancerTower.Tower tower = tower(server);
        BlockPos middle = tower == null ? getPosition() : tower.bossPos();
        setPositionAndUpdate(middle.getX() + .5, middle.getY(), middle.getZ() + .5);
        getNavigator().clearPath();
        play(SUMMON);
        marks.clear();
        nextMove = server.getTotalWorldTime() + DURATION[SUMMON] + 30;
        int count = ritual == 1 ? 3 : 4;
        double ringRadius = tower == null ? 6 : Math.min(8, tower.inner() - 2.5);
        for (int i = 0; i < count; i++) {
            double a = i * 2 * Math.PI / count + ritual * .7;
            EntityEnderCrystal crystal = new EntityEnderCrystal(world);
            crystal.setShowBottom(false);
            crystal.setPosition(middle.getX() + .5 + Math.cos(a) * ringRadius, middle.getY() + 1.2, middle.getZ() + .5 + Math.sin(a) * ringRadius);
            crystal.setBeamTarget(new BlockPos(middle.getX(), middle.getY() + 2, middle.getZ()));
            crystal.getEntityData().setString(CRYSTAL_TAG, getUniqueID().toString());
            server.spawnEntity(crystal);
            server.spawnParticle(EnumParticleTypes.PORTAL, crystal.posX, crystal.posY + .5, crystal.posZ, 30, .3, .5, .3, .4);
        }
        crystals = count;
        server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 1.2F, 1.1F);
        announce("necrocraft.tower.boss_ritual");
        // The fighters are thrown back so that nobody stands inside the circle of crystals.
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

    /** A crystal fell: the Necromancer reels and loses a slice of his health. */
    private void crystalBroken(WorldServer server, int broken) {
        stunnedUntil = server.getTotalWorldTime() + 50;
        hurtResistantTime = 0;
        super.attackEntityFrom(DamageSource.OUT_OF_WORLD, getMaxHealth() * .04F * broken);
        server.playSound(null, getPosition(), SoundEvents.ENTITY_WITHER_HURT, SoundCategory.HOSTILE, 1.5F, .6F);
        server.spawnParticle(EnumParticleTypes.CRIT_MAGIC, posX, posY + 1.8, posZ, 40, .6, 1, .6, .2);
        if (crystals == 0) announce("necrocraft.tower.boss_ritual_done");
    }

    @Override
    public void onDeath(DamageSource source) {
        boolean tower = fighting() && !world.isRemote && !dead;
        super.onDeath(source);
        if (!tower) return;
        WorldServer server = (WorldServer) world;
        String boss = getUniqueID().toString();
        for (EntityLiving mob : server.getEntities(EntityLiving.class, e -> boss.equals(e.getEntityData().getString(MINION_TAG)))) mob.setDead();
        for (Entity crystal : server.getEntities(Entity.class, e -> boss.equals(e.getEntityData().getString(CRYSTAL_TAG)))) crystal.setDead();
        for (EntityPlayer player : server.playerEntities) {
            if (getDistanceSq(player) > 40 * 40) continue;
            player.addExperience(600);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.boss_dead"), true);
            if (player instanceof EntityPlayerMP) SystemQuests.event((EntityPlayerMP) player, SystemQuests.Kind.TOWER_BOSS, 1);
        }
        NecromancerTower.bossKilled(server, getEntityData().getLong(NecromancerTower.BOSS_TAG));
    }
}
