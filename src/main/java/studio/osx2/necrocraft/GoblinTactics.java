package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;

/**
 * What goblins do together: a warrior flings a small one at the enemy, who hangs on; a defender kneels and another
 * springs off the shield; a trapper nets the enemy for a warrior's spear; several heap themselves on a player, who has
 * to shake them off. Whoever starts it leads it. Nothing of it is saved.
 */
public final class GoblinTactics {
    /** Marks the clicks of a heaped player among those of the other grips. */
    public static final long PILE_INPUT = 1L << 59;
    static final int PILE_CLICKS = 10, PILE_TICKS = 70;
    private static long nextPile;

    private GoblinTactics() {}

    public static boolean isPileInput(long id) { return id > 0 && (id & PILE_INPUT) != 0; }

    // one without a mind of its own is a prisoner and takes part in nothing
    private static boolean wild(EntityGoblin goblin) { return Servants.ownerOf(goblin) == null && !goblin.isAIDisabled(); }

    /** Able to take part: alive, on their feet, nothing else in hand. */
    static boolean free(EntityGoblin goblin) {
        return goblin.isEntityAlive() && wild(goblin) && !goblin.busy() && !goblin.held() && !goblin.afraid() && goblin.onGround;
    }

    private static boolean small(EntityGoblin goblin) {
        return goblin instanceof EntityGoblinGatherer || goblin instanceof EntityGoblinTrapper;
    }

    private static boolean brawler(EntityGoblin goblin) {
        return small(goblin) || goblin instanceof EntityGoblinWarrior;
    }

    private static <T extends EntityGoblin> List<T> near(EntityGoblin from, Class<T> kind, double reach) {
        return from.world.getEntitiesWithinAABB(kind, from.getEntityBoundingBox().grow(reach, 3, reach), g -> g != from && free(g));
    }

    /** Whether somebody close by is already in the middle of a trick, so that they do not all go at once. */
    private static boolean occupied(EntityGoblin lead) {
        return !lead.world.getEntitiesWithinAABB(EntityGoblin.class, lead.getEntityBoundingBox().grow(8, 4, 8),
                g -> g.isEntityAlive() && g.leading()).isEmpty();
    }

    /** Called now and then for a goblin with an enemy: starts a trick if the others are placed for one. */
    static void consider(EntityGoblin lead) {
        EntityLivingBase target = lead.getAttackTarget();
        if (target == null || !target.isEntityAlive() || !brawler(lead) || !free(lead) || !lead.getEntitySenses().canSee(target)) return;
        if (pile(lead, target) || occupied(lead)) return;
        double distance = lead.getDistance(target);
        int roll = lead.getRNG().nextInt(3);
        boolean started = false;
        if (lead instanceof EntityGoblinWarrior && roll != 0 && distance > 4 && distance < 13) {
            List<EntityGoblin> hands = new ArrayList<>(near(lead, EntityGoblin.class, 5));
            hands.removeIf(g -> !small(g));
            if (!hands.isEmpty()) {
                lead.toss(hands.get(0), target);
                started = true;
            }
        } else if (lead instanceof EntityGoblinTrapper && roll != 0 && distance > 3 && distance < 11) {
            for (EntityGoblinWarrior warrior : near(lead, EntityGoblinWarrior.class, 14))
                if (warrior.armed() && warrior.getEntitySenses().canSee(target)) {
                    ((EntityGoblinTrapper) lead).net(warrior);
                    started = true;
                    break;
                }
        }
        if (!started && distance > 3.5 && distance < 11) {
            List<EntityGoblinDefender> steps = near(lead, EntityGoblinDefender.class, 7);
            if (!steps.isEmpty()) {
                lead.springFrom(steps.get(0), target);
                started = true;
            }
        }
        if (started) lead.nextTrick = lead.ticksExisted + (kingNear(lead) ? 140 : 260);
        else lead.nextTrick = lead.ticksExisted + 30;
    }

    static boolean kingNear(EntityGoblin goblin) {
        return !goblin.world.getEntitiesWithinAABB(EntityGoblinKing.class, goblin.getEntityBoundingBox().grow(24, 8, 24),
                EntityLivingBase::isEntityAlive).isEmpty();
    }

    /** Three brawlers about a player: all of them on top at once. */
    private static boolean pile(EntityGoblin lead, EntityLivingBase target) {
        if (!(target instanceof EntityPlayerMP) || lead.getDistance(target) > 3 || lead.world.getTotalWorldTime() < target.getEntityData().getLong("GoblinPileRest")) return false;
        EntityPlayer player = (EntityPlayer) target;
        if (player.isCreative() || player.isRiding()) return false;
        List<EntityGoblin> heap = new ArrayList<>();
        heap.add(lead);
        for (EntityGoblin other : lead.world.getEntitiesWithinAABB(EntityGoblin.class, lead.getEntityBoundingBox().grow(5, 3, 5),
                g -> g != lead && g.isEntityAlive() && wild(g) && brawler(g) && !g.held() && !g.leading() && !g.afraid()))
            if (heap.size() < 3 && other.getDistance(target) < 4) heap.add(other);
        if (heap.size() < 3) return false;
        player.getEntityData().setLong("GoblinPileRest", lead.world.getTotalWorldTime() + 400);
        for (int i = 0; i < heap.size(); i++) heap.get(i).cling(target, i * 120, PILE_TICKS);
        lead.pile(PILE_INPUT | ++nextPile, heap);
        player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, PILE_TICKS, 4));
        lead.playSound(SoundEvents.ENTITY_SLIME_ATTACK, 1.4F, .6F);
        return true;
    }

    static void click(EntityPlayerMP player, long id) {
        for (EntityGoblin lead : player.world.getEntitiesWithinAABB(EntityGoblin.class, player.getEntityBoundingBox().grow(6)))
            if (lead.pileClick(player, id)) return;
    }
}
