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
        } else if (killer instanceof EntityLiving && Servants.ownerOf(killer) != null) {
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
            ServantType queenType = ServantType.forQueen(variant);
            if (progress.hasTamedQueen(variant)) ShadowArmy.gain(player, progress, soul, 87);
            else if (queenType != null) ShadowExtraction.offer(player, progress, soul, queenType, null, variant, player.posX, player.posY, player.posZ);
            progress.gainPlayerExperience(175);
            progress.queenVictoryBonus(variant);
            if (GateSystem.lair(player.getServerWorld(), player.getPosition())) GateSystem.lairCleared(player, LairPortalKind.rankOf(variant));
            BestiaryProgressNetwork.sendProgress(player);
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
        if (givesShadow(victim, mob, type)) {
            if (progress.hasUnlocked(mob)) changed = ShadowArmy.gain(player, progress, mob, (int) victim.getMaxHealth() / 4);
            offerShadow(player, progress, mob, type, victim);
        }
        if (victim instanceof IMob) {
            changed |= progress.gainPlayerExperience((int) victim.getMaxHealth() / 2);
        }
        if (changed) {
            BestiaryProgressNetwork.sendProgress(player, unlockedSoul);
        }
    }

    /** Every fresh corpse leaves its shadow to be taken, while there is room for one more of its kind. */
    private static void offerShadow(EntityPlayerMP player, BestiaryProgress progress, ResourceLocation mob,
                                    @Nullable ServantType type, EntityLivingBase victim) {
        if (type == null || type.isQueen() || type.isNamed() || leavesNamedShadow(progress, victim)) return;
        // The harvest contract asks for shadows even of those the player has enough of.
        if (!ShadowExtraction.wanted(progress, mob) && !SystemQuests.wants(player, SystemQuests.Quest.HARVEST)) return;
        ShadowExtraction.offer(player, progress, mob, type, victim, null, victim.posX, victim.posY, victim.posZ);
    }

    /** What may leave a shadow: the same creatures whoever struck the last blow. */
    private static boolean givesShadow(EntityLivingBase victim, @Nullable ResourceLocation mob, @Nullable ServantType type) {
        // A showcase (including /summon and the animation command) is not a tower victory.
        if (victim instanceof EntityNecromancer && !((EntityNecromancer) victim).yieldsShadow()) return false;
        if (victim instanceof EntityStoneWatcher && !((EntityStoneWatcher)victim).yieldsShadow()) return false;
        // an honest hunter gives no shadow: only one that turned on its leader
        if (victim instanceof EntityMercenary && !((EntityMercenary) victim).traitor()) return false;
        return mob != null && ("minecraft".equals(mob.getResourceDomain()) || SpiderFieldGuide.of(mob) != null
                || ServantType.isGoblin(mob) || ServantType.catalogMob(mob) || ServantType.isMercenary(mob) || type == ServantType.NECROMANCER)
                && (type == null || type.isEnabled());
    }

    /** The master of an A or S gate: its named shadow is offered when the gate falls, in place of the ordinary one. */
    private static boolean leavesNamedShadow(BestiaryProgress progress, EntityLivingBase victim) {
        if (victim.dimension != GateSystem.ID || !victim.getEntityData().getBoolean("NecroCraftGateBoss")) return false;
        GateData.Gate gate = GateData.get(victim.getServer().getWorld(0)).gates.get(victim.getEntityData().getInteger(GateDungeon.TAG));
        ServantType named = gate == null || gate.private_() ? null : NamedShadows.ofRank(gate.rank);
        return named != null && !progress.hasUnlocked(named.id);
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
        ResourceLocation mob = EntityList.getKey(victim);
        ServantType type = ServantType.byId(mob);
        // what the shadow cut down can be raised just as what the player cuts down
        if (givesShadow(victim, mob, type)) offerShadow(owner, progress, mob, type, victim);
        if (!(victim instanceof IMob)) return;
        int experience = (int) victim.getMaxHealth() / 2;
        boolean changed = progress.gainPlayerExperience(experience);
        ResourceLocation killerSoul = servantSoul(killer);
        if (killerSoul != null) {
            changed |= ShadowArmy.gain(owner, progress, killerSoul, experience);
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
                        changed |= ShadowArmy.gain(owner, progress, soul, experience / 2);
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
