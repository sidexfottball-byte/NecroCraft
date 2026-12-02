package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;

final class SpiderMovement {
    // EntitySpider in Minecraft 1.12.2 uses a base value of 0.30F.
    static final double BASE_SPEED=.30F;
    static final double WALK=1.0;

    private SpiderMovement() {}

    static void migrateBaseSpeed(EntityLiving spider,double previous) {
        IAttributeInstance speed=spider.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if(speed.getBaseValue()==previous) speed.setBaseValue(BASE_SPEED);
    }
}
