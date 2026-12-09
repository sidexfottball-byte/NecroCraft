package studio.osx2.necrocraft;

import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A piece of one of the four suits drawn in Blockbench; worn all together a suit has a power, see {@link SuitPowers}. */
public final class ItemSuit extends ItemArmor {
    public enum Suit {
        // armour of boots, legs, chest, helmet; toughness; hunter rank; price of a piece in the shop
        WORM(new int[]{3, 6, 8, 3}, 2F, 2, 700),
        SHADOW(new int[]{3, 6, 8, 3}, 3F, 3, 1200),
        BLOODKNIGHT(new int[]{3, 6, 8, 3}, 2F, 2, 800),
        STARWARDEN(new int[]{3, 6, 8, 3}, 2F, 3, 1100);

        public final String id = name().toLowerCase(Locale.ROOT);
        public final int rank, price;
        private final ArmorMaterial material;
        private final ItemSuit[] pieces = new ItemSuit[4];

        Suit(int[] armour, float toughness, int rank, int price) {
            this.rank = rank;
            this.price = price;
            material = EnumHelper.addArmorMaterial("NECRO_" + name(), NecroCraft.ID + ":" + name().toLowerCase(Locale.ROOT), 40, armour, 15,
                    SoundEvents.ITEM_ARMOR_EQUIP_IRON, toughness);
        }

        public ItemSuit piece(int index) { return pieces[index]; }

        /** Whether all four pieces are on. */
        boolean worn(EntityLivingBase one) {
            for (ItemSuit piece : pieces)
                if (one.getItemStackFromSlot(piece.armorType).getItem() != piece) return false;
            return true;
        }
    }

    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};
    private static final EntityEquipmentSlot[] SLOTS = {EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS,
            EntityEquipmentSlot.FEET};
    /** Filled by the client: the model that draws a suit on a body. */
    public static java.util.function.BiFunction<Suit, EntityEquipmentSlot, ModelBiped> models;

    public final Suit suit;

    private ItemSuit(Suit suit, int index) {
        super(suit.material, 0, SLOTS[index]);
        this.suit = suit;
        setRegistryName(NecroCraft.ID, suit.id + "_" + PIECES[index]);
        setUnlocalizedName(NecroCraft.ID + "." + suit.id + "_" + PIECES[index]);
        setCreativeTab(CreativeTabs.COMBAT);
        suit.pieces[index] = this;
    }

    @Override public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return NecroCraft.ID + ":textures/entity/armor_" + suit.id + ".png";
    }

    @SideOnly(Side.CLIENT)
    @Override public ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack, EntityEquipmentSlot slot, ModelBiped usual) {
        return models == null ? usual : models.apply(suit, slot);
    }

    @SideOnly(Side.CLIENT)
    @Override public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GOLD + I18n.format("necrocraft.suit." + suit.id));
        tooltip.add(TextFormatting.GRAY + I18n.format("necrocraft.suit.full"));
        tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format("necrocraft.suit." + suit.id + ".power"));
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID)
    public static final class Registry {
        private Registry() {}

        @SubscribeEvent
        public static void items(RegistryEvent.Register<Item> event) {
            for (Suit suit : Suit.values())
                for (int i = 0; i < PIECES.length; i++) event.getRegistry().register(new ItemSuit(suit, i));
        }
    }
}
