package studio.osx2.necrocraft;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

/** The goblins' post of darts carried home: set on firm ground it shoots monsters for whoever set it. */
public final class ItemGoblinTurret extends Item {
    ItemGoblinTurret() {
        setRegistryName(NecroCraft.ID, "goblin_turret");
        setUnlocalizedName(NecroCraft.ID + ".goblin_turret");
        setCreativeTab(CreativeTabs.COMBAT);
        setMaxStackSize(16);
    }

    @Override public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing face, float x, float y, float z) {
        ItemStack stack = player.getHeldItem(hand);
        BlockPos at = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(face);
        if (!player.canPlayerEdit(at, face, stack) || world.getBlockState(at).getMaterial().blocksMovement()
                || !world.getBlockState(at.down()).getMaterial().blocksMovement()
                || !world.getEntitiesWithinAABB(EntityGoblinTrap.class, new AxisAlignedBB(at)).isEmpty()) return EnumActionResult.FAIL;
        if (!world.isRemote) {
            EntityGoblinTrap post = new EntityGoblinTrap(world);
            post.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, player.rotationYaw, 0);
            post.plant(player.getUniqueID());
            if (!world.spawnEntity(post)) return EnumActionResult.FAIL;
            world.playSound(null, at, SoundEvents.ENTITY_ARMORSTAND_PLACE, SoundCategory.BLOCKS, 1F, .7F);
        }
        if (!player.isCreative()) stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }

    @SuppressWarnings("deprecation")
    @Override public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        lines.add(I18n.translateToLocal("item.necrocraft.goblin_turret.tip"));
    }
}
