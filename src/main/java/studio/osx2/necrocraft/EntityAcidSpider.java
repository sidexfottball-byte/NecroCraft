package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** A ranged mob whose visible acid jet follows the same ballistic path as its hit test. */
public final class EntityAcidSpider extends EntityMob {
    public static final int CHARGE=1, STREAM=2, RECOVER=3, FUSE=4, BURST=5;
    public static final int CHARGE_TICKS=14, STREAM_TICKS=12, RECOVER_TICKS=12, FUSE_TICKS=19, BURST_TICKS=19;
    private static final int DROP_TICKS=17;
    private static final double GRAVITY=.055, RADIUS=3.0;
    private static final DataParameter<Integer> POSE=EntityDataManager.createKey(EntityAcidSpider.class,DataSerializers.VARINT);
    private final List<Drop> drops=new ArrayList<>(8);
    private int phase,elapsed,cooldown=28;
    private int sidestepTicks;
    private float aimYaw;
    private EntityLivingBase aim;
    private UUID burstCredit;
    private static final class Drop {
        final Vec3d start,velocity; int age;
        final SpiderAttackVisual visual;
        final EntityLivingBase committed;
        Drop(World world,Vec3d start,Vec3d velocity,EntityLivingBase committed) {
            this.committed=committed;
            this.start=start;this.velocity=velocity;
            visual=SpiderAttackVisual.launch(world,SpiderAttackVisual.Shape.ACID_JET,start,velocity,GRAVITY,DROP_TICKS);
        }
        Vec3d at(int t) {return trajectory(start,velocity,t);}
    }

