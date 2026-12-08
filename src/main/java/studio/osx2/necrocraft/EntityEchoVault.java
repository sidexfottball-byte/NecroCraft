package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import static studio.osx2.necrocraft.EchoVaultSequence.*;

public final class EntityEchoVault extends Entity {
    private static final DataParameter<Integer> ROLE=key(), STEP=key(), PREVIOUS=key(), PULSE=key(), FACING=key();
    public static final int TRIAL_EXIT=10;
    private static final DataParameter<Integer> TRIAL=key();
    private static final DataParameter<Integer> EXCHANGED=key();
    private static DataParameter<Integer> key() { return EntityDataManager.createKey(EntityEchoVault.class,DataSerializers.VARINT); }
    private QueenDungeons.Site site;
    private TrialHall hall;
    private TrialHall.Lane lane;
    private double emphasis, prevEmphasis, shadow, prevShadow;

    public EntityEchoVault(World w) { super(w); setSize(.90F,2.4F); setNoGravity(true); noClip=true; }
    @Override protected void entityInit() {
        dataManager.register(ROLE,ENTRY); dataManager.register(STEP,0); dataManager.register(PREVIOUS,0); dataManager.register(PULSE,0); dataManager.register(FACING,0);
        dataManager.register(TRIAL,0);
        dataManager.register(EXCHANGED,0);
    }
    public int role() { return dataManager.get(ROLE); }
    QueenDungeons.Site echoSite() { return site; }
    public boolean exchangeUsed() { return dataManager.get(EXCHANGED)!=0; }
    public int step() { return dataManager.get(STEP); }
    public double illumination(float partial) {
        return (lit(dataManager.get(PREVIOUS),role())?pulse(partial):0)+(lit(step(),role())?1-pulse(partial):0);
    }
    public int facing() { return dataManager.get(FACING); }
    public int trialState() { return dataManager.get(TRIAL); } // 0 idle, 1..4 active, 5 complete
    public double emphasis(float partial) { return prevEmphasis+(emphasis-prevEmphasis)*partial; }
    public double shadow(float partial) { return prevShadow+(shadow-prevShadow)*partial; }
    public double trialAge(float partial) { return world.getTotalWorldTime()+partial; }
    public double pulse(float partial) { return 1-ease(((int)world.getTotalWorldTime()-dataManager.get(PULSE)+partial)/26.0); }
    private static BlockPos point(QueenDungeons.Site s,int role) {
        EnumFacing forward=s.facing();
        if (role==ENTRY) return s.echoEntry;
        if (role==EXIT) return s.echoCenter.offset(forward,-3);
        if (role==EquivalentExchange.ALTAR) return s.echoCenter.offset(forward,-4).offset(forward.rotateY(),3);
        if (role>=FinalSelection.START) return s.echoCenter.offset(forward,FinalSelection.depth(role)).offset(forward.rotateY(),FinalSelection.side(role));
        return s.echoCenter.offset(forward,4).offset(forward.rotateY(),(role-1)*3);
    }
    static boolean reserved(QueenDungeons.Site s,BlockPos pos) {
        if (pos.getY()<s.echoCenter.getY() || pos.getY()>s.echoCenter.getY()+2) return false;
        BlockPos flat=new BlockPos(pos.getX(),s.echoCenter.getY(),pos.getZ());
        if (flat.equals(s.echoCenter) || flat.equals(s.echoEntry.offset(s.facing(),-2))) return true;
        for(int role=0;role<=EquivalentExchange.ALTAR;role++) if (flat.equals(point(s,role))) return true;
        return false;
    }
    static void ensure(WorldServer world,QueenDungeons.Site s) {
        for (int i=0;i<s.echoFixtures.length;i++) {
            if(i>=FinalSelection.FIRST && i<=FinalSelection.LAST) continue;
            if (i>=FinalSelection.START && s.echoStep<COMPLETE) break;
            if (i==EquivalentExchange.ALTAR && !s.selectionDone) break;
            EntityEchoVault old=s.echoFixtures[i];
            if (old!=null && !old.isDead && world.getEntityByID(old.getEntityId())==old) continue;
            BlockPos pos=point(s,i);
            if (!world.isBlockLoaded(pos,false)) continue;
            EntityEchoVault e=new EntityEchoVault(world);
            e.site=s;
            e.dataManager.set(ROLE,i); e.dataManager.set(STEP,s.echoStep); e.dataManager.set(PREVIOUS,s.echoStep); e.dataManager.set(PULSE,(int)world.getTotalWorldTime()-26);
            e.dataManager.set(FACING,s.facing().getHorizontalIndex());
            if(i==EquivalentExchange.ALTAR && s.exchangeDone) e.dataManager.set(EXCHANGED,1);
            e.setPosition(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            if (world.spawnEntity(e)) s.echoFixtures[i]=e;
        }
    }
    static EntityEchoVault roomFixture(WorldServer w,QueenDungeons.Site s,TrialHall hall,TrialHall.Lane lane,int role,BlockPos pos) {
        if(!w.isBlockLoaded(pos,false)) return null;
        EntityEchoVault e=new EntityEchoVault(w);
        e.site=s;e.hall=hall;e.lane=lane;
        e.dataManager.set(ROLE,role);e.dataManager.set(FACING,s.facing().getHorizontalIndex());
        e.setPosition(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        return w.spawnEntity(e)?e:null;
    }
    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            if (role()>=FinalSelection.START) {
                int state=trialState(), role=role();
                boolean active=state>0 && state<=4;
                prevEmphasis=emphasis;
                boolean next=active && (role==FinalSelection.START ? state==4 : role==FinalSelection.FIRST+state-1);
                boolean lit=state==5 || active && role>=FinalSelection.FIRST && role<FinalSelection.FIRST+state-1;
                double target=role==EquivalentExchange.ALTAR?(exchangeUsed()?.2:1):next?1:lit?.62:role==FinalSelection.START?.51:.16;
                emphasis+=(target-emphasis)*.21;
                prevShadow=shadow;
                shadow+=((active?1:0)-shadow)*.16;
            }
            return;
        }
        if (site==null) { setDead(); return; }
        dataManager.set(STEP,site.echoStep);
        dataManager.set(PREVIOUS,site.echoPrevious);
        if (role()==EquivalentExchange.ALTAR) {
            dataManager.set(EXCHANGED,site.exchangeDone?1:0);
            if (site.exchangePulse!=0) dataManager.set(PULSE,(int)site.exchangePulse);
            return;
        }
        if (site.echoPulse!=0) dataManager.set(PULSE,(int)site.echoPulse);
        if (lane!=null && role()>=FinalSelection.START && role()!=TRIAL_EXIT) {
            if (role()==FinalSelection.START) lane.selection.tick((WorldServer)world,site,lane);
            dataManager.set(TRIAL,lane.selection.visual());
        }
        if (role()==ENTRY && ticksExisted%35==0) for (EntityPlayer p:world.playerEntities)
            if (p instanceof EntityPlayerMP && !p.isSpectator() && p.getDistanceSq(this)<13 && p.canEntityBeSeen(this)) tell((EntityPlayerMP)p,"entry");
    }
    @Override public boolean processInitialInteract(EntityPlayer player,EnumHand hand) {
        if (world.isRemote || site==null || !(player instanceof EntityPlayerMP) || hand!=EnumHand.MAIN_HAND) return true;
        EntityPlayerMP p=(EntityPlayerMP)player;
        if (!p.isEntityAlive() || p.isSpectator() || p.isRiding() || p.getDistanceSq(this)>20 || !p.canEntityBeSeen(this)) return true;
        WorldServer w=(WorldServer)world;
        int role=role();
        if(role==EquivalentExchange.ALTAR) { EquivalentExchange.open(p,this); return true; }
        if(role==TRIAL_EXIT && hall!=null) {hall.exit(w,site,p,lane);return true;}
        if (role>=FinalSelection.START) {
            if (p.getDistanceSq(this)>5.0) tell(p,"selection.closer");
            else if(lane!=null) lane.selection.interact(w,site,lane,p,this);
            else if(role==FinalSelection.START) QueenDungeons.enterTrial(w,site,p,false);
            return true;
        }
        if (role==ENTRY || role==EXIT) {
            EnumFacing forward=site.facing();
            BlockPos target=role==ENTRY ? site.echoCenter : site.echoEntry.offset(forward,-2);
            Vec3d destination=landing(w,p,target,forward);
            if (destination==null) { tell(p,"blocked"); return true; }

            blink(w,p.getPositionVector());
            p.connection.setPlayerLocation(destination.x,destination.y,destination.z,p.rotationYaw,p.rotationPitch);
            p.fallDistance=0;
            blink(w,destination);
            if (role==ENTRY) BestiaryProgressNetwork.sendTale(p,"necrocraft.notice.inscription",new TextComponentTranslation("necrocraft.echo.riddle"));
        } else if (world.getTotalWorldTime()-site.echoPulse>=8 || site.echoPulse==0) {
            int before=site.echoStep;
            QueenDungeons.pressEcho(w,site,p,role);
            if (site.echoStep!=before || site.echoStep<COMPLETE) {
                boolean good=site.echoStep>before;
                w.playSound(null,posX,posY,posZ,good?SoundEvents.BLOCK_NOTE_CHIME:SoundEvents.BLOCK_NOTE_BASS,SoundCategory.BLOCKS,.70F,good?.82F+.20F*site.echoStep:.66F);
                w.spawnParticle(good?EnumParticleTypes.END_ROD:EnumParticleTypes.SMOKE_NORMAL,posX,posY+1.28,posZ,good?19:9,.24,.32,.24,.04);
            }
        }
        return true;
    }
    private Vec3d landing(WorldServer w,EntityPlayerMP p,BlockPos center,EnumFacing f) {
        for (int d : new int[]{0,-1,1,-2,2}) for (int side : new int[]{0,-1,1}) {
            BlockPos pos=center.offset(f,d).offset(f.rotateY(),side), floor=pos.down();
            Vec3d dst=new Vec3d(pos).addVector(.5,0,.5);
            if (!site.bounds.contains(dst) || !w.isAreaLoaded(floor,pos.up(),false) || !w.getWorldBorder().contains(pos)
                    || !w.getBlockState(floor).isSideSolid(w,floor,EnumFacing.UP) || w.getBlockState(floor).getBlock()==Blocks.MAGMA) continue;
            AxisAlignedBB box=new AxisAlignedBB(dst.x-.32,dst.y,dst.z-.32,dst.x+.32,dst.y+1.85,dst.z+.32);
            if (!w.collidesWithAnyBlock(box) && !w.containsAnyLiquid(box) && w.isAirBlock(pos) && w.isAirBlock(pos.up())) return dst;
        }
        return null;
    }
    private static void blink(WorldServer w,Vec3d at) {
        w.spawnParticle(EnumParticleTypes.PORTAL,at.x,at.y+.86,at.z,22,.34,.61,.34,.18);
        w.playSound(null,at.x,at.y,at.z,SoundEvents.BLOCK_END_PORTAL_FRAME_FILL,SoundCategory.BLOCKS,.67F,.87F);
    }
    static void tell(EntityPlayerMP p,String key,Object... args) { p.sendStatusMessage(new TextComponentTranslation("necrocraft.echo."+key,args),true); }
    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public AxisAlignedBB getRenderBoundingBox() {
        return role()==FinalSelection.START?super.getRenderBoundingBox().grow(19,1,19):super.getRenderBoundingBox();
    }
    @Override public boolean isInRangeToRenderDist(double d) { return d<4096; }
    @Override public String getName() {
        if(role()==TRIAL_EXIT) return new TextComponentTranslation("necrocraft.echo.trial_exit").getFormattedText();
        if(role()==EquivalentExchange.ALTAR) return new TextComponentTranslation("necrocraft.echo.exchange.title").getFormattedText();
        if (role()>=FinalSelection.START) return role()==FinalSelection.START
                ? new TextComponentTranslation("necrocraft.echo.selection.title").getFormattedText()
                : new TextComponentTranslation("necrocraft.echo.selection.beacon",role()-FinalSelection.FIRST+1).getFormattedText();
        String n=role()==SUN ? "sun" : role()==MOON ? "moon" : role()==STAR ? "star" : role()==EXIT ? "exit" : "title";
        return new TextComponentTranslation("necrocraft.echo."+n).getFormattedText();
    }
    @Override public boolean writeToNBTOptional(NBTTagCompound n) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound n) { if (!world.isRemote) setDead(); }
    @Override protected void writeEntityToNBT(NBTTagCompound n) {}
}
