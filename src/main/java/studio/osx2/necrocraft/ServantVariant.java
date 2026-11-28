package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import javax.annotation.Nullable;
import java.lang.reflect.Method;

/** Soul data is a whitelist; equipment, trades and other entity state never carry over. */
final class ServantVariant {
    private ServantVariant() {}

    @Nullable
    static NBTTagCompound capture(EntityLivingBase victim) {
        int size = victim instanceof EntitySlime ? ((EntitySlime) victim).getSlimeSize() : 0;
        boolean child = victim.isChild();
        VillagerProfession profession = victim instanceof EntityVillager ? ((EntityVillager) victim).getProfessionForge()
                : victim instanceof EntityZombieVillager ? ((EntityZombieVillager) victim).getForgeProfession() : null;
        ResourceLocation professionId = profession == null ? null : profession.getRegistryName();
        if (size == 0 && !child && professionId == null) return null;

        NBTTagCompound variant = new NBTTagCompound();
        if (size > 0) variant.setInteger("Size", size);
        if (child) variant.setBoolean("Child", true);
        if (professionId != null) variant.setString("Profession", professionId.toString());
        return variant;
    }

    static void apply(EntityLiving servant, @Nullable NBTTagCompound variant) {
        if (variant == null) return;
        if (servant instanceof EntitySlime) {
            setSlimeSize((EntitySlime) servant, MathHelper.clamp(variant.getInteger("Size"), 1, 4), true);
        }
        if (variant.getBoolean("Child")) {
            if (servant instanceof EntityAgeable) ((EntityAgeable) servant).setGrowingAge(-24000);
            if (servant instanceof EntityZombie) ((EntityZombie) servant).setChild(true);
        }
        if (variant.hasKey("Profession", 8)) {
            VillagerProfession profession = ForgeRegistries.VILLAGER_PROFESSIONS.getValue(new ResourceLocation(variant.getString("Profession")));
            if (profession != null) {
                if (servant instanceof EntityVillager) ((EntityVillager) servant).setProfession(profession);
                if (servant instanceof EntityZombieVillager) ((EntityZombieVillager) servant).setForgeProfession(profession);
            }
        }
    }

    static void preventSplit(Entity entity) {
        // Vanilla creates unaffiliated offspring in setDead() only for sizes greater than one.
        if (entity instanceof EntitySlime && ((EntitySlime) entity).getSlimeSize() > 1) {
            setSlimeSize((EntitySlime) entity, 1, false);
        }
    }

    private static void setSlimeSize(EntitySlime slime, int size, boolean heal) {
        try {
            SlimeAccess.SET_SIZE.invoke(slime, size, heal);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot set servant slime size", e);
        }
    }

    private static final class SlimeAccess {
        private static final Method SET_SIZE = ReflectionHelper.findMethod(EntitySlime.class,
                "setSlimeSize", "func_70799_a", int.class, boolean.class);
    }
}
