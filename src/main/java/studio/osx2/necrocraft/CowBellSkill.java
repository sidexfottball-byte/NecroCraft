package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class CowBellSkill implements CowSkill {
    private static final Map<EntityLiving, Lure> LURES = new WeakHashMap<>();

    @Override
    public int slot() { return 1; }

    @Override
    public int cooldownSeconds() { return CowSkills.CONFIG.bellCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCow cow, int rank) {
        NecroCraftConfig.CowSkills config = CowSkills.CONFIG;
        double radius = atRank(config.bellRankOneRadius, config.bellRankSixRadius, rank);
        long expires = cow.world.getTotalWorldTime() + ParrotSkills.scale(20L * config.bellDuration);
        boolean lured = false;
        for (EntityLiving mob : cow.world.getEntitiesWithinAABB(EntityLiving.class, cow.getEntityBoundingBox().grow(radius),
                enemy -> ServantSkills.canControl(enemy) && !enemy.isAIDisabled() && enemy.getDistanceSq(cow) <= radius * radius)) {
            Lure previous = LURES.get(mob);
            EntityLivingBase restore = previous == null ? mob.getAttackTarget() : previous.previousTarget;
            LURES.put(mob, new Lure(owner, cow, restore, expires));
            mob.getNavigator().clearPath();
            mob.setAttackTarget(cow);
            lured = true;
        }
        if (lured) {
            cow.playSound(SoundEvents.BLOCK_NOTE_BELL, 1.7F, 1);
            owner.getServerWorld().spawnParticle(EnumParticleTypes.NOTE,
                    cow.posX, cow.posY + cow.height + .2, cow.posZ, 12, .45, .3, .45, 0);
        } else {
            CowSkills.status(owner, "no_enemies");
        }
        return lured;
    }

    @SubscribeEvent
    public static void tick(LivingUpdateEvent event) {
        if (event.getEntity().world.isRemote || !(event.getEntityLiving() instanceof EntityLiving)) return;
        EntityLiving mob = (EntityLiving) event.getEntityLiving();
        Lure lure = LURES.get(mob);
        if (lure == null) return;
        if (mob.world != lure.cow.world || !ServantSkills.canControl(mob)
                || mob.world.getTotalWorldTime() >= lure.expires || !CowSkills.available(lure.cow, lure.owner)) {
            LURES.remove(mob);
            if (mob.getAttackTarget() == lure.cow) {
                EntityLivingBase previous = lure.previousTarget;
                mob.setAttackTarget(previous != null && previous.isEntityAlive() && previous.world == mob.world ? previous : null);
                mob.getNavigator().clearPath();
            }
        } else if (mob.getAttackTarget() != lure.cow) {
            mob.setAttackTarget(lure.cow);
        }
    }

    static void clearSession() { LURES.clear(); }

    private static final class Lure {
        final EntityPlayerMP owner;
        final EntityCow cow;
        final EntityLivingBase previousTarget;
        final long expires;

        Lure(EntityPlayerMP owner, EntityCow cow, EntityLivingBase previousTarget, long expires) {
            this.owner = owner;
            this.cow = cow;
            this.previousTarget = previousTarget;
            this.expires = expires;
        }
    }
}
