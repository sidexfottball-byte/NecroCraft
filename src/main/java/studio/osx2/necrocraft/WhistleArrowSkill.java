package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WhistleArrowSkill implements ServantSkill {
    private static final Map<WorldServer, Map<EntityLiving, LookAtImpact>> WATCHING = new IdentityHashMap<>();

    @Override
    public ServantType servantType() {
        return ServantType.SKELETON;
    }

    @Override
    public int slot() {
        return 3;
    }

    void onImpact(EntityPlayerMP owner, Vec3d point) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null) {
            return;
        }
        int rank = unlockedRank(progress);
        long now = Servants.worldTime(owner);
        if (rank == 0 || now < progress.skillReadyAt(servantType(), slot())) {
            return;
        }
        WorldServer world = owner.getServerWorld();
        NecroCraftConfig.SkeletonSkills config = NecroCraftConfig.SKELETON_SKILLS;
        double radius = SkeletonArrowSkills.rankScale(config.whistleRankOneRadius, config.whistleRankSixRadius, rank);
        double radiusSquared = radius * radius;
        long until = world.getTotalWorldTime() + 20L * config.whistleDurationSeconds;
        AxisAlignedBB area = new AxisAlignedBB(point.x, point.y, point.z, point.x, point.y, point.z).grow(radius);
        boolean applied = false;
        for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, area,
                target -> ServantSkills.canControl(target) && !target.isAIDisabled()
                        && target.getDistanceSq(point.x, point.y, point.z) <= radiusSquared)) {
            Map<EntityLiving, LookAtImpact> goals = WATCHING.computeIfAbsent(world, ignored -> new HashMap<>());
            if (!goals.containsKey(mob)) {
                LookAtImpact goal = new LookAtImpact(mob, point, until);
                goals.put(mob, goal);
                mob.tasks.addTask(0, goal);
                applied = true;
            }
        }
        if (applied) {
            progress.setSkillReadyAt(servantType(), slot(), now + 20L * config.whistleCooldownSeconds);
            world.playSound(null, point.x, point.y, point.z, SoundEvents.ENTITY_ARROW_HIT,
                    SoundCategory.HOSTILE, 0.8F, 1.65F);
        }
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Map<EntityLiving, LookAtImpact> goals = WATCHING.get(event.world);
        if (goals == null) {
            return;
        }
        Iterator<Map.Entry<EntityLiving, LookAtImpact>> iterator = goals.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<EntityLiving, LookAtImpact> entry = iterator.next();
            if (!entry.getValue().shouldContinueExecuting()
                    || event.world.getEntityByID(entry.getKey().getEntityId()) != entry.getKey()) {
                entry.getKey().tasks.removeTask(entry.getValue());
                iterator.remove();
            }
        }
        if (goals.isEmpty()) {
            WATCHING.remove(event.world);
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        Map<EntityLiving, LookAtImpact> goals = WATCHING.remove(event.getWorld());
        if (goals != null) {
            goals.forEach((mob, goal) -> mob.tasks.removeTask(goal));
        }
    }

    static void clearSession() {
        WATCHING.values().forEach(goals -> goals.forEach((mob, goal) -> mob.tasks.removeTask(goal)));
        WATCHING.clear();
    }

    private static final class LookAtImpact extends EntityAIBase {
        private final EntityLiving mob;
        private final Vec3d point;
        private final long until;

        LookAtImpact(EntityLiving mob, Vec3d point, long until) {
            this.mob = mob;
            this.point = point;
            this.until = until;
            setMutexBits(2);
        }

        @Override
        public boolean shouldExecute() {
            return mob.world.getTotalWorldTime() < until && ServantSkills.canControl(mob);
        }

        @Override
        public boolean shouldContinueExecuting() {
            return shouldExecute();
        }

        @Override
        public void updateTask() {
            mob.getLookHelper().setLookPosition(point.x, point.y, point.z, 60, 60);
        }
    }
}
