package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.*;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.List;
import java.util.UUID;

public final class EntityCeilingSpider extends EntityMob {
    public static final int CRAWL=0, WARN=1, FALL=2, PINNED=3, RESET=4, CLIMB=5;
    public static final int WARNING_TICKS=8, FALL_TICKS=5, PIN_TICKS=50, HIT_RECOVERY_TICKS=10, CLIMB_TICKS=10;
    private static final float MAX_HP=26;
    public static final double MARK_RADIUS=.74;
    private static final DataParameter<Integer> MODE=EntityDataManager.createKey(EntityCeilingSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> SINCE=EntityDataManager.createKey(EntityCeilingSpider.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> ROOF=EntityDataManager.createKey(EntityCeilingSpider.class,DataSerializers.VARINT);
    private static final DataParameter<BlockPos> TILE=EntityDataManager.createKey(EntityCeilingSpider.class,DataSerializers.BLOCK_POS);
    private int age, ceilingY, nextCeiling;
    private BlockPos destination, lower, upper;
    private double riseFrom, travelY;
    private net.minecraft.entity.EntityLivingBase prey;
    private UUID lastPrey;
    private int samples;
    private double lastX,lastZ,vx,vz,stride;
    private static final double MAX_STRIDE=.78;
    private static final double MAX_LEAD=6.5;
    private static final int MAX_TRACK=40;
    private int pursuit;
    private boolean committed;

    public EntityCeilingSpider(World world){
        super(world);
        setSize(.92f,.78f);
        experienceValue=8;
    }
    @Override protected void entityInit(){
        super.entityInit();
        dataManager.register(MODE,CRAWL);
        dataManager.register(SINCE,0);
        dataManager.register(TILE,BlockPos.ORIGIN);
        dataManager.register(ROOF,0);
    }
    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(MAX_HP);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }
    @Override public EnumCreatureAttribute getCreatureAttribute(){return EnumCreatureAttribute.ARTHROPOD;}
    @Override protected boolean canDespawn(){return false;}
    @Override public boolean canBePushed(){return false;}
    @Override public void setInWeb(){}
    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        if(source==DamageSource.FALL||source==DamageSource.IN_WALL)return false;
        return super.attackEntityFrom(source,amount);
    }
    public int phase(){return dataManager.get(MODE);}
    public int phaseAge(){return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(SINCE));}
    public BlockPos markedTile(){return dataManager.get(TILE);}
    public double silkHeight(float partial){return dataManager.get(ROOF)
            -(lastTickPosY+(posY-lastTickPosY)*partial)-.015;}
    public static double clamp01(double t){return Math.max(0,Math.min(1,t));}
    public static double smooth01(double t){t=clamp01(t);return t*t*(3-2*t);}
    private void begin(int phase){
        age=0;
        if(phase==CRAWL){pursuit=0;committed=false;destination=null;stride=0;}
        dataManager.set(SINCE,(int)world.getTotalWorldTime());
        dataManager.set(MODE,phase);
    }
    static int findCeiling(World world,BlockPos feet){
        if(!world.isBlockLoaded(feet)||!world.getBlockState(feet.down()).isSideSolid(world,feet.down(),EnumFacing.UP))return 0;
        for(int i=0;i<15&&feet.getY()+i<world.getHeight();i++){
            BlockPos p=feet.up(i);
            IBlockState state=world.getBlockState(p);
            if(state.getCollisionBoundingBox(world,p)==null)continue;
            return i>=4&&state.isSideSolid(world,p,EnumFacing.DOWN)?p.getY():0;
        }
        return 0;
    }
    boolean stage(BlockPos feet,AxisAlignedBB room){
        ceilingY=findCeiling(world,feet);
        if(ceilingY==0)return false;
        lower=new BlockPos(room.minX+1,room.minY,room.minZ+1);
        upper=new BlockPos(room.maxX-2,room.maxY-1,room.maxZ-2);
        setNoGravity(true);
        enablePersistence();
        setPosition(feet.getX()+.5,ceilingY-.80,feet.getZ()+.5);
        begin(CRAWL);
        return true;
    }
    private boolean inside(BlockPos p){
        return lower==null||p.getX()>=lower.getX()&&p.getX()<=upper.getX()&&p.getY()>=lower.getY()
                &&p.getY()<=upper.getY()&&p.getZ()>=lower.getZ()&&p.getZ()<=upper.getZ();
    }
    private static boolean playable(EntityPlayer p){
        return p.isEntityAlive()&&!p.isCreative()&&!p.isSpectator();
    }
    private boolean inReach(net.minecraft.entity.EntityLivingBase p){
        if(p==null||p.world!=world||!inside(new BlockPos(p)))return false;
        if(p instanceof EntityPlayer ? !playable((EntityPlayer)p)
                : LairRoomEncounters.retaliationRoom(this)==null || !DungeonRetaliation.legal(this,p))return false;
        // Staged mobs hunt the whole encounter, not a 15-block sphere whose
        // vertical component made far-end players invisible from the ceiling.
        return lower!=null||getDistanceSq(p)<20*20;
    }
    private AxisAlignedBB huntingArea(){
        return lower!=null&&upper!=null?new AxisAlignedBB(lower,upper.add(1,1,1))
                :getEntityBoundingBox().grow(20,15,20);
    }
    private net.minecraft.entity.EntityLivingBase selectPrey(){
        java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> room=LairRoomEncounters.retaliationRoom(this);
        if(room!=null){
            net.minecraft.entity.EntityLivingBase retaliator=DungeonRetaliation.recent(this,room);
            if(inReach(retaliator))return retaliator;
        }
        AxisAlignedBB area=huntingArea();
        List<EntityPlayer> players=world.getEntitiesWithinAABB(EntityPlayer.class,area,this::inReach);
        if(players.isEmpty())return null;
        List<EntityCeilingSpider> spiders=world.getEntitiesWithinAABB(EntityCeilingSpider.class,area);
        EntityPlayer selected=null;
        int bestClaims=Integer.MAX_VALUE,bestRepeat=Integer.MAX_VALUE;
        double bestDistance=Double.POSITIVE_INFINITY;
        for(EntityPlayer p:players){
            int claims=0;
            for(EntityCeilingSpider other:spiders)
                if(other!=this&&other.isEntityAlive()&&other.prey==p)claims++;
            int repeat=players.size()>1&&p.getUniqueID().equals(lastPrey)?1:0;
            double distance=Math.hypot(p.posX-posX,p.posZ-posZ);
            // Split targets first; between equally occupied players alternate
            // after every dive rather than tunnel-visioning one runner.
            if(claims<bestClaims||claims==bestClaims&&(repeat<bestRepeat
                    ||repeat==bestRepeat&&distance<bestDistance)){
                selected=p;bestClaims=claims;bestRepeat=repeat;bestDistance=distance;
            }
        }
        return selected;
    }
    private void samplePrey(){
        if(!inReach(prey)){
            prey=selectPrey();
            pursuit=0;committed=false;destination=null;
            samples=0;vx=vz=0;
            if(prey!=null){lastX=prey.posX;lastZ=prey.posZ;}
        }
        if(prey==null)return;
        double dx=prey.posX-lastX,dz=prey.posZ-lastZ;
        lastX=prey.posX;lastZ=prey.posZ;
        // Measure actual server movement, including diagonal sprint and jumping.
        // Ignore teleports and filter a single noisy movement packet.
        if(dx*dx+dz*dz>.85*.85){samples=0;vx=vz=0;destination=null;committed=false;return;}
        if(samples==0){vx=dx;vz=dz;}
        else{vx=.45*vx+.55*dx;vz=.45*vz+.55*dz;}
        if(dx*dx+dz*dz<.00045&&vx*vx+vz*vz<.0016)vx=vz=0;
        samples=Math.min(20,samples+1);
    }
    static double leadTicks(double vx,double vz,int ticks){
        double v=Math.hypot(vx,vz);
        return v<.045?0:Math.min(ticks,MAX_LEAD/v);
    }
    private BlockPos column(double x,double z,net.minecraft.entity.EntityLivingBase p){
        for(int below=0;below<=5;below++){
            BlockPos feet=new BlockPos(x,Math.floor(p.posY+.08)-(below==5?-1:below),z);
            if(!inside(feet))continue;
            if(findCeiling(world,feet)>0)return feet;
        }
        return null;
    }
    private BlockPos tryColumn(double x,double z){
        BlockPos feet=column(x,z,prey);
        if(feet==null)return null;
        int roof=findCeiling(world,feet);
        if(roof<=0||upper!=null&&roof>upper.getY())return null;
        Vec3d eye=new Vec3d(prey.posX,prey.posY+.9,prey.posZ);
        Vec3d mark=new Vec3d(feet.getX()+.5,feet.getY()+.9,feet.getZ()+.5);
        if(world.rayTraceBlocks(eye,mark,false,true,false)!=null)return null;
        return planRoute(feet,roof)?feet:null;
    }
    private BlockPos choose(){
        if(prey==null||samples<3)return null;
        // Re-evaluate the intercept only while crawling. Limit the travel
        // component so a turn never leaves us chasing a distant wall.
        int travel=Math.min(6,(int)Math.ceil(Math.hypot(prey.posX-posX,prey.posZ-posZ)/MAX_STRIDE));
        for(int pass=0;pass<3;pass++){
            double t=leadTicks(vx,vz,WARNING_TICKS+FALL_TICKS+travel);
            travel=Math.min(6,(int)Math.ceil(Math.hypot(prey.posX+vx*t-posX,prey.posZ+vz*t-posZ)/MAX_STRIDE));
        }
        double lead=leadTicks(vx,vz,WARNING_TICKS+FALL_TICKS+travel);
        for(int i=0;i<=7;i++){
            // Stop the projected path against the inside walls, retaining
            // tangential motion for players sprinting along the edges.
            double t=lead*(7-i)/7;
            double x=prey.posX+vx*t,z=prey.posZ+vz*t;
            if(lower!=null){
                x=MathHelper.clamp(x,lower.getX()+.3,upper.getX()+.7);
                z=MathHelper.clamp(z,lower.getZ()+.3,upper.getZ()+.7);
            }
            BlockPos feet=tryColumn(x,z);
            if(feet!=null)return feet;
            if(lead==0)break;
        }
        // A player under a beam or next to a wall may have no clear drop column.
        // Try nearby tiles rather than waiting forever for that exact block.
        for(int r=1;r<=2;r++){
            for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
                if(Math.abs(dx)+Math.abs(dz)!=r)continue;
                BlockPos feet=tryColumn(prey.posX+dx,prey.posZ+dz);
                if(feet!=null)return feet;
            }
        }
        return null;
    }
    private boolean planRoute(BlockPos feet,int roof){
        double dx=feet.getX()+.5-posX,dz=feet.getZ()+.5-posZ, dist=Math.sqrt(dx*dx+dz*dz);
        int steps=Math.max(1,(int)Math.ceil(dist/.38));
        // Roof beams can be one or two blocks lower than the next ceiling panel.
        // Test a lower crossing height rather than tracking only on a single Y.
        for(int beam=0;beam<=2;beam++){
            double y=Math.min(ceilingY,roof)-.80-beam;
            if(y<feet.getY()+2)continue;
            if(!verticalClear(0,0,posY,y)||!verticalClear(dx,dz,y,roof-.80))continue;
            boolean clear=true;
            for(int i=1;i<=steps;i++){
                if(!clear(dx*i/steps,y,dz*i/steps)){clear=false;break;}
            }
            if(clear){travelY=y;nextCeiling=roof;return true;}
        }
        return false;
    }
    private boolean verticalClear(double dx,double dz,double a,double b){
        int steps=Math.max(1,(int)Math.ceil(Math.abs(b-a)/.33));
        for(int i=0;i<=steps;i++)if(!clear(dx,a+(b-a)*i/steps,dz))return false;
        return true;
    }
    private boolean clear(double x,double y,double z){
        return world.getCollisionBoxes(null,getEntityBoundingBox().offset(x,y-posY,z)).isEmpty();
    }
    private void dust(BlockPos p,EnumParticleTypes kind,int count,int state){
        ((WorldServer)world).spawnParticle(kind,p.getX()+.5,p.getY()+.10,p.getZ()+.5,count,.36,.07,.36,.04,kind==EnumParticleTypes.BLOCK_DUST?new int[]{state}:new int[0]);
    }
    private void impact(BlockPos p){
        AxisAlignedBB zone=new AxisAlignedBB(p.getX()+.5-MARK_RADIUS,p.getY(),p.getZ()+.5-MARK_RADIUS,
                p.getX()+.5+MARK_RADIUS,p.getY()+2.1,p.getZ()+.5+MARK_RADIUS);
        boolean hit=false;
        for(net.minecraft.entity.EntityLivingBase player:world.getEntitiesWithinAABB(net.minecraft.entity.EntityLivingBase.class,zone,
                e -> e instanceof EntityPlayer ? playable((EntityPlayer)e) : e==prey && inReach(e))){
            // Jumping remains inside the drop column; a solid wall blocks it.
            if(world.rayTraceBlocks(new Vec3d(posX,posY+.75,posZ),
                    new Vec3d(player.posX,player.posY+.85,player.posZ),false,true,false)!=null)continue;
            hit=true;
            player.attackEntityFrom(DamageSource.causeMobDamage(this),5);
        }
        int state=net.minecraft.block.Block.getStateId(world.getBlockState(p.down()));
        dust(p,EnumParticleTypes.BLOCK_DUST,23,state);
        playSound(SoundEvents.BLOCK_STONE_BREAK,1.3f,.62f);
        begin(hit?RESET:PINNED);
    }
    private static double approach(double a,double b,double step){return a+Math.copySign(Math.min(Math.abs(b-a),step),b-a);}
    public static double dropProgress(double ticks){
        double t=Math.min(1,Math.max(0,ticks/FALL_TICKS));
        return t*t;
    }
    @Override public void onUpdate(){
        super.onUpdate();
        if(world.isRemote||!isEntityAlive())return;
        if(ceilingY==0){
            BlockPos feet=new BlockPos(this);
            ceilingY=findCeiling(world,feet);
            if(ceilingY==0)return;
            setNoGravity(true);
            setPosition(posX,ceilingY-.80,posZ);
            begin(CRAWL);
        }
        motionX=motionY=motionZ=0;
        fallDistance=0;
        age++;
        switch(phase()){
            case CRAWL:
                samplePrey();
                if(prey==null){stride=0;break;}
                pursuit++;
                if(pursuit>=4&&!committed&&(destination==null||pursuit%3==1)){
                    destination=choose();
                    // Commit within two strides, or after a bounded pursuit
                    // against zig-zagging players. WARN and FALL never retarget.
                    committed=destination!=null&&(pursuit>=MAX_TRACK||
                            Math.hypot(destination.getX()+.5-posX,destination.getZ()+.5-posZ)<=MAX_STRIDE*2);
                    if(destination==null&&pursuit%12==0){
                        lastPrey=prey.getUniqueID();prey=null;
                    }
                }
                if(destination==null){stride=0;committed=false;break;}
                double x=destination.getX()+.5,z=destination.getZ()+.5;
                double dx=x-posX,dz=z-posZ,len=Math.sqrt(dx*dx+dz*dz);
                if(len>.045){
                    if(Math.abs(posY-travelY)>.04)setPosition(posX,approach(posY,travelY,.38),posZ);
                    else{
                        stride=approach(stride,MAX_STRIDE,.19);
                        double step=Math.min(stride,len);
                        if(!clear(step*dx/len,travelY,step*dz/len)){destination=null;committed=false;break;}
                        setPosition(posX+step*dx/len,travelY,posZ+step*dz/len);
                        float goal=(float)(Math.atan2(-dx,dz)*180/Math.PI);
                        rotationYaw+=MathHelper.clamp(MathHelper.wrapDegrees(goal-rotationYaw),-24,24);
                        renderYawOffset=rotationYaw;
                    }
                }else if(Math.abs(posY-(nextCeiling-.8))>.04){
                    setPosition(x,approach(posY,nextCeiling-.8,.38),z);
                }else if(!committed){
                    // The last movement step can reach a stale intercept
                    // between samples. Refresh it before showing the mark.
                    destination=null;break;
                }else if(findCeiling(world,destination)==nextCeiling){
                    ceilingY=nextCeiling;
                    setPosition(x,ceilingY-.80,z);
                    dataManager.set(TILE,destination);
                    dataManager.set(ROOF,ceilingY);
                    if(prey!=null)lastPrey=prey.getUniqueID();
                    playSound(SoundEvents.BLOCK_TRIPWIRE_CLICK_ON,.95f,.72f);
                    begin(WARN);
                }else destination=null;
                break;
            case WARN:
                BlockPos tile=markedTile();
                if(age%4==0)dust(tile,EnumParticleTypes.REDSTONE,5,0);
                if(age>=WARNING_TICKS){
                    if(findCeiling(world,tile)!=ceilingY){destination=null;stride=0;begin(CRAWL);break;}
                    playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.95f,1.35f);
                    begin(FALL);
                }
                break;
            case FALL:
                BlockPos target=markedTile();
                if(findCeiling(world,target)!=ceilingY){riseFrom=posY;begin(CLIMB);break;}
                setPosition(posX,ceilingY-.8+(target.getY()-(ceilingY-.8))*dropProgress(age),posZ);
                if(age>=FALL_TICKS)impact(target);
                break;
            case PINNED: case RESET:
                if(age>=(phase()==PINNED?PIN_TICKS:HIT_RECOVERY_TICKS)){
                    riseFrom=posY;
                    playSound(SoundEvents.ENTITY_SPIDER_STEP,.85f,1.65f);
                    begin(CLIMB);
                }
                break;
            case CLIMB:
                double t=clamp01(age/(double)CLIMB_TICKS);
                double pull=smooth01((t*27-3)/22);
                double y=riseFrom+(ceilingY-.8-riseFrom)*pull;
                if(!verticalClear(0,0,posY,y)){
                    // A newly placed block must not trap us in RESET/CLIMB.
                    int roof=findCeiling(world,markedTile());
                    if(roof>0)ceilingY=roof;
                    begin(CRAWL);break;
                }
                setPosition(posX,y,posZ);
                if(age==CLIMB_TICKS-2)playSound(SoundEvents.ENTITY_SPIDER_STEP,.7f,1.38f);
                if(t>=1){destination=null;stride=0;prey=null;samples=0;vx=vz=0;begin(CRAWL);}
                break;
            default: break;
        }
    }
    @Override protected void initEntityAI(){}
    @Override public void writeEntityToNBT(NBTTagCompound n){
        super.writeEntityToNBT(n);
        n.setInteger("CeilingY",ceilingY);
        if(lower!=null){n.setLong("RoomMin",lower.toLong());n.setLong("RoomMax",upper.toLong());}
    }
    @Override public void readEntityFromNBT(NBTTagCompound n){
        super.readEntityFromNBT(n);
        // Keep existing injured spiders injured when migrating the old default health.
        IAttributeInstance health=getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        if(health.getBaseValue()==22){
            boolean full=getHealth()>=getMaxHealth();
            health.setBaseValue(MAX_HP);
            if(full)setHealth(getMaxHealth());
        }
        ceilingY=n.getInteger("CeilingY");
        if(n.hasKey("RoomMin")){lower=BlockPos.fromLong(n.getLong("RoomMin"));upper=BlockPos.fromLong(n.getLong("RoomMax"));}
        if(ceilingY>0){setNoGravity(true);setPosition(posX,ceilingY-.8,posZ);begin(CRAWL);}
    }
}
