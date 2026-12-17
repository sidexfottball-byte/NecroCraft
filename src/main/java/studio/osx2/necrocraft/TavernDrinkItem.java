package studio.osx2.necrocraft;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import java.util.List;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class TavernDrinkItem extends Item {
    private static final String[] IDS={"tavern_drink_pear","tavern_drink_mana","tavern_drink_servant","tavern_drink_royal"};
    private static final int[] PRICE={1,2,3,5};
    private static final TavernDrinkItem[] ITEMS={new TavernDrinkItem(0),new TavernDrinkItem(1),new TavernDrinkItem(2),new TavernDrinkItem(3)};
    private static final String LANG="necrocraft.tavern.drink.";
    private final int kind;
    private TavernDrinkItem(int kind) {
        this.kind=kind;
        setRegistryName(NecroCraft.ID,IDS[kind]);
        setUnlocalizedName(NecroCraft.ID+"."+IDS[kind]);
        setCreativeTab(CreativeTabs.FOOD);
        setMaxStackSize(8);
    }
    public static int kindCount(){return ITEMS.length;}
    public static int price(int kind){return PRICE[kind];}
    public static String nameKey(int kind){return "item.necrocraft."+IDS[kind]+".name";}
    public static String detailKey(int kind){return LANG+"detail."+kind;}
    public static ItemStack mug(int kind){return new ItemStack(ITEMS[kind]);}
    @Override public EnumAction getItemUseAction(ItemStack item){return EnumAction.DRINK;}
    @Override public int getMaxItemUseDuration(ItemStack item){return 32;}
    @Override public ActionResult<ItemStack> onItemRightClick(World world,EntityPlayer p,EnumHand hand){
        ItemStack item=p.getHeldItem(hand);
        if(p.isSpectator()||p instanceof EntityPlayerMP&&!TavernDrinkEffects.canDrink((EntityPlayerMP)p,kind))
            return new ActionResult<>(EnumActionResult.FAIL,item);
        p.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS,item);
    }
    @Override public ItemStack onItemUseFinish(ItemStack item,World world,EntityLivingBase who){
        if(!(who instanceof EntityPlayerMP))return item;
        EntityPlayerMP p=(EntityPlayerMP)who;
        if(!TavernDrinkEffects.canDrink(p,kind))return item;
        CriteriaTriggers.CONSUME_ITEM.trigger(p,item);
        p.addStat(StatList.getObjectUseStats(this));
        TavernDrinkEffects.drank(p,kind);
        if(!p.isCreative())item.shrink(1);
        return item;
    }
    @SideOnly(Side.CLIENT)
    @Override public void addInformation(ItemStack item,World world,List<String> tooltip,ITooltipFlag flag){
        tooltip.add(I18n.format(detailKey(kind)));
        tooltip.add(I18n.format(LANG+"one"));
        tooltip.add(I18n.format(LANG+"cost",price(kind)));
    }
    @SubscribeEvent public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(ITEMS);
    }
    @Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void models(ModelRegistryEvent event) {
            for(TavernDrinkItem item:ITEMS)
                ModelLoader.setCustomModelResourceLocation(item,0,new ModelResourceLocation(item.getRegistryName(),"inventory"));
        }
    }
}
