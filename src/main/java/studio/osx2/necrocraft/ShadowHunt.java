package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Whom a named knight in service fights next, asked every five ticks. What the owner has just struck holds for five
 * seconds; otherwise those who are after the owner come first, then the nearest in sight, with no hopping between equals.
 */
final class ShadowHunt {
    private EntityLivingBase picked;
    private int ordered, unseen;

    void look(EntityLiving knight) {
        java.util.UUID id = Servants.ownerOf(knight);
        EntityPlayer owner = id == null ? null : knight.world.getPlayerEntityByUUID(id);
        if (owner == null || owner.world != knight.world || !PetOrders.takesCombatOrders(knight)) return;
        EntityLivingBase now = knight.getAttackTarget();
        if (now != null && !now.isEntityAlive()) now = null;
        if (now != null && now != picked) {
            picked = now;
            ordered = knight.ticksExisted + 100;
        }
        unseen = now == null || knight.canEntityBeSeen(now) ? 0 : unseen + 5;
        if (now != null && knight.ticksExisted < ordered && unseen < 60) return;
        EntityLiving best = null;
        double least = Double.MAX_VALUE;
        for (EntityLiving mob : knight.world.getEntitiesWithinAABB(EntityLiving.class, owner.getEntityBoundingBox().grow(18, 8, 18))) {
            if (mob == knight || !threat(mob, owner, knight)) continue;
            boolean seen = knight.canEntityBeSeen(mob);
            if (!seen && !owner.canEntityBeSeen(mob)) continue;
            double score = knight.getDistance(mob) + owner.getDistance(mob) * .25;
            if (mob.getAttackTarget() == owner) score -= 8;
            else if (mob.getAttackTarget() == knight) score -= 3;
            if (mob == now) score -= unseen >= 60 ? -20 : 4;
            if (!seen) score += 6;
            if (score < least) {
                least = score;
                best = mob;
            }
        }
        if (best == null || best == now) return;
        VanillaServantBehavior.order(knight, best);
        picked = knight.getAttackTarget();
        ordered = 0;
        unseen = 0;
    }

    private static boolean threat(EntityLiving mob, EntityPlayer owner, EntityLiving knight) {
        if (!ServantAi.isAttackable(mob)) return false;
        if (mob.getAttackTarget() == owner || mob.getAttackTarget() == knight) return true;
        // Those who keep the peace until provoked are left alone.
        return mob instanceof IMob && (!(mob instanceof EntityPigZombie || mob instanceof EntityEnderman) || mob.getAttackTarget() != null);
    }
}
