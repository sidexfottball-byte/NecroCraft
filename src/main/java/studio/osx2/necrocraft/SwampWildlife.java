package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityAmbientCreature;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class SwampWildlife {
    private SwampWildlife() {}

    @SubscribeEvent public static void removeWildAnimals(LivingEvent.LivingUpdateEvent event) {
        if(!(event.getEntityLiving() instanceof EntityLiving)) return;
        EntityLiving animal=(EntityLiving)event.getEntityLiving();
        if(animal.world.isRemote || animal.world.provider.getDimension()!=0 || animal.ticksExisted%100!=1
                || !(animal instanceof EntityAnimal || animal instanceof EntityAmbientCreature || animal instanceof EntityWaterMob)
                || animal.hasCustomName() || animal.getLeashed() || animal.isNoDespawnRequired()
                || animal instanceof EntityTameable && ((EntityTameable)animal).isTamed()
                || !animal.getPassengers().isEmpty() || animal.isRiding()) return;
        net.minecraft.util.ResourceLocation id=net.minecraft.entity.EntityList.getKey(animal);
        if(id!=null && "minecraft".equals(id.getResourceDomain())
                && animal.world.getBiome(animal.getPosition())==InfectedSwamp.biome()) animal.setDead();
    }
}
