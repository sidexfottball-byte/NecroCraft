package studio.osx2.necrocraft;

import java.util.*;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.*;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.*;

/** One room-local encounter. No client timers, edits to puzzle blocks or forced camera movement. */
public class EntityVoidGuardian extends EntityMob {
    private static final DataParameter<Integer> TYPE = EntityDataManager.createKey(EntityVoidGuardian.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> POSE = EntityDataManager.createKey(EntityVoidGuardian.class, DataSerializers.VARINT);
    private static final int[] WIDTH={20,29,31,27,32}, DEPTH={16,20,21,21,24};
    private static final int[] LIFE={30,34,38,38,42};
    private static final int[] BX={-10,0,10}, BZ={4,9,4};
    private BlockPos center;
    private EnumFacing facing=EnumFacing.SOUTH;
    private int slot;
    private boolean bound;
    private float heading;
    static int lane(int i){return (i%2==0?1:-1)*((i+1)/2);}
    int lane(){return lane(slot);}
    private float previousTurn,turn;
    private boolean turnReady;
    public float smoothTurn(float partial){return turnReady?previousTurn+(turn-previousTurn)*partial:rotationYaw;}
    private void updateTurn(){
        if(!turnReady){turn=rotationYaw;turnReady=true;}
        previousTurn=turn;
        float delta=MathHelper.wrapDegrees(rotationYaw-turn);
        turn+=MathHelper.clamp(delta*.46f,-26f,26f);
    }
    private final Set<UUID> struck=new HashSet<>();
    public int phaseTicks,cycle,extraA,extraB;
    public double aimX,aimY,aimZ;
    public transient VoidGuardianLate.Path path;
    public byte[] recording=new byte[0];

    public EntityVoidGuardian(World w){
        super(w);
        setSize(1.8f,1.35f);
        setNoGravity(true);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }
    @Override protected void entityInit(){
        super.entityInit();
        dataManager.register(TYPE,0);
        dataManager.register(POSE,0);
    }
    @Override protected void initEntityAI(){}
    @Override protected boolean canDespawn(){return !bound;}
    @Override public boolean canBePushed(){return false;}
    @Override public void applyEntityCollision(net.minecraft.entity.Entity other){}
    @Override public boolean attackEntityAsMob(net.minecraft.entity.Entity target){return false;}
    @Override public net.minecraft.util.text.ITextComponent getDisplayName(){
        if(hasCustomName())return super.getDisplayName();
        return new TextComponentTranslation("necrocraft.void.guard."+VoidGuardianEncounter.NAMES[getVariant()]);
    }
    public int getVariant(){return dataManager.get(TYPE);}
    public int getPose(){return dataManager.get(POSE);}
    public void setPose(int value){
        if(value!=getPose()){
            dataManager.set(POSE,value);
            phaseTicks=0;
            struck.clear();
        }
    }
    public BlockPos getArenaCenter(){return center==null?getPosition().down():center;}
    public EnumFacing getArenaFacing(){return facing;}
    public BlockPos local(int right,int up,int forward){
        return getArenaCenter().offset(facing.rotateY(),right).up(up).offset(facing,forward);
    }
    private double axis(double x,double z,EnumFacing dir){
        BlockPos c=getArenaCenter();
        return (x-c.getX()-.5)*dir.getFrontOffsetX()+(z-c.getZ()-.5)*dir.getFrontOffsetZ();
    }
    public void moveToLocal(double right,double up,double forward){
        BlockPos c=getArenaCenter();
        EnumFacing r=facing.rotateY();
        setPosition(c.getX()+.5+right*r.getFrontOffsetX()+forward*facing.getFrontOffsetX(),
            c.getY()+up,c.getZ()+.5+right*r.getFrontOffsetZ()+forward*facing.getFrontOffsetZ());
    }
    public void setup(int variant,BlockPos origin,EnumFacing dir,int order){
        int v=MathHelper.clamp(variant,0,4);
        dataManager.set(TYPE,v);
        center=origin.toImmutable();
        facing=dir.getAxis().isHorizontal()?dir:EnumFacing.SOUTH;
        slot=MathHelper.clamp(order,0,20);
        bound=true;
        enablePersistence();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(LIFE[v]);
        setHealth(getMaxHealth());
        phaseTicks=-slot*18;
        heading=rotationYaw;
    }
    public void setRecording(byte[] track,int length){
        recording=track==null?new byte[0]:Arrays.copyOf(track,MathHelper.clamp(length,0,Math.min(300,track.length)));
    }
    @Override public void writeEntityToNBT(NBTTagCompound n){
        super.writeEntityToNBT(n);
        n.setInteger("Variant",getVariant()); n.setBoolean("RoomGuard",bound);
        if(center!=null)n.setLong("ArenaCenter",center.toLong());
        n.setInteger("ArenaFace",facing.getHorizontalIndex());
        n.setInteger("Slot",slot); n.setInteger("Cycle",cycle);
        n.setByteArray("Recording",recording);
    }
    @Override public void readEntityFromNBT(NBTTagCompound n){
        super.readEntityFromNBT(n);
        dataManager.set(TYPE,MathHelper.clamp(n.getInteger("Variant"),0,4));
        bound=n.getBoolean("RoomGuard")&&n.hasKey("ArenaCenter");
        if(n.hasKey("ArenaCenter"))center=BlockPos.fromLong(n.getLong("ArenaCenter"));
        facing=EnumFacing.getHorizontal(n.getInteger("ArenaFace")&3);
        slot=MathHelper.clamp(n.getInteger("Slot"),0,20); cycle=n.getInteger("Cycle");
        setRecording(n.getByteArray("Recording"),300);
        // Never resume an untelegraphed impact or a stale player route on chunk load.
        setPose(0); phaseTicks=-18*slot; heading=rotationYaw;
    }
    @javax.annotation.Nullable
    java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> retaliationRoom(){
        return bound && world instanceof WorldServer && QueenDungeons.tracksVoidGuardian((WorldServer)world,this)
                ? this::inRoom : null;
    }
    private boolean eligible(EntityPlayerMP p){
        return p.isEntityAlive() && !p.isSpectator() && !p.isCreative() && inRoom(p);
    }
    private boolean inRoom(net.minecraft.entity.EntityLivingBase p){
        int v=getVariant();
        return p.world==world && Math.abs(axis(p.posX,p.posZ,facing.rotateY()))<WIDTH[v]+.5
            && Math.abs(axis(p.posX,p.posZ,facing))<DEPTH[v]+.5
            && p.posY>=getArenaCenter().getY()-1 && p.posY<getArenaCenter().getY()+23;
    }
    public List<EntityPlayerMP> players(){
        List<EntityPlayerMP> out=new ArrayList<>();
        for(EntityPlayer p:world.playerEntities) if(p instanceof EntityPlayerMP && eligible((EntityPlayerMP)p))out.add((EntityPlayerMP)p);
        return out;
    }
    private void aim(double dx,double dz){
        if(dx*dx+dz*dz>.001)heading=(float)Math.toDegrees(Math.atan2(-dx,dz));
    }
    private void inform(EntityPlayerMP p,String key){
        p.sendStatusMessage(new TextComponentTranslation("necrocraft.guard."+key),true);
    }
    private void cue(SoundEvent event,float pitch){
        world.playSound(null,posX,posY,posZ,event,SoundCategory.HOSTILE,1.1f,pitch);
    }
    private void hurt(EntityPlayerMP p,float amount){
        if(struck.add(p.getUniqueID()))p.attackEntityFrom(DamageSource.causeMobDamage(this),amount);
    }
    private void expose(){
        setPose(3);
        cue(SoundEvents.BLOCK_ANVIL_LAND,1.6f);
        VoidGuardianFx.emit((WorldServer)world,6,posX,posY+.75,posZ,22,.55);
    }
    @Override public void onLivingUpdate(){
        super.onLivingUpdate();
        if(world.isRemote){updateTurn();return;}
        if(!isEntityAlive()||isAIDisabled())return;
        if(center==null){
            facing=getHorizontalFacing();center=getPosition().down();
            if(getVariant()==1)center=center.offset(facing.rotateY(),10);
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(LIFE[getVariant()]);
            if(getHealth()==20)setHealth(getMaxHealth());
        }
        motionX=motionY=motionZ=0;
        List<EntityPlayerMP> party=players();
        if(party.isEmpty())return;
        EntityPlayerMP target=party.get(0);
        for(EntityPlayerMP p:party)if(getDistanceSq(p)<getDistanceSq(target))target=p;
        if(getPose()==0 && getVariant()==2) {
            net.minecraft.entity.EntityLivingBase recent=DungeonRetaliation.recent(this,p->party.contains(p));
            if(recent instanceof EntityPlayerMP)target=(EntityPlayerMP)recent;
        }
        if(getPose()==0&&getVariant()<3)aim(target.posX-posX,target.posZ-posZ);
        rotationYaw=rotationYawHead=renderYawOffset=heading;
        phaseTicks++;
        if(phaseTicks<0)return;
        int v=getVariant();
        if(v>=3){VoidGuardianLate.tick(this,target);return;}
        if(getPose()==3){
            if(phaseTicks>=(v==0?130:v==1?65:55)){cycle++;setPose(0);}
        }else if(v==0)bell(party);
        else if(v==1)skate(target,party);
        else masks(target,party);
        rotationYaw=rotationYawHead=renderYawOffset=heading;
    }

    private double bellDistance(int i){
        BlockPos b=local(BX[i],1,BZ[i]);
        return Math.hypot(b.getX()+.5-posX,b.getZ()+.5-posZ);
    }
    private boolean lit(int i){return getPose()==2 && extraA==0 && phaseTicks*.32>=bellDistance(i);}
    private void bell(List<EntityPlayerMP> party){
        if(getPose()==0){
            if(phaseTicks>=12){extraA=0;setPose(1);cue(SoundEvents.BLOCK_NOTE_BELL,.6f);}
            return;
        }
        if(getPose()==1){
            VoidGuardianFx.emit((WorldServer)world,0,posX,posY+1,posZ,2,.3);
            if(phaseTicks>=22){setPose(2);cue(SoundEvents.BLOCK_NOTE_BELL,.95f);}
            return;
        }
        if(extraA>0){
            BlockPos b=local(BX[extraA-1],2,BZ[extraA-1]);
            double s=Math.min(1,phaseTicks/14.);
            VoidGuardianFx.emit((WorldServer)world,1,posX+(b.getX()+.5-posX)*(1-s),posY+.6+1-s,posZ+(b.getZ()+.5-posZ)*(1-s),6,.22);
            if(s>=1){extraA=0;expose();}
            return;
        }
        double r=phaseTicks*.32;
        if(r<=24){
            if((phaseTicks&1)==0){
                int steps=Math.min(64,12+(int)(r*4));
                for(int i=0;i<steps;i++){
                    double a=Math.PI*2*(i+.33*(phaseTicks%6))/steps;
                    VoidGuardianFx.emit((WorldServer)world,0,posX+r*Math.cos(a),posY+.15,posZ+r*Math.sin(a),1,.025);
                }
            }
            for(EntityPlayerMP p:party)if(Math.abs(Math.hypot(p.posX-posX,p.posZ-posZ)-r)<.4 && p.posY<posY+.52)hurt(p,5);
        }
        for(int i=0;i<3;i++)if(lit(i)){
            BlockPos b=local(BX[i],2,BZ[i]);
            if(phaseTicks%3==0)VoidGuardianFx.emit((WorldServer)world,1,b.getX()+.5,b.getY()+.25,b.getZ()+.5,6,.45);
            if(phaseTicks==(int)Math.ceil(bellDistance(i)/.32))
                world.playSound(null,b,SoundEvents.BLOCK_NOTE_BELL,SoundCategory.HOSTILE,1f,1.2f+.18f*i);
        }
        if(phaseTicks>=128){cycle++;setPose(0);}
    }
    public boolean interactProp(EntityPlayerMP p,BlockPos pos){
        if(world.isRemote||!isEntityAlive()||!eligible(p)||p.getDistanceSqToCenter(pos)>49)return false;
        if(getVariant()>=3)return VoidGuardianLate.interact(this,p,pos);
        if(getVariant()!=0)return false;
        for(int i=0;i<3;i++){
            BlockPos b=local(BX[i],2,BZ[i]);
            int dy=pos.getY()-b.getY();
            if(Math.abs(pos.getX()-b.getX())>1||Math.abs(pos.getZ()-b.getZ())>1||dy<0||dy>3)continue;
            if(!lit(i))return false;
            extraA=i+1;phaseTicks=0;
            inform(p,"return");
            cue(SoundEvents.BLOCK_NOTE_BELL,1.85f);
            return true;
        }
        return false;
    }
    // The shallow current runs along the aqueduct. Tracking stops before the dash:
    // bait onto the bank, then sidestep; just waiting in the lane never exposes it.
    private void skate(EntityPlayerMP target,List<EntityPlayerMP> party){
        EnumFacing right=facing.rotateY();
        double x=axis(posX,posZ,right),z=axis(posX,posZ,facing);
        double tx=axis(target.posX,target.posZ,right),tz=axis(target.posX,target.posZ,facing);
        if(getPose()==0){
            double home=MathHelper.clamp(-10-x,-.26,.26);
            double swim=MathHelper.clamp(MathHelper.clamp(tz+lane()*2.2,-10,10)-z,-.28,.28);
            moveToLocal(x+home,1,z+swim);
            if(phaseTicks>=17&&Math.abs(x+10)<.2){
                setPose(1);cue(SoundEvents.ENTITY_BOAT_PADDLE_WATER,.8f);
            }
            return;
        }
        if(getPose()==1){
            if(phaseTicks<=12){
                double dx=tx-x,dz=tz-z,scale=7/Math.max(.05,Math.hypot(dx,dz));
                if(Math.abs(dx)+Math.abs(dz)<.05){dz=1;scale=7;}
                aimX=MathHelper.clamp(x+dx*scale,-12,-8);
                aimZ=MathHelper.clamp(z+dz*scale,-11,11);
                aim((aimX-x)*right.getFrontOffsetX()+(aimZ-z)*facing.getFrontOffsetX(),
                    (aimX-x)*right.getFrontOffsetZ()+(aimZ-z)*facing.getFrontOffsetZ());
            }
            if(phaseTicks%2==0){
                for(int i=1;i<=9;i++){
                    double a=(aimX-x)*i/9,b=(aimZ-z)*i/9;
                    VoidGuardianFx.emit((WorldServer)world,2,posX+a*right.getFrontOffsetX()+b*facing.getFrontOffsetX(),
                        posY+.17,posZ+a*right.getFrontOffsetZ()+b*facing.getFrontOffsetZ(),2,.04);
                }
            }
            if(phaseTicks>=24){setPose(2);cue(SoundEvents.ENTITY_GENERIC_SPLASH,1.35f);}
            return;
        }
        double remaining=Math.hypot(aimX-x,aimZ-z),s=.74/Math.max(.74,remaining);
        double nx=x+(aimX-x)*s,nz=z+(aimZ-z)*s;
        double beforeX=posX,beforeZ=posZ;
        moveToLocal(nx,1,nz);
        if(!world.getCollisionBoxes(this,getEntityBoundingBox()).isEmpty()){
            setPosition(beforeX,posY,beforeZ);nx=x;remaining=0;
        }
        VoidGuardianFx.emit((WorldServer)world,3,posX,posY+.15,posZ,12,.43);
        for(EntityPlayerMP p:party)if(Math.abs(p.posY-posY)<1.15 && Math.hypot(p.posX-posX,p.posZ-posZ)<1.15)hurt(p,6);
        if(remaining<=.74||phaseTicks>14){
            if(Math.abs(nx+10)>=1.5 && struck.isEmpty())expose();
            else {cycle++;setPose(0);}
        }
    }

    private double alignment(EntityPlayerMP p){
        double dx=p.posX-posX,dz=p.posZ-posZ,r=Math.toRadians(heading);
        return (dz*Math.cos(r)-dx*Math.sin(r))/Math.max(.01,Math.hypot(dx,dz));
    }
    private void masks(EntityPlayerMP target,List<EntityPlayerMP> party){
        if(getPose()==0){
            double d=Math.hypot(target.posX-posX,target.posZ-posZ);
            if(d>3.1 && phaseTicks>0){
                double nx=posX+.20*(target.posX-posX)/d,nz=posZ+.20*(target.posZ-posZ)/d;
                if(world.getCollisionBoxes(this,getEntityBoundingBox().offset(nx-posX,0,nz-posZ)).isEmpty())setPosition(nx,posY,nz);
            }
            if(d<=5.2 && phaseTicks>=13){setPose(1);cue(SoundEvents.ENTITY_SPIDER_AMBIENT,.55f);}
            return;
        }
        double r=Math.toRadians(heading),dx=-Math.sin(r),dz=Math.cos(r);
        if(getPose()==1){
            VoidGuardianFx.emit((WorldServer)world,4,posX+dx*1.1,posY+.86,posZ+dz*1.1,3,.13);
            if(phaseTicks%3==0)for(int sign:new int[]{-1,1})
                VoidGuardianFx.emit((WorldServer)world,5,posX+dz*.95*sign,posY+.64,posZ-dx*.95*sign,2,.08);
            if(phaseTicks>=37){setPose(2);cue(SoundEvents.ENTITY_SPIDER_HURT,.72f);}
            return;
        }
        if(phaseTicks==1){
            for(int i=1;i<=8;i++)VoidGuardianFx.emit((WorldServer)world,5,posX+dx*i*.54,posY+.65,posZ+dz*i*.54,7,.2);
            for(EntityPlayerMP p:party)if(getDistanceSq(p)<22 && alignment(p)>.65 && canEntityBeSeen(p))hurt(p,7.5f);
        }
        if(phaseTicks>=9){cycle++;setPose(0);}
    }

    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        if(source==DamageSource.OUT_OF_WORLD||source.isCreativePlayer())return super.attackEntityFrom(source,amount);
        if(world.isRemote||!isEntityAlive()||amount<=0||!(source.getTrueSource() instanceof EntityPlayerMP))return false;
        EntityPlayerMP p=(EntityPlayerMP)source.getTrueSource();
        if(!eligible(p))return false;
        int v=getVariant();
        if(getPose()==3){
            if(v==3&&!VoidGuardianLate.canHit(this,p))return false;
            return super.attackEntityFrom(source,amount);
        }
        if(v==2&&getPose()==1&&source.getImmediateSource()==p&&getDistanceSq(p)<20 && canEntityBeSeen(p)){
            double dot=alignment(p);
            if(Math.abs(dot)<.64 && Math.hypot(p.posX-posX,p.posZ-posZ)>.45){
                expose();inform(p,"latch");DungeonRetaliation.remember(this,source);return true;
            }
            if(dot<-.76){hurt(p,5);inform(p,"false");return false;}
        }
        // Outside a dungeon there are no physical bells to click.
        if(!bound&&v==0&&lit(1)&&source.getImmediateSource()==p){extraA=2;phaseTicks=0;return true;}
        if(ticksExisted%4==0)VoidGuardianFx.emit((WorldServer)world,6,posX,posY+1,posZ,5,.36);
        return false;
    }
}
