package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayerMP;

interface SheepSkill extends ServantSkill {
    @Override
    default ServantType servantType() { return ServantType.SHEEP; }

    int cooldownSeconds();

    default double atRank(int first, int last, int rank) {
        return ParrotSkills.scale(first + (last - first) * (rank - 1.0) / (SoulProgress.MAX_RANK - 1));
    }

    interface Command extends SheepSkill {
        boolean activate(EntityPlayerMP owner, EntitySheep sheep, BestiaryProgress progress, int rank);
    }
}
