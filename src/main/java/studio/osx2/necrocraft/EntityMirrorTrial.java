package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import static studio.osx2.necrocraft.MirrorSequence.*;

/** One arena fixture; only the volunteer can arm a strike or earn the reward. */
public final class EntityMirrorTrial extends Entity {
    private static final DataParameter<Integer> PHASE = integer(), START = integer(), COUNT = integer(), FACING = integer(), OWNER = integer(), AWAKE = integer();
    private static final DataParameter<Boolean> SHATTER = EntityDataManager.createKey(EntityMirrorTrial.class,DataSerializers.BOOLEAN);
    private static DataParameter<Integer> integer() { return EntityDataManager.createKey(EntityMirrorTrial.class,DataSerializers.VARINT); }
    private static final double BAIT = 2.25, SIDE = 1.9;
    private QueenDungeons.Site site;
    private TrialHall hall;
    private TrialHall.Lane lane;
    private EntityPlayerMP owner;
    private long changed, timeout;


    public EntityMirrorTrial(World world) { super(world); setSize(1.1F,2.4F); setNoGravity(true); noClip=true; }
    @Override protected void entityInit() {
        dataManager.register(PHASE,IDLE); dataManager.register(START,0); dataManager.register(COUNT,0);
        dataManager.register(FACING,0); dataManager.register(OWNER,-1); dataManager.register(AWAKE,0);
        dataManager.register(SHATTER,false);
    }
    static EntityMirrorTrial place(WorldServer w, QueenDungeons.Site site) {
        EnumFacing front=site.facing().getOpposite();
        EnumFacing side=front.rotateY();
        for (int depth : new int[]{0,3,-3,6,-6}) for(int offset : new int[]{0,3,-3,6,-6}) {
            BlockPos pos=site.home.offset(front,depth).offset(side,offset);
            if (!site.arena.contains(new Vec3d(pos).addVector(.5,.1,.5))) continue;
            EntityMirrorTrial mirror=new EntityMirrorTrial(w);
            mirror.setPosition(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            mirror.dataManager.set(FACING,front.getHorizontalIndex());
            AxisAlignedBB floor=new AxisAlignedBB(mirror.posX-3,pos.getY(),mirror.posZ-3,mirror.posX+3,pos.getY()+2.5,mirror.posZ+3);
            if (!w.isAreaLoaded(new BlockPos(floor.minX,floor.minY-1,floor.minZ),new BlockPos(floor.maxX,floor.maxY,floor.maxZ),false)
                    || w.collidesWithAnyBlock(floor) || w.containsAnyLiquid(floor)) continue;
            boolean solid=true;
            for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) {
                BlockPos under=pos.add(x,-1,z);
                if (!w.getBlockState(under).isSideSolid(w,under,EnumFacing.UP)) solid=false;
            }
            if (!solid) continue;
            mirror.site=site; mirror.phase(IDLE);
            if (w.spawnEntity(mirror)) return mirror;
        }
        return null;
    }

    static EntityMirrorTrial roomFixture(WorldServer w,QueenDungeons.Site site,TrialHall hall,TrialHall.Lane lane,BlockPos center) {
        if(!w.isBlockLoaded(center,false)) return null;
        EntityMirrorTrial e=new EntityMirrorTrial(w);
        e.site=site;e.hall=hall;e.lane=lane;
        e.setPosition(center.getX()+.5,center.getY(),center.getZ()+.5);
        e.dataManager.set(FACING,site.facing().getOpposite().getHorizontalIndex());
        e.phase(IDLE);
        return w.spawnEntity(e)?e:null;
    }

