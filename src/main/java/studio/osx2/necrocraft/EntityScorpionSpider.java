package studio.osx2.necrocraft;

import java.util.Comparator;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

public final class EntityScorpionSpider extends EntityMob {
    public static final int WIND=1, STING=2, RECOVER=3, SWEEP_WIND=4, SWEEP=5, WRAP=6, HOLD=7, THROW=8, OPEN=9;
    public static final int[] TICKS={1,11,6,12,8,11,9,24,14,24};
    public static final int VENOM_AMPLIFIER=3;
    private static final int NAUSEA_TICKS=80, THROW_RELEASE=7;
    private static final float MAX_TAIL_YAW=65F;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityScorpionSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Float> TAIL_YAW=EntityDataManager.createKey(EntityScorpionSpider.class,DataSerializers.FLOAT);
    private static final DataParameter<Boolean> RIGHT=EntityDataManager.createKey(EntityScorpionSpider.class,DataSerializers.BOOLEAN);
    private int phase,elapsed,cooldown=13;
    private float lockedYaw;
    private float oldVisualTail,visualTail;
    private EntityLivingBase aim;
    private EntityPlayerMP victim;
    private EntityLivingBase monsterGrip;
    private int lastAttack=SWEEP_WIND;
    static final double STING_REACH=2.07, STING_RADIUS=1.07;

