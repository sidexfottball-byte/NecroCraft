package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Original mechanisms installed by the Spire generator; no recipes or block drops. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpirePropBlock extends Block {
    private static final PropertyInteger KIND = PropertyInteger.create("kind", 0, 15);
    public static final SpirePropBlock BLOCK = new SpirePropBlock();
    private static final ItemBlock ITEM = (ItemBlock) new ItemBlock(BLOCK).setRegistryName(BLOCK.getRegistryName());
    private static final AxisAlignedBB MAIN = new AxisAlignedBB(.0625, 0, .0625, .9375, .9375, .9375);
    private static final AxisAlignedBB PLATE = new AxisAlignedBB(.0625, 0, .0625, .9375, .14, .9375);

    private SpirePropBlock() {
        super(Material.ROCK);
        setRegistryName(NecroCraft.ID, "spire_prop");
        setUnlocalizedName("necrocraft.spire_prop");
        setDefaultState(blockState.getBaseState().withProperty(KIND, 0));
        setBlockUnbreakable();
        setResistance(6000000F);
        setSoundType(SoundType.METAL);
        setLightOpacity(0);
    }

    public static IBlockState state(int meta) {
        return BLOCK.getStateFromMeta(meta);
    }

    @Override protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, KIND);
    }
    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(KIND, meta & 15);
    }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(KIND); }
    @Override public int quantityDropped(Random random) { return 0; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public boolean canRenderInLayer(IBlockState state,BlockRenderLayer layer) {
        return layer==(getMetaFromState(state)>=14?BlockRenderLayer.TRANSLUCENT:BlockRenderLayer.CUTOUT);
    }
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        int kind = getMetaFromState(state);
        return kind == 10 || kind == 11 ? PLATE : MAIN;
    }
    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return getMetaFromState(state) >= 14 ? NULL_AABB : getBoundingBox(state, world, pos);
    }
    @Override public boolean canCollideCheck(IBlockState state, boolean hitIfLiquid) {
        return getMetaFromState(state) < 14;
    }
    @Override public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        int kind = getMetaFromState(state);
        return kind >= 14 || kind == 11 ? 13 : kind == 10 || kind == 8 ? 0 : 7;
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e) {
        e.getRegistry().register(BLOCK);
    }
    @SubscribeEvent public static void registerItem(RegistryEvent.Register<Item> e) {
        e.getRegistry().register(ITEM);
    }
    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void registerModel(ModelRegistryEvent e) {
            net.minecraftforge.client.model.ModelLoader.setCustomModelResourceLocation(ITEM, 0,
                new net.minecraft.client.renderer.block.model.ModelResourceLocation(BLOCK.getRegistryName(), "inventory"));
        }
    }
}
