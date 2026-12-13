package studio.osx2.necrocraft;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * The fat king of the tribe sits on the throne until trouble comes near. While the king lives the others are harder to
 * hurt. The king stabs and sweeps with a great fork, eats subjects to heal, throws them, kicks them, beats the enemy
 * with one of them, stamps on them, rolls like a barrel, belches poison and sits down on whoever is close. Even in peace
 * a subject who stands too near the throne is slapped away. When the king falls half of the tribe loses heart and runs,
 * the other half goes wild.
 */
public final class EntityGoblinKing extends EntityGoblin {
    /** How much larger than drawn the king is; the great throne grows with the king. */
    public static final float SIZE = 2F;
    public static final float THRONE_SIZE = SIZE / 1.15F;
    private static final DataParameter<Boolean> SEATED = EntityDataManager.createKey(EntityGoblinKing.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> MINE_HIDDEN = EntityDataManager.createKey(EntityGoblinKing.class, DataSerializers.BOOLEAN);
    /** What is in the fist, for the client: the goblin held up, eaten or thrown is drawn as that very kind of goblin. */
    private static final DataParameter<Integer> FIST = EntityDataManager.createKey(EntityGoblinKing.class, DataSerializers.VARINT);
    /** The ticks of a meal between which a hard enough beating makes the king spit it out. */
    private static final int GRABBED = 14, SWALLOWED = 41;
    private static final int THROWN = 23, LANDS = 20;
    private BlockPos throne;
    // This state belongs to the persistent king entity, not to a client or a global timer.
    private static final int WAITING=1, CLANK=2, WALKING=3;
    private BlockPos mineOrigin;
    private int mineStage, mineTicks;
    private float throneYaw;
    private int nextOrder = 40, nextMeal = 100, nextThrow = 60, nextRoll = 120, nextBelch = 90, nextSlam = 70, calm;
    /** Spare goblins in the cage on the back: one more climbs in now and then, and it is full again once all is quiet. */
    private static final int CAGE = 5;
    private int cage = CAGE;
    /** What is in the fist: nothing, a skinny one out of the cage, or a subject of some kind taken off the ground. */
    private static final int EMPTY = 0, FROM_CAGE = 1, GATHERER = 2, TRAPPER = 3, WARRIOR = 4, DEFENDER = 5, SHAMAN = 6, TRADER = 7;
    private int meal;
    private int nextSweep = 30, nextKick = 80, nextClub = 140, nextStomp = 200, nextSmack = 100;
    /** The one chosen for a kick or a boot heel. */
    private EntityGoblin victim;
    private float beating, rollYaw;
    private final Set<Integer> bowled = new HashSet<>();

    public EntityGoblinKing(World world) {
        super(world);
        setSize(2.4F, 4.2F);
        experienceValue = 60;
        stepHeight = 1;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(FIST, EMPTY);
        dataManager.register(SEATED, false);
        dataManager.register(MINE_HIDDEN,false);
    }

    public boolean hiddenInMine(){return dataManager.get(MINE_HIDDEN);}

    private void hideMineModel(boolean hidden){
        dataManager.set(MINE_HIDDEN,hidden);
        setInvisible(hidden);
    }

    public boolean seated() { return dataManager.get(SEATED); }

    void enthrone(BlockPos at, float yaw) {
        throne = at;
        throneYaw = yaw;
        dataManager.set(SEATED, true);
    }

    void hideInMine(BlockPos origin) {
        mineOrigin=origin.toImmutable();
        mineStage=WAITING;
        mineTicks=0;
        setNoAI(true);
        hideMineModel(true);
    }

    boolean mineIntroActive() { return mineStage!=0&&mineOrigin!=null; }

    private void tickMineIntro() {
        if(mineStage==WAITING) {
            if(ticksExisted%4!=0)return;
            for(EntityPlayer p:world.playerEntities) {
                if(!p.isEntityAlive()||p.isSpectator())continue;
                double x=p.posX-mineOrigin.getX(), z=p.posZ-mineOrigin.getZ();
                if(p.posY<33.5||p.posY>39.0)continue;
                boolean across=x>=-24&&x<=-16&&z>=8&&z<=24;
                boolean close=x>=18&&x<=32&&z>=12&&z<=21;
                if(!across&&!close)continue;
                mineStage=CLANK;mineTicks=0;
                BlockPos mouth=mineOrigin.add(26,36,16);
                world.playSound(null,mouth,NecroSounds.GOBLIN_MINE_CHAIN,SoundCategory.BLOCKS,4.25F,1F);
                ((WorldServer)world).spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                    mouth.getX()+.3,mouth.getY()+2.5,mouth.getZ()+.5,8,.32,.12,.95,.008);
                org.apache.logging.log4j.LogManager.getLogger("NecroCraft").info("Mine king: chain cue at {} for {}",mouth,p.getName());
                break;
            }
            return;
        }
        if(mineStage==CLANK) {
            if(++mineTicks>=33){mineStage=WALKING;mineTicks=0;hideMineModel(false);}
            return;
        }
        if(mineStage==WALKING) {
            rotationYaw=90;rotationYawHead=90;renderYawOffset=90;
            double targetX=mineOrigin.getX()+23.55;
            double targetZ=mineOrigin.getZ()+16.5;
            double step=Math.min(.133,Math.max(0,posX-targetX));
            double side=Math.max(-.055,Math.min(.055,targetZ-posZ));
            move(MoverType.SELF,-step,0,side); // ground motion, observes real obstruction and network interpolation
            // If players obstruct the exit after generation, release normal AI rather than teleport or stay invulnerable.
            if(posX<=targetX+.04||++mineTicks>=145){
                mineStage=0;mineTicks=0;setNoAI(false);hideMineModel(false);
                settle(mineOrigin.add(23,34,16),20);
                org.apache.logging.log4j.LogManager.getLogger("NecroCraft").info("Mine king: combat released at ({}, {}, {})",posX,posY,posZ);
            }
        }
    }

