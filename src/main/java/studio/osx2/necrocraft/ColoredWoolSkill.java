package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;

final class ColoredWoolSkill implements SheepSkill.Command {
    private static final String COLOR_TAG = "necrocraft.fleece_color";

    @Override
    public int slot() { return 0; }

    @Override
    public int cooldownSeconds() { return SheepSkills.CONFIG.coloredCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySheep sheep, BestiaryProgress progress, int rank) {
        NecroCraftConfig.SheepSkills config = SheepSkills.CONFIG;
        if (sheep.getSheared()) {
            SheepSkills.status(owner, "sheared");
            return false;
        }
        int duration = (int) Math.min(Integer.MAX_VALUE,
                ServantSkills.durationTicks(config.coloredFirstSeconds, config.coloredLastSeconds, rank));
        restoreColor(sheep);
        boolean blue = progress.useNextSheepColor();
        EnumDyeColor tint = blue ? EnumDyeColor.LIGHT_BLUE : EnumDyeColor.RED;
        NBTTagCompound change = new NBTTagCompound();
        change.setInteger("Before", sheep.getFleeceColor().getMetadata());
        change.setInteger("Tint", tint.getMetadata());
        change.setLong("Until", sheep.world.getTotalWorldTime() + duration);
        sheep.getEntityData().setTag(COLOR_TAG, change);
        sheep.setFleeceColor(tint);
        owner.addPotionEffect(new PotionEffect(blue ? MobEffects.SPEED : MobEffects.STRENGTH, duration, 0));
        sheep.playSound(SoundEvents.ENTITY_SHEEP_AMBIENT, 1, 1.15F);
        SheepSkills.status(owner, blue ? "blue" : "red");
        return true;
    }

    static void tick(EntitySheep sheep) {
        NBTTagCompound data = sheep.getEntityData();
        if (data.hasKey(COLOR_TAG, 10) && sheep.world.getTotalWorldTime() >= data.getCompoundTag(COLOR_TAG).getLong("Until")) {
            restoreColor(sheep);
        }
    }

    private static void restoreColor(EntitySheep sheep) {
        NBTTagCompound data = sheep.getEntityData();
        if (!data.hasKey(COLOR_TAG, 10)) return;
        NBTTagCompound change = data.getCompoundTag(COLOR_TAG);
        if (sheep.getFleeceColor().getMetadata() == change.getInteger("Tint")) {
            sheep.setFleeceColor(EnumDyeColor.byMetadata(change.getInteger("Before")));
        }
        data.removeTag(COLOR_TAG);
    }
}