    public EntityScorpionSpider(World world) {super(world);setSize(2.42F,1.52F);experienceValue=10;}
    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(POSE,0);
        dataManager.register(TAIL_YAW,0F);
        dataManager.register(RIGHT,true);
    }
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(42);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(SpiderMovement.BASE_SPEED);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(18);
    }
    public int pose() {return dataManager.get(POSE);}
    public float visualTailYaw(float frame) {return oldVisualTail+(visualTail-oldVisualTail)*frame;}
    public boolean rightSide() {return dataManager.get(RIGHT);}
    private boolean attackTarget(EntityLivingBase p) {
        return SpiderCombat.targetable(this,p) || p==aim && DungeonRetaliation.legal(this,p);
    }
    static boolean fighter(EntityLivingBase p) {return SpiderCombat.targetable(p);}
    static Vec3d course(float yaw) {double r=Math.toRadians(yaw);return new Vec3d(-Math.sin(r),0,Math.cos(r));}
    static boolean inArc(Vec3d forward,double dx,double dz,double radius) {
        double d=Math.hypot(dx,dz);return d<=radius && (d<.01 || forward.x*dx+forward.z*dz>=.44*d);
    }
    static boolean inSting(double dx,double dz) {return Math.hypot(dx,dz)<=STING_RADIUS;}
    private void state(int next) {
        phase=next;elapsed=0;dataManager.set(POSE,next<<8);getNavigator().clearPath();
        if(next==0) {aim=null;dataManager.set(TAIL_YAW,0F);}
    }
    private void start(EntityLivingBase target,int attack) {
        lastAttack=attack;
        float aim=yawTo(target);
        this.aim=target;
        lockedYaw=renderYawOffset;
        dataManager.set(TAIL_YAW,0F);
        dataManager.set(RIGHT,MathHelper.wrapDegrees(aim-lockedYaw)<0);
        state(attack);face();playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,1F,attack==WIND?.69F:1.28F);
    }
    private float yawTo(EntityLivingBase target) {
        return SpiderAim.yaw(posX,posZ,target.getPositionVector());
    }
    private void face() {rotationYaw=renderYawOffset=rotationYawHead=lockedYaw;}
    private Vec3d center() {return getPositionVector().add(course(lockedYaw+dataManager.get(TAIL_YAW)).scale(STING_REACH));}
    private boolean exposed(EntityLivingBase p) {
        return world.rayTraceBlocks(getPositionVector().addVector(0,1.05,0),p.getPositionVector().addVector(0,.61,0),false,true,false)==null;
    }
    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote) {
            oldVisualTail=visualTail;
            visualTail+=(dataManager.get(TAIL_YAW)-visualTail)*.64F;
            return;
        }
        if(!isEntityAlive()) return;
        if(phase==0) {
            if(cooldown>0) cooldown--;
            if(ticksExisted%4!=0) return;
            EntityLivingBase p=world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(16,3,16),candidate->SpiderCombat.targetable(this,candidate))
                    .stream().min(Comparator.comparingDouble(target->SpiderCombat.priority(this,target))).orElse(null);
            p=DungeonRetaliation.prefer(this,p,t->getDistanceSq(t)<=16*16 && Math.abs(t.posY-posY)<=3);
            if(p==null) {if (Servants.ownerOf(this)==null) getNavigator().clearPath();return;}
            double range=Math.hypot(p.posX-posX,p.posZ-posZ);
            int attack=nextAttack(lastAttack,range);
            if(attack!=0 && Math.abs(p.posY-posY)<1.22 && onGround && exposed(p)) {
                getNavigator().clearPath();
                if(cooldown==0 && SpiderCombat.begin(this,attack==WIND?TICKS[WIND]+TICKS[STING]+TICKS[WRAP]:TICKS[SWEEP_WIND]+TICKS[SWEEP])) {
                    start(p,attack);
                }
            } else getNavigator().tryMoveToEntityLiving(p,SpiderMovement.WALK);
            return;
        }
        steerAttack();
        face();getNavigator().clearPath();motionX*=.34;motionZ*=.34;
        dataManager.set(POSE,(phase<<8)|++elapsed);
        switch(phase) {
            case WIND:
                if(elapsed>=TICKS[WIND]) state(STING);
                break;
            case STING:
                if(elapsed==3) {
                    EntityLivingBase hit=sting();
                    if(hit!=null) {
                        SpiderAttackVisual.burst(world,SpiderAttackVisual.Shape.PARASITE_PULSE,
                                hit.getPositionVector().addVector(0,.75,0),8);
                        if (hit instanceof EntityPlayerMP) victim=(EntityPlayerMP)hit;
                        else monsterGrip=hit;
                        hit.motionX*=.6;
                        hit.motionZ*=.6;
                        float lateral=dataManager.get(TAIL_YAW);
                        dataManager.set(RIGHT,Math.abs(lateral)<5?rand.nextBoolean():lateral<0);
                        state(WRAP);
                        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.05F,.66F);
                        break;
                    }
                }
                if(elapsed>=TICKS[STING]) state(RECOVER);
                break;
            case RECOVER: if(elapsed>=TICKS[RECOVER]) {cooldown=7;state(0);}break;
            case SWEEP_WIND:
                if(elapsed>=TICKS[SWEEP_WIND]) state(SWEEP);
                break;
            case SWEEP:
                if(elapsed==4) sweep();
                if(elapsed>=TICKS[SWEEP]) {cooldown=9;state(0);}break;
            case WRAP:
                if (monsterGrip!=null) {
                    if (!heldMonster()) {release();state(OPEN);}
                    else if (elapsed>=TICKS[WRAP]) state(HOLD);
                    break;
                }
                if(!canCatch(victim)) {release();state(OPEN);break;}
                if(elapsed>=TICKS[WRAP]) {
                    Vec3d forward=course(lockedYaw), side=side();
                    Vec3d feet=getPositionVector().add(forward.scale(1.90)).add(side.scale(.36)).addVector(0,1.02,0);
                    if(QueenGrapple.catchScorpion(this,victim,feet)) {SpiderCombat.hold(this,QueenGrapple.durationTicks()+TICKS[THROW]);state(HOLD);}
                    else {release();state(OPEN);}
                }
                break;
            case HOLD:
                if (monsterGrip!=null) {
                    if (!heldMonster()) {release();state(OPEN);}
                    else if (elapsed>=12) state(THROW);
                    break;
                }
                if(!keepGrip()) {release();state(OPEN);break;}
                if(QueenGrapple.escaped(victim)) {
                    victim.sendStatusMessage(new TextComponentTranslation("necrocraft.scorpion.escape"),true);
                    release();state(OPEN);
                    playSound(SoundEvents.ENTITY_SPIDER_HURT,1.15F,1.18F);
                } else if(elapsed>=QueenGrapple.durationTicks()) {
                    state(THROW);
                }
                break;
            case THROW:
                if (monsterGrip!=null) {
                    if (elapsed==THROW_RELEASE && heldMonster()) {
                        monsterGrip.attackEntityFrom(DamageSource.causeMobDamage(this),5F);
                        Vec3d direction=side().scale(1.38).add(course(lockedYaw).scale(.32));
                        monsterGrip.addVelocity(direction.x,.53,direction.z);
                    }
                    if (elapsed>=TICKS[THROW]) {release();cooldown=22;state(0);}
                    break;
                }
                if(elapsed<=THROW_RELEASE && !keepGrip()) {release();state(OPEN);break;}
                if(elapsed==THROW_RELEASE) crushAndThrow();
                if(elapsed>=TICKS[THROW]) {cooldown=22;state(0);}
                break;
            case OPEN:
                if(elapsed>=TICKS[OPEN]) {cooldown=19;state(0);}
                break;
            default: state(0);
        }
    }

    static int nextAttack(int last,double range) {
        if(range>3.1) return 0;
        if(range>2.42) return last==WIND?0:WIND;
        return last==WIND?SWEEP_WIND:WIND;
    }

    private void steerAttack() {
        float current=dataManager.get(TAIL_YAW);
        if(phase==WRAP && victim!=null) {
            lockedYaw=SpiderAim.turn(lockedYaw,yawTo(victim),13);
            dataManager.set(TAIL_YAW,SpiderAim.turn(current,0,11));
            return;
        }
        if(aim==null || aim.world!=world || !attackTarget(aim)) return;
        if(phase==WIND || phase==STING && elapsed<3) {
            float desired=yawTo(aim);
            float angle=MathHelper.wrapDegrees(desired-lockedYaw);
            float lateral=MathHelper.clamp(angle,-MAX_TAIL_YAW,MAX_TAIL_YAW);
            lockedYaw=SpiderAim.turn(lockedYaw,desired-lateral,phase==WIND?23:36);
            float exact=MathHelper.clamp(MathHelper.wrapDegrees(desired-lockedYaw),-MAX_TAIL_YAW,MAX_TAIL_YAW);
            dataManager.set(TAIL_YAW,SpiderAim.turn(current,exact,phase==WIND?18:32));
        } else if(phase==SWEEP_WIND || phase==SWEEP && elapsed<4) lockedYaw=SpiderAim.turn(lockedYaw,yawTo(aim),35);
    }

    private EntityLivingBase sting() {
        Vec3d c=center();
        playSound(SoundEvents.BLOCK_STONE_HIT,1.1F,.72F);
        EntityLivingBase target=aim;
        if(target==null || target.world!=world || !attackTarget(target) || Math.abs(target.posY-posY)>1.22
                || !exposed(target) || !(inSting(target.posX-c.x,target.posZ-c.z) || getDistanceSq(target)<1.35)
                || !target.attackEntityFrom(DamageSource.causeMobDamage(this),6F)) return null;
        target.addPotionEffect(new PotionEffect(MobEffects.NAUSEA,NAUSEA_TICKS,VENOM_AMPLIFIER));
        if (target instanceof EntityPlayerMP) return canCatch((EntityPlayerMP)target)?target:null;
        return Servants.ownerOf(this)!=null && target.isNonBoss() && !(target instanceof EntitySpiderQueen)?target:null;
    }

    private void sweep() {
        Vec3d forward=course(lockedYaw);
        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.1F,.92F);
        for(EntityLivingBase p:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(3.8,1,3.8),p->attackTarget(p))) {
            if(Math.abs(p.posY-posY)<=1.22 && exposed(p) && inArc(forward,p.posX-posX,p.posZ-posZ,2.50)
                    && p.attackEntityFrom(DamageSource.causeMobDamage(this),4F)) p.knockBack(this,.64F,posX-p.posX,posZ-p.posZ);
        }
    }

    private boolean canCatch(EntityPlayerMP p) {
        return QueenGrapple.grabbable(this,p) && p.getDistanceSq(this)<=3.9*3.9
                && Math.abs(p.posY-posY)<1.45 && exposed(p);
    }

    private boolean heldMonster() {
        if (!SpiderCombat.targetable(this,monsterGrip) || getDistanceSq(monsterGrip)>16 || !exposed(monsterGrip)) return false;
        Vec3d lead=getPositionVector().add(course(lockedYaw).scale(1.8)).addVector(0,1.0,0);
        Vec3d delta=lead.subtract(monsterGrip.getPositionVector());
        monsterGrip.motionX=delta.x*.35;
        monsterGrip.motionY=delta.y*.35;
        monsterGrip.motionZ=delta.z*.35;
        monsterGrip.velocityChanged=true;
        return true;
    }

    private boolean keepGrip() {
        return QueenGrapple.valid(this,victim) && victim.getDistanceSq(this)<=5*5
                && QueenGrapple.pin(this,victim,phase==HOLD ? elapsed : QueenPose.GRAB_LIFT_TICKS);
    }

    private Vec3d side() {
        Vec3d forward=course(lockedYaw);
        return new Vec3d(forward.z,0,-forward.x).scale(rightSide()?1:-1);
    }

    private void crushAndThrow() {
        EntityPlayerMP player=victim;
        release();
        QueenGrapple.hurt(player,new EntityDamageSource("necrocraft.scorpion_crush",this),5);
        if(!player.isEntityAlive()) return;
        Vec3d direction=side().scale(1.38).add(course(lockedYaw).scale(.32));
        player.motionX=direction.x;
        player.motionY=.53;
        player.motionZ=direction.z;
        player.fallDistance=0;
        player.connection.sendPacket(new SPacketEntityVelocity(player));
        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.45F,.74F);
    }

    private void release() {
        if(victim!=null) SpiderCombat.release(this);
        QueenGrapple.release(this,victim);
        victim=null;
        monsterGrip=null;
    }

    @Override public void setDead() {
        if(!world.isRemote) release();
        super.setDead();
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        SpiderMovement.migrateBaseSpeed(this,.25);
    }

    @Override public void onDeath(DamageSource source) {
        if(!world.isRemote) release();
        super.onDeath(source);
    }
}
