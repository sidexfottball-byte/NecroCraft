package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinRig extends Block {
    // Metadata order is permanent: worlds and inventory use it directly.
    enum Kind implements IStringSerializable {
        STRAIGHT, RISE, FALL, TEE, BRIDLE, SHOE, CROSSHEAD, TACKLE, CRADLE, HOIST_SHOE;
        @Override public String getName(){return name().toLowerCase(java.util.Locale.ROOT);}
    }
    static final PropertyEnum<Kind> KIND=PropertyEnum.create("kind",Kind.class);
    static final GoblinRig BLOCK=new GoblinRig();
    private static final AxisAlignedBB MID=new AxisAlignedBB(0,.22,.21,1,.78,.79);
    private static final AxisAlignedBB MECHANISM=new AxisAlignedBB(.12,.08,.12,.88,.92,.88);
    private GoblinRig(){
        super(Material.IRON);
        setRegistryName(NecroCraft.ID,"goblin_rig");
        setUnlocalizedName(NecroCraft.ID+".goblin_rig");
        setHardness(2);setResistance(6);setLightOpacity(0);setSoundType(SoundType.METAL);
        setCreativeTab(CreativeTabs.DECORATIONS);
        setDefaultState(blockState.getBaseState().withProperty(KIND,Kind.STRAIGHT));
    }
    static IBlockState part(Kind k){return BLOCK.getDefaultState().withProperty(KIND,k);}
    private static Kind kind(int meta){return meta>=0&&meta<Kind.values().length?Kind.values()[meta]:Kind.STRAIGHT;}
    @Override protected BlockStateContainer createBlockState(){return new BlockStateContainer(this,KIND);}
    @Override public IBlockState getStateFromMeta(int m){return getDefaultState().withProperty(KIND,kind(m));}
    @Override public int getMetaFromState(IBlockState s){return s.getValue(KIND).ordinal();}
    @Override public int damageDropped(IBlockState s){return getMetaFromState(s);}
    private static boolean solidShoe(Kind k){return k==Kind.SHOE||k==Kind.HOIST_SHOE;}
    @Override public boolean isFullCube(IBlockState s){return solidShoe(s.getValue(KIND));}
    @Override public boolean isOpaqueCube(IBlockState s){return solidShoe(s.getValue(KIND));}
    @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){
        Kind k=s.getValue(KIND);
        if(solidShoe(k))return FULL_BLOCK_AABB;
        if(k==Kind.RISE||k==Kind.FALL)return new AxisAlignedBB(0,.25,.24,1,1.5,.76);
        return k.ordinal()<Kind.CROSSHEAD.ordinal()?MID:MECHANISM;
    }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){
        Kind k=s.getValue(KIND);
        return solidShoe(k)?FULL_BLOCK_AABB:k==Kind.CRADLE?new AxisAlignedBB(.12,.04,.12,.88,.63,.88):NULL_AABB;
    }
    @Override public void getSubBlocks(CreativeTabs tab,NonNullList<ItemStack> out){
        for(Kind k:Kind.values())out.add(new ItemStack(this,1,k.ordinal()));
    }
    @SubscribeEvent public static void blocks(RegistryEvent.Register<Block> e){e.getRegistry().register(BLOCK);}
    @SubscribeEvent public static void items(RegistryEvent.Register<Item> e){
        ItemBlock i=new ItemBlock(BLOCK){
            @Override public int getMetadata(int damage){return kind(damage).ordinal();}
            @Override public String getUnlocalizedName(ItemStack stack){return super.getUnlocalizedName()+"."+kind(stack.getMetadata()).getName();}
        };
        i.setHasSubtypes(true);
        e.getRegistry().register(i.setRegistryName(BLOCK.getRegistryName()));
    }
    @Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
    public static final class Art {
        @SubscribeEvent public static void models(ModelRegistryEvent e){
            Item i=Item.getItemFromBlock(BLOCK);
            for(Kind k:Kind.values())
                ModelLoader.setCustomModelResourceLocation(i,k.ordinal(),new ModelResourceLocation(NecroCraft.ID+":goblin_rig_"+k.getName(),"inventory"));
        }
    }
}
