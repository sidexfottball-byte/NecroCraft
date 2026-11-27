package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PigPotionSkill implements PigSkill {
    @Override
    public int slot() { return 3; }

    @Override
    public int cooldownSeconds() { return PigSkills.CONFIG.potionCooldown; }

    void findNearbyPots(EntityPig pig, EntityPlayerMP owner) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = readyRank(owner, progress);
        if (rank == 0) return;
        double reach = reach(rank);
        List<EntityPotion> shots = pig.world.getEntitiesWithinAABB(EntityPotion.class,
                pig.getEntityBoundingBox().grow(reach), potion -> hostile(owner, potion));
        shots.sort(Comparator.comparingDouble(potion -> potion.getDistanceSq(pig)));
        for (EntityPotion potion : shots) {
            if (catchPotion(pig, owner, progress, potion, potion.getPositionVector(), reach)) return;
        }
    }

    @SubscribeEvent
    public static void onPotionImpact(ProjectileImpactEvent.Throwable event) {
        if (!(event.getThrowable() instanceof EntityPotion) || event.getThrowable().world.isRemote
                || event.getRayTraceResult() == null || event.getRayTraceResult().hitVec == null) return;
        EntityPotion potion = (EntityPotion) event.getThrowable();
        Vec3d start = potion.getPositionVector();
        Vec3d end = event.getRayTraceResult().hitVec;
        NecroCraftConfig.PigSkills config = PigSkills.CONFIG;
        int reach = Math.max(config.potionFirstRange, config.potionLastRange);
        AxisAlignedBB search = new AxisAlignedBB(start.x, start.y, start.z, end.x, end.y, end.z).grow(reach);
        List<EntityPig> pigs = potion.world.getEntitiesWithinAABB(EntityPig.class, search,
                pig -> pig.isEntityAlive() && Servants.ownerOf(pig) != null);
        pigs.sort(Comparator.comparingDouble(pig -> nearestOnSegment(start, end, pig.getPositionEyes(1))
                .squareDistanceTo(pig.getPositionEyes(1))));
        for (EntityPig pig : pigs) {
            UUID id = Servants.ownerOf(pig);
            EntityPlayerMP owner = potion.getServer().getPlayerList().getPlayerByUUID(id);
            if (owner == null || !PigSkills.available(owner, pig) || pig.getDistanceSq(owner) > config.commandRange * config.commandRange
                    || !hostile(owner, potion)) continue;
            if (PigSkills.catchImpact(pig, owner, potion, nearestOnSegment(start, end, pig.getPositionEyes(1)))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    boolean catchImpact(EntityPig pig, EntityPlayerMP owner, EntityPotion potion, Vec3d point) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = readyRank(owner, progress);
        return rank > 0 && catchPotion(pig, owner, progress, potion, point, reach(rank));
    }

    private int readyRank(EntityPlayerMP owner, BestiaryProgress progress) {
        if (progress == null || Servants.worldTime(owner) < progress.skillReadyAt(servantType(), slot())) return 0;
        return unlockedRank(progress);
    }

    private double reach(int rank) {
        return atRank(PigSkills.CONFIG.potionFirstRange, PigSkills.CONFIG.potionLastRange, rank);
    }

    private boolean catchPotion(EntityPig pig, EntityPlayerMP owner, BestiaryProgress progress,
                                EntityPotion potion, Vec3d point, double reach) {
        Vec3d eyes = pig.getPositionEyes(1);
        if (!potion.isEntityAlive() || eyes.squareDistanceTo(point) > reach * reach) return false;
        RayTraceResult obstruction = pig.world.rayTraceBlocks(eyes, point, false, true, false);
        if (obstruction != null && obstruction.hitVec.squareDistanceTo(point) > .0025) return false;
        int item = Item.getIdFromItem(potion.getPotion().isEmpty() ? Items.SPLASH_POTION : potion.getPotion().getItem());
        potion.setDead();
        pig.playSound(SoundEvents.ENTITY_GENERIC_EAT, .85F, .9F);
        owner.getServerWorld().spawnParticle(EnumParticleTypes.ITEM_CRACK,
                pig.posX, pig.posY + pig.height * .72, pig.posZ, 16, .22, .18, .22, .1, item, 0);
        PigSkills.cooldown(progress, this, Servants.worldTime(owner));
        PigSkills.status(owner, "potion_caught");
        return true;
    }

    private static boolean hostile(EntityPlayerMP owner, EntityPotion potion) {
        Entity source = potion.getThrower();
        if (!(source instanceof IMob) && !(source instanceof EntityPlayer)) return false;
        return source != owner && !owner.isOnSameTeam(source)
                && !source.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)
                && PotionUtils.getEffectsFromStack(potion.getPotion()).stream().anyMatch(effect -> effect.getPotion().isBadEffect());
    }

    private static Vec3d nearestOnSegment(Vec3d start, Vec3d end, Vec3d reference) {
        Vec3d movement = end.subtract(start);
        double length = movement.lengthSquared();
        if (length < .0001) return start;
        double fraction = Math.max(0, Math.min(1, reference.subtract(start).dotProduct(movement) / length));
        return start.add(movement.scale(fraction));
    }
}
