package studio.osx2.necrocraft;

import java.util.ArrayList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class EntityDrillSpider extends EntitySpider {
    public static final int IDLE=0, WALK=1, DIG=2, TUNNEL=3, ERUPT=4, PINCH=5, HURT=6, DEATH=7;
    public static final int[] DURATION={40,24,24,24,18,22,10,20};
    static final int ERUPT_HIT=7, PINCH_HIT=10;
    private static final DataParameter<Integer> PHASE=EntityDataManager.createKey(EntityDrillSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> START=EntityDataManager.createKey(EntityDrillSpider.class,DataSerializers.VARINT);
    private EntityLivingBase intended, responseVictim;
    private float attackYaw;
    private int rest=10, tunnelRest=18, flinch;
    private BlockPos generator, generatorStrike;
    private long retaliateUntil;

    public EntityDrillSpider(World world) {
        super(world);
        setSize(2.42F,.88F);
        experienceValue=11;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(PHASE,IDLE);
        dataManager.register(START,0);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(31);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.30);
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
            @Override public boolean shouldExecute() {return !seekingGenerator() && super.shouldExecute();}
            @Override public boolean shouldContinueExecuting() {return !seekingGenerator() && super.shouldContinueExecuting();}

            @Override public void updateTask() {
                if (phase()==IDLE) super.updateTask();
            }

            @Override protected void checkAndPerformAttack(EntityLivingBase target,double distance) {
                if (!seekingGenerator() && phase()==IDLE && rest==0 && onGround && distance<=9.6 && Math.abs(target.posY-posY)<1.15
                        && foe(target) && canEntityBeSeen(target)) {
                    select(target,PINCH);
                    playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.95F,.62F);
                }
            }
        };
    }

    /** A wild spider fights players and servants; a servant only the monster it was sent after. */
    private boolean foe(EntityLivingBase target) {
        return SpiderCombat.targetable(this,target) || generator==null
                && (target==intended && phase()!=IDLE || target==responseVictim && phase()==IDLE) && DungeonRetaliation.legal(this,target);
    }

    public int phase() {return dataManager.get(PHASE);}
    public int phaseAge() {return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START));}

    private void enter(int clip) {
        dataManager.set(START,(int)world.getTotalWorldTime());
        dataManager.set(PHASE,clip);
        if (clip!=IDLE) getNavigator().clearPath();
    }

    private void select(EntityLivingBase target,int clip) {
        attackYaw=SpiderAim.yaw(posX,posZ,target.getPositionVector());
        intended=target;
        enter(clip);
    }

    void assaultGenerator(BlockPos pos,EntityPlayer defender) {
        if (pos.equals(generator)) return;
        generator=pos;
        if (foe(defender)) {
            setAttackTarget(defender);
            retaliateUntil=world.getTotalWorldTime()+65;
        }
    }

    private boolean seekingGenerator() {
        EntityLivingBase target=getAttackTarget();
        return generator!=null && (!foe(target) || world.getTotalWorldTime()>=retaliateUntil);
    }

    private void approachGenerator() {
        Vec3d center=new Vec3d(generator).addVector(.5,0,.5);
        Vec3d delta=center.subtract(getPositionVector());
        double distance=Math.hypot(delta.x,delta.z);
        if (distance<=2.45 && Math.abs(delta.y)<1.3 && onGround) {
            getNavigator().clearPath();
            if (rest==0) {
                attackYaw=SpiderAim.yaw(posX,posZ,center);
                intended=null;
                generatorStrike=generator;
                enter(PINCH);
            }
        } else if (distance>.1) {
            double dx=delta.x/distance, dz=delta.z/distance;
            if (ticksExisted%8==0) {
                Vec3d edge=center.subtract(new Vec3d(dx,0,dz).scale(1.9));
                getNavigator().tryMoveToXYZ(edge.x,edge.y,edge.z,1);
            }
            if (getNavigator().noPath() && onGround && validSurface(posX+dx*.20,posZ+dz*.20))
                move(MoverType.SELF,dx*.20,0,dz*.20);
        }
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (tunnelRest>0) tunnelRest--;
        if (flinch>0) flinch--;
        int clip=phase();
        if (clip==IDLE) {
            tickIdle();
            return;
        }
        int age=phaseAge();
        if ((clip==PINCH && age<=5 || clip==TUNNEL) && foe(intended))
            attackYaw=SpiderAim.turn(attackYaw,SpiderAim.yaw(posX,posZ,intended.getPositionVector()),clip==TUNNEL?14:11);
        brace();
        if (clip==TUNNEL) {
            tunnel(age);
            return;
        }
        if (clip==DIG && (age==7 || age==13 || age==20)) {
            Vec3d stone=getPositionVector().add(course().scale(1.10));
            GreySpiderImpact.emit(world,GreySpiderImpact.Style.DRILL_CLAW,stone,course());
            playSound(SoundEvents.BLOCK_STONE_BREAK,1,.67F);
        }
        if (clip==ERUPT && age==ERUPT_HIT) erupt();
        if (clip==PINCH && age>=PINCH_HIT-2 && age<=PINCH_HIT && onGround) {
            Vec3d forward=course();
            if (generatorStrike==null) move(MoverType.SELF,forward.x*.19,0,forward.z*.19);
            if (age==PINCH_HIT) {
                if (generatorStrike!=null && getDistanceSqToCenter(generatorStrike)<=7) {
                    QueenDungeons.hitAbyssGenerator(this,generatorStrike);
                    EntityPlayer player=world.getClosestPlayerToEntity(this,18);
                    if (foe(player)) {
                        setAttackTarget(player);
                        retaliateUntil=world.getTotalWorldTime()+65;
                    }
                }
                pinch(forward);
            }
        }
        if (age<DURATION[clip]) return;
        if (clip==DIG && onGround && validSurface(posX,posZ)) enter(TUNNEL);
        else {
            if (clip==ERUPT) tunnelRest=68;
            intended=null;
            generatorStrike=null;
            rest=clip==HURT?4:11;
            enter(IDLE);
        }
    }

    private void tickIdle() {
        if (rest>0) rest--;
        if (seekingGenerator()) {
            approachGenerator();
            return;
        }
        EntityLivingBase target=getAttackTarget();
        if (ticksExisted%12==0 && Servants.ownerOf(this)==null) {
            for (EntityLivingBase ally : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(12,3,12),
                    rival->Servants.ownerOf(rival)!=null && rival.isEntityAlive() && canEntityBeSeen(rival))) {
                if (!foe(target) || getDistanceSq(ally)<getDistanceSq(target)*.82) target=ally;
            }
            if (target!=getAttackTarget()) setAttackTarget(target);
        }
        if(generator==null) {
            EntityLivingBase reply=DungeonRetaliation.recent(this,e->true);
            if(reply==null && target==responseVictim && !SpiderCombat.targetable(this,target))target=null;
            responseVictim=reply;
            if(reply!=null)target=reply;
            if(target!=getAttackTarget()) setAttackTarget(target);
        }
        // A servant stays above the ground and fights with its pincers.
        if (Servants.ownerOf(this)==null && rest==0 && tunnelRest==0 && onGround && foe(target)
                && burrowRange(getDistanceSq(target),target.posY-posY) && canEntityBeSeen(target)
                && validSurface(posX,posZ)) select(target,DIG);
    }

    private void tunnel(int age) {
        if (age>=DURATION[TUNNEL] || !foe(intended) || Math.abs(intended.posY-posY)>1.65
                || age>=4 && getDistanceSq(intended)<1.48*1.48) {
            enter(ERUPT);
            return;
        }
        Vec3d forward=course();
        double power=Math.min(.57,.32+age*.047);
        double dx=forward.x*power,dz=forward.z*power;
        if (!validSurface(posX+dx,posZ+dz)
                || !world.getCollisionBoxes(this,getEntityBoundingBox().offset(dx,.035,dz)).isEmpty()) {
            enter(ERUPT);
            return;
        }
        move(MoverType.SELF,dx,0,dz);
        if (age%3==0) GreySpiderImpact.emit(world,GreySpiderImpact.Style.DRILL_TRAIL,getPositionVector(),course());
        if (age%6==0) playSound(SoundEvents.BLOCK_GRAVEL_BREAK,.65F,.68F);
    }

    private boolean validSurface(double x,double z) {
        BlockPos ground=new BlockPos(x,posY-.045,z);
        return world.isBlockLoaded(ground,false) && world.isSideSolid(ground,EnumFacing.UP,false)
                && world.getBlockState(ground).getBlock()!=Blocks.MAGMA
                && world.getBlockState(ground).getBlock()!=Blocks.BEDROCK
                && !world.getBlockState(ground.up()).getMaterial().isLiquid();
    }

    private Vec3d course() {return Vec3d.fromPitchYaw(0,attackYaw);}

    private void brace() {
        getNavigator().clearPath();
        setAIMoveSpeed(0);
        motionX*=.23;
        motionZ*=.23;
        rotationYaw=rotationYawHead=renderYawOffset=attackYaw;
    }

    private void erupt() {
        Vec3d point=getPositionVector();
        for (EntityLivingBase target : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(1.5,1.3,1.5),
                e-> e!=this && foe(e))) {
            if (!insideEruption(target.posX-posX,target.posY-posY,target.posZ-posZ,target.width*.25) || !canEntityBeSeen(target)) continue;
            if (target.attackEntityFrom(DamageSource.causeMobDamage(this),5F)) {
                Vec3d radial=new Vec3d(target.posX-posX,0,target.posZ-posZ).normalize();
                target.addVelocity(radial.x*.31,.53,radial.z*.31);
                target.velocityChanged=true;
            }
        }
        GreySpiderImpact.emit(world,GreySpiderImpact.Style.DRILL_ERUPT,point,course());
        playSound(SoundEvents.BLOCK_STONE_BREAK,1.25F,.55F);
        playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK,.81F,.71F);
    }

    private void pinch(Vec3d forward) {
        for (EntityLivingBase target : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(2.4,.8,2.4),
                e-> e!=this && foe(e))) {
            if (Math.abs(target.posY-posY)>1.15 || !pinchLane(target.posX-posX,target.posZ-posZ,forward.x,forward.z,target.width*.25)
                    || !canEntityBeSeen(target)) continue;
            if (attackEntityAsMob(target)) {
                target.addVelocity(forward.x*.42,.16,forward.z*.42);
                target.velocityChanged=true;
            }
        }
        GreySpiderImpact.emit(world,GreySpiderImpact.Style.DRILL_CLAW,getPositionVector().add(forward.scale(1.45)),forward);
        playSound(SoundEvents.BLOCK_ANVIL_HIT,.91F,.68F);
    }

    static boolean burrowRange(double dist,double dy) {
        return dist>=16 && dist<=121 && Math.abs(dy)<=1.4;
    }

    static boolean insideEruption(double x,double y,double z,double size) {
        return Math.abs(y)<=1.1 && x*x+z*z<=(1.68+size)*(1.68+size);
    }

    static boolean pinchLane(double x,double z,double fx,double fz,double size) {
        double advance=x*fx+z*fz;
        return advance>=0 && advance<=2.6+size && Math.abs(x*fz-z*fx)<=1.04+size;
    }

    static boolean frontal(double x,double z,double fx,double fz) {
        double distance=Math.hypot(x,z);
        return distance>.01 && (x*fx+z*fz)/distance>=.55;
    }

    private boolean belowSurface() {
        return phase()==TUNNEL || phase()==DIG && phaseAge()>=21 || phase()==ERUPT && phaseAge()<6;
    }

    @Override public boolean canBeCollidedWith() {return !belowSurface() && super.canBeCollidedWith();}
    @Override public boolean canBePushed() {return !belowSurface() && super.canBePushed();}
    @Override public void applyEntityCollision(Entity other) {
        if (!belowSurface()) super.applyEntityCollision(other);
    }

    @Override public boolean attackEntityFrom(DamageSource source,float damage) {
        if (world.isRemote || source==DamageSource.OUT_OF_WORLD) return super.attackEntityFrom(source,damage);
        if (belowSurface() && !source.isUnblockable()) return false;
        Entity attacker=source.getImmediateSource();
        Vec3d front=phase()==IDLE?Vec3d.fromPitchYaw(0,renderYawOffset):course();
        boolean plated=attacker!=null && !source.isUnblockable() && !source.isExplosion() && phase()!=HURT
                && frontal(attacker.posX-posX,attacker.posZ-posZ,front.x,front.z);
        float applied=plated?damage*.63F:damage;
        boolean landed=super.attackEntityFrom(source,applied);
        if (landed && generator!=null && world.getTotalWorldTime()<retaliateUntil && source.getTrueSource() instanceof EntityLivingBase
                && foe((EntityLivingBase)source.getTrueSource())) {
            setAttackTarget((EntityLivingBase)source.getTrueSource());
        }
        if (landed && plated) playSound(SoundEvents.BLOCK_STONE_HIT,.85F,1.04F);
        if (landed && !plated && isEntityAlive() && phase()==IDLE && flinch==0 && damage>=3) {
            attackYaw=renderYawOffset;
            enter(HURT);
            flinch=28;
        }
        return landed;
    }
}
