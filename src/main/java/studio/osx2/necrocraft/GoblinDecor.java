package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The blocks of the goblin camp, modelled in Blockbench (docs/art/goblin_camp.js), and the item that stands any of
 * their furnishings up again. All of it can be broken, carried home and put down.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinDecor {
    /** A bed of sharpened stakes: whoever is no goblin gets hurt wading through. */
    public static final Block SPIKES = new Stakes("goblin_spikes", 1);
    public static final Block PIKE = new Pike();
    /** The sharpened head of a palisade log. */
    public static final Block STAKE = new Stakes("goblin_stake", 0);
    public static final Block ROOM_TORCH = new GoblinTorch();
    public static final Item PROP = new ItemGoblinProp();
    public static final Item RAVINE_MAP_DRAFT = new Item()
            .setRegistryName(NecroCraft.ID, "ravine_map_draft")
            .setUnlocalizedName(NecroCraft.ID + ".ravine_map_draft")
            .setCreativeTab(CreativeTabs.MISC).setMaxStackSize(16);

    private static final Block[] BLOCKS = {SPIKES, PIKE, STAKE, ROOM_TORCH};

    private GoblinDecor() {}

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) { event.getRegistry().registerAll(BLOCKS); }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(PROP, RAVINE_MAP_DRAFT);
        for (Block block : BLOCKS) event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        @SubscribeEvent
        public static void register(ModelRegistryEvent event) {
            ModelLoader.setCustomModelResourceLocation(RAVINE_MAP_DRAFT, 0,
                    new net.minecraft.client.renderer.block.model.ModelResourceLocation(RAVINE_MAP_DRAFT.getRegistryName(), "inventory"));
            for (Block block : BLOCKS)
                ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), 0,
                        new net.minecraft.client.renderer.block.model.ModelResourceLocation(block.getRegistryName(), "inventory"));
            for (int kind = 0; kind < EntityGoblinProp.KINDS.length; kind++)
                ModelLoader.setCustomModelResourceLocation(PROP, kind, new net.minecraft.client.renderer.block.model.ModelResourceLocation(
                        NecroCraft.ID + ":goblin_prop_" + EntityGoblinProp.KINDS[kind], "inventory"));
        }
    }

    /** A small iron-bracket torch for goblin rooms, with vanilla attachment and drops. */
    private static final class GoblinTorch extends BlockTorch {
        GoblinTorch() {
            setRegistryName(NecroCraft.ID, "goblin_room_torch");
            setUnlocalizedName(NecroCraft.ID + ".goblin_room_torch");
            setLightLevel(14F / 15F);
            setHardness(0);
            setSoundType(SoundType.WOOD);
            setCreativeTab(CreativeTabs.DECORATIONS);
        }
    }

    private static class Wooden extends Block {
        private final AxisAlignedBB shape;

        Wooden(String name, AxisAlignedBB shape) {
            super(Material.WOOD);
            setRegistryName(NecroCraft.ID, name);
            setUnlocalizedName(NecroCraft.ID + "." + name);
            setHardness(1F);
            setSoundType(SoundType.WOOD);
            setLightOpacity(0);
            setCreativeTab(CreativeTabs.DECORATIONS);
            this.shape = shape;
        }

        @Override public boolean isOpaqueCube(IBlockState state) { return false; }

        @Override public boolean isFullCube(IBlockState state) { return false; }

        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return shape; }

        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
            return BlockFaceShape.UNDEFINED;
        }

        @SideOnly(Side.CLIENT)
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    }

    private static final class Stakes extends Wooden {
        private final float harm;

        Stakes(String name, float harm) {
            super(name, harm > 0 ? new AxisAlignedBB(0, 0, 0, 1, .75, 1) : new AxisAlignedBB(.12, 0, .12, .88, 1, .88));
            this.harm = harm;
        }

        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return harm > 0 ? NULL_AABB : getBoundingBox(state, world, pos);
        }

        @Override public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
            if (harm <= 0 || !(entity instanceof EntityLivingBase) || entity instanceof EntityGoblin) return;
            entity.motionX *= .5;
            entity.motionZ *= .5;
            if (!world.isRemote) entity.attackEntityFrom(DamageSource.CACTUS, harm);
        }
    }

    private static final class Pike extends Wooden {
        Pike() {
            super("goblin_pike", new AxisAlignedBB(.2, 0, .2, .8, 1.6, .8));
            setDefaultState(blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH));
        }

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, new IProperty[]{BlockHorizontal.FACING}); }

        @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta)); }

        @Override public int getMetaFromState(IBlockState state) { return state.getValue(BlockHorizontal.FACING).getHorizontalIndex(); }

        @Override public IBlockState withRotation(IBlockState state, Rotation rotation) {
            return state.withProperty(BlockHorizontal.FACING, rotation.rotate(state.getValue(BlockHorizontal.FACING)));
        }

        /** The skull looks at whoever puts it down. */
        @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta,
                EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
        }
    }
}
