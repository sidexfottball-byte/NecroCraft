package studio.osx2.necrocraft;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.potion.PotionEffect;
import net.minecraft.init.PotionTypes;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/** What the useful pieces of tavern furniture do when a player works them. Nothing here ticks. */
final class TavernUses {
    /** When a piece may be used again, by position. Lost on restart, which only means a fresh basket. */
    private static final Map<Long, Long> READY = new HashMap<Long, Long>();

    private TavernUses() {}

    private static void say(World world, EntityPlayer player, String key, Object... args) {
        if (!world.isRemote) player.sendStatusMessage(new TextComponentTranslation(key, args), true);
    }

    private static void sound(World world, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        if (!world.isRemote) world.playSound(null, pos, sound, SoundCategory.BLOCKS, volume, pitch);
    }

    private static boolean cooled(World world, BlockPos pos, int span) {
        long now = world.getTotalWorldTime();
        Long until = READY.get(pos.toLong());
        if (until != null && now < until) return false;
        if (READY.size() > 2000) READY.clear();
        READY.put(pos.toLong(), now + span);
        return true;
    }

    private static void give(EntityPlayer player, ItemStack stack) {
        if (!player.inventory.addItemStackToInventory(stack)) player.dropItem(stack, false);
    }

    private static int count(EntityPlayer player, net.minecraft.item.Item item) {
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory) if (stack.getItem() == item) total += stack.getCount();
        return total;
    }

    private static boolean take(EntityPlayer player, net.minecraft.item.Item item, int amount) {
        if (count(player, item) < amount) return false;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack.getItem() != item) continue;
            int used = Math.min(amount, stack.getCount());
            stack.shrink(used);
            amount -= used;
            if (amount == 0) break;
        }
        return true;
    }

    /** Roasts what is in the hand; food only, up to eight at a time. */
    private static boolean cook(World world, BlockPos pos, EntityPlayer player, boolean food) {
        ItemStack held = player.getHeldItemMainhand();
        ItemStack result = held.isEmpty() ? ItemStack.EMPTY : FurnaceRecipes.instance().getSmeltingResult(held);
        if (result.isEmpty() || (result.getItem() instanceof ItemFood) != food) {
            say(world, player, food ? "necrocraft.tavern.cook.hint" : "necrocraft.tavern.forge.hint");
            return true;
        }
        if (world.isRemote) return true;
        int amount = Math.min(8, held.getCount());
        if (!food) {
            if (!take(player, Items.COAL, 1)) { say(world, player, "necrocraft.tavern.forge.coal"); return true; }
            held = player.getHeldItemMainhand();
            amount = Math.min(amount, held.getCount());
        }
        ItemStack out = result.copy();
        out.setCount(result.getCount() * amount);
        if(food&&held.hasTagCompound()&&held.getTagCompound().getBoolean("MugTender")){
            net.minecraft.nbt.NBTTagCompound cookTag=new net.minecraft.nbt.NBTTagCompound();
            cookTag.setString("Preparation","Copper Mug");
            out.setTagCompound(cookTag);
            out.setStackDisplayName("§6"+out.getDisplayName());
        }
        held.shrink(amount);
        give(player, out);
        sound(world, pos, food ? SoundEvents.BLOCK_FIRE_AMBIENT : SoundEvents.BLOCK_ANVIL_USE, .8F, food ? 1.2F : 1.4F);
        say(world, player, food ? "necrocraft.tavern.cook.done" : "necrocraft.tavern.forge.done", amount);
        return true;
    }

    private static void rest(World world, BlockPos pos, EntityPlayer player) {
        if (world.isRemote) return;
        long now = world.getTotalWorldTime();
        if (now < player.getEntityData().getLong("TavernRestAt")) { say(world, player, "necrocraft.tavern.rest.not"); return; }
        player.getEntityData().setLong("TavernRestAt", now + 2400);
        player.heal(player.getMaxHealth());
        player.getFoodStats().addStats(4, .6F);
        player.removePotionEffect(MobEffects.POISON);
        player.removePotionEffect(MobEffects.NAUSEA);
        player.removePotionEffect(MobEffects.WEAKNESS);
        player.removePotionEffect(MobEffects.SLOWNESS);
        player.setSpawnPoint(pos, true);
        sound(world, pos, SoundEvents.BLOCK_CLOTH_PLACE, .8F, .8F);
        say(world, player, "necrocraft.tavern.rest.done");
    }

    private static void wash(World world, BlockPos pos, EntityPlayer player) {
        if (world.isRemote) return;
        player.extinguish();
        player.removePotionEffect(MobEffects.POISON);
        player.removePotionEffect(MobEffects.NAUSEA);
        player.removePotionEffect(MobEffects.BLINDNESS);
        sound(world, pos, SoundEvents.ENTITY_BOBBER_SPLASH, .6F, 1.2F);
        say(world, player, "necrocraft.tavern.wash");
    }

    static boolean use(String n, World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        switch (n) {
            case "bed": case "hay_bed": rest(world, pos, player); return true;
            case "bath_tub": case "wash_basin": wash(world, pos, player); return true;
            case "cooking_pot":
                if (held.getItem() == Items.BOWL) {
                    if (world.isRemote) return true;
                    if (!cooled(world, pos, 1800)) { say(world, player, "necrocraft.tavern.pot.empty"); return true; }
                    held.shrink(1);
                    give(player, new ItemStack(Items.MUSHROOM_STEW));
                    sound(world, pos, SoundEvents.BLOCK_BREWING_STAND_BREW, .6F, 1.3F);
                    say(world, player, "necrocraft.tavern.pot.done");
                    return true;
                }
                return cook(world, pos, player, true);
            case "spit_roast": case "bread_oven": case "hearth": return cook(world, pos, player, true);
            case "forge": return cook(world, pos, player, false);
            case "apple_basket":
                if (world.isRemote) return true;
                if (!cooled(world, pos, 3600)) { say(world, player, "necrocraft.tavern.basket.empty"); return true; }
                give(player, new ItemStack(Items.APPLE));
                sound(world, pos, SoundEvents.ENTITY_ITEM_PICKUP, .5F, 1.2F);
                return true;
            case "anvil": {
                if (held.isEmpty() || !held.isItemStackDamageable() || held.getItemDamage() == 0) { say(world, player, "necrocraft.tavern.anvil.hint"); return true; }
                if (world.isRemote) return true;
                if (!take(player, Items.IRON_INGOT, 1)) { say(world, player, "necrocraft.tavern.anvil.iron"); return true; }
                held = player.getHeldItemMainhand();
                held.setItemDamage(Math.max(0, held.getItemDamage() - Math.max(1, held.getMaxDamage() / 4)));
                sound(world, pos, SoundEvents.BLOCK_ANVIL_USE, .7F, 1.1F);
                say(world, player, "necrocraft.tavern.anvil.done");
                return true;
            }
            case "grindstone": case "loom": case "scales": case "globe": case "butcher_block":
                sound(world, pos, n.equals("globe") ? SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON : n.equals("butcher_block") ? SoundEvents.BLOCK_WOOD_HIT : SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, .8F, n.equals("scales") ? 1.8F : 1F);
                return true;
            case "spinning_wheel":
                if (held.getItem() == net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.WOOL)) {
                    if (world.isRemote) return true;
                    held.shrink(1);
                    give(player, new ItemStack(Items.STRING, 4));
                    sound(world, pos, SoundEvents.BLOCK_CLOTH_STEP, .8F, 1.5F);
                } else say(world, player, "necrocraft.tavern.wheel.hint");
                return true;
            case "mortar":
                if (held.getItem() == Items.BONE) {
                    if (world.isRemote) return true;
                    held.shrink(1);
                    give(player, new ItemStack(Items.DYE, 3, 15));
                    sound(world, pos, SoundEvents.BLOCK_STONE_HIT, .8F, 1.2F);
                } else say(world, player, "necrocraft.tavern.mortar.hint");
                return true;
            case "alchemy_table":
                if (held.getItem() == Items.GLASS_BOTTLE) {
                    if (world.isRemote) return true;
                    held.shrink(1);
                    give(player, PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.WATER));
                    sound(world, pos, SoundEvents.ITEM_BOTTLE_FILL, .8F, 1F);
                } else say(world, player, "necrocraft.tavern.alchemy.hint");
                return true;
            case "quest_board": TavernJobs.board(world, pos, player); return true;
            case "map_table":
                say(world, player, "necrocraft.tavern.map", pos.getX(), pos.getY(), pos.getZ());
                return true;
            case "lectern": case "tapestry": case "shield_wall":
                say(world, player, "necrocraft.tavern.rumor." + world.rand.nextInt(8));
                return true;
            case "chess_table":
                say(world, player, "necrocraft.tavern.chess." + world.rand.nextInt(4));
                sound(world, pos, SoundEvents.BLOCK_WOOD_PLACE, .8F, 1.4F);
                return true;
            case "training_dummy": say(world, player, "necrocraft.tavern.dummy.hint"); return true;
            case "wall_mirror": say(world, player, "necrocraft.tavern.mirror"); return true;
            default: return false;
        }
    }

    /** A blow at the straw dummy tells the player how hard it was. */
    static void hitDummy(World world, BlockPos pos, EntityPlayer player) {
        if (world.isRemote) return;
        float charge = player.getCooledAttackStrength(.5F);
        double damage = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        damage += EnchantmentHelper.getModifierForCreature(player.getHeldItemMainhand(), EnumCreatureAttribute.UNDEFINED) * charge;
        damage *= .2 + charge * charge * .8;
        player.resetCooldown();
        player.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        world.playSound(null, pos, SoundEvents.BLOCK_GRASS_HIT, SoundCategory.BLOCKS, .9F, .9F + world.rand.nextFloat() * .3F);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.tavern.dummy.hit", String.format("%.1f", damage), Math.round(charge * 100)), true);
    }
}
