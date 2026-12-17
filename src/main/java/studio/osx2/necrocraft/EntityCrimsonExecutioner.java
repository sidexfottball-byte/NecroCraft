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
import net.minecraft.item.ItemSword;
import net.minecraft.util.SoundCategory;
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
    private static final DataParameter<BlockPos> JAM_EDGE=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.BLOCK_POS);
    private static final DataParameter<Integer> JAM_SEAM=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Float> SWEEP_FACING=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.FLOAT);
    private static final DataParameter<Boolean> SWEEP_EXIT=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> LOCK_PLAYER=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Float> LOCK_AGE=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.FLOAT);
    private static final DataParameter<Float> LOCK_EDGE=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.FLOAT);
    private static final DataParameter<Float> LOCK_X=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.FLOAT);
    private static final DataParameter<Float> LOCK_Y=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.FLOAT);
    private static final DataParameter<Float> LOCK_Z=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.FLOAT);
    private static final DataParameter<Integer> LOCK_RELEASE=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> LOCK_BEAT_TICK=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> BROKEN_PLATES=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Boolean> PLATE_OPEN=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SHORT_SWEEP=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.BOOLEAN);
    private int shortPending;
    private static long nextParry;
    private double recoilX,recoilZ;
    private long parryId;
    private EntityPlayerMP parryPlayer;
    private Vec3d parryFeet;
    private ItemStack parrySword;
    private static final java.util.Map<EntityPlayerMP,EntityCrimsonExecutioner> LOCKS=new java.util.WeakHashMap<>();
    private int parryBeats;
    public static final String BOSS_TITLE="entity.necrocraft.crimson_executioner.name";
    private final BossInfoServer bar=new BossInfoServer(new TextComponentTranslation(BOSS_TITLE,getEntityId()),
            BossInfo.Color.RED,BossInfo.Overlay.PROGRESS);
    private BlockPos lower,upper,home;
    private EntityLivingBase prey;
    private UUID lastVictim;
    private int rest=6,attackIndex,comboLeft,lungeCooldown,previousAttack,heavyCooldown,shieldPressure;
    private boolean openingSpent;
    private int parryCooldown;
    // The raised core reaches above the body and behind the vanilla pick box.
    // Expand only the picking margin during the opening, not movement collision.
    @Override public float getCollisionBorderSize(){
        return exposed()?.67F:super.getCollisionBorderSize();
    }
    private boolean heavyMirror,attackContact;
    private int heavyWithoutJam;
    private final Set<Integer> bladeVictims=new HashSet<>();
    private int guardAt=-100;
    private double lungeDistance,lungeTravel;
    private float strikeYaw;
    private boolean landed;

    public EntityCrimsonExecutioner(World world){super(world);setSize(2.25F,1.70F);experienceValue=35;stepHeight=1.0F;}
    @Override protected void entityInit(){super.entityInit();dataManager.register(CLIP,0);dataManager.register(START,0);dataManager.register(MIRROR,false);dataManager.register(FINISHER,true);dataManager.register(JAM_EDGE,BlockPos.ORIGIN);dataManager.register(JAM_SEAM,-1);dataManager.register(SWEEP_FACING,0F);dataManager.register(SWEEP_EXIT,false);dataManager.register(LOCK_PLAYER,-1);dataManager.register(LOCK_AGE,0F);dataManager.register(LOCK_EDGE,0F);dataManager.register(LOCK_X,0F);dataManager.register(LOCK_Y,0F);dataManager.register(LOCK_Z,0F);dataManager.register(LOCK_RELEASE,0);dataManager.register(LOCK_BEAT_TICK,-20);dataManager.register(BROKEN_PLATES,0);dataManager.register(PLATE_OPEN,false);dataManager.register(SHORT_SWEEP,false);}
    @Override protected void initEntityAI(){}
    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(96);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.39);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.9);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5);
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
    public int jamSeamCode(){return dataManager.get(JAM_SEAM);}
    public BlockPos jamSeamEdge(){return dataManager.get(JAM_EDGE);}
    public boolean hasJamFloor(){
        int code=jamSeamCode();
        if(code<0)return false;
        BlockPos at=jamSeamEdge();
        return solidJamFloor(at)&&solidJamFloor((code&1)==0?at.west():at.north());
    }
    private boolean solidJamFloor(BlockPos at){
        return world.isBlockLoaded(at)&&world.getBlockState(at).isFullCube()&&world.isAirBlock(at.up());
    }
    public boolean leavingSweep(){return phase()==ExecutionerMotion.IDLE&&dataManager.get(SWEEP_EXIT);}
    public float sweepFacing(){return dataManager.get(SWEEP_FACING);}
    public boolean exposed(){return ExecutionerMotion.exposed(phase(),phaseAge())||ExecutionerParry.opening(phase(),phaseAge());}
    public int lockPlayer(){return dataManager.get(LOCK_PLAYER);}
    public float lockAge(){return dataManager.get(LOCK_AGE);}
    public float lockEdge(){return dataManager.get(LOCK_EDGE);}
    private double heldAge(double age){
        return phase()==ExecutionerParry.HOLD?age:dataManager.get(LOCK_RELEASE);
    }
    public double lockBeatRebound(double age){
        return ExecutionerParry.beatRebound(heldAge(age)-dataManager.get(LOCK_BEAT_TICK));
    }
    public double lockPressure(double age){
        if(phase()==ExecutionerParry.HOLD)return ExecutionerParry.pressure(age)*(1-.42*lockBeatRebound(age));
        return ExecutionerParry.pressure(dataManager.get(LOCK_RELEASE))*(1-ExecutionerMotion.smooth(age/(phase()==ExecutionerParry.RECOIL?4.5:3.0)));
    }
    public double[] lockTarget(double age){
        double[] base={dataManager.get(LOCK_X),dataManager.get(LOCK_Y),dataManager.get(LOCK_Z)};
        return ExecutionerParry.pressedTarget(base,heldAge(age),lockBeatRebound(age));
    }
    public Vec3d lockContact(double x,double y,double z,double visualAge){
        double[] p=ExecutionerParry.bracedContact(phase(),visualAge,lockAge(),mirrored(),lockEdge(),lockTarget(visualAge),shortSweep());
        double a=Math.toRadians(sweepFacing()+ExecutionerMotion.spin(ExecutionerMotion.SWEEP,lockAge())*(mirrored()?-1:1));
        return new Vec3d(x+p[0]*Math.cos(a)-p[2]*Math.sin(a),y+p[1],z+p[0]*Math.sin(a)+p[2]*Math.cos(a));
    }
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
    private boolean foe(EntityLivingBase e){
        return e!=null && e!=this && area().contains(e.getPositionVector())
                && (SpiderCombat.targetable(e) || e==prey && LairRoomEncounters.retaliationRoom(this)!=null
                        && DungeonRetaliation.legal(this,e));
    }
    private EntityLivingBase choose(){
        java.util.function.Predicate<EntityLivingBase> room=LairRoomEncounters.retaliationRoom(this);
        if(room!=null){
            EntityLivingBase retaliator=DungeonRetaliation.recent(this,room);
            if(retaliator!=null)return retaliator;
        }
        List<EntityLivingBase> targets=world.getEntitiesWithinAABB(EntityLivingBase.class,area(),this::foe);
        EntityLivingBase result=null;double best=Double.POSITIVE_INFINITY;
        for(EntityLivingBase t:targets){
            double d=getDistanceSq(t)*(t.getUniqueID().equals(lastVictim)&&targets.size()>1?2.5:1);
            if(d<best){best=d;result=t;}
        }
        return result;
    }
    private void enter(int clip){
        dataManager.set(PLATE_OPEN,false);
        dataManager.set(SHORT_SWEEP,false);
        dataManager.set(SWEEP_EXIT,clip==ExecutionerMotion.IDLE&&phase()==ExecutionerMotion.SWEEP);
        dataManager.set(START,(int)world.getTotalWorldTime());dataManager.set(CLIP,clip);landed=false;attackContact=false;bladeVictims.clear();
        if(clip==ExecutionerMotion.JAMMED){
            // Keep the exact pinned pose, facing and blade that struck the floor.
            openingSpent=false;comboLeft=0;heavyWithoutJam=0;dataManager.set(FINISHER,true);
            getNavigator().clearPath();
            playSound(SoundEvents.BLOCK_ANVIL_LAND,1.0F,.65F);
            return;
        }
        dataManager.set(JAM_SEAM,-1);
        if(clip!=0){
            getNavigator().clearPath();strikeYaw=rotationYaw;
            boolean mirror=rand.nextBoolean();
            if(ExecutionerMotion.heavy(clip)){heavyMirror=!heavyMirror;mirror=heavyMirror;}
            if(clip==ExecutionerMotion.SWEEP){
                if(foe(prey))mirror=MathHelper.wrapDegrees(SpiderAim.yaw(posX,posZ,prey.getPositionVector())-rotationYaw)<0;
                // The articulated blade is already ~45 degrees to the side
                // before its 125-degree spin. Cross the prey at frame 3.5.
                if(foe(prey))strikeYaw=SpiderAim.yaw(posX,posZ,prey.getPositionVector())+(mirror?75F:-75F);
                dataManager.set(SWEEP_FACING,strikeYaw);
                parryCooldown=78;
            }
            dataManager.set(MIRROR,mirror);
            if(clip==ExecutionerMotion.SWEEP){
                int bit=ExecutionerPlate.bit(ExecutionerPlate.side(mirror));
                if((shortPending&bit)!=0){
                    shortPending&=~bit;
                    dataManager.set(SHORT_SWEEP,true);
                }
            }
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
        if("player".equals(source.damageType)&&attacker instanceof EntityPlayerMP
                &&breakPlate((EntityPlayerMP)attacker))return false;
        Vec3d forward=Vec3d.fromPitchYaw(0,strikeYaw);
        double dx=attacker.posX-posX,dz=attacker.posZ-posZ;
        double front=dx*forward.x+dz*forward.z;
        boolean riposte=ExecutionerParry.opening(phase(),phaseAge())&&front>-.9
                &&Math.hypot(dx,dz)<=4.0&&Math.abs(attacker.posY-posY)<1.9;
        if((!riposte&&!ExecutionerMotion.rearWeakPoint(front,dx*forward.z-dz*forward.x,attacker.posY-posY))
                ||!canEntityBeSeen(attacker))return guarded(source);
        boolean accepted=super.attackEntityFrom(source,Math.max(28F,Math.min(36F,amount*3F)));
        if(accepted){
            openingSpent=true;
            dataManager.set(PLATE_OPEN,false);
            playSound(SoundEvents.BLOCK_GLASS_BREAK,1.0F,.64F);
            if(world instanceof WorldServer)((WorldServer)world).spawnParticle(EnumParticleTypes.CRIT_MAGIC,
                    posX-forward.x*.8,posY+1.25,posZ-forward.z*.8,22,.45,.3,.45,.08);
        }
        return accepted;
    }
    public boolean plateBroken(int side){return (dataManager.get(BROKEN_PLATES)&ExecutionerPlate.bit(side))!=0;}
    public boolean plateExposed(int side){
        return dataManager.get(PLATE_OPEN)&&side==ExecutionerPlate.side(mirrored())
                &&ExecutionerParry.opening(phase(),phaseAge())&&!plateBroken(side)&&isEntityAlive();
    }
    public boolean shortSweep(){return dataManager.get(SHORT_SWEEP);}
    public double[] sweepingArm(int clip,double age,int side){
        double[] arm=ExecutionerMotion.arm(clip,age,side,mirrored());
        if(clip==ExecutionerMotion.SWEEP&&shortSweep()&&side==ExecutionerPlate.side(mirrored()))
            ExecutionerPlate.fold(arm,age);
        return arm;
    }
    private Vec3d plateCenter(float partial){
        double age=phaseAge()+partial;
        int side=ExecutionerPlate.side(mirrored());
        double[] arm=ExecutionerParry.arm(phase(),age,side,mirrored(),lockAge(),lockEdge(),lockTarget(age),shortSweep());
        double[] p=ExecutionerMotion.bladePoint(arm,side,2,8.5,-5.45,-1);
        if(world.isRemote){
            // EntityRenderer positions a model from lastTickPos before interpolating its pose.
            Vec3d current=worldPoint(p,age,phase(),partial);
            double aYaw=Math.toRadians(sweepFacing()+ExecutionerMotion.spin(ExecutionerMotion.SWEEP,lockAge())*(mirrored()?-1:1));
            return new Vec3d(lastTickPosX+(posX-lastTickPosX)*partial+p[0]*Math.cos(aYaw)-p[2]*Math.sin(aYaw),
                    current.y,lastTickPosZ+(posZ-lastTickPosZ)*partial+p[0]*Math.sin(aYaw)+p[2]*Math.cos(aYaw));
        }
        return worldPoint(p,age,phase(),1);
    }
    /** Both the crosshair preview and the authoritative server check use the animated plate. */
    public double plateHit(EntityPlayer player,float partial){
        if(!plateExposed(ExecutionerPlate.side(mirrored()))||player.isSpectator()||player.isCreative())return -1;
        Vec3d eye=player.getPositionEyes(partial),look=player.getLook(partial);
        Vec3d delta=plateCenter(partial).subtract(eye);
        return ExecutionerPlate.contact(delta.x,delta.y,delta.z,look.x,look.y,look.z);
    }
    boolean breakPlate(EntityPlayerMP player){
        if(world.isRemote||openingSpent||!foe(player)||player.isHandActive())return false;
        double d=plateHit(player,1);
        if(d<0)return false;
        Vec3d eye=player.getPositionEyes(1),end=eye.add(player.getLook(1).scale(d+.03));
        if(world.rayTraceBlocks(eye,end,false,true,false)!=null)return false;
        int side=ExecutionerPlate.side(mirrored()),bit=ExecutionerPlate.bit(side);
        dataManager.set(BROKEN_PLATES,dataManager.get(BROKEN_PLATES)|bit);
        dataManager.set(PLATE_OPEN,false);
        shortPending|=bit;
        openingSpent=true;
        player.resetCooldown();
        ItemStack held=player.getHeldItemMainhand();
        if(held.isItemStackDamageable())held.damageItem(1,player);
        Vec3d p=plateCenter(1);
        world.playSound(null,p.x,p.y,p.z,SoundEvents.BLOCK_GLASS_BREAK,SoundCategory.HOSTILE,1.05F,.66F);
        ((WorldServer)world).spawnParticle(EnumParticleTypes.BLOCK_CRACK,p.x,p.y,p.z,26,.22,.21,.23,.13,
                net.minecraft.block.Block.getStateId(net.minecraft.init.Blocks.NETHER_BRICK.getDefaultState()));
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.executioner.plate_broken"),true);
        return true;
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
        if(parryCooldown<=0 && target instanceof EntityPlayerMP
                && target.getHeldItemMainhand().getItem() instanceof ItemSword && !target.isActiveItemStackBlocking())
            return ExecutionerMotion.SWEEP;
        if(angle>84&&previousAttack!=ExecutionerMotion.SWEEP)return ExecutionerMotion.SWEEP;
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
        if(clip!=ExecutionerMotion.EXECUTION&&clip!=ExecutionerMotion.SWEEP)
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
        if(world.isRemote)return;
        if(!isEntityAlive()){if(parryPlayer!=null)finishParry(false,false);return;}
        bar.setPercent(getHealth()/getMaxHealth());
        if(parryCooldown>0)parryCooldown--;
        if(lungeCooldown>0)lungeCooldown--;
        if(heavyCooldown>0)heavyCooldown--;
        shieldPressure=foe(prey)&&prey instanceof EntityPlayer&&prey.isActiveItemStackBlocking()?Math.min(40,shieldPressure+1):Math.max(0,shieldPressure-2);
        if(ticksExisted%10==0)for(net.minecraft.entity.player.EntityPlayer player:world.playerEntities)
            if(player instanceof EntityPlayerMP){
                if(!player.isSpectator()&&area().contains(player.getPositionVector()))bar.addPlayer((EntityPlayerMP)player);
                else bar.removePlayer((EntityPlayerMP)player);
            }
        int clip=phase(),age=phaseAge();
        if(clip>=ExecutionerParry.HOLD){
            tickParry(clip,age);
            return;
        }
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
        if(clip!=ExecutionerMotion.SWEEP&&clip!=ExecutionerMotion.JAMMED&&age<=(clip==ExecutionerMotion.EXECUTION?2:4)&&foe(prey)){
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
        if(phase()!=clip)return;
        if(!landed&&age>=ExecutionerMotion.HIT[clip]){
            landed=true;
            if(clip==ExecutionerMotion.SWEEP)playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.15F,.78F);
            else playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK,1.15F,.82F);
            if(ExecutionerMotion.heavy(clip)){
                groundImpact(clip,age);
                // Even a landed blow can bite into the stone. A miss always
                // jams, and a streak of successful slams cannot deny openings.
                heavyWithoutJam++;
                if(!attackContact||heavyWithoutJam>=3||rand.nextFloat()<.26F){
                    chooseJamSeam(clip,age);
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
            int samples=clip==ExecutionerMotion.SWEEP?16:8;
            for(int sub=0;sub<=samples;sub++){
                double fraction=sub/(double)samples, time=age-1+fraction;
                if(!ExecutionerMotion.active(clip,time,side,mirrored()))continue;
                double[][] blade=ExecutionerMotion.bladePose(sweepingArm(clip,time,side),side);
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
                        boolean touches=box.contains(p)||box.contains(q)||box.calculateIntercept(p,q)!=null;
                        // At very close range the sword intercepts the inner wrist
                        // before the edge reaches the player. Never convert this
                        // extra sword reach into direct damage to an unarmed player.
                        if(!touches&&clip==ExecutionerMotion.SWEEP&&i==1&&t instanceof EntityPlayerMP
                                &&t==prey&&canEntityBeSeen(t)&&!shortSweep()){
                            Vec3d wrist=new Vec3d(p.x-posX,0,p.z-posZ);
                            Vec3d reach=new Vec3d(t.posX-posX,0,t.posZ-posZ);
                            if(reach.lengthSquared()<2.85*2.85&&wrist.normalize().dotProduct(reach.normalize())>.983
                                    &&Math.abs(p.y-t.posY-1.25)<1.6&&tryParry((EntityPlayerMP)t,time,0,p,q))return;
                        }
                        if(!touches)continue;
                        if(!canEntityBeSeen(t))continue;
                        if(clip==ExecutionerMotion.SWEEP&&t instanceof EntityPlayerMP
                                &&tryParry((EntityPlayerMP)t,time,i-1,p,q))return;
                        bladeVictims.add(t.getEntityId());attackContact=true;hitBlade(t,clip);
                    }
                    p=q;
                }
            }
        }
    }
    private boolean tryParry(EntityPlayerMP player,double caught,int segment,Vec3d a,Vec3d b){
        if(player.isCreative()||player.isHandActive()||!QueenGrapple.available(player)
                ||LOCKS.containsKey(player)||!(player.getHeldItemMainhand().getItem() instanceof ItemSword))return false;
        Vec3d towards=getPositionVector().subtract(player.getPositionVector());
        if(towards.lengthSquared()<.25 || Vec3d.fromPitchYaw(0,player.rotationYaw).dotProduct(towards.normalize())<.38)return false;
        Vec3d across=b.subtract(a), chest=player.getPositionVector().addVector(0,1.31,0);
        double u=across.lengthSquared()<1e-8?0:MathHelper.clamp(chest.subtract(a).dotProduct(across)/across.lengthSquared(),.05,.95);
        // Segment-vs-box contact has already been tested. The first true
        // contact can be low on the blade, especially when the player jumps.
        dataManager.set(LOCK_AGE,(float)caught);dataManager.set(LOCK_EDGE,(float)(segment+u));
        dataManager.set(LOCK_PLAYER,player.getEntityId());
        float yaw=sweepFacing()+(float)ExecutionerMotion.spin(ExecutionerMotion.SWEEP,caught)*(mirrored()?-1:1);
        // Pull the live caught segment just ahead of the actual hands while
        // bracing. The point is fixed in the mob's pose, not in the view camera.
        Vec3d gaze=Vec3d.fromPitchYaw(0,player.rotationYaw);
        Vec3d right=new Vec3d(-gaze.z,0,gaze.x);
        double hand=player.getPrimaryHand()==net.minecraft.util.EnumHandSide.RIGHT?1:-1;
        Vec3d desired=player.getPositionVector().addVector(0,player.isSneaking()?1.22:1.43,0)
                .add(gaze.scale(.96)).add(right.scale(.22*hand));
        double dx=desired.x-posX,dz=desired.z-posZ,aYaw=Math.toRadians(yaw);
        dataManager.set(LOCK_X,(float)(dx*Math.cos(aYaw)+dz*Math.sin(aYaw)));
        dataManager.set(LOCK_Y,(float)(desired.y-posY));
        dataManager.set(LOCK_Z,(float)(-dx*Math.sin(aYaw)+dz*Math.cos(aYaw)));
        rotationYaw=rotationYawHead=renderYawOffset=yaw;
        parryPlayer=player;parryFeet=player.getPositionVector();parrySword=player.getHeldItemMainhand();
        parryId=ExecutionerParry.input(++nextParry);
        parryBeats=0;
        dataManager.set(LOCK_BEAT_TICK,-20);
        LOCKS.put(player,this);
        parryPhase(ExecutionerParry.HOLD);
        player.motionX=player.motionZ=0;
        BestiaryProgressNetwork.sendQueenGrip(player,parryId,0,ExecutionerParry.TIMEOUT,false);
        parrySound(SoundEvents.BLOCK_ANVIL_PLACE,.86F);
        return true;
    }

    private void parryPhase(int next){
        dataManager.set(START,(int)world.getTotalWorldTime());
        dataManager.set(CLIP,next);
        getNavigator().clearPath();
        comboLeft=0;
    }

    static void clickParry(EntityPlayerMP player,long id,int shown){
        EntityCrimsonExecutioner mob=LOCKS.get(player);
        if(mob==null||mob.parryId!=id||mob.phase()!=ExecutionerParry.HOLD||!mob.validParry())return;
        int age=mob.phaseAge();
        int next=ExecutionerParry.advance(age,mob.parryBeats,player.ping,shown<0?age:shown);
        if(next<0){
            mob.finishParry(false,true);
        }else if(next==ExecutionerParry.BEATS){
            mob.finishParry(true,true);
        }else{
            mob.parryBeats=next;
            mob.dataManager.set(LOCK_BEAT_TICK,age);
            BestiaryProgressNetwork.sendQueenGrip(player,id,next*100/ExecutionerParry.BEATS,
                    ExecutionerParry.TIMEOUT-age,true);
            mob.parrySound(SoundEvents.BLOCK_ANVIL_PLACE,1.22F+.14F*next,.46F,3);
        }
    }

    private boolean presentForParry(){
        return isEntityAlive()&&parryPlayer!=null&&foe(parryPlayer)&&QueenGrapple.valid(this,parryPlayer)
                &&!parryPlayer.isCreative()&&QueenGrapple.available(parryPlayer)&&canEntityBeSeen(parryPlayer)
                &&Math.hypot(parryPlayer.posX-parryFeet.x,parryPlayer.posZ-parryFeet.z)<=1.35
                &&Math.abs(parryPlayer.posY-parryFeet.y)<=1.7;
    }
    private boolean validParry(){
        return presentForParry()&&!parryPlayer.getHeldItemMainhand().isEmpty()
                &&parryPlayer.getHeldItemMainhand().getItem()==parrySword.getItem();
    }
    private void tickParry(int clip,int age){
        getNavigator().clearPath();setAIMoveSpeed(0);motionX*=.18;motionZ*=.18;
        if(clip==ExecutionerParry.HOLD){
            if(!validParry())finishParry(false,presentForParry());
            else if(age>=ExecutionerParry.TIMEOUT||ExecutionerParry.past(age,parryBeats,parryPlayer.ping))
                finishParry(false,true);
            else if(age==ExecutionerParry.first(parryBeats))
                parrySound(SoundEvents.BLOCK_ANVIL_USE,1.3F,.23F,2);
        }else{
            if(clip==ExecutionerParry.RECOIL&&age<=10){
                double step=ExecutionerParry.recoilDistance(age)-ExecutionerParry.recoilDistance(age-1);
                double dx=recoilX*step,dz=recoilZ*step;
                AxisAlignedBB moved=getEntityBoundingBox().offset(dx,0,dz), limit=area();
                if(lower==null||moved.minX>=limit.minX&&moved.maxX<=limit.maxX&&moved.minZ>=limit.minZ&&moved.maxZ<=limit.maxZ){
                    double x=posX,z=posZ;
                    move(MoverType.SELF,dx,0,dz);
                    if((age==4||age==8)&&Math.hypot(x-posX,z-posZ)>.015&&onGround&&world instanceof WorldServer){
                        BlockPos floor=new BlockPos(posX,posY-.13,posZ);
                        ((WorldServer)world).spawnParticle(EnumParticleTypes.BLOCK_DUST,posX+recoilX*.8,posY+.10,
                                posZ+recoilZ*.8,10,.42,.10,.38,.04,net.minecraft.block.Block.getStateId(world.getBlockState(floor)));
                        playSound(SoundEvents.BLOCK_STONE_STEP,.80F,age==4?.64F:.80F);
                    }
                }
            }
            if(age>=ExecutionerParry.SWORD_RETURN&&lockPlayer()!=-1)dataManager.set(LOCK_PLAYER,-1);
            if(age>=(clip==ExecutionerParry.RECOIL?ExecutionerParry.END:12)){
                openingSpent=false;rest=6;prey=null;enter(ExecutionerMotion.IDLE);
            }
        }
    }
    private void parrySound(net.minecraft.util.SoundEvent sound,float pitch){
        parrySound(sound,pitch,.95F,7);
    }
    private void parrySound(net.minecraft.util.SoundEvent sound,float pitch,float volume,int sparks){
        Vec3d at=lockContact(posX,posY,posZ,phaseAge());
        world.playSound(null,at.x,at.y,at.z,sound,SoundCategory.HOSTILE,volume,pitch);
        if(world instanceof WorldServer)((WorldServer)world).spawnParticle(EnumParticleTypes.CRIT,
                at.x,at.y,at.z,sparks,.14,.12,.14,.19);
    }
    private void finishParry(boolean success,boolean hit){
        EntityPlayerMP player=parryPlayer;
        dataManager.set(LOCK_RELEASE,phaseAge());
        if(success&&player!=null){
            double x=posX-player.posX,z=posZ-player.posZ,d=Math.max(.01,Math.hypot(x,z));
            recoilX=x/d;recoilZ=z/d;
        }
        if(player!=null){
            LOCKS.remove(player,this);
            if(player.connection!=null){
                if(success)BestiaryProgressNetwork.sendQueenGrip(player,parryId,100,0,true);
                BestiaryProgressNetwork.sendQueenGrip(player,parryId,0,-1,false);
            }
        }
        parryPlayer=null;parrySword=ItemStack.EMPTY;
        if(success){
            openingSpent=false;
            strikeYaw=rotationYaw;
            parrySound(SoundEvents.ENTITY_ITEM_BREAK,1.08F);
            parryPhase(ExecutionerParry.RECOIL);
            dataManager.set(PLATE_OPEN,!plateBroken(ExecutionerPlate.side(mirrored())));
        }else{
            if(hit&&player!=null&&bladeVictims.add(player.getEntityId()))hitBlade(player,ExecutionerMotion.SWEEP);
            else dataManager.set(LOCK_PLAYER,-1);
            parryPhase(ExecutionerParry.BREAK);
        }
    }
    @Override public void setDead(){
        if(!world.isRemote){
            if(parryPlayer!=null)finishParry(false,false);
            for(EntityPlayerMP player:new java.util.ArrayList<>(bar.getPlayers()))bar.removePlayer(player);
        }
        super.setDead();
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
        float dmg=ExecutionerMotion.damage(clip);
        if(t.attackEntityFrom(DamageSource.causeMobDamage(this),dmg)&&clip!=ExecutionerMotion.HOOK){
            double d=Math.max(.25,Math.hypot(dx,dz));
            t.addVelocity(dx/d*.36,.10,dz/d*.36);t.velocityChanged=true;
        }
    }
    private void chooseJamSeam(int clip,int age){
        if(world.isRemote)return;
        double[][] points=ExecutionerMotion.blade(clip,age,mirrored()?1:0,mirrored());
        Vec3d tip=worldPoint(points[4],age,clip,1);
        int x=MathHelper.floor(tip.x),y=MathHelper.floor(posY-.2),z=MathHelper.floor(tip.z);
        if(Math.abs(y+1-posY)>.08){dataManager.set(JAM_SEAM,-1);return;}
        double angle=Math.toRadians(strikeYaw),c=Math.cos(angle),s=Math.sin(angle);
        double best=.44*.44;
        BlockPos edge=null;
        int code=-1;
        for(int axis=0;axis<2;axis++)for(int border=0;border<=1;border++){
            BlockPos at=new BlockPos(x+(axis==0?border:0),y,z+(axis==1?border:0));
            double along=ExecutionerSeam.insideFace(axis==0?tip.z:tip.x,axis==0?z:x);
            int packed=((int)Math.round(along*256)<<1)|axis;
            double[] point=ExecutionerSeam.point(at.getX(),at.getY(),at.getZ(),packed);
            double distance=(point[0]-tip.x)*(point[0]-tip.x)+(point[2]-tip.z)*(point[2]-tip.z);
            if(distance<best&&solidJamFloor(at)&&solidJamFloor(axis==0?at.west():at.north())){
                double dx=point[0]-posX,dz=point[2]-posZ;
                double[] target={dx*c+dz*s,point[1]-posY-ExecutionerSeam.DEPTH,-dx*s+dz*c};
                if(ExecutionerSeam.canPin(mirrored()?1:0,mirrored(),target)){
                    edge=at;code=packed;best=distance;
                }
            }
        }
        if(edge!=null)dataManager.set(JAM_EDGE,edge);
        dataManager.set(JAM_SEAM,code);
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
        n.setInteger("BrokenPlates",dataManager.get(BROKEN_PLATES));
        n.setInteger("ShortSweepPending",shortPending);
    }
    @Override public void readEntityFromNBT(NBTTagCompound n){
        super.readEntityFromNBT(n);
        if(n.hasKey("RoomMin")){lower=BlockPos.fromLong(n.getLong("RoomMin"));upper=BlockPos.fromLong(n.getLong("RoomMax"));home=BlockPos.fromLong(n.getLong("Home"));}
        dataManager.set(BROKEN_PLATES,n.getInteger("BrokenPlates")&3);
        shortPending=n.getInteger("ShortSweepPending")&dataManager.get(BROKEN_PLATES);
        attackIndex=n.getInteger("AttackIndex");enter(0);
    }
}
