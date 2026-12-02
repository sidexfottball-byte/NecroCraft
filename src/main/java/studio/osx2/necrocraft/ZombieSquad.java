package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class ZombieSquad {
    private static final Map<EntityPlayerMP,Combat> ACTIVE=new WeakHashMap<>();
    private static final int RANGE=24;

    private ZombieSquad() {}

    static boolean coordinated(EntityLiving servant) {
        return servant instanceof EntityZombie || SpiderFieldGuide.of(net.minecraft.entity.EntityList.getKey(servant))!=null;
    }

    static void marked(EntityPlayerMP owner,EntityLivingBase enemy,int echoRange) {
        Combat fight=ACTIVE.computeIfAbsent(owner,p->new Combat());
        fight.focus=enemy.getUniqueID();fight.until=owner.world.getTotalWorldTime()+160;
        fight.range=Math.max(RANGE,echoRange);
        assign(owner,fight);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted%5!=0) return;
        EntityPlayerMP owner=(EntityPlayerMP)event.player;
        Combat fight=ACTIVE.get(owner);
        if(fight==null) return;
        if(!owner.isEntityAlive() || owner.isSpectator() || owner.world.getTotalWorldTime()>=fight.until) {
            ACTIVE.remove(owner);
            return;
        }
        assign(owner,fight);
    }

    private static void assign(EntityPlayerMP owner,Combat fight) {
        WorldServer world=owner.getServerWorld();
        List<EntityLiving> zombies=new ArrayList<>();
        for(EntityLiving servant:Servants.servantsOf(owner)) {
            if(!coordinated(servant) || !ServantAi.canOrder(world,servant,ServantType.of(servant))
                    || servant.getDistanceSq(owner)>fight.range*fight.range) continue;
            zombies.add(servant);
        }
        if(zombies.isEmpty()) return;

        Entity primary=world.getEntityFromUuid(fight.focus);
        EntityLivingBase focus=primary instanceof EntityLivingBase && valid(owner,(EntityLivingBase)primary,fight.range)
                ? (EntityLivingBase)primary:null;
        Set<EntityLivingBase> candidates=new LinkedHashSet<>();
        if(focus!=null) candidates.add(focus);
        candidates.addAll(world.getEntitiesWithinAABB(EntityLivingBase.class,owner.getEntityBoundingBox().grow(fight.range,6,fight.range),
                target->target instanceof IMob && valid(owner,target,fight.range)
                        && (target.getRevengeTarget()==owner || zombies.stream().anyMatch(z->z.getDistanceSq(target)<=12*12
                        && (z.canEntityBeSeen(target) || z.getRevengeTarget()==target)))));
        for(EntityLiving zombie:zombies) {
            EntityLivingBase attacker=zombie.getRevengeTarget();
            if(valid(owner,attacker,fight.range) && attacker instanceof IMob) candidates.add(attacker);
        }
        if(candidates.isEmpty()) return;

        Comparator<EntityLiving> byFirst=focus==null?Comparator.comparingDouble(owner::getDistanceSq):
                Comparator.comparingDouble(z->z.getDistanceSq(focus));
        zombies.sort(byFirst.thenComparing(Entity::getUniqueID));
        Map<EntityLivingBase,Integer> assigned=new HashMap<>();
        for(int i=0;i<zombies.size();i++) {
            EntityLiving zombie=zombies.get(i);
            boolean sharesFocus=focus!=null && (zombie instanceof EntityZombie || focus instanceof IMob);
            EntityLivingBase target=sharesFocus && assigned.isEmpty()?focus:candidates.stream()
                    .filter(enemy->zombie instanceof EntityZombie || enemy instanceof IMob).min(Comparator
                    .<EntityLivingBase>comparingInt(enemy->assigned.getOrDefault(enemy,0))
                    .thenComparingDouble(enemy->zombie.getDistanceSq(enemy)*(zombie.getAttackTarget()==enemy?.65:1))
                    .thenComparing(Entity::getUniqueID)).orElse(null);
            if(target==null) continue;
            assigned.merge(target,1,Integer::sum);
            ParrotSkills.setOrderRange(zombie,fight.range>RANGE?fight.range:0);
            if(zombie.getAttackTarget()!=target) {
                zombie.getNavigator().clearPath();
                zombie.setAttackTarget(target);
            }
        }
    }

    private static boolean valid(EntityPlayerMP owner,EntityLivingBase enemy,int range) {
        return enemy!=null && enemy.world==owner.world && ServantAi.isAttackable(enemy)
                && owner.getDistanceSq(enemy)<=range*range;
    }

    private static final class Combat {
        UUID focus;
        long until;
        int range;
    }
}
