package studio.osx2.necrocraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class HookSpiderShot extends Entity {
    static final double SPEED=1.65;
    public static final long ESCAPE_INPUT = 1L << 61;
    static final int ESCAPE_TICKS = 52;
    private static final int ESCAPE_PRESSES = 10;
    private static final Map<EntityPlayerMP, HookSpiderShot> TETHERED = new WeakHashMap<>();
    private static long nextEscapeId;
    public static final int FLIGHT=0, LATCHED=1, BACK=2;
    private static final DataParameter<Integer> OWNER=EntityDataManager.createKey(HookSpiderShot.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> TARGET=EntityDataManager.createKey(HookSpiderShot.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> MODE=EntityDataManager.createKey(HookSpiderShot.class,DataSerializers.VARINT);
    private int modeTick;
    private EntityPlayerMP rider;
    private long escapeId, lastPress = Long.MIN_VALUE;
    private int presses;

    public HookSpiderShot(World world) {
        super(world);
        setSize(.32F,.32F);
        setNoGravity(true);
        ignoreFrustumCheck=true;
    }

    HookSpiderShot(EntityHookSpider owner,Vec3d start,Vec3d course) {
        this(owner.world);
        setPosition(start.x,start.y,start.z);
        dataManager.set(OWNER,owner.getEntityId());
        motionX=course.x*SPEED;
        motionY=course.y*SPEED;
        motionZ=course.z*SPEED;
    }

    @Override protected void entityInit() {
        dataManager.register(OWNER,-1);
        dataManager.register(TARGET,-1);
        dataManager.register(MODE,FLIGHT);
    }

    public EntityHookSpider owner() {
        Entity entity=world.getEntityByID(dataManager.get(OWNER));
        return entity instanceof EntityHookSpider?(EntityHookSpider)entity:null;
    }

    public EntityLivingBase hooked() {
        Entity entity=world.getEntityByID(dataManager.get(TARGET));
        return entity instanceof EntityLivingBase?(EntityLivingBase)entity:null;
    }

    public int mode() {return dataManager.get(MODE);}

    public static Vec3d anchor(EntityLivingBase target,float partial) {
        return new Vec3d(target.lastTickPosX+(target.posX-target.lastTickPosX)*partial,
                target.lastTickPosY+(target.posY-target.lastTickPosY)*partial+target.height*.55,
                target.lastTickPosZ+(target.posZ-target.lastTickPosZ)*partial);
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        EntityHookSpider owner=owner();
        if (owner==null || !owner.isEntityAlive() || ticksExisted>ESCAPE_TICKS+24) {setDead();return;}
        modeTick++;
        if (mode()==FLIGHT) fly(owner);
        else if (mode()==LATCHED) pull(owner);
        else retract(owner);
    }

    private void fly(EntityHookSpider owner) {
        Vec3d a=getPositionVector(), b=a.addVector(motionX,motionY,motionZ);
        if (!world.isBlockLoaded(new BlockPos(b),false) || modeTick>9) {back(owner);return;}
        RayTraceResult wall=world.rayTraceBlocks(a,b,false,true,false);
        if (wall!=null) b=wall.hitVec;
        AxisAlignedBB envelope=new AxisAlignedBB(a.x,a.y,a.z,b.x,b.y,b.z).grow(.36);
        EntityLivingBase first=null;
        double distance=a.squareDistanceTo(b);
        for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class,envelope,
                e->e!=owner && SpiderCombat.targetable(e) && e.isNonBoss() && !(e instanceof EntitySpiderQueen))) {
            AxisAlignedBB hitbox=victim.getEntityBoundingBox().grow(.135);
            RayTraceResult hit=hitbox.calculateIntercept(a,b);
            Vec3d hitPoint=hitbox.contains(a)?a:hit==null?null:hit.hitVec;
            if (hitPoint!=null && a.squareDistanceTo(hitPoint)<distance) {
                first=victim;
                distance=a.squareDistanceTo(hitPoint);
            }
        }
        if (first!=null && !first.isRiding() && (!(first instanceof EntityPlayerMP)
                || QueenGrapple.harpoonAvailable((EntityPlayerMP)first) && !TETHERED.containsKey(first))) {
            first.attackEntityFrom(DamageSource.causeMobDamage(owner).setProjectile(),2F);
            dataManager.set(TARGET,first.getEntityId());
            dataManager.set(MODE,LATCHED);
            modeTick=0;
            setPoint(anchor(first,1));
            GreySpiderImpact.emit(world,GreySpiderImpact.Style.HOOK_HIT,getPositionVector(),
                    new Vec3d(motionX,motionY,motionZ));
            owner.attached(this,first);
            if (first instanceof EntityPlayerMP) beginEscape((EntityPlayerMP)first);
        } else {
            // Keep the head in front of the struck block before starting the return.
            setPoint(wall!=null?b.subtract(new Vec3d(motionX,motionY,motionZ).normalize().scale(.09)):b);
            if (wall!=null || first!=null) {
                playSound(SoundEvents.BLOCK_STONE_HIT,.77F,.82F);
                GreySpiderImpact.emit(world,GreySpiderImpact.Style.HOOK_WALL,getPositionVector(),
                        new Vec3d(-motionX,-motionY,-motionZ));
                back(owner);
            }
        }
    }

    private void pull(EntityHookSpider owner) {
        EntityLivingBase target=hooked();
        if (!SpiderCombat.targetable(target) || target.isRiding() || modeTick>=(rider==null?14:ESCAPE_TICKS)
                || target.getDistanceSq(owner)>16*16
                || target instanceof EntityPlayerMP && !QueenGrapple.harpoonAvailable((EntityPlayerMP)target)) {
            back(owner);
            return;
        }
        Vec3d head=anchor(target,1);
        Vec3d tip=owner.muzzle(1);
        Vec3d tether=tip.subtract(head);
        double reach=Math.hypot(tether.x,tether.z);
        if (world.rayTraceBlocks(head,tip,false,true,false)!=null) {back(owner);return;}
        setPoint(head);
        if (rider != null && modeTick % 4 == 0) sendEscape();
        if (reach<=1.55) {
            if (rider==null) back(owner);
            return;
        }
        if (modeTick<(rider==null?2:6) || (modeTick&1)!=0) return;
        double limit = rider == null ? .68 : modeTick < 24 ? .22 : .54;
        double power=MathHelper.clamp((reach-1.55)*.17,.16,limit);
        double x=tether.x/reach*power;
        double z=tether.z/reach*power;
        if (!world.getCollisionBoxes(target,target.getEntityBoundingBox().offset(x*.65,.08,z*.65)).isEmpty()) {
            back(owner);
            return;
        }
        target.motionX=target.motionX*.32+x;
        target.motionY=Math.min(.38,Math.max(.06,target.motionY)+MathHelper.clamp(tether.y*.13,0,.24));
        target.motionZ=target.motionZ*.32+z;
        if (target instanceof EntityPlayerMP) {
            ((EntityPlayerMP)target).connection.sendPacket(new SPacketEntityVelocity(target));
            target.velocityChanged=false;
        } else target.velocityChanged=true;
    }

    private void retract(EntityHookSpider owner) {
        Vec3d mouth=owner.muzzle(1);
        Vec3d delta=mouth.subtract(getPositionVector());
        double speed=Math.min(2.0,.62+modeTick*.26);
        if (delta.lengthSquared()<=speed*speed) {
            owner.returned(this);
            setDead();
            return;
        }
        setPoint(getPositionVector().add(delta.normalize().scale(speed)));
    }

    private void setPoint(Vec3d point) {setPosition(point.x,point.y,point.z);}

    private void beginEscape(EntityPlayerMP player) {
        rider = player;
        escapeId = ESCAPE_INPUT | ++nextEscapeId;
        TETHERED.put(player, this);
        sendEscape();
    }

    public static boolean isEscapeInput(long id) { return id > 0 && (id & ESCAPE_INPUT) != 0; }

    static void clickEscape(EntityPlayerMP player, long id) {
        HookSpiderShot shot = TETHERED.get(player);
        if (shot == null || shot.isDead || shot.escapeId != id || shot.mode() != LATCHED || shot.world != player.world
                || !player.isEntityAlive() || shot.modeTick >= ESCAPE_TICKS) return;
        long now = player.world.getTotalWorldTime();
        if (shot.lastPress == now) return;
        shot.lastPress = now;
        shot.presses++;
        shot.sendEscape();
        if (shot.presses >= ESCAPE_PRESSES) {
            EntityHookSpider owner = shot.owner();
            if (owner == null) shot.setDead();
            else shot.back(owner);
        }
    }

    private void sendEscape() {
        if (rider.connection != null)
            BestiaryProgressNetwork.sendQueenGrip(rider, escapeId, presses * 100 / ESCAPE_PRESSES,
                    ESCAPE_TICKS - modeTick, lastPress >= world.getTotalWorldTime() - 6);
    }

    private void endEscape() {
        if (rider == null) return;
        TETHERED.remove(rider, this);
        if (rider.connection != null) BestiaryProgressNetwork.sendQueenGrip(rider, escapeId, 0, -1, false);
        rider = null;
    }

    @Override public void setDead() {
        if (!world.isRemote) endEscape();
        super.setDead();
    }

    private void back(EntityHookSpider owner) {
        endEscape();
        dataManager.set(TARGET,-1);
        dataManager.set(MODE,BACK);
        modeTick=0;
        owner.releasing(this);
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound tag) {return false;}
    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}
    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
