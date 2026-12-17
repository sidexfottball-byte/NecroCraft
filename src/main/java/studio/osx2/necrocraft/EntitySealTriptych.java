package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/** A moving altar with two separately damageable, structural wings. Never a boss. */
public final class EntitySealTriptych extends EntitySealWarden {
    public static final int PLATE_HP = 12, IMPACT = 20, OPEN_UNTIL = 39;
    public static final double LANE_INNER = .95, LANE_OUTER = 4.15, HALF_DEPTH = .73;
    private static final DataParameter<Integer> LEFT = EntityDataManager.createKey(EntitySealTriptych.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> RIGHT = EntityDataManager.createKey(EntitySealTriptych.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> LEFT_FALL = EntityDataManager.createKey(EntitySealTriptych.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> RIGHT_FALL = EntityDataManager.createKey(EntitySealTriptych.class,DataSerializers.VARINT);
    private final long[] lastHit = {-100,-100};

    public EntitySealTriptych(World world) {
        super(world);
        setSize(1.42f,2.38f);
        experienceValue = 9;
    }
    @Override protected void entityInit(){
        super.entityInit();
        dataManager.register(LEFT,PLATE_HP);dataManager.register(RIGHT,PLATE_HP);
        dataManager.register(LEFT_FALL,0);dataManager.register(RIGHT_FALL,0);
    }
    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(38);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.21);
    }
    public int plateHealth(boolean right){return dataManager.get(right?RIGHT:LEFT);}
    public int falling(boolean right){return dataManager.get(right?RIGHT_FALL:LEFT_FALL);}
    @Override protected double preferredRange(){return 2.45;}
    @Override protected double castRange(){return 4.5;}
    @Override protected int castLength(){return 49;}
    @Override protected int recoveryTicks(){return 27;}
    @Override protected boolean canBegin(EntityLivingBase target){
        return (plateHealth(false)>0||plateHealth(true)>0)&&super.canBegin(target);
    }
    @Override protected void beginCast(EntityLivingBase target){}
    @Override public void onLivingUpdate(){
        super.onLivingUpdate();
        if(world.isRemote)return;
        for(DataParameter<Integer> key:java.util.Arrays.asList(LEFT_FALL,RIGHT_FALL)){
            int t=dataManager.get(key);
            if(t>0)dataManager.set(key,t-1);
        }
    }

    private Vec3d rightOf(float yaw){
        double radians=Math.toRadians(yaw);
        return new Vec3d(-Math.cos(radians),0,-Math.sin(radians));
    }
    @Override protected void castAt(int tick,EntityLivingBase lockedTarget){
        if(tick!=IMPACT)return;
        Vec3d center=new Vec3d(posX,posY,posZ), right=rightOf(actionYaw()), f=forward();
        for(EntityLivingBase target:foes(5)){
            Vec3d d=target.getPositionVector().subtract(center);
            if(d.y < -.65||d.y>1.3)continue;
            double x=d.dotProduct(right), z=d.dotProduct(f), ax=Math.abs(x);
            boolean rightSide=x>0;
            if(ax<LANE_INNER||ax>LANE_OUTER||Math.abs(z)>HALF_DEPTH||plateHealth(rightSide)==0)continue;
            Vec3d from=center.addVector(0, .64,0), to=new Vec3d(target.posX,target.posY+.62,target.posZ);
            if(clearRay(from,to))strike(target,6f);
        }
    }

    private boolean friendlySource(Entity actor){
        if(actor==this)return true;
        UUID mine=Servants.ownerOf(this);
        if(mine==null||actor==null)return false;
        UUID theirs=Servants.ownerOf(actor);
        return mine.equals(actor.getUniqueID())||mine.equals(theirs)
            ||actor instanceof EntityMercenary&&mine.equals(((EntityMercenary)actor).leader());
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        if(amount<=0||isEntityInvulnerable(source))return false;
        Entity actor=source.getTrueSource();
        if(friendlySource(actor))return false;
        if(world.isRemote||source==DamageSource.OUT_OF_WORLD||plateHealth(false)==0&&plateHealth(true)==0)
            return super.attackEntityFrom(source,amount);
        // Prefer a broad lateral position. From front an aimed strike or an NPC also chips a plate.
        if(actor==null||MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(this,source,amount)))return false;
        Vec3d right=rightOf(actionTick()>0?actionYaw():renderYawOffset);
        Vec3d center=getPositionVector(), delta=actor.getPositionVector().subtract(center);
        double lateral=delta.dotProduct(right);
        Entity projectile=source.getImmediateSource();
        if(projectile!=null&&projectile!=actor)
            lateral=projectile.getPositionVector().subtract(center).dotProduct(right);
        else if(Math.abs(lateral)<.70&&actor instanceof EntityPlayer){
            Vec3d look=actor.getLookVec();
            double ahead=Math.max(0,Math.min(4,-delta.dotProduct(look)));
            lateral=delta.add(look.scale(ahead)).dotProduct(right);
        }
        boolean broad=Math.abs(lateral)>=.34;
        boolean chosenRight=broad?lateral>0:nearestIntact(lateral);
        if(plateHealth(chosenRight)==0){
            // A companion without a flank AI keeps making slow progress from that side.
            if(actor instanceof EntityPlayer||plateHealth(!chosenRight)==0)return false;
            chosenRight=!chosenRight;
            broad=false;
        }
        int idx=chosenRight?1:0;
        long now=world.getTotalWorldTime();
        if(now-lastHit[idx]<5)return false;
        lastHit[idx]=now;
        int reduction=Math.max(1,Math.min(PLATE_HP,(int)Math.ceil(amount*(broad?1:.40))));
        DataParameter<Integer> key=chosenRight?RIGHT:LEFT;
        int remaining=Math.max(0,plateHealth(chosenRight)-reduction);
        dataManager.set(key,remaining);
        if(remaining==0){
            dataManager.set(chosenRight?RIGHT_FALL:LEFT_FALL,18);
            NecromancerSounds.play(world,getPosition(),"landing",.63f,.83f);
            if(actor instanceof EntityPlayer){
                String part=plateHealth(!chosenRight)==0?"core":chosenRight?"right":"left";
                ((EntityPlayer)actor).sendStatusMessage(new TextComponentTranslation("necrocraft.spire.sentinels.triptych."+part),true);
            }
        }else NecromancerSounds.play(world,getPosition(),"flight_step",.36f,.72f);
        if(actor instanceof EntityLivingBase)setRevengeTarget((EntityLivingBase)actor);
        DungeonRetaliation.remember(this,source);
        // Plate hits are real orders for combat shadows but not fake damage to the core.
        if(actor instanceof EntityPlayerMP&&ServantAi.isAttackable(this))
            SquadCombat.struck((EntityPlayerMP)actor,this,ParrotSkills.consumeOrder((EntityPlayerMP)actor));
        return true;
    }
    private boolean nearestIntact(double lateral){
        if(plateHealth(false)==0)return true;
        if(plateHealth(true)==0)return false;
        if(Math.abs(lateral)>.035)return lateral>0;
        return plateHealth(true)<plateHealth(false);
    }
    @Override public void writeEntityToNBT(NBTTagCompound n){
        super.writeEntityToNBT(n);
        n.setInteger("LeftSealPlate",plateHealth(false));n.setInteger("RightSealPlate",plateHealth(true));
    }
    @Override public void readEntityFromNBT(NBTTagCompound n){
        super.readEntityFromNBT(n);
        if(n.hasKey("LeftSealPlate",99))dataManager.set(LEFT,Math.max(0,Math.min(PLATE_HP,n.getInteger("LeftSealPlate"))));
        if(n.hasKey("RightSealPlate",99))dataManager.set(RIGHT,Math.max(0,Math.min(PLATE_HP,n.getInteger("RightSealPlate"))));
    }
}