    public int stage() { return dataManager.get(PHASE); }
    public int facets() { return dataManager.get(COUNT); }
    public int activePad() { return pad(stage()==IMPACT && facets()>0 && successVisual() ? facets()-1 : facets()); }
    public boolean successVisual() { return dataManager.get(SHATTER); }
    public float age(float partial) { return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START)+partial); }
    public float awake(float partial) { return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(AWAKE)+partial); }
    public EnumFacing front() { return EnumFacing.getHorizontal(dataManager.get(FACING)); }
    public Entity participant() {
        return world.getEntityByID(dataManager.get(OWNER));
    }
    public Vec3d mark(int side) {
        EnumFacing f=front(), s=f.rotateY();
        return getPositionVector().addVector(f.getFrontOffsetX()*BAIT+s.getFrontOffsetX()*SIDE*side,0,f.getFrontOffsetZ()*BAIT+s.getFrontOffsetZ()*SIDE*side);
    }
    private boolean nearMark(EntityPlayerMP p, int side) {
        Vec3d m=mark(side);
        return Math.abs(p.posY-m.y)<.7 && onPad(p.posX-m.x,p.posZ-m.z);
    }
    private void phase(int next) {
        changed=world.getTotalWorldTime();
        if (next!=IMPACT && next!=FINISH) dataManager.set(SHATTER,false);
        dataManager.set(START,(int)changed);
        dataManager.set(PHASE,next);
    }
    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public boolean isInRangeToRenderDist(double d) { return d<4096; }
    @Override public boolean writeToNBTOptional(NBTTagCompound ignored) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound ignored) { if (!world.isRemote) setDead(); }
    @Override protected void writeEntityToNBT(NBTTagCompound ignored) {}

    @Override public boolean processInitialInteract(EntityPlayer p, EnumHand hand) {
        if (!world.isRemote && site!=null && p instanceof EntityPlayerMP && hand==EnumHand.MAIN_HAND && p.getDistanceSq(this)<=25 && p.canEntityBeSeen(this)) {
            EntityPlayerMP player=(EntityPlayerMP)p;
            if (!TrialHall.eligible(player)) return true;
            if(hall==null) QueenDungeons.enterTrial((WorldServer)world,site,player,true);
            else if(stage()==IDLE && hall.laneAt(player)==lane.index && (lane.visitor==null || lane.visitor==player)) {
                lane.visitor=player;start(player);
            }
        }
        return true;
    }
    void start(EntityPlayerMP p) {
        owner=p; timeout=world.getTotalWorldTime()+20*65;
        dataManager.set(AWAKE,(int)world.getTotalWorldTime());
        dataManager.set(OWNER,p.getEntityId());dataManager.set(COUNT,0);
        phase(READY);tell(owner,"hit");tone(SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE,.72F);
    }
    void reset() {
        if(stage()==IDLE && owner==null) return;
        owner=null;dataManager.set(OWNER,-1);dataManager.set(COUNT,0);phase(IDLE);
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        if (world.isRemote || owner==null || stage()!=READY || source.getTrueSource()!=owner
                || source.getImmediateSource()!=owner || amount<=0 || owner.getDistanceSq(this)>25
                || !TrialHall.eligible(owner) || owner.world!=world || hall==null || hall.laneAt(owner)!=lane.index) return false;
        if (world.getTotalWorldTime()-changed<INTRO || !nearMark(owner,0)) { tell(owner,"hit"); return false; }
        phase(WARN); tell(owner,"dodge"); tone(SoundEvents.BLOCK_NOTE_BASS,.70F);
        return true;
    }
    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (site==null || !site.defeated) { setDead(); return; }
        long now=world.getTotalWorldTime(), age=now-changed;
        if (stage()==FINISH) { if (age>=OUTRO) reset(); return; }
        if (owner==null) {
            if (ticksExisted%30==0) for(EntityPlayer p:world.playerEntities)
                if (p instanceof EntityPlayerMP && !p.isSpectator() && p.getDistanceSq(this)<13)
                    tell((EntityPlayerMP)p,hall==null?"enter_hall":"start");
            return;
        }
        if (!TrialHall.eligible(owner) || owner.world!=world || hall==null || hall.laneAt(owner)!=lane.index || now>=timeout) {
            if (owner.world==world && owner.isEntityAlive()) tell(owner,"reset");
            reset(); return;
        }
        if (stage()==READY && age%45==0) tell(owner,"hit");
        if (stage()==WARN && age==WINDUP-8) tone(SoundEvents.BLOCK_NOTE_HAT,1.10F);
        if (stage()==WARN && age>=WINDUP) {
            boolean success=nearMark(owner,pad(facets()));
            dataManager.set(SHATTER,success);
            if (success) {
                dataManager.set(COUNT,resolve(facets(),true));
                tell(owner,"facet",facets(),FACETS); tone(SoundEvents.BLOCK_GLASS_BREAK,1.27F);
            } else {
                if (nearMark(owner,0)) owner.attackEntityFrom(DamageSource.MAGIC,3);
                tell(owner,"miss"); tone(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,.73F);
            }
            phase(IMPACT);
        } else if (stage()==IMPACT && age>=AFTER) {
            if (facets()>=FACETS) {
                if (QueenDungeons.completeMirror((WorldServer)world,site)) {
                    SpiderQueenLoot.rewardEssence(owner,QueenVariant.VOID);
                    tell(owner,"won");
                } else tell(owner,"won_replay");
                tone(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,1.14F);
                phase(FINISH);
            } else {
                phase(READY); tell(owner,"hit");
            }
        }
    }
    private void tell(EntityPlayerMP p,String key,Object... args) { p.sendStatusMessage(new TextComponentTranslation("necrocraft.mirror."+key,args),true); }
    private void tone(net.minecraft.util.SoundEvent sound,float pitch) {
        if(owner!=null) owner.connection.sendPacket(new net.minecraft.network.play.server.SPacketSoundEffect(sound,SoundCategory.BLOCKS,posX,posY,posZ,.72F,pitch));
    }
}
