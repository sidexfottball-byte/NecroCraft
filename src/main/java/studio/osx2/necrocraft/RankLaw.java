package studio.osx2.necrocraft;

import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * A weapon above the hunter's rank still swings, but hits weakly. Swords and tools are weighed by what they are made
 * of, so that an axe is no way round; weapons of other kinds by their damage. Servants are not touched.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class RankLaw {
    public static final float WEAK = .35F;

    private RankLaw() {}

    /** The hunter rank (0..3) a weapon asks for. */
    public static int required(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Item item = stack.getItem();
        if (item instanceof ItemRelic) return ((ItemRelic) item).relic.rank;
        double damage = 1;
        for (AttributeModifier modifier : stack.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get("generic.attackDamage"))
            if (modifier.getOperation() == 0) damage += modifier.getAmount();
        String material = item instanceof ItemSword ? ((ItemSword) item).getToolMaterialName()
                : item instanceof ItemTool ? ((ItemTool) item).getToolMaterialName() : null;
        int byDamage = damage <= 6 ? 0 : damage <= 8 ? 1 : damage <= 11 ? 2 : 3;
        if (material == null) return byDamage;
        switch (material) {
            case "WOOD":
            case "STONE":
            case "GOLD": return 0;
            case "IRON": return 1;
            case "EMERALD":
            case "DIAMOND": return Item.getIdFromItem(item) == Item.getIdFromItem(Items.DIAMOND_PICKAXE) ? 1 : 2;
            default: return byDamage;
        }
    }

    public static int rankOf(EntityPlayer player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        return progress == null ? 0 : SystemQuests.rank(progress.system);
    }

    /** The share of the damage that gets through. */
    static float weight(EntityPlayer player, int needed) {
        return player.isCreative() || rankOf(player) >= needed ? 1 : WEAK;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void swing(LivingHurtEvent event) {
        if (event.getEntityLiving().world.isRemote || EntityWeaponSkill.striking) return;
        if (!(event.getSource().getTrueSource() instanceof EntityPlayer) || event.getSource().getImmediateSource() != event.getSource().getTrueSource()) return;
        EntityPlayer player = (EntityPlayer) event.getSource().getTrueSource();
        event.setAmount(event.getAmount() * weight(player, required(player.getHeldItemMainhand())));
    }

    @SubscribeEvent
    public static void world(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.world.isRemote) EntityWeaponSkill.tickWaiting(event.world);
    }
}
