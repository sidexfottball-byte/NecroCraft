package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.function.Function;

public enum ServantType {
    ZOMBIE("zombie", 20, true, EntityZombie::new),
    CHICKEN("chicken", 10, false, EntityChicken::new),
    SKELETON("skeleton", 20, true, EntitySkeleton::new),
    SPIDER("spider", 35, true, 2, 5, EntitySpider::new),
    COW("cow", 10, false, EntityCow::new),
    SHEEP("sheep", 10, false, EntitySheep::new),
    PIG("pig", 10, false, EntityPig::new),
    MOOSHROOM("mooshroom", 10, false, EntityMooshroom::new),
    CREEPER("creeper", 35, true, 2, 5, EntityCreeper::new),
    SPIDER_QUEEN("necrocraft:spider_queen", NecroCraftConfig.SPIDER_QUEEN.servantMana, true,
            NecroCraftConfig.SPIDER_QUEEN.servantSlots, NecroCraftConfig.SPIDER_QUEEN.servantLevel, EntitySpiderQueen::new),
    CAVE_SPIDER("cave_spider", 35, true, 2, 5, EntityCaveSpider::new),
    PARROT("parrot", 10, false, EntityParrot::new);

    private static final ServantType[] TYPES = values();

    public final ResourceLocation id;
    public final int manaCost;
    public final int armySlots;
    public final int requiredPlayerLevel;
    final boolean hostile;
    private final Function<World, EntityCreature> factory;

    ServantType(String id, int manaCost, boolean hostile, Function<World, EntityCreature> factory) {
        this(id, manaCost, hostile, 1, 1, factory);
    }

    ServantType(String id, int manaCost, boolean hostile, int armySlots, int requiredPlayerLevel,
                Function<World, EntityCreature> factory) {
        this.id = new ResourceLocation(id);
        this.manaCost = manaCost;
        this.armySlots = armySlots;
        this.requiredPlayerLevel = requiredPlayerLevel;
        this.hostile = hostile;
        this.factory = factory;
    }

    EntityCreature create(World world) {
        return factory.apply(world);
    }

    @Nullable
    public static ServantType byId(@Nullable ResourceLocation id) {
        for (ServantType type : TYPES) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        return null;
    }

    @Nullable
    static ServantType of(Entity entity) {
        return byId(EntityList.getKey(entity));
    }
}
