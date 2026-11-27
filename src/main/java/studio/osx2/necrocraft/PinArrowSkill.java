package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PinArrowSkill implements ServantSkill {
    private static final Map<EntityLiving, Long> PINNED = new WeakHashMap<>();
    private static final AttributeModifier PIN = new AttributeModifier(
            UUID.fromString("da341dcd-3336-45fa-8922-54d96dbe869f"), "NecroCraft pin arrow", -1, 2).setSaved(false);

    @Override
    public ServantType servantType() {
        return ServantType.SKELETON;
    }

    @Override
    public int slot() {
        return 2;
    }

    void onHit(EntityPlayerMP owner, EntityArrow arrow, EntityLivingBase victim) {
        if (!(victim instanceof EntityLiving) || !ServantSkills.canControl((EntityLiving) victim)) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null) {
            return;
        }
        int rank = unlockedRank(progress);
        long now = Servants.worldTime(owner);
        if (rank == 0 || now < progress.skillReadyAt(servantType(), slot())) {
            return;
        }
        EntityLiving mob = (EntityLiving) victim;
        NecroCraftConfig.SkeletonSkills config = NecroCraftConfig.SKELETON_SKILLS;
        Vec3d direction = new Vec3d(arrow.motionX, 0, arrow.motionZ).normalize();
        if (direction.lengthSquared() < 0.01) {
            return;
        }
        Vec3d start = SkeletonArrowSkills.middle(mob);
        RayTraceResult wall = mob.world.rayTraceBlocks(start, start.add(direction.scale(config.pinWallDistance)), false, true, false);
        if (wall == null || wall.typeOfHit != RayTraceResult.Type.BLOCK || wall.sideHit == null
                || wall.sideHit.getAxis() == EnumFacing.Axis.Y) {
            return;
        }
        if (hold(mob, ServantSkills.durationTicks(config.pinRankOneDurationSeconds, config.pinRankSixDurationSeconds, rank))) {
            progress.setSkillReadyAt(servantType(), slot(), now + 20L * config.pinCooldownSeconds);
        }
    }

    static boolean hold(EntityLiving mob, long duration) {
        if (duration <= 0 || !ServantSkills.canControl(mob) || PINNED.containsKey(mob)) {
            return false;
        }
        apply(mob, SharedMonsterAttributes.MOVEMENT_SPEED, true);
        apply(mob, SharedMonsterAttributes.FLYING_SPEED, true);
        PINNED.put(mob, mob.world.getTotalWorldTime() + duration);
        halt(mob);
        return true;
    }

    @SubscribeEvent
    public static void onMobTick(LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityLiving) || event.getEntityLiving().world.isRemote) {
            return;
        }
        EntityLiving mob = (EntityLiving) event.getEntityLiving();
        Long until = PINNED.get(mob);
        if (until == null) {
            return;
        }
        if (mob.world.getTotalWorldTime() >= until || !ServantSkills.canControl(mob)) {
            release(mob);
            PINNED.remove(mob);
        } else {
            halt(mob);
        }
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (!event.getEntityLiving().world.isRemote) {
            Long until = PINNED.get(event.getEntityLiving());
            if (until != null && event.getEntityLiving().world.getTotalWorldTime() < until) {
                event.setCanceled(true);
            }
        }
    }

    private static void halt(EntityLiving mob) {
        mob.getNavigator().clearPath();
        mob.motionX = mob.motionZ = 0;
    }

    private static void apply(EntityLiving mob, IAttribute attribute, boolean pin) {
        IAttributeInstance instance = mob.getEntityAttribute(attribute);
        if (instance != null) {
            if (pin) {
                instance.applyModifier(PIN);
            } else {
                instance.removeModifier(PIN);
            }
        }
    }

    private static void release(EntityLiving mob) {
        apply(mob, SharedMonsterAttributes.MOVEMENT_SPEED, false);
        apply(mob, SharedMonsterAttributes.FLYING_SPEED, false);
    }

    static void clearSession() {
        PINNED.keySet().forEach(PinArrowSkill::release);
        PINNED.clear();
    }
}
