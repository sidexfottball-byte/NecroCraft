package studio.osx2.necrocraft;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;

/** The elves behind the gates: archers in packs, the dark one who comes from behind, and the king on his stag. */
public abstract class EntityElf extends EntityMob {
    public static final int NONE = 0;
    private static final DataParameter<Integer> ACT = EntityDataManager.createKey(EntityElf.class, DataSerializers.VARINT);
    private int seen, actAge, actLength;
    /** Ticks of plain footwork between two moves, so that one move does not run into the next. */
    int rest;
    private EntityLivingBase watched;
    private double lastX, lastZ, leadX, leadZ;

    EntityElf(World world) { super(world); }

    public abstract String id();

    /** The names of the clips in the model, by act number. */
    abstract String[] clips();

    public String clip() {
        int act = act();
        String[] clips = clips();
        return act > 0 && act < clips.length ? clips[act] : null;
    }

    /** Which elves a gate puts in place of its usual monster, if any. */
    static EntityLiving slot(World world, GateData.Gate gate, boolean boss, boolean chief, int index) {
        if (gate.private_() || gate.goblin() || gate.metro) return null;
        int last = gate.rooms().length - 1;
        boolean closing = !boss && gate.stage == last - 1 && gate.waiting == 0 && index == 0;
        if (gate.elven) return chief ? new King(world) : closing ? new Dark(world) : new Archer(world);
        if (gate.rank == 4) {
            // A gate: the King at the end, archers in every hall, one Dark Elf in the middle one (with the last of its waves)
            if (chief) return new King(world);
            boolean middle = !boss && gate.stage == Math.max(1, last / 2) && gate.waiting == 0 && index == 0;
            return middle ? new Dark(world) : new Archer(world);
        }
        if (chief) return null;
        if (closing && gate.rank == 3) return new Dark(world);
        if ((gate.rank == 3 || gate.rank == 4) && world.rand.nextInt(3) == 0) return new Archer(world);
        return null;
    }

    public int act() { return dataManager.get(ACT) & 31; }

    public float actTicks(float partial) { return actAge + partial; }

    int actAge() { return actAge; }

    void begin(int act, int length) {
        int value = act | ((dataManager.get(ACT) >> 5) + 1 & 0xffff) << 5;
        dataManager.set(ACT, value);
        seen = value;
        actAge = 0;
        actLength = length;
        getNavigator().clearPath();
    }

