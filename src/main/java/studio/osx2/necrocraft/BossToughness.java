package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Bosses are tougher than their health bar says. A living entity's health cannot go above 1024, so instead of raising the
 * number every hit on a boss is divided: two times for the bosses, one and a half for the Queens. The bar still shows the
 * fraction left, and the phases that start at a share of health work as before. The elves and Igris are left as they were,
 * and so is every shadow that serves a player.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
final class BossToughness {
    static final double BOSS = 2.0, QUEEN = 1.5;
    private static final String EXTRA = "NecroToughnessExtra", GATE_BOSS = "NecroCraftGateBoss";

    private BossToughness() {}

    /** How many times harder this entity is to kill than its health says; 1 for everyone who is not a boss. */
    static double base(Entity e) {
        if (e == null || e.world == null) return 1;
        if (e instanceof EntityElf || e instanceof EntityFrostElf || e instanceof EntityIgris) return 1;
        double factor;
        if (e instanceof EntitySpiderQueen) factor = QUEEN;
        else if (e instanceof EntityNecromancer || e instanceof EntitySandWorm || e instanceof EntityGoblinKing
                || e instanceof EntityCrimsonExecutioner || e.getEntityData().getBoolean(GATE_BOSS)) factor = BOSS;
        else return 1;
        return Servants.ownerOf(e) != null ? 1 : factor;
    }

    /** The whole factor: the boss's own and what the hunters inside brought on top of the health cap. */
    static double factor(Entity e) {
        double base = base(e);
        if (base <= 1) return 1;
        return base * Math.max(1, e.getEntityData().getDouble(EXTRA));
    }

    /** More hunters than the health cap can hold: the rest is added as toughness (only to bosses that have some). */
    static void addExtra(Entity e, double more) {
        if (more <= 1.0001 || base(e) <= 1) return;
        e.getEntityData().setDouble(EXTRA, Math.max(1, e.getEntityData().getDouble(EXTRA)) * more);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hurt(LivingHurtEvent event) {
        EntityLivingBase boss = event.getEntityLiving();
        if (boss.world.isRemote || event.isCanceled() || event.getAmount() <= 0 || event.getSource().canHarmInCreative()) return;
        double factor = factor(boss);
        if (factor > 1) event.setAmount((float) (event.getAmount() / factor));
    }
}