package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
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

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class WorkshopBlocks {
    static final PropertyBool LIT=PropertyBool.create("lit");
    static final Block STONE=new Surface("workshop_ashlar",Material.ROCK,SoundType.STONE,1.8F,"pickaxe");
    static final Block MOSS=new Surface("workshop_mossy_ashlar",Material.ROCK,SoundType.STONE,1.8F,"pickaxe");
    static final Block WOOD=new Surface("workshop_walnut",Material.WOOD,SoundType.WOOD,2F,"axe");
    static final Block LANTERN=new Lantern();
    private static final Block[] BLOCKS={STONE,MOSS,WOOD,LANTERN};

    private WorkshopBlocks() {}

    static boolean holdsLantern(EntityPlayer player) {
        Item lamp=Item.getItemFromBlock(LANTERN);
        return player.getHeldItemMainhand().getItem()==lamp || player.getHeldItemOffhand().getItem()==lamp;
    }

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

    private static class Surface extends Block {
        Surface(String id,Material material,SoundType sound,float hardness,String tool) {
            super(material);
            setRegistryName(NecroCraft.ID,id);setUnlocalizedName(NecroCraft.ID+"."+id);
            setCreativeTab(CreativeTabs.BUILDING_BLOCKS);setSoundType(sound);setHardness(hardness);setHarvestLevel(tool,0);
        }
    }

    private static final class Lantern extends Surface {
        private static final AxisAlignedBB BOUNDS=new AxisAlignedBB(.25,0,.25,.75,.875,.75);
        Lantern() {
            super("workshop_lantern",Material.IRON,SoundType.METAL,1F,"pickaxe");
            setDefaultState(blockState.getBaseState().withProperty(LIT,true));
            setLightOpacity(0);
        }
        @Override protected BlockStateContainer createBlockState() {return new BlockStateContainer(this,LIT);}
        @Override public IBlockState getStateFromMeta(int meta) {return getDefaultState().withProperty(LIT,(meta&1)==0);}
        @Override public int getMetaFromState(IBlockState state) {return state.getValue(LIT)?0:1;}
        @Override public int getLightValue(IBlockState state) {return state.getValue(LIT)?14:0;}
        @Override public int getLightValue(IBlockState state,IBlockAccess world,BlockPos pos) {return getLightValue(state);}
        @Override public boolean isOpaqueCube(IBlockState state) {return false;}
        @Override public boolean isFullCube(IBlockState state) {return false;}
        @Override public AxisAlignedBB getBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {return BOUNDS;}
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world,IBlockState state,BlockPos pos,EnumFacing face) {
            return BlockFaceShape.UNDEFINED;
        }
        @Override public boolean onBlockActivated(World world,BlockPos pos,IBlockState state,EntityPlayer player,
                EnumHand hand,EnumFacing side,float x,float y,float z) {
            if(player.isSneaking() || hand!=EnumHand.MAIN_HAND) return false;
            if(!world.isRemote) world.setBlockState(pos,state.cycleProperty(LIT),3);
            return true;
        }
    }
}
