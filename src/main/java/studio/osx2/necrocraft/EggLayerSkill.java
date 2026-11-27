package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

final class EggLayerSkill implements ServantSkill {
    private static final String ELAPSED = "necrocraft.egg_layer_seconds";

    @Override
    public ServantType servantType() {
        return ServantType.CHICKEN;
    }

    @Override
    public int slot() {
        return 0;
    }

    @Override
    public void onSecond(EntityCreature servant, EntityPlayerMP owner, int rank) {
        NecroCraftConfig.Production production = NecroCraftConfig.PRODUCTION;
        if (servant.getDistanceSq(owner) > square(production.ownerDistance)) {
            return;
        }

        NBTTagCompound data = servant.getEntityData();
        int seconds = data.getInteger(ELAPSED);
        int interval = intervalSeconds(rank);
        if (seconds < interval) {
            data.setInteger(ELAPSED, ++seconds);
        }
        if (seconds < interval || atItemLimit(servant, production)) {
            return;
        }

        World world = servant.world;
        EntityItem egg = new EntityItem(world, servant.posX, servant.posY, servant.posZ, new ItemStack(Items.EGG));
        egg.setDefaultPickupDelay();
        if (world.spawnEntity(egg)) {
            data.setInteger(ELAPSED, 0);
            servant.playSound(SoundEvents.ENTITY_CHICKEN_EGG, 1.0F, 1.0F);
        }
    }

    static int intervalSeconds(int rank) {
        NecroCraftConfig.EggLayer config = NecroCraftConfig.EGG_LAYER;
        double step = ((double) config.rankSixIntervalSeconds - config.rankOneIntervalSeconds) / (SoulProgress.MAX_RANK - 1);
        return (int) Math.round(config.rankOneIntervalSeconds + step * (rank - 1));
    }

    private static boolean atItemLimit(EntityCreature servant, NecroCraftConfig.Production config) {
        int remaining = config.itemLimit;
        double radiusSquared = square(config.itemRadius);
        for (EntityItem item : servant.world.getEntitiesWithinAABB(EntityItem.class,
                servant.getEntityBoundingBox().grow(config.itemRadius), entity -> entity.isEntityAlive()
                        && entity.getItem().getItem() == Items.EGG && entity.getDistanceSq(servant) <= radiusSquared)) {
            remaining -= item.getItem().getCount();
            if (remaining <= 0) {
                return true;
            }
        }
        return false;
    }

    private static double square(int distance) {
        return (double) distance * distance;
    }
}
