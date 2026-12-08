package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;

final class SwampLoot {
    private SwampLoot() {}

    static void fill(TileEntityChest chest,Random random,boolean heart) {
        List<ItemStack> rewards=roll(random,heart);
        List<Integer> slots=new ArrayList<>();
        for(int i=0;i<chest.getSizeInventory();i++) slots.add(i);
        Collections.shuffle(slots,random);
        for(int i=0;i<rewards.size();i++) chest.setInventorySlotContents(slots.get(i),rewards.get(i));
    }

    static List<ItemStack> roll(Random random,boolean heart) {
        List<ItemStack> supplies=new ArrayList<>(Arrays.asList(
                new ItemStack(Items.IRON_INGOT,5+random.nextInt(7)),
                new ItemStack(Items.GOLD_INGOT,3+random.nextInt(5)),
                new ItemStack(Items.EMERALD,2+random.nextInt(5)),
                new ItemStack(Items.EXPERIENCE_BOTTLE,3+random.nextInt(7)),
                new ItemStack(Items.ARROW,12+random.nextInt(13)),
                new ItemStack(Items.BREAD,3+random.nextInt(5)),
                new ItemStack(SpiderQueenLoot.Items.SILK,2+random.nextInt(4)),
                new ItemStack(Items.FERMENTED_SPIDER_EYE,1+random.nextInt(3)),
                new ItemStack(Items.ENDER_PEARL,1+random.nextInt(3))));
        Collections.shuffle(supplies,random);
        int count=(heart?4:3)+random.nextInt(3);
        List<ItemStack> loot=new ArrayList<>(supplies.subList(0,count));
        loot.add(prize(random,heart,random.nextInt(4)));
        if(heart) loot.add(new ItemStack(Items.GOLDEN_APPLE,1+random.nextInt(2)));
        return loot;
    }

    private static ItemStack prize(Random random,boolean heart,int choice) {
        switch(choice) {
            case 0: return new ItemStack(Items.DIAMOND,(heart?3:1)+random.nextInt(3));
            case 1:
                Enchantment[] books={Enchantments.PROTECTION,Enchantments.SHARPNESS,Enchantments.EFFICIENCY,
                        Enchantments.UNBREAKING,Enchantments.FORTUNE,Enchantments.POWER};
                Enchantment book=books[random.nextInt(books.length)];
                return ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(book,
                        Math.min(book.getMaxLevel(),(heart?3:2)+random.nextInt(2))));
            case 2: return new ItemStack(SpiderQueenLoot.Items.ESSENCE,(heart?2:1)+random.nextInt(2));
            default: return heart?new ItemStack(Items.DIAMOND_PICKAXE):new ItemStack(Items.GOLDEN_APPLE);
        }
    }
}
