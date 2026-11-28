package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.util.text.TextComponentTranslation;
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
public final class DecoyEggSkill implements ServantSkill {
    private static final Map<WorldServer, Map<EntityDecoyEgg, Map<EntityLiving, Lure>>> ACTIVE = new IdentityHashMap<>();

    @Override
    public ServantType servantType() {
        return ServantType.CHICKEN;
    }

    @Override
    public int slot() {
        return 1;
    }

    void activate(EntityPlayerMP owner) {
        BestiaryProgress data = BestiaryProgress.get(owner);
        if (data == null || !owner.isEntityAlive() || owner.isSpectator()) {
            return;
        }
        SoulProgress soul = data.soul(servantType().id);
        int rank = soul.rank(slot());
        if (!data.hasUnlocked(servantType().id) || soul.level() < SoulProgress.requiredLevel(slot()) || rank == 0) {
            status(owner, "locked");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = data.skillReadyAt(servantType(), slot()) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
            return;
        }
        WorldServer world = owner.getServerWorld();
        EntityCreature chicken = null;
        for (EntityLiving servant : Servants.servantsOf(owner)) {
            if (ServantType.of(servant) == servantType() && servant.world == world && servant.isEntityAlive()
                    && world.getEntityByID(servant.getEntityId()) == servant) {
                chicken = (EntityCreature) servant;
                break;
            }
        }
        if (chicken == null) {
            status(owner, "no_chicken");
            return;
        }

        if (cast(owner, rank)) {
            data.setSkillReadyAt(servantType(), slot(), now + 20L * NecroCraftConfig.DECOY_EGG.cooldownSeconds);
            ParrotSkills.record(owner, chicken, () -> cast(owner, rank));
        }
    }

    private boolean cast(EntityPlayerMP owner, int rank) {
        WorldServer world = owner.getServerWorld();
        NecroCraftConfig.DecoyEgg config = NecroCraftConfig.DECOY_EGG;
        EntityDecoyEgg egg = new EntityDecoyEgg(world);
        if (!Servants.placeAtAim(owner, world, egg, config.castDistance)) {
            status(owner, "bad_position");
            return false;
        }
        egg.expireAt(world.getTotalWorldTime() + durationTicks(config, rank));
        if (!world.spawnEntity(egg)) {
            status(owner, "bad_position");
            return false;
        }

        Map<EntityLiving, Lure> lures = new HashMap<>();
        ACTIVE.computeIfAbsent(world, ignored -> new HashMap<>()).put(egg, lures);
        updateLures(egg, lures);
        status(owner, "cast");
        return true;
    }

    private static long durationTicks(NecroCraftConfig.DecoyEgg config, int rank) {
        double step = ((double) config.rankSixDurationSeconds - config.rankOneDurationSeconds) / (SoulProgress.MAX_RANK - 1);
        return ParrotSkills.scale(Math.round(20 * (config.rankOneDurationSeconds + step * (rank - 1))));
    }

