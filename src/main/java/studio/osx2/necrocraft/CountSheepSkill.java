package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class CountSheepSkill implements SheepSkill {
    private static final String SLEEP_TAG = "necrocraft.sheep_sleep_until";
    private final Map<EntitySheep, Map<EntityLiving, Long>> looking = new WeakHashMap<>();

    @Override
    public int slot() { return 3; }

    @Override
    public int cooldownSeconds() { return SheepSkills.CONFIG.sleepCooldown; }

    boolean tick(EntitySheep sheep, int rank) {
        NecroCraftConfig.SheepSkills config = SheepSkills.CONFIG;
        WorldServer world = (WorldServer) sheep.world;
        Map<EntityLiving, Long> previous = looking.get(sheep);
        Map<EntityLiving, Long> current = new HashMap<>();
        long now = world.getTotalWorldTime();
        long required = 20L * config.sleepGazeSeconds;
        boolean cast = false;
        for (EntityLiving enemy : world.getEntitiesWithinAABB(EntityLiving.class, sheep.getEntityBoundingBox().grow(config.sleepRadius),
                mob -> !mob.isAIDisabled() && ServantSkills.canControl(mob)
                        && mob.getDistanceSq(sheep) <= config.sleepRadius * config.sleepRadius)) {
            Vec3d towardSheep = sheep.getPositionEyes(1).subtract(enemy.getPositionEyes(1)).normalize();
            if (enemy.getLook(1).dotProduct(towardSheep) < config.sleepLookDot || !enemy.getEntitySenses().canSee(sheep)) {
                continue;
            }
            long since = previous == null ? now : previous.getOrDefault(enemy, now);
            if (now - since >= required) {
                sleep(enemy, now + ServantSkills.durationTicks(config.sleepFirstSeconds, config.sleepLastSeconds, rank));
                cast = true;
            } else {
                current.put(enemy, since);
            }
        }
        if (cast || current.isEmpty()) {
            looking.remove(sheep);
        } else {
            looking.put(sheep, current);
        }
        if (cast) sheep.playSound(SoundEvents.BLOCK_NOTE_CHIME, 1, .75F);
        return cast;
    }

    private static void sleep(EntityLiving enemy, long until) {
        enemy.getEntityData().setLong(SLEEP_TAG, until);
        enemy.setAttackTarget(null);
        enemy.getNavigator().clearPath();
        enemy.setNoAI(true);
        enemy.motionX = enemy.motionZ = 0;
        draw(enemy);
    }

    @SubscribeEvent
    public static void sleepTick(LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityLiving) || event.getEntity().world.isRemote) return;
        EntityLiving mob = (EntityLiving) event.getEntityLiving();
        NBTTagCompound data = mob.getEntityData();
        if (!data.hasKey(SLEEP_TAG, 99)) return;
        if (mob.world.getTotalWorldTime() >= data.getLong(SLEEP_TAG) || !ServantSkills.canControl(mob)) {
            mob.setNoAI(false);
            data.removeTag(SLEEP_TAG);
            return;
        }
        mob.motionX = mob.motionZ = 0;
        if (mob.ticksExisted % 10 == 0) draw(mob);
    }

    @SubscribeEvent
    public static void preventSleepingMelee(LivingAttackEvent event) {
        Entity source = event.getSource().getImmediateSource();
        if (source instanceof EntityLiving && !source.world.isRemote
                && source == event.getSource().getTrueSource()
                && source.getEntityData().getLong(SLEEP_TAG) > source.world.getTotalWorldTime()) {
            event.setCanceled(true);
        }
    }

    private static void draw(EntityLiving enemy) {
        ((WorldServer) enemy.world).spawnParticle(EnumParticleTypes.SPELL_MOB_AMBIENT,
                enemy.posX, enemy.posY + enemy.height + .2, enemy.posZ, 6, .22, .12, .22, .0);
    }

    void reset(EntitySheep sheep) { looking.remove(sheep); }

    void clear() { looking.clear(); }
}
