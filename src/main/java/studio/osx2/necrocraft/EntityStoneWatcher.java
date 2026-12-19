package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.entity.MoverType;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class EntityStoneWatcher extends EntityMob {
    public static final int IDLE=0, COUNT=1, EXPOSE=2, WARN=3, WATCH=4, RETURN=5, BREAK=6, HUNT=7, SWEEP=8, QUAKE=9, JAWS=10, SLAB=11, RAM=12, RAIN=13;
    /** The broken Watcher's newer blows: a hurled slab, a charge, a rain of stone. */
    public static final int SLAB_HIT=26, SLAB_FLIGHT=9, SLAB_TIME=46, RAM_GO=20, RAM_RUSH=8, RAM_TIME=60,
            RAIN_MARK=26, RAIN_FALL=50, RAIN_TIME=74;
    public static final double SLAB_HALF=1.05, RAM_HALF=1.5, RAIN_R=2.0;
    public static final int SWEEP_HIT=20, QUAKE_HIT=26, JAWS_HIT=32, JAWS_JAM=34, JAWS_TIME=62;
    public static final double JAWS_HALF_WIDTH=1.65, JAWS_HALF_LENGTH=3.0;
    public static final double SWEEP_MIN=.35, SWEEP_MAX=4.7, SWEEP_HALF_ANGLE=65, QUAKE_MIN=1.65, QUAKE_MAX=6.4;
    private static final int COUNT_TIME=68, OPEN_TIME=24, WARN_TIME=24, WATCH_TIME=48, RETURN_TIME=18,
            BREAK_TIME=54, SWEEP_TIME=36, QUAKE_TIME=46;
    private static final float CRACK_AT=.55F, JAWS_AT=.30F, SOLO_HP=380F;
    static final int B_RANK=3;
    private static final int[][] ROOMS=GateRules.rooms(B_RANK);
    private static final int[] FINAL=ROOMS[ROOMS.length-1];
    private static final DataParameter<Integer> MODE=EntityDataManager.createKey(EntityStoneWatcher.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> AT=EntityDataManager.createKey(EntityStoneWatcher.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> GATE=EntityDataManager.createKey(EntityStoneWatcher.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> BEAT=EntityDataManager.createKey(EntityStoneWatcher.class,DataSerializers.VARINT);
    private static final DataParameter<Boolean> CRACKED=EntityDataManager.createKey(EntityStoneWatcher.class,DataSerializers.BOOLEAN);
    private static final DataParameter<Float> ATTACK_YAW=EntityDataManager.createKey(EntityStoneWatcher.class,DataSerializers.FLOAT);
    private static final DataParameter<NBTTagCompound> TRIAL=EntityDataManager.createKey(EntityStoneWatcher.class,DataSerializers.COMPOUND_TAG);
    private static final String MSG="necrocraft.watcher.";
    private static final long NEVER=-10_000_000L;

    private BlockPos plinth=BlockPos.ORIGIN;
    private final Map<UUID,Witness> witnesses=new HashMap<>();
    private final Map<UUID,EntityPlayerMP> present=new HashMap<>();
    // Only the people who could see/hear this cue can be hurt by its later area effect.
    private final Map<UUID,EntityPlayerMP> warned=new HashMap<>();
    private final Map<UUID,Long> lastThreatened=new HashMap<>();
    private EntityLivingBase committedRetaliation;
    private boolean retaliatedSinceHuman;
    private final Set<UUID> punished=new HashSet<>();
    private final Set<UUID> strikes=new HashSet<>();
    private boolean shadowReady, jawsRevealed, partyLocked, partyMeasured;
    private int pursuitTurns, attacksSinceJaws, largestParty=1, traceRotation, lastMove, sameMove;
    /** The last third of his life: the fury. Jaws open, the pauses shrink, the stone rain begins. */
    private boolean hasted(){return phaseTwo() && getHealth()<=getMaxHealth()*JAWS_AT;}
    private long nextAttack, approachUntil, slabAfter, ramAfter, rainAfter;
    private int forcedMove;
    private boolean chained, rageSeen, rageTold, ramStopped;
    private double slabLength, ramLength;
    private final Set<UUID> struck=new HashSet<>();
    @Nullable private UUID shadowTarget, pursuitTarget, telegraphedTarget;

    private static final class Witness {
        double x,y,z;
        boolean ground;
        long seen=NEVER, safeUntil, inputWalk=NEVER, inputJump=NEVER, stepped=NEVER, leapt=NEVER;
        int walkSamples;

        void anchor(EntityPlayer p,long now,int grace) {
            x=p.posX; y=p.posY; z=p.posZ; ground=p.onGround; seen=now;
            safeUntil=now+grace;
            clearInput();
        }
        void clearInput() { inputWalk=inputJump=stepped=leapt=NEVER; walkSamples=0; }
    }

    public EntityStoneWatcher(World w) {
        super(w);
        setSize(1.04F,3.06F);
        enablePersistence();
        experienceValue=0;
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(MODE,IDLE);
        dataManager.register(AT,0);
        dataManager.register(GATE,0);
        dataManager.register(BEAT,0);
        dataManager.register(CRACKED,false);
        dataManager.register(ATTACK_YAW,180F);
        dataManager.register(TRIAL,new NBTTagCompound());
    }

    @Override protected void initEntityAI() { tasks.addTask(0,new EntityAISwimming(this)); }
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(SOLO_HP);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.283);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(7);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(78);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.90);
    }
    @Override protected boolean canDespawn() { return false; }
    @Override public boolean canBePushed() {
        return (!inArenaFight() || (phaseTwo() && pose()!=BREAK)) && super.canBePushed();
    }

    public int pose() { return dataManager.get(MODE); }
    public int poseStamp() { return dataManager.get(AT); }
    public int arenaId() { return dataManager.get(GATE); }
    public int countBeat() { return dataManager.get(BEAT); }
    public boolean phaseTwo() { return dataManager.get(CRACKED); }
    public float attackYaw() { return dataManager.get(ATTACK_YAW); }
    /** Synced effects only. Neither temporary floor marks nor a pending lever action survive a reload. */
    public NBTTagCompound trialVisual() { return dataManager.get(TRIAL); }
    public float poseSeconds(float partial) { return Math.max(0,(int)world.getTotalWorldTime()-poseStamp()+partial)/20F; }
    private int age() { return (int)world.getTotalWorldTime()-poseStamp(); }
    public boolean inArenaFight() { return arenaId()>0 && world.provider.getDimension()==GateSystem.ID; }

    /** A geometric check, not a visibility/range check. Valid for the tracking client as well as the server. */
    public boolean containsPlayer(EntityPlayer p) {
        return inArenaFight() && eligible(world,arenaId(),p);
    }

    static boolean eligible(World w,int gateId,EntityPlayer p) {
        return p.world==w && p.isEntityAlive() && !p.isCreative() && !p.isSpectator() && !(p instanceof FakePlayer)
                && !p.getEntityData().getBoolean("NecroCraftGateFailed") && arenaFloor(gateId,p.posX,p.posY,p.posZ);
    }

    int arenaHalfWidth() { return FINAL[2]; }
    int arenaNearZ() { return FINAL[0]; }
    int arenaFarZ() { return FINAL[1]; }

    static boolean arenaFloor(int gate,double x,double y,double z) {
        // Most of this particular room is soul sand: its real walking surface is y=64.875,
        // lower than the general hall check of 65. The single doorway cell stays outside.
        double base=(double)gate*GateRules.SPACING;
        return x>=base-FINAL[2] && x<base+FINAL[2]+1
                && y>=GateRules.FLOOR+.78 && y<GateRules.CEILING
                && z>=FINAL[0] && z<FINAL[1]+1;
    }

    private boolean inRoom(Entity e) {
        return inArenaFight() && e.world==world && arenaFloor(arenaId(),e.posX,e.posY,e.posZ);
    }

    @Nullable private GateData arenaData() {
        if (!inArenaFight() || !(world instanceof WorldServer) || world.getMinecraftServer()==null
                || !getEntityData().getBoolean("NecroCraftGateBoss")
                || getEntityData().getInteger(GateDungeon.TAG)!=arenaId() || Servants.ownerOf(this)!=null) return null;
        WorldServer overworld=world.getMinecraftServer().getWorld(0);
        return overworld==null?null:GateData.get(overworld);
    }

    @Nullable private GateData.Gate liveGate(@Nullable GateData data) {
        GateData.Gate gate=data==null?null:data.gates.get(arenaId());
        return gate!=null && gate.rank==B_RANK && !gate.private_() && !gate.broken && !gate.cleared
                && gate.stage==ROOMS.length-1 && (gate.watcher==null || gate.watcher.equals(getUniqueID())) ? gate : null;
    }

    private boolean realArena() { return liveGate(arenaData())!=null; }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void recordDefeat(LivingDeathEvent event) {
        if(!(event.getEntityLiving() instanceof EntityStoneWatcher))return;
        EntityStoneWatcher boss=(EntityStoneWatcher)event.getEntityLiving();
        GateData data=boss.arenaData();
        GateData.Gate gate=boss.liveGate(data);
        if(gate!=null && !gate.watcherDefeated) {
            gate.watcher=boss.getUniqueID();
            gate.watcherDefeated=true;
            data.markDirty();
        }
    }

    boolean yieldsShadow() { return realArena(); }

    /** Only the last room of a freshly entering public B gate calls this. Ordinary terrain is never rewritten. */
    void putOnPlinth(WorldServer w,int gateId,BlockPos floor) {
        plinth=floor;
        boolean usable=true, ourDais=true;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
            BlockPos p=floor.add(dx,0,dz);
            if(!w.isAirBlock(p) || !w.getEntitiesWithinAABB(EntityLivingBase.class,new AxisAlignedBB(p)).isEmpty()) usable=false;
            if(w.getBlockState(p)!=Blocks.STONEBRICK.getStateFromMeta(dx==0||dz==-1?3:0)) ourDais=false;
        }
        if(usable) for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
            w.setBlockState(floor.add(dx,0,dz),Blocks.STONEBRICK.getStateFromMeta(dx==0||dz==-1?3:0),3);
        if(usable||ourDais)plinth=floor.up();
        dataManager.set(GATE,gateId);
        setLocationAndAngles(plinth.getX()+.5,plinth.getY(),plinth.getZ()+.5,0,0);
        yaw(0);
    }

    private void state(int next) {
        dataManager.set(MODE,next);
        dataManager.set(AT,(int)world.getTotalWorldTime());
        if (next!=COUNT) dataManager.set(BEAT,0);
        if(next!=COUNT && next!=EXPOSE && next!=JAWS && next!=SLAB && next!=RAM && next!=RAIN && !trialVisual().hasNoTags())
            dataManager.set(TRIAL,new NBTTagCompound());
        if(next!=COUNT && next!=JAWS && next!=SWEEP && next!=QUAKE && next!=SLAB && next!=RAM && next!=RAIN)warned.clear();
        if(next!=JAWS && next!=SWEEP && next!=QUAKE && next!=SLAB && next!=RAM && next!=RAIN)telegraphedTarget=null;
    }

    private void yaw(float heading) {
        rotationYaw=rotationYawHead=renderYawOffset=heading;
    }

    private void stop() {
        getNavigator().clearPath();
        motionX=motionZ=0;
        moveForward=moveStrafing=0;
    }

    @Override public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        n.setInteger("WatcherGate",arenaId());
        n.setLong("WatcherPlinth",plinth.toLong());
        n.setBoolean("WatcherCracked",phaseTwo());
        n.setBoolean("WatcherShadowScaled",shadowReady);
        if(arenaId()>0)writeParty(n);
    }

    @Override public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        dataManager.set(GATE,n.getInteger("WatcherGate"));
        dataManager.set(CRACKED,n.getBoolean("WatcherCracked"));
        plinth=BlockPos.fromLong(n.getLong("WatcherPlinth"));
        shadowReady=n.getBoolean("WatcherShadowScaled");
        if(arenaId()>0)readParty(n);
        // After a chunk/server reload start without a stale danger cue. Health and party lock are kept.
        // Health, arena identity and cracked shell survive; nothing spawns a second entity.
        state(phaseTwo()?HUNT:IDLE);
        nextAttack=world.getTotalWorldTime()+40;
    }

    private void writeParty(NBTTagCompound n) {
        n.setBoolean("WatcherPartyLocked",partyLocked);
        n.setInteger("WatcherPartySize",largestParty);
        n.setInteger("WatcherPursuitTurns",pursuitTurns);
        n.setBoolean("WatcherJawsRevealed",jawsRevealed);
        n.setInteger("WatcherAttacksSinceJaws",attacksSinceJaws);
    }

    private void readParty(NBTTagCompound n) {
        // N9/N10 saves may already have taken damage. Never rescale these on migration.
        partyLocked=!n.hasKey("WatcherPartyLocked",1) || n.getBoolean("WatcherPartyLocked") || phaseTwo();
        largestParty=n.hasKey("WatcherPartySize",99) ? MathHelper.clamp(n.getInteger("WatcherPartySize"),1,4)
                : MathHelper.clamp(1+Math.round((getMaxHealth()-SOLO_HP)/(SOLO_HP*.5F)),1,4);
        pursuitTurns=n.getInteger("WatcherPursuitTurns");
        jawsRevealed=n.getBoolean("WatcherJawsRevealed");
        attacksSinceJaws=MathHelper.clamp(n.getInteger("WatcherAttacksSinceJaws"),0,2);
    }

    /** Only the existing B-gate orphan-recovery path uses this, once the saved room is loaded. */
    void restoreArenaState(@Nullable NBTTagCompound n) {
        if(n==null || !n.hasKey("MaxHealth",99) || !n.hasKey("Health",99))return;
        float max=n.getFloat("MaxHealth"), health=n.getFloat("Health");
        if(!Float.isFinite(max) || !Float.isFinite(health) || max<SOLO_HP || max>1024 || health<=0 || health>max)return;
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(max);
        setHealth(health);
        dataManager.set(CRACKED,n.getBoolean("WatcherCracked"));
        readParty(n);
        state(phaseTwo()?HUNT:IDLE);
        nextAttack=world.getTotalWorldTime()+40;
    }

    private void remember(GateData data,GateData.Gate gate) {
        if(!isEntityAlive() || gate.watcherDefeated)return;
        NBTTagCompound backup=new NBTTagCompound();
        backup.setFloat("MaxHealth",getMaxHealth());
        backup.setFloat("Health",getHealth());
        backup.setBoolean("WatcherCracked",phaseTwo());
        writeParty(backup);
        if(!backup.equals(gate.watcherState)) {
            gate.watcherState=backup;
            data.markDirty();
        }
    }

    private void initialScale(List<EntityPlayerMP> players) {
        // Scale only the untouched start. Never increase current HP after a hit, even on a new login.
        if(partyLocked || players.isEmpty())return;
        if(getHealth()<getMaxHealth() || phaseTwo()) { partyLocked=true; return; }
        int count=WatcherParty.strength(this,players);
        if(count>largestParty) {
            largestParty=count;
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(SOLO_HP*(1+.5F*(count-1)));
            setHealth(getMaxHealth());
        }
        partyMeasured=true;
    }

    BossInfo.Color barTint() {
        switch (pose()) {
            case EXPOSE: return BossInfo.Color.GREEN;
            case WARN: return BossInfo.Color.YELLOW;
            case WATCH: return BossInfo.Color.RED;
            case BREAK: return BossInfo.Color.PURPLE;
            case HUNT: case SWEEP: case QUAKE: case SLAB: return hasted() ? BossInfo.Color.RED : BossInfo.Color.BLUE;
            case RAM: case RAIN: return BossInfo.Color.RED;
            default: return BossInfo.Color.WHITE;
        }
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return WatcherSounds.sound("hurt"); }
    @Override protected SoundEvent getDeathSound() { return WatcherSounds.sound("death"); }
    @Override protected void playStepSound(BlockPos pos,net.minecraft.block.Block block) {
        if (phaseTwo()) WatcherSounds.spatial(world,getPositionVector(),"step",.62F);
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        long now=world.getTotalWorldTime();
        if(Servants.ownerOf(this)!=null) { shadow(now); return; }
        if(arenaId()<=0)return; // An unbound showcase or spawn egg is never an arena controller.
        GateData data=arenaData();
        GateData.Gate gate=liveGate(data);
        if(gate==null || gate.watcherDefeated) {
            // GateData can be read one tick after the entity during server startup.
            if(ticksExisted>40)setDead();
            return;
        }
        if(gate.watcher==null) { gate.watcher=getUniqueID(); data.markDirty(); }

        List<EntityPlayerMP> people=WatcherParty.present(this);
        Map<UUID,EntityPlayerMP> departed=new HashMap<>(present);
        for(EntityPlayerMP p:people) {
            UUID id=p.getUniqueID();
            if(departed.remove(id)!=p) {
                present.put(id,p);
                if(pose()==WATCH)witness(p).anchor(p,now,10);
                message(p,phaseTwo()?"hunt":"guide",false);
            }
        }
        for(UUID id:departed.keySet()) {
            present.remove(id);
            witnesses.remove(id);
            warned.remove(id);
        }
        if(ticksExisted%40==0)lastThreatened.entrySet().removeIf(x->now-x.getValue()>2400);
        if(!partyLocked && (!partyMeasured || ticksExisted%8==0))initialScale(people);

        if(people.isEmpty()) {
            stop();
            setAttackTarget(null);
            pursuitTarget=null;
            // Keep the published attack/cycle on its clock when somebody steps out briefly.
            // Never start a fresh attack or repeat an opening just because the roster went empty.
            if(!phaseTwo() && pose()!=IDLE)statue(people,now);
            else if(pose()==BREAK)advanceBreak(now);
            else if(heavy(pose()))chase(null,people,now,false);
            remember(data,gate);
            return;
        }
        if(!phaseTwo()) {
            if(getHealth()<=getMaxHealth()*CRACK_AT+.04F) {
                crack(people);
            } else statue(people,now);
            remember(data,gate);
            return;
        }
        if(pose()==BREAK) {
            advanceBreak(now);
            remember(data,gate);
            return;
        }
        if(!rageSeen) { rageSeen=true; rageTold=hasted(); }
        if(hasted() && !rageTold) {
            rageTold=true;
            tell(people,"rage",true);
            soundAll(people,"crack",1.0F);
        }
        if(!inRoom(this) || posY<GateRules.FLOOR+.55) {
            BlockPos safe=GateDungeon.at(arenaId(),0,GateRules.FLOOR+1,FINAL[1]-12);
            setPositionAndUpdate(safe.getX()+.5,safe.getY(),safe.getZ()+.5);
            fallDistance=0;
            stop();
            state(HUNT); nextAttack=now+26;
            return;
        }
        if(heavy(pose()))chase(null,people,now,false);
        else {
            EntityLivingBase target=retaliatedSinceHuman ? null
                    : DungeonRetaliation.recent(this,e->retaliationAllowed(e) && getDistanceSq(e)<=4.7*4.7 && canEntityBeSeen(e));
            if(target==null)target=choosePursuit(people,now);
            if(getAttackTarget()!=target)setAttackTarget(target);
            chase(target,people,now,false);
        }
        remember(data,gate);
    }

    private void advanceBreak(long now) {
        // The keyed first step starts at the same tick as the physical descent.
        if(age()==25 || age()==39) getNavigator().tryMoveToXYZ(plinth.getX()+.5,GateRules.FLOOR+1,plinth.getZ()-4.35,1.04);
        if(age()<25) { stop(); yaw(180); }
        if(age()>=BREAK_TIME) { state(HUNT); nextAttack=now+22; }
    }

    private static boolean heavy(int p) { return p==SWEEP || p==QUAKE || p==JAWS || p==SLAB || p==RAM || p==RAIN; }

    private EntityPlayerMP choosePursuit(List<EntityPlayerMP> people,long now) {
        if(people.size()==1)return people.get(0);
        EntityPlayerMP preferred=null, inReach=null, current=null;
        for(EntityPlayerMP p:people) {
            if(p.getUniqueID().equals(pursuitTarget))current=p;
            if(olderTarget(p,preferred))preferred=p;
            if(getDistanceSq(p)<=4.7*4.7 && canEntityBeSeen(p) && olderTarget(p,inReach))inReach=p;
        }
        boolean approaching=current!=null && now<approachUntil;
        // Don't let someone behind walls pin the encounter. Try them briefly, then use a reachable rival.
        EntityPlayerMP next=approaching ? current : current!=null && inReach!=null ? inReach : preferred;
        if(!approaching && inReach!=null && next!=inReach && getDistanceSq(next)>12*12)next=inReach;
        // A genuine blow makes a reachable attacker win a tie, not skip over anyone waiting longer.
        // Match the normal choice's fair tier so a player already threatened can't pull repeated attacks.
        long tier=lastThreatened.getOrDefault(next.getUniqueID(),NEVER);
        EntityLivingBase recent=DungeonRetaliation.recent(this,e->e instanceof EntityPlayerMP
                && people.contains(e) && lastThreatened.getOrDefault(e.getUniqueID(),NEVER)==tier
                && getDistanceSq(e)<=4.7*4.7 && canEntityBeSeen(e));
        if(recent!=null)next=(EntityPlayerMP)recent;
        if(approaching && next==current)return current;
        pursuitTarget=next.getUniqueID();
        approachUntil=now+54;
        return next;
    }

    private boolean olderTarget(EntityPlayerMP next,@Nullable EntityPlayerMP previous) {
        if(previous==null)return true;
        long from=lastThreatened.getOrDefault(next.getUniqueID(),NEVER), old=lastThreatened.getOrDefault(previous.getUniqueID(),NEVER);
        return from<old || from==old && getDistanceSq(next)<getDistanceSq(previous);
    }

    private void warnRoster(List<? extends EntityLivingBase> people) {
        warned.clear();
        for(EntityLivingBase e:people)if(e instanceof EntityPlayerMP)warned.put(e.getUniqueID(),(EntityPlayerMP)e);
    }

    private boolean heard(EntityLivingBase e) { return warned.get(e.getUniqueID())==e; }

    private boolean retaliationAllowed(EntityLivingBase target) {
        return !(target instanceof EntityPlayer) && inRoom(target) && DungeonRetaliation.legal(this,target);
    }

    private void commitAttack(EntityLivingBase t,List<? extends EntityLivingBase> people,long now) {
        telegraphedTarget=t.getUniqueID();
        if(t instanceof EntityPlayer) {
            lastThreatened.put(telegraphedTarget,now);
            committedRetaliation=null;
            retaliatedSinceHuman=false;
            pursuitTarget=null;
        } else {
            committedRetaliation=t;
            retaliatedSinceHuman=true;
        }
        face(t,180);
        warnRoster(people);
    }

    private void statue(List<EntityPlayerMP> people,long now) {
        stop();
        setAttackTarget(null);
        if(getDistanceSq(plinth.getX()+.5,plinth.getY(),plinth.getZ()+.5)>.15) {
            setPositionAndUpdate(plinth.getX()+.5,plinth.getY(),plinth.getZ()+.5);
            motionY=0;
        }
        int mode=pose(), t=age();
        if(mode==IDLE) { if(!people.isEmpty())count(people); return; }
        switch(mode) {
            case COUNT:
                yaw(0);
                if(t==WatcherTrials.CUE) {
                    dataManager.set(BEAT,1);
                    warnRoster(people);
                    NBTTagCompound trial=WatcherTrials.count(this,people,plinth,poseStamp(),traceRotation++);
                    dataManager.set(TRIAL,trial);
                    if(hasTrace(trial)) {
                        tell(people,"trace_count",true);
                        for(int i=0;i<trial.getTagList("Marks",10).tagCount();i++)
                            WatcherSounds.spatial(world,WatcherTrials.point(trial.getTagList("Marks",10).getCompoundTagAt(i),""),
                                    "floor_mark",.85F);
                    } else tell(people,"count",true,1);
                    soundAll(people,"count_one",1.14F);
                } else if(t==30) {
                    dataManager.set(BEAT,2);
                    tell(people,"count",true,2);
                    soundAll(people,"count_two",1.14F);
                } else if(t==WatcherTrials.LEVER_END && trialVisual().getBoolean("Lever")) {
                    NBTTagCompound worn=trialVisual().copy();
                    worn.setBoolean("Lever",false);
                    dataManager.set(TRIAL,worn);
                } else if(t==WatcherTrials.FLOOR_HIT) {
                    dataManager.set(BEAT,3);
                    tell(people,hasTrace(trialVisual())?"trace_hit":"count",true,3);
                    soundAll(people,"count_three",1.14F);
                    traceImpact(people);
                } else if(t==WatcherTrials.FLOOR_CLEAR) {
                    dataManager.set(TRIAL,new NBTTagCompound());
                }
                if(t>=COUNT_TIME) openSeal(people,false);
                break;
            case EXPOSE:
                yaw(0);
                if(t>=OPEN_TIME) {
                    state(WARN);
                    tell(people,"warn",true);
                    soundAll(people,"warning",1.15F);
                }
                break;
            case WARN:
                yaw(180*ease((t-11F)/(WARN_TIME-11)));
                if(t>=WARN_TIME) {
                    state(WATCH); yaw(180);
                    punished.clear();
                    for(EntityPlayerMP p:people) witness(p).anchor(p,now,4);
                    tell(people,"watch",true);
                    soundAll(people,"look",.95F);
                }
                break;
            case WATCH:
                yaw(180);
                for(EntityPlayerMP p:people) sample(p,now);
                if(t>=WATCH_TIME) {
                    state(RETURN);
                    tell(people,"release",true);
                }
                break;
            case RETURN:
                yaw(180*(1-ease(t/(float)RETURN_TIME)));
                if(t>=RETURN_TIME) { if(people.isEmpty())state(IDLE); else count(people); }
                break;
            default: if(people.isEmpty())state(IDLE); else count(people); break;
        }
    }

    private void count(List<EntityPlayerMP> people) {
        strikes.clear();
        spectatorsSafe();
        yaw(0);
        state(COUNT);
        dataManager.set(TRIAL,new NBTTagCompound());
        dataManager.set(BEAT,0);
        tell(people,"turn_away",true);
    }

    public boolean aimsAtTrialLever(EntityPlayer p) {
        return pose()==COUNT && age()>=WatcherTrials.CUE && age()<WatcherTrials.LEVER_END && containsPlayer(p)
                && WatcherTrials.aimedAtLever(this,p,trialVisual());
    }

    void receiveTrialLever(EntityPlayerMP p) {
        if(!realArena() || !aimsAtTrialLever(p))return;
        NBTTagCompound used=trialVisual().copy();
        // One accepted use ends COUNT atomically. The same stamp cannot be used twice, and the
        // unraised trace is disarmed before the normal length opening begins.
        used.removeTag("Marks");
        used.setBoolean("LeverUsed",true);
        used.setInteger("LeverAt",(int)world.getTotalWorldTime());
        dataManager.set(TRIAL,used);
        WatcherSounds.spatial(world,WatcherTrials.point(used,"Lever"),"lever",1.08F);
        openSeal(WatcherParty.present(this),true);
    }

    private void openSeal(List<EntityPlayerMP> people,boolean early) {
        if(!early)dataManager.set(TRIAL,new NBTTagCompound());
        state(EXPOSE);
        tell(people,early?"strike_early":"strike",true);
        soundAll(people,"open",.85F);
    }

    private static boolean hasTrace(NBTTagCompound trial) { return trial.getTagList("Marks",10).tagCount()>0; }

    private void traceImpact(List<EntityPlayerMP> people) {
        NBTTagCompound trace=trialVisual();
        if(trace.getInteger("Mode")!=1 || !hasTrace(trace) || trace.getBoolean("MarkHit"))return;
        NBTTagCompound struck=trace.copy();
        struck.setBoolean("MarkHit",true);
        dataManager.set(TRIAL,struck);
        for(int i=0;i<struck.getTagList("Marks",10).tagCount();i++)
            WatcherSounds.spatial(world,WatcherTrials.point(struck.getTagList("Marks",10).getCompoundTagAt(i),""),
                    "floor_impact",.98F);
        for(EntityPlayerMP p:people) if(heard(p) && containsPlayer(p) && WatcherTrials.steppedOnTrace(struck,p))
            trapHurt(p,"watcherFloor",4F);
    }

    private void trapHurt(EntityPlayer p,String type,float damage) {
        double x=p.motionX,y=p.motionY,z=p.motionZ;
        if(p.attackEntityFrom(new EntityDamageSource(type,this),damage)) {
            p.motionX=x; p.motionY=y; p.motionZ=z;
            p.velocityChanged=true;
        }
    }

    private void spectatorsSafe() { for(Witness w:witnesses.values()) w.clearInput(); }

    private static float ease(float x) { x=MathHelper.clamp(x,0F,1F);return x*x*(3-2*x); }

    private Witness witness(EntityPlayer p) { return witnesses.computeIfAbsent(p.getUniqueID(),id->new Witness()); }

    private void sample(EntityPlayerMP p,long now) {
        Witness s=witness(p);
        if(now-s.seen>3) { s.anchor(p,now,10); return; }
        double x=p.posX-s.x,y=p.posY-s.y,z=p.posZ-s.z;
        if(x*x+y*y+z*z>3.25 || p.hurtTime>0 && !punished.contains(p.getUniqueID())) {
            s.anchor(p,now,7);
            return;
        }
        double travel=x*x+z*z;
        if(p.onGround && s.ground && travel>.000225 && travel<1.6) {
            if(++s.walkSamples>=2)s.stepped=now;
        } else s.walkSamples=0;
        if(s.ground && !p.onGround && y>.145 && y<.57) s.leapt=now;
        s.x=p.posX; s.y=p.posY; s.z=p.posZ; s.ground=p.onGround; s.seen=now;
        checkBody(p,s,now);
    }

    // Server matches voluntary movement input against actual grounded steps / a jump arc.
    void receiveInput(EntityPlayerMP p,int mask) {
        if(pose()!=WATCH || !containsPlayer(p) || !realArena())return;
        long now=world.getTotalWorldTime();
        Witness s=witness(p);
        if(now-s.seen>3) { s.anchor(p,now,10); return; }
        if(now<s.safeUntil || punished.contains(p.getUniqueID()))return;
        if((mask&WatcherInput.ATTACK)!=0) { penalize(p,"attack"); return; }
        if((mask&WatcherInput.LOOK)!=0) { penalize(p,"look"); return; }
        if((mask&WatcherInput.STEP)!=0)s.inputWalk=now;
        if((mask&WatcherInput.JUMP)!=0)s.inputJump=now;
        checkBody(p,s,now);
    }

    private void checkBody(EntityPlayerMP p,Witness s,long now) {
        if(now<s.safeUntil||punished.contains(p.getUniqueID())||p.isRiding()||p.isElytraFlying())return;
        if(now-s.inputJump<=6 && now-s.leapt<=5)penalize(p,"jump");
        else if(now-s.inputWalk<=6 && now-s.stepped<=4)penalize(p,"step");
    }

    /** An attack which does hit a mob is authoritative even when the animation packet arrived late. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void playerAttack(AttackEntityEvent e) {
        if(!(e.getEntityPlayer() instanceof EntityPlayerMP) || e.getEntityPlayer().dimension!=GateSystem.ID)return;
        EntityPlayerMP p=(EntityPlayerMP)e.getEntityPlayer();
        for(EntityStoneWatcher boss:p.world.getEntitiesWithinAABB(EntityStoneWatcher.class,p.getEntityBoundingBox().grow(88),
                b->b.pose()==WATCH && b.containsPlayer(p))) boss.receiveInput(p,WatcherInput.ATTACK);
    }

    private void penalize(EntityPlayerMP p,String reason) {
        if(!punished.add(p.getUniqueID()))return;
        message(p,"caught_"+reason,true);
        WatcherSounds.signal(p,getPositionVector().addVector(0,1.4,0),"penalty",.95F);
        double x=p.motionX,y=p.motionY,z=p.motionZ;
        if(p.attackEntityFrom(watcherDamage(this),6F)) {
            p.motionX=x; p.motionY=y; p.motionZ=z;
            p.velocityChanged=true;
        }
    }

    static DamageSource watcherDamage(EntityStoneWatcher watcher) {
        // Explicit scripted damage, not a sword hit. It doesn't shove the player or revoke their inputs.
        return DamageSource.causeMobDamage(watcher).setMagicDamage().setDamageBypassesArmor();
    }

    private void crack(List<EntityPlayerMP> people) {
        dataManager.set(CRACKED,true);
        stop();
        yaw(180);
        punished.clear();
        spectatorsSafe();
        state(BREAK);
        tell(people,"break",true);
        soundAll(people,"crack",1.3F);
    }

    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        if(world.isRemote || !inArenaFight() || source==DamageSource.OUT_OF_WORLD)return super.attackEntityFrom(source,amount);
        if(!realArena() || pose()==BREAK)return false;
        Entity origin=source.getTrueSource();
        if(origin!=null && !inRoom(origin))return false;
        if(origin instanceof EntityPlayer && !containsPlayer((EntityPlayer)origin))return false;
        if(!phaseTwo()) {
            // A summon cannot solve the statue rule or use an extra opening on its owner's behalf.
            if(pose()!=EXPOSE || !(origin instanceof EntityPlayerMP)
                    || !containsPlayer((EntityPlayer)origin) || strikes.contains(origin.getUniqueID()))return false;
            if(!partyLocked)initialScale(WatcherParty.present(this));
            float prior=getHealth();
            boolean hurt=super.attackEntityFrom(source,amount*3F);
            if(getHealth()<prior) {
                partyLocked=true;
                strikes.add(origin.getUniqueID());
                GateData data=arenaData();
                GateData.Gate gate=liveGate(data);
                if(gate!=null)remember(data,gate);
            }
            return hurt;
        }
        if(pose()==JAWS && age()>=JAWS_JAM && origin instanceof EntityPlayerMP)
            amount*=1.24F;
        // after the charge he is wedged in the floor and the wall: the open moment of that blow
        if(pose()==RAM && age()>=RAM_GO+RAM_RUSH+2 && age()<RAM_TIME-4 && origin instanceof EntityPlayerMP)
            amount*=1.24F;
        float before=getHealth()+getAbsorptionAmount();
        boolean hurt=super.attackEntityFrom(source,amount);
        if(hurt) {
            if(getHealth()+getAbsorptionAmount()<before)DungeonRetaliation.remember(this,source);
            GateData data=arenaData();
            GateData.Gate gate=liveGate(data);
            if(gate!=null)remember(data,gate);
        }
        return hurt;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void phaseBoundary(LivingDamageEvent e) {
        if(!(e.getEntityLiving() instanceof EntityStoneWatcher) || e.getSource()==DamageSource.OUT_OF_WORLD)return;
        EntityStoneWatcher boss=(EntityStoneWatcher)e.getEntityLiving();
        if(!boss.world.isRemote && boss.inArenaFight() && !boss.phaseTwo())
            e.setAmount(Math.min(e.getAmount(),Math.max(0,boss.getHealth()-boss.getMaxHealth()*CRACK_AT)));
    }

    private void shadow(long now) {
        if(!shadowReady) {
            shadowReady=true;
            dataManager.set(GATE,0);
            dataManager.set(CRACKED,true);
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(80);
            if(getHealth()>80)setHealth(80);
            nextAttack=now+24;
            state(HUNT);
        }
        EntityLivingBase t=getAttackTarget();
        if(!validShadowTarget(t)) {
            shadowTarget=null;
            if(pose()!=HUNT) { state(HUNT); nextAttack=now+20; }
            return;
        }
        if(shadowTarget!=null && !shadowTarget.equals(t.getUniqueID())) {state(HUNT);nextAttack=now+16;}
        shadowTarget=t.getUniqueID();
        chase(t,java.util.Collections.singletonList(t),now,true);
    }

    private boolean validShadowTarget(@Nullable EntityLivingBase t) {
        UUID owner=Servants.ownerOf(this);
        if(owner==null || t==null || t.world!=world || t instanceof EntityPlayer || isOnSameTeam(t)
                || owner.equals(t.getUniqueID()) || owner.equals(Servants.ownerOf(t)) || !ServantAi.isAttackable(t)
                || t instanceof EntityMercenary && ((EntityMercenary)t).state()==EntityMercenary.HIRED
                || !PetOrders.takesCombatOrders(this) && PetOrders.order(this)!=PetOrders.GUARD)return false;
        EntityPlayer p=world.getPlayerEntityByUUID(owner);
        return p!=null && p.isEntityAlive() && !p.isOnSameTeam(t) && getDistanceSq(t)<30*30;
    }

    private void chase(@Nullable EntityLivingBase t,List<? extends EntityLivingBase> people,long now,boolean shadow) {
        int mode=pose(), age=age();
        if(mode==JAWS && !shadow) { jaws(people,now,age); return; }
        if(!shadow && (mode==SLAB || mode==RAM || mode==RAIN)) { performSpecial(people,now,mode,age); return; }
        if(mode==SWEEP||mode==QUAKE) {
            stop();
            int lock=mode==SWEEP?6:4, hit=mode==SWEEP?SWEEP_HIT:QUAKE_HIT;
            if(shadow) {
                if(age<lock && t!=null)face(t,27);
                if(age<=lock) dataManager.set(ATTACK_YAW,rotationYaw);
                else yaw(attackYaw());
            } else yaw(attackYaw()); // The first audible cue fixes this heading, not merely the impact tick.
            if(age==hit) {
                WatcherSounds.spatial(world,getPositionVector(),mode==SWEEP?"sweep":"quake",1.10F);
                for(EntityLivingBase foe:people)
                    if(shadow?validShadowTarget(foe):foe instanceof EntityPlayerMP && heard(foe) && containsPlayer((EntityPlayer)foe))
                        strike(foe,mode,shadow);
                if(!shadow && committedRetaliation!=null && retaliationAllowed(committedRetaliation))
                    strike(committedRetaliation,mode,false);
            }
            if(age>=(mode==SWEEP?SWEEP_TIME:QUAKE_TIME)) {
                state(HUNT);
                // the broken Watcher often follows one blow with the other at once
                if(!shadow && !chained && rand.nextInt(100)<(hasted()?60:35)) { forcedMove=mode==SWEEP?QUAKE:SWEEP; chained=true; nextAttack=now+6; }
                else { chained=false; nextAttack=now+(hasted()?13:24); }
            }
            return;
        }
        if(mode!=HUNT)state(HUNT);
        if(t==null)return;
        face(t,18);
        double d=getDistanceSq(t);
        if(d>3.1*3.1 && ticksExisted%6==0)
            getNavigator().tryMoveToEntityLiving(t,shadow?.96:1.04);
        else if(d<=3.1*3.1)stop();
        if(now<nextAttack || !onGround || !canEntityBeSeen(t))return;
        boolean near=d<=5.9*5.9;
        if(near && !shadow && t instanceof EntityPlayer && getHealth()<=getMaxHealth()*JAWS_AT && (!jawsRevealed || attacksSinceJaws>=2)) {
            NBTTagCompound lane=WatcherTrials.selectJaws(this,t,people);
            if(lane!=null) {
                stop();
                jawsRevealed=true;
                attacksSinceJaws=0;
                // Both body and floor lane are committed before anyone sees the two lines.
                commitAttack(t,people,now);
                dataManager.set(ATTACK_YAW,rotationYaw);
                dataManager.set(TRIAL,lane);
                state(JAWS);
                WatcherSounds.spatial(world,WatcherTrials.point(lane,"Jaw"),"jaws_click",1.06F);
                tell(people,"jaws",true);
                return;
            }
        }
        if(!shadow && t instanceof EntityPlayerMP && forcedMove==0 && startSpecial((EntityPlayerMP)t,people,now,d))return;
        if(!near)return;
        // no fixed rhythm: the blow is chosen by how far the prey stands, never the same one three times running
        int move=forcedMove!=0 ? forcedMove : d>4.7*4.7 ? QUAKE : d<2.6*2.6 && rand.nextInt(3)>0 ? QUAKE : rand.nextInt(100)<55 ? SWEEP : QUAKE;
        forcedMove=0;
        if(move==lastMove) { if(++sameMove>=3) { move=move==SWEEP?QUAKE:SWEEP; sameMove=1; } } else sameMove=1;
        lastMove=move;
        pursuitTurns++;
        if(!shadow) {
            attacksSinceJaws=Math.min(2,attacksSinceJaws+1);
            commitAttack(t,people,now);
        }
        stop();
        dataManager.set(ATTACK_YAW,rotationYaw);
        state(move);
        WatcherSounds.spatial(world,getPositionVector(),move==SWEEP?"sweep_windup":"quake_windup",.99F);
        if(!shadow)tell(people,move==SWEEP?"sweep":"quake",true);
    }

    // ------------------------------------------------------------------ the newer blows of the broken Watcher

    private float headingTo(EntityLivingBase t) {
        return (float)Math.toDegrees(Math.atan2(-(t.posX-posX),t.posZ-posZ));
    }

    private static Vec3d forward(float yawDegrees) {
        double r=Math.toRadians(yawDegrees);
        return new Vec3d(-Math.sin(r),0,Math.cos(r));
    }

    /** How far a straight line from him stays on the arena floor and clear of walls. */
    private double laneLength(float yawDegrees,double max) {
        Vec3d dir=forward(yawDegrees);
        double y=posY+.5;
        for(double s=1.0;s<=max;s+=.5) {
            double x=posX+dir.x*s,z=posZ+dir.z*s;
            if(!arenaFloor(arenaId(),x,y,z))return s-.5;
            if(world.getBlockState(new BlockPos(x,y,z)).getMaterial().blocksMovement()
                    || world.getBlockState(new BlockPos(x,y+.9,z)).getMaterial().blocksMovement())return s-.5;
        }
        return max;
    }

    /** Picks one of the new blows, if the prey stands where it fits. */
    private boolean startSpecial(EntityPlayerMP t,List<? extends EntityLivingBase> people,long now,double d) {
        if(!phaseTwo() || pose()!=HUNT || !realArena())return false;
        boolean fury=hasted();
        if(fury && now>=rainAfter && rand.nextInt(100)<45) {
            rainAfter=now+300+rand.nextInt(120);
            beginSpecial(RAIN,t,people,now);
            return true;
        }
        float heading=headingTo(t);
        if(d>=4.2*4.2 && d<=9.6*9.6 && now>=ramAfter && rand.nextInt(100)<55) {
            double len=laneLength(heading,MathHelper.clamp(Math.sqrt(d)+2.6,5.5,9.2));
            if(len>=4.5) {
                ramAfter=now+(fury?170:240)+rand.nextInt(70);
                ramLength=len;
                beginSpecial(RAM,t,people,now);
                return true;
            }
        }
        if(d>=5.5*5.5 && d<=15*15 && now>=slabAfter && rand.nextInt(100)<70) {
            double len=laneLength(heading,15);
            if(len>=5.5) {
                slabAfter=now+(fury?120:180)+rand.nextInt(60);
                slabLength=len;
                beginSpecial(SLAB,t,people,now);
                return true;
            }
        }
        return false;
    }

    private void beginSpecial(int pose,EntityLivingBase t,List<? extends EntityLivingBase> people,long now) {
        pursuitTurns++;
        attacksSinceJaws=Math.min(2,attacksSinceJaws+1);
        forcedMove=0;chained=false;ramStopped=false;
        commitAttack(t,people,now);
        stop();
        dataManager.set(ATTACK_YAW,rotationYaw);
        struck.clear();
        state(pose);
        WatcherSounds.spatial(world,getPositionVector(),pose==SLAB?"slab_windup":pose==RAM?"ram_windup":"rain_windup",1.05F);
        tell(people,pose==SLAB?"slab":pose==RAM?"ram":"rain",true);
    }

    private NBTTagCompound lane(int mode,int stamp) {
        NBTTagCompound n=new NBTTagCompound();
        n.setInteger("Mode",mode);
        n.setInteger("At",stamp);
        n.setFloat("Yaw",attackYaw());
        n.setDouble("OX",posX);n.setDouble("OY",posY);n.setDouble("OZ",posZ);
        return n;
    }

    /** Every warned player inside a strip in front of him, once per blow. */
    private void sweepLane(List<? extends EntityLivingBase> people,Vec3d dir,double from,double to,double half,float damage,double knock) {
        for(EntityLivingBase e:people) {
            if(!(e instanceof EntityPlayerMP) || !heard(e) || !containsPlayer((EntityPlayer)e))continue;
            double dx=e.posX-posX,dz=e.posZ-posZ,along=dx*dir.x+dz*dir.z,side=Math.abs(dx*dir.z-dz*dir.x),dy=e.posY-posY;
            if(along<Math.max(.4,from-1.0) || along>to || side>half || dy<-1.2 || dy>2.4 || !struck.add(e.getUniqueID()))continue;
            e.attackEntityFrom(DamageSource.causeMobDamage(this),damage);
            e.motionX+=dir.x*knock;e.motionZ+=dir.z*knock;e.motionY=Math.max(e.motionY,.28);e.velocityChanged=true;
        }
    }

    private void performSpecial(List<? extends EntityLivingBase> people,long now,int mode,int age) {
        stop();
        yaw(attackYaw());
        int stamp=poseStamp();
        Vec3d dir=forward(attackYaw());
        if(mode==SLAB) {
            if(age==1) {
                NBTTagCompound n=lane(3,stamp);
                n.setFloat("Len",(float)slabLength);
                dataManager.set(TRIAL,n);
            }
            if(age==SLAB_HIT)WatcherSounds.spatial(world,getPositionVector(),"slab",1.12F);
            if(age>=SLAB_HIT && age<=SLAB_HIT+SLAB_FLIGHT) {
                double s0=slabLength*(age-1-SLAB_HIT)/(double)SLAB_FLIGHT,s1=slabLength*(age-SLAB_HIT)/(double)SLAB_FLIGHT;
                sweepLane(people,dir,age==SLAB_HIT?0:s0,Math.max(s1,1.7),SLAB_HALF,10F,.55);
            }
            if(age>=SLAB_TIME) { state(HUNT); nextAttack=now+(hasted()?14:26); }
        } else if(mode==RAM) {
            if(age==1) {
                NBTTagCompound n=lane(4,stamp);
                n.setFloat("Len",(float)ramLength);
                dataManager.set(TRIAL,n);
            }
            if(age>=RAM_GO && age<RAM_GO+RAM_RUSH && !ramStopped) {
                double step=ramLength/RAM_RUSH;
                move(MoverType.SELF,dir.x*step,0,dir.z*step);
                for(EntityLivingBase e:people) {
                    if(!(e instanceof EntityPlayerMP) || !heard(e) || !containsPlayer((EntityPlayer)e)
                            || getDistance(e)>2.4 || Math.abs(e.posY-posY)>2.2 || !struck.add(e.getUniqueID()))continue;
                    e.attackEntityFrom(DamageSource.causeMobDamage(this),12F);
                    e.motionX+=dir.x*1.1;e.motionZ+=dir.z*1.1;e.motionY=Math.max(e.motionY,.4);e.velocityChanged=true;
                }
                if(collidedHorizontally && age>=RAM_GO+2)ramStopped=true;
            }
            if(age==RAM_GO)WatcherSounds.spatial(world,getPositionVector(),"ram",1.1F);
            if(age==RAM_GO+RAM_RUSH) {
                WatcherSounds.spatial(world,getPositionVector(),"quake",1.2F);
                tell(people,"ram_stuck",true);
            }
            if(age>=RAM_TIME) { state(HUNT); nextAttack=now+(hasted()?14:28); }
        } else {
            if(age==RAIN_MARK) {
                List<Vec3d> spots=new ArrayList<>();
                for(EntityLivingBase e:people)
                    if(e instanceof EntityPlayerMP && containsPlayer((EntityPlayer)e) && spots.size()<4)
                        spots.add(new Vec3d(e.posX,e.posY,e.posZ));
                // stone also falls where nobody stands, so the whole floor has to be read
                for(int i=0,extra=hasted()?4:2;i<extra*3 && spots.size()<4+extra;i++) {
                    double a=rand.nextDouble()*Math.PI*2,r=3+rand.nextDouble()*6;
                    double x=posX+Math.cos(a)*r,z=posZ+Math.sin(a)*r;
                    if(arenaFloor(arenaId(),x,posY+.5,z))spots.add(new Vec3d(x,posY,z));
                }
                NBTTagCompound n=lane(5,stamp);
                NBTTagList list=new NBTTagList();
                for(Vec3d v:spots) {
                    NBTTagCompound m=new NBTTagCompound();
                    m.setDouble("X",v.x);m.setDouble("Y",v.y);m.setDouble("Z",v.z);m.setFloat("R",(float)RAIN_R);
                    list.appendTag(m);
                }
                n.setTag("Marks",list);
                n.setInteger("MarkAt",stamp+RAIN_MARK);
                n.setInteger("FallAt",stamp+RAIN_FALL);
                dataManager.set(TRIAL,n);
                WatcherSounds.spatial(world,getPositionVector(),"quake",1.0F);
            }
            if(age==RAIN_FALL) {
                NBTTagList list=trialVisual().getTagList("Marks",10);
                for(int i=0;i<list.tagCount();i++) {
                    NBTTagCompound m=list.getCompoundTagAt(i);
                    Vec3d v=new Vec3d(m.getDouble("X"),m.getDouble("Y"),m.getDouble("Z"));
                    WatcherSounds.spatial(world,v,"rain",1.0F);
                    for(EntityLivingBase e:people) {
                        if(!(e instanceof EntityPlayerMP) || !heard(e) || !containsPlayer((EntityPlayer)e))continue;
                        double dx=e.posX-v.x,dz=e.posZ-v.z;
                        if(dx*dx+dz*dz<=RAIN_R*RAIN_R && Math.abs(e.posY-v.y)<1.3)trapHurt((EntityPlayer)e,"watcherRain",10F);
                    }
                }
            }
            if(age>=RAIN_TIME) { state(HUNT); nextAttack=now+(hasted()?14:22); }
        }
    }

    private void jaws(List<? extends EntityLivingBase> people,long now,int t) {
        stop();
        yaw(attackYaw());
        NBTTagCompound lane=trialVisual();
        if(lane.getInteger("Mode")!=2) { state(HUNT); nextAttack=now+18; return; }
        Vec3d center=WatcherTrials.point(lane,"Jaw");
        if(t==11) WatcherSounds.spatial(world,center,"jaws_click",1.07F);
        if(t==JAWS_HIT) {
            WatcherSounds.spatial(world,center,"jaws_snap",1.18F);
            for(EntityLivingBase foe:people)
                if(foe instanceof EntityPlayerMP && heard(foe) && containsPlayer((EntityPlayer)foe)
                        && WatcherTrials.hitByJaws(lane,(EntityPlayer)foe))
                    trapHurt((EntityPlayer)foe,"watcherJaws",12F);
        }
        if(t==JAWS_JAM)tell(people,"jaws_jam",true);
        if(t>=JAWS_TIME) { state(HUNT); nextAttack=now+16; }
    }

    private void strike(EntityLivingBase p,int mode,boolean shadow) {
        Vec3d d=p.getPositionVector().subtract(getPositionVector());
        double r=Math.hypot(d.x,d.z);
        if(mode==SWEEP) {
            double a=Math.toRadians(attackYaw());
            if(r<SWEEP_MIN||r>SWEEP_MAX||Math.abs(d.y)>1.65
                    ||(-Math.sin(a)*d.x+Math.cos(a)*d.z)/r<Math.cos(Math.toRadians(SWEEP_HALF_ANGLE))
                    ||!canEntityBeSeen(p))return;
        } else {
            if(!p.onGround || Math.abs(d.y)>.84 || r<QUAKE_MIN || r>QUAKE_MAX || !canEntityBeSeen(p))return;
        }
        p.attackEntityFrom(DamageSource.causeMobDamage(this),shadow?(mode==SWEEP?7F:8F):(mode==SWEEP?10F:12F));
    }

    private void face(EntityLivingBase t,float max) {
        double x=t.posX-posX,z=t.posZ-posZ;
        if(x*x+z*z<.0004)return;
        float heading=(float)Math.toDegrees(Math.atan2(-x,z));
        yaw(rotationYaw+MathHelper.clamp(MathHelper.wrapDegrees(heading-rotationYaw),-max,max));
    }

    private void soundAll(List<EntityPlayerMP> people,String cue,float volume) {
        Vec3d source=getPositionVector().addVector(0,2.1,0);
        for(EntityPlayerMP p:people)WatcherSounds.signal(p,source,cue,volume);
    }

    private static void message(EntityPlayerMP p,String key,boolean banner,Object... data) {
        p.sendStatusMessage(new TextComponentTranslation(MSG+key,data),banner);
    }
    private static void tell(List<? extends EntityLivingBase> people,String key,boolean banner,Object... data) {
        for(EntityLivingBase e:people)if(e instanceof EntityPlayerMP)message((EntityPlayerMP)e,key,banner,data);
    }
}
