package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class BestiaryKills {
    static final String SERVANT_OWNER_TAG = "necrocraft.owner";
    private static final ResourceLocation DRAGON = new ResourceLocation("ender_dragon");
    private static final ResourceLocation WITHER = new ResourceLocation("wither");
    private static final ResourceLocation ELDER_GUARDIAN = new ResourceLocation("elder_guardian");

    private static final Map<EntityDragon, UUID> DRAGON_KILLERS = new WeakHashMap<>();

    private BestiaryKills() {}

    public static int requiredKills(ResourceLocation mob) {
        return DRAGON.equals(mob) || WITHER.equals(mob) || ELDER_GUARDIAN.equals(mob) || QueenVariant.fromSoul(mob) != null ? 2 : 5;
    }

    static void clearSession() {
        DRAGON_KILLERS.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim.world.isRemote || !(victim instanceof EntityLiving) || victim instanceof EntityDragon
                || victim instanceof EntitySpiderQueen
                || CaveSpiderSkills.isHelper(victim) || isServant(victim)) {
            return;
        }
        Entity killer = event.getSource().getTrueSource();
        if (SpiderQueenEvents.isHelper(victim)) {
            if (killer instanceof EntityPlayerMP && victim.getEntityData().getBoolean(PlagueArena.WALL_BROOD)) {
                BestiaryProgress progress=BestiaryProgress.get((EntityPlayerMP)killer);
                ResourceLocation mob=EntityList.getKey(victim);
                if (progress!=null && SpiderFieldGuide.of(mob)!=null && progress.recordKill(mob))
                    BestiaryProgressNetwork.sendProgress((EntityPlayerMP)killer,progress.hasUnlocked(mob)?mob:null);
            }
            return;
        }
        if (killer instanceof EntityPlayerMP) {
            recordPlayerKill((EntityPlayerMP) killer, victim);
        } else if (killer instanceof EntityLiving && victim instanceof IMob && Servants.ownerOf(killer) != null) {
            rewardServantKill((EntityLiving) killer, victim);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDragonDamage(LivingDamageEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim.world.isRemote || !(victim instanceof EntityDragon) || isServant(victim)
                || event.getAmount() <= 0 || event.getAmount() < victim.getHealth()) {
            return;
        }
        EntityDragon dragon = (EntityDragon) victim;
        // The fatal hit can start the vanilla dying flight at 1 HP. Credit it when the death animation starts.
        Entity killer = event.getSource().getTrueSource();
        if (killer instanceof EntityPlayerMP) {
            DRAGON_KILLERS.put(dragon, killer.getUniqueID());
        } else {
            DRAGON_KILLERS.remove(dragon);
        }
    }

    @SubscribeEvent
    public static void onDragonUpdate(LivingUpdateEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (entity.world.isRemote || !(entity instanceof EntityDragon) || ((EntityDragon) entity).deathTicks != 1) {
            return;
        }
        UUID killer = DRAGON_KILLERS.remove(entity);
        if (killer != null && !isServant(entity)) {
            EntityPlayerMP player = entity.getServer().getPlayerList().getPlayerByUUID(killer);
            if (player != null) {
                recordPlayerKill(player, entity);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            UUID player = event.player.getUniqueID();
            DRAGON_KILLERS.values().removeIf(player::equals);
        }
    }

    private static boolean isServant(EntityLivingBase mob) {
        return mob.getEntityData().hasUniqueId(SERVANT_OWNER_TAG);
    }

    static void recordQueenVictory(EntityPlayerMP player, QueenVariant variant) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null) {
            ResourceLocation soul = variant.soulId;
            boolean recorded = progress.recordKill(soul);
            if (!recorded) progress.gainSoulExperience(soul, 87);
            progress.gainPlayerExperience(175);
            progress.queenVictoryBonus(variant);
            BestiaryProgressNetwork.sendProgress(player, recorded && progress.hasUnlocked(soul) ? soul : null);
        }
    }

    private static void recordPlayerKill(EntityPlayerMP player, EntityLivingBase victim) {
        if (player.getServer().getPlayerList().getPlayerByUUID(player.getUniqueID()) != player) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) {
            return;
        }
        ResourceLocation mob = EntityList.getKey(victim);
        ServantType type = ServantType.byId(mob);
        boolean changed = false;
        ResourceLocation unlockedSoul = null;
        if (mob != null && ("minecraft".equals(mob.getResourceDomain()) || SpiderFieldGuide.of(mob)!=null)
                && (type == null || type.isEnabled())) {
            changed = progress.recordKill(mob);
            if (changed && type != null && !type.legacyAi && progress.hasUnlocked(mob)) {
                progress.captureVariant(type, victim);
            }
            if (changed && progress.hasUnlocked(mob)) {
                unlockedSoul = mob;
            } else if (!changed) {
                changed = progress.gainSoulExperience(mob, (int) victim.getMaxHealth() / 4);
            }
        }
        if (victim instanceof IMob) {
            changed |= progress.gainPlayerExperience((int) victim.getMaxHealth() / 2);
        }
        if (changed) {
            BestiaryProgressNetwork.sendProgress(player, unlockedSoul);
        }
    }

    private static void rewardServantKill(EntityLiving killer, EntityLivingBase victim) {
        WorldServer world = (WorldServer) victim.world;
        EntityPlayerMP owner = world.getMinecraftServer().getPlayerList().getPlayerByUUID(Servants.ownerOf(killer));
        if (owner == null || owner.world != world || !Servants.servantsOf(owner).contains(killer)) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null) {
            return;
        }
        int experience = (int) victim.getMaxHealth() / 2;
        boolean changed = progress.gainPlayerExperience(experience);
        ResourceLocation killerSoul = servantSoul(killer);
        if (killerSoul != null) {
            changed |= progress.gainSoulExperience(killerSoul, experience);
        }
        // Copies of the same species share one soul and must only credit it once.
        if (experience >= 2) {
            Set<ResourceLocation> rewarded = new HashSet<>();
            rewarded.add(killerSoul);
            for (EntityLiving ally : Servants.servantsOf(owner)) {
                if (ally.world == world && ally.isEntityAlive() && ally.getDistanceSq(killer) <= 16 * 16
                        && world.getEntityFromUuid(ally.getUniqueID()) == ally) {
                    ResourceLocation soul = servantSoul(ally);
                    if (soul != null && rewarded.add(soul)) {
                        changed |= progress.gainSoulExperience(soul, experience / 2);
                    }
                }
            }
        }
        if (changed) {
            BestiaryProgressNetwork.sendProgress(owner);
        }
    }

    @Nullable
    private static ResourceLocation servantSoul(EntityLiving servant) {
        ServantType type = ServantType.of(servant);
        return type == null ? null : type.id;
    }
}
