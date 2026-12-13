package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import java.util.List;
import java.util.UUID;

public final class EntityCrimsonExecutioner extends EntityMob {
    private static final DataParameter<Integer> CLIP=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> START=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Boolean> FINISHER=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> MIRROR=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.BOOLEAN);
    private final BossInfoServer bar=new BossInfoServer(new TextComponentTranslation("entity.necrocraft.crimson_executioner.name"),
            BossInfo.Color.RED,BossInfo.Overlay.PROGRESS);
    private BlockPos lower,upper,home;
    private EntityLivingBase prey;
    private UUID lastVictim;
    private int rest=6,attackIndex,comboLeft,lungeCooldown,previousAttack;
    private double lungeDistance,lungeTravel;
    private float strikeYaw;
    private boolean landed;

    public EntityCrimsonExecutioner(World world){super(world);setSize(2.25F,1.70F);experienceValue=35;stepHeight=1.0F;}
    @Override protected void entityInit(){super.entityInit();dataManager.register(CLIP,0);dataManager.register(START,0);dataManager.register(MIRROR,false);dataManager.register(FINISHER,true);}
    @Override protected void initEntityAI(){}
    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(96);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.39);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.9);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(8);
    }
    @Override public EnumCreatureAttribute getCreatureAttribute(){return EnumCreatureAttribute.ARTHROPOD;}
    @Override protected boolean canDespawn(){return lower==null&&super.canDespawn();}
    @Override public void setInWeb(){}
    @Override protected net.minecraft.util.SoundEvent getAmbientSound(){return SoundEvents.ENTITY_SPIDER_AMBIENT;}
    @Override protected net.minecraft.util.SoundEvent getHurtSound(DamageSource source){return SoundEvents.ENTITY_SPIDER_HURT;}
    @Override protected net.minecraft.util.SoundEvent getDeathSound(){return SoundEvents.ENTITY_SPIDER_DEATH;}
    @Override public void addTrackingPlayer(EntityPlayerMP player){super.addTrackingPlayer(player);if(area().contains(player.getPositionVector()))bar.addPlayer(player);}
    @Override public void removeTrackingPlayer(EntityPlayerMP player){super.removeTrackingPlayer(player);bar.removePlayer(player);}
    public int phase(){return dataManager.get(CLIP);}
    public int phaseAge(){return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START));}
    public boolean mirrored(){return dataManager.get(MIRROR);}
    public boolean finisher(){return dataManager.get(FINISHER);}
    public boolean exposed(){return finisher()&&ExecutionerMotion.exposed(phase(),phaseAge());}
    public boolean stage(BlockPos feet,AxisAlignedBB area,float yaw){
        lower=new BlockPos(area.minX+1,area.minY,area.minZ+1);
        upper=new BlockPos(area.maxX-2,area.maxY-1,area.maxZ-2);
        home=feet;
        setLocationAndAngles(feet.getX()+.5,feet.getY(),feet.getZ()+.5,yaw,0);
        if(!world.getCollisionBoxes(this,getEntityBoundingBox()).isEmpty())return false;
        enablePersistence();
        return true;
    }
    private AxisAlignedBB area(){return lower==null?getEntityBoundingBox().grow(28,8,28):new AxisAlignedBB(lower,upper.add(1,1,1));}
    private boolean foe(EntityLivingBase e){return e!=null&&e!=this&&SpiderCombat.targetable(e)&&area().contains(e.getPositionVector());}
    private EntityLivingBase choose(){
        List<EntityLivingBase> targets=world.getEntitiesWithinAABB(EntityLivingBase.class,area(),this::foe);
        EntityLivingBase result=null;double best=Double.POSITIVE_INFINITY;
        for(EntityLivingBase t:targets){
            double d=getDistanceSq(t)*(t.getUniqueID().equals(lastVictim)&&targets.size()>1?2.5:1);
            if(d<best){best=d;result=t;}
        }
        return result;
    }
    private void enter(int clip){
        dataManager.set(START,(int)world.getTotalWorldTime());dataManager.set(CLIP,clip);landed=false;
        if(clip!=0){
            getNavigator().clearPath();strikeYaw=rotationYaw;dataManager.set(MIRROR,rand.nextBoolean());
            dataManager.set(FINISHER,comboLeft==0);previousAttack=clip;attackIndex++;
            if(clip==ExecutionerMotion.LUNGE){
                lungeDistance=foe(prey)?MathHelper.clamp(Math.hypot(prey.posX-posX,prey.posZ-posZ)-2.0,2,5.2):3.5;
                lungeTravel=0;lungeCooldown=45;
            }
        }
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        if(source==DamageSource.IN_WALL||source==DamageSource.FALL)return false;
        // The damaged shell opens in recovery, but normal attacks still do chip damage.
        if(!exposed()&&source!=DamageSource.OUT_OF_WORLD&&!source.isCreativePlayer()&&!source.isUnblockable())amount*=.48F;
        return super.attackEntityFrom(source,amount);
    }
    private int decide(EntityLivingBase target,boolean followup){
        double d=Math.hypot(target.posX-posX,target.posZ-posZ);
        float angle=Math.abs(MathHelper.wrapDegrees(SpiderAim.yaw(posX,posZ,target.getPositionVector())-rotationYaw));
        if(d>4.3&&d<=8.7&&lungeCooldown<=0&&angle<75)return ExecutionerMotion.LUNGE;
        if(d>4.6)return 0;
        if(angle>83)return ExecutionerMotion.SWEEP;
        int roll=rand.nextInt(100);
        int attack=roll<34?ExecutionerMotion.EXECUTION:roll<62?ExecutionerMotion.FEINT:
                roll<85?ExecutionerMotion.CLAMP:ExecutionerMotion.SWEEP;
        if(attack==previousAttack)attack=attack==ExecutionerMotion.EXECUTION?ExecutionerMotion.FEINT:ExecutionerMotion.EXECUTION;
        // A player hugging the head cannot be hit by the clamp, so do not
        // repeat it blindly. It is still a real safe zone once the move starts.
        if(attack==ExecutionerMotion.CLAMP&&d<2.2)attack=ExecutionerMotion.FEINT;
        return attack;
    }
    private void startAttack(int clip){
        enter(clip);
        playSound(SoundEvents.ENTITY_SPIDER_HURT,.88F,clip==ExecutionerMotion.CLAMP?.72F:1.18F);
    }
    private void chase(EntityLivingBase target){
        double speed=1.36;
        if(!getNavigator().tryMoveToEntityLiving(target,speed)){
            for(int[] offset:new int[][]{{2,0},{-2,0},{0,2},{0,-2}})
                if(getNavigator().tryMoveToXYZ(target.posX+offset[0],target.posY,target.posZ+offset[1],speed))break;
        }
    }
    @Override public void onUpdate(){
        super.onUpdate();
        if(world.isRemote||!isEntityAlive())return;
        bar.setPercent(getHealth()/getMaxHealth());
        if(lungeCooldown>0)lungeCooldown--;
        if(ticksExisted%10==0)for(net.minecraft.entity.player.EntityPlayer player:world.playerEntities)
            if(player instanceof EntityPlayerMP){
                if(!player.isSpectator()&&area().contains(player.getPositionVector()))bar.addPlayer((EntityPlayerMP)player);
                else bar.removePlayer((EntityPlayerMP)player);
            }
        int clip=phase(),age=phaseAge();
        if(clip==ExecutionerMotion.IDLE){
            if(rest>0)rest--;
            if(!foe(prey)||ticksExisted%12==0)prey=choose();
            if(!foe(prey)){
                if(home!=null&&getDistanceSq(home.getX()+.5,home.getY(),home.getZ()+.5)>10){
                    if(ticksExisted%12==0||getNavigator().noPath())
                        getNavigator().tryMoveToXYZ(home.getX()+.5,home.getY(),home.getZ()+.5,.8);
                }else getNavigator().clearPath();
                return;
            }
            int next=rest<=0&&Math.abs(prey.posY-posY)<2.1&&canEntityBeSeen(prey)?decide(prey,false):0;
            if(next!=0){
                // Random-length pressure bursts; recovery is after the complete
                // sequence, not one predictable long pause after every swing.
                comboLeft=rand.nextInt(100)<(getHealth()<getMaxHealth()*.5F?72:52)?1+rand.nextInt(2):0;
                lastVictim=prey.getUniqueID();startAttack(next);
            }else if(ticksExisted%5==0||getNavigator().noPath())chase(prey);
            return;
        }
        getNavigator().clearPath();setAIMoveSpeed(0);motionX*=.18;motionZ*=.18;
        // The body adjusts early, then commits to the actual strike direction.
        // No floor safe-zone graphics; the motion itself is the warning.
        if(clip!=ExecutionerMotion.SWEEP&&age<=4&&foe(prey))
            strikeYaw=SpiderAim.turn(strikeYaw,SpiderAim.yaw(posX,posZ,prey.getPositionVector()),18);
        float yaw=strikeYaw+(float)ExecutionerMotion.spin(clip,age);
        rotationYaw=rotationYawHead=renderYawOffset=yaw;
        if(clip==ExecutionerMotion.LUNGE&&age>4&&age<=12){
            double progress=ExecutionerMotion.lungeProgress(age);
            double stride=(progress-lungeTravel)*lungeDistance;
            lungeTravel=progress;
            Vec3d direction=Vec3d.fromPitchYaw(0,strikeYaw);
            double dx=direction.x*stride,dz=direction.z*stride;
            AxisAlignedBB next=getEntityBoundingBox().offset(dx,0,dz);
            AxisAlignedBB limit=area();
            if(lower==null||next.minX>=limit.minX&&next.maxX<=limit.maxX&&next.minZ>=limit.minZ&&next.maxZ<=limit.maxZ)
                move(MoverType.SELF,dx,0,dz);
        }
        if(!landed&&age>=ExecutionerMotion.HIT[clip]){
            landed=true;strike(clip);playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK,1.25F,.76F);
        }
        if(age>=ExecutionerMotion.DURATION[clip]){
            if(comboLeft>0){
                EntityLivingBase target=foe(prey)?prey:choose();
                int next=foe(target)&&Math.abs(target.posY-posY)<2.1&&canEntityBeSeen(target)?decide(target,true):0;
                if(next!=0){prey=target;comboLeft--;startAttack(next);return;}
            }
            prey=null;comboLeft=0;rest=6+rand.nextInt(4);enter(ExecutionerMotion.IDLE);
        }
    }
    private void strike(int clip){
        Vec3d forward=Vec3d.fromPitchYaw(0,strikeYaw);
        for(EntityLivingBase t:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(5,2.2,5),this::foe)){
            double dx=t.posX-posX,dz=t.posZ-posZ;
            double f=dx*forward.x+dz*forward.z,s=dx*forward.z-dz*forward.x;
            if(mirrored()&&clip==ExecutionerMotion.FEINT)s=-s;
            if(!ExecutionerMotion.hits(clip,f,s,t.posY-posY)||!canEntityBeSeen(t))continue;
            float dmg=clip==ExecutionerMotion.CLAMP?13:clip==ExecutionerMotion.LUNGE?12:clip==ExecutionerMotion.SWEEP?10:11;
            if(t.attackEntityFrom(DamageSource.causeMobDamage(this),dmg)){
                double d=Math.max(.25,Math.hypot(dx,dz));
                t.addVelocity(dx/d*.39,.10,dz/d*.39);t.velocityChanged=true;
            }
        }
        if(world instanceof WorldServer)((WorldServer)world).spawnParticle(EnumParticleTypes.BLOCK_DUST,
                posX+forward.x*2.4,posY+.14,posZ+forward.z*2.4,25,1,.1,1,.05,
                net.minecraft.block.Block.getStateId(world.getBlockState(new BlockPos(posX,posY-1,posZ))));
    }
    @Override public void writeEntityToNBT(NBTTagCompound n){
        super.writeEntityToNBT(n);
        if(lower!=null){n.setLong("RoomMin",lower.toLong());n.setLong("RoomMax",upper.toLong());n.setLong("Home",home.toLong());}
        n.setInteger("AttackIndex",attackIndex);
    }
    @Override public void readEntityFromNBT(NBTTagCompound n){
        super.readEntityFromNBT(n);
        if(n.hasKey("RoomMin")){lower=BlockPos.fromLong(n.getLong("RoomMin"));upper=BlockPos.fromLong(n.getLong("RoomMax"));home=BlockPos.fromLong(n.getLong("Home"));}
        attackIndex=n.getInteger("AttackIndex");enter(0);
    }
}