    public EntityAcidSpider(World world) {super(world);setSize(2.40F,1.48F);experienceValue=9;}
    @Override protected void entityInit() {super.entityInit();dataManager.register(POSE,0);}
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(32);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(SpiderMovement.BASE_SPEED);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(20);
    }
    public int pose() {return dataManager.get(POSE);}
    static Vec3d trajectory(Vec3d start,Vec3d velocity,int t) {return start.add(velocity.scale(t)).addVector(0,-GRAVITY*t*t/2,0);}
    static Vec3d launchVelocity(Vec3d start,Vec3d target,int ticks) {return target.subtract(start).scale(1.0/ticks).addVector(0,GRAVITY*ticks/2,0);}
    static boolean critical(float health,float max) {return health<=max*.22F;}
    private boolean targetable(EntityLivingBase p) {
        return SpiderCombat.targetable(this,p) || p==aim && DungeonRetaliation.legal(this,p);
    }
    private void state(int next) {phase=next;elapsed=0;dataManager.set(POSE,next<<8);getNavigator().clearPath();}
    private void lock(EntityLivingBase p) {
        if(!SpiderCombat.begin(this,CHARGE_TICKS+STREAM_TICKS)) return;
        aimYaw=(float)Math.toDegrees(Math.atan2(posX-p.posX,p.posZ-posZ));
        aim=p;
        state(CHARGE);playSound(SoundEvents.BLOCK_LAVA_AMBIENT,1,.65F);
    }
    private void stopMoving() {
        getNavigator().clearPath();motionX*=.34;motionZ*=.34;
        rotationYaw=renderYawOffset=rotationYawHead=aimYaw;
    }
    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        tickDrops();
        if(phase==0) {
            if(critical(getHealth(),getMaxHealth())) {arm();return;}
            if(sidestepTicks>0 && --sidestepTicks>0 && !getNavigator().noPath()) return;
            if(cooldown>0) cooldown--;
            if(ticksExisted%4!=0) return;
            EntityLivingBase p=world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(19,5,19),this::targetable)
                    .stream().min(Comparator.comparingDouble(target->SpiderCombat.priority(this,target))).orElse(null);
            p=DungeonRetaliation.prefer(this,p,t->getDistanceSq(t)<=19*19 && Math.abs(t.posY-posY)<=5);
            if(p==null) {if (Servants.ownerOf(this)==null) getNavigator().clearPath();return;}
            double range=getDistanceSq(p);
            if (Servants.ownerOf(this)!=null && range<=5 && cooldown==0 && canEntityBeSeen(p)) {
                if (attackEntityAsMob(p)) cooldown=14;
            } else if(range<22 && ticksExisted%8==0) retreat(p);
            if(range>=22 && range<=144 && cooldown==0 && canEntityBeSeen(p) && onGround) lock(p);
            else if(range>144 || range>=22 && !canEntityBeSeen(p)) getNavigator().tryMoveToEntityLiving(p,SpiderMovement.WALK);
            else if(range>=22) getNavigator().clearPath();
            return;
        }
        if((phase==CHARGE || phase==STREAM) && aim!=null && aim.world==world && targetable(aim)) {
            SpiderAim.observe(aim);
            aimYaw=SpiderAim.turn(aimYaw,SpiderAim.yaw(posX,posZ,aim.getPositionVector()),24);
        }
        stopMoving();elapsed++;dataManager.set(POSE,(phase<<8)|Math.min(255,elapsed));
        switch(phase) {
            case CHARGE:
                if(elapsed>=CHARGE_TICKS) {state(STREAM);playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH,1,.93F);}
                break;
            case STREAM:
                if(elapsed%2==1) spit();
                if(elapsed>=STREAM_TICKS) state(RECOVER);
                break;
            case RECOVER:
                if(elapsed>=RECOVER_TICKS) {
                    cooldown=12;state(0);
                    if(aim!=null && aim.world==world && targetable(aim)) flank(aim);
                    aim=null;
                }
                break;
            case FUSE:
                if(elapsed==13) playSound(SoundEvents.BLOCK_GLASS_HIT,1,.63F);
                if(elapsed>=FUSE_TICKS) {
                    state(BURST);playSound(SoundEvents.BLOCK_GLASS_BREAK,1.3F,.72F);
                    detonate();
                }
                break;
            case BURST:
                if(elapsed>=BURST_TICKS) {
                    EntityPlayerMP player=burstCredit==null?null:world.getMinecraftServer().getPlayerList().getPlayerByUUID(burstCredit);
                    super.attackEntityFrom(player!=null && player.world==world?DamageSource.causePlayerDamage(player):DamageSource.GENERIC,1000F);
                }
                break;
            default: state(0);
        }
    }
    private void retreat(EntityLivingBase p) {
        Vec3d away=new Vec3d(posX-p.posX,0,posZ-p.posZ).normalize();
        if(away.lengthSquared()<.1) away=new Vec3d(1,0,0);
        for(int turn:new int[]{0,1,-1,2,-2}) {
            double t=turn*.61,x=away.x*Math.cos(t)-away.z*Math.sin(t),z=away.x*Math.sin(t)+away.z*Math.cos(t);
            BlockPos point=new BlockPos(posX+x*5,posY+.15,posZ+z*5);
            if(world.isBlockLoaded(point) && ServantAi.safeGround((WorldServer)world,point) &&
                    getNavigator().tryMoveToXYZ(point.getX()+.5,point.getY(),point.getZ()+.5,SpiderMovement.WALK)) return;
        }
        if(cooldown==0 && canEntityBeSeen(p) && onGround && getDistanceSq(p)>4) lock(p);
    }

    private void flank(EntityLivingBase p) {
        Vec3d toward=p.getPositionVector().subtract(getPositionVector()).normalize();
        int first=rand.nextBoolean()?1:-1;
        for(int sign:new int[]{first,-first}) {
            BlockPos pos=new BlockPos(posX+toward.z*3.4*sign,posY+.15,posZ-toward.x*3.4*sign);
            if(world.isBlockLoaded(pos) && ServantAi.safeGround((WorldServer)world,pos)
                    && getNavigator().tryMoveToXYZ(pos.getX()+.5,pos.getY(),pos.getZ()+.5,SpiderMovement.WALK)) {
                sidestepTicks=12;
                return;
            }
        }
    }
    private void arm() {
        aimYaw=renderYawOffset;state(FUSE);playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH,1.2F,.56F);
    }
    private void spit() {
        if(aim==null || !targetable(aim) || aim.world!=world || getDistanceSq(aim)>17*17) return;
        double yaw=Math.toRadians(aimYaw);
        Vec3d body=getPositionVector().addVector(0,.43,0);
        Vec3d start=body.addVector(-Math.sin(yaw)*.73,0,Math.cos(yaw)*.73);
        if(world.rayTraceBlocks(body,start,false,true,false)!=null) return;
        int flight=Math.max(4,Math.min(10,(int)Math.ceil(start.distanceTo(aim.getPositionVector())*.67)));
        Vec3d target=SpiderAim.target(start,aim,Math.min(8,flight-1),.52);
        drops.add(new Drop(world,start,launchVelocity(start,target,flight),aim));
    }
    private void tickDrops() {
        for(Iterator<Drop> it=drops.iterator();it.hasNext();) {
            Drop d=it.next();Vec3d a=d.at(d.age),b=d.at(++d.age);
            if(!world.isBlockLoaded(new BlockPos(b))) {SpiderAttackVisual.finish(d.visual);it.remove();continue;}
            RayTraceResult wall=world.rayTraceBlocks(a,b,false,true,false);
            if(wall!=null) b=wall.hitVec;
            EntityLivingBase target=null;double nearest=Double.POSITIVE_INFINITY;Vec3d end=b;
            for(EntityLivingBase p:world.getEntitiesWithinAABB(EntityLivingBase.class,
                    new AxisAlignedBB(a.x,a.y,a.z,b.x,b.y,b.z).grow(.30),
                    e->SpiderCombat.targetable(this,e) || e==d.committed && DungeonRetaliation.legal(this,e))) {
                AxisAlignedBB box=p.getEntityBoundingBox().grow(.095);
                RayTraceResult hit=box.calculateIntercept(a,b);
                Vec3d at=box.contains(a)?a:hit==null?null:hit.hitVec;
                if(at!=null && a.squareDistanceTo(at)<nearest) {nearest=a.squareDistanceTo(at);target=p;end=at;}
            }
            if(target!=null) target.attackEntityFrom(DamageSource.causeMobDamage(this).setProjectile(),4F);
            if(target!=null || wall!=null || d.age>=DROP_TICKS) {
                if(target!=null || wall!=null)
                    SpiderAttackVisual.burst(world,SpiderAttackVisual.Shape.ACID_SPLASH,end,7);
                SpiderAttackVisual.finish(d.visual);it.remove();
            } else SpiderAttackVisual.follow(d.visual,b);
        }
    }
    private List<EntityLivingBase> players(Vec3d from,Vec3d to,double pad) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class,new AxisAlignedBB(from.x,from.y,from.z,to.x,to.y,to.z).grow(pad),e->SpiderCombat.targetable(this,e));
    }
    private void detonate() {
        Vec3d center=new Vec3d(posX,posY+.22,posZ);
        SpiderAttackVisual.burst(world,SpiderAttackVisual.Shape.ACID_SPLASH,center.addVector(0,.48,0),10);
        for(int i=0;i<8;i++) {
            double angle=i*Math.PI/4;
            Vec3d offset=new Vec3d(Math.cos(angle),0,Math.sin(angle));
            Vec3d edge=center.add(offset.scale(RADIUS*.84));
            if(world.rayTraceBlocks(center,edge,false,true,false)==null) {
                SpiderAttackVisual.launch(world,SpiderAttackVisual.Shape.ACID_SPLASH,center.add(offset.scale(.65)),
                        offset.scale(.26).addVector(0,.16,0),.052,7);
            }
        }
        for(EntityLivingBase p:players(center,center,RADIUS+.3)) {
            if(Math.abs(p.posY-posY)>1.55 || Math.hypot(p.posX-posX,p.posZ-posZ)>RADIUS) continue;
            if(world.rayTraceBlocks(center,p.getPositionVector().addVector(0,.25,0),false,true,false)==null)
                p.attackEntityFrom(DamageSource.causeMobDamage(this),6F);
        }
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        if(world.isRemote || source==DamageSource.OUT_OF_WORLD) return super.attackEntityFrom(source,amount);
        if(phase==FUSE || phase==BURST) return false;
        boolean landed=super.attackEntityFrom(source,Math.min(amount,Math.max(0,getHealth()-1F)));
        if(landed && isEntityAlive() && critical(getHealth(),getMaxHealth())) {
            if(source.getTrueSource() instanceof EntityPlayerMP) burstCredit=source.getTrueSource().getUniqueID();
            arm();
        }
        return landed;
    }
    @Override public boolean canBeCollidedWith() {return (pose()>>>8)!=BURST && super.canBeCollidedWith();}
    @Override public boolean canBePushed() {return (pose()>>>8)<FUSE && super.canBePushed();}
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if(phase==FUSE || phase==BURST) {
            tag.setInteger("AcidPhase",phase);tag.setInteger("AcidAge",elapsed);
            if(burstCredit!=null) tag.setUniqueId("AcidCredit",burstCredit);
        }
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        SpiderMovement.migrateBaseSpeed(this,.27);
        int saved=tag.getInteger("AcidPhase");
        burstCredit=tag.hasUniqueId("AcidCredit")?tag.getUniqueId("AcidCredit"):null;
        if(saved==FUSE || saved==BURST) {phase=saved;elapsed=Math.max(0,Math.min(tag.getInteger("AcidAge"),saved==FUSE?FUSE_TICKS-1:BURST_TICKS-1));aimYaw=rotationYaw;dataManager.set(POSE,(phase<<8)|elapsed);}
    }
}
