package studio.osx2.necrocraft.client;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityElderGuardian;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.BestiaryKills;
import studio.osx2.necrocraft.EntitySpiderQueen;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

@SideOnly(Side.CLIENT)
final class BestiaryPreview {
    // Preview entities are created only for rendering and are never added to the world.
    static final List<BestiaryPreview> ANIMALS = Arrays.asList(
            new BestiaryPreview("cow", EntityCow::new),
            new BestiaryPreview("mooshroom", EntityMooshroom::new),
            new BestiaryPreview("chicken", EntityChicken::new),
            new BestiaryPreview("sheep", EntitySheep::new),
            new BestiaryPreview("pig", EntityPig::new),
            new BestiaryPreview("wolf", EntityWolf::new),
            new BestiaryPreview("rabbit", EntityRabbit::new),
            new BestiaryPreview("parrot", EntityParrot::new));
    static final List<BestiaryPreview> UNDEAD = Arrays.asList(
            new BestiaryPreview("zombie", EntityZombie::new),
            new BestiaryPreview("skeleton", EntitySkeleton::new),
            new BestiaryPreview("husk", EntityHusk::new),
            new BestiaryPreview("stray", EntityStray::new));
    static final List<BestiaryPreview> BOSSES = Arrays.asList(
            new BestiaryPreview("wither", EntityWither::new),
            new BestiaryPreview("elder_guardian", EntityElderGuardian::new),
            new BestiaryPreview("ender_dragon", EntityDragon::new),
            new BestiaryPreview("necrocraft:spider_queen", EntitySpiderQueen::new));
    static final List<BestiaryPreview> MONSTERS = Arrays.asList(
            new BestiaryPreview("spider", EntitySpider::new),
            new BestiaryPreview("cave_spider", EntityCaveSpider::new),
            new BestiaryPreview("creeper", EntityCreeper::new));

    final ResourceLocation id;
    final int requiredKills;
    final Function<World, EntityLivingBase> createModel;

    private BestiaryPreview(String id, Function<World, EntityLivingBase> createModel) {
        this.id = new ResourceLocation(id);
        this.createModel = createModel;
        this.requiredKills = BestiaryKills.requiredKills(this.id);
    }
}
