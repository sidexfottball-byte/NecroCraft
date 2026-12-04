package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class SwampBlocks {
    static final Block LOG=setup(new Log(),"mangrove_log",2,"axe");
    static final Block PLANKS=setup(new Solid(Material.WOOD,SoundType.WOOD),"mangrove_planks",2,"axe");
    static final Block ROOTS=setup(new OpenBlock(Material.WOOD,true),"mangrove_roots",1,"axe");
    static final Block MUDDY_ROOTS=setup(new Solid(Material.GROUND,SoundType.GROUND),"muddy_mangrove_roots",.7F,"shovel");
    static final Block MUD=setup(new Solid(Material.GROUND,SoundType.GROUND),"swamp_mud",.5F,"shovel");
    static final Block LEAVES=setup(new OpenBlock(Material.LEAVES,false),"mangrove_leaves",.2F,"shears");
    private static final Block[] BLOCKS={LOG,PLANKS,ROOTS,MUDDY_ROOTS,MUD,LEAVES};

    private static Block setup(Block block,String name,float hardness,String tool) {
        block.setRegistryName(NecroCraft.ID,name).setUnlocalizedName(NecroCraft.ID+"."+name)
                .setCreativeTab(CreativeTabs.BUILDING_BLOCKS).setHardness(hardness);
        block.setHarvestLevel(tool,0);
        return block;
    }

    static IBlockState log(EnumFacing.Axis axis) {return LOG.getDefaultState().withProperty(BlockRotatedPillar.AXIS,axis);}
    static boolean soil(Block block) {return block==net.minecraft.init.Blocks.DIRT || block==net.minecraft.init.Blocks.GRASS || block==MUD;}

    @SubscribeEvent public static void registerBlocks(RegistryEvent.Register<Block> e) {e.getRegistry().registerAll(BLOCKS);}
    @SubscribeEvent public static void registerItems(RegistryEvent.Register<Item> e) {
        for(Block block:BLOCKS) e.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
    }

    @Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelRegistryEvent e) {
            for(Block block:BLOCKS) ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block),0,
                    new ModelResourceLocation(block.getRegistryName(),"inventory"));
        }
    }

    private static final class Log extends BlockRotatedPillar {
        Log() {super(Material.WOOD);setSoundType(SoundType.WOOD);}
        @Override public boolean isWood(IBlockAccess world,BlockPos pos) {return true;}
        @Override public int damageDropped(IBlockState state) {return 0;}
    }

    private static final class Solid extends Block {
        Solid(Material material,SoundType sound) {super(material);setSoundType(sound);}
    }

    private static final class OpenBlock extends Block {
        private static final AxisAlignedBB STEM=new AxisAlignedBB(.25,0,.25,.75,1,.75);
        private final boolean roots;
        OpenBlock(Material material,boolean roots) {
            super(material);this.roots=roots;setLightOpacity(roots?0:1);setSoundType(roots?SoundType.WOOD:SoundType.PLANT);
        }
        @Override public boolean isOpaqueCube(IBlockState state) {return false;}
        @Override public boolean isFullCube(IBlockState state) {return false;}
        @Override public boolean isLeaves(IBlockState state,IBlockAccess world,BlockPos pos) {return !roots;}
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world,IBlockState state,BlockPos pos,EnumFacing face) {
            return BlockFaceShape.UNDEFINED;
        }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {
            return roots?STEM:FULL_BLOCK_AABB;
        }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() {return BlockRenderLayer.CUTOUT_MIPPED;}
    }
}
