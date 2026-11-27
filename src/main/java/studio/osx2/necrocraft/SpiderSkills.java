package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentTranslation;

final class SpiderSkills {
    static final NecroCraftConfig.SpiderSkills CONFIG = NecroCraftConfig.SPIDER_SKILLS;
    private static final SpiderSkill[] SKILLS = {new WallClimbSkill(), new WebTripwireSkill(),
            new WebHarpoonSkill(), new WebCocoonSkill(), new WebDomeSkill()};

    private SpiderSkills() {}

    static void command(EntityPlayerMP owner, int slot) {
        if (slot < 0 || slot >= SKILLS.length || !owner.isEntityAlive() || owner.isSpectator()) return;
        if (slot == 0) {
            EntitySpider aimed = (EntitySpider) ServantSkills.aimedServant(owner, ServantType.SPIDER);
            if (aimed != null) use(owner, aimed, slot);
            else status(owner, "aim_spider");
            return;
        }
        EntitySpider spider = owner.getRidingEntity() instanceof EntitySpider
                && ally(owner, owner.getRidingEntity()) && ServantType.of(owner.getRidingEntity()) == ServantType.SPIDER
                ? (EntitySpider) owner.getRidingEntity()
                : (EntitySpider) ServantSkills.nearest(owner, ServantType.SPIDER, CONFIG.commandRange);
        if (spider == null) {
            status(owner, "no_spider");
            return;
        }
        use(owner, spider, slot);
    }

    static void use(EntityPlayerMP owner, EntitySpider spider, int slot) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        SpiderSkill skill = SKILLS[slot];
        int rank = progress == null ? 0 : skill.unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(ServantType.SPIDER, slot) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
            return;
        }
        if (skill.activate(owner, spider, rank)) {
            ParrotSkills.record(owner, spider, () -> skill.activate(owner, spider, rank));
            if (skill.cooldownSeconds() > 0) {
                progress.setSkillReadyAt(ServantType.SPIDER, slot, now + 20L * skill.cooldownSeconds());
            }
        }
    }

    static boolean ally(EntityPlayerMP owner, Entity entity) {
        return entity == owner || owner.getUniqueID().equals(Servants.ownerOf(entity));
    }

    static boolean boss(Entity entity) {
        return entity instanceof EntityLivingBase && (!entity.isNonBoss()
                || BestiaryKills.requiredKills(net.minecraft.entity.EntityList.getKey(entity)) == 2);
    }

    static void status(EntityPlayerMP owner, String key, Object... args) {
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.spider_skill." + key, args), true);
    }
}