    void cut() { actLength = Math.min(actLength, actAge + 8); }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(ACT, 0);
    }

    @Override protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(7, new EntityAIWanderAvoidWater(this, .8));
        tasks.addTask(8, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        int now = dataManager.get(ACT);
        if (now != seen) {
            seen = now;
            actAge = 0;
        } else if ((now & 31) != NONE) {
            actAge++;
            if (!world.isRemote && actAge >= actLength) {
                dataManager.set(ACT, now & ~31);
                rest = 5;
            }
        }
    }

    @Override protected void updateAITasks() {
        super.updateAITasks();
        EntityLivingBase target = getAttackTarget();
        if (target != null && !target.isEntityAlive()) target = null;
        if (rest > 0) rest--;
        if (target != watched) {
            watched = target;
            leadX = leadZ = 0;
        } else if (target != null) {
            leadX = leadX * .6 + MathHelper.clamp(target.posX - lastX, -.6, .6) * .4;
            leadZ = leadZ * .6 + MathHelper.clamp(target.posZ - lastZ, -.6, .6) * .4;
        }
        if (target != null) {
            lastX = target.posX;
            lastZ = target.posZ;
            // one of them has seen you: all of them have
            if ((ticksExisted + getEntityId()) % 20 == 0)
                for (EntityElf kin : world.getEntitiesWithinAABB(EntityElf.class, getEntityBoundingBox().grow(20, 8, 20)))
                    if (kin != this && kin.getAttackTarget() == null && java.util.Objects.equals(Servants.ownerOf(kin), Servants.ownerOf(this))) kin.setAttackTarget(target);
        }
        think(target);
    }

    abstract void think(EntityLivingBase target);

    /** Where the target will be in so many ticks if it keeps going the way it is going. */
    Vec3d ahead(EntityLivingBase target, double ticks) {
        return new Vec3d(target.posX + leadX * ticks, target.posY, target.posZ + leadZ * ticks);
    }

    float yawTo(double x, double z) { return (float) Math.toDegrees(Math.atan2(z - posZ, x - posX)) - 90; }

    void face(EntityLivingBase target) {
        rotationYaw = renderYawOffset = rotationYawHead = yawTo(target.posX, target.posZ);
    }

    void turnTo(EntityLivingBase target, float most) {
        float off = MathHelper.wrapDegrees(yawTo(target.posX, target.posZ) - rotationYaw);
        rotationYaw = renderYawOffset = rotationYawHead = rotationYaw + MathHelper.clamp(off, -most, most);
    }

    boolean foe(EntityLivingBase one) {
        if (one == this || !one.isEntityAlive()) return false;
        UUID master = Servants.ownerOf(this);
        // raised as a shadow: it fights what its master fights, never the master, their squad or their friends
        if (master != null) return !(one instanceof EntityPlayer) && !master.equals(one.getUniqueID()) && !master.equals(Servants.ownerOf(one))
                && ServantAi.isAttackable(one) && (one == getAttackTarget() || one instanceof net.minecraft.entity.monster.IMob);
        if (one instanceof EntityElf) return false;
        if (one instanceof EntityPlayer) return !((EntityPlayer) one).isCreative() && !((EntityPlayer) one).isSpectator();
        if (one == getAttackTarget()) return true;
        return one instanceof EntityLiving && (Servants.ownerOf((EntityLiving) one) != null || ((EntityLiving) one).getAttackTarget() == this);
    }

    int foesWithin(double reach) {
        int n = 0;
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(reach, 2, reach)))
            if (foe(one) && getDistance(one) < reach + width / 2) n++;
        return n;
    }

    /** An arrow, a snowball or a fireball on its way here. */
    boolean threatened() {
        for (Entity e : world.getEntitiesWithinAABB(Entity.class, getEntityBoundingBox().grow(7),
                e -> e instanceof EntityArrow || e instanceof EntityThrowable || e instanceof EntityFireball)) {
            if (e instanceof EntityArrow && ((EntityArrow) e).shootingEntity instanceof EntityElf) continue;
            Vec3d way = new Vec3d(e.motionX, e.motionY, e.motionZ);
            if (way.lengthSquared() < .09) continue;
            Vec3d to = new Vec3d(posX - e.posX, posY + height * .5 - e.posY, posZ - e.posZ);
            if (way.normalize().dotProduct(to.normalize()) > .94) return true;
        }
        return false;
    }

    /** The target has just begun a swing, close by and looking this way. */
    boolean menaced(EntityLivingBase target) {
        if (!target.isSwingInProgress || target.swingProgressInt > 2 || getDistance(target) > 4.2 + width / 2) return false;
        Vec3d to = new Vec3d(posX - target.posX, 0, posZ - target.posZ).normalize();
        Vec3d look = target.getLookVec();
        return new Vec3d(look.x, 0, look.z).normalize().dotProduct(to) > .6;
    }

    /** There is ground to land on there, and it is not lava. */
    boolean safe(double x, double y, double z) {
        BlockPos at = new BlockPos(x, y + .2, z);
        for (int down = 0; down < 5; down++, at = at.down()) {
            net.minecraft.block.material.Material here = world.getBlockState(at).getMaterial();
            if (here == net.minecraft.block.material.Material.LAVA) return false;
            if (here.blocksMovement()) return down > 0;
        }
        return false;
    }

    /** A quick step out of the line, to whichever side has floor under it. */
    boolean sidestep(EntityLivingBase target, int leftAct, int rightAct) {
        face(target);
        double yaw = Math.toRadians(rotationYaw);
        int side = rand.nextBoolean() ? 1 : -1;
        for (int tries = 0; tries < 2; tries++, side = -side) {
            double x = Math.cos(yaw) * side, z = Math.sin(yaw) * side;
            if (!safe(posX + x * 3, posY, posZ + z * 3)) continue;
            begin(side > 0 ? leftAct : rightAct, 10);
            motionX = x * .78;
            motionZ = z * .78;
            motionY = .26;
            isAirBorne = true;
            velocityChanged = true;
            return true;
        }
        return false;
    }

    boolean blow(EntityLivingBase one, float damage) {
        // every cut of a combination counts, not just the first
        one.hurtResistantTime = 0;
        return one.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
    }

    /** One blow in front of the elf: it misses whoever has stepped out of reach or round the side. */
    boolean strike(EntityLivingBase target, double reach, float damage) {
        if (target == null || !target.isEntityAlive()) return false;
        double dx = target.posX - posX, dz = target.posZ - posZ, flat = Math.sqrt(dx * dx + dz * dz);
        if (flat > reach + target.width / 2 || Math.abs(target.posY - posY) > height) return false;
        float off = MathHelper.wrapDegrees(yawTo(target.posX, target.posZ) - rotationYaw);
        if (flat > 1.2 && Math.abs(off) > 75) return false;
        return blow(target, damage);
    }

    /** Every foe in reach inside an arc; {@code middle} is where the arc points, in degrees from the elf's nose. */
    void arc(double reach, float middle, float half, float damage, double push) {
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(reach, 1, reach))) {
            if (!foe(one)) continue;
            double dx = one.posX - posX, dz = one.posZ - posZ, flat = Math.sqrt(dx * dx + dz * dz);
            if (flat > reach + one.width / 2) continue;
            float off = MathHelper.wrapDegrees(yawTo(one.posX, one.posZ) - rotationYaw - middle);
            if (flat > 1 && Math.abs(off) > half) continue;
            if (blow(one, damage) && push > 0) shove(one, push);
        }
    }

    void shove(EntityLivingBase one, double force) {
        one.knockBack(this, (float) force, posX - one.posX, posZ - one.posZ);
        one.velocityChanged = true;
    }

    @Override public void fall(float distance, float multiplier) {}

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_ILLAGER_CAST_SPELL; }

    @Override protected SoundEvent getDeathSound() { return SoundEvents.EVOCATION_ILLAGER_DEATH; }

    private void attributes(double health, double speed, double armour) {
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(health);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(speed);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(armour);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
        setHealth(getMaxHealth());
    }

    // -------------------------------------------------------------------------------------------- the archer
    /** Circles at bowshot, leads its arrows, rolls out of the way, and rains on whoever hides. */
    @SummonableMob(id="elf_archer",mana=60,slots=1,level=1)
    public static final class Archer extends EntityElf {
        static final int SHOT = 1, FAN = 2, HOP = 3, KICK = 4, RAIN = 5, DODGE_L = 6, DODGE_R = 7;
        private static final String[] CLIPS = {null, "shot", "fan", "hop", "kick", "rain", "dodge_l", "dodge_r"};
        private int shoot = 15, fan = 70, hop, kick, rain = 120, dodge, side = 1;
        /** Every second volley goes wide: how far to the side it is aimed, 0 for the one that is aimed true. */
        private int volleys;
        private double wide;

        public Archer(World world) {
            super(world);
            setSize(.6F, 1.95F);
            experienceValue = 18;
            side = rand.nextBoolean() ? 1 : -1;
        }

        @Override public String id() { return "elf_archer"; }

        @Override String[] clips() { return CLIPS; }

        @Override protected void applyEntityAttributes() {
            super.applyEntityAttributes();
            super.attributes(70, .34, 6);
        }

        @Override void think(EntityLivingBase target) {
            if (shoot > 0) shoot--;
            if (fan > 0) fan--;
            if (hop > 0) hop--;
            if (kick > 0) kick--;
            if (rain > 0) rain--;
            if (dodge > 0) dodge--;
            if (target == null) return;
            int age = actAge();
            double d = getDistance(target);
            switch (act()) {
                case SHOT:
                    if (age < 10) face(target);
                    if (age == 10) {
                        volley(2.4);
                        loose(target, 9, 0, 1.7);
                    }
                    return;
                case FAN:
                    if (age < 13) face(target);
                    if (age == 13) {
                        volley(5.5);
                        for (int i = -2; i <= 2; i++) loose(target, 6, i * 12, 1.45);
                    }
                    return;
                case HOP:
                    if (age < 10) face(target);
                    if (age == 3) springBack(target);
                    if (age == 10) {
                        volley(2.4);
                        loose(target, 9, 0, 1.8);
                    }
                    return;
                case KICK:
                    if (age < 5) face(target);
                    if (age == 6 && strike(target, 3, 8)) {
                        shove(target, 1.2);
                        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1F, 1.2F);
                    }
                    return;
                case RAIN:
                    if (age < 16) face(target);
                    if (age == 16) rainOn(target);
                    return;
                case DODGE_L:
                case DODGE_R:
                    return;
                default:
            }
            getLookHelper().setLookPositionWithEntity(target, 40, 40);
            boolean sees = getEntitySenses().canSee(target);
            if (dodge == 0 && onGround && (threatened() || menaced(target) && rand.nextFloat() < .5F)
                    && sidestep(target, DODGE_L, DODGE_R)) {
                dodge = 40;
                return;
            }
            if (rest == 0) {
                if (d < 2.9 && kick == 0) {
                    face(target);
                    begin(KICK, 14);
                    kick = 50;
                    return;
                }
                if (d < 5.5 && hop == 0 && onGround) {
                    face(target);
                    begin(HOP, 18);
                    hop = 75;
                    return;
                }
                if (rain == 0 && d < 28 && (target.isActiveItemStackBlocking() || !sees || d > 11)) {
                    face(target);
                    begin(RAIN, 28);
                    rain = 200 + rand.nextInt(80);
                    return;
                }
                if (sees && fan == 0 && d < 11) {
                    face(target);
                    begin(FAN, 22);
                    fan = 100 + rand.nextInt(40);
                    return;
                }
                if (sees && shoot == 0 && d < 28) {
                    face(target);
                    begin(SHOT, 16);
                    shoot = 24 + rand.nextInt(14);
                    return;
                }
            }
            if (ticksExisted % 6 != 0) return;
            if (!sees || d > 16) {
                getNavigator().tryMoveToEntityLiving(target, 1.3);
                return;
            }
            if (rand.nextInt(14) == 0) side = -side;
            double a = Math.atan2(posZ - target.posZ, posX - target.posX) + side * .55, r = d < 6 ? 11 : 9;
            double x = target.posX + Math.cos(a) * r, z = target.posZ + Math.sin(a) * r;
            if (!safe(x, posY, z) || !getNavigator().tryMoveToXYZ(x, posY, z, d < 6 ? 1.4 : 1.1)) side = -side;
        }

        /** One volley in two is aimed true, the other sails past to one side. */
        private void volley(double reach) {
            wide = (volleys++ & 1) == 1 ? (rand.nextBoolean() ? 1 : -1) * (reach + rand.nextDouble() * 1.1) : 0;
        }

        private void loose(EntityLivingBase target, float damage, float turn, double speed) {
            Vec3d aim = ahead(target, getDistance(target) / speed);
            if (wide != 0) {
                double dx = target.posX - posX, dz = target.posZ - posZ, n = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
                aim = aim.addVector(-dz / n * wide, 0, dx / n * wide);
            }
            EntityMercFx.aimed(this, target, EntityMercFx.ARROW, damage, aim, turn, speed);
        }

        private void springBack(EntityLivingBase target) {
            double dx = posX - target.posX, dz = posZ - target.posZ, d = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
            dx /= d;
            dz /= d;
            if (!safe(posX + dx * 4, posY, posZ + dz * 4)) {
                double turn = dx;
                dx = -dz * side;
                dz = turn * side;
                if (!safe(posX + dx * 4, posY, posZ + dz * 4)) dx = dz = 0;
            }
            motionX = dx * .9;
            motionZ = dz * .9;
            motionY = .5;
            isAirBorne = true;
            velocityChanged = true;
        }

        private void rainOn(EntityLivingBase target) {
            Vec3d centre = ahead(target, 16);
            double start = rand.nextDouble() * Math.PI * 2;
            for (int i = 0; i < 5; i++) {
                double a = start + i * Math.PI / 2, r = i == 0 ? 0 : 2.7;
                EntityMercFx.rain(this, centre.x + Math.sin(a) * r, centre.y, centre.z + Math.cos(a) * r, 10, i * 3);
            }
            playSound(SoundEvents.ENTITY_ARROW_SHOOT, 1.4F, .6F);
        }

        @Override protected void dropFewItems(boolean byPlayer, int looting) {
            dropItem(Items.ARROW, 2 + rand.nextInt(5 + looting));
            if (rand.nextInt(2) == 0) dropItem(Items.EMERALD, 1 + rand.nextInt(2));
        }
    }

    // -------------------------------------------------------------------------------- the dark one, a mini-boss
    /** Cuts in threes, parries a swing and answers it, and picks the moment you eat or raise a shield. */
    @SummonableMob(id="dark_elf",mana=130,slots=1,level=1)
    public static final class Dark extends EntityElf {
        static final int COMBO = 1, VANISH = 2, SPLIT = 3, DASH = 4, GUARD = 5, RIPOSTE = 6, KNIVES = 7, SPIN = 8, DODGE_L = 9, DODGE_R = 10;
        private static final String[] CLIPS = {null, "combo", "vanish", "split", "dash", "guard", "riposte", "knives", "spin", "dodge_l", "dodge_r"};
        private static final DataParameter<Boolean> CLONE = EntityDataManager.createKey(Dark.class, DataSerializers.BOOLEAN);
        private int combo, vanish = 110, split = 30, dash = 30, guard = 40, knives = 60, spin = 80, dodge;
        private double dashX, dashZ;
        private UUID real;
        private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.necrocraft.dark_elf.name"),
                BossInfo.Color.PURPLE, BossInfo.Overlay.NOTCHED_6);

        public Dark(World world) {
            super(world);
            setSize(.6F, 2F);
            experienceValue = 220;
        }

        @Override public String id() { return "dark_elf"; }

        @Override String[] clips() { return CLIPS; }

        public boolean clone_() { return dataManager.get(CLONE); }

        @Override protected void entityInit() {
            super.entityInit();
            dataManager.register(CLONE, false);
        }

        @Override protected void applyEntityAttributes() {
            super.applyEntityAttributes();
            super.attributes(520, .39, 12);
            getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.75);
        }

        private boolean hidden() { return act() == VANISH && actAge() >= 5 && actAge() < 21; }

        private int cooldown(int ticks) { return getHealth() < getMaxHealth() / 2 ? ticks * 7 / 10 : ticks; }

        @Override void think(EntityLivingBase target) {
            if (combo > 0) combo--;
            if (vanish > 0) vanish--;
            if (split > 0) split--;
            if (dash > 0) dash--;
            if (guard > 0) guard--;
            if (knives > 0) knives--;
            if (spin > 0) spin--;
            if (dodge > 0) dodge--;
            bar.setPercent(getHealth() / getMaxHealth());
            if (act() != VANISH && isInvisible()) setInvisible(false);
            if (target == null) return;
            int age = actAge();
            double d = getDistance(target);
            float share = clone_() ? .35F : 1;
            switch (act()) {
                case COMBO:
                    if (age < 6 || age > 9 && age < 15 || age > 18 && age < 24) face(target);
                    if ((age == 4 || age == 13 || age == 23) && d > 1.9) step(.42);
                    if (age == 6) cut(target, 3.3, 8 * share);
                    if (age == 15) cut(target, 3.3, 8 * share);
                    if (age == 25) cut(target, 3.6, 13 * share);
                    return;
                case VANISH:
                    if (age == 5) {
                        EntityMercFx.show(world, EntityMercFx.BLINK, this);
                        playSound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, .8F, .7F);
                        setInvisible(true);
                    }
                    if (age == 19) behind(target);
                    if (age == 21) {
                        setInvisible(false);
                        EntityMercFx.show(world, EntityMercFx.BLINK, this);
                        playSound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, 1F, 1.2F);
                    }
                    if (age == 25) cut(target, 3.8, 16);
                    return;
                case SPLIT:
                    face(target);
                    if (age == 12) split(target);
                    return;
                case DASH:
                    if (age < 5) face(target);
                    if (age == 5) {
                        Vec3d to = ahead(target, 6);
                        double dx = to.x - posX, dz = to.z - posZ, far = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
                        dashX = dx / far;
                        dashZ = dz / far;
                        rotationYaw = renderYawOffset = rotationYawHead = yawTo(to.x, to.z);
                        EntityMercFx.show(world, EntityMercFx.BLINK, this);
                        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1F, .7F);
                    }
                    if (age >= 5 && age < 11) {
                        boolean go = d > 2.1 && safe(posX + dashX * 1.4, posY, posZ + dashZ * 1.4);
                        motionX = go ? dashX * 1.05 : 0;
                        motionZ = go ? dashZ * 1.05 : 0;
                    }
                    if (age == 11) {
                        face(target);
                        cut(target, 3.8, 12);
                    }
                    return;
                case GUARD:
                    face(target);
                    return;
                case RIPOSTE:
                    if (age < 4) face(target);
                    if (age == 2 && d > 2) step(.6);
                    if (age == 5) cut(target, 4.2, 15);
                    return;
                case KNIVES:
                    if (age < 9) face(target);
                    if (age == 9) {
                        Vec3d at = ahead(target, d / 1.5);
                        for (int i = -1; i <= 1; i++) EntityMercFx.aimed(this, target, EntityMercFx.KNIFE, 7, at, i * 10, 1.5);
                    }
                    return;
                case SPIN:
                    if (age >= 6 && age < 20 && d > 1.8) {
                        turnTo(target, 40);
                        step(.16);
                    }
                    if (age == 9 || age == 19) {
                        arc(3.9, 0, 180, 10, .5);
                        EntityMercFx.show(world, EntityMercFx.SLASH, this);
                        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, 1.1F);
                    }
                    return;
                case DODGE_L:
                case DODGE_R:
                    return;
                default:
            }
            getLookHelper().setLookPositionWithEntity(target, 60, 60);
            boolean sees = getEntitySenses().canSee(target);
            if (!clone_()) {
                if (guard == 0 && menaced(target) && rand.nextFloat() < .6F) {
                    face(target);
                    begin(GUARD, 18);
                    guard = cooldown(100);
                    return;
                }
                if (dodge == 0 && onGround && threatened() && sidestep(target, DODGE_L, DODGE_R)) {
                    dodge = cooldown(32);
                    return;
                }
            }
            if (rest == 0) {
                if (clone_()) {
                    if (d < 3.2 && combo == 0) {
                        face(target);
                        begin(COMBO, 32);
                        combo = 70;
                        return;
                    }
                } else if (choose(target, d, sees)) return;
            }
            if (ticksExisted % 4 != 0) return;
            if (d > 2.3) {
                // never straight at them
                double weave = d > 4 && d < 10 ? Math.sin(ticksExisted * .13 + getEntityId()) * 2.6 : 0;
                double dx = target.posX - posX, dz = target.posZ - posZ, far = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
                double x = target.posX - dz / far * weave, z = target.posZ + dx / far * weave;
                if (weave == 0 || !safe(x, target.posY, z) || !getNavigator().tryMoveToXYZ(x, target.posY, z, 1.3))
                    getNavigator().tryMoveToEntityLiving(target, 1.3);
            } else getNavigator().clearPath();
        }

        private boolean choose(EntityLivingBase target, double d, boolean sees) {
            boolean shield = target.isActiveItemStackBlocking();
            EnumAction busy = target.isHandActive() ? target.getActiveItemStack().getItemUseAction() : EnumAction.NONE;
            boolean distracted = busy == EnumAction.EAT || busy == EnumAction.DRINK || busy == EnumAction.BOW;
            if (getHealth() < getMaxHealth() / 2 && split == 0 && clones().isEmpty()) {
                begin(SPLIT, 24);
                split = 380;
            } else if (distracted && dash == 0 && sees && d > 2.5 && d < 16) {
                face(target);
                begin(DASH, 18);
                dash = cooldown(80);
            } else if (vanish == 0 && d < 18 && (shield || rand.nextInt(3) > 0)) {
                begin(VANISH, 32);
                vanish = cooldown(180);
            } else if (spin == 0 && (foesWithin(3.8) >= 2 || getHealth() < getMaxHealth() / 2 && d < 3.5)) {
                face(target);
                begin(SPIN, 26);
                spin = cooldown(150);
            } else if (d < 3.3 && combo == 0) {
                face(target);
                begin(COMBO, 32);
                combo = cooldown(42);
            } else if (knives == 0 && sees && d >= 6.5 && d < 22 && (dash > 0 || rand.nextBoolean())) {
                face(target);
                begin(KNIVES, 18);
                knives = cooldown(85);
            } else if (dash == 0 && sees && d > 4.5 && d < 13) {
                face(target);
                begin(DASH, 18);
                dash = cooldown(95);
            } else return false;
            return true;
        }

        private void step(double force) {
            double yaw = Math.toRadians(rotationYaw), x = -Math.sin(yaw), z = Math.cos(yaw);
            if (!safe(posX + x, posY, posZ + z)) return;
            motionX = x * force;
            motionZ = z * force;
        }

        private void cut(EntityLivingBase target, double reach, float damage) {
            strike(target, reach, damage);
            EntityMercFx.show(world, EntityMercFx.SLASH, this);
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1F, 1.3F);
        }

        private void behind(EntityLivingBase target) {
            double yaw = Math.toRadians(target.rotationYaw);
            for (double far : new double[]{2.2, 1.5, -2}) {
                double x = target.posX + Math.sin(yaw) * far, z = target.posZ - Math.cos(yaw) * far;
                if (free(x, target.posY, z)) {
                    setPositionAndUpdate(x, target.posY, z);
                    break;
                }
            }
            face(target);
        }

        private boolean free(double x, double y, double z) {
            return world.getCollisionBoxes(this, getEntityBoundingBox().offset(x - posX, y - posY + .05, z - posZ)).isEmpty()
                    && world.getBlockState(new BlockPos(x, y - .6, z)).getMaterial().blocksMovement();
        }

        private List<Dark> clones() {
            return world.getEntitiesWithinAABB(Dark.class, getEntityBoundingBox().grow(40), e -> e.isEntityAlive() && e.clone_() && getUniqueID().equals(e.real));
        }

        /** He and two of him come out around the target, and he himself may be any of the three. */
        private void split(EntityLivingBase target) {
            double start = rand.nextDouble() * Math.PI * 2;
            int mine = rand.nextInt(3);
            playSound(SoundEvents.ENTITY_ILLAGER_MIRROR_MOVE, 1.3F, .8F);
            for (int i = 0; i < 3; i++) {
                double a = start + i * Math.PI * 2 / 3, x = target.posX + Math.sin(a) * 4, z = target.posZ + Math.cos(a) * 4;
                boolean open = free(x, target.posY, z);
                if (!open) {
                    x = posX;
                    z = posZ;
                }
                if (i == mine) {
                    if (open) setPositionAndUpdate(x, target.posY, z);
                    face(target);
                    EntityMercFx.show(world, EntityMercFx.BLINK, this);
                    continue;
                }
                Dark copy = new Dark(world);
                copy.dataManager.set(CLONE, true);
                copy.real = getUniqueID();
                copy.setLocationAndAngles(x, open ? target.posY : posY, z, 0, 0);
                copy.setHealth(copy.getMaxHealth() * Math.max(.05F, getHealth() / getMaxHealth()));
                copy.experienceValue = 0;
                if (getEntityData().hasKey(GateDungeon.TAG)) copy.getEntityData().setInteger(GateDungeon.TAG, getEntityData().getInteger(GateDungeon.TAG));
                UUID master = Servants.ownerOf(this);
                if (master != null) {
                    copy.getEntityData().setUniqueId(BestiaryKills.SERVANT_OWNER_TAG, master);
                    copy.targetTasks.taskEntries.clear();
                }
                copy.setAttackTarget(target);
                copy.face(target);
                world.spawnEntity(copy);
                EntityMercFx.show(world, EntityMercFx.BLINK, copy);
            }
        }

        @Override public void onLivingUpdate() {
            super.onLivingUpdate();
            if (!world.isRemote && clone_() && ticksExisted > 300) pop();
        }

        private void pop() {
            EntityMercFx.show(world, EntityMercFx.BLINK, this);
            playSound(SoundEvents.ENTITY_ILLAGER_MIRROR_MOVE, 1F, 1.4F);
            setDead();
        }

        @Override public boolean attackEntityFrom(DamageSource source, float amount) {
            if (source != DamageSource.OUT_OF_WORLD && hidden()) return false;
            if (!world.isRemote && clone_() && source != DamageSource.OUT_OF_WORLD) {
                if (source.getTrueSource() == null) return false;
                pop();
                if (source.getTrueSource() instanceof EntityPlayer) {
                    EntityPlayer fooled = (EntityPlayer) source.getTrueSource();
                    fooled.attackEntityFrom(DamageSource.MAGIC, 4);
                    fooled.sendStatusMessage(new TextComponentTranslation("necrocraft.elf.clone"), true);
                }
                return false;
            }
            Entity from = source.getImmediateSource();
            if (!world.isRemote && from != null && act() == GUARD && actAge() < 17 && !source.isUnblockable()
                    && Math.abs(MathHelper.wrapDegrees(yawTo(from.posX, from.posZ) - rotationYaw)) < 100) {
                playSound(SoundEvents.ITEM_SHIELD_BLOCK, 1.3F, 1.4F);
                Entity who = source.getTrueSource();
                if (who instanceof EntityLivingBase && getDistance(who) < 5.5) {
                    setAttackTarget((EntityLivingBase) who);
                    face((EntityLivingBase) who);
                    begin(RIPOSTE, 15);
                }
                return false;
            }
            return super.attackEntityFrom(source, amount);
        }

        @Override public void onDeath(DamageSource cause) {
            super.onDeath(cause);
            if (!world.isRemote) for (Dark copy : clones()) copy.pop();
        }

        @Override public boolean isNonBoss() { return clone_(); }

        @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return !clone_() && super.writeToNBTOptional(tag); }

        @Override public void addTrackingPlayer(EntityPlayerMP player) {
            super.addTrackingPlayer(player);
            if (!clone_() && Servants.ownerOf(this) == null && !getEntityData().getBoolean("NecroCraftGateBoss")) bar.addPlayer(player);
        }

        @Override public void removeTrackingPlayer(EntityPlayerMP player) {
            super.removeTrackingPlayer(player);
            bar.removePlayer(player);
        }

        @Override protected void dropFewItems(boolean byPlayer, int looting) {
            if (clone_()) return;
            dropItem(Items.EMERALD, 10 + rand.nextInt(9 + looting));
            dropItem(Items.DIAMOND, 1 + rand.nextInt(3));
        }
    }

    // ------------------------------------------------------------------------- the forest king, an S-gate master
    /** Watches where you stand: antlers in front, the staff at his side, hooves behind, and a leap if you run. */
    @SummonableMob(id="elf_king",mana=160,slots=1,level=1)
    public static final class King extends EntityElf {
        static final int ANTLERS = 1, CHARGE = 2, ROOTS = 3, CALL = 4, KICK = 5, STOMP = 6, SWEEP = 7, LEAP = 8, ROAR = 9;
        private static final String[] CLIPS = {null, "antlers", "charge", "roots", "call", "kick", "stomp", "sweep", "leap", "roar"};
        private int antlers, charge = 130, roots = 60, call = 240, kick, stomp = 100, sweep, leap = 90, chain, pattern;
        private boolean roared, landed;
        private double runX, runZ;
        private final Set<UUID> trampled = new HashSet<>();
        private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.necrocraft.elf_king.name"),
                BossInfo.Color.GREEN, BossInfo.Overlay.NOTCHED_10);

        public King(World world) {
            super(world);
            setSize(1.5F, 3.3F);
            stepHeight = 1.1F;
            experienceValue = 900;
        }

        @Override public String id() { return "elf_king"; }

        @Override String[] clips() { return CLIPS; }

        @Override protected void applyEntityAttributes() {
            super.applyEntityAttributes();
            super.attributes(1024, .36, 16);
            getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        }

        private boolean angry() { return getHealth() < getMaxHealth() / 2; }

        @Override void think(EntityLivingBase target) {
            if (antlers > 0) antlers--;
            if (charge > 0) charge--;
            if (roots > 0) roots--;
            if (call > 0) call--;
            if (kick > 0) kick--;
            if (stomp > 0) stomp--;
            if (sweep > 0) sweep--;
            if (leap > 0) leap--;
            bar.setPercent(getHealth() / getMaxHealth());
            if (target == null) return;
            int age = actAge();
            double d = getDistance(target);
            switch (act()) {
                case ANTLERS:
                    if (age < 6) face(target);
                    if (age == 8) {
                        if (strike(target, 4.8, 16)) {
                            target.motionY += .6;
                            target.velocityChanged = true;
                        }
                        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.4F, .7F);
                    }
                    return;
                case CHARGE:
                    charging(target, age, d);
                    return;
                case ROOTS:
                    face(target);
                    if (age == 12) raiseRoots(target, d);
                    return;
                case CALL:
                    if (age == 15) {
                        if (Servants.ownerOf(this) != null) grove();
                        else callArchers(target, angry() ? 3 : 2);
                    }
                    return;
                case KICK:
                    if (age == 7) {
                        arc(5.4, 180, 75, 15, 1.7);
                        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.8F, .5F);
                    }
                    return;
                case STOMP:
                    if (age < 10) turnTo(target, 12);
                    if (age == 16) slam();
                    return;
                case SWEEP:
                    if (age < 5) turnTo(target, 25);
                    if (age == 9) {
                        arc(5.8, 0, 125, 14, .9);
                        EntityMercFx.show(world, EntityMercFx.SLASH, this);
                        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.8F, .6F);
                    }
                    return;
                case LEAP:
                    if (age < 8) face(target);
                    if (age == 8) launch(target);
                    if (age > 14 && onGround && !landed) {
                        landed = true;
                        slam();
                        cut();
                    }
                    return;
                case ROAR:
                    if (age == 16) {
                        playSound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 2.5F, 1.2F);
                        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(12, 4, 12)))
                            if (foe(one)) shove(one, 2);
                        if (Servants.ownerOf(this) == null) callArchers(target, 3);
                    }
                    return;
                default:
            }
            boolean sees = getEntitySenses().canSee(target);
            if (rest == 0 && choose(target, d, sees)) return;
            if (d > 3.6) {
                if (ticksExisted % 4 == 0) getNavigator().tryMoveToEntityLiving(target, angry() ? 1.3 : 1.15);
            } else {
                getNavigator().clearPath();
                // a stag turns slowly: circling him is possible, and it is what the hooves are for
                turnTo(target, 5);
            }
        }

        private boolean choose(EntityLivingBase target, double d, boolean sees) {
            float off = Math.abs(MathHelper.wrapDegrees(yawTo(target.posX, target.posZ) - rotationYaw));
            if (angry() && !roared) {
                roared = true;
                face(target);
                begin(ROAR, 40);
            } else if (kick == 0 && d < 5.4 && off > 115) {
                begin(KICK, 16);
                kick = 65;
            } else if (sweep == 0 && d < 5.6 && off > 45) {
                begin(SWEEP, 20);
                sweep = 55;
            } else if (stomp == 0 && d < 7.5 && (foesWithin(7) >= 2 || angry() || rand.nextInt(3) == 0)) {
                begin(STOMP, 30);
                stomp = angry() ? 130 : 190;
            } else if (antlers == 0 && d < 4.8) {
                face(target);
                begin(ANTLERS, 17);
                antlers = 30;
            } else if (leap == 0 && d > 8 && d < 24 && (target.posY > posY + 1.5 || !sees || rand.nextBoolean())) {
                face(target);
                landed = false;
                begin(LEAP, 40);
                leap = angry() ? 140 : 210;
            } else if (roots == 0 && d < 28) {
                begin(ROOTS, 34);
                roots = angry() ? 105 : 155;
            } else if (call == 0 && (Servants.ownerOf(this) != null ? wounded() : archers() < 4)) {
                begin(CALL, 30);
                call = Servants.ownerOf(this) != null ? 360 : 460;
                playSound(SoundEvents.EVOCATION_ILLAGER_PREPARE_SUMMON, 2F, 1F);
            } else if (charge == 0 && d > 6 && d < 26 && sees) {
                face(target);
                chain = 0;
                begin(CHARGE, 44);
                charge = angry() ? 150 : 210;
                playSound(SoundEvents.ENTITY_HORSE_ANGRY, 2F, .6F);
            } else return false;
            return true;
        }

        private void charging(EntityLivingBase target, int age, double d) {
            if (age < 12) {
                Vec3d to = ahead(target, 10);
                double dx = to.x - posX, dz = to.z - posZ, far = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
                runX = dx / far;
                runZ = dz / far;
                rotationYaw = renderYawOffset = rotationYawHead = yawTo(to.x, to.z);
                trampled.clear();
            } else if (age >= 14 && age < 35) {
                if (!safe(posX + runX * 2, posY, posZ + runZ * 2) || collidedHorizontally && age > 17) {
                    cut();
                    return;
                }
                motionX = runX * .88;
                motionZ = runZ * .88;
                if (age % 7 == 0) playSound(SoundEvents.ENTITY_HORSE_GALLOP, 2F, .7F);
                for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(.7, .2, .7))) {
                    if (!foe(one) || !trampled.add(one.getUniqueID())) continue;
                    if (blow(one, 20)) shove(one, 1.5);
                }
            } else if (age == 36 && angry() && chain < 2 && d > 4) {
                // wounded, he wheels round and comes again
                chain++;
                begin(CHARGE, 44);
            }
        }

        private void launch(EntityLivingBase target) {
            Vec3d to = ahead(target, 14);
            double dx = to.x - posX, dz = to.z - posZ, far = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
            double speed = Math.min(far, 19) * .115;
            motionX = dx / far * speed;
            motionZ = dz / far * speed;
            motionY = .74 + Math.min(6, Math.max(0, target.posY - posY)) * .07;
            onGround = false;
            isAirBorne = true;
            velocityChanged = true;
            playSound(SoundEvents.ENTITY_HORSE_JUMP, 2F, .6F);
        }

        private void slam() {
            EntityMercFx.quake(this, 14);
            playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1.6F, .6F);
        }

        private void raiseRoots(EntityLivingBase target, double d) {
            Set<EntityLivingBase> marked = new HashSet<>();
            marked.add(target);
            for (EntityPlayer player : world.playerEntities)
                if (foe(player) && getDistanceSq(player) < 28 * 28) marked.add(player);
            boolean line = d > 7 && pattern++ % 2 == 0;
            for (EntityLivingBase one : marked) {
                if (line) {
                    // a furrow that runs from his staff to the prey and past it
                    double dx = one.posX - posX, dz = one.posZ - posZ, far = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
                    int step = 0;
                    for (double along = 2.5; along < far + 4; along += 2.1, step++)
                        root(posX + dx / far * along, one.posY, posZ + dz / far * along, step * 2);
                } else {
                    Vec3d centre = ahead(one == target ? target : one, one == target ? 14 : 0);
                    root(one.posX, one.posY, one.posZ, 0);
                    root(centre.x, centre.y, centre.z, 5);
                    int more = angry() ? 6 : 4;
                    double start = rand.nextDouble() * Math.PI * 2;
                    for (int i = 0; i < more; i++) {
                        double a = start + i * Math.PI * 2 / more;
                        root(one.posX + Math.sin(a) * 3.6, one.posY, one.posZ + Math.cos(a) * 3.6, 9);
                    }
                }
            }
            playSound(SoundEvents.EVOCATION_FANGS_ATTACK, 2F, .6F);
        }

        private void root(double x, double y, double z, int delay) {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(new BlockPos(x, y + .2, z));
            for (int i = 0; i < 6 && !world.getBlockState(at.down()).getMaterial().blocksMovement(); i++) at.move(EnumFacing.DOWN);
            EntityMercFx.root(this, x, at.getY(), z, 11, delay);
        }

        /** A raised king calls no guards. His own gift: the grove heals and quickens his master and the whole squad around him. */
        private boolean wounded() {
            UUID master = Servants.ownerOf(this);
            for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(14, 5, 14)))
                if (one.isEntityAlive() && (one == this || ally(one, master)) && one.getHealth() < one.getMaxHealth() * .75F) return true;
            return false;
        }

        private boolean ally(EntityLivingBase one, UUID master) {
            return master != null && (master.equals(one.getUniqueID()) || master.equals(Servants.ownerOf(one)));
        }

        private void grove() {
            UUID master = Servants.ownerOf(this);
            for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(14, 5, 14))) {
                if (!one.isEntityAlive() || one != this && !ally(one, master)) continue;
                one.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.REGENERATION, 160, 1));
                one.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SPEED, 160, 0));
                one.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.RESISTANCE, 160, 0));
                EntityMercFx.show(world, EntityMercFx.HEAL, one);
            }
            playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 2F, .6F);
        }

        private int archers() {
            return world.getEntitiesWithinAABB(Archer.class, getEntityBoundingBox().grow(30), e -> e.isEntityAlive()).size();
        }

        private void callArchers(EntityLivingBase target, int count) {
            count = Math.min(count, Math.max(0, 6 - archers()));
            for (int i = 0; i < count; i++) {
                Archer guard = new Archer(world);
                double a = Math.toRadians(rotationYaw) + (i - (count - 1) / 2D) * 1.5;
                double x = posX + Math.cos(a) * 3.2, z = posZ + Math.sin(a) * 3.2;
                guard.setLocationAndAngles(x, posY, z, rotationYaw, 0);
                if (!world.getCollisionBoxes(guard, guard.getEntityBoundingBox()).isEmpty()) guard.setLocationAndAngles(posX, posY, posZ, rotationYaw, 0);
                if (getEntityData().hasKey(GateDungeon.TAG)) guard.getEntityData().setInteger(GateDungeon.TAG, getEntityData().getInteger(GateDungeon.TAG));
                guard.enablePersistence();
                guard.setAttackTarget(target);
                world.spawnEntity(guard);
                EntityMercFx.show(world, EntityMercFx.HEAL, guard);
            }
        }

        @Override public boolean attackEntityFrom(DamageSource source, float amount) {
            if (source != DamageSource.OUT_OF_WORLD && act() == ROAR) return false;
            return super.attackEntityFrom(source, amount);
        }

        @Override public boolean isNonBoss() { return false; }

        @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_HORSE_HURT; }

        @Override protected float getSoundPitch() { return .7F; }

        @Override public void addTrackingPlayer(EntityPlayerMP player) {
            super.addTrackingPlayer(player);
            if (Servants.ownerOf(this) == null && !getEntityData().getBoolean("NecroCraftGateBoss")) bar.addPlayer(player);
        }

        @Override public void removeTrackingPlayer(EntityPlayerMP player) {
            super.removeTrackingPlayer(player);
            bar.removePlayer(player);
        }

        @Override public void writeEntityToNBT(NBTTagCompound tag) {
            super.writeEntityToNBT(tag);
            tag.setBoolean("Roared", roared);
        }

        @Override public void readEntityFromNBT(NBTTagCompound tag) {
            super.readEntityFromNBT(tag);
            roared = tag.getBoolean("Roared");
        }

        @Override protected void dropFewItems(boolean byPlayer, int looting) {
            dropItem(Items.EMERALD, 28 + rand.nextInt(16 + looting));
            dropItem(Items.DIAMOND, 4 + rand.nextInt(5));
            dropItem(Items.GOLDEN_APPLE, 2);
        }
    }
}
