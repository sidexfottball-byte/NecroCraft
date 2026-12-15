package studio.osx2.necrocraft;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

/** Invasion trophy. The server transfers one item from the hand into the projectile. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinKingForkItem extends Item {
    public static final ResourceLocation ID=new ResourceLocation(NecroCraft.ID,"goblin_king_fork");
    public static final GoblinKingForkItem INSTANCE=new GoblinKingForkItem();

    private GoblinKingForkItem(){
        setRegistryName(ID);
        setUnlocalizedName(NecroCraft.ID+".goblin_king_fork");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.COMBAT);
    }

    public static ItemStack reward(){return new ItemStack(INSTANCE);}

    @SubscribeEvent public static void registerItem(RegistryEvent.Register<Item> e){e.getRegistry().register(INSTANCE);}

    @SubscribeEvent public static void registerProjectile(RegistryEvent.Register<EntityEntry> e){
        ResourceLocation id=new ResourceLocation(NecroCraft.ID,"goblin_king_fork_thrown");
        e.getRegistry().register(EntityEntryBuilder.create().entity(EntityPlayerKingFork.class)
                .id(id,197).name(id.getResourcePath()).tracker(64,1,true).build());
    }

    @Override public ActionResult<ItemStack> onItemRightClick(World world,EntityPlayer player,EnumHand hand){
        ItemStack held=player.getHeldItem(hand);
        if(held.isEmpty())return new ActionResult<>(EnumActionResult.PASS,held);
        if(!world.isRemote){
            ItemStack carried=held.copy();
            carried.setCount(1);
            EntityPlayerKingFork missile=new EntityPlayerKingFork(world,player,
                    player.capabilities.isCreativeMode?ItemStack.EMPTY:carried);
            missile.shoot(player,player.rotationPitch,player.rotationYaw,0F,1.7F,0F);
            if(!world.spawnEntity(missile))return new ActionResult<>(EnumActionResult.FAIL,held);
            if(!player.capabilities.isCreativeMode)held.shrink(1);
            world.playSound(null,player.posX,player.posY,player.posZ,SoundEvents.ENTITY_ARROW_SHOOT,SoundCategory.PLAYERS,.8F,.72F);
        }
        player.getCooldownTracker().setCooldown(this,12);
        return new ActionResult<>(EnumActionResult.SUCCESS,held);
    }
}
