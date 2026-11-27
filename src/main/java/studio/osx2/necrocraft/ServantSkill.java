package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayerMP;

interface ServantSkill {
    ServantType servantType();

    int slot();

    default int unlockedRank(BestiaryProgress progress) {
        if (!progress.hasUnlocked(servantType().id)) {
            return 0;
        }
        SoulProgress soul = progress.soul(servantType().id);
        return soul.level() >= SoulProgress.requiredLevel(slot()) ? soul.rank(slot()) : 0;
    }

    default void onSecond(EntityCreature servant, EntityPlayerMP owner, int rank) {}
}
