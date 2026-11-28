package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;

final class SpiderQueenTaming {
    private SpiderQueenTaming() {}

    static void attempt(EntityPlayerMP player, QueenVariant variant) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()
                || !progress.hasUnlocked(variant.soulId) || progress.hasTamedQueen(variant)) return;

        int cost = NecroCraftConfig.SPIDER_QUEEN.tameEssences;
        Item essence = SpiderQueenLoot.essence(variant);
        int available = 0;
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack.getItem() == essence) available += stack.getCount();
        }
        if (available < cost) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.need", cost,
                    new TextComponentTranslation(essence.getUnlocalizedName() + ".name")), false);
            return;
        }
        for (int slot = 0; slot < player.inventory.getSizeInventory() && cost > 0; slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack.getItem() == essence) {
                int take = Math.min(cost, stack.getCount());
                player.inventory.decrStackSize(slot, take);
                cost -= take;
            }
        }
        player.inventory.markDirty();
        boolean success = player.getRNG().nextInt(100) < progress.queenTameChance(variant);
        progress.queenTameAttempt(variant, success);
        player.sendStatusMessage(success ? new TextComponentTranslation("necrocraft.queen.tame.success",
                new TextComponentTranslation(variant.nameKey())) : new TextComponentTranslation("necrocraft.queen.tame.fail",
                progress.queenTameChance(variant)), false);
        BestiaryProgressNetwork.sendProgress(player);
    }
}
