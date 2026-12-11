package studio.osx2.necrocraft;

import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinKitchenFood extends ItemFood {
    static final GoblinKitchenFood FOOD = new GoblinKitchenFood();
    public static final String KEY = "goblin.prop.cauldron.";
    private GoblinKitchenFood() {
        super(1, .1F, false);
        setRegistryName(NecroCraft.ID, "goblin_soup");
        setUnlocalizedName(NecroCraft.ID + ".goblin_soup");
        setHasSubtypes(true);
        setMaxStackSize(1);
        setAlwaysEdible();
        setCreativeTab(CreativeTabs.FOOD);
    }
    public static ItemStack serving(GoblinKitchenDish recipe) {
        return new ItemStack(FOOD, 1, recipe.ordinal());
    }
    static GoblinKitchenDish recipe(ItemStack stack) { return GoblinKitchenDish.byId(stack.getMetadata()); }
    @Override public int getHealAmount(ItemStack stack) { return recipe(stack).hunger; }
    @Override public float getSaturationModifier(ItemStack stack) {
        GoblinKitchenDish d = recipe(stack);
        return d.saturation / (2F * d.hunger);
    }
    @Override public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> out) {
        if (isInCreativeTab(tab)) for (GoblinKitchenDish d : GoblinKitchenDish.values()) out.add(serving(d));
    }
    @Override public String getItemStackDisplayName(ItemStack stack) {
        return net.minecraft.util.text.translation.I18n.translateToLocal(recipe(stack).langKey()).trim();
    }
    @Override protected void onFoodEaten(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote) return;
        GoblinKitchenDish d = recipe(stack);
        if (d.perkSeconds > 0) GoblinKitchenPerks.start(player, d);
        if (d.cleansePoison) player.removePotionEffect(MobEffects.POISON);
        for (PotionEffect fx : d.effects) player.addPotionEffect(new PotionEffect(fx));
    }
    @Override public ItemStack onItemUseFinish(ItemStack stack, World world, EntityLivingBase user) {
        ItemStack remaining = super.onItemUseFinish(stack, world, user);
        if (!(user instanceof EntityPlayer) || ((EntityPlayer)user).isCreative()) return remaining;
        ItemStack bowl = new ItemStack(Items.BOWL);
        if (remaining.isEmpty()) return bowl;
        if (!world.isRemote) GoblinFurnishingUses.giveOrDrop((EntityPlayer)user, bowl);
        return remaining;
    }
    @SideOnly(Side.CLIENT)
    @Override public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        GoblinKitchenDish d = recipe(stack);
        tooltip.add(I18n.format(KEY+"food_stats", d.hunger, String.format(Locale.ROOT,"%.1f",d.saturation)));
        for (PotionEffect fx : d.effects) {
            if (fx.getPotion() == MobEffects.SATURATION) tooltip.add(I18n.format(KEY+"food_burst"));
            else tooltip.add(I18n.format(KEY+"food_effect", I18n.format(fx.getEffectName()),
                    fx.getAmplifier() == 0 ? "I" : "II", fx.getDuration()/20));
        }
        if (d.cleansePoison) tooltip.add(I18n.format(KEY+"cleanse"));
        if (d.perkSeconds > 0) {
            tooltip.add(I18n.format(KEY+"perk."+d.key));
            tooltip.add(I18n.format(KEY+"perk_time", d.perkSeconds));
        }
    }
    @SubscribeEvent public static void register(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(FOOD);
    }
    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelRegistryEvent event) {
            for (GoblinKitchenDish d : GoblinKitchenDish.values())
                ModelLoader.setCustomModelResourceLocation(FOOD, d.ordinal(),
                    new net.minecraft.client.renderer.block.model.ModelResourceLocation(
                         NecroCraft.ID + ":kitchen/" + d.key, "inventory"));
        }
    }
}
