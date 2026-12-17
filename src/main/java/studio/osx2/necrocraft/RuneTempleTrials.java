package studio.osx2.necrocraft;

import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Shared temple run state, independent of the old shrines; delivery and eligibility are personal. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RuneTempleTrials {
    private static final String RUN="Run", WON="Won", MOB_SITE="NecroTempleOrigin", MOB_RUN="NecroTempleAttempt";
    private static final long ABANDON=600L;
    private static final int START=0, RACING=1, DUEL=2, GUARDIAN=3;
    private RuneTempleTrials(){}

    static void initialize(WorldServer w,RuneTempleIndex.Site s) {
        RuneTempleArchitecture.Plan a=s.plan();
        if(a==null)return;
        RunePuzzleRooms.templeAltar(w,s.origin.add(a.altar),s.meta);
        refresh(w,s,a,s.state.getCompoundTag(RUN));
    }

    private static void dirty(WorldServer w){RuneTempleIndex.get(w).markDirty();}
    private static void tell(EntityPlayerMP p,String key,Object... args){
        p.sendStatusMessage(new TextComponentTranslation("necrocraft.temple."+key,args),true);
    }
    private static void sound(WorldServer w,BlockPos b,boolean high){
        w.playSound(null,b,high?NecroSounds.STEP:NecroSounds.BLOW,SoundCategory.BLOCKS,.35F,high?1.25F:.78F);
    }
    private static boolean player(EntityPlayerMP p){
        GameType t=p.interactionManager.getGameType();
        return p.isEntityAlive()&&!p.isSpectator()&&(t==GameType.SURVIVAL||t==GameType.ADVENTURE||t==GameType.CREATIVE);
    }
    private static boolean range(RuneTempleArchitecture.Rect r,BlockPos b){
        return b.getX()>=r.x0&&b.getX()<=r.x1&&b.getZ()>=r.z0&&b.getZ()<=r.z1
                &&b.getY()>=r.floor+1&&b.getY()<=r.ceil;
    }
    private static int room(RuneTempleArchitecture.Plan a,BlockPos b){
        for(int i=0;i<a.rooms.length;i++)if(range(a.rooms[i],b))return i;
        return -1;
    }
    private static boolean inTemple(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,EntityPlayerMP p){
        BlockPos b=p.getPosition().subtract(s.origin);
        return p.world==w&&player(p)&&b.getX()>=0&&b.getX()<a.span&&b.getZ()>=0&&b.getZ()<a.span
                &&b.getY()>=a.minY&&b.getY()<=a.maxY;
    }
    private static boolean race(int m){return m==4||m==12;}
    private static boolean fight(int m){return m==6||m==8;}
    private static int trialHalls(RuneTempleArchitecture.Plan a){return race(a.meta)?Math.min(3,a.rooms.length):a.rooms.length;}
    private static boolean hasRun(NBTTagCompound n){return n.hasUniqueId("Id");}
    private static int stage(NBTTagCompound n){return n.getInteger("Stage");}
    private static BlockPos[] pads(RuneTempleArchitecture.Plan a,int i){
        BlockPos[] values=a.controls[i].clone();
        Arrays.sort(values,Comparator.comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getY));
        return values;
    }
    private static int mask(int count){return (1<<Math.min(29,count))-1;}
    private static int targetFrost(int count){return count<2?1:1|(1<<(count-1));}
    private static int linkedFrost(int j,int count){return count<2?1:(1<<j)|(1<<((j+1)%count));}
    private static int shadow(NBTTagCompound n,int count){
        return Math.max(0,count-1-Math.min(count-1,n.getInteger("Shadow")));
    }
    private static int mana(int step,int count){
        int mid=count/2;
        return step==0?mid:step<=mid?step-1:step;
    }
    private static int torches(RuneTempleArchitecture.Plan a,NBTTagCompound n,int i,int count){
        if(i<stage(n))return mask(count);
        if(i>stage(n)||count==0)return 0;
        if(a.meta==5){
            int done=0;
            for(int k=0;k<n.getInteger("Part")&&k<count;k++)done|=1<<mana(k,count);
            return done;
        }
        return n.getInteger("Mask");
    }
    private static void refresh(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,NBTTagCompound n){
        for(int i=0;i<a.rooms.length;i++){
            BlockPos[] controls=pads(a,i);
            int lit=torches(a,n,i,controls.length);
            for(int j=0;j<controls.length;j++){
                BlockPos b=s.origin.add(controls[j]);
                if(w.isBlockLoaded(b))RunePuzzleRooms.panel(w,b,s.meta,(lit&(1<<j))!=0);
            }
        }
    }
    private static void register(NBTTagCompound n,EntityPlayerMP p){
        NBTTagCompound members=n.getCompoundTag("Members");
        if(members.getSize()<64)members.setBoolean(p.getUniqueID().toString(),true);
        n.setTag("Members",members);
    }
    private static NBTTagCompound begin(WorldServer w,RuneTempleIndex.Site s,EntityPlayerMP p){
        NBTTagCompound n=new NBTTagCompound();
        n.setUniqueId("Id",UUID.randomUUID());
        n.setLong("Last",w.getTotalWorldTime());
        if(race(s.meta)){
            n.setInteger("Mode",RACING);
            n.setLong("Deadline",w.getTotalWorldTime()+(s.meta==4?1000L:760L));
            tell(p,"race.start",s.meta==4?50:38);
        }
        register(n,p);
        s.state.setTag(RUN,n);
        dirty(w);
        return n;
    }
    private static EntityLiving actor(WorldServer w,NBTTagCompound n){
        if(!n.hasUniqueId("Actor"))return null;
        Entity e=w.getEntityFromUuid(n.getUniqueId("Actor"));
        return e instanceof EntityLiving&&!e.isDead&&((EntityLiving)e).isEntityAlive()?(EntityLiving)e:null;
    }
    private static final String PARTNER="Partner", PARTNER_MISSING="PartnerMissing";
    private static void retreat(WorldServer w,NBTTagCompound n){
        if(n.hasUniqueId(PARTNER)){
            Entity e=w.getEntityFromUuid(n.getUniqueId(PARTNER));
            if(e!=null)e.setDead();
        }
    }
    private static void reset(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,NBTTagCompound n){
        EntityLiving e=actor(w,n);
        if(e!=null)e.setDead();
        retreat(w,n);
        s.state.removeTag(RUN);
        refresh(w,s,a,new NBTTagCompound());
        dirty(w);
    }
    private static void finish(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,NBTTagCompound n){
        NBTTagCompound won=s.state.getCompoundTag(WON);
        NBTTagCompound members=n.getCompoundTag("Members");
        for(EntityPlayer x:w.playerEntities)if(x instanceof EntityPlayerMP
                &&inTemple(w,s,a,(EntityPlayerMP)x)&&members.getBoolean(x.getUniqueID().toString())){
            won.setBoolean(x.getUniqueID().toString(),true);
            tell((EntityPlayerMP)x,"won");
        }
        s.state.setTag(WON,won);
        reset(w,s,a,n);
        sound(w,s.origin.add(a.altar),true);
    }
    private static void advance(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,NBTTagCompound n,EntityPlayerMP p){
        n.setInteger("Stage",stage(n)+1);
        n.removeTag("Mask");n.removeTag("Part");n.removeTag("Hold");
        n.removeTag("HoldByMost");n.removeTag("HoldByLeast");n.removeTag("HoldTick");
        if(stage(n)>=trialHalls(a)){
            if(race(s.meta)&&n.getInteger("Mode")==DUEL){
                if(n.getBoolean("Intercepted"))finish(w,s,a,n);
                else tell(p,"race.intercept");
            }else finish(w,s,a,n);
        }else{
            refresh(w,s,a,n);
            dirty(w);
            tell(p,"next",stage(n)+1,trialHalls(a));
        }
    }
    private static boolean device(WorldServer w,BlockPos pos,boolean altar){
        ResourceLocation id=w.getBlockState(pos).getBlock().getRegistryName();
        if(id==null||!NecroCraft.ID.equals(id.getResourceDomain()))return false;
        return altar?"rune_trial_altar".equals(id.getResourcePath())
                :"rune_trial_pad".equals(id.getResourcePath())||"rune_trial_lit".equals(id.getResourcePath());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void press(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=EnumHand.MAIN_HAND||!(e.getEntityPlayer() instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)e.getEntityPlayer();
        if(p.dimension!=0)return;
        WorldServer w=p.getServerWorld();
        BlockPos b=e.getPos();
        RuneTempleIndex.Site s=RuneTempleIndex.get(w).find(b);
        if(s==null)return;
        RuneTempleArchitecture.Plan a=s.plan();
        if(a==null)return;
        BlockPos local=b.subtract(s.origin);
        boolean altar=local.equals(a.altar);
        int hall=-1,index=-1,count=0;
        if(!altar)for(int i=0;i<a.rooms.length;i++){
            int j=Arrays.asList(pads(a,i)).indexOf(local);
            if(j>=0){hall=i;index=j;count=a.controls[i].length;break;}
        }
        if((!altar&&hall<0)||!device(w,b,altar))return;
        e.setCanceled(true);
        RuneTempleIndex.Site here=RuneTempleIndex.get(w).find(p.getPosition());
        if(here==null||!here.origin.equals(s.origin)||!inTemple(w,s,a,p)||p.getDistanceSqToCenter(b)>36D)return;
        if(RuneItem.decommissioned(s.meta)){RuneSites.retiredSource(p);return;}
        NBTTagCompound n=s.state.getCompoundTag(RUN);
        if(hasRun(n)&&w.getTotalWorldTime()-n.getLong("Last")>ABANDON){
            reset(w,s,a,n);tell(p,"reset");n=new NBTTagCompound();
        }
        if(altar){
            NBTTagCompound won=s.state.getCompoundTag(WON);
            String id=p.getUniqueID().toString();
            if(!won.getBoolean(id)){tell(p,"locked");return;}
            if(!RuneSites.award(p,s.meta))tell(p,"claimed");
            return;
        }
        if(room(a,p.getPosition().subtract(s.origin))!=hall){tell(p,"room");return;}
        if(!hasRun(n)){
            if(s.state.getCompoundTag(WON).getBoolean(p.getUniqueID().toString())){tell(p,"won");return;}
            if(hall!=0){tell(p,"room");return;}
            n=begin(w,s,p);
        }
        register(n,p);
        if(hall!=stage(n)&&!(race(s.meta)&&stage(n)==trialHalls(a)&&hall==a.rooms.length-1)){
            tell(p,"order",Math.min(trialHalls(a),stage(n)+1));return;
        }
        n.setLong("Last",w.getTotalWorldTime());
        boolean complete=false;
        if(race(s.meta)){
            if(n.getInteger("Mode")==RACING&&w.getTotalWorldTime()>=n.getLong("Deadline"))duel(w,s,a,n,p);
            if(stage(n)>=trialHalls(a)){tell(p,"race.intercept");return;}
            ensureActor(w,s,a,n,p);
            complete=true;
        }else if(fight(s.meta)){
            if(hall<a.rooms.length-1)complete=true;
            else{
                boolean starting=n.getInteger("Mode")!=GUARDIAN;
                if(starting){n.setInteger("Mode",GUARDIAN);tell(p,s.meta==6?"thunder":"flame");}
                ensureActor(w,s,a,n,p);
                EntityLiving guardian=actor(w,n);
                if(!starting&&guardian!=null&&w.getTotalWorldTime()>=n.getLong("Pulse")){
                    n.setLong("Pulse",w.getTotalWorldTime()+120);
                    n.setInteger("Mask",n.getInteger("Mask")|(1<<index));
                    if(s.meta==6)guardian.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS,65,3,false,false));
                    else for(EntityPlayer x:w.playerEntities)if(x instanceof EntityPlayerMP
                            && x.getDistanceSqToCenter(b)<100D&&inTemple(w,s,a,(EntityPlayerMP)x))
                        x.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE,105,1,false,false));
                    tell(p,"pulse");
                }
            }
        }else if(s.meta==5){
            int part=n.getInteger("Part");
            if(index==mana(part,count)){part++;n.setInteger("Part",part);}
            complete=part>=count;
            if(!complete)tell(p,"mana",mana(part,count)+1);
        }else if(s.meta==7){
            int bits=n.getInteger("Mask")^linkedFrost(index,count);
            n.setInteger("Mask",bits);
            complete=bits==targetFrost(count);
            if(!complete)tell(p,"frost");
        }else if(s.meta==9){
            int bits=n.getInteger("Mask")|(1<<index);
            n.setInteger("Mask",bits);
            tell(p,bits==mask(count)?"thorns.hold":"thorns");
        }else if(s.meta==15){
            if(hall==0||index==shadow(n,count)){
                n.setInteger("Shadow",index);
                complete=true;
            }else tell(p,"shadow.index",shadow(n,count)+1);
        }
        dirty(w);
        sound(w,b,complete);
        if(complete)advance(w,s,a,n,p);
        else refresh(w,s,a,n);
    }

    private static BlockPos spawn(RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,int i){
        BlockPos[] spots=a.spawns[i];
        if(spots.length>0)return s.origin.add(spots[0]);
        RuneTempleArchitecture.Rect r=a.rooms[i];
        return s.origin.add((r.x0+r.x1)/2,r.floor+1,(r.z0+r.z1)/2);
    }
    private static void place(EntityLiving e,BlockPos b){
        e.setLocationAndAngles(b.getX()+.5,b.getY(),b.getZ()+.5,e.rotationYaw,0);
        if(e instanceof EntityCreature)((EntityCreature)e).setHomePosAndDistance(b,12);
    }
    private static void ensureActor(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,NBTTagCompound n,EntityPlayerMP p){
        int m=n.getInteger("Mode");
        if(m==DUEL&&n.getBoolean("Intercepted")||m==START)return;
        EntityLiving existing=actor(w,n);
        if(existing!=null)return;
        if(n.hasUniqueId("Actor")&&w.getEntityFromUuid(n.getUniqueId("Actor"))!=null)return;
        BlockPos from=s.origin.add(0,a.minY,0), through=s.origin.add(a.span-1,a.maxY,a.span-1);
        if(!w.isAreaLoaded(from,through))return;
        long now=w.getTotalWorldTime();
        if(n.hasUniqueId("Actor")){
            long since=n.getLong("Missing");
            if(since==0){n.setLong("Missing",now);dirty(w);return;}
            if(now-since<80L)return;
        }
        int hall=m==RACING?Math.min(a.rooms.length-1,n.getInteger("Rival")):a.rooms.length-1;
        EntityLiving mob=m==GUARDIAN?(s.meta==6?EntityStoneIdol.create(w):EntityRoyalHalberd.create(w))
                :EntityMercenary.create(w,(s.meta==4?EntityMercenary.Kind.ASSASSIN:EntityMercenary.Kind.GUARD).ordinal());
        if(n.hasUniqueId("Actor"))mob.setUniqueId(n.getUniqueId("Actor"));
        mob.enablePersistence();
        mob.getEntityData().setLong(MOB_SITE,s.origin.toLong());
        mob.getEntityData().setUniqueId(MOB_RUN,n.getUniqueId("Id"));
        if(m==RACING){
            mob.setEntityInvulnerable(true);
            mob.setGlowing(true);
        }else if(m==DUEL)hostile((EntityMercenary)mob,p,n);
        else mob.setAttackTarget(p);
        BlockPos[] options=a.spawns[hall];
        int max=Math.max(1,options.length);
        for(int j=0;j<max;j++){
            BlockPos at=options.length>0?s.origin.add(options[j]):spawn(s,a,hall);
            place(mob,at);
            if(!w.getCollisionBoxes(mob,mob.getEntityBoundingBox()).isEmpty()
                    ||!w.checkNoEntityCollision(mob.getEntityBoundingBox()))continue;
            if(w.spawnEntity(mob)){
                n.setUniqueId("Actor",mob.getUniqueID());n.removeTag("Missing");dirty(w);
            }
            return;
        }
    }
    private static void followPartner(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,NBTTagCompound n,long now){
        if(n.getInteger("Mode")!=RACING||n.getLong("PartnerTick")==now)return;
        n.setLong("PartnerTick",now);
        EntityLiving leader=actor(w,n);
        if(leader==null)return;
        boolean known=n.hasUniqueId(PARTNER);
        Entity found=known?w.getEntityFromUuid(n.getUniqueId(PARTNER)):null;
        if(found instanceof EntityLiving&&((EntityLiving)found).isEntityAlive()){
            EntityLiving follower=(EntityLiving)found;
            if(follower.getDistanceSq(leader)>4.0D)
                follower.getNavigator().tryMoveToEntityLiving(leader,s.meta==4?1.06D:1.27D);
            else follower.getNavigator().clearPath();
            return;
        }
        if(found!=null||!w.isAreaLoaded(s.origin.add(0,a.minY,0),s.origin.add(a.span-1,a.maxY,a.span-1)))return;
        if(known){
            long since=n.getLong(PARTNER_MISSING);
            if(since==0L){n.setLong(PARTNER_MISSING,now);dirty(w);return;}
            if(now-since<80L)return;
        }
        int hall=room(a,leader.getPosition().subtract(s.origin));
        if(hall<0)return;
        EntityMercenary mob=EntityMercenary.create(w,(s.meta==4?EntityMercenary.Kind.ARCHER:EntityMercenary.Kind.MAGE).ordinal());
        if(known)mob.setUniqueId(n.getUniqueId(PARTNER));
        mob.enablePersistence();
        mob.setEntityInvulnerable(true);mob.setGlowing(true);
        mob.getEntityData().setLong(MOB_SITE,s.origin.toLong());
        mob.getEntityData().setUniqueId(MOB_RUN,n.getUniqueId("Id"));
        BlockPos best=null;
        double closest=Double.MAX_VALUE;
        for(BlockPos option:a.spawns[hall]){
            BlockPos b=s.origin.add(option);
            place(mob,b);
            if(!w.getCollisionBoxes(mob,mob.getEntityBoundingBox()).isEmpty()
                    ||!w.checkNoEntityCollision(mob.getEntityBoundingBox()))continue;
            double distance=leader.getDistanceSqToCenter(b);
            if(distance<closest){best=b;closest=distance;}
        }
        if(best!=null){
            place(mob,best);
            if(w.spawnEntity(mob)){
                n.setUniqueId(PARTNER,mob.getUniqueID());n.removeTag(PARTNER_MISSING);dirty(w);
            }
        }
    }
    private static boolean racingMercenary(Entity body){
        if(!(body instanceof EntityMercenary)||!body.getEntityData().hasUniqueId(MOB_RUN)
                ||!(body.world instanceof WorldServer)||body.dimension!=0)return false;
        RuneTempleIndex.Site site=RuneTempleIndex.get((WorldServer)body.world)
                .find(BlockPos.fromLong(body.getEntityData().getLong(MOB_SITE)));
        if(site==null)return false;
        NBTTagCompound run=site.state.getCompoundTag(RUN);
        return race(site.meta)&&hasRun(run)&&run.getUniqueId("Id").equals(body.getEntityData().getUniqueId(MOB_RUN));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void raceTalk(PlayerInteractEvent.EntityInteract e){
        if(racingMercenary(e.getTarget()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void raceTalkSpecific(PlayerInteractEvent.EntityInteractSpecific e){
        if(racingMercenary(e.getTarget()))e.setCanceled(true);
    }
    private static void hostile(EntityMercenary e,EntityPlayerMP p,NBTTagCompound n){
        e.setEntityInvulnerable(false);e.setGlowing(false);
        // Not a hireable member; slot -1 prevents writing to an unrelated player company.
        e.waitAt(n.getUniqueId("Id"),p.getUniqueID(),-1);
        e.turnTraitor(p);
    }
    private static void duel(WorldServer w,RuneTempleIndex.Site s,RuneTempleArchitecture.Plan a,NBTTagCompound n,EntityPlayerMP p){
        if(n.getInteger("Mode")==DUEL)return;
        n.setInteger("Mode",DUEL);
        retreat(w,n);
        EntityLiving mob=actor(w,n);
        if(mob instanceof EntityMercenary){
            place(mob,spawn(s,a,a.rooms.length-1));
            hostile((EntityMercenary)mob,p,n);
        }
        tell(p,"race.partner.retreat");
        dirty(w);
    }
    private static void hint(EntityPlayerMP p,RuneTempleArchitecture.Plan a,NBTTagCompound n,int hall){
        int count=a.controls[hall].length;
        if(race(a.meta)){
            if(n.getInteger("Mode")==DUEL)tell(p,"race.intercept");
            else if(n.getInteger("Mode")==RACING)tell(p,"race.time",
                    Math.max(0,(n.getLong("Deadline")-p.world.getTotalWorldTime()+19)/20),n.getInteger("Rival"),trialHalls(a));
            else tell(p,"race.ready");
        }else if(a.meta==5&&count>0)tell(p,"mana",mana(Math.min(count-1,n.getInteger("Part")),count)+1);
        else if(a.meta==7)tell(p,"frost");
        else if(a.meta==9)tell(p,n.getInteger("Mask")==mask(count)?"thorns.hold":"thorns");
        else if(a.meta==15){
            if(hall==0)tell(p,"shadow");
            else if(count>0)tell(p,"shadow.index",shadow(n,count)+1);
        }else tell(p,a.meta==6?"thunder":"flame");
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof EntityPlayerMP)||e.player.ticksExisted%10!=0)return;
        EntityPlayerMP p=(EntityPlayerMP)e.player;
        if(p.dimension!=0||!player(p))return;
        WorldServer w=p.getServerWorld();
        RuneTempleIndex.Site s=RuneTempleIndex.get(w).find(p.getPosition());
        if(s==null)return;
        RuneTempleArchitecture.Plan a=s.plan();
        if(a==null||RuneItem.decommissioned(s.meta)||!inTemple(w,s,a,p))return;
        NBTTagCompound n=s.state.getCompoundTag(RUN);
        long now=w.getTotalWorldTime();
        int current=room(a,p.getPosition().subtract(s.origin));
        if(hasRun(n)&&now-n.getLong("Last")>ABANDON){reset(w,s,a,n);tell(p,"reset");return;}
        if(hasRun(n)){
            n.setLong("Last",now);
            if(p.ticksExisted%40==0)dirty(w);
            if(current<0)return;
            register(n,p);
            if(race(s.meta)&&n.getInteger("Mode")==RACING){
                if(now>=n.getLong("Deadline"))duel(w,s,a,n,p);
                else if(n.getLong("RivalTick")!=now){
                    n.setLong("RivalTick",now);
                    EntityLiving rival=actor(w,n);
                    int step=n.getInteger("Rival");
                    if(rival!=null&&step<trialHalls(a)){
                        BlockPos[] ways=pads(a,step);
                        BlockPos b=ways.length==0?spawn(s,a,step):s.origin.add(ways[0]);
                        if(rival.getDistanceSqToCenter(b)<=5D){
                            n.setInteger("Rival",++step);dirty(w);
                            if(step>=trialHalls(a))duel(w,s,a,n,p);
                        }else rival.getNavigator().tryMoveToXYZ(b.getX()+.5,b.getY(),b.getZ()+.5,s.meta==4?1D:1.2D);
                    }
                }
            }
            ensureActor(w,s,a,n,p);
            if(race(s.meta))followPartner(w,s,a,n,now);
            if(s.meta==9&&current==stage(n)){
                BlockPos[] controls=pads(a,current);
                int bits=n.getInteger("Mask");
                if(bits!=mask(controls.length)&&!p.isCreative()&&p.onGround){
                    NBTTagCompound cooldowns=n.getCompoundTag("ThornCooldown");
                    String id=p.getUniqueID().toString();
                    if(now>=cooldowns.getLong(id)&&(cooldowns.hasKey(id)||cooldowns.getSize()<64))
                        for(int j=0;j<controls.length;j++){
                            if((bits&(1<<j))!=0)continue;
                            BlockPos b=s.origin.add(controls[j]);
                            double dx=p.posX-b.getX()-.5D,dz=p.posZ-b.getZ()-.5D;
                            if(dx*dx+dz*dz>.95D*.95D||Math.abs(p.posY-b.getY())>1.05D||!device(w,b,false))continue;
                            cooldowns.setLong(id,now+80L);n.setTag("ThornCooldown",cooldowns);dirty(w);
                            p.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS,25,0,false,false));
                            sound(w,b,false);tell(p,"thorns.snag");break;
                        }
                }
                if(controls.length>0&&bits==mask(controls.length)){
                    BlockPos seal=s.origin.add(controls[controls.length-1]);
                    if(p.isSneaking()&&p.onGround&&p.getDistanceSqToCenter(seal)<=2D){
                        if(!n.hasUniqueId("HoldBy")||now-n.getLong("HoldTick")>11L){
                            n.setUniqueId("HoldBy",p.getUniqueID());n.setLong("Hold",now);
                        }
                        if(p.getUniqueID().equals(n.getUniqueId("HoldBy"))){
                            n.setLong("HoldTick",now);
                            if(now-n.getLong("Hold")>=40L){advance(w,s,a,n,p);return;}
                        }
                    }
                }
            }
        }
        if(p.ticksExisted%40==0&&current==stage(n)&&!s.state.getCompoundTag(WON).getBoolean(p.getUniqueID().toString()))
            hint(p,a,n,current);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void killed(LivingDeathEvent e){
        Entity body=e.getEntityLiving();
        if(!(body.world instanceof WorldServer)||body.dimension!=0)return;
        WorldServer w=(WorldServer)body.world;
        if(body instanceof EntityPlayerMP){
            RuneTempleIndex.Site site=RuneTempleIndex.get(w).find(body.getPosition());
            if(site==null||RuneItem.decommissioned(site.meta))return;
            RuneTempleArchitecture.Plan plan=site.plan();
            NBTTagCompound attempt=site.state.getCompoundTag(RUN);
            if(plan==null||!hasRun(attempt)
                    ||!attempt.getCompoundTag("Members").getBoolean(body.getUniqueID().toString()))return;
            for(EntityPlayer other:w.playerEntities)if(other!=body&&other instanceof EntityPlayerMP
                    &&inTemple(w,site,plan,(EntityPlayerMP)other))return;
            reset(w,site,plan,attempt);
            body.sendMessage(new TextComponentTranslation("necrocraft.temple.reset.death"));
            return;
        }
        if(!body.getEntityData().hasUniqueId(MOB_RUN))return;
        RuneTempleIndex.Site s=RuneTempleIndex.get(w).find(BlockPos.fromLong(body.getEntityData().getLong(MOB_SITE)));
        if(s==null)return;
        RuneTempleArchitecture.Plan a=s.plan();
        NBTTagCompound n=s.state.getCompoundTag(RUN);
        if(a==null||RuneItem.decommissioned(s.meta)||!hasRun(n)||!n.getUniqueId("Id").equals(body.getEntityData().getUniqueId(MOB_RUN))
                ||!n.hasUniqueId("Actor")||!body.getUniqueID().equals(n.getUniqueId("Actor")))return;
        Entity attacker=e.getSource().getTrueSource();
        if(!(attacker instanceof EntityPlayerMP)){
            UUID owner=attacker instanceof EntityLiving?Servants.ownerOf((EntityLiving)attacker):null;
            if(owner==null&&attacker instanceof IEntityOwnable)owner=((IEntityOwnable)attacker).getOwnerId();
            attacker=owner==null?null:w.getPlayerEntityByUUID(owner);
            if(!(attacker instanceof EntityPlayerMP)||
                    !n.getCompoundTag("Members").getBoolean(attacker.getUniqueID().toString()))return;
        }
        if(!(attacker instanceof EntityPlayerMP)||!inTemple(w,s,a,(EntityPlayerMP)attacker))return;
        EntityPlayerMP p=(EntityPlayerMP)attacker;
        register(n,p);
        if(n.getInteger("Mode")==GUARDIAN)finish(w,s,a,n);
        else if(n.getInteger("Mode")==DUEL){
            n.setBoolean("Intercepted",true);dirty(w);
            if(stage(n)>=trialHalls(a))finish(w,s,a,n);
            else tell(p,"race.recovered");
        }
    }
    @SubscribeEvent public static void leash(LivingUpdateEvent e){
        if(!(e.getEntityLiving() instanceof EntityLiving))return;
        EntityLiving mob=(EntityLiving)e.getEntityLiving();
        if(!(mob.world instanceof WorldServer)||mob.dimension!=0||mob.ticksExisted%20!=0||!mob.getEntityData().hasUniqueId(MOB_RUN))return;
        WorldServer w=(WorldServer)mob.world;
        RuneTempleIndex.Site s=RuneTempleIndex.get(w).find(BlockPos.fromLong(mob.getEntityData().getLong(MOB_SITE)));
        if(s==null||RuneItem.decommissioned(s.meta)){mob.setDead();return;}
        RuneTempleArchitecture.Plan a=s.plan();
        NBTTagCompound n=s.state.getCompoundTag(RUN);
        int mode=n.getInteger("Mode");
        boolean partner=n.hasUniqueId(PARTNER)&&mob.getUniqueID().equals(n.getUniqueId(PARTNER));
        boolean lead=n.hasUniqueId("Actor")&&mob.getUniqueID().equals(n.getUniqueId("Actor"));
        if(a==null||!hasRun(n)||!n.getUniqueId("Id").equals(mob.getEntityData().getUniqueId(MOB_RUN))
                ||(!lead&&!(partner&&mode==RACING))
                ||w.getTotalWorldTime()-n.getLong("Last")>ABANDON){
            mob.setDead();return;
        }
        if(partner){
            BlockPos local=mob.getPosition().subtract(s.origin);
            if(local.getX()<1||local.getX()>a.span-2||local.getZ()<1||local.getZ()>a.span-2||local.getY()<a.minY||local.getY()>a.maxY)
                mob.setDead();
            return;
        }
        if(mode==DUEL&&n.getBoolean("Intercepted")){mob.setDead();return;}
        int hall=mode==RACING?Math.min(a.rooms.length-1,n.getInteger("Rival")):a.rooms.length-1;
        BlockPos rel=mob.getPosition().subtract(s.origin);
        boolean outside=rel.getX()<1||rel.getX()>a.span-2||rel.getZ()<1||rel.getZ()>a.span-2||rel.getY()<a.minY||rel.getY()>a.maxY;
        if(outside||mode!=RACING&&!range(a.rooms[hall],rel)){
            mob.getNavigator().clearPath();place(mob,spawn(s,a,hall));
        }
        if(mode==DUEL&&mob instanceof EntityMercenary){
            EntityMercenary rival=(EntityMercenary)mob;
            EntityPlayer leader=rival.leader()==null?null:w.getPlayerEntityByUUID(rival.leader());
            if(!(leader instanceof EntityPlayerMP)||!inTemple(w,s,a,(EntityPlayerMP)leader))
                for(EntityPlayer other:w.playerEntities)if(other instanceof EntityPlayerMP&&inTemple(w,s,a,(EntityPlayerMP)other)){
                    hostile(rival,(EntityPlayerMP)other,n);break;
                }
        }
    }
}
