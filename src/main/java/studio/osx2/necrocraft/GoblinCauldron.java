package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** All ingredients, output, and timing are owned by the server per placed pot. */
final class GoblinCauldron {
    private static final String TAG = "GoblinCooking";
    private static final int SERVINGS = 2;

    private GoblinKitchenDish dish = GoblinKitchenDish.MUSHROOM;
    private final int[] added = new int[4];
    private int fuel, cooking, servings;
    private boolean water;

    void use(EntityGoblinProp pot, EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        if (cooking > 0) { say(player, "progress", name(), (cooking + 19) / 20); return; }
        if (servings > 0) {
            if (held.getItem() != Items.BOWL) { say(player, "served", name(), servings); return; }
            --servings;
            exchange(player, held, GoblinKitchenFood.serving(dish));
            pot.playSound(SoundEvents.ENTITY_GENERIC_DRINK, .55F, .82F);
            if (servings > 0) say(player, "served", name(), servings);
            else describe(player);
            return;
        }
        if (held.isEmpty()) {
            describe(player);
            return;
        }
        Item ingredient = held.getItem();
        if (ingredient == Items.COAL && held.getMetadata() >= 0 && held.getMetadata() <= 1) {
            if (fuel != 0) { say(player, "duplicate"); return; }
            fuel = held.getMetadata() + 1;
            exchange(player, held, ItemStack.EMPTY);
        } else if (ingredient == Items.WATER_BUCKET || isWaterBottle(held)) {
            if (water) { say(player, "duplicate"); return; }
            water = true;
            exchange(player, held, new ItemStack(ingredient == Items.WATER_BUCKET ? Items.BUCKET : Items.GLASS_BOTTLE));
            pot.playSound(SoundEvents.ITEM_BUCKET_EMPTY, .55F, 1.16F);
        } else {
            int slot = 0;
            while (slot < dish.ingredients.length && !dish.ingredients[slot].isItemEqual(held)) ++slot;
            if (slot == dish.ingredients.length) { describe(player); return; }
            if (added[slot] >= dish.ingredients[slot].getCount()) { say(player, "duplicate"); return; }
            ++added[slot];
            exchange(player, held, ItemStack.EMPTY);
            pot.playSound(SoundEvents.ENTITY_ITEM_PICKUP, .35F, .8F);
        }
        if (fuel != 0 && water && nextIngredient() == -1) {
            fuel = 0;
            java.util.Arrays.fill(added, 0);
            water = false;
            cooking = dish.ticks;
            pot.playSound(SoundEvents.ITEM_FLINTANDSTEEL_USE, .55F, .9F);
            say(player, "progress", name(), (cooking + 19) / 20);
        } else describe(player);
    }

    int recipeId() { return dish.ordinal(); }

    boolean canChoose() {
        if (fuel != 0 || water || cooking > 0 || servings > 0) return false;
        for (int n : added) if (n != 0) return false;
        return true;
    }

    boolean choose(int id, EntityPlayer player) {
        if (!canChoose() || id < 0 || id >= GoblinKitchenDish.values().length) return false;
        dish = GoblinKitchenDish.byId(id);
        say(player, "cookbook_selected", name());
        return true;
    }

    private int nextIngredient() {
        for (int i = 0; i < dish.ingredients.length; ++i)
            if (added[i] < dish.ingredients[i].getCount()) return i;
        return -1;
    }

    private TextComponentTranslation name() {
        return new TextComponentTranslation(dish.langKey());
    }

    private void describe(EntityPlayer player) {
        int i = nextIngredient();
        if (fuel == 0) say(player, "recipe_fuel", name());
        else if (!water) say(player, "recipe_water", name());
        else if (i >= 0) {
            ItemStack ingredient = dish.ingredients[i];
            say(player, "recipe_ingredient", name(), ingredient.getTextComponent(), added[i], ingredient.getCount());
        }
    }

