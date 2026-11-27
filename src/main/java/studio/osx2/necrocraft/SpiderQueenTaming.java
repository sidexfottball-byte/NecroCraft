package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;

final class SpiderQueenTaming {
    private SpiderQueenTaming() {}

    static void attempt(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()
                || !progress.hasUnlocked(EntitySpiderQueen.ID) || progress.queenTameChance() == 0) return;

        int cost = NecroCraftConfig.SPIDER_QUEEN.tameEssences;
        int available = 0;
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack.getItem() == SpiderQueenLoot.Items.ESSENCE) available += stack.getCount();
        }
        if (available < cost) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.need", cost), false);
            return;
        }
        for (int slot = 0; slot < player.inventory.getSizeInventory() && cost > 0; slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack.getItem() == SpiderQueenLoot.Items.ESSENCE) {
                int take = Math.min(cost, stack.getCount());
                player.inventory.decrStackSize(slot, take);
                cost -= take;
            }
        }
        player.inventory.markDirty();
        boolean success = player.getRNG().nextInt(100) < progress.queenTameChance();
        progress.queenTameAttempt(success);
        player.sendStatusMessage(new TextComponentTranslation(success ? "necrocraft.queen.tame.success" : "necrocraft.queen.tame.fail",
                progress.queenTameChance()), false);
        BestiaryProgressNetwork.sendProgress(player);
    }
}
