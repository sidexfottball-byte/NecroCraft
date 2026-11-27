package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;

interface PigSkill extends ServantSkill {
    @Override
    default ServantType servantType() { return ServantType.PIG; }

    int cooldownSeconds();

    default double atRank(int first, int last, int rank) {
        return ParrotSkills.scale(first + (last - first) * (rank - 1.0) / (SoulProgress.MAX_RANK - 1));
    }

    interface Command extends PigSkill {
        boolean activate(EntityPlayerMP owner, EntityPig pig, int rank);
    }
}
