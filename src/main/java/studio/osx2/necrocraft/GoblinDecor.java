package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Rotation;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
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
    public static final Item TURRET = new ItemGoblinTurret();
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
        event.getRegistry().registerAll(PROP, TURRET, RAVINE_MAP_DRAFT);
        for (Block block : BLOCKS) event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        public static final net.minecraft.client.renderer.block.model.ModelResourceLocation RACK_STEAK =
                new net.minecraft.client.renderer.block.model.ModelResourceLocation(NecroCraft.ID + ":goblin_rack_steak", "inventory");
        public static final net.minecraft.client.renderer.block.model.ModelResourceLocation RACK_HOOK =
                new net.minecraft.client.renderer.block.model.ModelResourceLocation(NecroCraft.ID + ":goblin_rack_hook", "inventory");
        @SubscribeEvent
        public static void register(ModelRegistryEvent event) {
            ModelLoader.setCustomModelResourceLocation(TURRET, 0,
                    new net.minecraft.client.renderer.block.model.ModelResourceLocation(TURRET.getRegistryName(), "inventory"));
            ModelLoader.setCustomModelResourceLocation(RAVINE_MAP_DRAFT, 0,
                    new net.minecraft.client.renderer.block.model.ModelResourceLocation(RAVINE_MAP_DRAFT.getRegistryName(), "inventory"));
            ModelLoader.setCustomModelResourceLocation(GoblinDomesticProps.RATION,0,
                    new net.minecraft.client.renderer.block.model.ModelResourceLocation(GoblinDomesticProps.RATION.getRegistryName(),"inventory"));
            ModelLoader.registerItemVariants(GoblinDomesticProps.RATION,RACK_STEAK,RACK_HOOK);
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
        private static final PropertyBool ADJUSTED=PropertyBool.create("adjusted");
        private final float harm;

        Stakes(String name, float harm) {
            super(name, harm > 0 ? new AxisAlignedBB(0, 0, 0, 1, .75, 1) : new AxisAlignedBB(.12, 0, .12, .88, 1, .88));
            this.harm = harm;
            setDefaultState(blockState.getBaseState().withProperty(ADJUSTED,false));
        }

        @Override protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this,ADJUSTED);
        }

        @Override public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(ADJUSTED,(meta&1)!=0);
        }

        @Override public int getMetaFromState(IBlockState state) { return state.getValue(ADJUSTED)?1:0; }

        @Override public AxisAlignedBB getBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {
            return harm>0 && state.getValue(ADJUSTED) ? new AxisAlignedBB(0,0,0,1,.21,1)
                    : super.getBoundingBox(state,world,pos);
        }

        @Override public float getBlockHardness(IBlockState state,World world,BlockPos pos) {
            return harm==0 && state.getValue(ADJUSTED) ? 3.2F : super.getBlockHardness(state,world,pos);
        }

        @Override public boolean onBlockActivated(World world,BlockPos pos,IBlockState state,
                EntityPlayer p,EnumHand hand,EnumFacing face,float x,float y,float z) {
            if(hand!=EnumHand.MAIN_HAND || p.isSpectator()) return false;
            ItemStack held=p.getHeldItem(hand);
            boolean adjusted=state.getValue(ADJUSTED);
            boolean bare=held.isEmpty();
            if(harm>0 ? !(bare && p.isSneaking()) :
                        !(held.getItem()==Items.IRON_INGOT || bare && p.isSneaking())) return false;
            if(world.isRemote) return true;
            if(!world.isBlockModifiable(p,pos) || !p.canPlayerEdit(pos,face,held)) return true;
            if(harm==0 && (adjusted == !bare)) {
                GoblinFurnishingUses.message(p,adjusted?"stake.already":"stake.hint");
                return true;
            }
            if (!world.setBlockState(pos,state.withProperty(ADJUSTED,!adjusted),3)) return true;
            if(harm==0) {
                if(adjusted) GoblinFurnishingUses.giveOrDrop(p,new ItemStack(Items.IRON_INGOT));
                else held.shrink(1); // The band is material, even in creative.
            }
            world.playSound(null,pos,harm>0?SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE:SoundEvents.BLOCK_ANVIL_PLACE,
                    SoundCategory.BLOCKS,.56F,harm>0?(adjusted?.82F:1.04F):1.23F);
            GoblinFurnishingUses.message(p,harm>0?(adjusted?"spikes.raised":"spikes.folded") :
                    (adjusted?"stake.unbanded":"stake.banded"));
            return true;
        }

        @Override public void getDrops(NonNullList<ItemStack> drops,IBlockAccess world,BlockPos pos,IBlockState state,int fortune) {
            super.getDrops(drops,world,pos,state,fortune);
            if(harm==0 && state.getValue(ADJUSTED)) drops.add(new ItemStack(Items.IRON_INGOT));
        }

        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return harm > 0 ? NULL_AABB : getBoundingBox(state, world, pos);
        }

        @Override public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
            if (harm <= 0 || state.getValue(ADJUSTED) || !(entity instanceof EntityLivingBase) || entity instanceof EntityGoblin) return;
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

        @Override public boolean onBlockActivated(World world,BlockPos pos,IBlockState state,EntityPlayer player,
                EnumHand hand,EnumFacing side,float x,float y,float z) {
            return GoblinTrophyUses.usePike(world,pos,state,player,hand,side);
        }

        /** The skull looks at whoever puts it down. */
        @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta,
                EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
        }
    }
}
