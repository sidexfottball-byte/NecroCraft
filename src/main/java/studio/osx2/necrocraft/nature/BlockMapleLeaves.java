package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Maple leaves: the deep red of a Japanese maple and the orange of a New England sugar maple in autumn. */
public class BlockMapleLeaves extends BlockLeaves {
    public enum Color implements IStringSerializable {
        RED, ORANGE;
        static final String[] NAMES = {"red", "orange"};
        @Override public String getName() { return NAMES[ordinal()]; }
    }

    public static final PropertyEnum<Color> COLOR = PropertyEnum.create("color", Color.class);

    BlockMapleLeaves() {
        leavesFancy = true;
        setDefaultState(blockState.getBaseState().withProperty(COLOR, Color.RED)
                .withProperty(CHECK_DECAY, true).withProperty(DECAYABLE, true));
    }

    /** The state a tree generator places: decays when its log is gone. */
    public IBlockState natural(Color color) {
        return getDefaultState().withProperty(COLOR, color).withProperty(CHECK_DECAY, false);
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, COLOR, DECAYABLE, CHECK_DECAY); }

    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(COLOR, Color.values()[meta & 1])
                .withProperty(DECAYABLE, (meta & 4) == 0).withProperty(CHECK_DECAY, (meta & 8) != 0);
    }

    @Override public int getMetaFromState(IBlockState state) {
        int m = state.getValue(COLOR).ordinal();
        if (!state.getValue(DECAYABLE)) m |= 4;
        if (state.getValue(CHECK_DECAY)) m |= 8;
        return m;
    }

    /** A player places leaves that never decay. */
    @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hx, float hy, float hz, int meta,
                                                      net.minecraft.entity.EntityLivingBase placer, net.minecraft.util.EnumHand hand) {
        return getStateFromMeta(meta & 1).withProperty(DECAYABLE, false).withProperty(CHECK_DECAY, false);
    }

    @Override public BlockPlanks.EnumType getWoodType(int meta) { return BlockPlanks.EnumType.OAK; }

    @Override public Item getItemDropped(IBlockState state, Random rand, int fortune) { return Item.getItemFromBlock(NatureBlocks.SAPLING); }

    /** The sapling of the same colour. */
    @Override public int damageDropped(IBlockState state) { return state.getValue(COLOR).ordinal(); }

    @Override protected ItemStack getSilkTouchDrop(IBlockState state) { return new ItemStack(this, 1, state.getValue(COLOR).ordinal()); }

    @Override public NonNullList<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return NonNullList.withSize(1, new ItemStack(this, 1, world.getBlockState(pos).getValue(COLOR).ordinal()));
    }

    @Override public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity te, ItemStack stack) {
        if (!world.isRemote && stack.getItem() == net.minecraft.init.Items.SHEARS) player.addStat(StatList.getBlockStats(this));
        else super.harvestBlock(world, player, pos, state, te, stack);
    }

    @Override public void getSubBlocks(CreativeTabs tab, NonNullList<ItemStack> items) {
        for (Color c : Color.values()) items.add(new ItemStack(this, 1, c.ordinal()));
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }

    @SideOnly(Side.CLIENT)
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT_MIPPED; }

    @SideOnly(Side.CLIENT)
    @Override public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        IBlockState other = world.getBlockState(pos.offset(side));
        return !other.doesSideBlockRendering(world, pos.offset(side), side.getOpposite());
    }
}
