package studio.osx2.necrocraft;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.ForgeHooks;

/** Public A gate champion. Each attack owns its announced geometry until recovery. */
public final class EntityFrostElf extends EntityMob {
    public static final int IDLE=0,HOOK=1,WARD=2,COUNTER=3,TRANSITION=4,INTRO=5,DEATH=6,OPEN=7;
    public static final int HOOK_START=13,HOOK_DROP=26,HOOK_HIT=28,HOOK_END=53;
    public static final double HOOK_RADIUS=1.65;
    public static final int WARD_START=4,WARD_END=24,COUNTER_HIT=10,COUNTER_END=26;
    public static final double COUNTER_REACH=3.1,COUNTER_HALF_WIDTH=.8;
    public static final int TRANSITION_END=22,INTRO_END=23,OPEN_END=18;
    public static final int WARD_HALF_ANGLE=55;
    private static final double OWNER_BOUND=16;
    private static final int RANK=4;
    private static final DataParameter<Integer> MODE=EntityDataManager.createKey(EntityFrostElf.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> AT=EntityDataManager.createKey(EntityFrostElf.class,DataSerializers.VARINT);
    private static final DataParameter<Float> YAW=f(), OX=f(), OY=f(), OZ=f(), LENGTH=f(), PX=f(), PY=f(), PZ=f(), LX=f(), LY=f(), LZ=f();
    private static final DataParameter<Integer> HURT_AT=EntityDataManager.createKey(EntityFrostElf.class,DataSerializers.VARINT);
    private static final DataParameter<Boolean> PHASE2=EntityDataManager.createKey(EntityFrostElf.class,DataSerializers.BOOLEAN);
    private static DataParameter<Float> f(){return EntityDataManager.createKey(EntityFrostElf.class,DataSerializers.FLOAT);}

    private boolean greeted;
    private int shownHints;
    private int rest,last,round,nextHurtCue;
    private Vec3d origin=Vec3d.ZERO,peg=Vec3d.ZERO,landing=Vec3d.ZERO;
    private EntityLivingBase locked;

    public EntityFrostElf(World world) {
        super(world);
        setSize(.83F,2.64F);
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(MODE,IDLE);
        dataManager.register(AT,0);
        dataManager.register(YAW,0F);
        dataManager.register(OX,0F);
        dataManager.register(OY,0F);
        dataManager.register(OZ,0F);
        dataManager.register(LENGTH,0F);
        dataManager.register(PHASE2,false);
        dataManager.register(PX,0F); dataManager.register(PY,0F); dataManager.register(PZ,0F);
        dataManager.register(LX,0F); dataManager.register(LY,0F); dataManager.register(LZ,0F);
        dataManager.register(HURT_AT,Integer.MIN_VALUE/2);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(520);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.31);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(9);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(52);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(5);
    }

