package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class MooshroomSkills {
    static final NecroCraftConfig.MooshroomSkills CONFIG = NecroCraftConfig.MOOSHROOM_SKILLS;
    private static final MooshroomSkill[] SKILLS = {new DailyStewSkill(), new MushroomTrampolineSkill(),
            new HallucinationSkill(), new FungalNetworkSkill(), new FairyRingSkill()};

    private MooshroomSkills() {}

    static void command(EntityPlayerMP owner, int slot) {
        if (slot < 0 || slot >= SKILLS.length || !owner.isEntityAlive() || owner.isSpectator()) return;
        MooshroomSkill skill = SKILLS[slot];
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = progress == null ? 0 : skill.unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        EntityMooshroom cow = (EntityMooshroom) ServantSkills.nearest(owner, ServantType.MOOSHROOM, CONFIG.commandRange);
        if (cow == null) {
            status(owner, "no_mooshroom");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(ServantType.MOOSHROOM, slot) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
        } else if (skill.activate(owner, cow, rank)) {
            ParrotSkills.record(owner, cow, () -> skill.activate(owner, cow, rank));
            progress.setSkillReadyAt(ServantType.MOOSHROOM, slot, now + 20L * skill.cooldownSeconds());
        }
    }

    static boolean ally(EntityPlayerMP owner, Entity entity) {
        return entity == owner || owner.getUniqueID().equals(Servants.ownerOf(entity));
    }

    static boolean hostile(Entity entity) {
        return entity instanceof IMob && entity.isEntityAlive()
                && !entity.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)
                && (!(entity instanceof IEntityOwnable) || ((IEntityOwnable) entity).getOwnerId() == null);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void keepServant(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof EntityMooshroom) || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || Servants.ownerOf(event.getTarget()) == null
                || (event.getItemStack().getItem() != Items.BOWL && event.getItemStack().getItem() != Items.SHEARS)) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        status(player, event.getItemStack().getItem() == Items.BOWL ? "stew_key" : "shear");
        player.sendContainerToPlayer(player.inventoryContainer);
    }

    static void status(EntityPlayerMP owner, String key, Object... args) {
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.mooshroom_skill." + key, args), true);
    }

    static void clearSession() {
        HallucinationSkill.clearSession();
        FairyRingSkill.clearSession();
    }
}
