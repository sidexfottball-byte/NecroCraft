package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** The four revised runes; authority and all eligibility decisions stay on the server. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RuneCombatEffects {
    private static final int BLOOD=4,FROST=7,FLAME=8,THORNS=9;
    private static final String BLOOD_READY="RuneBloodReady",FROST_READY="RuneFrostReady",
            FLAME_READY="RuneFlameReady",SPIKES_READY="RuneSpikesReady",FROST_TARGET="NecroFrostTargetReady";
    private static final String FLAME_DAMAGE="necroRuneFlame",SPIKES_DAMAGE="necroRuneSpikes";
    private static final int FROST_WINDOW=35,FROST_CD=50,FLAME_WINDOW=60,FLAME_CD=70,SPIKES_WARN=7,SPIKES_CD=100;
    private static final float FROST_EXTRA=1F,FLAME_HIT=1F,SPIKES_HIT=3F,RANGE=3F;
    private static final Random BLOOD_RANDOM=new Random();
    private static final Map<WorldServer,Runtime> RUNNING=new WeakHashMap<>();
    private RuneCombatEffects() {}

    private static final class Runtime {
        final Map<UUID,Swing> swings=new HashMap<>();
        final List<Impact> waiting=new ArrayList<>();
        final Map<UUID,Burn> burns=new LinkedHashMap<>();
        final List<Pulse> pulses=new ArrayList<>();
    }
    private static final class Swing {
        final UUID victim;
        final long tick;
        Swing(UUID victim,long tick){this.victim=victim;this.tick=tick;}
    }
    private static final class Impact {
        final EntityPlayerMP player;
        final EntityLivingBase subject;
        final EntityLivingBase aggressor;
        final LivingDamageEvent event;
        final float before, oldAmount;
        final boolean frost,retaliate;
        float extra=FROST_EXTRA;
        Impact(EntityPlayerMP player,EntityLivingBase subject,EntityLivingBase aggressor,LivingDamageEvent event,
                float oldAmount,boolean frost,boolean retaliate){
            this.player=player;this.subject=subject;this.aggressor=aggressor;this.event=event;
            before=subject.getHealth();this.oldAmount=oldAmount;this.frost=frost;this.retaliate=retaliate;
        }
        float actual() {
            if(event.isCanceled()||!(event.getAmount()>0)||!Float.isFinite(event.getAmount()))return 0F;
            return Math.max(0F,Math.min(event.getAmount(),before-subject.getHealth()));
        }
    }
    private static final class Burn {
        final UUID owner,target;
        final long expires;
        long pulse;
        Burn(EntityPlayerMP owner,EntityLivingBase target,long now){
            this.owner=owner.getUniqueID();this.target=target.getUniqueID();expires=now+FLAME_WINDOW;pulse=now+12;
        }
    }
    private static final class Pulse {
        final UUID owner, aggressor;
        final Vec3d at;
        final BlockPos floor;
        final long strike;
        final float radius;
        Pulse(EntityPlayerMP owner,EntityLivingBase from,Vec3d at,BlockPos floor,long strike,float radius){
            this.owner=owner.getUniqueID();aggressor=from.getUniqueID();this.at=at;this.floor=floor;this.strike=strike;this.radius=radius;
        }
    }

    private static boolean has(BestiaryProgress progress,int meta) {
        if(progress==null)return false;
        for(int i:RuneItem.worn(progress))if(i==meta)return true;
        return false;
    }
    private static long clock(WorldServer w){
        WorldServer root=w.getMinecraftServer().getWorld(0);
        return root==null?w.getTotalWorldTime():root.getTotalWorldTime();
    }
    private static boolean ready(BestiaryProgress progress,String key,long now){
        return RuneRules.ready(now,progress.system.getLong(key));
    }
    private static boolean live(EntityLivingBase e){
        return e!=null&&!e.isDead&&e.isEntityAlive()&&(!(e instanceof EntityPlayerMP)||!((EntityPlayerMP)e).isSpectator());
    }
    /** The damage source of a rune's own secondary hits; other runes ignore it, so nothing triggers itself. */
    static DamageSource damage(String kind,EntityPlayerMP owner){return new RuneDamage(kind,owner,false);}

    static boolean hostile(EntityPlayerMP owner,EntityLivingBase other) {
        if(other==null||other==owner||other.world!=owner.world||other instanceof EntityPlayerMP
                ||owner.isOnSameTeam(other)||other.isOnSameTeam(owner)||Servants.ownerOf(other)!=null
                ||other instanceof IEntityOwnable&&((IEntityOwnable)other).getOwnerId()!=null
                ||other instanceof EntityGoblinTrader)return false;
        if(other instanceof EntityMercenary) {
            EntityMercenary mercenary=(EntityMercenary)other;
            return mercenary.traitor()&&mercenary.getAttackTarget()==owner;
        }
        return other instanceof IMob;
    }
    private static boolean legalPlayer(EntityPlayerMP owner,EntityLivingBase target){
        if(!(target instanceof EntityPlayerMP)||!live(owner)||!live(target)||target==owner||target.world!=owner.world)return false;
        EntityPlayerMP other=(EntityPlayerMP)target;
        return owner.getServer()!=null&&owner.getServer().isPVPEnabled()
                &&!HunterTeam.together(owner,other)&&owner.canAttackPlayer(other)&&other.canAttackPlayer(owner);
    }
    static boolean ownDamage(DamageSource source) {
        return source instanceof RuneDamage;
    }
    private static final class RuneDamage extends EntityDamageSource {
        RuneDamage(String kind,EntityPlayerMP owner,boolean fire){
            super(kind,owner);
            if(fire)setFireDamage();
        }
    }
    private static float bloodHeal(float actual,float missing){
        return Math.max(0F,Math.min(missing,Math.min(2F,actual*.25F)));
    }

    /** Only an actual direct melee swing arms outgoing runes, not a projectile or a derived rune hit. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void swing(AttackEntityEvent e){
        if(!(e.getEntityPlayer() instanceof EntityPlayerMP)||!(e.getEntityPlayer().world instanceof WorldServer))return;
        EntityPlayerMP owner=(EntityPlayerMP)e.getEntityPlayer();
        WorldServer w=owner.getServerWorld();
        Entity target=e.getTarget();
        Runtime old=RUNNING.get(w);
        if(old!=null)old.swings.remove(owner.getUniqueID());
        if(!live(owner)||!(target instanceof EntityLivingBase)||!live((EntityLivingBase)target)||!hostile(owner,(EntityLivingBase)target))return;
        BestiaryProgress progress=BestiaryProgress.get(owner);
        if(!has(progress,BLOOD)&&!has(progress,FROST)&&!has(progress,FLAME))return;
        RUNNING.computeIfAbsent(w,k->new Runtime()).swings.put(owner.getUniqueID(),
                new Swing(target.getUniqueID(),w.getTotalWorldTime()));
    }

    /** This callback is already after armor/absorption, but earlier than the mod's LOWEST boss phase caps. */
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void receipt(LivingDamageEvent e){
        EntityLivingBase target=e.getEntityLiving();
        DamageSource src=e.getSource();
        Entity from=src.getTrueSource();
        float amount=e.getAmount();
        if(!(target.world instanceof WorldServer)||!live(target)||!(amount>0F)||!Float.isFinite(amount)
                ||from==null||from==target||ownDamage(src))return;
        WorldServer w=(WorldServer)target.world;
        // A plate on a rune that has no attack of its own makes every melee hit one point stronger.
        if(from instanceof EntityPlayerMP && from==src.getImmediateSource() && "player".equals(src.getDamageType())
                && hostile((EntityPlayerMP)from,target)){
            int bonus=plateBonus(BestiaryProgress.get((EntityPlayerMP)from));
            if(bonus>0){e.setAmount(amount+bonus);amount=e.getAmount();}
        }
        Runtime state=RUNNING.get(w);
        if(from instanceof EntityPlayerMP && from==src.getImmediateSource() && "player".equals(src.getDamageType())
                &&state!=null && state.waiting.size()<128){
            EntityPlayerMP player=(EntityPlayerMP)from;
            Swing swing=state.swings.get(player.getUniqueID());
            if(swing!=null&&swing.tick==w.getTotalWorldTime()&&swing.victim.equals(target.getUniqueID())
                    &&hostile(player,target)&&live(player)){
                state.swings.remove(player.getUniqueID());
                BestiaryProgress progress=BestiaryProgress.get(player);
                long now=clock(w);
                boolean icy=has(progress,FROST)&&ready(progress,FROST_READY,now)
                        &&RuneRules.ready(now,target.getEntityData().getLong(FROST_TARGET));
                if(icy)for(Impact before:state.waiting)
                    if(before.frost&&(before.player==player||before.subject==target)){icy=false;break;}
                float extra=FrostSocketStorage.isWorn(progress)?FROST_EXTRA*2F:FROST_EXTRA;
                if(icy)e.setAmount(amount+extra);
                Impact hit=new Impact(player,target,null,e,amount,icy,false);
                hit.extra=extra;
                state.waiting.add(hit);
            }
        }
        if(target instanceof EntityPlayerMP&&from instanceof EntityLivingBase){
            EntityPlayerMP owner=(EntityPlayerMP)target;
            EntityLivingBase attacker=(EntityLivingBase)from;
            BestiaryProgress progress=BestiaryProgress.get(owner);
            if(!has(progress,THORNS)||!ready(progress,SPIKES_READY,clock(w))
                    ||(!hostile(owner,attacker)&&!legalPlayer(owner,attacker)))return;
            if(state==null)state=RUNNING.computeIfAbsent(w,k->new Runtime());
            if(state.waiting.size()<128)state.waiting.add(new Impact(owner,target,attacker,e,amount,false,true));
        }
    }

    private static void commit(WorldServer w,Runtime state,Impact impact){
        EntityPlayerMP owner=impact.player;
        EntityLivingBase target=impact.subject;
        float loss=impact.actual();
        if(!live(owner)||owner.world!=w||target.world!=w||!(loss>0F))return;
        BestiaryProgress progress=BestiaryProgress.get(owner);
        if(progress==null)return;
        long now=clock(w);
        if(impact.retaliate){
            if(has(progress,THORNS)&&ready(progress,SPIKES_READY,now)
                    &&(hostile(owner,impact.aggressor)||legalPlayer(owner,impact.aggressor)))
                armPulse(w,state,owner,impact.aggressor,progress,now);
            return;
        }
        if(!hostile(owner,target))return;
        if(has(progress,BLOOD)&&ready(progress,BLOOD_READY,now)){
            float heal=bloodHeal(loss,owner.getMaxHealth()-owner.getHealth());
            if(heal>0F){
                float prior=owner.getHealth();
                if(BLOOD_RANDOM.nextFloat()<(RuneInserts.isWorn(progress,BLOOD)?.5F:.35F))owner.heal(heal);
                boolean healed=owner.getHealth()>prior;
                progress.system.setLong(BLOOD_READY,now+(healed?40:8));
                if(healed)RuneCombatFx.blood(w,target,owner,RuneInserts.isWorn(progress,BLOOD));
            }
        }
        if(impact.frost && has(progress,FROST)&&live(target)&&impact.event.getAmount()>=impact.oldAmount+impact.extra){
            progress.system.setLong(FROST_READY,now+FROST_CD);
            target.getEntityData().setLong(FROST_TARGET,now+FROST_CD);
            target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS,FROST_WINDOW,1,false,false));
            RuneCombatFx.frost(w,target);
            // the ice star opens where the first icicle lands
            RuneCombatFx.shape(w,RuneShapes.FROST,FrostSocketStorage.isWorn(progress),target.getEntityId(),
                    new Vec3d(target.posX,target.posY,target.posZ),Vec3d.ZERO,6);
            frostFlanks(w,owner,target,now,FrostSocketStorage.isWorn(progress));
        }
        if(live(target)&&has(progress,FLAME)&&ready(progress,FLAME_READY,now)
                &&ignite(w,state,owner,target))progress.system.setLong(FLAME_READY,now+(RuneInserts.isWorn(progress,FLAME)?50:FLAME_CD));
    }

    private static int plateBonus(BestiaryProgress progress){
        if(progress==null)return 0;
        int n=0;
        for(int kind:new int[]{BLOOD,13,14,15})if(has(progress,kind)&&RuneInserts.isWorn(progress,kind))n++;
        return n;
    }

    /** Frost drops one more icicle beside the target; with its plate it drops three more. Each flank hits another enemy. */
    private static void frostFlanks(WorldServer world,EntityPlayerMP owner,EntityLivingBase primary,long now,boolean plated) {
        Vec3d at=primary.getPositionVector();
        double dx=at.x-owner.posX,dz=at.z-owner.posZ,len=Math.hypot(dx,dz);
        if(len<.05 || !Double.isFinite(len))return;
        UUID primaryId=primary.getUniqueID(), hit=null;
        double[][] spots={{-dz/len,dx/len},{dz/len,-dx/len},{dx/len,dz/len}};
        int placed=0,want=plated?3:1;
        float flank=plated?FROST_EXTRA*2F:FROST_EXTRA;
        for(double[] spot:spots){
            if(placed>=want)break;
            double x=at.x+spot[0]*1.85,z=at.z+spot[1]*1.85;
            Vec3d point=frostGround(world,x,z,at.y);
            if(point==null || !frostSight(world,at.addVector(0,.22,0),point.addVector(0,.22,0)))continue;
            net.minecraft.util.math.RayTraceResult roof=world.rayTraceBlocks(
                    point.addVector(0,.06,0),point.addVector(0,4.42,0),false,true,false);
            float fallHeight=(float)(roof==null?3.55:Math.min(3.55,roof.hitVec.y-point.y-.86));
            if(fallHeight<.57F)continue; // neither a side shard nor its hit crosses a low ceiling.
            RuneCombatFx.frostAt(world,point,fallHeight);
            placed++;
            final UUID previous=hit;
            List<EntityLivingBase> candidates=world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(point.x-1.10,point.y-.55,point.z-1.10,
                    point.x+1.10,point.y+1.0,point.z+1.10),e->{
                        if(!live(e)||!hostile(owner,e)||e instanceof EntityMercenary
                                ||e instanceof net.minecraft.entity.monster.EntityEnderman
                                ||e instanceof net.minecraft.entity.monster.EntityPigZombie
                                ||e instanceof net.minecraft.entity.player.EntityPlayer
                                ||primaryId.equals(e.getUniqueID()) || e.getUniqueID().equals(previous)
                                ||!RuneRules.ready(now,e.getEntityData().getLong(FROST_TARGET))
                                ||Math.abs(e.posY-point.y)>.55 || e.getDistanceSq(point.x,e.posY,point.z)>1.21
                                ||!world.isBlockLoaded(e.getPosition()))return false;
                        Vec3d body=e.getPositionVector().addVector(0,Math.min(.8,e.height*.5),0);
                        return owner.canEntityBeSeen(e)&&frostSight(world,point.addVector(0,.22,0),body);
                    });
            candidates.sort(Comparator.comparingDouble((EntityLivingBase e)->e.getDistanceSq(point.x,e.posY,point.z))
                .thenComparingInt(Entity::getEntityId));
            if(!candidates.isEmpty()){
                EntityLivingBase enemy=candidates.get(0);
                hit=enemy.getUniqueID();
                float hp=enemy.getHealth();
                DamageSource source=new RuneDamage("necroRuneFrostFlank",owner,false).setDamageBypassesArmor();
                if(enemy.attackEntityFrom(source,flank) && enemy.getHealth()<hp){
                    enemy.getEntityData().setLong(FROST_TARGET,now+FROST_CD);
                    if(live(enemy))enemy.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS,FROST_WINDOW,1,false,false));
                }
            }
        }
    }

    private static Vec3d frostGround(WorldServer w,double x,double z,double refY){
        BlockPos low=new BlockPos(x-.24,refY-1.56,z-.24), high=new BlockPos(x+.24,refY+1.1,z+.24);
        if(!w.isAreaLoaded(low,high))return null;
        net.minecraft.util.math.RayTraceResult hit=w.rayTraceBlocks(
            new Vec3d(x,refY+.57,z),new Vec3d(x,refY-.57,z),false,true,false);
        if(hit==null||hit.typeOfHit!=net.minecraft.util.math.RayTraceResult.Type.BLOCK
                ||hit.sideHit!=net.minecraft.util.EnumFacing.UP||Math.abs(hit.hitVec.y-refY)>.55)return null;
        double y=hit.hitVec.y;
        return w.getCollisionBoxes(null,new AxisAlignedBB(x-.21,y+.015,z-.21,x+.21,y+.92,z+.21)).isEmpty()
            ?new Vec3d(x,y,z):null;
    }
    private static boolean frostSight(WorldServer w,Vec3d from,Vec3d to){
        BlockPos low=new BlockPos(Math.min(from.x,to.x),Math.min(from.y,to.y),Math.min(from.z,to.z));
        BlockPos high=new BlockPos(Math.max(from.x,to.x),Math.max(from.y,to.y),Math.max(from.z,to.z));
        return w.isAreaLoaded(low,high)&&w.rayTraceBlocks(from,to,false,true,false)==null;
    }

    private static boolean flammable(EntityLivingBase e){
        return live(e)&&!e.isImmuneToFire()&&!e.isPotionActive(MobEffects.FIRE_RESISTANCE)&&!e.isWet();
    }
    private static boolean addBurn(WorldServer w,Runtime state,EntityPlayerMP owner,EntityLivingBase victim,EntityLivingBase ignition){
        UUID id=victim.getUniqueID();
        if(!flammable(victim)||state.burns.size()>=128||state.burns.containsKey(id))return false;
        state.burns.put(id,new Burn(owner,victim,w.getTotalWorldTime()));
        RuneCombatFx.flame(w,victim,FLAME_WINDOW,ignition);
        RuneCombatFx.shape(w,RuneShapes.FLAME,RuneInserts.isWorn(BestiaryProgress.get(owner),FLAME),victim.getEntityId(),
                new Vec3d(victim.posX,victim.posY,victim.posZ),Vec3d.ZERO,0);
        return true;
    }
    private static boolean ignite(WorldServer w,Runtime state,EntityPlayerMP owner,EntityLivingBase center) {
        // Even when the first enemy is fireproof, nearby eligible enemies can ignite once.
        boolean applied=addBurn(w,state,owner,center,null);
        Vec3d at=center.getPositionVector().addVector(0,center.height*.45,0);
        List<EntityLivingBase> around=w.getEntitiesWithinAABB(EntityLivingBase.class,center.getEntityBoundingBox().grow(RANGE),
            x->x!=center&&flammable(x)&&hostile(owner,x)&&center.getDistanceSq(x)<=RANGE*RANGE);
        around.sort(Comparator.comparingDouble((EntityLivingBase a)->center.getDistanceSq(a)).thenComparingInt(Entity::getEntityId));
        int lit=0;
        for(EntityLivingBase other:around) {
            if(lit>=(RuneInserts.isWorn(BestiaryProgress.get(owner),FLAME)?5:3))break;
            if(visible(w,at,other)&&addBurn(w,state,owner,other,center)){lit++;applied=true;}
        }
        return applied;
    }
    private static boolean visible(WorldServer w,Vec3d at,EntityLivingBase target){
        Vec3d to=new Vec3d(target.posX,target.posY+target.height*.4,target.posZ);
        return w.rayTraceBlocks(at,to,false,true,false)==null;
    }
    private static BlockPos ground(WorldServer w,EntityPlayerMP owner){
        BlockPos first=new BlockPos(owner.posX,owner.posY,owner.posZ);
        for(int i=0;i<3;i++){
            BlockPos at=first.down(i);
            if(!w.isBlockLoaded(at))return null;
            IBlockState s=w.getBlockState(at);
            AxisAlignedBB box=s.getCollisionBoundingBox(w,at);
            if(box!=null&&owner.posY>=at.getY()+box.maxY-.2&&owner.posY<=at.getY()+box.maxY+1.25)return at;
        }
        return null;
    }
    private static void armPulse(WorldServer w,Runtime state,EntityPlayerMP owner,EntityLivingBase attacker,
            BestiaryProgress progress,long now){
        if(state.pulses.size()>=64)return;
        BlockPos p=ground(w,owner);
        if(p==null)return;
        AxisAlignedBB collision=w.getBlockState(p).getCollisionBoundingBox(w,p);
        if(collision==null)return;
        Vec3d at=new Vec3d(owner.posX,p.getY()+collision.maxY+.035,owner.posZ);
        progress.system.setLong(SPIKES_READY,now+SPIKES_CD);
        float radius=ThornsSocketStorage.isWorn(progress)?4F:RANGE;
        state.pulses.add(new Pulse(owner,attacker,at,p,w.getTotalWorldTime()+SPIKES_WARN,radius));
        RuneCombatFx.thorns(w,at,radius,SPIKES_WARN,false);
    }
    // Extending the circle must not pick up idle, conditional vanilla hostiles.
    // The normal radius and the common hostility/PvP rules stay unchanged.
    private static boolean thornsWideBystander(EntityLivingBase mob,EntityPlayerMP owner,UUID aggressor){
        boolean conditional=mob instanceof net.minecraft.entity.monster.EntityEnderman
            || mob instanceof net.minecraft.entity.monster.EntityPigZombie
            || mob.getClass()==net.minecraft.entity.monster.EntitySpider.class && mob.getBrightness()>=.5F;
        return conditional&&!aggressor.equals(mob.getUniqueID())&&((EntityLiving)mob).getAttackTarget()!=owner;
    }
    private static void burst(WorldServer w,Pulse pulse){
        EntityPlayerMP owner=w.getMinecraftServer().getPlayerList().getPlayerByUUID(pulse.owner);
        if(!live(owner)||owner.world!=w||!has(BestiaryProgress.get(owner),THORNS)||!w.isBlockLoaded(pulse.floor))return;
        AxisAlignedBB solid=w.getBlockState(pulse.floor).getCollisionBoundingBox(w,pulse.floor);
        if(solid==null||Math.abs(pulse.floor.getY()+solid.maxY+.035-pulse.at.y)>.3)return;
        RuneCombatFx.thorns(w,pulse.at,pulse.radius,13,true);
        RuneCombatFx.shape(w,RuneShapes.THORN_CRACKS,pulse.radius>RANGE,(int)(pulse.at.x*31+pulse.at.z),pulse.at,Vec3d.ZERO,0);
        AxisAlignedBB area=new AxisAlignedBB(pulse.at.x-pulse.radius,pulse.at.y-1,pulse.at.z-pulse.radius,
                pulse.at.x+pulse.radius,pulse.at.y+1.45,pulse.at.z+pulse.radius);
        List<EntityLivingBase> near=w.getEntitiesWithinAABB(EntityLivingBase.class,area,
                v->live(v)&&(hostile(owner,v)&&(pulse.radius<=RANGE||!thornsWideBystander(v,owner,pulse.aggressor))
                    ||pulse.aggressor.equals(v.getUniqueID())&&legalPlayer(owner,v)));
        near.sort(Comparator.comparingDouble((EntityLivingBase v)->v.getDistanceSq(pulse.at.x,pulse.at.y,pulse.at.z))
                .thenComparingInt(Entity::getEntityId));
        int hits=0;
        for(EntityLivingBase v:near){
            if(hits>=(pulse.radius>RANGE?8:6))break;
            double dx=v.posX-pulse.at.x,dz=v.posZ-pulse.at.z;
            if(dx*dx+dz*dz>pulse.radius*pulse.radius||Math.abs(v.posY-pulse.at.y)>1.35||!visible(w,pulse.at,v))continue;
            v.attackEntityFrom(new RuneDamage(SPIKES_DAMAGE,owner,false),pulse.radius>RANGE?SPIKES_HIT+1F:SPIKES_HIT);
            hits++;
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(TickEvent.WorldTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.world instanceof WorldServer))return;
        WorldServer w=(WorldServer)e.world;
        Runtime state=RUNNING.get(w);
        if(state==null)return;
        long now=w.getTotalWorldTime();
        if(!state.waiting.isEmpty()) {
            List<Impact> receipts=new ArrayList<>(state.waiting);
            state.waiting.clear();
            for(Impact impact:receipts)commit(w,state,impact);
        }
        state.swings.values().removeIf(s->s.tick<=now);
        java.util.Iterator<Burn> burns=state.burns.values().iterator();
        while(burns.hasNext()) {
            Burn burn=burns.next();
            Entity entity=w.getEntityFromUuid(burn.target);
            EntityLivingBase target=entity instanceof EntityLivingBase?(EntityLivingBase)entity:null;
            EntityPlayerMP owner=w.getMinecraftServer().getPlayerList().getPlayerByUUID(burn.owner);
            if(now>=burn.expires){burns.remove();continue;}
            if(!flammable(target)||!live(owner)||owner.world!=w||!hostile(owner,target)
                    ||!has(BestiaryProgress.get(owner),FLAME)){
                if(target!=null)RuneCombatFx.flame(w,target,0);
                burns.remove();continue;
            }
            if(now>=burn.pulse){
                target.attackEntityFrom(new RuneDamage(FLAME_DAMAGE,owner,true),RuneInserts.isWorn(BestiaryProgress.get(owner),FLAME)?2F:FLAME_HIT);
                burn.pulse=now+20L;
            }
        }
        java.util.Iterator<Pulse> pulses=state.pulses.iterator();
        while(pulses.hasNext()){
            Pulse pulse=pulses.next();
            if(now>=pulse.strike){pulses.remove();burst(w,pulse);}
        }
        if(state.swings.isEmpty()&&state.waiting.isEmpty()&&state.burns.isEmpty()&&state.pulses.isEmpty())RUNNING.remove(w);
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload e){
        if(e.getWorld() instanceof WorldServer)RUNNING.remove(e.getWorld());
    }
}