    @Override protected SoundEvent getAmbientSound(){
        return mineIntroActive()?null:super.getAmbientSound();
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(160);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.22);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(7);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.9);
    }

    @Override public float getEyeHeight() { return 3.4F; }

    @Override double reach() { return 4.4; }

    @Override int length(int move) {
        if (move == ATTACK) return 20;
        if (move == SLAM) return 34;
        return super.length(move);
    }

    @Override void habits() {
        tasks.addTask(2, new Throne());
        tasks.addTask(3, new Tricks());
        tasks.addTask(4, new Hold());
    }

    /** Below half health the king goes wild: everything comes round twice as often. */
    private boolean wild() { return getHealth() < getMaxHealth() / 2; }

    private int later(int ticks) { return ticksExisted + (wild() ? ticks / 2 : ticks); }

    @Override void attack() {
        perform(ATTACK);
        rest(wild() ? 24 : 34);
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || getHealth() <= 0) return;
        if(mineIntroActive()){tickMineIntro();return;}
        SpiderCombat.noticeCreative(this);
        calm = getAttackTarget() == null ? calm + 1 : 0;
        if (calm > 400) cage = CAGE;
        else if (cage < CAGE && ticksExisted % 400 == 0) cage++;
        EntityLivingBase target = getAttackTarget();
        // On the throne until the enemy is close, or has struck.
        if (seated() && target != null && (getDistance(target) < 12 || hurtTime > 0)) dataManager.set(SEATED, false);
        // A meal cut short by anything else goes back on the ground.
        if (meal != EMPTY && move() != EAT && move() != HURL && move() != CLUB) spit();
        if (seated() && target == null && !busy() && ticksExisted >= nextSmack) {
            victim = nearest(5);
            if (victim != null) {
                nextSmack = ticksExisted + 160 + rand.nextInt(200);
                perform(SMACK);
            }
        }
        if (ticksExisted % 20 != 0) return;
        for (EntityGoblin kin : kin(24)) kin.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 45, 0, true, false));
    }

    private List<EntityGoblin> kin(double reach) {
        return world.getEntitiesWithinAABB(EntityGoblin.class, getEntityBoundingBox().grow(reach, 8, reach),
                g -> g != this && g.isEntityAlive() && !g.isAIDisabled() && Servants.ownerOf(g) == null);
    }

    /** A small one of the tribe close enough to be snatched up. */
    private EntityGoblin nearest() { return nearest(5); }

    private EntityGoblin nearest(double reach) {
        EntityGoblin best = null;
        for (EntityGoblin kin : kin(reach))
            if (!(kin instanceof EntityGoblinKing) && !kin.held() && !kin.leading() && getDistance(kin) <= reach
                    && (best == null || getDistanceSq(kin) < getDistanceSq(best))) best = kin;
        return best;
    }

    private static int kindOf(EntityGoblin one) {
        return one instanceof EntityGoblinTrapper ? TRAPPER : one instanceof EntityGoblinWarrior ? WARRIOR
                : one instanceof EntityGoblinDefender ? DEFENDER : one instanceof EntityGoblinShaman ? SHAMAN
                : one instanceof EntityGoblinTrader ? TRADER : GATHERER;
    }

    private void setMeal(int kind) {
        meal = kind;
        dataManager.set(FIST, kind);
    }

    /** The model of the goblin in the fist, or null when the fist is empty. */
    public String fistModel() {
        switch (dataManager.get(FIST)) {
            case EMPTY: return null;
            case TRAPPER: return "goblin_trapper";
            case WARRIOR: return "goblin_warrior";
            case DEFENDER: return "goblin_defender";
            case SHAMAN: return "goblin_shaman";
            case TRADER: return "goblin_trader";
            default: return "goblin_gatherer";
        }
    }

    private EntityGoblin make(int kind) {
        switch (kind) {
            case TRAPPER: return new EntityGoblinTrapper(world);
            case WARRIOR: return new EntityGoblinWarrior(world);
            case DEFENDER: return new EntityGoblinDefender(world);
            case SHAMAN: return new EntityGoblinShaman(world);
            case TRADER: return new EntityGoblinTrader(world);
            default: return new EntityGoblinGatherer(world);
        }
    }

    private void spark(EntityLivingBase over, EnumParticleTypes what) {
        ((WorldServer) world).spawnParticle(what, over.posX, over.posY + over.height + .3, over.posZ, 4, .25, .15, .25, 0D);
    }

    private void puff(EnumParticleTypes what, double ahead, double up, int count, double spread) {
        double yaw = Math.toRadians(renderYawOffset);
        ((WorldServer) world).spawnParticle(what, posX - Math.sin(yaw) * ahead, posY + up, posZ + Math.cos(yaw) * ahead, count, spread, spread * .4, spread, .02D);
    }

    private void tell(String key) {
        for (EntityPlayer player : world.getEntitiesWithinAABB(EntityPlayer.class, getEntityBoundingBox().grow(24)))
            player.sendStatusMessage(new TextComponentTranslation(key), true);
    }

    private List<EntityLivingBase> enemies(double reach) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(reach, 1, reach),
                e -> !(e instanceof EntityGoblin && Servants.ownerOf(e) == null) && e.isEntityAlive()
                        && !(e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()));
    }

    /** Takes a subject off the ground, or failing that one out of the cage. False when there is neither. */
    private boolean take() {
        EntityGoblin near = nearest();
        if (near != null) {
            setMeal(kindOf(near));
            // whatever a gatherer had pocketed falls out as it is snatched up
            if (near instanceof EntityGoblinGatherer) ((EntityGoblinGatherer) near).spill();
            near.setDead();
        } else if (cage > 0) {
            cage--;
            setMeal(FROM_CAGE);
        } else return false;
        return true;
    }

    /** The one in the fist, back in the world at a spot ahead of the king. */
    private EntityGoblin letGo(double ahead, double up) {
        EntityGoblin out = make(meal);
        setMeal(EMPTY);
        double yaw = Math.toRadians(renderYawOffset);
        out.setLocationAndAngles(posX - Math.sin(yaw) * ahead, posY + up, posZ + Math.cos(yaw) * ahead, renderYawOffset, 0);
        out.enablePersistence();
        if (camp() != null) out.settle(camp());
        world.spawnEntity(out);
        return out;
    }

    /** Lands in front of the king again, frightened out of its wits. */
    private void spit() { letGo(2.4, .4).frighten(160); }
    @Override void during(int move, int tick) {
        EntityLivingBase target = getAttackTarget();
        if (move == ATTACK && tick == 10) strike(target, 4.6, 1F);
        else if (move == SWEEP) sweeping(tick, target);
        else if (move == KICK) kicking(tick, target);
        else if (move == CLUB) clubbing(tick, target);
        else if (move == STOMP) stomping(tick);
        else if (move == SMACK) {
            if (tick == 11) bully(victim, 1.1F, 4);
        }
        else if (move == EAT) eating(tick);
        else if (move == HURL) {
            if (tick < THROWN && target != null) faceEntity(target, 30, 30);
            if (tick == GRABBED - 3 && !take()) perform(NONE);
            else if (tick == THROWN) hurl(target);
        } else if (move == CURL) {
            if (target != null) faceEntity(target, 30, 30);
            rollYaw = rotationYaw;
            if (tick >= length(CURL) - 1) {
                bowled.clear();
                perform(ROLL);
            }
        } else if (move == ROLL) rolling(tick);
        else if (move == BELCH) belching(tick);
        else if (move == SLAM) {
            if (tick == LANDS) land();
        } else if (move == DIZZY) {
            if (tick % 10 == 0) puff(EnumParticleTypes.CRIT_MAGIC, 0, 3, 8, .6);
        } else if (move == ORDER && tick == 9) {
            playSound(NecroSounds.GOBLIN_KING, 2F, .8F);
            for (EntityGoblin kin : kin(24)) {
                kin.addPotionEffect(new PotionEffect(MobEffects.SPEED, 120, 0));
                kin.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 120, 0));
                if (kin.getAttackTarget() == null && !(kin instanceof EntityGoblinTrader)) kin.setAttackTarget(target);
                kin.nextTrick = Math.min(kin.nextTrick, kin.ticksExisted + 10 + rand.nextInt(30));
                spark(kin, EnumParticleTypes.VILLAGER_ANGRY);
            }
        }
    }

    private void eating(int tick) {
        if (tick == GRABBED) {
            if (!take()) {
                perform(NONE);
                return;
            }
            beating = 0;
            playSound(NecroSounds.GOBLIN_HURT, 1.4F, 1.5F);
            tell("necrocraft.goblin.king_eats");
        } else if (tick > 30 && tick < SWALLOWED && tick % 4 == 0) {
            playSound(SoundEvents.ENTITY_GENERIC_EAT, 1.4F, .6F);
        } else if (tick == SWALLOWED) {
            // A subject off the ground fills the belly more than a skinny one out of the cage.
            heal(meal == FROM_CAGE ? 24 : 36);
            setMeal(EMPTY);
            playSound(SoundEvents.ENTITY_PLAYER_BURP, 1.6F, .5F);
            puff(EnumParticleTypes.HEART, 0, 3, 8, .7);
        }
    }

    private void hurl(EntityLivingBase target) {
        if (meal == EMPTY) return;
        EntityGoblin ball = letGo(2, 3.2);
        playSound(SoundEvents.ENTITY_SNOWBALL_THROW, 1.6F, .4F);
        if (target == null) return;
        ball.setAttackTarget(target);
        ball.perform(FLY);
        ball.fling(target, 2.2, true);
    }
    /** A blow of the king to one of the tribe: it hurts, throws it aside and frightens it. */
    private void bully(EntityGoblin one, float push, float damage) {
        if (one == null || !one.isEntityAlive() || getDistance(one) > 7) return;
        // not a goblin's damage, which the tribe shrugs off
        one.attackEntityFrom(DamageSource.GENERIC, damage);
        one.knockBack(this, push, posX - one.posX, posZ - one.posZ);
        one.motionY = .55;
        one.velocityChanged = true;
        one.frighten(100);
        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.8F, .5F);
        spark(one, EnumParticleTypes.CRIT);
    }

    /** Hurts and throws back whoever is within reach and not behind the king; wide is how far round the blow goes. */
    private void blow(double reach, double wide, float damage, float push) {
        double yaw = Math.toRadians(renderYawOffset);
        for (EntityLivingBase one : enemies(reach)) {
            double dx = one.posX - posX, dz = one.posZ - posZ, away = Math.sqrt(dx * dx + dz * dz);
            if (away > reach + one.width / 2 || away > .1 && (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / away < wide) continue;
            if (!one.attackEntityFrom(DamageSource.causeMobDamage(this), damage)) continue;
            one.knockBack(this, push, posX - one.posX, posZ - one.posZ);
            one.motionY = .4;
            one.velocityChanged = true;
        }
    }

    private void sweeping(int tick, EntityLivingBase target) {
        if (tick < 12 && target != null) faceEntity(target, 30, 30);
        if (tick != 15) return;
        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 2F, .4F);
        for (int i = -3; i <= 3; i++) {
            double yaw = Math.toRadians(renderYawOffset + i * 28);
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SWEEP_ATTACK, posX - Math.sin(yaw) * 3.4, posY + 1.6, posZ + Math.cos(yaw) * 3.4, 1, 0, 0, 0, 0D);
        }
        blow(5, -.25, 8, 1F);
    }

    private void kicking(int tick, EntityLivingBase target) {
        if (target != null && tick < 11) faceEntity(target, 30, 30);
        if (tick == 1) {
            victim = nearest(5);
            if (victim != null) victim.getNavigator().clearPath();
        } else if (tick == 8 && victim != null && victim.isEntityAlive()) {
            // dragged to the boot
            double yaw = Math.toRadians(renderYawOffset);
            victim.setPositionAndUpdate(posX - Math.sin(yaw) * 2, posY, posZ + Math.cos(yaw) * 2);
        } else if (tick == 13) {
            if (victim == null || !victim.isEntityAlive()) {
                blow(4, .5, 9, 1.4F);
                return;
            }
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 2F, .5F);
            playSound(NecroSounds.GOBLIN_HURT, 1.6F, 1.4F);
            victim.attackEntityFrom(DamageSource.GENERIC, 6);
            if (target != null && victim.isEntityAlive()) {
                victim.setAttackTarget(target);
                victim.perform(FLY);
                victim.fling(target, 1.2, false);
                target.attackEntityFrom(DamageSource.causeMobDamage(this), 5);
            }
        }
    }

    private void clubbing(int tick, EntityLivingBase target) {
        if (target != null && tick < 44) faceEntity(target, 20, 20);
        if (tick == 10) {
            if (!take()) perform(NONE);
            else {
                playSound(NecroSounds.GOBLIN_HURT, 1.6F, 1.5F);
                tell("necrocraft.goblin.king_club");
            }
        } else if (meal != EMPTY && (tick == 21 || tick == 31 || tick == 41)) {
            playSound(SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, 1.2F, .8F);
            playSound(NecroSounds.GOBLIN_HURT, 1.2F, 1.2F + tick * .01F);
            puff(EnumParticleTypes.CRIT, 3, .8, 20, .8);
            blow(5, .35, tick == 41 ? 8 : 5, tick == 41 ? 1.2F : .5F);
        } else if (tick == 48 && meal != EMPTY) {
            // thrown away like an old rag
            EntityGoblin used = letGo(2.5, 2);
            used.attackEntityFrom(DamageSource.GENERIC, 8);
            used.motionX = (rand.nextDouble() - .5) * 1.2;
            used.motionZ = (rand.nextDouble() - .5) * 1.2;
            used.motionY = .5;
            used.velocityChanged = true;
            used.frighten(120);
        }
    }

    private void stomping(int tick) {
        if (tick == 1) {
            victim = nearest(4);
            if (victim != null) victim.getNavigator().clearPath();
        } else if (tick == 17 && victim != null && victim.isEntityAlive()) {
            double yaw = Math.toRadians(renderYawOffset);
            victim.setPositionAndUpdate(posX - Math.sin(yaw) * 1.4 + Math.cos(yaw) * .6, posY, posZ + Math.cos(yaw) * 1.4 + Math.sin(yaw) * .6);
        } else if (tick == 20) {
            playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1F, .8F);
            ((WorldServer) world).spawnParticle(EnumParticleTypes.CLOUD, posX, posY + .2, posZ, 50, 1.8, .1, 1.8, .1D);
            if (victim != null && victim.isEntityAlive()) {
                victim.attackEntityFrom(DamageSource.GENERIC, 14);
                // the rest see it and fight as if for their lives
                for (EntityGoblin kin : kin(16)) {
                    if (kin == victim) continue;
                    kin.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 160, 0));
                    kin.addPotionEffect(new PotionEffect(MobEffects.SPEED, 160, 0));
                    spark(kin, EnumParticleTypes.WATER_SPLASH);
                }
                tell("necrocraft.goblin.king_stomps");
            }
            blow(4.5, -1, 7, .9F);
        }
    }

    /** Whether there is ground within three blocks under the spot the roll is about to reach. */
    private boolean footing(double x, double z) {
        BlockPos at = new BlockPos(x, posY, z);
        for (int down = 0; down <= 3; down++) if (world.getBlockState(at.down(down)).getMaterial().blocksMovement()) return true;
        return false;
    }

    private void rolling(int tick) {
        double yaw = Math.toRadians(rollYaw);
        // the king pulls up short of a drop
        if (onGround && !footing(posX - Math.sin(yaw) * 1.6, posZ + Math.cos(yaw) * 1.6)) {
            motionX = motionZ = 0;
            perform(NONE);
            return;
        }
        rotationYaw = renderYawOffset = rotationYawHead = rollYaw;
        motionX = -Math.sin(yaw) * .5;
        motionZ = Math.cos(yaw) * .5;
        velocityChanged = true;
        if (tick % 5 == 0) {
            playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 1.4F, .6F);
            puff(EnumParticleTypes.CLOUD, -.8, .1, 6, .5);
        }
        for (EntityLivingBase one : enemies(.5)) {
            if (!bowled.add(one.getEntityId()) || !one.attackEntityFrom(DamageSource.causeMobDamage(this), 8)) continue;
            one.knockBack(this, 1.1F, posX - one.posX, posZ - one.posZ);
            one.motionY = .45;
            one.velocityChanged = true;
        }
        if (tick > 3 && collidedHorizontally) {
            motionX = motionZ = 0;
            perform(DIZZY);
            playSound(SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, 2F, .5F);
            tell("necrocraft.goblin.king_dizzy");
        } else if (tick >= length(ROLL) - 1) {
            motionX = motionZ = 0;
        }
    }

    private void belching(int tick) {
        if (tick == 1) playSound(SoundEvents.ENTITY_HORSE_BREATHE, 2F, .5F);
        if (tick < 18) {
            if (getAttackTarget() != null) faceEntity(getAttackTarget(), 20, 20);
            return;
        }
        if (tick > 28) return;
        if (tick == 18) playSound(SoundEvents.ENTITY_PLAYER_BURP, 2.4F, .4F);
        double reach = 1.5 + (tick - 18) * .55;
        puff(EnumParticleTypes.SLIME, reach, 1.4, 14, reach * .25);
        puff(EnumParticleTypes.SMOKE_LARGE, reach, 1.2, 2, reach * .2);
        double yaw = Math.toRadians(renderYawOffset);
        for (EntityLivingBase one : enemies(7)) {
            double dx = one.posX - posX, dz = one.posZ - posZ, away = Math.sqrt(dx * dx + dz * dz);
            // within the cone ahead, and not poisoned by this belch already
            if (away > reach + .5 || away < .1 || (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / away < .7 || one.isPotionActive(MobEffects.NAUSEA)) continue;
            one.attackEntityFrom(DamageSource.causeMobDamage(this), 3);
            one.addPotionEffect(new PotionEffect(MobEffects.POISON, 90, 0));
            one.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 120, 0));
        }
    }

    /** The backside comes down: whoever stands on the ground is hurt and thrown, whoever jumps in time is not. */
    private void land() {
        playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2F, .6F);
        ((WorldServer) world).spawnParticle(EnumParticleTypes.CLOUD, posX, posY + .2, posZ, 90, 2.6, .1, 2.6, .08D);
        for (EntityLivingBase one : enemies(4.5)) {
            if (!one.onGround || getDistance(one) > 6 || !one.attackEntityFrom(DamageSource.causeMobDamage(this), 9)) continue;
            one.motionY = .6;
            one.velocityChanged = true;
            one.knockBack(this, .8F, posX - one.posX, posZ - one.posZ);
        }
    }

    @Override boolean planted(int move) {
        return move == EAT || move == HURL || move == CURL || move == BELCH || move == DIZZY || move == ROLL
                || move == SWEEP || move == KICK || move == CLUB || move == STOMP || super.planted(move);
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if(mineIntroActive()&&source!=DamageSource.OUT_OF_WORLD)return false;
        // Sitting dazed against a wall, the king takes half as much again.
        if (move() == DIZZY) amount *= 1.5F;
        float before = getHealth();
        boolean hit = super.attackEntityFrom(source, amount);
        if (hit && !world.isRemote && move() == EAT && since() >= GRABBED && since() < SWALLOWED) {
            beating += before - getHealth();
            if (beating >= 10) {
                spit();
                perform(DIZZY);
                tell("necrocraft.goblin.king_spits");
            }
        }
        return hit;
    }

    @Override public void onDeath(DamageSource source) {
        if (!world.isRemote && meal != EMPTY) spit();
        super.onDeath(source);
        if (world.isRemote) return;
        int i = 0;
        for (EntityGoblin kin : kin(32)) {
            if (kin instanceof EntityGoblinTrader || i++ % 2 == 0) {
                kin.frighten(240);
                kin.setAttackTarget(null);
                spark(kin, EnumParticleTypes.WATER_SPLASH);
            } else {
                kin.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 600, 1));
                kin.addPotionEffect(new PotionEffect(MobEffects.SPEED, 600, 1));
                spark(kin, EnumParticleTypes.VILLAGER_ANGRY);
            }
        }
        for (EntityPlayer player : world.getEntitiesWithinAABB(EntityPlayer.class, getEntityBoundingBox().grow(40)))
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.goblin.king_fallen"), true);
    }

    @Override protected void dropFewItems(boolean player, int looting) {
        dropItem(Items.EMERALD, 4 + rand.nextInt(5 + looting));
        dropItem(Items.GOLD_INGOT, 3 + rand.nextInt(4));
        if (player) dropItem(Items.GOLDEN_APPLE, 1);
    }

    @Override protected float getSoundPitch() { return .65F + rand.nextFloat() * .1F; }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if(mineIntroActive()){
            tag.setLong("MineIntroOrigin",mineOrigin.toLong());
            tag.setInteger("MineIntroStage",mineStage);
            tag.setInteger("MineIntroTicks",mineTicks);
        }
        if (throne != null) {
            tag.setLong("Throne", throne.toLong());
            tag.setFloat("ThroneYaw", throneYaw);
        }
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if(tag.hasKey("MineIntroOrigin")&&tag.getInteger("MineIntroStage")>=WAITING&&tag.getInteger("MineIntroStage")<=WALKING){
            mineOrigin=BlockPos.fromLong(tag.getLong("MineIntroOrigin"));
            mineStage=tag.getInteger("MineIntroStage");
            mineTicks=Math.max(0,tag.getInteger("MineIntroTicks"));
            setNoAI(true);
            hideMineModel(mineStage!=WALKING);
        }
        if (tag.hasKey("Throne")) enthrone(BlockPos.fromLong(tag.getLong("Throne")), tag.getFloat("ThroneYaw"));
    }

    /** Sits on the throne, and goes back to it once all has been quiet for ten seconds. */
    private class Throne extends EntityAIBase {
        Throne() { setMutexBits(3); }

        @Override public boolean shouldExecute() { return throne != null && (seated() || calm > 200); }

        @Override public void updateTask() {
            // a little before the middle of the seat: so broad a back would otherwise be in the wall behind it
            double face = Math.toRadians(throneYaw);
            double x = throne.getX() + .5 - Math.sin(face) * .6, z = throne.getZ() + .5 + Math.cos(face) * .6;
            if ((posX - x) * (posX - x) + (posZ - z) * (posZ - z) > .5) {
                dataManager.set(SEATED, false);
                if (getNavigator().noPath()) getNavigator().tryMoveToXYZ(x, throne.getY(), z, 1);
                if (getDistanceSq(x, posY, z) > 3) return;
            }
            getNavigator().clearPath();
            setPosition(x, posY, z);
            rotationYaw = renderYawOffset = throneYaw;
            if (!seated()) rotationYawHead = throneYaw;
            dataManager.set(SEATED, true);
        }
    }

    /** A king does not run to the front: stands behind the shields until the enemy comes close or has struck. */
    private class Hold extends EntityAIBase {
        Hold() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            EntityLivingBase target = getAttackTarget();
            return target != null && !seated() && getDistance(target) > 7 && getRevengeTarget() == null;
        }

        @Override public void updateTask() {
            getNavigator().clearPath();
            EntityLivingBase target = getAttackTarget();
            if (target != null) faceEntity(target, 20, 20);
        }
    }

    /** Picks the next of the king's tricks by how far the enemy is and how badly the king is hurt. */
    private class Tricks extends EntityAIBase {
        private int next;

        Tricks() { setMutexBits(3); }

        private int pick() {
            EntityLivingBase target = getAttackTarget();
            if (target == null || !target.isEntityAlive() || seated() || busy() || !onGround) return NONE;
            double distance = getDistance(target);
            boolean seen = getEntitySenses().canSee(target);
            boolean food = cage > 0 || nearest() != null;
            // the last two are kept for eating
            if (food && ticksExisted >= nextMeal && getHealth() < getMaxHealth() * .9F) return EAT;
            if (nearest(4) != null && distance < 7 && ticksExisted >= nextStomp) return STOMP;
            if (nearest(5) != null && distance < 6 && ticksExisted >= nextClub) return CLUB;
            if (seen && nearest(5) != null && distance > 3 && distance < 14 && ticksExisted >= nextKick) return KICK;
            if (distance < 5 && ticksExisted >= nextSweep) return SWEEP;
            if (distance < 5 && ticksExisted >= nextSlam) return SLAM;
            if (seen && distance < 7 && ticksExisted >= nextBelch) return BELCH;
            if (seen && distance > 5 && distance < 14 && ticksExisted >= nextRoll && Math.abs(target.posY - posY) < 2) return CURL;
            if (seen && (cage > 2 || nearest() != null) && distance > 4 && distance < 16 && ticksExisted >= nextThrow) return HURL;
            if (ticksExisted >= nextOrder) return ORDER;
            return NONE;
        }

        @Override public boolean shouldExecute() {
            if (planted(move()) && busy()) return true;
            // a breath between one trick and the next
            if (ticksExisted < next) return false;
            return pick() != NONE;
        }

        @Override public boolean shouldContinueExecuting() { return planted(move()) && busy(); }

        @Override public void startExecuting() {
            if (busy()) return;
            int move = pick();
            if (move == NONE) return;
            if (move == EAT) nextMeal = later(360);
            else if (move == SLAM) nextSlam = later(220);
            else if (move == BELCH) nextBelch = later(240);
            else if (move == CURL) nextRoll = later(320);
            else if (move == HURL) nextThrow = later(180);
            else if (move == SWEEP) nextSweep = later(140);
            else if (move == KICK) nextKick = later(200);
            else if (move == CLUB) nextClub = later(340);
            else if (move == STOMP) nextStomp = later(380);
            else nextOrder = later(300);
            next = later(length(move) + 30);
            getNavigator().clearPath();
            if (getAttackTarget() != null) faceEntity(getAttackTarget(), 180, 40);
            perform(move);
        }
    }
}
