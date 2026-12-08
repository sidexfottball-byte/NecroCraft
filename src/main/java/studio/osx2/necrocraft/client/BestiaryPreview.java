package studio.osx2.necrocraft.client;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityElderGuardian;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.BestiaryKills;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SpiderFieldGuide;
import studio.osx2.necrocraft.ServantType.Category;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

@SideOnly(Side.CLIENT)
final class BestiaryPreview {
    // The unplayable bosses are not in the servant catalog.
    static final List<BestiaryPreview> BOSSES = bosses();

    private static List<BestiaryPreview> bosses() {
        List<BestiaryPreview> entries = new ArrayList<>();
        entries.add(new BestiaryPreview("wither", EntityWither::new));
        entries.add(new BestiaryPreview("elder_guardian", EntityElderGuardian::new));
        entries.add(new BestiaryPreview("ender_dragon", EntityDragon::new));
        for (ServantType type : ServantType.values()) {
            if (type.isQueen() || type.isNamed()) entries.add(new BestiaryPreview(type, type::create));
        }
        return entries;
    }

    final ResourceLocation id;
    final int requiredKills;
    @Nullable
    final ServantType type;
    @Nullable final SpiderFieldGuide guide;
    @Nullable
    private final Function<World, EntityLivingBase> bossModel;

    static List<BestiaryPreview> entries(Category category) {
        if (category == Category.BOSS) return BOSSES;
        List<BestiaryPreview> entries = new ArrayList<>();
        for (ServantType type : ServantType.values()) {
            // The server controls unlocks, including the optional Illusioner.
            if (type.category == category && !type.isNamed() && !type.isRemoved()) entries.add(new BestiaryPreview(type, null));
        }
        if(category==Category.MONSTER) for(SpiderFieldGuide guide:SpiderFieldGuide.values()) {
            if(ServantType.byId(guide.id)==null) entries.add(new BestiaryPreview(guide.id,null,null));
        }
        return entries;
    }

    private BestiaryPreview(ServantType type, @Nullable Function<World, EntityLivingBase> bossModel) {
        this(type.id, type, bossModel);
    }

    private BestiaryPreview(String id, Function<World, EntityLivingBase> bossModel) {
        this(new ResourceLocation(id), null, bossModel);
    }

    private BestiaryPreview(ResourceLocation id, @Nullable ServantType type,
                            @Nullable Function<World, EntityLivingBase> bossModel) {
        this.id = id;
        this.type = type;
        this.bossModel = bossModel;
        this.guide = SpiderFieldGuide.of(id);
        this.requiredKills = BestiaryKills.requiredKills(id);
    }

    @Nullable
    EntityLivingBase createModel(World world) {
        // Never spawn preview entities in the world.
        if (bossModel != null) return bossModel.apply(world);
        Entity model = EntityList.createEntityByIDFromName(id, world);
        if (model instanceof EntityBat) ((EntityBat) model).setIsBatHanging(false);
        return model instanceof EntityLivingBase ? (EntityLivingBase) model : null;
    }

    String nameKey() {
        if(guide!=null) return "entity."+id.getResourceDomain()+"."+id.getResourcePath()+".name";
        return type != null && type.isQueen() ? type.queenVariant.nameKey()
                : "necrocraft.bestiary.mob." + id.getResourcePath();
    }

    boolean showsSkills() {
        // Preserve the reference-only skill display for the three non-summonable bosses.
        return type == null || type.hasSkills();
    }
}
