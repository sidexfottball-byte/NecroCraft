package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.ArrayList;
import java.util.List;

final class DailyStewSkill implements MooshroomSkill {
    @Override
    public int slot() { return 0; }

    @Override
    public int cooldownSeconds() { return MooshroomSkills.CONFIG.stewCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityMooshroom cow, int rank) {
        ItemStack bowl = findBowl(owner);
        if (bowl.isEmpty()) {
            MooshroomSkills.status(owner, "need_bowl");
            return false;
        }
        NecroCraftConfig.MooshroomSkills config = MooshroomSkills.CONFIG;
        int duration = (int) Math.min(Integer.MAX_VALUE, ServantSkills.durationTicks(config.stewFirstSeconds,
                config.stewLastSeconds, rank));
        Potion[] effects = {MobEffects.SPEED, MobEffects.STRENGTH, MobEffects.REGENERATION,
                MobEffects.RESISTANCE, MobEffects.FIRE_RESISTANCE, MobEffects.JUMP_BOOST};
        List<Potion> choices = new ArrayList<>();
        for (Potion potion : effects) {
            PotionEffect current = owner.getActivePotionEffect(potion);
            if (current == null || (current.getAmplifier() == 0 && current.getDuration() < duration)) choices.add(potion);
        }
        if (choices.isEmpty()) {
            MooshroomSkills.status(owner, "stew_already");
            return false;
        }
        Potion effect = choices.get(cow.getRNG().nextInt(choices.size()));
        PotionEffect previous = owner.getActivePotionEffect(effect);
        int oldDuration = previous == null ? 0 : previous.getDuration();
        owner.addPotionEffect(new PotionEffect(effect, duration, 0));
        PotionEffect result = owner.getActivePotionEffect(effect);
        if (result == null || result.getDuration() <= oldDuration) return false;
        bowl.shrink(1);
        owner.inventory.markDirty();
        owner.playSound(SoundEvents.ENTITY_GENERIC_DRINK, 1, 1);
        MooshroomSkills.status(owner, "stew_used", new TextComponentTranslation(effect.getName()), (result.getDuration() + 19L) / 20);
        return true;
    }

    private static ItemStack findBowl(EntityPlayerMP owner) {
        if (owner.getHeldItemMainhand().getItem() == Items.BOWL) return owner.getHeldItemMainhand();
        if (owner.getHeldItemOffhand().getItem() == Items.BOWL) return owner.getHeldItemOffhand();
        for (ItemStack stack : owner.inventory.mainInventory) {
            if (stack.getItem() == Items.BOWL) return stack;
        }
        return ItemStack.EMPTY;
    }
}
