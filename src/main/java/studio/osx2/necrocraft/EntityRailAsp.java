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
import net.minecraft.entity.player.EntityPlayerMP;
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
import java.util.HashSet;
import java.util.Set;


/** Normal public E metro guardian. Geometry freezes before every warning is sent. */
public final class EntityRailAsp extends EntityMob {
    public static final int IDLE=0, CHARGE=1, SNAP=2, TAIL=3, INTRO=4, DEATH=5,
            LINE=6, ECHO=7, OPEN=8, LUNGE=9, COIL_WIND=10, COIL_HOLD=11,
            DAZED=12, EYE_RIDE=13, RECOIL=14, TAIL_SLAM=15;
    public static final int CHARGE_START=13, CHARGE_LAST=21, CHARGE_END=32, CHARGE_TRAVEL=9;
    public static final double CHARGE_HALF_WIDTH=.95, CHARGE_LIMIT=6.0;
    public static final int SNAP_HIT=11, SNAP_END=26, SNAP_HALF_ANGLE=35;
    public static final double SNAP_RADIUS=3;
    public static final int TAIL_HIT=16, TAIL_END=34, INTRO_END=22;
    public static final double TAIL_SIDE_MIN=.3, TAIL_SIDE_MAX=3.35, TAIL_BACK=-2.8, TAIL_FRONT=1.35;
    private static final double OWNER_BOUND=16;
    private static final DataParameter<Integer> MODE=EntityDataManager.createKey(EntityRailAsp.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> AT=EntityDataManager.createKey(EntityRailAsp.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> SIDE=EntityDataManager.createKey(EntityRailAsp.class,DataSerializers.VARINT);
    private static final DataParameter<Float> YAW=f(), OX=f(), OY=f(), OZ=f(), LENGTH=f();
    private static final DataParameter<Float> MX=f(), MY=f(), MZ=f(), FROM_YAW=f();
    private static final DataParameter<Integer> EYE_RUN_AT=i(), EYE_TURN=i();
    private static final DataParameter<Float> EYE_VX=f(), EYE_VZ=f(), EYE_BANK=f();
    private static final DataParameter<Integer> TETHER_TAIL=i(), TETHER_LEFT=i(), TETHER_RIGHT=i(),
            BLADE_LEFT=i(), BLADE_RIGHT=i(), SCARS=i(), LEFT_JOIN=i(), RIGHT_JOIN=i();
    private static DataParameter<Integer> i(){return EntityDataManager.createKey(EntityRailAsp.class,DataSerializers.VARINT);}
    private static DataParameter<Float> f(){return EntityDataManager.createKey(EntityRailAsp.class,DataSerializers.FLOAT);}

    // A summon must still follow its owner through ordinary doors. Only the station's
    // own boss gets the enlarged, damageable head and the long, non-solid train of scales.
    private static final DataParameter<Boolean> GIANT=EntityDataManager.createKey(EntityRailAsp.class,DataSerializers.BOOLEAN);
    private static final float HEAD_WIDTH=4.48F, HEAD_HEIGHT=5.1F;
    public boolean giant(){return dataManager.get(GIANT);}
    private static final DataParameter<Integer> ROLE=EntityDataManager.createKey(EntityRailAsp.class,DataSerializers.VARINT);
    /** The station master's young: 1 a scout (quick, brittle), 2 a bruiser (heavy, strikes with the tail first). */
    public int role(){return dataManager.get(ROLE);}
    private boolean escort(){return getEntityData().getBoolean("MetroEscort");}
    void makeEscort(int r){
        getEntityData().setBoolean("MetroEscort",true);
        greeted=true;shownHints=0xFFFF;
        setRole(r,true);
        RoleSounds.play(this,r==1?RoleSounds.SCOUT:RoleSounds.BRUISER,1F,1F);
    }
    void setRole(int r,boolean heal){
        dataManager.set(ROLE,r);
        if(r==1){
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(60);
            getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.38);
        }else if(r==2){
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(150);
            getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.22);
            getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            experienceValue=24;
        }
        if(heal)setHealth(getMaxHealth());
    }
    private boolean escortOver(){
        if(!(world instanceof WorldServer)||world.getMinecraftServer()==null)return false;
        WorldServer overworld=world.getMinecraftServer().getWorld(0);
        if(overworld==null)return false;
        GateData.Gate g=GateData.get(overworld).gates.get(instance());
        return g==null||g.metroDefeated||g.cleared||g.broken;
    }
    public double biteRadius(){return giant()?4.4:SNAP_RADIUS;}
    public double chargeHalfWidth(){return giant()?1.82:CHARGE_HALF_WIDTH;}
    public double snout(){return giant()?2.20:0;}
    public double sweepOuter(){return giant()?5.15:TAIL_SIDE_MAX;}
    public double sweepBack(){return giant()?-4.25:TAIL_BACK;}
    public double sweepFront(){return giant()?3.35:TAIL_FRONT;}

