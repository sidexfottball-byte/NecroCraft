package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.text.TextComponentTranslation;

final class GoldenEggSkill implements ServantSkill {
    @Override
    public ServantType servantType() {
        return ServantType.CHICKEN;
    }

    @Override
    public int slot() {
        return 4;
    }

    @Override
    public void onSecond(EntityCreature servant, EntityPlayerMP owner, int rank) {
        double range = NecroCraftConfig.PRODUCTION.ownerDistance;
        if (servant.getDistanceSq(owner) > range * range) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress != null && progress.advanceGoldenEgg(Servants.worldTime(owner) / 20,
                NecroCraftConfig.GOLDEN_EGG.productionSeconds)) {
            BestiaryProgressNetwork.sendGoldenEggState(owner, true);
            owner.sendStatusMessage(new TextComponentTranslation("necrocraft.golden_egg.ready"), true);
        }
    }

    void eat(EntityPlayerMP owner) {
        if (!owner.isEntityAlive() || owner.isSpectator()) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null) {
            return;
        }
        int rank = unlockedRank(progress);
        if (rank == 0 || !progress.consumeGoldenEgg()) {
            BestiaryProgressNetwork.sendGoldenEggState(owner, progress.goldenEggReady());
            return;
        }

        NecroCraftConfig.GoldenEgg config = NecroCraftConfig.GOLDEN_EGG;
        int duration = (int) ServantSkills.durationTicks(config.rankOneAbsorptionSeconds, config.rankSixAbsorptionSeconds, rank);
        owner.removePotionEffect(MobEffects.POISON);
        owner.extinguish();
        owner.addPotionEffect(new PotionEffect(MobEffects.ABSORPTION, duration, config.absorptionLevel - 1));
        owner.playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.9F, 1.0F);
        BestiaryProgressNetwork.sendGoldenEggState(owner, false);
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.golden_egg.eaten"), true);
    }
}
