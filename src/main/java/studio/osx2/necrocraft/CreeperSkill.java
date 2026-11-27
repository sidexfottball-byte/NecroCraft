package studio.osx2.necrocraft;

import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayerMP;

interface CreeperSkill extends ServantSkill {
    @Override
    default ServantType servantType() { return ServantType.CREEPER; }

    int cooldownSeconds();

    boolean activate(EntityPlayerMP owner, EntityCreeper creeper, int rank, boolean alternate);

    default double atRank(int first, int last, int rank) {
        return ParrotSkills.scale(first + (last - first) * (rank - 1.0) / (SoulProgress.MAX_RANK - 1));
    }
}
