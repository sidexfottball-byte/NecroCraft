package studio.osx2.necrocraft;

import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;

interface SpiderSkill extends ServantSkill {
    @Override
    default ServantType servantType() { return ServantType.SPIDER; }

    default int cooldownSeconds() { return 0; }

    boolean activate(EntityPlayerMP owner, EntitySpider spider, int rank);

    default double atRank(int first, int last, int rank) {
        return ParrotSkills.scale(first + (last - first) * (rank - 1.0) / (SoulProgress.MAX_RANK - 1));
    }
}