    void tick(EntityGoblinProp pot) {
        if (cooking <= 0 && servings <= 0) return;
        if (cooking > 0 && --cooking == 0) {
            servings = SERVINGS;
            pot.playSound(SoundEvents.BLOCK_BREWING_STAND_BREW, .8F, .92F);
        }
        if (pot.world instanceof WorldServer && pot.ticksExisted % (cooking > 0 ? 7 : 26) == 0) {
            WorldServer server = (WorldServer) pot.world;
            server.spawnParticle(EnumParticleTypes.CLOUD, pot.posX, pot.posY+1.53D, pot.posZ,
                    cooking > 0 ? 3 : 1, .14D, .05D, .14D, .026D);
            if (cooking > 0 && pot.ticksExisted % 14 == 0)
                pot.playSound(SoundEvents.BLOCK_LAVA_POP, .31F, 1.4F);
        }
    }

    void spill(EntityGoblinProp pot) {
        if (fuel > 0) pot.entityDropItem(new ItemStack(Items.COAL, 1, fuel-1), .2F);
        for (int i = 0; i < dish.ingredients.length; ++i) {
            if (added[i] == 0) continue;
            ItemStack item = dish.ingredients[i].copy();
            item.setCount(added[i]);
            pot.entityDropItem(item, .2F);
        }
        // Water and soup spill. Bowls are only created by exchanging a real bowl.
        fuel = cooking = servings = 0;
        water = false;
        java.util.Arrays.fill(added, 0);
    }

    void save(NBTTagCompound tag) {
        NBTTagCompound state = new NBTTagCompound();
        state.setInteger("Dish", dish.ordinal());
        state.setInteger("Fuel", fuel);
        state.setBoolean("Water", water);
        state.setIntArray("Added", added);
        state.setInteger("Cooking", cooking);
        state.setInteger("Servings", servings);
        tag.setTag(TAG, state);
    }

    static GoblinCauldron load(NBTTagCompound tag) {
        if (!tag.hasKey(TAG, net.minecraftforge.common.util.Constants.NBT.TAG_COMPOUND)) return null;
        NBTTagCompound state = tag.getCompoundTag(TAG);
        GoblinCauldron pot = new GoblinCauldron();
        GoblinKitchenDish[] choices = GoblinKitchenDish.values();
        int ordinal = state.getInteger("Dish");
        if (ordinal >= 0 && ordinal < choices.length) pot.dish = choices[ordinal];
        pot.servings = clamp(state.getInteger("Servings"), SERVINGS);
        if (pot.servings == 0) pot.cooking = clamp(state.getInteger("Cooking"), pot.dish.ticks);
        if (pot.servings == 0 && pot.cooking == 0) {
            pot.fuel = clamp(state.getInteger("Fuel"), 2);
            pot.water = state.getBoolean("Water");
            int[] counts = state.getIntArray("Added");
            if (counts.length == 0 && pot.dish == GoblinKitchenDish.MUSHROOM) {
                int old = state.getInteger("Mushrooms");
                counts = new int[] {old & 1, (old >> 1) & 1};
            }
            for (int i = 0; i < pot.dish.ingredients.length && i < counts.length; ++i)
                pot.added[i] = clamp(counts[i], pot.dish.ingredients[i].getCount());
        }
        return pot;
    }

    private static int clamp(int number, int cap) { return Math.max(0, Math.min(cap, number)); }

    private static boolean isWaterBottle(ItemStack held) {
        return held.getItem() == Items.POTIONITEM && PotionUtils.getPotionFromItem(held) == PotionTypes.WATER
                && PotionUtils.getEffectsFromStack(held).isEmpty();
    }

    private static void exchange(EntityPlayer player, ItemStack in, ItemStack out) {
        if (!player.isCreative()) {
            in.shrink(1);
            if (in.isEmpty() && !out.isEmpty()) {
                player.setHeldItem(EnumHand.MAIN_HAND, out);
                return;
            }
        }
        if (!out.isEmpty()) GoblinFurnishingUses.giveOrDrop(player, out);
    }

    private static void say(EntityPlayer player, String key, Object... args) {
        GoblinFurnishingUses.message(player, "cauldron."+key, args);
    }
}
