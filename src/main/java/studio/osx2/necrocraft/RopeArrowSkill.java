package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class RopeArrowSkill implements ServantSkill {
    private static final Map<EntityPlayerMP, Pull> PULLS = new WeakHashMap<>();

    @Override
    public ServantType servantType() {
        return ServantType.SKELETON;
    }

    @Override
    public int slot() {
        return 0;
    }

    void activate(EntityPlayerMP owner) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null || !canPull(owner)) {
            return;
        }
        int rank = unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(servantType(), slot()) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
            return;
        }
        NecroCraftConfig.SkeletonSkills config = NecroCraftConfig.SKELETON_SKILLS;
        EntityCreature archer = ServantSkills.nearest(owner, servantType(), config.ropeSkeletonRange);
        if (archer == null) {
            status(owner, "no_skeleton");
            return;
        }
        if (cast(owner, archer, rank)) {
            progress.setSkillReadyAt(servantType(), slot(), now + 20L * config.ropeCooldownSeconds);
            ParrotSkills.record(owner, archer, () -> cast(owner, archer, rank));
        }
    }

    private boolean cast(EntityPlayerMP owner, EntityCreature archer, int rank) {
        if (!canPull(owner) || ParrotSkills.isCopy() && PULLS.containsKey(owner)) return false;
        NecroCraftConfig.SkeletonSkills config = NecroCraftConfig.SKELETON_SKILLS;
        double range = ParrotSkills.scale(SkeletonArrowSkills.rankScale(config.ropeRankOneRange, config.ropeRankSixRange, rank));
        WorldServer world = owner.getServerWorld();
        Vec3d eyes = owner.getPositionEyes(1);
        RayTraceResult hit = world.rayTraceBlocks(eyes, eyes.add(owner.getLook(1).scale(range)), false, true, false);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || hit.sideHit == null) {
            status(owner, "no_anchor");
            return false;
        }

        Vec3d origin = owner.getPositionVector();
        EnumFacing face = hit.sideHit;
        double offset = owner.width * 0.5 + 0.12;
        double y = face == EnumFacing.UP ? hit.hitVec.y + 0.05
                : face == EnumFacing.DOWN ? hit.hitVec.y - owner.height - 0.05 : hit.hitVec.y - owner.height * 0.5;
        Vec3d goal = new Vec3d(hit.hitVec.x + offset * face.getDirectionVec().getX(), y,
                hit.hitVec.z + offset * face.getDirectionVec().getZ());
        Vec3d delta = goal.subtract(origin);
        if (delta.lengthSquared() > range * range) {
            goal = origin.add(delta.normalize().scale(range));
        }
        Pull pull = new Pull(world, goal, config.ropeBlocksPerTick, range);
        if (!advance(owner, pull)) {
            status(owner, "no_anchor");
            return false;
        }
        PULLS.put(owner, pull);
        SkeletonArrowSkills.trace(world, SkeletonArrowSkills.middle(archer), hit.hitVec);
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        Pull pull = PULLS.get(player);
        if (pull != null && (!canPull(player) || player.world != pull.world || !advance(player, pull))) {
            PULLS.remove(player);
        }
    }

    private static boolean advance(EntityPlayerMP player, Pull pull) {
        Vec3d delta = pull.goal.subtract(player.getPositionVector());
        double distance = delta.lengthVector();
        if (distance < 0.08 || pull.remaining <= 0) {
            return false;
        }
        double step = Math.min(distance, Math.min(pull.step, pull.remaining));
        Vec3d movement = delta.scale(step / distance);
        if (!Servants.hasRoom(player, pull.world,
                player.getEntityBoundingBox().union(player.getEntityBoundingBox().offset(movement)))) {
            return false;
        }
        pull.remaining -= step;
        Vec3d next = player.getPositionVector().add(movement);
        player.connection.setPlayerLocation(next.x, next.y, next.z, player.rotationYaw, player.rotationPitch);
        player.fallDistance = 0;
        return true;
    }

    private static boolean canPull(EntityPlayerMP player) {
        return player.isEntityAlive() && !player.isSpectator() && !player.isRiding() && !player.isElytraFlying();
    }

    private static void status(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.rope_arrow." + key, args), true);
    }

    static void clearSession() {
        PULLS.clear();
    }

    private static final class Pull {
        final WorldServer world;
        final Vec3d goal;
        final double step;
        double remaining;

        Pull(WorldServer world, Vec3d goal, double step, double remaining) {
            this.world = world;
            this.goal = goal;
            this.step = step;
            this.remaining = remaining;
        }
    }
}
