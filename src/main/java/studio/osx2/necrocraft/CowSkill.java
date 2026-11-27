package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;

interface CowSkill extends ServantSkill {
    @Override
    default ServantType servantType() { return ServantType.COW; }

    int cooldownSeconds();

    boolean activate(EntityPlayerMP owner, EntityCow cow, int rank);

    default double atRank(int first, int last, int rank) {
        return ParrotSkills.scale(first + (last - first) * (rank - 1.0) / (SoulProgress.MAX_RANK - 1));
    }
}
