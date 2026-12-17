package studio.osx2.necrocraft;

import java.util.ArrayList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class EntityHookSpider extends EntitySpider {
    public static final int IDLE=0, WALK=1, AIM=2, FIRE=3, PULL=4, RECOVER=5, BITE=6, HURT=7, DEATH=8;
    public static final int[] DURATION={40,24,9,14,HookSpiderShot.ESCAPE_TICKS,10,19,9,20};
    static final int BITE_HIT=10;
    private static final DataParameter<Integer> PHASE=EntityDataManager.createKey(EntityHookSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> START=EntityDataManager.createKey(EntityHookSpider.class,DataSerializers.VARINT);
    private EntityLivingBase target;
    private Vec3d lastVisibleAim;
    private HookSpiderShot shot;
    private float attackYaw;
    private int rest=10, hookRest, flinchRest;

    public EntityHookSpider(World world) {
        super(world);
        setSize(2.40F,1.20F);
        experienceValue=10;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(PHASE,IDLE);
        dataManager.register(START,0);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(28);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.30);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.5);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(3);
    }

    @Override protected void initEntityAI() {
        super.initEntityAI();
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(tasks.taskEntries)) {
            if (task.action instanceof EntityAIAttackMelee || task.action instanceof EntityAILeapAtTarget) tasks.removeTask(task.action);
        }
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(targetTasks.taskEntries)) {
            if (task.action instanceof EntityAINearestAttackableTarget) targetTasks.removeTask(task.action);
        }
        targetTasks.addTask(3,new EntityAINearestAttackableTarget<>(this,EntityPlayer.class,10,true,false,SpiderCombat::targetable));
        tasks.addTask(4,swing());
    }

    /** Called when the spider is raised: its tasks were taken away and its own blow is given back. */
    void servantTasks() {tasks.addTask(1,swing());}

    private EntityAIAttackMelee swing() {
        return new EntityAIAttackMelee(this,1,true) {
            @Override public void updateTask() {
                if (phase()==IDLE) super.updateTask();
            }

            @Override protected void checkAndPerformAttack(EntityLivingBase next,double distance) {
                if (phase()!=IDLE || rest>0 || !onGround || !foe(next)
                        || !canEntityBeSeen(next)) return;
                if (distance<=8 && Math.abs(next.posY-posY)<1.2) {
                    lock(next,BITE);
                    playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.95F,.74F);
                }
            }
        };
    }

    /** A wild spider fights players and servants; a servant only the monster it was sent after. */
    private EntityLivingBase responseVictim;

    private boolean foe(EntityLivingBase next) {
        return SpiderCombat.targetable(this,next) || (next==target && phase()!=IDLE || next==responseVictim && phase()==IDLE)
                && DungeonRetaliation.legal(this,next);
    }

    public int phase() {return dataManager.get(PHASE);}
    public int phaseAge() {return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START));}

    private void begin(int phase) {
        dataManager.set(START,(int)world.getTotalWorldTime());
        dataManager.set(PHASE,phase);
        if (phase!=IDLE) getNavigator().clearPath();
    }

    private void lock(EntityLivingBase next,int phase) {
        target=next;
        lastVisibleAim=HookSpiderShot.anchor(next,1);
        attackYaw=SpiderAim.yaw(posX,posZ,next.getPositionVector());
        begin(phase);
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (hookRest>0) hookRest--;
        if (flinchRest>0) flinchRest--;
        int clip=phase();
        if (clip==IDLE) {
            if (rest>0) rest--;
            EntityLivingBase next=getAttackTarget();
            if (ticksExisted%8==0 && Servants.ownerOf(this)==null) next=noticeServants(next);
            EntityLivingBase reply=DungeonRetaliation.recent(this,e->true);
            if(reply==null && next==responseVictim && !SpiderCombat.targetable(this,next))next=null;
            responseVictim=reply;
            if(reply!=null)next=reply;
            if(next!=getAttackTarget()) setAttackTarget(next);
            // Preserve tether eligibility. Other legal retaliators enter the existing melee task.
            if (Servants.ownerOf(this)==null && rest==0 && hookRest==0 && onGround && SpiderCombat.targetable(this,next)
                    && validShotRange(getDistanceSq(next),next.posY-posY) && canEntityBeSeen(next)) {
                lock(next,AIM);
                playSound(SoundEvents.BLOCK_CLOTH_PLACE,.85F,.72F);
            }
            return;
        }

        int age=phaseAge();
        boolean visibleAim = clip==AIM && foe(target) && canEntityBeSeen(target);
        if (visibleAim)
            lastVisibleAim=HookSpiderShot.anchor(target,1);
        if (foe(target) && (visibleAim && age<=7 || clip==BITE && age<=6 || clip==PULL))
            attackYaw=SpiderAim.turn(attackYaw,SpiderAim.yaw(posX,posZ,target.getPositionVector()),clip==PULL?8:13);
        brace();
        if (clip==AIM && age>=DURATION[AIM]) {
            fire();
            return;
        }
        if (clip==BITE && age>=BITE_HIT-2 && age<=BITE_HIT && onGround) {
            Vec3d course=Vec3d.fromPitchYaw(0,attackYaw);
            move(MoverType.SELF,course.x*.21,0,course.z*.21);
            if (age==BITE_HIT) bite(course);
        }
        if (age<DURATION[clip]) return;
        if (clip==FIRE || clip==PULL) {
            if (shot==null || shot.isDead) begin(RECOVER);
            return;
        }
        begin(IDLE);
        rest=clip==HURT?3:9;
        target=null;
    }

    private EntityLivingBase noticeServants(EntityLivingBase current) {
        for (EntityLivingBase ally : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(12,3,12),
                candidate->candidate.isEntityAlive() && Servants.ownerOf(candidate)!=null && canEntityBeSeen(candidate))) {
            if (!foe(current) || getDistanceSq(ally)<getDistanceSq(current)*.82) current=ally;
        }
        if (getAttackTarget()!=current) setAttackTarget(current);
        return current;
    }

    private void fire() {
        // Ten seconds between two throws of the hook.
        hookRest=200;
        if (!foe(target) || lastVisibleAim==null || getDistanceSq(target)>13*13) {
            begin(RECOVER);
            return;
        }
        Vec3d start=muzzle(1);
        double flight=Math.min(6,Math.max(1,getDistance(target)/HookSpiderShot.SPEED));
        Vec3d aimed=canEntityBeSeen(target)?SpiderAim.target(start,target,flight,.65):lastVisibleAim;
        HookSpiderShot projectile=new HookSpiderShot(this,start,aimed.subtract(start).normalize());
        if (!world.spawnEntity(projectile)) {begin(RECOVER);return;}
        shot=projectile;
        begin(FIRE);
        playSound(SoundEvents.ENTITY_ARROW_SHOOT,1.0F,.62F);
    }

    public Vec3d muzzle(float partial) {
        double x=lastTickPosX+(posX-lastTickPosX)*partial;
        double y=lastTickPosY+(posY-lastTickPosY)*partial;
        double z=lastTickPosZ+(posZ-lastTickPosZ)*partial;
        float heading=prevRenderYawOffset+net.minecraft.util.math.MathHelper.wrapDegrees(renderYawOffset-prevRenderYawOffset)*partial;
        Vec3d course=Vec3d.fromPitchYaw(0,heading);
        return new Vec3d(x,y+.43,z).add(course.scale(.79));
    }

    void attached(HookSpiderShot active,EntityLivingBase victim) {
        if (active!=shot) return;
        target=victim;
        begin(PULL);
        playSound(SoundEvents.BLOCK_CLOTH_HIT,.9F,.63F);
    }

    void releasing(HookSpiderShot active) {
        if (active==shot && phase()!=RECOVER) begin(RECOVER);
    }

    void returned(HookSpiderShot active) {
        if (active==shot) shot=null;
    }

    private void brace() {
        getNavigator().clearPath();
        setAIMoveSpeed(0);
        motionX*=.28;
        motionZ*=.28;
        rotationYaw=rotationYawHead=renderYawOffset=attackYaw;
    }

    private void bite(Vec3d forward) {
        playSound(SoundEvents.ENTITY_SPIDER_HURT,.92F,.82F);
        GreySpiderImpact.emit(world,GreySpiderImpact.Style.HOOK_BITE,getPositionVector().add(forward.scale(1.35)),forward);
        if (!foe(target) || !canEntityBeSeen(target) || Math.abs(target.posY-posY)>1.2
                || !biteLane(target.posX-posX,target.posZ-posZ,forward.x,forward.z,target.width*.25)) return;
        if (attackEntityAsMob(target)) {
            target.addVelocity(forward.x*.28,.14,forward.z*.28);
            target.velocityChanged=true;
        }
    }

    static boolean validShotRange(double distanceSq,double rise) {
        return distanceSq>=25 && distanceSq<=144 && Math.abs(rise)<=4.5;
    }

    static boolean biteLane(double x,double z,double fx,double fz,double size) {
        double forward=x*fx+z*fz;
        return forward>=0 && forward<=2.25+size && Math.abs(x*fz-z*fx)<=1.18+size;
    }

    @Override public boolean attackEntityFrom(DamageSource source,float damage) {
        boolean landed=super.attackEntityFrom(source,damage);
        if (!world.isRemote && landed && isEntityAlive() && phase()==IDLE && flinchRest==0 && damage>=3) {
            attackYaw=renderYawOffset;
            flinchRest=26;
            begin(HURT);
        }
        return landed;
    }
}
