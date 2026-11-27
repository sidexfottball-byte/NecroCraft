package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;

import java.util.ArrayList;

final class MilkFountainSkill implements CowSkill {
    @Override
    public int slot() { return 2; }

    @Override
    public int cooldownSeconds() { return CowSkills.CONFIG.milkCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCow cow, int rank) {
        NecroCraftConfig.CowSkills config = CowSkills.CONFIG;
        double radius = atRank(config.milkRankOneRadius, config.milkRankSixRadius, rank);
        boolean rinsed = false;
        for (EntityLivingBase ally : cow.world.getEntitiesWithinAABB(EntityLivingBase.class,
                cow.getEntityBoundingBox().grow(radius), target -> target.isEntityAlive() && CowSkills.ally(owner, target)
                        && target.getDistanceSq(cow) <= radius * radius)) {
            boolean cleansed = false;
            for (PotionEffect effect : new ArrayList<>(ally.getActivePotionEffects())) {
                if (effect.getPotion().isBadEffect()) {
                    ally.removePotionEffect(effect.getPotion());
                    cleansed |= !ally.isPotionActive(effect.getPotion());
                }
            }
            if (cleansed) {
                rinsed = true;
                owner.getServerWorld().spawnParticle(EnumParticleTypes.ITEM_CRACK,
                        ally.posX, ally.posY + ally.height * .55, ally.posZ,
                        28, .35, .45, .35, .12, Item.getIdFromItem(Items.MILK_BUCKET), 0);
            }
        }
        if (rinsed) {
            cow.playSound(SoundEvents.ENTITY_GENERIC_DRINK, 1, 1);
        } else {
            CowSkills.status(owner, "no_effects");
        }
        return rinsed;
    }
}
