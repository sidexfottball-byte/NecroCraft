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
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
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

    /** Preserve the old, ordinary local map and banner lookup as explicit Shift shortcuts. */
    static boolean mapTableShortcut(EntityGoblinProp table, EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        if (held.getItem() == Items.MAP) {
            ItemStack map = ItemMap.setupNewMap(table.world, table.posX, table.posZ, (byte) 0, true, false);
            if (!player.isCreative()) held.shrink(1);
            giveOrDrop(player, map);
            message(player, "map.created");
            return true;
        }
        if (!held.isEmpty()) return false;
        NBTTagCompound marker = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getCompoundTag(BANNER_KEY);
        if (!marker.hasKey("Pos", Constants.NBT.TAG_LONG) || marker.getInteger("Dim") != player.dimension) return false;
        coordinates(player, "map.rally", BlockPos.fromLong(marker.getLong("Pos")));
        return true;
    }

    /** Server-side only. Failed searches do not charge the recipe or create a map record. */
    static ItemStack makeRavineMap(EntityGoblinProp table) {
        if (table.world.isRemote || table.world.provider.getDimension() != 0) return ItemStack.EMPTY;
        // The map leads to a great cliff hamlet, on any seed: the nearest one that stands or has room to rise, other than
        // the one around this table. The biome layer finds it without generating anything; the hamlet rises on arrival.
        BlockPos target = GoblinCommand.findVillage(table.world, table.getPosition(), 150);
        if (target == null) return ItemStack.EMPTY;
        GoblinCliffHamlet.propose(table.world, target.getX(), target.getZ());
        ItemStack map = ItemMap.setupNewMap(table.world, target.getX(), target.getZ(), (byte) 2, true, true);
        ItemMap.renderBiomePreviewMap(table.world, map);
        MapData.addTargetDecoration(map, target, "necrocraft_goblin_wilds", MapDecoration.Type.TARGET_X);
        return map.setTranslatableName(KEY + "map.ravine.name");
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

    static void touchRunes(EntityPlayer player, net.minecraft.entity.Entity stone) {
        if (player instanceof net.minecraft.entity.player.EntityPlayerMP) {
            RunePortals.open((net.minecraft.entity.player.EntityPlayerMP) player, stone);
            return;
        }
        if (!player.world.isRemote) touchRunes(player);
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
