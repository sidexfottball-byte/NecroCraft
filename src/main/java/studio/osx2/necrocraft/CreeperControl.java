package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class CreeperControl {
    private static final Map<EntityLiving, Effect> EFFECTS = new WeakHashMap<>();

    private CreeperControl() {}

    static void fear(EntityLiving mob, Vec3d point, long duration) {
        Effect effect = EFFECTS.computeIfAbsent(mob, Effect::new);
        effect.origin = point;
        effect.fearUntil = Math.max(effect.fearUntil, mob.world.getTotalWorldTime() + duration);
        forget(mob);
        mob.getNavigator().clearPath();
        flee(mob, point);
    }

    static void blind(EntityLiving mob, long duration) {
        Effect effect = EFFECTS.computeIfAbsent(mob, Effect::new);
        effect.blindUntil = Math.max(effect.blindUntil, mob.world.getTotalWorldTime() + duration);
        mob.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, (int) Math.min(Integer.MAX_VALUE, duration), 0, false, true));
        forget(mob);
    }

    static boolean suppressed(EntityLiving mob) {
        Effect effect = EFFECTS.get(mob);
        return effect != null && effect.active(mob.world.getTotalWorldTime()) && ServantSkills.canControl(mob);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void tick(LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityLiving) || event.getEntity().world.isRemote) return;
        EntityLiving mob = (EntityLiving) event.getEntityLiving();
        Effect effect = EFFECTS.get(mob);
        if (effect == null) return;
        long now = mob.world.getTotalWorldTime();
        if (!effect.active(now) || !ServantSkills.canControl(mob)) {
            EFFECTS.remove(mob);
            if (effect.origin != null) mob.getNavigator().clearPath();
            EntityLivingBase previous = effect.previous;
            if (mob.getAttackTarget() == null && previous != null && previous.isEntityAlive() && previous.world == mob.world) {
                mob.setAttackTarget(previous);
            }
            return;
        }
        forget(mob);
        if (mob instanceof EntityCreeper) ((EntityCreeper) mob).setCreeperState(-1);
        if (effect.fearUntil > now) {
            if (mob.ticksExisted % 8 == 0 || mob.getNavigator().noPath()) flee(mob, effect.origin);
        } else if (effect.origin != null) {
            effect.origin = null;
            mob.getNavigator().clearPath();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blockRetarget(LivingSetAttackTargetEvent event) {
        if (event.getTarget() != null && event.getEntityLiving() instanceof EntityLiving && !event.getEntity().world.isRemote) {
            EntityLiving mob = (EntityLiving) event.getEntityLiving();
            if (suppressed(mob)) forget(mob);
        }
    }

    @SubscribeEvent
    public static void preventContactAttack(LivingAttackEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (source instanceof EntityLiving && source == event.getSource().getImmediateSource()
                && !source.world.isRemote && suppressed((EntityLiving) source)) event.setCanceled(true);
    }

    private static void forget(EntityLiving mob) {
        if (mob.getAttackTarget() != null) mob.setAttackTarget(null);
        if (mob.getRevengeTarget() != null) mob.setRevengeTarget(null);
    }

    private static void flee(EntityLiving mob, Vec3d origin) {
        if (mob instanceof EntityCreature) {
            Vec3d next = RandomPositionGenerator.findRandomTargetBlockAwayFrom((EntityCreature) mob, 7, 3, origin);
            if (next != null) {
                mob.getNavigator().tryMoveToXYZ(next.x, next.y, next.z, CreeperSkills.CONFIG.fearRunSpeed);
                return;
            }
        }
        Vec3d away = new Vec3d(mob.posX - origin.x, 0, mob.posZ - origin.z).normalize();
        if (away.lengthSquared() < .001) away = Vec3d.fromPitchYaw(0, mob.rotationYaw);
        mob.getNavigator().tryMoveToXYZ(mob.posX + away.x * 4, mob.posY, mob.posZ + away.z * 4, CreeperSkills.CONFIG.fearRunSpeed);
    }

    static void clearSession() { EFFECTS.clear(); }

    private static final class Effect {
        final EntityLivingBase previous;
        Vec3d origin;
        long fearUntil;
        long blindUntil;

        Effect(EntityLiving mob) { previous = mob.getAttackTarget(); }

        boolean active(long now) { return fearUntil > now || blindUntil > now; }
    }
}
