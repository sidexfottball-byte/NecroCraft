package studio.osx2.necrocraft;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

final class GoblinCageLamp {
    private GoblinCageLamp() {}
    static boolean use(EntityGoblinProp prop,EntityPlayer p) {
        if(p.isSpectator())return false;
        ItemStack held=p.getHeldItemMainhand();
        final int accepted=held.getItem()==Item.getItemFromBlock(GoblinDecor.ROOM_TORCH)?2:
                held.getItem()==Item.getItemFromBlock(Blocks.TORCH)?1:0;
        if(!held.isEmpty() && accepted==0)return false;
        if(prop.world.isRemote)return true;
        BlockPos pos=prop.getPosition();
        if(!prop.world.isBlockModifiable(p,pos) || !p.canPlayerEdit(pos,EnumFacing.UP,held))return true;
        if(prop.cageTorchKind()==0) {
            if(accepted==0){GoblinFurnishingUses.message(p,"cagelamp.hint");return true;}
            held.shrink(1);
            prop.setCageTorchKind(accepted);
            prop.setCageLit(true);
            prop.playSound(SoundEvents.BLOCK_WOOD_PLACE,.63F,1.15F);
            GoblinFurnishingUses.message(p,"cagelamp.inserted");
        } else if (p.isSneaking() && held.isEmpty()) {
            ItemStack torch=prop.cageTorchVisual();
            prop.setCageTorchKind(0);
            prop.setCageLit(false);
            GoblinFurnishingUses.giveOrDrop(p,torch);
            GoblinFurnishingUses.message(p,"cagelamp.removed");
        } else if(held.isEmpty()) {
            boolean lit=!prop.isFurnishingLit();
            prop.setCageLit(lit);
            prop.playSound(lit?SoundEvents.ITEM_FLINTANDSTEEL_USE:SoundEvents.BLOCK_FIRE_EXTINGUISH,.55F,1.12F);
            GoblinFurnishingUses.message(p,lit?"light.on":"light.off");
        } else GoblinFurnishingUses.message(p,"cagelamp.occupied");
        return true;
    }
    static void spill(EntityGoblinProp prop) {
        if(prop.kind()!=EntityGoblinProp.CAGE || prop.cageTorchKind()==0)return;
        ItemStack torch=prop.cageTorchVisual();
        prop.setCageTorchKind(0);
        prop.setCageLit(false);
        EntityItem drop=prop.entityDropItem(torch,0);
        if(drop!=null) drop.setPosition(prop.posX,prop.getEntityBoundingBox().minY+.22D,prop.posZ);
    }
}
