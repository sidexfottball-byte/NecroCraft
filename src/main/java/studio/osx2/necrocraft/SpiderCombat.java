package studio.osx2.necrocraft;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

final class SpiderCombat {
    private static final WeakHashMap<World, Board> BOARDS=new WeakHashMap<>();

    private SpiderCombat() {}

    /** The game's own target habits pass over a creative player; a boss does not, so that it can be tried out. */
    static void noticeCreative(EntityLiving boss) {
        if (boss.getAttackTarget() != null || boss.ticksExisted % 20 != 0) return;
        EntityPlayer near = boss.world.getClosestPlayerToEntity(boss, 24);
        if (near != null && near.isCreative() && boss.canEntityBeSeen(near)) boss.setAttackTarget(near);
    }

    static boolean targetable(EntityLivingBase target) {
        if(target==null || !target.isEntityAlive()) return false;
        if(target instanceof EntityPlayer) {
            EntityPlayer player=(EntityPlayer)target;
            return !player.isCreative() && !player.isSpectator() && !player.capabilities.disableDamage;
        }
        return Servants.ownerOf(target)!=null;
    }

    static boolean targetable(EntityLiving attacker,EntityLivingBase target) {
        if (Servants.ownerOf(attacker)==null) return targetable(target);
        return target!=null && target.world==attacker.world && target==attacker.getAttackTarget()
                && target instanceof net.minecraft.entity.monster.IMob && ServantAi.isAttackable(target)
                && PetOrders.takesCombatOrders(attacker);
    }

    static double priority(EntityLiving attacker,EntityLivingBase target) {
        double distance=attacker.getDistanceSq(target);
        if(target==attacker.getRevengeTarget()) return distance*.15;
        return target instanceof EntityPlayer?distance:distance*.75;
    }

    static boolean begin(EntityLiving spider,int duration) {
        if (Servants.ownerOf(spider)!=null) return true;
        Board board=BOARDS.computeIfAbsent(spider.world,world->new Board());
        long now=spider.world.getTotalWorldTime();
        Turn ours=null;
        boolean busy=false;
        long rush=0;
        for(Iterator<Turn> it=board.turns.iterator();it.hasNext();) {
            Turn turn=it.next();
            EntityLiving actor=turn.actor.get();
            if(actor==null || !actor.isEntityAlive() || now>Math.max(turn.until,turn.requested+8)) {
                it.remove();continue;
            }
            if(actor==spider) ours=turn;
            else if(now<turn.until && sameGroup(spider,actor)) {busy=true;rush=Math.max(rush,turn.rushUntil);}
        }
        if(ours==null) {ours=new Turn(spider,now,board.sequence++);board.turns.add(ours);}
        ours.requested=now;
        if(now<ours.until || busy && now>=rush) return false;
        if(!busy) {
            for(Turn turn:board.turns) if(turn.order<ours.order && now-turn.requested<=5
                    && now>=turn.until && sameGroup(spider,turn.actor.get())) return false;
        }
        ours.until=now+duration+3;
        ours.rushUntil=busy?rush:spider.getRNG().nextInt(12)==0?now+12:0;
        ours.requested=now-20;
        ours.order=board.sequence++;
        return true;
    }

    static void hold(EntityLiving spider,int duration) {
        Turn current=turn(spider);
        if(current!=null) current.until=spider.world.getTotalWorldTime()+duration+3;
    }

    static void release(EntityLiving spider) {
        Turn current=turn(spider);
        if(current!=null) current.until=Math.min(current.until,spider.world.getTotalWorldTime()+4);
    }

    private static Turn turn(EntityLiving spider) {
        Board board=BOARDS.get(spider.world);
        if(board!=null) for(Turn turn:board.turns) if(turn.actor.get()==spider) return turn;
        return null;
    }

    private static boolean sameGroup(EntityLiving first,EntityLiving second) {
        if(second==null) return false;
        boolean assigned=first.getEntityData().hasKey(PlagueSpiderWave.SITE);
        if(assigned!=second.getEntityData().hasKey(PlagueSpiderWave.SITE)) return false;
        if(!assigned) return first.getDistanceSq(second)<=20*20;
        return first.getEntityData().getLong(PlagueSpiderWave.SITE)==second.getEntityData().getLong(PlagueSpiderWave.SITE)
                && first.getEntityData().getInteger(PlagueSpiderWave.INDEX)==second.getEntityData().getInteger(PlagueSpiderWave.INDEX);
    }

    private static final class Board {
        final List<Turn> turns=new ArrayList<>();
        long sequence;
    }

    private static final class Turn {
        final WeakReference<EntityLiving> actor;
        long requested,order,until,rushUntil;
        Turn(EntityLiving spider,long now,long order) {actor=new WeakReference<>(spider);requested=now;this.order=order;}
    }
}
