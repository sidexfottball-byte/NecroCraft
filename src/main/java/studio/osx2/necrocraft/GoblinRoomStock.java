package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;

/** Household supplies, not the expedition- and royal-hoard loot tables. */
enum GoblinRoomStock {
    MINER, TRADER, WORKSHOP, GUARD, PANTRY;

    static GoblinRoomStock forHouse(int side, int depth, int z) {
        if (depth == 13) return z == -16 || Math.abs(z) >= 28 ? MINER : WORKSHOP;
        if (z == 14 || z == -17 && side < 0) return TRADER;
        return z < 0 ? GUARD : PANTRY;
    }

    void fill(TileEntityChest chest, Random rng) {
        if (!chest.isEmpty() || GoblinCamp.owns(chest)) return;
        GoblinCamp.markOwned(chest);
        switch (this) {
            case MINER:
                put(chest, rng, new ItemStack(Items.COAL, 2 + rng.nextInt(3)));
                put(chest, rng, new ItemStack(Blocks.TORCH, 1 + rng.nextInt(3)));
                if (rng.nextInt(4) == 0) put(chest, rng, new ItemStack(Items.IRON_INGOT));
                break;
            case TRADER:
                put(chest, rng, new ItemStack(Items.PAPER, 2 + rng.nextInt(3)));
                put(chest, rng, new ItemStack(Items.STRING, 1 + rng.nextInt(3)));
                if (rng.nextInt(3) == 0) put(chest, rng, new ItemStack(Items.GOLD_NUGGET));
                break;
            case WORKSHOP:
                put(chest, rng, new ItemStack(Blocks.PLANKS, 3 + rng.nextInt(4), 1));
                put(chest, rng, new ItemStack(Items.STICK, 2 + rng.nextInt(3)));
                if (rng.nextInt(3) == 0) put(chest, rng, new ItemStack(Items.FLINT));
                break;
            case GUARD:
                put(chest, rng, new ItemStack(Items.ARROW, 3 + rng.nextInt(4)));
                put(chest, rng, new ItemStack(Items.LEATHER));
                if (rng.nextBoolean()) put(chest, rng, new ItemStack(Items.BREAD));
                break;
            case PANTRY:
                put(chest, rng, new ItemStack(Items.BREAD, 1 + rng.nextInt(2)));
                put(chest, rng, new ItemStack(Items.POTATO, 2 + rng.nextInt(3)));
                if (rng.nextBoolean()) put(chest, rng, new ItemStack(Items.CARROT));
                break;
        }
        chest.markDirty();
    }

    private static void put(TileEntityChest chest, Random rng, ItemStack item) {
        int i = rng.nextInt(chest.getSizeInventory());
        while (!chest.getStackInSlot(i).isEmpty()) i = (i + 1) % chest.getSizeInventory();
        chest.setInventorySlotContents(i, item);
    }
}