    final Set<UUID> crossed=new HashSet<>();
    private boolean greeted;
    private int shownHints, rest, last, turns, nextHurtCue;
    private double advanced;
    double stationVX, stationVZ;
    final RailAspFight fight=new RailAspFight(this);
    public int poseStamp(){return dataManager.get(AT);}
    public int carrier(int slot){return dataManager.get(slot==0?TETHER_TAIL:slot<0?TETHER_LEFT:TETHER_RIGHT);}
    public float presentationYaw(double age){
        int span=pose()==DAZED?8:5;
        if(pose()==EYE_RIDE || pose()==DEATH || age>=span)return attackYaw();
        return dataManager.get(FROM_YAW)+(float)RailAspPose.smooth(age/span)
                *MathHelper.wrapDegrees(attackYaw()-dataManager.get(FROM_YAW));
    }
    public int eyeRunAt(){return dataManager.get(EYE_RUN_AT);}
    public boolean eyeRunning(){return pose()==EYE_RIDE && eyeRunAt()>=0;}
    public int eyeTurn(){return dataManager.get(EYE_TURN);}
    public double eyeVX(){return dataManager.get(EYE_VX);}
    public double eyeVZ(){return dataManager.get(EYE_VZ);}
    public double eyeBank(){return dataManager.get(EYE_BANK);}
    void startEyeRun(){dataManager.set(EYE_RUN_AT,poseAge());}
    void driveEye(float heading, double dx,double dz,double bank,int turn){
        dataManager.set(FROM_YAW,attackYaw());
        dataManager.set(YAW,heading);
        dataManager.set(EYE_VX,(float)dx);dataManager.set(EYE_VZ,(float)dz);
        dataManager.set(EYE_BANK,(float)bank);dataManager.set(EYE_TURN,turn);
        align(heading);
    }
    public float renderHeading(float partial){
        if(!eyeRunning())return presentationYaw(poseAge()+partial);
        float before=dataManager.get(FROM_YAW);
        return before+MathHelper.wrapDegrees(attackYaw()-before)*partial;
    }
    @Override public void setPositionAndRotationDirect(double x,double y,double z,float yaw,float pitch,int duration,boolean teleport){
        // The entity is tracked at 1 tick. Do not retain the default multi-tick positional delay
        // while the actual rider is moving with this fast skull.
        super.setPositionAndRotationDirect(x,y,z,yaw,pitch,eyeRunning()&&!teleport?1:duration,teleport);
    }
    public int gripAge(int eye){return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(eye<0?LEFT_JOIN:RIGHT_JOIN));}
    public int bladeTint(int slot){return dataManager.get(slot<0?BLADE_LEFT:BLADE_RIGHT);}
    public int eyeScars(){return dataManager.get(SCARS);}
    public Vec3d gripMark(){return new Vec3d(dataManager.get(MX),dataManager.get(MY),dataManager.get(MZ));}
    void setGripMark(Vec3d at){dataManager.set(MX,(float)at.x);dataManager.set(MY,(float)at.y);dataManager.set(MZ,(float)at.z);}
    void setGripVisual(int slot,int id,int tint){
        dataManager.set(slot==0?TETHER_TAIL:slot<0?TETHER_LEFT:TETHER_RIGHT,id);
        if(slot!=0){
            dataManager.set(slot<0?BLADE_LEFT:BLADE_RIGHT,tint);
            if(id>=0)dataManager.set(slot<0?LEFT_JOIN:RIGHT_JOIN,(int)world.getTotalWorldTime());
        }
    }
    void setScars(int mask){dataManager.set(SCARS,mask);}
    boolean firstGreeting(){if(greeted)return false;greeted=true;return true;}
    private boolean interrupted;
    private Vec3d origin=Vec3d.ZERO;
    private EntityLivingBase locked;

    public EntityRailAsp(World world) {
        super(world);
        setSize(.92F,1.22F);
        experienceValue=14;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(GIANT,false);
        dataManager.register(ROLE,0);
        dataManager.register(MODE,IDLE);
        dataManager.register(AT,0);
        dataManager.register(YAW,0F);
        dataManager.register(OX,0F);
        dataManager.register(OY,0F);
        dataManager.register(OZ,0F);
        dataManager.register(LENGTH,0F);
        dataManager.register(SIDE,0);
        dataManager.register(MX,0F);dataManager.register(MY,0F);dataManager.register(MZ,0F);
        dataManager.register(FROM_YAW,0F);
        dataManager.register(EYE_RUN_AT,-1);dataManager.register(EYE_TURN,0);
        dataManager.register(EYE_VX,0F);dataManager.register(EYE_VZ,0F);dataManager.register(EYE_BANK,0F);
        for(DataParameter<Integer> grip:java.util.Arrays.asList(TETHER_TAIL,TETHER_LEFT,TETHER_RIGHT))dataManager.register(grip,-1);
        for(DataParameter<Integer> misc:java.util.Arrays.asList(BLADE_LEFT,BLADE_RIGHT,SCARS,LEFT_JOIN,RIGHT_JOIN))
            dataManager.register(misc,0);
    }

    @Override public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (!GIANT.equals(key)) return;
        // setSize shifts a growing entity towards a corner. Keep our networked head
        // centre, even for an active N15b boss loaded in the middle of its encounter.
        width=giant()?HEAD_WIDTH:.92F;
        height=giant()?HEAD_HEIGHT:1.22F;
        setPosition(posX,posY,posZ);
    }

    private void updateSize() {
        boolean boss=world.provider.getDimension()==GateSystem.ID && instance()>0
                && getEntityData().getBoolean("NecroCraftGateBoss") && master()==null;
        if (giant()==boss) return;
        dataManager.set(GIANT,boss);
        if (boss) {
            // A whole body-width of turning room between the head and the
            // wagons, including a resumed save made with the small collider.
            double centre=(double)instance()*GateRules.SPACING+.5;
            if(Math.abs(posX-centre)>7.78
                    || !world.getCollisionBoxes(this,getEntityBoundingBox()).isEmpty()) {
                setPositionAndUpdate(MathHelper.clamp(posX,centre-RailAspStation.HEAD_SIDE,centre+RailAspStation.HEAD_SIDE),
                        GateRules.FLOOR+1,MathHelper.clamp(posZ,62.2,105.5));
            }
        } else {
            fight.getClear();
            if(pose()>=LINE)finish();
        }
    }

    @Override public AxisAlignedBB getRenderBoundingBox() {
        return giant()?getEntityBoundingBox().grow(34,5,34):super.getRenderBoundingBox();
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(90);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.27);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.85);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(2);
    }

    @Override protected void initEntityAI() {tasks.addTask(0,new EntityAISwimming(this));}
    @Override public boolean attackEntityAsMob(Entity entity) {return false;}
    @Override public boolean canBePushed() {return !giant() && pose()==IDLE && super.canBePushed();}
    @Override protected SoundEvent getHurtSound(DamageSource source){return null;}
    @Override protected SoundEvent getDeathSound(){return null;}
    public int pose(){return dataManager.get(MODE);}
    public int poseAge(){return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(AT));}
    public float attackYaw(){return dataManager.get(YAW);}
    public Vec3d attackOrigin(){return world.isRemote?new Vec3d(dataManager.get(OX),dataManager.get(OY),dataManager.get(OZ)):origin;}
    public double attackLength(){return dataManager.get(LENGTH);}
    public int tailSide(){return dataManager.get(SIDE);}
    private int instance(){return getEntityData().getInteger(GateDungeon.TAG);}
    @Nullable private UUID master(){
        UUID owner=Servants.ownerOf(this);
        if(owner==null && getEntityData().hasUniqueId("necrocraft.owner")) owner=getEntityData().getUniqueId("necrocraft.owner");
        return owner;
    }

    @Nullable GateData.Gate activeGate(){
        if(!(world instanceof WorldServer) || world.provider.getDimension()!=GateSystem.ID || instance()<=0
                || master()!=null || !(getEntityData().getBoolean("NecroCraftGateBoss") || escort()) || world.getMinecraftServer()==null)return null;
        WorldServer overworld=world.getMinecraftServer().getWorld(0);
        if(overworld==null)return null;
        GateData.Gate gate=GateData.get(overworld).gates.get(instance());
        return gate!=null && gate.rank==0 && !gate.private_() && gate.metro && !gate.metroDefeated && (escort() || getUniqueID().equals(gate.metroBoss))
                && gate.built && gate.spawned && !gate.broken && !gate.cleared
                && gate.stage==gate.rooms().length-1 && inRoom(gate,posX,posY,posZ)
                ? gate : null;
    }

    private boolean inRoom(GateData.Gate gate,double x,double y,double z){
        int[] room=gate.rooms()[gate.stage];
        double base=(double)gate.id*GateRules.SPACING;
        return x>=base-room[2] && x<base+room[2]+1 && z>=room[0]+1 && z<room[1]+1
                && y>=GateRules.FLOOR+.78 && y<GateRules.CEILING;
    }

    boolean playerFoe(EntityLivingBase target){
        if(!(target instanceof EntityPlayer) || target instanceof FakePlayer)return false;
        EntityPlayer player=(EntityPlayer)target;
        return !player.isCreative() && !player.isSpectator() && !player.capabilities.disableDamage
                && !player.getEntityData().getBoolean("NecroCraftGateFailed");
    }

    boolean baseTarget(EntityLivingBase target){
        return target!=null && target!=this && target.isEntityAlive() && target.world==world
                && !isOnSameTeam(target) && !target.isOnSameTeam(this);
    }

    private boolean servantTarget(EntityLivingBase target,UUID owner){
        if(!baseTarget(target) || target instanceof EntityPlayer || !(target instanceof IMob) || target!=getAttackTarget()
                || owner.equals(target.getUniqueID()) || owner.equals(Servants.ownerOf(target)))return false;
        if(target instanceof EntityMercenary && ((EntityMercenary)target).state()==EntityMercenary.HIRED)return false;
        return PetOrders.takesCombatOrders(this) && ServantAi.isAttackable(target);
    }

    boolean gateFoe(EntityLivingBase target,GateData.Gate gate) {
        return inRoom(gate,target.posX,target.posY,target.posZ)
                && (target.getEntityData().getInteger(GateDungeon.TAG)!=gate.id || Servants.ownerOf(target)!=null);
    }

    private boolean canStrike(EntityLivingBase target,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        if(!baseTarget(target))return false;
        if(owner!=null)return target==locked && servantTarget(target,owner);
        return gate!=null && gateFoe(target,gate)
                && (playerFoe(target) || target==locked && DungeonRetaliation.legal(this,target));
    }

    void state(int state, float facing, double length,int side){
        if(state!=RECOIL){
            dataManager.set(EYE_RUN_AT,-1);dataManager.set(EYE_TURN,0);
            dataManager.set(EYE_VX,0F);dataManager.set(EYE_VZ,0F);dataManager.set(EYE_BANK,0F);
        }
        dataManager.set(FROM_YAW,rotationYaw);
        dataManager.set(YAW,facing);
        dataManager.set(AT,(int)world.getTotalWorldTime());
        origin=getPositionVector();
        dataManager.set(OX,(float)origin.x);dataManager.set(OY,(float)origin.y);dataManager.set(OZ,(float)origin.z);
        dataManager.set(LENGTH,(float)length);
        dataManager.set(SIDE,side);
        dataManager.set(MODE,state);
        if(role()!=0&&(state==CHARGE||state==SNAP||state==TAIL||state==TAIL_SLAM))
            RoleSounds.play(this,role()==1?RoleSounds.SCOUT:RoleSounds.BRUISER,.7F,1F);
        crossed.clear();
        advanced=0;
        interrupted=false;
        align(facing);
    }

    private void align(float heading){rotationYaw=rotationYawHead=renderYawOffset=heading;}
    void brace(){
        getNavigator().clearPath();
        moveForward=moveStrafing=0;
        motionX=motionZ=0;
        align(attackYaw());
    }

    static float heading(double x,double z){return (float)Math.toDegrees(Math.atan2(-x,z));}
    static Vec3d direction(float yaw){return new Vec3d(-Math.sin(Math.toRadians(yaw)),0,Math.cos(Math.toRadians(yaw)));}
    void cue(String name,float volume){RailAspAudio.play(this,name,volume,1F);}

    private void hint(@Nullable GateData.Gate gate,String key) {
        if(gate==null)return;
        for(EntityPlayer player:world.playerEntities) if(playerFoe(player)
                && inRoom(gate,player.posX,player.posY,player.posZ))
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.rail_asp."+key),true);
    }

    @Nullable EntityLivingBase choose(GateData.Gate gate){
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



    private boolean mayOccupy(Vec3d point,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        AxisAlignedBB box=getEntityBoundingBox().offset(point.x-posX,point.y-posY,point.z-posZ);
        if(gate!=null && (!inRoom(gate,box.minX,box.minY,box.minZ) || !inRoom(gate,box.maxX,box.maxY,box.maxZ)))return false;
        if(owner!=null) {
            EntityPlayer master=world.getPlayerEntityByUUID(owner);
            if(master==null || !master.isEntityAlive() || master.getDistanceSq(point.x,point.y,point.z)>OWNER_BOUND*OWNER_BOUND)
                return false;
        }
        if(!world.isBlockLoaded(new BlockPos(box.minX,box.minY-.30,box.minZ))
                || !world.isBlockLoaded(new BlockPos(box.maxX,box.maxY,box.maxZ)))return false;
        if(!world.getCollisionBoxes(this,box).isEmpty())return false;
        // Check the route's actual surface, not any neighboring block a wide AABB can brush.
        AxisAlignedBB foot=new AxisAlignedBB(point.x-.18,point.y-.26,point.z-.18,point.x+.18,point.y+.02,point.z+.18);
        return !world.getCollisionBoxes(this,foot).isEmpty();
    }

    double clearLength(Vec3d from,Vec3d direction,double max,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        if(max<=0)return 0;
        int n=Math.max(1,(int)Math.ceil(max/.16));
        double safe=0;
        for(int i=1;i<=n;i++) {
            double length=max*i/n;
            if(!mayOccupy(from.add(direction.scale(length)),gate,owner))break;
            safe=length;
        }
        return safe;
    }

    void showOnce(@Nullable GateData.Gate gate,int bit,String key) {
        if(gate!=null && (shownHints&bit)==0) {shownHints|=bit;hint(gate,key);}
    }

    private boolean startCharge(EntityLivingBase target,float yaw,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        double available=clearLength(getPositionVector(),direction(yaw),CHARGE_LIMIT,gate,owner);
        // A curtailed warning is valid only if it can still reach the chosen enemy.
        double reach=available+(giant()?snout():.45);
        if(available<2.8 || getDistanceSq(target)>reach*reach)return false;
        state(CHARGE,yaw,available,0);
        locked=target;last=CHARGE;turns++;
        cue("charge_warn",1F);
        showOnce(gate,2,"charge");
        return true;
    }

    private void startSnap(EntityLivingBase target,float yaw,@Nullable GateData.Gate gate) {
        state(SNAP,yaw,biteRadius(),0);
        locked=target;last=SNAP;turns++;
        cue("snap_warn",.95F);
        showOnce(gate,4,"snap");
    }

    private void startTail(EntityLivingBase target,float yaw,GateData.Gate gate) {
        int side=turns%2==0?1:-1;
        // Bias the stance so the enemy starts on the marked flank rather than both sides.
        state(TAIL,yaw+side*42,sweepOuter(),side);
        locked=target;last=TAIL;turns++;
        cue("tail_warn",1F);
        showOnce(gate,8,"tail");
    }

    private void finish(){
        int old=pose();
        rest=old==INTRO?9:old==CHARGE?18:old==TAIL?16:13;
        if(role()==1)rest=rest*3/5;
        locked=null;
        state(IDLE,rotationYaw,0,0);
    }

    /** The owner's own summoned asp (never a gate boss or escort) can be ridden. */
    @Nullable private EntityPlayerMP rider(){
        if(world.isRemote || giant() || escort() || getPassengers().isEmpty() || !(getPassengers().get(0) instanceof EntityPlayerMP))return null;
        EntityPlayerMP p=(EntityPlayerMP)getPassengers().get(0);
        return p.getUniqueID().equals(Servants.ownerOf(this))?p:null;
    }

    @Override public boolean processInteract(EntityPlayer player,net.minecraft.util.EnumHand hand){
        if(hand==net.minecraft.util.EnumHand.MAIN_HAND && !giant() && !escort() && !player.isSneaking() && isEntityAlive()
                && player.getUniqueID().equals(Servants.ownerOf(this)) && !isBeingRidden() && !player.isRiding()){
            if(!world.isRemote){
                getNavigator().clearPath();setAttackTarget(null);
                if(pose()!=IDLE)finish();
                player.startRiding(this);
            }
            return true;
        }
        return super.processInteract(player,hand);
    }

    @Override public double getMountedYOffset(){return height*.75+.18;}
    @Override public boolean shouldDismountInWater(Entity rider){return false;}

    /** Steering: the rider's look is the heading, W/S/A/D the walk; climbs one block at a time and takes falls softly. */
    private void steer(EntityPlayerMP p){
        getNavigator().clearPath();
        rotationYaw=prevRotationYaw=p.rotationYaw;renderYawOffset=rotationYawHead=p.rotationYaw;
        rotationPitch=0;
        stepHeight=1.05F;
        fallDistance=0;p.fallDistance=0;
        Vec3d look=p.getLook(1);
        Vec3d fwd=new Vec3d(look.x,0,look.z).normalize(),side=new Vec3d(fwd.z,0,-fwd.x);
        Vec3d dir=fwd.scale(p.moveForward).add(side.scale(p.moveStrafing));
        motionX=motionZ=0;
        if(dir.lengthSquared()<.001)return;
        double speed=.34*Math.min(1,dir.lengthVector());
        Vec3d mv=dir.normalize().scale(speed);
        move(MoverType.SELF,mv.x,0,mv.z);
    }

    @Override protected void updateAITasks(){
        super.updateAITasks();
        if(world.isRemote || !isEntityAlive())return;
        EntityPlayerMP riding=rider();
        if(riding!=null){
            if(pose()!=IDLE)finish();
            if(getAttackTarget()!=null)setAttackTarget(null);
            steer(riding);
            return;
        }
        stepHeight=.6F;
        if(escort() && ticksExisted>60 && ticksExisted%20==0 && escortOver()){setDead();return;}
        UUID owner=master();
        GateData.Gate gate=owner==null?activeGate():null;
        if(owner==null && gate==null) {
            if(pose()!=IDLE){fight.getClear();finish();}
            getNavigator().clearPath();
            return;
        }
        if(gate!=null && giant()) {fight.tick(gate);return;}
        if(pose()!=IDLE) {
            if(owner!=null && !servantTarget(locked,owner)) {finish();return;}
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
            state(INTRO,yaw,0,0);
            cue("intro",1F);
            showOnce(gate,1,"guide");
            return;
        }

        double ds=getDistanceSq(target),vertical=Math.abs(target.posY-posY);
        boolean sight=canEntityBeSeen(target);
        if(rest==0 && sight && onGround && vertical<=1.35) {
            double bite=biteRadius(),far=CHARGE_LIMIT+(giant()?snout():.45);
            if(ds>=(bite+.05)*(bite+.05) && ds<=far*far && startCharge(target,yaw,gate,owner))return;
            if(ds<=bite*bite) {
                if(gate!=null && last!=TAIL && ds>=.55*.55 && (last==SNAP || role()==2 || getHealth()<getMaxHealth()*.5F))
                    startTail(target,yaw,gate);
                else startSnap(target,yaw,gate);
                return;
            }
        }
        double stop=giant()?3.95:2.42;
        if(ds>stop*stop || !sight || vertical>.85) {
            if(ticksExisted%5==0)getNavigator().tryMoveToEntityLiving(target,1.02);
        } else getNavigator().clearPath();
    }

    void steerStation(GateData.Gate gate,double tx,double tz,EntityLivingBase target) {
        getNavigator().clearPath();
        double dx=tx-posX,dz=tz-posZ,dist=Math.hypot(dx,dz);
        float desired=dist>1.10?heading(dx,dz):heading(target.posX-posX,target.posZ-posZ);
        if(Math.hypot(posX-target.posX,posZ-target.posZ)>.55)
            align(rotationYaw+MathHelper.clamp(MathHelper.wrapDegrees(desired-rotationYaw),-10F,10F));
        if(!onGround){stationVX=stationVZ=0;return;}
        double speed=Math.min(.39,Math.max(0,(dist-.16)*.30));
        double turn=dist>.01?speed/dist:0;
        stationVX+=(dx*turn-stationVX)*.33;
        stationVZ+=(dz*turn-stationVZ)*.33;
        if(stationVX*stationVX+stationVZ*stationVZ<.00012)return;
        double centre=RailAspStation.centre(posX);
        Vec3d to=new Vec3d(MathHelper.clamp(posX+stationVX,centre-7.78,centre+7.78),
                posY,MathHelper.clamp(posZ+stationVZ,61.1,106.5));
        if(mayOccupy(to,gate,null))move(MoverType.SELF,to.x-posX,0,to.z-posZ);
        else {stationVX=stationVZ=0;}
        motionX=motionZ=0;
    }

    private void tickAttack(int t,@Nullable GateData.Gate gate,@Nullable UUID owner) {
        int mode=pose();
        if(mode==INTRO) {if(t>=INTRO_END)finish();return;}
        if(mode==CHARGE) {
            if(t==CHARGE_START)cue("charge_run",1F);
            if(t>=CHARGE_START && t<=CHARGE_LAST && !interrupted)chargeStep(gate,owner);
            if(t>=CHARGE_END)finish();
        } else if(mode==SNAP) {
            if(t==SNAP_HIT){cue("snap_hit",.98F);snap(gate,owner);}
            if(t>=SNAP_END)finish();
        } else if(mode==TAIL) {
            if(t==TAIL_HIT){cue("tail_hit",1F);tail(gate);}
            if(t>=TAIL_END)finish();
        }
    }

    private void chargeStep(@Nullable GateData.Gate gate,@Nullable UUID owner) {
        double cap=attackLength();
        double remain=cap-advanced;
        if(remain<.0001)return;
        Vec3d d=direction(attackYaw()), from=getPositionVector();
        if(from.squareDistanceTo(origin.add(d.scale(advanced)))>.07){interrupted=true;return;}
        double maxStep=Math.min(remain,cap/CHARGE_TRAVEL);
        double safe=clearLength(from,d,maxStep,gate,owner);
        if(safe<.0001){interrupted=true;return;}
        move(MoverType.SELF,d.x*safe,0,d.z*safe);
        double covered=forward(getPositionVector().subtract(from),d);
        if(covered<.0001){interrupted=true;return;}
        double before=advanced;
        advanced+=covered;
        // The moving front is the snout, not the centre of the much larger head.
        double nose=snout(), left=before==0?0:before+nose, right=advanced+nose;
        AxisAlignedBB slice=new AxisAlignedBB(from.x,from.y,from.z,posX+d.x*nose,posY,posZ+d.z*nose)
                .grow(chargeHalfWidth()+.45,1.55,chargeHalfWidth()+.45);
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,slice)) {
            if(!canStrike(e,gate,owner) || Math.abs(e.posY-origin.y)>1.3 || !canEntityBeSeen(e))continue;
            Vec3d rel=e.getPositionVector().subtract(origin);
            double distance=forward(rel,d);
            if(distance>=left-.0001 && distance<=right+.0001 && Math.abs(side(rel,d))<=chargeHalfWidth()
                    && crossed.add(e.getUniqueID())) hit(e,owner==null?6F:4.5F);
        }
        if(covered+.02<maxStep)interrupted=true;
    }

    private static double forward(Vec3d rel,Vec3d direction){return rel.x*direction.x+rel.z*direction.z;}
    private static double side(Vec3d rel,Vec3d direction){return rel.x*direction.z-rel.z*direction.x;}

    private void snap(@Nullable GateData.Gate gate,@Nullable UUID owner) {
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,area(biteRadius()))) {
            if(!canStrike(e,gate,owner) || !canEntityBeSeen(e) || Math.abs(e.posY-origin.y)>1.3)continue;
            Vec3d rel=e.getPositionVector().subtract(origin);
            double dist=Math.hypot(rel.x,rel.z);
            if(dist<=biteRadius() && (dist<.10 || Math.abs(MathHelper.wrapDegrees(heading(rel.x,rel.z)-attackYaw()))<=SNAP_HALF_ANGLE))
                hit(e,owner==null?5F:4F);
        }
    }

    private void tail(@Nullable GateData.Gate gate) {
        Vec3d d=direction(attackYaw());
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,area(Math.hypot(sweepBack(),sweepOuter())))) {
            if(!canStrike(e,gate,null) || Math.abs(e.posY-origin.y)>1.3 || !canEntityBeSeen(e))continue;
            Vec3d rel=e.getPositionVector().subtract(origin);
            double x=side(rel,d)*tailSide(),z=forward(rel,d);
            if(x>=TAIL_SIDE_MIN && x<=sweepOuter() && z>=sweepBack() && z<=sweepFront())hit(e,5.5F);
        }
        // a young bruiser's tail also cracks the sleepers: the floor round him erupts a moment after
        if(escort() && role()==2)RailAspFight.ring(this,1);
    }

    private AxisAlignedBB area(double radius){
        return new AxisAlignedBB(origin.x,origin.y,origin.z,origin.x,origin.y,origin.z).grow(radius,1.55,radius);
    }

    private void hit(EntityLivingBase target,float amount){
        target.attackEntityFrom(DamageSource.causeMobDamage(this),amount+(role()==2?2F:0F));
    }

    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        float before=getHealth()+getAbsorptionAmount();
        boolean hit=super.attackEntityFrom(source,amount);
        float taken=before-getHealth()-getAbsorptionAmount();
        if(!world.isRemote && hit && isEntityAlive() && taken>0){
            if(giant())fight.hurt(taken,source);
            if(ticksExisted>=nextHurtCue){cue("hurt",.7F);nextHurtCue=ticksExisted+8;}
        }
        return hit;
    }

    void eyeDamage(EntityPlayerMP player,float amount){
        int cooldown=hurtResistantTime;
        // A lodged blade drains health but must not inject vanilla knockback into the rail motion.
        double vx=motionX,vy=motionY,vz=motionZ;
        boolean airborne=isAirBorne, velocity=velocityChanged;
        hurtResistantTime=0;
        try{
            super.attackEntityFrom(new net.minecraft.util.EntityDamageSource("necrocraft.asp_eye",player).setDamageBypassesArmor(),amount);
        } finally {
            hurtResistantTime=Math.max(cooldown,hurtResistantTime);
            motionX=vx;motionY=vy;motionZ=vz;isAirBorne=airborne;velocityChanged=velocity;
        }
    }

    @Override public void setDead(){
        if(!world.isRemote && fight!=null)fight.getClear();
        super.setDead();
    }
    @Override public void onDeath(DamageSource source) {
        if(!world.isRemote && !isDead) {
            fight.getClear();
            state(DEATH,rotationYaw,0,0);
            cue("fall",1F);
        }
        super.onDeath(source);
    }

    @Override public void onUpdate(){
        if(!world.isRemote)updateSize();
        super.onUpdate();
        if(!giant() && pose()!=IDLE)align(attackYaw());
    }

    @Override public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setBoolean("MetroAspGreeted",greeted);
        n.setInteger("MetroAspHints",shownHints);
        n.setInteger("MetroAspEyeScars",fight.scars());
        n.setInteger("MetroAspRole",role());
    }

    @Override public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        greeted=n.getBoolean("MetroAspGreeted");
        shownHints=n.getInteger("MetroAspHints");
        locked=null;
        stationVX=stationVZ=0;
        fight.restore(n.getInteger("MetroAspEyeScars"));
        state(IDLE,rotationYaw,0,0);
        rest=14;
        if(n.getInteger("MetroAspRole")!=0)setRole(n.getInteger("MetroAspRole"),false);
    }
}
