package studio.osx2.necrocraft;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.IThrowableEntity;

/**
 * A short server-side memory of hostile hits, only within a registered dungeon encounter.
 * This never substitutes a damage source or an owner for the attacker. Scripted actors explicitly
 * consume the memory at a legal decision point, never during an announced action.
 */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class DungeonRetaliation {
    private static final long MEMORY=144L;
    private static final int CAP=6;
    private static final double MAX_RANGE_SQ=64*64;
    private static final Map<EntityLiving,Threat> THREATS=new WeakHashMap<>();

    private DungeonRetaliation() {}

    private static final class Hit {
        final UUID attacker;
        final long at;
        Hit(UUID attacker,long at) { this.attacker=attacker; this.at=at; }
    }

    private static final class Threat {
        final ArrayDeque<Hit> recent=new ArrayDeque<>(CAP);
        @Nullable UUID imposed;
        @Nullable Hit reacted;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent e) {
        if(e.getAmount()>0 && !e.getEntityLiving().world.isRemote && e.getEntityLiving() instanceof EntityLiving)
            remember((EntityLiving)e.getEntityLiving(),e.getSource());
    }

    /** Also used by scripted armor parts whose successful hit doesn't call the vanilla HP damage pipeline. */
    static void remember(EntityLiving victim,DamageSource source) {
        if(!(victim.world instanceof WorldServer) || !victim.isEntityAlive() || source==DamageSource.OUT_OF_WORLD)return;
        EntityLivingBase attacker=attacker(source);
        if(attacker==null || !legal(victim,attacker))return;
        Threat t=THREATS.computeIfAbsent(victim,v->new Threat());
        UUID id=attacker.getUniqueID();
        t.recent.removeIf(hit->hit.attacker.equals(id));
        if(t.recent.size()>=CAP)t.recent.removeLast();
        t.recent.addFirst(new Hit(id,victim.world.getTotalWorldTime()));
    }

    @Nullable static EntityLivingBase attacker(DamageSource source) {
        Entity immediate=source.getImmediateSource();
        if(immediate instanceof EntityLivingBase)return (EntityLivingBase)immediate;
        // A projectile may know its actual caster even when a mod used the caster's player for attribution.
        Entity shooter=null;
        if(immediate instanceof EntityArrow)shooter=((EntityArrow)immediate).shootingEntity;
        else if(immediate instanceof EntityThrowable)shooter=((EntityThrowable)immediate).getThrower();
        else if(immediate instanceof EntityFireball)shooter=((EntityFireball)immediate).shootingEntity;
        else if(immediate instanceof IThrowableEntity)shooter=((IThrowableEntity)immediate).getThrower();
        else if(immediate instanceof EntityAreaEffectCloud)shooter=((EntityAreaEffectCloud)immediate).getOwner();
        if(shooter instanceof EntityLivingBase)return (EntityLivingBase)shooter;
        Entity trueSource=source.getTrueSource();
        return trueSource instanceof EntityLivingBase ? (EntityLivingBase)trueSource : null;
    }

    @Nullable static EntityLivingBase recent(EntityLiving victim,Predicate<EntityLivingBase> allowed) {
        if(!(victim.world instanceof WorldServer))return null;
        Threat t=THREATS.get(victim);
        if(t==null)return null;
        Hit hit=find(victim,t,allowed);
        return hit==null?null:living((WorldServer)victim.world,hit.attacker);
    }

    @Nullable static EntityLivingBase prefer(EntityLiving victim,@Nullable EntityLivingBase otherwise,Predicate<EntityLivingBase> allowed) {
        EntityLivingBase resent=recent(victim,allowed);
        return resent==null?otherwise:resent;
    }

    private static Hit find(EntityLiving victim,Threat t,Predicate<EntityLivingBase> allowed) {
        long now=victim.world.getTotalWorldTime();
        WorldServer w=(WorldServer)victim.world;
        for(Iterator<Hit> i=t.recent.iterator();i.hasNext();) {
            Hit hit=i.next();
            if(now-hit.at>MEMORY || now<hit.at) { i.remove(); continue; }
            EntityLivingBase e=living(w,hit.attacker);
            if(e!=null && legal(victim,e) && allowed.test(e))return hit;
        }
        return null;
    }

    @Nullable private static EntityLivingBase living(WorldServer w,UUID id) {
        Entity e=w.getEntityFromUuid(id);
        return e instanceof EntityLivingBase?(EntityLivingBase)e:null;
    }

    /** Revalidate a scripted, already committed target without needing the short priority memory. */
    static boolean legal(EntityLiving victim,@Nullable EntityLivingBase attacker) {
        if(attacker==null || attacker==victim || victim.world!=attacker.world || !(victim.world instanceof WorldServer)
                || !victim.isEntityAlive() || !attacker.isEntityAlive() || victim.getDistanceSq(attacker)>MAX_RANGE_SQ
                || attacker instanceof FakePlayer || attacker instanceof net.minecraft.entity.item.EntityArmorStand
                || attacker instanceof EntityPlayer && playerExcluded((EntityPlayer)attacker)
                || victim.isOnSameTeam(attacker) || attacker.isOnSameTeam(victim))return false;
        if(victim instanceof EntityGoblin && (((EntityGoblin)victim).truce(attacker)
                || GoblinBrews.hidesFrom((EntityGoblin)victim,attacker)))return false;
        UUID own=owner(victim), foe=owner(attacker);
        if(own!=null && (own.equals(attacker.getUniqueID()) || own.equals(foe))
                || foe!=null && foe.equals(victim.getUniqueID()))return false;

        WorldServer w=(WorldServer)victim.world;
        if(own!=null) {
            EntityPlayer master=player(w,own);
            EntityPlayer rival=attacker instanceof EntityPlayer ? (EntityPlayer)attacker : foe!=null?player(w,foe):null;
            if(master!=null && rival!=null && (master==rival || master.isOnSameTeam(rival) || HunterTeam.together(master,rival)))return false;
            // Do not turn the existing summon system into PvP, override a peaceful order, or bypass PetSafety.
            if(Servants.ownerOf(victim)!=null && !ServantAi.isAttackable(attacker))return false;
        }

        Predicate<EntityLivingBase> room=encounter(victim,own!=null);
        if(room==null && own!=null && attacker instanceof EntityLiving)
            room=encounter((EntityLiving)attacker,false); // an active companion in the same registered fight
        if(room==null || !room.test(victim) || !room.test(attacker))return false;
        // Exclude the registered encounter's friendly roster, not everyone inside the same portal.
        return !sameFamily(victim,attacker,own,foe);
    }

    private static boolean playerExcluded(EntityPlayer p) {
        return p.isSpectator() || p.isCreative() || p.capabilities.disableDamage
                || p.getEntityData().getBoolean("NecroCraftGateFailed");
    }

    @Nullable private static UUID owner(EntityLivingBase e) {
        UUID id=Servants.ownerOf(e);
        if(id!=null)return id;
        if(e instanceof EntityMercenary) {
            EntityMercenary merc=(EntityMercenary)e;
            return merc.state()==EntityMercenary.HIRED ? merc.leader() : null;
        }
        if(e instanceof IEntityOwnable)return ((IEntityOwnable)e).getOwnerId();
        EntitySpiderQueen queen=SpiderQueenEvents.owner(e);
        if(queen!=null)return Servants.ownerOf(queen);
        if(e instanceof EntityIncubatorSpider) {
            EntityIncubator parent=((EntityIncubatorSpider)e).retaliationParent();
            if(parent!=null)return Servants.ownerOf(parent);
        }
        return null;
    }

    @Nullable private static EntityPlayer player(WorldServer w,UUID id) {
        return w.getMinecraftServer()==null?w.getPlayerEntityByUUID(id):w.getMinecraftServer().getPlayerList().getPlayerByUUID(id);
    }

    private static boolean sameFamily(EntityLiving victim,EntityLivingBase attacker,@Nullable UUID own,@Nullable UUID foe) {
        if(own!=null || foe!=null)return false;
        NBTTagCompound a=victim.getEntityData(), b=attacker.getEntityData();
        EntitySpiderQueen queenA=SpiderQueenEvents.owner(victim), queenB=SpiderQueenEvents.owner(attacker);
        if(queenA!=null && (queenA==attacker || queenA==queenB) || queenB!=null && queenB==victim)return true;
        EntityIncubator parentA=victim instanceof EntityIncubatorSpider?((EntityIncubatorSpider)victim).retaliationParent():null;
        EntityIncubator parentB=attacker instanceof EntityIncubatorSpider?((EntityIncubatorSpider)attacker).retaliationParent():null;
        if(parentA!=null && (parentA==attacker || parentA==parentB) || parentB!=null && parentB==victim)return true;
        String towerA=a.getString(EntityNecromancer.MINION_TAG), towerB=b.getString(EntityNecromancer.MINION_TAG);
        if(!towerA.isEmpty() && (towerA.equals(towerB) || towerA.equals(attacker.getUniqueID().toString()))
                || !towerB.isEmpty() && towerB.equals(victim.getUniqueID().toString()))return true;
        // The native tagged wave is a single side. Unregistered intruders and any real player allies
        // are not part of it; a pet/summon is resolved before this cohort check.
        if(sharedMarker(a,b,GateDungeon.TAG)
                || sharedMarker(a,b,QueenDungeons.RETALIATION_HATCH)
                || sharedMarker(a,b,"necrocraft.crown_lamp_pair") || sharedMarker(a,b,"necrocraft.spire_sentinel_floor")
                || sharedMarker(a,b,"NecroQueenDungeonRoomGate") || sharedMarker(a,b,PlagueSpiderWave.SITE)
                || sharedMarker(a,b,LairRoomEncounters.ROOM))return true;
        String roof="necrocraft.crown_lamp_pair";
        if(a.hasKey(NecromancerTower.BOSS_TAG,99) && b.hasKey(roof,99)
                && a.getLong(NecromancerTower.BOSS_TAG)==b.getLong(roof)
                || b.hasKey(NecromancerTower.BOSS_TAG,99) && a.hasKey(roof,99)
                && b.getLong(NecromancerTower.BOSS_TAG)==a.getLong(roof))return true;
        return false;
    }

    private static boolean sharedMarker(NBTTagCompound a,NBTTagCompound b,String key) {
        return a.hasKey(key,99) && b.hasKey(key,99) && a.getLong(key)==b.getLong(key);
    }

    @Nullable private static Predicate<EntityLivingBase> encounter(EntityLiving mob,boolean companion) {
        WorldServer world=(WorldServer)mob.world;
        int dimension=world.provider.getDimension();
        if(dimension==GateSystem.ID) {
            NBTTagCompound tag=mob.getEntityData();
            int id=tag.getInteger(GateDungeon.TAG);
            if(id<=0 && companion)id=GateRules.instanceAt(mob.posX);
            if(id<=0 || world.getMinecraftServer()==null)return null;
            WorldServer overworld=world.getMinecraftServer().getWorld(0);
            if(overworld==null)return null;
            GateData.Gate gate=GateData.get(overworld).gates.get(id);
            if(gate==null || !gate.built || !gate.spawned || gate.cleared || gate.broken)return null;
            int[][] rooms=gate.rooms();
            if(gate.stage<(gate.metroWorks?0:1) || gate.stage>=rooms.length)return null;
            int[] room=rooms[gate.stage];
            final int base=id*GateRules.SPACING;
            // Soul sand in B/C is walkable at 64.875. The threshold is not part of this room.
            return e->e.world==world && e.posX>=base-room[2] && e.posX<base+room[2]+1
                    && e.posY>=GateRules.FLOOR+.78 && e.posY<GateRules.CEILING && e.posZ>=room[0] && e.posZ<room[1]+1;
        }
        // The penalty worm, its heart, the scripted duel and reflection puzzle have their own owner-only rules.
        if(dimension==PenaltyZone.ID)return null;
        Predicate<EntityLivingBase> result;
        if(mob instanceof EntitySpiderQueen) {
            result=((EntitySpiderQueen)mob).retaliationRoom();
            if(result!=null)return result;
        }
        if(mob instanceof EntityVoidGuardian) {
            result=((EntityVoidGuardian)mob).retaliationRoom();
            if(result!=null)return result;
        }
        if(mob instanceof EntityIncubator) {
            result=((EntityIncubator)mob).retaliationRoom();
            if(result!=null)return result;
        }
        if(mob instanceof EntityIncubatorSpider) {
            EntityIncubator parent=((EntityIncubatorSpider)mob).retaliationParent();
            if(parent!=null) {
                result=parent.retaliationRoom();
                if(result==null && parent.getEntityData().hasKey(PlagueSpiderWave.SITE,99))
                    result=QueenDungeons.retaliationRoom(parent);
                if(result!=null && result.test(mob))return result;
            }
        }
        EntitySpiderQueen queen=SpiderQueenEvents.owner(mob);
        if(queen!=null && queen.isEntityAlive() && queen.fighting() && queen.canFightAt(mob)
                && (result=queen.retaliationRoom())!=null && result.test(mob))return result;
        // Check the existing entity marks before opening any world-saved registry, even outside a dungeon.
        NBTTagCompound tags=mob.getEntityData();
        if(tags.hasKey(CrimsonCocoonRoom.BROOD,99) && (result=CrimsonCocoonRoom.retaliationRoom(mob))!=null)return result;
        if(tags.hasKey(LairRoomEncounters.ROOM,99) && (result=LairRoomEncounters.retaliationRoom(mob))!=null)return result;
        if((tags.hasKey(QueenDungeons.ROOM_GATE,99) || tags.hasKey(PlagueSpiderWave.SITE,99)
                || tags.hasKey(QueenDungeons.RETALIATION_HATCH,99))
                && (result=QueenDungeons.retaliationRoom(mob))!=null)return result;
        return NecromancerTower.retaliationRoom(mob);
    }

    /** Only ordinary AI uses this fallback. All bespoke attacks decide on their own action boundaries. */
    private static boolean scripted(EntityLiving e) {
        if(e instanceof EntityStoneWatcher || e instanceof EntityRailAsp || e instanceof EntityIgris || e instanceof EntityBellion
                || e instanceof EntityNecromancer || e instanceof EntitySealWarden || e instanceof EntitySandWorm
                || e instanceof EntitySpiderQueen || e instanceof EntityVoidGuardian || e instanceof EntityCrimsonExecutioner
                // The Stitcher is a fixed lane hazard, with the original opening but no individual pursuit.
                || e instanceof EntityCrimsonStitcher
                || e instanceof EntityCeilingSpider || e instanceof EntityThreshold || e instanceof EntityGoblinKing
                || e instanceof EntityMercenary || e instanceof EntityIncubator
                || SpiderQueenEvents.isHelper(e))return true;
        ResourceLocation kind=EntityList.getKey(e);
        return kind!=null && (ServantType.usesOwnCombat(kind) || e instanceof EntityMoonWolf);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(LivingEvent.LivingUpdateEvent event) {
        if(!(event.getEntityLiving() instanceof EntityLiving) || event.getEntityLiving().world.isRemote)return;
        EntityLiving mob=(EntityLiving)event.getEntityLiving();
        Threat t=THREATS.get(mob);
        if(t==null)return;
        if(!mob.isEntityAlive()) { THREATS.remove(mob); return; }
        if(scripted(mob)) {
            long now=mob.world.getTotalWorldTime();
            t.recent.removeIf(hit->now-hit.at>MEMORY);
            if(t.recent.isEmpty())THREATS.remove(mob);
            return;
        }

        EntityLivingBase current=mob.getAttackTarget();
        if(t.imposed!=null) {
            if(current==null || !current.getUniqueID().equals(t.imposed))t.imposed=null;
            else if(!legal(mob,current)) {
                // Keep scope tied to any target we installed even after the priority expires.
                mob.setAttackTarget(null);
                if(mob.getRevengeTarget()==current)mob.setRevengeTarget(null);
                t.imposed=null;
                current=null;
            }
        }
        Hit hit=find(mob,t,e->true);
        if(hit==null) {
            if(t.recent.isEmpty() && t.imposed==null)THREATS.remove(mob);
            return;
        }
        if(mob instanceof EntityGoblin && (((EntityGoblin)mob).busy()
                || ((EntityGoblin)mob).held() || ((EntityGoblin)mob).leading()))return;
        if(mob.isHandActive() || mob.isSwingInProgress || mob.isBeingRidden()
                || mob instanceof EntityTameable && ((EntityTameable)mob).isSitting())return;
        EntityLivingBase resolved=living((WorldServer)mob.world,hit.attacker);
        if(resolved==null)return;
        if(Servants.ownerOf(mob)!=null) {
            // Explicit existing squad orders, stay/guard behavior and protected pet abilities come first.
            if(current!=null && current!=resolved && !current.getUniqueID().equals(t.imposed))return;
            ServantType type=ServantType.of(mob);
            if(!ServantAi.canOrder((WorldServer)mob.world,mob,type))return;
            if(current!=resolved)ServantAi.orderCombat(mob,type,resolved);
        } else {
            if(t.reacted!=hit)mob.setRevengeTarget(resolved);
            if(current!=resolved)mob.setAttackTarget(resolved);
        }
        t.reacted=hit;
        t.imposed=hit.attacker;
    }
}
