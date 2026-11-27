package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class LivingWallSkill implements CowSkill {
    private static final Map<EntityCreature, Guard> GUARDS = new WeakHashMap<>();
    private static final double[] HEIGHTS = {0, 1, -1};

    @Override
    public int slot() { return 3; }

    @Override
    public int cooldownSeconds() { return CowSkills.CONFIG.wallCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCow cow, int rank) {
        NecroCraftConfig.CowSkills config = CowSkills.CONFIG;
        if (CowSkills.stationary(cow)) {
            CowSkills.status(owner, "busy");
            return false;
        }
        if (!standInFront(owner, cow)) {
            CowSkills.status(owner, "wall_space");
            return false;
        }
        long duration = ServantSkills.durationTicks(config.wallRankOneSeconds, config.wallRankSixSeconds, rank);
        GUARDS.put(cow, new Guard(owner, cow.world.getTotalWorldTime() + duration));
        cow.getNavigator().clearPath();
        return true;
    }

    static boolean isGuarding(EntityCreature cow) { return GUARDS.containsKey(cow); }

    static boolean tick(EntityCow cow) {
        Guard guard = GUARDS.get(cow);
        if (guard == null) return false;
        if (!active(cow, guard) || !standInFront(guard.owner, cow)) {
            GUARDS.remove(cow);
            return false;
        }
        cow.getNavigator().clearPath();
        return true;
    }

    private static boolean active(EntityCow cow, Guard guard) {
        return cow.world.getTotalWorldTime() < guard.end && CowSkills.available(cow, guard.owner)
                && cow.getDistanceSq(guard.owner) <= CowSkills.CONFIG.commandRange * CowSkills.CONFIG.commandRange;
    }

    private static boolean standInFront(EntityPlayerMP owner, EntityCow cow) {
        Vec3d point = owner.getPositionVector().add(CowSkills.facing(owner).scale(CowSkills.CONFIG.wallDistance));
        WorldServer world = owner.getServerWorld();
        for (double dy : HEIGHTS) {
            double y = Math.floor(point.y) + dy;
            BlockPos feet = new BlockPos(point.x, y, point.z);
            AxisAlignedBB bounds = cow.getEntityBoundingBox().offset(point.x - cow.posX, y - cow.posY, point.z - cow.posZ);
            if (!world.isBlockLoaded(feet.up()) || !ServantAi.safeGround(world, feet) || !Servants.hasRoom(cow, world, bounds)
                    || world.rayTraceBlocks(owner.getPositionEyes(1), new Vec3d(point.x, y + cow.height * .65, point.z),
                        false, true, false) != null) continue;
            if (cow.getDistanceSq(point.x, y, point.z) > .04) cow.setPositionAndUpdate(point.x, y, point.z);
            cow.rotationYaw = cow.rotationYawHead = cow.renderYawOffset = owner.rotationYaw;
            cow.motionX = cow.motionY = cow.motionZ = 0;
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onArrow(ProjectileImpactEvent.Arrow event) {
        EntityArrow arrow = event.getArrow();
        Entity hit = event.getRayTraceResult().entityHit;
        if (arrow.world.isRemote || hit == null) return;
        for (Map.Entry<EntityCreature, Guard> entry : GUARDS.entrySet()) {
            EntityCow cow = (EntityCow) entry.getKey();
            Guard guard = entry.getValue();
            if ((hit != guard.owner && hit != cow) || arrow.world != cow.world || !active(cow, guard)
                    || CowSkills.ally(guard.owner, arrow.shootingEntity)
                    || new Vec3d(arrow.motionX, 0, arrow.motionZ).normalize().dotProduct(CowSkills.facing(guard.owner)) >= -.2) {
                continue;
            }
            event.setCanceled(true);
            arrow.setDead();
            cow.playSound(SoundEvents.ITEM_SHIELD_BLOCK, .8F, 1.1F);
            ((WorldServer) cow.world).spawnParticle(EnumParticleTypes.CRIT,
                    cow.posX, cow.posY + cow.height * .65, cow.posZ, 12, .24, .24, .24, .1);
            return;
        }
    }

    static void clearSession() { GUARDS.clear(); }

    private static final class Guard {
        final EntityPlayerMP owner;
        final long end;

        Guard(EntityPlayerMP owner, long end) {
            this.owner = owner;
            this.end = end;
        }
    }
}