    @Override protected void initEntityAI() { tasks.addTask(0,new EntityAISwimming(this)); }
    @Override public boolean attackEntityAsMob(Entity entity) { return false; }
    @Override public boolean canBePushed() {return pose()==IDLE && super.canBePushed();}
    @Override protected SoundEvent getHurtSound(DamageSource source){return null;}
    @Override protected SoundEvent getDeathSound(){return null;}
    public int pose(){return dataManager.get(MODE);}
    public int poseAge(){return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(AT));}
    public float attackYaw(){return dataManager.get(YAW);}
    public Vec3d attackOrigin(){return world.isRemote ? new Vec3d(dataManager.get(OX),dataManager.get(OY),dataManager.get(OZ)) : origin;}
    public double attackLength(){return dataManager.get(LENGTH);}
    public Vec3d pegPosition(){return world.isRemote?new Vec3d(dataManager.get(PX),dataManager.get(PY),dataManager.get(PZ)):peg;}
    public Vec3d landingPosition(){return world.isRemote?new Vec3d(dataManager.get(LX),dataManager.get(LY),dataManager.get(LZ)):landing;}
    public int recentHurtAge(){return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(HURT_AT));}
    public boolean secondPhase(){return dataManager.get(PHASE2);}

    private int instance(){return getEntityData().getInteger(GateDungeon.TAG);}
    @Nullable private UUID master(){
        UUID owner=Servants.ownerOf(this);
        if(owner==null && getEntityData().hasUniqueId("necrocraft.owner")) owner=getEntityData().getUniqueId("necrocraft.owner");
        return owner;
    }

    @Nullable private GateData.Gate activeGate(){
        if(!(world instanceof WorldServer) || world.provider.getDimension()!=GateSystem.ID || instance()<=0
                || master()!=null || !getEntityData().getBoolean("NecroCraftGateBoss") || world.getMinecraftServer()==null)return null;
        WorldServer overworld=world.getMinecraftServer().getWorld(0);
        if(overworld==null)return null;
        GateData.Gate gate=GateData.get(overworld).gates.get(instance());
        return gate!=null && gate.rank==RANK && !gate.private_() && gate.frostFinal
                && gate.built && gate.spawned && !gate.broken && !gate.cleared && !gate.frostDefeated
                && getUniqueID().equals(gate.frostBoss) && gate.stage==gate.rooms().length-1
                ? gate : null;
    }

    private boolean inRoom(GateData.Gate gate,double x,double y,double z){
        int[] room=gate.rooms()[gate.stage];
        double base=(double)gate.id*GateRules.SPACING;
        return x>=base-room[2] && x<base+room[2]+1 && z>=room[0]+1 && z<room[1]+1
                && y>=GateRules.FLOOR+.78 && y<GateRules.CEILING;
    }

    private boolean playerFoe(EntityLivingBase target){
        if(!(target instanceof EntityPlayer) || target instanceof FakePlayer)return false;
        EntityPlayer player=(EntityPlayer)target;
        return !player.isCreative() && !player.isSpectator() && !player.capabilities.disableDamage
                && !player.getEntityData().getBoolean("NecroCraftGateFailed");
    }

    private boolean baseTarget(EntityLivingBase target){
        return target!=null && target!=this && target.isEntityAlive() && target.world==world
                && !isOnSameTeam(target) && !target.isOnSameTeam(this);
    }

    private boolean servantTarget(EntityLivingBase target,UUID owner){
        if(!baseTarget(target) || target instanceof EntityPlayer || !(target instanceof IMob) || target!=getAttackTarget()
                || owner.equals(target.getUniqueID()) || owner.equals(Servants.ownerOf(target)))return false;
        if(target instanceof EntityMercenary && ((EntityMercenary)target).state()==EntityMercenary.HIRED)return false;
        return PetOrders.takesCombatOrders(this) && ServantAi.isAttackable(target);
    }

    private boolean gateFoe(EntityLivingBase target,GateData.Gate gate) {
        return inRoom(gate,target.posX,target.posY,target.posZ)
                && (target.getEntityData().getInteger(GateDungeon.TAG)!=gate.id || Servants.ownerOf(target)!=null);
    }

    private boolean canStrike(EntityLivingBase target,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        if(!baseTarget(target))return false;
        if(owner!=null)return target==locked && servantTarget(target,owner);
        return gate!=null && gateFoe(target,gate)
                && (playerFoe(target) || target==locked && DungeonRetaliation.legal(this,target));
    }

    private void state(int state, float facing, double length){
        dataManager.set(YAW,facing);
        dataManager.set(AT,(int)world.getTotalWorldTime());
        origin=getPositionVector();
        dataManager.set(OX,(float)origin.x);dataManager.set(OY,(float)origin.y);dataManager.set(OZ,(float)origin.z);
        dataManager.set(LENGTH,(float)length);
        dataManager.set(MODE,state);
        setNoGravity(false);
        align(facing);
    }

    private void align(float heading){rotationYaw=rotationYawHead=renderYawOffset=heading;}
    private void brace(){
        getNavigator().clearPath();
        moveForward=moveStrafing=0;
        motionX=motionZ=0;
        int mode=pose(), t=poseAge();
        if (mode!=TRANSITION && (mode!=HOOK || t<HOOK_START || t>HOOK_HIT)) align(attackYaw());
    }

    private static float heading(double x,double z){return (float)Math.toDegrees(Math.atan2(-x,z));}
    private static Vec3d direction(float yaw){return new Vec3d(-Math.sin(Math.toRadians(yaw)),0,Math.cos(Math.toRadians(yaw)));}
    private void cue(String name,float volume){FrostElfAudio.play(this,"trapper."+name,volume,1F);}

    private void hint(@Nullable GateData.Gate gate,String key) {
        if(gate==null)return;
        for(EntityPlayer player:world.playerEntities) if(playerFoe(player)
                && inRoom(gate,player.posX,player.posY,player.posZ))
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.frost_elf."+key),true);
    }

    @Nullable private EntityLivingBase choose(GateData.Gate gate){
        EntityLivingBase response=DungeonRetaliation.recent(this,e->baseTarget(e)
                && gateFoe(e,gate));
        if(response!=null)return response;
        EntityPlayer closest=null;
        double best=Double.POSITIVE_INFINITY;
        for(EntityPlayer player:world.playerEntities) if(baseTarget(player) && playerFoe(player)
                && inRoom(gate,player.posX,player.posY,player.posZ)) {
            double dist=getDistanceSq(player);
            if(dist<best){closest=player;best=dist;}
        }
        return closest;
    }


    private void anchors(Vec3d p,Vec3d l) {
        peg=p; landing=l;
        dataManager.set(PX,(float)p.x); dataManager.set(PY,(float)p.y); dataManager.set(PZ,(float)p.z);
        dataManager.set(LX,(float)l.x); dataManager.set(LY,(float)l.y); dataManager.set(LZ,(float)l.z);
    }

    private boolean canBeAt(Vec3d point,@Nullable GateData.Gate gate,@Nullable UUID owner,boolean floor) {
        if(gate!=null && !inRoom(gate,point.x,point.y,point.z))return false;
        if(owner!=null) {
            EntityPlayer master=world.getPlayerEntityByUUID(owner);
            if(master==null || !master.isEntityAlive() || master.getDistanceSq(point.x,point.y,point.z)>OWNER_BOUND*OWNER_BOUND)
                return false;
        }
        AxisAlignedBB box=getEntityBoundingBox().offset(point.x-posX,point.y-posY,point.z-posZ);
        if(!world.isBlockLoaded(new BlockPos(box.minX,box.minY-.4,box.minZ))
                || !world.isBlockLoaded(new BlockPos(box.maxX,box.maxY,box.maxZ)))return false;
        if(!world.getCollisionBoxes(this,box).isEmpty())return false;
        return !floor || !world.getCollisionBoxes(this,box.offset(0,-.36,0)).isEmpty();
    }

    @Nullable private Vec3d floorNear(Vec3d point,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        for(double delta:new double[]{0,.25,-.25,.5,-.5,.75,-.75,1,-1}) {
            Vec3d p=point.addVector(0,delta,0);
            if(canBeAt(p,gate,owner,true))return p;
        }
        return null;
    }

    private boolean clearBetween(Vec3d from,Vec3d to,@Nullable GateData.Gate gate,@Nullable UUID owner,boolean floor) {
        int n=Math.max(1,(int)Math.ceil(from.distanceTo(to)/.16));
        for(int i=1;i<=n;i++) {
            Vec3d point=from.add(to.subtract(from).scale((double)i/n));
            if(!canBeAt(point,gate,owner,floor))return false;
        }
        return true;
    }

    /** Uses actual swept entity movement. A newly blocked path cannot release a remote hit. */
    private boolean walkTo(Vec3d goal,@Nullable GateData.Gate gate,@Nullable UUID owner,boolean floor) {
        Vec3d from=getPositionVector();
        if(!clearBetween(from,goal,gate,owner,floor))return false;
        Vec3d d=goal.subtract(from);
        move(MoverType.SELF,d.x,d.y,d.z);
        return getPositionVector().squareDistanceTo(goal)<.035;
    }

    private void showOnce(@Nullable GateData.Gate gate,int bit,String key) {
        if(gate!=null && (shownHints&bit)==0) {shownHints|=bit; hint(gate,key);}
    }

    private boolean startHook(EntityLivingBase target,float yaw,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        Vec3d start=getPositionVector(),d=direction(yaw),side=new Vec3d(d.z,0,-d.x);
        // Freeze the landing coordinates before the peg is shown. No predictive updates.
        double range=Math.hypot(target.posX-posX,target.posZ-posZ);
        Vec3d intended=range<1.65?start.add(d.scale(1.65)):new Vec3d(target.posX,posY,target.posZ);
        Vec3d land=floorNear(intended,gate,owner);
        if(land==null || Math.abs(target.posY-land.y)>1.3)return false;
        Vec3d midpoint=start.add(land.subtract(start).scale(.5));
        double pegOffset=MathHelper.clamp(range*.42,.74,1.7);
        for(int sign:new int[]{round%2==0?1:-1,round%2==0?-1:1}) {
            Vec3d pin=floorNear(midpoint.add(side.scale(pegOffset*sign)),gate,owner);
            if(pin==null || Math.abs(WhiteTrapperArc.sweep(start,pin,land))<.8)continue;
            boolean safe=true;
            Vec3d prev=start;
            for(int i=1;i<=36;i++) {
                Vec3d q=WhiteTrapperArc.sample(start,pin,land,i/36.0);
                if(!clearBetween(prev,q,gate,owner,false)){safe=false;break;}
                prev=q;
            }
            if(!safe)continue;
            state(HOOK,yaw,start.distanceTo(land));
            anchors(pin,land);
            locked=target;last=HOOK;round++;
            cue("peg",1F);
            showOnce(gate,2,"hook");
            return true;
        }
        return false;
    }

    private void startWard(EntityLivingBase target,float yaw,@Nullable GateData.Gate gate) {
        state(WARD,yaw,0);
        locked=target;last=WARD;round++;
        cue("ward",.95F);
        showOnce(gate,4,"ward");
    }

    private void startCounter(EntityLivingBase target,@Nullable GateData.Gate gate) {
        float yaw=heading(target.posX-posX,target.posZ-posZ);
        state(COUNTER,yaw,COUNTER_REACH);
        locked=target;last=COUNTER;round++;
        cue("catch",1F);
        cue("counter",.95F);
        showOnce(gate,8,"counter");
    }

    private void startTransition(float yaw,GateData.Gate gate) {
        dataManager.set(PHASE2,true);
        state(TRANSITION,yaw,0);
        Vec3d d=direction(yaw), side=new Vec3d(d.z,0,-d.x), end=origin;
        for(Vec3d evade:new Vec3d[]{side,side.scale(-1),side.add(d.scale(-.55)),side.scale(-1).add(d.scale(-.55)),d.scale(-1),d}) {
            for(double distance:new double[]{2.85,2,1.2}) {
                Vec3d q=origin.add(evade.normalize().scale(distance));
                if(clearBetween(origin,q,gate,null,true)){end=q;break;}
            }
            if(end!=origin)break;
        }
        anchors(origin,end);
        locked=null;
        cue("split",1.08F);
        showOnce(gate,32,"phase");
    }

    private void open(@Nullable GateData.Gate gate,String cue) {
        state(OPEN,attackYaw(),0);
        locked=null;
        cue(cue,.9F);
        showOnce(gate,16,"open");
    }

    private void finish(){
        int old=pose();
        rest=old==INTRO?8:old==TRANSITION?10:secondPhase()?15:20;
        locked=null;
        state(IDLE,rotationYaw,0);
    }

    @Override protected void updateAITasks(){
        super.updateAITasks();
        if(world.isRemote || !isEntityAlive())return;
        UUID owner=master();
        GateData.Gate gate=owner==null?activeGate():null;
        if(owner==null && gate==null) {
            if(pose()!=IDLE)finish();
            return;
        }
        if(owner!=null && pose()!=IDLE && pose()!=OPEN && !servantTarget(locked,owner)) {
            finish();
            return;
        }
        if(pose()!=IDLE) {
            brace();
            tickAttack(poseAge(),gate,owner);
            return;
        }
        if(rest>0)rest--;
        EntityLivingBase target=owner==null?choose(gate):getAttackTarget();
        if(owner==null) {
            if(getAttackTarget()!=target)setAttackTarget(target);
            if(target==null){getNavigator().clearPath();return;}
        } else if(!servantTarget(target,owner))return;

        float yaw=heading(target.posX-posX,target.posZ-posZ);
        align(yaw);
        if(owner==null && !greeted) {
            greeted=true;
            state(INTRO,yaw,0);
            cue("intro",1F);
            showOnce(gate,1,"guide");
            return;
        }
        if(owner==null && !secondPhase() && getHealth()<=getMaxHealth()*.5F) {
            startTransition(yaw,gate);return;
        }

        double d=getDistanceSq(target);
        boolean sight=canEntityBeSeen(target);
        if(rest==0 && sight && onGround && Math.abs(target.posY-posY)<=1.4) {
            if(d>=2.25*2.25 && d<=7.4*7.4 && last!=WARD && (last!=HOOK || d>3.1*3.1)
                    && startHook(target,yaw,gate,owner))return;
            if(d<=3.35*3.35) {
                if(last!=WARD) {startWard(target,yaw,gate);return;}
                // Waiting out the guard must never trigger a riposte. Only a genuinely caught hit does.
                if(startHook(target,yaw,gate,owner))return;
                Vec3d away=direction(yaw).scale(-.23), side=new Vec3d(-away.z,0,away.x);
                Vec3d feet=getPositionVector();
                for(Vec3d step:new Vec3d[]{away,away.add(side),away.subtract(side),side,side.scale(-1)})
                    if(walkTo(feet.add(step),gate,owner,true))return;
                return;
            }
            if(d>=2.25*2.25 && d<=7.4*7.4 && startHook(target,yaw,gate,owner))return;
        }
        if(d>2.65*2.65 || !sight) {
            if(ticksExisted%5==0)getNavigator().tryMoveToEntityLiving(target,1.08);
        } else getNavigator().clearPath();
    }

    private void tickAttack(int t,@Nullable GateData.Gate gate,@Nullable UUID owner){
        int mode=pose();
        if(mode==INTRO){if(t>=INTRO_END)finish();return;}
        if(mode==OPEN){if(t>=OPEN_END)finish();return;}
        if(mode==WARD){if(t>=WARD_END)finish();return;}
        if(mode==TRANSITION) {
            if(t>=4 && t<=15 && landing.squareDistanceTo(origin)>.03) {
                double phase=(t-3)/12.0, eased=phase*phase*(3-2*phase);
                steerBody(landing.subtract(origin),18F);
                if(!walkTo(origin.add(landing.subtract(origin).scale(eased)),gate,owner,true))
                    anchors(origin,getPositionVector());
            }
            if(t==15)cue("break",.8F);
            if(t>=TRANSITION_END)finish();
            return;
        }
        if(mode==COUNTER) {
            if(t==COUNTER_HIT)counter(gate,owner);
            if(t>=COUNTER_END)finish();
            return;
        }
        if(mode!=HOOK)return;
        if(t==HOOK_START) {setNoGravity(true); cue("arc",.9F);}
        if(t>=HOOK_START && t<=HOOK_HIT) {
            motionY=0;
            double progress=(t-HOOK_START+1.0)/(HOOK_HIT-HOOK_START+1.0);
            Vec3d goal=WhiteTrapperArc.sample(origin,peg,landing,progress);
            if(t<HOOK_DROP)steerBody(goal.subtract(getPositionVector()),18F);
            else steerBody(direction(attackYaw()),24F);
            if(!walkTo(goal,gate,owner,t==HOOK_HIT)){open(gate,"free");return;}
        }
        if(t==HOOK_HIT){
            setNoGravity(false);
            if(getPositionVector().squareDistanceTo(landing)>.033) {open(gate,"free");return;}
            cue("land",1.06F);
            impact(gate,owner);
        }
        if(t==HOOK_END-2)cue("free",.85F);
        if(t>=HOOK_END)finish();
    }

    private void steerBody(Vec3d v,float max) {
        if(v.x*v.x+v.z*v.z<.0002)return;
        float delta=MathHelper.wrapDegrees(heading(v.x,v.z)-rotationYaw);
        align(rotationYaw+MathHelper.clamp(delta,-max,max));
    }

    private void impact(@Nullable GateData.Gate gate,@Nullable UUID owner) {
        AxisAlignedBB box=new AxisAlignedBB(landing.x,landing.y,landing.z,landing.x,landing.y,landing.z)
                .grow(HOOK_RADIUS,1.5,HOOK_RADIUS);
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,box)) {
            if(!canStrike(e,gate,owner) || Math.abs(e.posY-landing.y)>1.45 || !canEntityBeSeen(e))continue;
            if(Math.hypot(e.posX-landing.x,e.posZ-landing.z)<=HOOK_RADIUS)
                e.attackEntityFrom(DamageSource.causeMobDamage(this),owner==null?10F:7F);
        }
    }

    private void counter(@Nullable GateData.Gate gate,@Nullable UUID owner) {
        // A parry replies once to its actual attacker and never swaps to a bystander.
        EntityLivingBase e=locked;
        if(!canStrike(e,gate,owner) || !canEntityBeSeen(e) || Math.abs(e.posY-origin.y)>1.4)return;
        Vec3d v=e.getPositionVector().subtract(origin),d=direction(attackYaw());
        double along=v.x*d.x+v.z*d.z, side=Math.abs(v.x*d.z-v.z*d.x);
        if(along>=0 && along<=COUNTER_REACH && side<=COUNTER_HALF_WIDTH)
            e.attackEntityFrom(DamageSource.causeMobDamage(this),owner==null?9F:6F);
    }

    private boolean legitimateHit(DamageSource source,float amount,EntityLivingBase actor,@Nullable GateData.Gate gate,@Nullable UUID owner){
        if(!baseTarget(actor) || !Float.isFinite(amount) || amount<=0 || isEntityInvulnerable(source)
                || hurtResistantTime>maxHurtResistantTime*.5F && amount<=lastDamage)return false;
        if(source.isFireDamage() && isPotionActive(net.minecraft.init.MobEffects.FIRE_RESISTANCE))return false;
        net.minecraft.potion.PotionEffect resist=getActivePotionEffect(net.minecraft.init.MobEffects.RESISTANCE);
        if(resist!=null && resist.getAmplifier()>=4)return false;
        return owner==null ? gate!=null && gateFoe(actor,gate) && DungeonRetaliation.legal(this,actor)
                : servantTarget(actor,owner);
    }

    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        boolean ward=!world.isRemote && isEntityAlive() && pose()==WARD
                && poseAge()>=WARD_START && poseAge()<WARD_END;
        EntityLivingBase actor=ward?DungeonRetaliation.attacker(source):null;
        UUID owner=ward?master():null;
        GateData.Gate gate=ward && owner==null?activeGate():null;
        boolean legal=ward && legitimateHit(source,amount,actor,gate,owner);
        if(legal) {
            float delta=Math.abs(MathHelper.wrapDegrees(heading(actor.posX-posX,actor.posZ-posZ)-attackYaw()));
            if(delta<=WARD_HALF_ANGLE && !source.isUnblockable() && !source.isDamageAbsolute()) {
                // Check Forge protection without invoking the vanilla damage pipeline twice.
                if(!ForgeHooks.onLivingAttack(this,source,amount))return false;
                DungeonRetaliation.remember(this,source);
                startCounter(actor,gate);
                return false;
            }
        }
        float before=getHealth()+getAbsorptionAmount();
        boolean hit=super.attackEntityFrom(source,amount);
        if(!world.isRemote && hit && isEntityAlive() && getHealth()+getAbsorptionAmount()<before) {
            if(legal && pose()==WARD)open(gate,"free");
            if(ticksExisted>=nextHurtCue) {
                cue("hurt",.7F);
                dataManager.set(HURT_AT,(int)world.getTotalWorldTime());
                nextHurtCue=ticksExisted+9;
            }
        }
        return hit;
    }

    @Override public void onDeath(DamageSource source) {
        if(!world.isRemote && !isDead) {
            state(DEATH,rotationYaw,0);
            cue("fall",1.15F);
        }
        super.onDeath(source);
    }

    @Override public void onUpdate(){
        super.onUpdate();
        int p=pose();
        if(p!=IDLE && p!=HOOK && p!=TRANSITION)align(attackYaw());
    }

    @Override public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setBoolean("FrostGreeted",greeted);
        n.setBoolean("FrostPhase2",secondPhase());
        n.setInteger("FrostHints",shownHints);
        n.setInteger("FrostTrapperVersion",1);
    }

    @Override public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        greeted=n.getBoolean("FrostGreeted");
        shownHints=n.getInteger("FrostTrapperVersion")==1?n.getInteger("FrostHints"):(greeted?1:0);
        dataManager.set(PHASE2,n.getBoolean("FrostPhase2"));
        locked=null;
        state(IDLE,rotationYaw,0);
        rest=18;
    }
}
