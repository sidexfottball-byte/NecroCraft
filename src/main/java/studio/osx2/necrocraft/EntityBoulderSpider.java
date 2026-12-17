package studio.osx2.necrocraft;

import java.util.ArrayList;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityBoulderSpider extends EntitySpider {
    public static final int IDLE=0, WALK=1, DORMANT=2, UNFOLD=3, RAM=4, SLAM=5, HURT=6, DEATH=7, FOLD=8;
    public static final int[] DURATION={40,24,1,16,29,25,9,20,10};
    static final int RAM_START=10, SLAM_IMPACT=13;
    private static final double[] RAM_SPEED={.16,.33,.53,.64,.59,.44,.28};
    private static final DataParameter<Integer> PHASE=EntityDataManager.createKey(EntityBoulderSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> START=EntityDataManager.createKey(EntityBoulderSpider.class,DataSerializers.VARINT);
    static final int SHELL_HITS=7;
    private static final float SHELL_THRESHOLD=.25F, HEAL_LIMIT=.50F;
    private EntityLivingBase lockedTarget, responseVictim;
    private float attackYaw;
    private int rest=8, hurtRest;
    private boolean contacted, stopped;
    private boolean shellUsed;
    private int shellLeft;

    public EntityBoulderSpider(World world) {
        super(world);
        setSize(2.48F,1.42F);
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(PHASE,IDLE);
        dataManager.register(START,0);
    }

    @Override protected void initEntityAI() {
        super.initEntityAI();
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(tasks.taskEntries)) {
            if (task.action instanceof EntityAIAttackMelee || task.action instanceof EntityAILeapAtTarget) tasks.removeTask(task.action);
        }
        tasks.addTask(4,swing());
    }

    /** Called when the spider is raised: its tasks were taken away and its own blow is given back. */
    void servantTasks() {tasks.addTask(1,swing());}

    private EntityAIAttackMelee swing() {
        return new EntityAIAttackMelee(this,1,true) {
            @Override public void updateTask() {
                if (phase()==IDLE) super.updateTask();
            }

            @Override protected void checkAndPerformAttack(EntityLivingBase target,double distance) {
                if (phase()!=IDLE || rest>0 || !onGround || distance>21 || Math.abs(target.posY-posY)>1.25
                        || !canEntityBeSeen(target) || Servants.ownerOf(EntityBoulderSpider.this)!=null && !foe(target)) return;
                lockedTarget=target;
                attackYaw=SpiderAim.yaw(posX,posZ,target.getPositionVector());
                begin(distance<=6.5?SLAM:RAM);
                playSound(SoundEvents.BLOCK_STONE_HIT,.9F,.59F);
            }
        };
    }

    /** A wild spider fights players and servants; a servant only the monster it was sent after. */
    private boolean foe(EntityLivingBase target) {
        return SpiderCombat.targetable(this,target) || target==lockedTarget && DungeonRetaliation.legal(this,target);
    }

    public int phase() {return dataManager.get(PHASE);}
    public int phaseAge() {return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START));}

    private void begin(int clip) {
        dataManager.set(START,(int)world.getTotalWorldTime());
        dataManager.set(PHASE,clip);
        contacted=false;
        stopped=false;
        if (clip!=IDLE) getNavigator().clearPath();
    }

    void unfold() {
        attackYaw=rotationYaw;
        begin(UNFOLD);
        setNoAI(true);
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (hurtRest>0) hurtRest--;
        int clip=phase();
        if (clip==FOLD || clip==DORMANT) {
            brace();
            if (clip==FOLD && phaseAge()>=DURATION[FOLD]) begin(DORMANT);
            else if (clip==DORMANT && phaseAge()>0 && phaseAge()%40==0) {
                float restore=Math.min(1F,getMaxHealth()*HEAL_LIMIT-getHealth());
                if (restore>0) heal(restore);
            }
            return;
        }
        if (tryShell()) return;
        if (clip==IDLE) {
            if (rest>0) rest--;
            EntityLivingBase next=DungeonRetaliation.recent(this,e->true);
            EntityLivingBase current=getAttackTarget();
            if (next==null && current==responseVictim && !SpiderCombat.targetable(this,current)) setAttackTarget(null);
            responseVictim=next;
            if (next!=null && next!=current) setAttackTarget(next);
            return;
        }
        int age=phaseAge();
        if ((clip==RAM || clip==SLAM) && age<=5 && lockedTarget!=null && lockedTarget.isEntityAlive()) {
            attackYaw=SpiderAim.turn(attackYaw,SpiderAim.yaw(posX,posZ,lockedTarget.getPositionVector()),8);
        }
        brace();
        if (clip==UNFOLD && age==8) impact(getPositionVector(),GreySpiderImpact.Style.BOULDER_SLAM,.80F);
        if (clip==RAM) ram(age);
        if (clip==SLAM && age==SLAM_IMPACT) slam();
        if (age<DURATION[clip]) return;
        if (clip==UNFOLD) setNoAI(false);
        lockedTarget=null;
        rest=clip==UNFOLD?2:clip==HURT?4:11;
        begin(IDLE);
    }

    private void brace() {
        getNavigator().clearPath();
        setAIMoveSpeed(0);
        motionX*=.26;
        motionZ*=.26;
        rotationYaw=rotationYawHead=renderYawOffset=attackYaw;
    }

    private Vec3d course() {return Vec3d.fromPitchYaw(0,attackYaw);}

    private void ram(int age) {
        int step=age-RAM_START;
        if (stopped || step<0 || step>=RAM_SPEED.length || !onGround) return;
        Vec3d direction=course();
        Vec3d from=getPositionVector();
        move(MoverType.SELF,direction.x*RAM_SPEED[step],0,direction.z*RAM_SPEED[step]);
        Vec3d movement=getPositionVector().subtract(from);
        double travel=movement.dotProduct(direction);
        if (!contacted && step>=1 && travel>.045) {
            EntityLivingBase hit=null;
            for (EntityLivingBase target : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(1.7,.45,1.7),
                    e->e!=this && foe(e))) {
                if (Math.abs(target.posY-posY)>1.25 || !canEntityBeSeen(target)
                        || !inStrikeLane(target.posX-from.x,target.posZ-from.z,direction.x,direction.z,travel,target.width*.5)) continue;
                if (hit==null || getDistanceSq(target)<getDistanceSq(hit)) hit=target;
            }
            if (hit!=null) {
                contacted=true;
                if (attackEntityAsMob(hit)) {
                    hit.addVelocity(direction.x*.73,.24,direction.z*.73);
                    hit.velocityChanged=true;
                }
                impact(getPositionVector().add(direction.scale(1.15)),GreySpiderImpact.Style.BOULDER_RAM,.66F);
            }
        }
        if (collidedHorizontally || step==RAM_SPEED.length-1) {
            stopped=true;
            if (!contacted) impact(getPositionVector().add(direction.scale(.9)),GreySpiderImpact.Style.BOULDER_RAM,.83F);
        }
    }

    static boolean inStrikeLane(double x,double z,double fx,double fz,double travel,double radius) {
        double forward=x*fx+z*fz;
        return forward>=0 && forward<=travel+1.30+radius && Math.abs(x*fz-z*fx)<=.63+radius;
    }

    static boolean inSlam(double x,double z,double fx,double fz,double radius) {
        double front=x*fx+z*fz;
        return front>=.20-radius && front<=2.75+radius
                && Math.abs(x*fz-z*fx)<=1.05+front*.30+radius;
    }

    private void slam() {
        Vec3d direction=course();
        for (EntityLivingBase target : world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(3,.8,3),
                e->e!=this && foe(e))) {
            if (Math.abs(target.posY-posY)>1.15 || !canEntityBeSeen(target)
                    || !inSlam(target.posX-posX,target.posZ-posZ,direction.x,direction.z,target.width*.4)) continue;
            if (target.attackEntityFrom(DamageSource.causeMobDamage(this),5F)) {
                target.addVelocity(direction.x*.33,.38,direction.z*.33);
                target.velocityChanged=true;
            }
        }
        impact(getPositionVector().add(direction.scale(1.65)),GreySpiderImpact.Style.BOULDER_SLAM,.58F);
    }

    private void impact(Vec3d at,GreySpiderImpact.Style style,float pitch) {
        GreySpiderImpact.emit(world,style,at,course());
        playSound(SoundEvents.BLOCK_STONE_HIT,1.12F,pitch);
    }

    private boolean tryShell() {
        // The shell has to be broken with a pickaxe, so a servant never closes it.
        if (Servants.ownerOf(this)!=null || shellUsed || phase()==UNFOLD || getHealth()>getMaxHealth()*SHELL_THRESHOLD) return false;
        shellUsed=true;
        shellLeft=SHELL_HITS;
        attackYaw=renderYawOffset;
        lockedTarget=null;
        begin(FOLD);
        setNoAI(true);
        playSound(SoundEvents.BLOCK_STONE_PLACE,1F,.65F);
        return true;
    }

    private boolean chipShell(DamageSource source) {
        Entity attacker=source.getTrueSource();
        if (!(attacker instanceof EntityPlayer) || source.getImmediateSource()!=attacker
                || !"player".equals(source.getDamageType()) || isEntityInvulnerable(source)) return false;
        EntityPlayer player=(EntityPlayer)attacker;
        ItemStack pick=player.getHeldItemMainhand();
        if (pick.isEmpty() || !(pick.getItem() instanceof ItemPickaxe)
                && !pick.getItem().getToolClasses(pick).contains("pickaxe")) return false;
        DungeonRetaliation.remember(this,source);
        boolean broken=--shellLeft==0;
        int cracks=SHELL_HITS-shellLeft;
        playSound(broken ? SoundEvents.BLOCK_STONE_BREAK : SoundEvents.BLOCK_STONE_HIT,1F,.72F+cracks*.06F);
        ((WorldServer)world).spawnParticle(EnumParticleTypes.BLOCK_CRACK,posX,posY+.55,posZ,
                broken ? 25 : 8,.55,.3,.55,.12,Block.getStateId(Blocks.STONE.getDefaultState()));
        if (broken) {
            unfold();
            hurtResistantTime=0;
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.boulder_shell.broken"),true);
        } else {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.boulder_shell.hits",cracks,SHELL_HITS),true);
        }
        return true;
    }

    @Override public void knockBack(Entity source,float strength,double x,double z) {
        if (phase()!=FOLD && phase()!=DORMANT) super.knockBack(source,strength,x,z);
    }

    @Override public boolean attackEntityFrom(DamageSource damage,float amount) {
        if (!world.isRemote && isEntityAlive() && shellLeft>0 && damage!=DamageSource.OUT_OF_WORLD)
            return amount>0 && phase()==DORMANT && chipShell(damage);
        boolean landed=super.attackEntityFrom(damage,amount);
        if (!world.isRemote && landed && isEntityAlive() && !tryShell() && phase()==IDLE && hurtRest==0 && amount>=3) {
            attackYaw=renderYawOffset;
            hurtRest=28;
            begin(HURT);
        }
        return landed;
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("ShellUsed",shellUsed);
        if (shellLeft>0) tag.setInteger("ShellLeft",shellLeft);
        if (phase()==UNFOLD) tag.setInteger("Unfold",DURATION[UNFOLD]-phaseAge());
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        shellLeft=MathHelper.clamp(tag.getInteger("ShellLeft"),0,SHELL_HITS);
        shellUsed=tag.getBoolean("ShellUsed") || shellLeft>0;
        if (shellLeft>0) {
            attackYaw=rotationYaw;
            begin(DORMANT);
            setNoAI(true);
            return;
        }
        int remainder=MathHelper.clamp(tag.getInteger("Unfold"),0,DURATION[UNFOLD]);
        if (remainder>0) {
            unfold();
            dataManager.set(START,(int)world.getTotalWorldTime()-DURATION[UNFOLD]+remainder);
        }
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(34);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.31);
    }
}
