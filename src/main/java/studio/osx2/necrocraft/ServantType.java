package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityEndermite;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityIllusionIllager;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.monster.EntityShulker;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityDonkey;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.passive.EntityMule;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySkeletonHorse;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public enum ServantType {
    COW("cow", Category.ANIMAL, true, EntityCow::new),
    MOOSHROOM("mooshroom", Category.ANIMAL, true, EntityMooshroom::new),
    CHICKEN("chicken", Category.ANIMAL, true, EntityChicken::new),
    SHEEP("sheep", Category.ANIMAL, true, EntitySheep::new),
    PIG("pig", Category.ANIMAL, true, EntityPig::new),
    RABBIT("rabbit", Category.ANIMAL, EntityRabbit::new),
    PARROT("parrot", Category.ANIMAL, true, EntityParrot::new),
    BAT("bat", Category.ANIMAL, EntityBat::new),
    SQUID("squid", Category.ANIMAL, EntitySquid::new),
    HORSE("horse", Category.COMPANION, EntityHorse::new),
    DONKEY("donkey", Category.COMPANION, EntityDonkey::new),
    MULE("mule", Category.COMPANION, EntityMule::new),
    SKELETON_HORSE("skeleton_horse", Category.COMPANION, EntitySkeletonHorse::new),
    ZOMBIE_HORSE("zombie_horse", Category.COMPANION, EntityZombieHorse::new),
    LLAMA("llama", Category.COMPANION, EntityLlama::new),
    OCELOT("ocelot", Category.COMPANION, EntityOcelot::new),
    WOLF("wolf", Category.COMPANION, EntityWolf::new),
    POLAR_BEAR("polar_bear", Category.COMPANION, EntityPolarBear::new),
    VILLAGER("villager", Category.COMPANION, EntityVillager::new),
    SNOW_GOLEM("snowman", Category.COMPANION, EntitySnowman::new),
    IRON_GOLEM("villager_golem", Category.COMPANION, 60, 3, 12, false, EntityIronGolem::new),

    ZOMBIE("zombie", Category.UNDEAD, true, EntityZombie::new),
    SKELETON("skeleton", Category.UNDEAD, true, EntitySkeleton::new),
    HUSK("husk", Category.UNDEAD, EntityHusk::new),
    STRAY("stray", Category.UNDEAD, EntityStray::new),
    ZOMBIE_VILLAGER("zombie_villager", Category.UNDEAD, EntityZombieVillager::new),
    ZOMBIE_PIGMAN("zombie_pigman", Category.UNDEAD, EntityPigZombie::new),
    WITHER_SKELETON("wither_skeleton", Category.UNDEAD, EntityWitherSkeleton::new),

    SPIDER("spider", Category.MONSTER, true, EntitySpider::new),
    CAVE_SPIDER("cave_spider", Category.MONSTER, true, EntityCaveSpider::new),
    CREEPER("creeper", Category.MONSTER, true, EntityCreeper::new),
    SLIME("slime", Category.MONSTER, EntitySlime::new),
    SILVERFISH("silverfish", Category.MONSTER, EntitySilverfish::new),
    ENDERMITE("endermite", Category.MONSTER, EntityEndermite::new),
    ENDERMAN("enderman", 60, 3, 12, EntityEnderman::new),
    WITCH("witch", 60, 3, 12, EntityWitch::new),
    GUARDIAN("guardian", 60, 3, 12, EntityGuardian::new),
    SHULKER("shulker", 60, 3, 12, EntityShulker::new),
    MAGMA_CUBE("magma_cube", Category.MONSTER, EntityMagmaCube::new),
    BLAZE("blaze", Category.MONSTER, EntityBlaze::new),
    GHAST("ghast", 60, 3, 12, EntityGhast::new),
    VEX("vex", Category.MONSTER, EntityVex::new),
    VINDICATOR("vindication_illager", Category.MONSTER, EntityVindicator::new),
    EVOKER("evocation_illager", 60, 3, 12, EntityEvoker::new),
    ILLUSIONER("illusion_illager", 60, 3, 12, EntityIllusionIllager::new),

    SPIDER_QUEEN(QueenVariant.CRIMSON),
    PLAGUE_QUEEN(QueenVariant.PLAGUE),
    VOID_QUEEN(QueenVariant.VOID),
    ABYSS_QUEEN(QueenVariant.ABYSS),
    PARASITE_SPIDER(SpiderFieldGuide.PARASITE.id,Category.MONSTER,35,1,1,false,EntityParasiteSpider::new,null),
    INCUBATOR(SpiderFieldGuide.INCUBATOR.id,Category.MONSTER,70,1,1,false,EntityIncubator::new,null),
    ACID_SPIDER(SpiderFieldGuide.ACID.id,Category.MONSTER,45,1,1,false,EntityAcidSpider::new,null),
    CRYSTAL_SPIDER(SpiderFieldGuide.CRYSTAL.id,Category.MONSTER,55,1,1,false,EntityCrystalSpider::new,null),
    SCORPION_SPIDER(SpiderFieldGuide.SCORPION.id,Category.MONSTER,65,1,1,false,EntityScorpionSpider::new,null),
    SHIELDBEARER_SPIDER(SpiderFieldGuide.SHIELDBEARER.id,Category.MONSTER,55,1,1,false,EntityShieldbearerSpider::new,null),
    HOOK_SPIDER(SpiderFieldGuide.HOOK.id,Category.MONSTER,50,1,1,false,EntityHookSpider::new,null),
    DRILL_SPIDER(SpiderFieldGuide.DRILL.id,Category.MONSTER,60,1,1,false,EntityDrillSpider::new,null),
    HAMMER_SPIDER(SpiderFieldGuide.HAMMER.id,Category.MONSTER,70,1,1,false,EntityHammerSpider::new,null),
    BOULDER_SPIDER(SpiderFieldGuide.BOULDER.id,Category.MONSTER,75,1,1,false,EntityBoulderSpider::new,null),
    // Retired save/network slot. Keep its ID and ordinal for existing player data.
    THIEF(new ResourceLocation(NecroCraft.ID, "thief"),Category.MONSTER,40,1,1,false,null,null),
    // Named shadows stay at the end: saved summon slots count from the start of this list.
    FANG("shadow_fang","hammer_spider",80,EntityHammerSpider::new),
    IGRIS("shadow_igris","minecraft:wither_skeleton",120,EntityIgris::new),
    BELLION("shadow_bellion","minecraft:wither_skeleton",160,EntityBellion::new),
    // Added after the named shadows for the same reason: earlier numbers must not move. Past the 64th the available
    // souls go into a second long.
    GOBLIN(EntityGoblinGatherer.ID,Category.MONSTER,40,1,1,false,EntityGoblinGatherer::new,null),
    GOBLIN_TRAPPER(new ResourceLocation(NecroCraft.ID,"goblin_trapper"),Category.MONSTER,40,1,1,false,EntityGoblinTrapper::new,null),
    GOBLIN_WARRIOR(new ResourceLocation(NecroCraft.ID,"goblin_warrior"),Category.MONSTER,50,1,1,false,EntityGoblinWarrior::new,null),
    GOBLIN_DEFENDER(new ResourceLocation(NecroCraft.ID,"goblin_defender"),Category.MONSTER,55,1,1,false,EntityGoblinDefender::new,null),
    GOBLIN_SHAMAN(new ResourceLocation(NecroCraft.ID,"goblin_shaman"),Category.MONSTER,60,1,1,false,EntityGoblinShaman::new,null),
    /** Taken as a shadow after a kill; it does not fight, it keeps its stall: a plain click opens the same shop. */
    GOBLIN_TRADER(new ResourceLocation(NecroCraft.ID,"goblin_trader"),Category.MONSTER,40,1,1,false,EntityGoblinTrader::new,null),
    GOBLIN_KING(new ResourceLocation(NecroCraft.ID,"goblin_king"),Category.BOSS,120,1,1,false,EntityGoblinKing::new,null),
    NECROMANCER(new ResourceLocation(NecroCraft.ID,"necromancer"),Category.BOSS,140,1,1,false,EntityNecromancer::new,null),
    /** The shadows of hunters who turned traitor. */
    MERC_GUARD(new ResourceLocation(NecroCraft.ID,"merc_guard"),Category.MONSTER,70,1,1,false,EntityMercenary.Guard::new,null),
    MERC_MAGE(new ResourceLocation(NecroCraft.ID,"merc_mage"),Category.MONSTER,70,1,1,false,EntityMercenary.Mage::new,null),
    MERC_HEALER(new ResourceLocation(NecroCraft.ID,"merc_healer"),Category.MONSTER,70,1,1,false,EntityMercenary.Healer::new,null),
    MERC_ASSASSIN(new ResourceLocation(NecroCraft.ID,"merc_assassin"),Category.MONSTER,70,1,1,false,EntityMercenary.Assassin::new,null),
    MERC_ARCHER(new ResourceLocation(NecroCraft.ID,"merc_archer"),Category.MONSTER,70,1,1,false,EntityMercenary.Archer::new,null),
    MERC_BERSERK(new ResourceLocation(NecroCraft.ID,"merc_berserk"),Category.MONSTER,70,1,1,false,EntityMercenary.Berserk::new,null),
    MERC_ALCHEMIST(new ResourceLocation(NecroCraft.ID,"merc_alchemist"),Category.MONSTER,70,1,1,false,EntityMercenary.Alchemist::new,null),
    // Keep this order: existing shortcut and saved type ordinals must not move.
    CATALOG_ROYAL_VANGUARD("necrocraft:royal_vanguard",30,1,1,EntityRoyalVanguard::new),
    CATALOG_ROYAL_HALBERD("necrocraft:royal_halberd",45,1,1,EntityRoyalHalberd::new),
    CATALOG_ROYAL_HERALD("necrocraft:royal_herald",50,1,1,EntityRoyalHerald::new),
    CATALOG_TRAIL_FANG("necrocraft:trail_fang",30,1,1,EntityTrailFang::new),
    CATALOG_BELL_MANE("necrocraft:bell_mane",40,1,1,EntityBellMane::new),
    CATALOG_STONE_IDOL("necrocraft:stone_idol",30,1,1,EntityStoneIdol::new),
    CATALOG_SEAL_LAMP("necrocraft:seal_lamp",30,1,1,EntitySealLamp::new),
    CATALOG_SEAL_PRESS("necrocraft:seal_press",36,1,1,EntitySealPress::new),
    CATALOG_SEAL_TRIPTYCH("necrocraft:seal_triptych",44,1,1,EntitySealTriptych::new),
    STONE_WATCHER(new ResourceLocation(NecroCraft.ID,"stone_watcher"),Category.BOSS,105,1,1,false,EntityStoneWatcher::new,null),
    FROST_ELF(new ResourceLocation(NecroCraft.ID,"frost_elf"),Category.BOSS,110,1,1,false,EntityFrostElf::new,null),
    RAIL_ASP(new ResourceLocation(NecroCraft.ID,"rail_asp"),Category.BOSS,55,1,1,false,EntityRailAsp::new,null),
    // The elves of the A gates: raised like any other mob once one has been killed.
    ELF_ARCHER(new ResourceLocation(NecroCraft.ID,"elf_archer"),Category.MONSTER,60,1,1,false,EntityElf.Archer::new,null),
    DARK_ELF(new ResourceLocation(NecroCraft.ID,"dark_elf"),Category.BOSS,130,1,1,false,EntityElf.Dark::new,null),
    ELF_KING(new ResourceLocation(NecroCraft.ID,"elf_king"),Category.BOSS,160,1,1,false,EntityElf.King::new,null),
    // Appended at the end so saved ordinals stay the same.
    CRYPT_LANTERNKEEPER(EntityCryptLanternkeeper.ID,Category.MONSTER,45,1,1,false,EntityCryptLanternkeeper::new,null),
    GRAVE_DIGGER(EntityGraveDigger.ID,Category.MONSTER,50,1,1,false,EntityGraveDigger::new,null);

    static boolean catalogMob(ResourceLocation id) {
        ServantType type = id == null ? null : byId(id);
        return type == CATALOG_ROYAL_VANGUARD || type == CATALOG_ROYAL_HALBERD
            || type == CATALOG_ROYAL_HERALD || type == CATALOG_TRAIL_FANG || type == CATALOG_BELL_MANE || type == CATALOG_STONE_IDOL
            || type == CATALOG_SEAL_LAMP || type == CATALOG_SEAL_PRESS || type == CATALOG_SEAL_TRIPTYCH
            || type == STONE_WATCHER || type == FROST_ELF || type == RAIL_ASP || type == ELF_ARCHER || type == DARK_ELF || type == ELF_KING
            || type == CRYPT_LANTERNKEEPER || type == GRAVE_DIGGER;
    }

    static boolean usesOwnCombat(ResourceLocation id) {
        return catalogMob(id) || SpiderFieldGuide.of(id) != null;
    }

    /** A hunter that can be raised as a shadow, by its entity id. */
    static boolean isMercenary(ResourceLocation mob) {
        return mob != null && NecroCraft.ID.equals(mob.getResourceDomain()) && mob.getResourcePath().startsWith("merc_")
                && byId(mob) != null;
    }

    public boolean isBossCompanion() {
        return this == GOBLIN_KING || this == NECROMANCER;
    }

    /** A goblin that can be won as a servant, by its entity id. */
    static boolean isGoblin(ResourceLocation mob) {
        return mob != null && NecroCraft.ID.equals(mob.getResourceDomain()) && mob.getResourcePath().startsWith("goblin_")
                && byId(mob) != null;
    }

    public enum Category {
        ANIMAL(10, 1, 1, false), COMPANION(10, 1, 1, false), UNDEAD(20, 1, 1, true),
        MONSTER(35, 2, 5, true), BOSS(200, 6, 1, true);

        private final int mana;
        private final int slots;
        private final int level;
        private final boolean hostile;

        Category(int mana, int slots, int level, boolean hostile) {
            this.mana = mana;
            this.slots = slots;
            this.level = level;
            this.hostile = hostile;
        }
    }

    private static final Map<ResourceLocation, ServantType> BY_ID = new HashMap<>();
    private static final Map<QueenVariant, ServantType> QUEENS = new EnumMap<>(QueenVariant.class);

    static {
        for (ServantType type : values()) {
            BY_ID.put(type.id, type);
            if (type.queenVariant != null) QUEENS.put(type.queenVariant, type);
        }
    }

    public final ResourceLocation id;
    public final Category category;
    public final int manaCost;
    public final int armySlots;
    public final int requiredPlayerLevel;
    @Nullable public final QueenVariant queenVariant;
    final boolean hostile;
    final boolean legacyAi;
    private final Function<World, EntityLiving> factory;
    /** The creature whose body a named shadow wears; null for everyone else. */
    @Nullable private ResourceLocation body;

    ServantType(String name, String body, int manaCost, Function<World, EntityLiving> factory) {
        this(new ResourceLocation(NecroCraft.ID, name), Category.BOSS, manaCost, 1, 1, false, factory, null);
        this.body = body.indexOf(':') < 0 ? new ResourceLocation(NecroCraft.ID, body) : new ResourceLocation(body);
    }

    public boolean isNamed() { return body != null; }

    /** The entity id that decides how it moves and fights. */
    ResourceLocation body() { return body != null ? body : id; }

    ServantType(QueenVariant variant) {
        this(variant.soulId, Category.BOSS, NecroCraftConfig.SPIDER_QUEEN.servantMana,
                NecroCraftConfig.SPIDER_QUEEN.servantSlots, NecroCraftConfig.SPIDER_QUEEN.servantLevel,
                true, EntitySpiderQueen::new, variant);
    }

    ServantType(String id, Category category, Function<World, EntityLiving> factory) {
        this(id, category, false, factory);
    }

    ServantType(String id, Category category, boolean legacyAi, Function<World, EntityLiving> factory) {
        this(id, category, category.mana, category.slots, category.level, legacyAi, factory);
    }

    ServantType(String id, int manaCost, int armySlots, int requiredPlayerLevel, Function<World, EntityLiving> factory) {
        this(id, Category.MONSTER, manaCost, armySlots, requiredPlayerLevel, false, factory);
    }

    ServantType(String id, Category category, int manaCost, int armySlots, int requiredPlayerLevel,
                boolean legacyAi, Function<World, EntityLiving> factory) {
        this(new ResourceLocation(id), category, manaCost, armySlots, requiredPlayerLevel, legacyAi, factory, null);
    }

    ServantType(ResourceLocation id, Category category, int manaCost, int armySlots, int requiredPlayerLevel,
                boolean legacyAi, Function<World, EntityLiving> factory, @Nullable QueenVariant queenVariant) {
        this.id = id;
        this.queenVariant = queenVariant;
        this.category = category;
        this.manaCost = manaCost;
        this.armySlots = 1;
        this.requiredPlayerLevel = requiredPlayerLevel;
        this.hostile = category.hostile;
        this.legacyAi = legacyAi;
        this.factory = factory;
    }

    public EntityLiving create(World world) {
        if (factory == null) throw new IllegalStateException("Retired servant " + id);
        EntityLiving entity = factory.apply(world);
        if (queenVariant != null) ((EntitySpiderQueen) entity).setVariant(queenVariant);
        if (isNamed()) NamedShadows.dress(this, entity);
        return entity;
    }

    public boolean isQueen() {
        return queenVariant != null;
    }

    static ServantType forQueen(QueenVariant variant) {
        return QUEENS.get(variant);
    }

    public boolean hasSkills() {
        return legacyAi;
    }

    /**
     * Peaceful creatures give no shadow; of them only the parrot and the bat serve. The constants stay in the list, so
     * old saves and the numbers of the summon places still mean the same.
     */
    public boolean isRemoved() {
        switch (this) {
            case COW: case MOOSHROOM: case CHICKEN: case SHEEP: case PIG: case RABBIT: case SQUID:
            case HORSE: case DONKEY: case MULE: case SKELETON_HORSE: case ZOMBIE_HORSE: case LLAMA: case OCELOT:
            case VILLAGER: case THIEF:
                return true;
            default:
                return false;
        }
    }

    boolean isEnabled() {
        return !isRemoved() && (this != ILLUSIONER || NecroCraftConfig.MOBS.enableIllusioner);
    }

    @Nullable
    public static ServantType byId(@Nullable ResourceLocation id) {
        return BY_ID.get(id);
    }

    private static final ServantType[] SHORTCUT_TYPES=values();
    @Nullable public static ServantType forShortcut(int code) {
        return code>0 && code<=SHORTCUT_TYPES.length ? SHORTCUT_TYPES[code-1] : null;
    }

    @Nullable
    public static ServantType of(Entity entity) {
        ServantType named = NamedShadows.of(entity);
        if (named != null) return named;
        return entity instanceof EntitySpiderQueen ? forQueen(((EntitySpiderQueen) entity).variant())
                : byId(EntityList.getKey(entity));
    }
}
