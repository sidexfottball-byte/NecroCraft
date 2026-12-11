package studio.osx2.necrocraft;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A furnishing of the goblins carried home; one item, its damage value says which. */
public final class ItemGoblinProp extends Item {
    ItemGoblinProp() {
        setRegistryName(NecroCraft.ID, "goblin_prop");
        setUnlocalizedName(NecroCraft.ID + ".goblin_prop");
        setHasSubtypes(true);
        setCreativeTab(CreativeTabs.DECORATIONS);
    }

    @Override public String getUnlocalizedName(ItemStack stack) {
        return super.getUnlocalizedName() + "." + EntityGoblinProp.KINDS[Math.max(0, Math.min(EntityGoblinProp.KINDS.length - 1, stack.getMetadata()))];
    }

    @Override public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) for (int kind = 0; kind < EntityGoblinProp.KINDS.length; kind++) items.add(new ItemStack(this, 1, kind));
    }

    @Override public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing face, float x, float y, float z) {
        ItemStack stack = player.getHeldItem(hand);
        int kind = Math.max(0, Math.min(EntityGoblinProp.KINDS.length - 1, stack.getMetadata()));
        EntityGoblinProp prop;
        float yaw = Math.round((player.rotationYaw + 180) / 22.5F) * 22.5F;
        BlockPos rail = EntityGoblinRailCart.onRail(world,pos) ? pos : pos.offset(face);
        if (kind == EntityGoblinProp.ORE_CART && EntityGoblinRailCart.onRail(world,rail)) {
            if (!player.canPlayerEdit(rail,face,stack) || EntityGoblinRailCart.occupied(world,rail,null))
                return EnumActionResult.FAIL;
            if (!world.isRemote) {
                EntityGoblinRailCart cart = EntityGoblinRailCart.at(world,rail,yaw);
                if (!world.spawnEntity(cart)) return EnumActionResult.FAIL;
                world.playSound(null,rail,SoundEvents.ENTITY_ARMORSTAND_PLACE,SoundCategory.BLOCKS,1F,.8F);
            }
            if (!player.isCreative()) stack.shrink(1);
            return EnumActionResult.SUCCESS;
        }
        if (EntityGoblinProp.hung(kind)) {
            // from the underside of what was clicked, or from a fence or beam itself
            if (face == EnumFacing.UP || !player.canPlayerEdit(pos, face, stack)) return EnumActionResult.FAIL;
            BlockPos hold = face == EnumFacing.DOWN ? pos : pos.offset(face).up();
            if (world.isAirBlock(hold) || !world.isAirBlock(hold.down())) return EnumActionResult.FAIL;
            boolean solid = world.getBlockState(hold).isFullBlock();
            prop = new EntityGoblinProp(world, kind, hold.getX() + .5, hold.getY() + (solid ? 0 : .1), hold.getZ() + .5, yaw);
        } else {
            BlockPos at = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(face);
            if (!player.canPlayerEdit(at, face, stack) || world.getBlockState(at).getMaterial().blocksMovement()
                    || !world.getBlockState(at.down()).getMaterial().blocksMovement()) return EnumActionResult.FAIL;
            prop = new EntityGoblinProp(world, kind, at.getX() + .5, at.getY(), at.getZ() + .5, yaw);
        }
        prop.emptied();
        prop.readBanner(stack.getTagCompound());
        if (!world.isRemote) {
            world.spawnEntity(prop);
            world.playSound(null, prop.getPosition(), SoundEvents.ENTITY_ARMORSTAND_PLACE, SoundCategory.BLOCKS, 1F, .8F);
        }
        if (!player.isCreative()) stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }
}

