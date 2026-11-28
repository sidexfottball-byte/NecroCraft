package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ZombieSkills {
    private static final DoorBreachSkill DOOR = new DoorBreachSkill();
    private static final ThrownHandSkill HAND = new ThrownHandSkill();
    private static final FakeCorpseSkill CORPSE = new FakeCorpseSkill();
    private static final MarauderSkill MARAUDER = new MarauderSkill();
    private static final CemeterySkill CEMETERY = new CemeterySkill();

    private ZombieSkills() {}

    static void command(EntityPlayerMP owner, int slot) {
        if (!owner.isEntityAlive() || owner.isSpectator()) {
            return;
        }
        ZombieSkill skill;
        switch (slot) {
            case 0: skill = DOOR; break;
            case 2: skill = CORPSE; break;
            case 4: skill = CEMETERY; break;
            default: return;
        }
        EntityZombie zombie = findAvailable(owner, owner);
        if (zombie == null) {
            status(owner, "no_zombie");
            return;
        }
        trySkill(skill, owner, zombie, zombie.getAttackTarget(), true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(LivingDamageEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        if (target.world.isRemote || event.getAmount() <= 0 || !ServantAi.isAttackable(target)) {
            return;
        }
        if (source instanceof EntityPlayerMP && source.world == target.world) {
            EntityPlayerMP owner = (EntityPlayerMP) source;
            EntityZombie zombie = findAvailable(owner, target);
            if (zombie != null) {
                trySkill(HAND, owner, zombie, target, false);
                trySkill(MARAUDER, owner, zombie, target, false);
            }
        } else if (source instanceof EntityZombie && source.world == target.world && ServantType.of(source) == ServantType.ZOMBIE) {
            EntityZombie zombie = (EntityZombie) source;
            java.util.UUID ownerId = Servants.ownerOf(zombie);
            if (ownerId == null || isBusy(zombie) || zombie.getAttackTarget() != target) {
                return;
            }
            EntityPlayerMP owner = zombie.getServer().getPlayerList().getPlayerByUUID(ownerId);
            if (owner != null && owner.world == target.world && Servants.servantsOf(owner).contains(zombie)) {
                trySkill(MARAUDER, owner, zombie, target, false);
            }
        }
    }

    private static void trySkill(ZombieSkill skill, EntityPlayerMP owner, EntityZombie zombie,
                                 @Nullable EntityLivingBase target, boolean manual) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null || !owner.isEntityAlive() || owner.isSpectator()) {
            return;
        }
        int rank = skill.unlockedRank(progress);
        if (rank == 0) {
            if (manual) status(owner, "locked");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(skill.servantType(), skill.slot()) - now;
        if (remaining > 0) {
            if (manual) status(owner, "cooldown", (remaining + 19) / 20);
            return;
        }
        if (skill.activate(owner, zombie, target, rank)) {
            if (manual) ParrotSkills.record(owner, zombie, () ->
                    !isBusy(zombie) && skill.activate(owner, zombie, zombie.getAttackTarget(), rank));
            if (skill.cooldownSeconds() > 0) {
                progress.setSkillReadyAt(skill.servantType(), skill.slot(), now + 20L * skill.cooldownSeconds());
            }
        }
    }

    @Nullable
    private static EntityZombie findAvailable(EntityPlayerMP owner, Entity anchor) {
        double radius = NecroCraftConfig.ZOMBIE_SKILLS.ownerCommandRange;
        double maxDistance = radius * radius;
        EntityZombie best = null;
        for (EntityLiving servant : Servants.servantsOf(owner)) {
            if (ServantType.of(servant) == ServantType.ZOMBIE && servant.isEntityAlive() && servant.world == owner.world
                    && owner.world.getEntityByID(servant.getEntityId()) == servant && servant.getDistanceSq(owner) <= radius * radius
                    && !isBusy((EntityZombie) servant)) {
                double distance = servant.getDistanceSq(anchor);
                if (distance <= maxDistance) {
                    maxDistance = distance;
                    best = (EntityZombie) servant;
                }
            }
        }
        return best;
    }

    static boolean isBusy(EntityCreature servant) {
        return DoorBreachSkill.isWorking(servant) || FakeCorpseSkill.isFeigning(servant);
    }

    static boolean onZombieTick(EntityZombie zombie, @Nullable EntityPlayerMP owner) {
        MarauderSkill.tick(zombie);
        return CORPSE.tick(zombie, owner) || DOOR.tick(zombie, owner);
    }

    static void restoreOnJoin(EntityZombie zombie) {
        MarauderSkill.restoreOnJoin(zombie);
        FakeCorpseSkill.restoreOnJoin(zombie);
    }

    static void status(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.zombie_skill." + key, args), true);
    }

    static void clearSession() {
        DoorBreachSkill.clearSession();
        FakeCorpseSkill.clearSession();
    }
}