    private static void status(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.decoy." + key, args), true);
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) {
            return;
        }
        Map<EntityDecoyEgg, Map<EntityLiving, Lure>> eggs = ACTIVE.get(event.world);
        if (eggs == null) {
            return;
        }
        Iterator<Map.Entry<EntityDecoyEgg, Map<EntityLiving, Lure>>> iterator = eggs.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<EntityDecoyEgg, Map<EntityLiving, Lure>> entry = iterator.next();
            EntityDecoyEgg egg = entry.getKey();
            if (!egg.isActive() || event.world.getEntityByID(egg.getEntityId()) != egg) {
                releaseLures(entry.getValue());
                egg.setDead();
                iterator.remove();
            } else if (egg.ticksExisted % 5 == 0) {
                updateLures(egg, entry.getValue());
            }
        }
        if (eggs.isEmpty()) {
            ACTIVE.remove(event.world);
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        Map<EntityDecoyEgg, Map<EntityLiving, Lure>> eggs = ACTIVE.remove(event.getWorld());
        if (eggs != null) {
            eggs.values().forEach(DecoyEggSkill::releaseLures);
        }
    }

    static void clearSession() {
        ACTIVE.values().forEach(eggs -> eggs.values().forEach(DecoyEggSkill::releaseLures));
        ACTIVE.clear();
    }

    private static void releaseLures(Map<EntityLiving, Lure> lures) {
        lures.forEach((mob, lure) -> mob.tasks.removeTask(lure));
    }

    private static void updateLures(EntityDecoyEgg egg, Map<EntityLiving, Lure> lures) {
        Iterator<Map.Entry<EntityLiving, Lure>> iterator = lures.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<EntityLiving, Lure> entry = iterator.next();
            if (!entry.getValue().canLure()) {
                entry.getKey().tasks.removeTask(entry.getValue());
                iterator.remove();
            }
        }
        double radius = NecroCraftConfig.DECOY_EGG.lureRadius;
        double radiusSquared = radius * radius;
        for (EntityLiving mob : egg.world.getEntitiesWithinAABB(EntityLiving.class, egg.getEntityBoundingBox().grow(radius),
                target -> isEligible(target) && target.getDistanceSq(egg) <= radiusSquared)) {
            if (lures.containsKey(mob) || mob.tasks.taskEntries.stream().anyMatch(entry -> entry.action instanceof Lure)) {
                continue;
            }
            Lure lure = new Lure(mob, egg, radiusSquared);
            lures.put(mob, lure);
            mob.tasks.addTask(0, lure);
        }
    }

    private static boolean isEligible(EntityLiving mob) {
        return mob instanceof IMob && mob.isEntityAlive() && !mob.isAIDisabled() && mob.isNonBoss()
                && !(mob instanceof EntitySlime)
                && BestiaryKills.requiredKills(EntityList.getKey(mob)) != 2
                && !mob.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)
                && (!(mob instanceof IEntityOwnable) || ((IEntityOwnable) mob).getOwnerId() == null)
                && mob.getNavigator() instanceof PathNavigateGround;
    }

    private static final class Lure extends EntityAIBase {
        private final EntityLiving mob;
        private final EntityDecoyEgg egg;
        private final double radiusSquared;
        private EntityLivingBase previousTarget;
        private int repath;

        Lure(EntityLiving mob, EntityDecoyEgg egg, double radiusSquared) {
            this.mob = mob;
            this.egg = egg;
            this.radiusSquared = radiusSquared;
            setMutexBits(3);
        }

        boolean canLure() {
            return egg.isActive() && mob.world == egg.world && isEligible(mob)
                    && mob.world.getEntityByID(mob.getEntityId()) == mob && mob.getDistanceSq(egg) <= radiusSquared;
        }

        @Override
        public boolean shouldExecute() {
            return canLure();
        }

        @Override
        public boolean shouldContinueExecuting() {
            return canLure();
        }

        @Override
        public void startExecuting() {
            previousTarget = mob.getAttackTarget();
            mob.getNavigator().clearPath();
            repath = 0;
        }

        @Override
        public void updateTask() {
            if (mob.getAttackTarget() != null) {
                mob.setAttackTarget(null);
            }
            mob.getLookHelper().setLookPosition(egg.posX, egg.posY, egg.posZ, 30, 30);
            if (mob.getDistanceSq(egg) <= 1) {
                mob.getNavigator().clearPath();
            } else if (--repath <= 0) {
                repath = 5;
                mob.getNavigator().tryMoveToXYZ(egg.posX, egg.posY, egg.posZ, 1.0);
            }
        }

        @Override
        public void resetTask() {
            mob.getNavigator().clearPath();
            if (mob.isEntityAlive() && mob.getAttackTarget() == null && previousTarget != null
                    && previousTarget.isEntityAlive() && previousTarget.world == mob.world) {
                mob.setAttackTarget(previousTarget);
            }
            previousTarget = null;
        }
    }
}
