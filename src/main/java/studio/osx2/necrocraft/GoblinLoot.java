package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.inventory.IInventory;

/** What the goblins keep: a chest of the wilds holds the common things, one of a mine the hoard, runes among it. */
final class GoblinLoot {
    private GoblinLoot() {}

    static java.util.List<ItemStack> roll(Random random, boolean mine) {
        java.util.List<ItemStack> list = new java.util.ArrayList<>();
        list.add(new ItemStack(Items.GOLD_NUGGET, 4 + random.nextInt(mine ? 14 : 8)));
        list.add(new ItemStack(Items.EMERALD, 1 + random.nextInt(mine ? 6 : 3)));
        list.add(new ItemStack(Items.IRON_INGOT, 1 + random.nextInt(mine ? 6 : 4)));
        if (random.nextInt(3) == 0) list.add(new ItemStack(Items.BREAD, 2 + random.nextInt(3)));
        if (random.nextInt(3) == 0) list.add(new ItemStack(Items.ARROW, 8 + random.nextInt(16)));
        if (mine) {
            list.add(new ItemStack(Items.GOLD_INGOT, 1 + random.nextInt(5)));
            if (random.nextInt(2) == 0) list.add(new ItemStack(Items.DIAMOND, 1 + random.nextInt(2)));
            if (random.nextInt(4) == 0) list.add(new ItemStack(Items.GOLDEN_APPLE));
            if (random.nextInt(3) == 0) list.add(new ItemStack(Items.IRON_PICKAXE));
            // a rune of the dungeons: one of three chests holds one
            if (random.nextInt(3) == 0) list.add(new ItemStack(RuneItem.ITEM, 1, random.nextInt(RuneItem.KINDS.length)));
        } else {
            if (random.nextInt(6) == 0) list.add(new ItemStack(Items.GOLD_INGOT, 1 + random.nextInt(2)));
            if (random.nextInt(12) == 0) list.add(new ItemStack(RuneItem.ITEM, 1, random.nextInt(RuneItem.KINDS.length)));
        }
        return list;
    }

    /** Fills a chest of the goblins. */
    static void fill(IInventory chest, Random random, boolean mine) {
        for (ItemStack stack : roll(random, mine)) {
            int slot = random.nextInt(chest.getSizeInventory());
            for (int tries = 0; tries < 27 && !chest.getStackInSlot(slot).isEmpty(); tries++) slot = (slot + 1) % chest.getSizeInventory();
            chest.setInventorySlotContents(slot, stack);
        }
    }

    /** A stash that stands about is opened by hand: its contents fall at its feet. */
    static void spill(Entity stash, Random random, boolean mine) {
        for (ItemStack stack : roll(random, mine)) {
            EntityItem item = new EntityItem(stash.world, stash.posX, stash.posY + .7, stash.posZ, stack);
            item.motionX = (random.nextDouble() - .5) * .2;
            item.motionZ = (random.nextDouble() - .5) * .2;
            item.motionY = .2;
            stash.world.spawnEntity(item);
        }
    }
}

