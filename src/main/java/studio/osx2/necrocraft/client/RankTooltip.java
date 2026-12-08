package studio.osx2.necrocraft.client;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.RankLaw;

/** Says on the weapon itself which hunter rank it asks for. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class RankTooltip {
    private RankTooltip() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof ItemSword || event.getItemStack().getItem() instanceof ItemTool)) return;
        int needed = RankLaw.required(event.getItemStack());
        if (needed == 0) return;
        boolean enough = event.getEntityPlayer() == null || event.getEntityPlayer().isCreative() || SystemClient.rank >= needed;
        String rank = I18n.format("necrocraft.system.rank." + needed);
        event.getToolTip().add((enough ? TextFormatting.GREEN : TextFormatting.RED) + I18n.format("necrocraft.rank.needs", rank));
        if (!enough) event.getToolTip().add(TextFormatting.RED + I18n.format("necrocraft.rank.weak", Math.round(RankLaw.WEAK * 100)));
    }
}