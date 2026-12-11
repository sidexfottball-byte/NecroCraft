package studio.osx2.necrocraft;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;

public enum GoblinKitchenDish {
    MUSHROOM("mushroom", 5 * 20, 6, 7.2F, false, new PotionEffect[] {new PotionEffect(MobEffects.REGENERATION, 100, 0)}, new ItemStack(Blocks.RED_MUSHROOM, 1), new ItemStack(Blocks.BROWN_MUSHROOM, 1)),
    BEET("beet", 7 * 20, 6, 9.6F, false, new PotionEffect[] {new PotionEffect(MobEffects.SPEED, 400, 0)}, new ItemStack(Items.BEETROOT, 6)),
    RABBIT("rabbit", 10 * 20, 10, 14F, false, new PotionEffect[] {new PotionEffect(MobEffects.RESISTANCE, 280, 0)}, new ItemStack(Items.COOKED_RABBIT, 1), new ItemStack(Items.BAKED_POTATO, 1), new ItemStack(Items.CARROT, 1), new ItemStack(Blocks.BROWN_MUSHROOM, 1)),
    POTATO("potato", 7 * 20, 7, 12.6F, false, new PotionEffect[] {new PotionEffect(MobEffects.HASTE, 500, 0)}, new ItemStack(Items.BAKED_POTATO, 2), new ItemStack(Items.WHEAT, 1)),
    PUMPKIN("pumpkin", 7 * 20, 5, 7F, false, new PotionEffect[] {new PotionEffect(MobEffects.NIGHT_VISION, 900, 0)}, new ItemStack(Blocks.PUMPKIN, 1), new ItemStack(Items.CARROT, 1)),
    CARROT("carrot", 6 * 20, 5, 8F, false, new PotionEffect[] {new PotionEffect(MobEffects.JUMP_BOOST, 500, 0)}, new ItemStack(Items.CARROT, 3), new ItemStack(Items.WHEAT, 1)),
    APPLE("apple", 7 * 20, 5, 10F, false, new PotionEffect[] {new PotionEffect(MobEffects.ABSORPTION, 500, 0)}, new ItemStack(Items.APPLE, 2), new ItemStack(Blocks.BROWN_MUSHROOM, 1)),
    GOLD("gold", 10 * 20, 8, 14.4F, false, new PotionEffect[] {new PotionEffect(MobEffects.SATURATION, 1, 1)}, new ItemStack(Items.GOLDEN_CARROT, 1), new ItemStack(Items.BAKED_POTATO, 1), new ItemStack(Items.GOLD_NUGGET, 1)),
    MINER("miner", 9 * 20, 8, 9.6F, false, new PotionEffect[] {new PotionEffect(MobEffects.HASTE, 240, 1)}, new ItemStack(Items.COOKED_CHICKEN, 1), new ItemStack(Items.BAKED_POTATO, 1), new ItemStack(Items.PUMPKIN_SEEDS, 1)),
    COD("cod", 8 * 20, 6, 8.4F, false, new PotionEffect[] {new PotionEffect(MobEffects.WATER_BREATHING, 800, 0)}, new ItemStack(Items.COOKED_FISH, 1, 0), new ItemStack(Items.CARROT, 1)),
    SALMON("salmon", 9 * 20, 7, 9.8F, false, new PotionEffect[] {new PotionEffect(MobEffects.WATER_BREATHING, 500, 0), new PotionEffect(MobEffects.SPEED, 400, 0)}, new ItemStack(Items.COOKED_FISH, 1, 1), new ItemStack(Items.BAKED_POTATO, 1)),
    INK("ink", 8 * 20, 4, 4.8F, false, new PotionEffect[] {new PotionEffect(MobEffects.INVISIBILITY, 360, 0)}, new ItemStack(Items.DYE, 1, 0), new ItemStack(Blocks.BROWN_MUSHROOM, 1), new ItemStack(Items.BEETROOT, 1)),
    EMBER("ember", 10 * 20, 6, 7.2F, false, new PotionEffect[] {new PotionEffect(MobEffects.FIRE_RESISTANCE, 700, 0)}, new ItemStack(Blocks.PUMPKIN, 1), new ItemStack(Items.BLAZE_POWDER, 1), new ItemStack(Items.CARROT, 1)),
    SPRING("spring", 8 * 20, 5, 6F, false, new PotionEffect[] {new PotionEffect(MobEffects.JUMP_BOOST, 240, 1), new PotionEffect(MobEffects.SPEED, 240, 0)}, new ItemStack(Items.SLIME_BALL, 1), new ItemStack(Items.CARROT, 2)),
    BONE("bone", 9 * 20, 8, 11.2F, false, new PotionEffect[] {new PotionEffect(MobEffects.STRENGTH, 280, 0)}, new ItemStack(Items.BONE, 1), new ItemStack(Items.COOKED_BEEF, 1), new ItemStack(Items.WHEAT, 1)),
    SHIELD("shield", 10 * 20, 8, 12F, false, new PotionEffect[] {new PotionEffect(MobEffects.RESISTANCE, 360, 0), new PotionEffect(MobEffects.ABSORPTION, 240, 0)}, new ItemStack(Items.COOKED_MUTTON, 1), new ItemStack(Items.BEETROOT, 2), new ItemStack(Items.BAKED_POTATO, 1)),
    SUGAR("sugar", 6 * 20, 4, 3.2F, false, new PotionEffect[] {new PotionEffect(MobEffects.SPEED, 240, 1)}, new ItemStack(Items.MELON, 3), new ItemStack(Items.SUGAR, 2)),
    HEALER("healer", 8 * 20, 4, 6.4F, true, new PotionEffect[] {new PotionEffect(MobEffects.REGENERATION, 100, 0)}, new ItemStack(Items.GOLDEN_CARROT, 1), new ItemStack(Blocks.RED_MUSHROOM, 1), new ItemStack(Items.DYE, 1, 3)),
    STEPPE("steppe", 10 * 20, 9, 13.5F, false, new PotionEffect[] {new PotionEffect(MobEffects.REGENERATION, 200, 0)}, new ItemStack(Items.COOKED_PORKCHOP, 1), new ItemStack(Items.CARROT, 1), new ItemStack(Blocks.PUMPKIN, 1)),
    CHIEF("chief", 14 * 20, 10, 16F, false, new PotionEffect[] {new PotionEffect(MobEffects.ABSORPTION, 500, 1), new PotionEffect(MobEffects.REGENERATION, 200, 0)}, new ItemStack(Items.COOKED_BEEF, 1), new ItemStack(Items.GOLDEN_CARROT, 1), new ItemStack(Blocks.RED_MUSHROOM, 1), new ItemStack(Items.GOLD_NUGGET, 2)),
    MOSSSTEP("mossstep", 8 * 20, 6, 8.4F, 90, new ItemStack(Items.BAKED_POTATO), new ItemStack(Blocks.VINE), new ItemStack(Items.WHEAT)),
    PEARLAIR("pearlair", 10 * 20, 7, 10.5F, 90, new ItemStack(Items.COOKED_FISH), new ItemStack(Items.PRISMARINE_SHARD), new ItemStack(Items.CARROT)),
    ASHCAP("ashcap", 8 * 20, 6, 8.4F, 90, new ItemStack(Blocks.BROWN_MUSHROOM), new ItemStack(Items.BAKED_POTATO), new ItemStack(Items.CLAY_BALL)),
    THISTLE("thistle", 8 * 20, 5, 7F, 75, new ItemStack(Blocks.CACTUS), new ItemStack(Items.BEETROOT), new ItemStack(Items.DYE)),
    BALLAST("ballast", 9 * 20, 7, 9.8F, 30, new ItemStack(Items.COOKED_MUTTON), new ItemStack(Items.BAKED_POTATO), new ItemStack(Blocks.GRAVEL)),
    SLAGFOAM("slagfoam", 10 * 20, 6, 9.6F, 90, new ItemStack(Items.BLAZE_POWDER), new ItemStack(Items.BEETROOT), new ItemStack(Items.MAGMA_CREAM)),
    ARROWROOT("arrowroot", 8 * 20, 6, 9F, 90, new ItemStack(Items.CARROT), new ItemStack(Items.COOKED_FISH), new ItemStack(Items.FEATHER)),
    LAPISBROTH("lapisbroth", 9 * 20, 7, 10.5F, 120, new ItemStack(Items.COOKED_BEEF), new ItemStack(Items.BEETROOT), new ItemStack(Items.DYE, 1, 4)),
    BATBROTH("batbroth", 8 * 20, 5, 7F, 40, new ItemStack(Blocks.BROWN_MUSHROOM), new ItemStack(Items.MELON), new ItemStack(Items.SPIDER_EYE)),
    TINMEND("tinmend", 10 * 20, 7, 11.2F, 45, new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.BAKED_POTATO), new ItemStack(Items.COOKED_CHICKEN)),
    HUNTERSMEAL("huntersmeal", 10 * 20, 8, 12.8F, 90, new ItemStack(Items.COOKED_RABBIT), new ItemStack(Items.CARROT), new ItemStack(Items.BONE)),
    TRAILMARKER("trailmarker", 8 * 20, 5, 7.5F, 120, new ItemStack(Items.COOKED_FISH), new ItemStack(Items.WHEAT), new ItemStack(Items.COMPASS)),
    MAGNETSTEW("magnetstew", 10 * 20, 7, 10.5F, 25, new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.COOKED_BEEF), new ItemStack(Items.REDSTONE)),
    CINDERWATCH("cinderwatch", 9 * 20, 6, 9F, 60, new ItemStack(Items.BLAZE_POWDER), new ItemStack(Items.BAKED_POTATO), new ItemStack(Items.PUMPKIN_SEEDS)),
    PACKBROTH("packbroth", 9 * 20, 7, 10.5F, 45, new ItemStack(Items.COOKED_MUTTON), new ItemStack(Items.BONE), new ItemStack(Items.CARROT)),
    QUAKE("quake", 11 * 20, 8, 12F, 75, new ItemStack(Items.COOKED_BEEF), new ItemStack(Blocks.GRAVEL), new ItemStack(Items.SLIME_BALL)),
    DUELBROTH("duelbroth", 10 * 20, 8, 12.8F, 75, new ItemStack(Items.COOKED_PORKCHOP), new ItemStack(Items.BEETROOT), new ItemStack(Items.BLAZE_POWDER)),
    MISTBREW("mistbrew", 9 * 20, 5, 8F, 45, new ItemStack(Items.DYE), new ItemStack(Blocks.RED_MUSHROOM), new ItemStack(Items.MELON)),
    SHELLBROTH("shellbroth", 10 * 20, 7, 11.2F, 90, new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COOKED_FISH), new ItemStack(Items.BEETROOT)),
    RIFTSTEW("riftstew", 12 * 20, 8, 12.8F, 75, new ItemStack(Items.CHORUS_FRUIT), new ItemStack(Items.COOKED_BEEF), new ItemStack(Items.SLIME_BALL));

    public static final String LANG = "goblin.prop.cauldron.dish.";
    private static final GoblinKitchenDish[] ALL = values();
    public final String key;
    public final int ticks, hunger, perkSeconds;
    public final float saturation;
    final boolean cleansePoison;
    final PotionEffect[] effects;
    final ItemStack[] ingredients;

    GoblinKitchenDish(String key, int ticks, int hunger, float saturation, boolean cleansePoison,
                     PotionEffect[] effects, ItemStack... ingredients) {
        this(key, ticks, hunger, saturation, cleansePoison, effects, 0, ingredients);
    }

    GoblinKitchenDish(String key, int ticks, int hunger, float saturation, int perkSeconds, ItemStack... ingredients) {
        this(key, ticks, hunger, saturation, false, new PotionEffect[0], perkSeconds, ingredients);
    }

    GoblinKitchenDish(String key, int ticks, int hunger, float saturation, boolean cleansePoison,
                     PotionEffect[] effects, int perkSeconds, ItemStack... ingredients) {
        this.perkSeconds = perkSeconds;
        this.key = key;
        this.ticks = ticks;
        this.hunger = hunger;
        this.saturation = saturation;
        this.cleansePoison = cleansePoison;
        this.effects = effects;
        this.ingredients = ingredients;
    }

    public static GoblinKitchenDish byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : MUSHROOM;
    }

    public String langKey() { return LANG + key; }
    public ItemStack[] ingredients() {
        ItemStack[] copies = new ItemStack[ingredients.length];
        for (int i = 0; i < copies.length; i++) copies[i] = ingredients[i].copy();
        return copies;
    }
}
