package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

/** Server-only uses for the lighter-weight camp furnishings. */
final class GoblinFurnishingUses {
    static final String KEY = "goblin.prop.";
    private static final String BANNER_KEY = "NecroGoblinBanner";

    private GoblinFurnishingUses() {}

    static void message(EntityPlayer player, String suffix, Object... arguments) {
        player.sendStatusMessage(new TextComponentTranslation(KEY + suffix, arguments), true);
    }

    private static void coordinates(EntityPlayer player, String suffix, BlockPos pos) {
        message(player, suffix, pos.getX(), pos.getY(), pos.getZ());
    }

    static void giveOrDrop(EntityPlayer player, ItemStack stack) {
        if (!player.inventory.addItemStackToInventory(stack) && !stack.isEmpty()) player.dropItem(stack, false);
    }

    static void useMapTable(EntityGoblinProp table, EntityPlayer player) {
        ItemStack blank = player.getHeldItemMainhand();
        if (blank.getItem() == Items.MAP) {
            ItemStack map = ItemMap.setupNewMap(table.world, table.posX, table.posZ, (byte) 0, true, false);
            if (!player.isCreative()) blank.shrink(1);
            giveOrDrop(player, map);
            message(player, "map.created");
            return;
        }
        NBTTagCompound marker = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getCompoundTag(BANNER_KEY);
        if (marker.hasKey("Pos", Constants.NBT.TAG_LONG) && marker.getInteger("Dim") == player.dimension) {
            coordinates(player, "map.rally", BlockPos.fromLong(marker.getLong("Pos")));
        } else {
            coordinates(player, "map.here", table.getPosition());
        }
    }

    static void markBanner(EntityGoblinProp banner, EntityPlayer player) {
        NBTTagCompound entity = player.getEntityData();
        NBTTagCompound saved = entity.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        BlockPos pos = banner.getPosition();
        NBTTagCompound marker = new NBTTagCompound();
        marker.setLong("Pos", pos.toLong());
        marker.setInteger("Dim", player.dimension);
        saved.setTag(BANNER_KEY, marker);
        entity.setTag(EntityPlayer.PERSISTED_NBT_TAG, saved);
        coordinates(player, "banner.set", pos);
    }

    static void touchRunes(EntityPlayer player) {
        if (player.isPotionActive(MobEffects.NIGHT_VISION)) {
            message(player, "rune.already");
            return;
        }
        // Do not refresh or replace stronger or longer player effects.
        player.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 20 * 20, 0, true, false));
        message(player, "rune.active");
    }

    static void useBedroll(EntityGoblinProp roll, EntityPlayer player) {
        if (!player.isSneaking()) {
            message(player, "bedroll.hint");
            return;
        }
        if (player.dimension != 0 || roll.world.provider.getDimension() != 0) {
            message(player, "bedroll.dimension");
            return;
        }
        BlockPos center = roll.getPosition();
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            BlockPos pos = center.offset(side);
            if (!safeRespawn(roll.world, pos, player)) continue;
            player.setSpawnPoint(pos, true);
            coordinates(player, "bedroll.set", pos);
            return;
        }
        message(player, "bedroll.unsafe");
    }

    private static boolean safeRespawn(World world, BlockPos pos, EntityPlayer player) {
        if (pos.getY() < 1 || pos.getY() > 253 || !world.isBlockLoaded(pos, false)
                || !world.getWorldBorder().contains(pos) || !world.isAirBlock(pos) || !world.isAirBlock(pos.up())) {
            return false;
        }
        BlockPos floor = pos.down();
        Block block = world.getBlockState(floor).getBlock();
        if (!world.isBlockFullCube(floor) || block == Blocks.MAGMA || block == Blocks.CACTUS || block.isBurning(world, floor)) {
            return false;
        }
        AxisAlignedBB space = new AxisAlignedBB(pos.getX() + .2, pos.getY(), pos.getZ() + .2,
                pos.getX() + .8, pos.getY() + 1.8, pos.getZ() + .8);
        return world.checkNoEntityCollision(space, player);
    }
}
