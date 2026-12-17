package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Locks two genuine floor cells, then hits whoever remains on each independent seal. */
public final class EntitySealPress extends EntitySealWarden {
    public static final int IMPACT_ONE=22, IMPACT_TWO=39, OPEN_UNTIL=55;
    public static final double STAMP_RADIUS=.96;
    private static final float DAMAGE=5f;
    private static final DataParameter<BlockPos> FIRST=EntityDataManager.createKey(EntitySealPress.class,DataSerializers.BLOCK_POS);
    private static final DataParameter<BlockPos> SECOND=EntityDataManager.createKey(EntitySealPress.class,DataSerializers.BLOCK_POS);
    private static final DataParameter<Boolean> SET=EntityDataManager.createKey(EntitySealPress.class,DataSerializers.BOOLEAN);

    public EntitySealPress(World world){
        super(world);
        setSize(1.13f,1.43f);
        experienceValue=8;
    }

    @Override protected void entityInit(){
        super.entityInit();
        dataManager.register(FIRST,BlockPos.ORIGIN);
        dataManager.register(SECOND,BlockPos.ORIGIN);
        dataManager.register(SET,false);
    }

    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(34);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.21);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(DAMAGE);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.38);
    }

    @Override protected double preferredRange(){return 4.5;}
    @Override protected double castRange(){return 7.3;}
    @Override protected int castLength(){return 56;}
    @Override protected int recoveryTicks(){return 31;}
    public boolean hasStamps(){return dataManager.get(SET);}
    public BlockPos stampAt(int index){return dataManager.get(index==0?FIRST:SECOND);}

    private static Vec3d center(BlockPos p){
        return new Vec3d(p.getX()+.5,p.getY()+.10,p.getZ()+.5);
    }

    private boolean walkable(BlockPos p){
        if(!world.isBlockLoaded(p,false)||Math.abs(p.getY()-posY)>1.05) return false;
        BlockPos ground=p.down();
        IBlockState floor=world.getBlockState(ground);
        if(floor.getMaterial().isLiquid()||!floor.isSideSolid(world,ground,EnumFacing.UP))return false;
        if(!world.isAirBlock(p)||!world.isAirBlock(p.up()))return false;
        return world.getCollisionBoxes(this,new AxisAlignedBB(p.getX()+.05,p.getY()+.01,p.getZ()+.05,
            p.getX()+.95,p.getY()+1.65,p.getZ()+.95)).isEmpty();
    }

    private boolean placeable(BlockPos p){
        return walkable(p)&&getDistanceSqToCenter(p)<8.9*8.9&&
            clearRay(new Vec3d(posX,posY+.99,posZ),center(p));
    }

    private BlockPos nearest(double xx,double zz,int baseY,BlockPos exclude){
        BlockPos stem=new BlockPos(xx,baseY,zz);
        BlockPos found=null;
        double best=Double.POSITIVE_INFINITY;
        for(int dy:new int[]{0,-1,1})for(int dz=-2;dz<=2;dz++)for(int dx=-2;dx<=2;dx++){
            BlockPos p=stem.add(dx,dy,dz);
            double diffX=p.getX()+.5-xx,diffZ=p.getZ()+.5-zz,score=diffX*diffX+diffZ*diffZ+Math.abs(dy)*2;
            if(score>=best||exclude!=null&&planarDistanceSq(exclude,p)<4.0||!placeable(p))continue;
            best=score;found=p;
        }
        return found;
    }

    private static double planarDistanceSq(BlockPos a,BlockPos b){
        double dx=a.getX()-b.getX(),dz=a.getZ()-b.getZ();
        return dx*dx+dz*dz;
    }

    private BlockPos[] plan(EntityLivingBase target){
        if(target==null)return null;
        int y=Math.min((int)Math.floor(posY+.05)+1,(int)Math.floor(target.posY+.05));
        BlockPos a=nearest(target.posX,target.posZ,y,null);
        if(a==null)return null;
        double dx=target.posX-posX,dz=target.posZ-posZ,len=Math.max(.001,Math.hypot(dx,dz));
        if(len<.08){dx=0;dz=1;len=1;}
        double side=(getEntityId()&1)==0?1:-1;
        double sx=dz/len*2.45*side,sz=-dx/len*2.45*side;
        BlockPos b=nearest(a.getX()+.5+sx,a.getZ()+.5+sz,a.getY(),a);
        if(b==null)b=nearest(a.getX()+.5-sx,a.getZ()+.5-sz,a.getY(),a);
        return b==null?null:new BlockPos[]{a,b};
    }

    @Override protected boolean canBegin(EntityLivingBase target){
        return super.canBegin(target)&&plan(target)!=null;
    }

    @Override protected void beginCast(EntityLivingBase target){
        BlockPos[] marks=plan(target);
        if(marks!=null){
            dataManager.set(FIRST,marks[0]);
            dataManager.set(SECOND,marks[1]);
        }
        dataManager.set(SET,marks!=null);
    }

    @Override protected void endCast(){dataManager.set(SET,false);}

    @Override protected void castAt(int tick,EntityLivingBase lockedTarget){
        if(!hasStamps())return;
        if(tick==IMPACT_ONE)impact(stampAt(0));
        else if(tick==IMPACT_TWO)impact(stampAt(1));
    }

    private void impact(BlockPos p){
        if(!walkable(p))return;
        Vec3d c=center(p);
        for(EntityLivingBase e:foes(10.5)){
            double x=e.posX-c.x,z=e.posZ-c.z;
            if(x*x+z*z>STAMP_RADIUS*STAMP_RADIUS||Math.abs(e.posY-p.getY())>.62)continue;
            // Another wall inserted after locking can block the seal, never redirect it.
            if(clearRay(c,new Vec3d(e.posX,e.posY+.33,e.posZ)))strike(e,DAMAGE);
        }
    }

    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        int t=actionTick();
        return super.attackEntityFrom(source,t>IMPACT_TWO&&t<=OPEN_UNTIL&&source.getTrueSource()!=null
            ?amount*1.22f:amount);
    }
}
