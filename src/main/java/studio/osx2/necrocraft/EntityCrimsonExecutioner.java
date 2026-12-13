package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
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
import java.util.HashSet;
import java.util.Set;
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
    private int rest=6,attackIndex,comboLeft,lungeCooldown,previousAttack,heavyCooldown,shieldPressure;
    private boolean openingSpent;
    private boolean heavyMirror,attackContact;
    private int heavyWithoutJam;
    private final Set<Integer> bladeVictims=new HashSet<>();
    private int guardAt=-100;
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
    public boolean exposed(){return ExecutionerMotion.exposed(phase(),phaseAge());}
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
        dataManager.set(START,(int)world.getTotalWorldTime());dataManager.set(CLIP,clip);landed=false;attackContact=false;bladeVictims.clear();
        if(clip==ExecutionerMotion.JAMMED){
            // Keep the exact pinned pose, facing and blade that struck the floor.
            openingSpent=false;comboLeft=0;heavyWithoutJam=0;dataManager.set(FINISHER,true);
            getNavigator().clearPath();
            playSound(SoundEvents.BLOCK_ANVIL_LAND,1.0F,.65F);
            return;
        }
        if(clip!=0){
            getNavigator().clearPath();strikeYaw=rotationYaw;
            boolean mirror=rand.nextBoolean();
            if(ExecutionerMotion.heavy(clip)){heavyMirror=!heavyMirror;mirror=heavyMirror;}
            if(clip==ExecutionerMotion.SWEEP&&foe(prey))
                mirror=MathHelper.wrapDegrees(SpiderAim.yaw(posX,posZ,prey.getPositionVector())-rotationYaw)<0;
            dataManager.set(MIRROR,mirror);
            dataManager.set(FINISHER,false);previousAttack=clip;attackIndex++;
            if(ExecutionerMotion.heavy(clip))heavyCooldown=38;
            if(clip==ExecutionerMotion.LUNGE){
                lungeDistance=foe(prey)?MathHelper.clamp(Math.hypot(prey.posX-posX,prey.posZ-posZ)-2.0,2,5.2):3.5;
                lungeTravel=0;lungeCooldown=46;
            }
        }
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        if(source==DamageSource.IN_WALL||source==DamageSource.FALL)return false;
        if(source==DamageSource.OUT_OF_WORLD||source.isCreativePlayer())return super.attackEntityFrom(source,amount);
        if(world.isRemote||!isEntityAlive())return false;
        if(openingSpent||!exposed())return guarded(source);
        Entity attacker=source.getTrueSource();
        // The shell never yields to arrow, summon, fire, potion or click spam.
        // A real melee strike into the exposed rear core is the counter.
        if(!(attacker instanceof EntityPlayer)||source.getImmediateSource()!=attacker)return guarded(source);
        Vec3d forward=Vec3d.fromPitchYaw(0,strikeYaw);
        double dx=attacker.posX-posX,dz=attacker.posZ-posZ;
        if(!ExecutionerMotion.rearWeakPoint(dx*forward.x+dz*forward.z,dx*forward.z-dz*forward.x,attacker.posY-posY)
                ||!canEntityBeSeen(attacker))return guarded(source);
        boolean accepted=super.attackEntityFrom(source,Math.max(28F,Math.min(36F,amount*3F)));
        if(accepted){
            openingSpent=true;
            playSound(SoundEvents.BLOCK_GLASS_BREAK,1.0F,.64F);
            if(world instanceof WorldServer)((WorldServer)world).spawnParticle(EnumParticleTypes.CRIT_MAGIC,
                    posX-forward.x*.8,posY+1.25,posZ-forward.z*.8,22,.45,.3,.45,.08);
        }
        return accepted;
    }
    private boolean guarded(DamageSource source){
        if(source.getTrueSource() instanceof EntityPlayer&&ticksExisted-guardAt>=8){
            guardAt=ticksExisted;
            playSound(SoundEvents.BLOCK_ANVIL_PLACE,.65F,1.25F);
        }
        return false;
    }
    private int decide(EntityLivingBase target,boolean followup){
        double d=Math.hypot(target.posX-posX,target.posZ-posZ);
        float angle=Math.abs(MathHelper.wrapDegrees(SpiderAim.yaw(posX,posZ,target.getPositionVector())-rotationYaw));
        if(d>4.7&&d<=8.7&&lungeCooldown<=0&&angle<75)return ExecutionerMotion.LUNGE;
        if(d>4.6)return 0;
        if(angle>84)return ExecutionerMotion.SWEEP;
        if((shieldPressure>=7||d<2.65)&&previousAttack!=ExecutionerMotion.HOOK)return ExecutionerMotion.HOOK;
        // A heavy attempt always returns after a short delay, so actively
        // baiting a miss is reliable, rather than depending on a lucky roll.
        if(heavyCooldown<=0)return ExecutionerMotion.EXECUTION;
        int roll=rand.nextInt(100);
        int attack=roll<45?ExecutionerMotion.FEINT:roll<78?ExecutionerMotion.CLAMP:ExecutionerMotion.SWEEP;
        if(attack==previousAttack)attack=attack==ExecutionerMotion.CLAMP?ExecutionerMotion.FEINT:ExecutionerMotion.CLAMP;
        if(attack==ExecutionerMotion.CLAMP&&d<2.2&&rand.nextBoolean())attack=ExecutionerMotion.FEINT;
        return attack;
    }
    private void startAttack(int clip){
        enter(clip);
        playSound(SoundEvents.ENTITY_SPIDER_HURT,.88F,clip==ExecutionerMotion.CLAMP?.72F:1.18F);
    }
    private void chase(EntityLivingBase target){
        double speed=1.36;
        double dx=posX-target.posX,dz=posZ-target.posZ,d=Math.hypot(dx,dz);
        if(d<2.4&&d>.1&&getNavigator().tryMoveToXYZ(posX+dx/d*1.55,posY,posZ+dz/d*1.55,1.15))return;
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
        if(heavyCooldown>0)heavyCooldown--;
        shieldPressure=foe(prey)&&prey instanceof EntityPlayer&&prey.isActiveItemStackBlocking()?Math.min(40,shieldPressure+1):Math.max(0,shieldPressure-2);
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
        if(clip!=ExecutionerMotion.SWEEP&&clip!=ExecutionerMotion.JAMMED&&age<=4&&foe(prey)){
            float aim=SpiderAim.yaw(posX,posZ,prey.getPositionVector());
            if(ExecutionerMotion.heavy(clip)){
                double[][] blade=ExecutionerMotion.blade(clip,ExecutionerMotion.HIT[clip],mirrored()?1:0,mirrored());
                double[] tip=blade[blade.length-1];
                // Aim with the actual side blade rather than the body centre.
                aim+=(float)Math.toDegrees(Math.atan2(tip[0],tip[2]));
            }
            strikeYaw=SpiderAim.turn(strikeYaw,aim,18);
        }
        float yaw=strikeYaw+(float)ExecutionerMotion.spin(clip,age)*(mirrored()?-1:1);
        rotationYaw=rotationYawHead=renderYawOffset=yaw;
        if(clip==ExecutionerMotion.JAMMED){
            if(age==34)playSound(SoundEvents.BLOCK_STONE_BREAK,1.1F,.84F);
            if(age>=ExecutionerMotion.DURATION[clip]){rest=5;prey=null;enter(0);}
            return;
        }
        if(clip==ExecutionerMotion.LUNGE&&age>4&&age<=13){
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
        sweepBlades(clip,age);
        if(!landed&&age>=ExecutionerMotion.HIT[clip]){
            landed=true;
            playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK,1.15F,.82F);
            if(ExecutionerMotion.heavy(clip)){
                groundImpact(clip,age);
                // Even a landed blow can bite into the stone. A miss always
                // jams, and a streak of successful slams cannot deny openings.
                heavyWithoutJam++;
                if(!attackContact||heavyWithoutJam>=3||rand.nextFloat()<.26F){
                    enter(ExecutionerMotion.JAMMED);return;
                }
            }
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
    private Vec3d worldPoint(double[] p,double age,int clip,double fraction){
        double angle=Math.toRadians(strikeYaw+ExecutionerMotion.spin(clip,age)*(mirrored()?-1:1));
        double x=lastTickPosX+(posX-lastTickPosX)*fraction;
        double y=lastTickPosY+(posY-lastTickPosY)*fraction;
        double z=lastTickPosZ+(posZ-lastTickPosZ)*fraction;
        return new Vec3d(x+p[0]*Math.cos(angle)-p[2]*Math.sin(angle),
                y+p[1],z+p[0]*Math.sin(angle)+p[2]*Math.cos(angle));
    }
    private void sweepBlades(int clip,int age){
        boolean active=false;
        for(int side=0;side<2;side++)
            if(ExecutionerMotion.active(clip,age,side,mirrored())||ExecutionerMotion.active(clip,age-1,side,mirrored()))active=true;
        if(!active)return;
        List<EntityLivingBase> targets=world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(5.3,3.0,5.3),
                t->foe(t)&&!bladeVictims.contains(t.getEntityId()));
        if(targets.isEmpty())return;
        for(int side=0;side<2;side++){
            // Sample the actual rotating segments between ticks to prevent
            // a quick scythe from tunnelling through the player's hitbox.
            for(int sub=0;sub<=8;sub++){
                double fraction=sub/8.0, time=age-1+fraction;
                if(!ExecutionerMotion.active(clip,time,side,mirrored()))continue;
                double[][] blade=ExecutionerMotion.blade(clip,time,side,mirrored());
                Vec3d p=worldPoint(blade[0],time,clip,fraction);
                for(int i=1;i<blade.length;i++){
                    Vec3d q=worldPoint(blade[i],time,clip,fraction);
                    for(EntityLivingBase t:targets){
                        if(bladeVictims.contains(t.getEntityId()))continue;
                        if(clip==ExecutionerMotion.CLAMP){
                            Vec3d f=Vec3d.fromPitchYaw(0,strikeYaw);
                            double dx=t.posX-posX,dz=t.posZ-posZ;
                            if(ExecutionerMotion.safeClamp(dx*f.x+dz*f.z,dx*f.z-dz*f.x))continue;
                        }
                        AxisAlignedBB box=t.getEntityBoundingBox().grow(.34,.27,.34);
                        if(!box.contains(p)&&!box.contains(q)&&box.calculateIntercept(p,q)==null)continue;
                        if(!canEntityBeSeen(t))continue;
                        bladeVictims.add(t.getEntityId());attackContact=true;hitBlade(t,clip);
                    }
                    p=q;
                }
            }
        }
    }
    private void hitBlade(EntityLivingBase t,int clip){
        double dx=t.posX-posX,dz=t.posZ-posZ;
        if(clip==ExecutionerMotion.HOOK&&t instanceof EntityPlayer&&t.isActiveItemStackBlocking()){
            EntityPlayer player=(EntityPlayer)t;ItemStack shield=player.getActiveItemStack();
            if(!shield.isEmpty()){
                player.getCooldownTracker().setCooldown(shield.getItem(),65);player.resetActiveHand();
                double d=Math.max(.25,Math.hypot(dx,dz));
                player.addVelocity(-dx/d*.52,.12,-dz/d*.52);player.velocityChanged=true;
                playSound(SoundEvents.ITEM_SHIELD_BREAK,1.0F,.72F);
            }
        }
        float dmg=clip==ExecutionerMotion.CLAMP?13:clip==ExecutionerMotion.LUNGE?12:clip==ExecutionerMotion.SWEEP?10:clip==ExecutionerMotion.HOOK?7:11;
        if(t.attackEntityFrom(DamageSource.causeMobDamage(this),dmg)&&clip!=ExecutionerMotion.HOOK){
            double d=Math.max(.25,Math.hypot(dx,dz));
            t.addVelocity(dx/d*.36,.10,dz/d*.36);t.velocityChanged=true;
        }
    }
    private void groundImpact(int clip,int age){
        if(!(world instanceof WorldServer))return;
        int side=mirrored()?1:0;
        double[][] points=ExecutionerMotion.blade(clip,age,side,mirrored());
        Vec3d point=worldPoint(points[points.length-1],age,clip,1);
        BlockPos floor=new BlockPos(point.x,posY-.2,point.z);
        ((WorldServer)world).spawnParticle(EnumParticleTypes.BLOCK_DUST,point.x,posY+.08,point.z,22,.4,.1,.4,.05,
                net.minecraft.block.Block.getStateId(world.getBlockState(floor)));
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
