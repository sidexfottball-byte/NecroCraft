package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;

interface MooshroomSkill extends ServantSkill {
    @Override
    default ServantType servantType() { return ServantType.MOOSHROOM; }

    int cooldownSeconds();

    boolean activate(EntityPlayerMP owner, EntityMooshroom cow, int rank);

    default double atRank(int first, int last, int rank) {
        return ParrotSkills.scale(first + (last - first) * (rank - 1.0) / (SoulProgress.MAX_RANK - 1));
    }
}
