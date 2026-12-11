package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinShopEnchantments {
    static final Enchantment VEIN_RUSH=new StallEnchantment("goblin_vein_rush",EnumEnchantmentType.DIGGER,EntityEquipmentSlot.MAINHAND);
    static final Enchantment SLATE_STEP=new StallEnchantment("goblin_slate_step",EnumEnchantmentType.ARMOR_FEET,EntityEquipmentSlot.FEET);
    private static final UUID STEP_ID=UUID.fromString("16065fb6-184f-48f0-ac75-764bc683e18a");
    private static final AttributeModifier STEP=new AttributeModifier(STEP_ID,"Goblin Slate Step",.20D,2).setSaved(false);

    private GoblinShopEnchantments(){}
    private static class StallEnchantment extends Enchantment {
        StallEnchantment(String id,EnumEnchantmentType type,EntityEquipmentSlot slot){
            super(Rarity.VERY_RARE,type,new EntityEquipmentSlot[]{slot});
            setName(NecroCraft.ID+"."+id);
            setRegistryName(NecroCraft.ID,id);
        }
        @Override public boolean isTreasureEnchantment(){return true;}
        @Override public boolean isAllowedOnBooks(){return false;}
        @Override public boolean canApplyAtEnchantingTable(ItemStack stack){return false;}
        @Override public boolean canApply(ItemStack stack){
            return this==VEIN_RUSH?stack.getItem() instanceof ItemPickaxe:super.canApply(stack);
        }
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Enchantment> event){
        event.getRegistry().registerAll(VEIN_RUSH,SLATE_STEP);
    }

    @SubscribeEvent public static void speed(PlayerEvent.BreakSpeed event){
        Block block=event.getState().getBlock();
        ItemStack tool=event.getEntityPlayer().getHeldItemMainhand();
        if(tool.getItem() instanceof ItemPickaxe&&EnchantmentHelper.getEnchantmentLevel(VEIN_RUSH,tool)>0
                &&(GoblinVeins.isOre(block)||block instanceof BlockOre||block==Blocks.REDSTONE_ORE||block==Blocks.LIT_REDSTONE_ORE)
                &&event.getPos()!=null&&net.minecraftforge.common.ForgeHooks.canHarvestBlock(block,event.getEntityPlayer(),event.getEntityPlayer().world,event.getPos())){
            event.setNewSpeed(event.getNewSpeed()*1.50F);
        }
    }

    @SubscribeEvent public static void step(TickEvent.PlayerTickEvent event){
        EntityPlayer player=event.player;
        if(event.phase!=TickEvent.Phase.END||player.world.isRemote||player.ticksExisted%4!=0)return;
        IAttributeInstance speed=player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        boolean active=player.isEntityAlive()&&!player.isSpectator()&&!player.capabilities.isFlying&&!player.isRiding()
            &&EnchantmentHelper.getEnchantmentLevel(SLATE_STEP,player.getItemStackFromSlot(EntityEquipmentSlot.FEET))>0
            &&GoblinSlate.isSlate(player.world.getBlockState(player.getPosition().down()).getBlock());
        AttributeModifier current=speed.getModifier(STEP_ID);
        if(active&&current==null)speed.applyModifier(STEP);
        else if(!active&&current!=null)speed.removeModifier(current);
    }
}
