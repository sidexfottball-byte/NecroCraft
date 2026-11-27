package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SheepSkills {
    static final NecroCraftConfig.SheepSkills CONFIG = NecroCraftConfig.SHEEP_SKILLS;
    private static final ColoredWoolSkill COLORED = new ColoredWoolSkill();
    private static final WoolCocoonSkill COCOON = new WoolCocoonSkill();
    private static final StaticWoolSkill STATIC = new StaticWoolSkill();
    private static final CountSheepSkill COUNT = new CountSheepSkill();
    private static final CloudFleeceSkill CLOUD = new CloudFleeceSkill();

    private SheepSkills() {}

    static void command(EntityPlayerMP owner, int slot) {
        if (!owner.isEntityAlive() || owner.isSpectator()) return;
        SheepSkill.Command skill;
        switch (slot) {
            case 0: skill = COLORED; break;
            case 1: skill = COCOON; break;
            case 4: skill = CLOUD; break;
            default: return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = progress == null ? 0 : skill.unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        EntitySheep sheep = (EntitySheep) ServantSkills.nearest(owner, ServantType.SHEEP, CONFIG.commandRange);
        if (sheep == null) {
            status(owner, "no_sheep");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(ServantType.SHEEP, slot) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
        } else if (skill.activate(owner, sheep, progress, rank)) {
            ParrotSkills.record(owner, sheep, () -> skill.activate(owner, sheep, progress, rank));
            cooldown(progress, skill, now);
        }
    }

    @SubscribeEvent
    public static void tick(LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntitySheep) || event.getEntity().world.isRemote) return;
        EntitySheep sheep = (EntitySheep) event.getEntityLiving();
        ColoredWoolSkill.tick(sheep);
        UUID id = Servants.ownerOf(sheep);
        if (id == null) return;
        EntityPlayerMP owner = sheep.getServer().getPlayerList().getPlayerByUUID(id);
        if (owner == null || !owner.isEntityAlive() || owner.isSpectator() || owner.world != sheep.world
                || sheep.getDistanceSq(owner) > CONFIG.commandRange * CONFIG.commandRange) {
            STATIC.reset(sheep);
            COUNT.reset(sheep);
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null) return;
        long now = Servants.worldTime(owner);
        int staticRank = STATIC.unlockedRank(progress);
        int sleepRank = COUNT.unlockedRank(progress);
        if (staticRank > 0 && STATIC.tick(sheep, staticRank, now >= progress.skillReadyAt(ServantType.SHEEP, STATIC.slot()))) {
            cooldown(progress, STATIC, now);
        }
        if (sleepRank > 0 && now >= progress.skillReadyAt(ServantType.SHEEP, COUNT.slot())) {
            if (COUNT.tick(sheep, sleepRank)) cooldown(progress, COUNT, now);
        } else {
            COUNT.reset(sheep);
        }
    }

    private static void cooldown(BestiaryProgress progress, SheepSkill skill, long now) {
        progress.setSkillReadyAt(ServantType.SHEEP, skill.slot(), now + 20L * skill.cooldownSeconds());
    }

    static void status(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.sheep_skill." + key, args), true);
    }

    static void clearSession() {
        STATIC.clear();
        COUNT.clear();
        WoolCocoonSkill.clearSession();
    }
}
