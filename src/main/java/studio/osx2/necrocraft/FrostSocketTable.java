package studio.osx2.necrocraft;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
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
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class FrostSocketTable extends Block {
    public static final FrostSocketTable BLOCK=new FrostSocketTable();
    public static final Item INSERT=new Insert();
    public static final Item THORNS_INSERT=new ThornsInsert();
    private static final AxisAlignedBB BODY=new AxisAlignedBB(.035,0,.035,.965,1,.965);
    private FrostSocketTable(){
        super(Material.ROCK);
        setRegistryName(NecroCraft.ID,"rune_socket_table");
        setUnlocalizedName(NecroCraft.ID+".rune_socket_table");
        setCreativeTab(CreativeTabs.DECORATIONS);
        setHardness(2.25F);setResistance(7F);setSoundType(SoundType.STONE);
    }
    @Override public boolean isOpaqueCube(IBlockState state){return false;}
    @Override public boolean isFullCube(IBlockState state){return false;}
    @Override public AxisAlignedBB getBoundingBox(IBlockState state,IBlockAccess access,BlockPos pos){return BODY;}
    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state,IBlockAccess access,BlockPos pos){return BODY;}
    @Override public boolean onBlockActivated(World w,BlockPos pos,IBlockState state,EntityPlayer p,
            EnumHand hand,EnumFacing face,float x,float y,float z){
        if(hand!=EnumHand.MAIN_HAND)return false;
        if(!w.isRemote&&p instanceof EntityPlayerMP){
            EntityPlayerMP user=(EntityPlayerMP)p;
            ItemStack rune=p.getHeldItemMainhand();
            RuneInserts.cancelFor(user);
            if(RuneInserts.eligible(rune)){
                ThornsSocketMenu.cancelFor(user);
                RuneInserts.open(user,pos);
            }
            else if(ThornsSocketStorage.isThorns(rune))ThornsSocketMenu.open(user,pos);
            else {
                ThornsSocketMenu.cancelFor(user);
                if(FrostSocketStorage.isFrost(rune))FrostSocketMenu.open(user,pos);
                else user.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation(
                    "necrocraft.thorns_socket.hold_either"),true);
            }
        }
        return true;
    }
    @SubscribeEvent public static void blocks(RegistryEvent.Register<Block> e){e.getRegistry().register(BLOCK);}
    @SubscribeEvent public static void items(RegistryEvent.Register<Item> e){
        e.getRegistry().register(new ItemBlock(BLOCK).setRegistryName(BLOCK.getRegistryName()));
        e.getRegistry().register(INSERT);
        e.getRegistry().register(THORNS_INSERT);
    }
    private static final class Insert extends Item {
        Insert(){
            setRegistryName(NecroCraft.ID,"frost_triad_insert");
            setUnlocalizedName(NecroCraft.ID+".frost_triad_insert");
            setCreativeTab(CreativeTabs.MATERIALS);
            setMaxStackSize(16);
        }
        @SideOnly(Side.CLIENT)
        @Override public void addInformation(ItemStack stack,World w,List<String> tool,ITooltipFlag flag){
            tool.add(I18n.format("necrocraft.frost_socket.insert_hint"));
            tool.add(I18n.format("necrocraft.frost_socket.recipe"));
        }
    }
    private static final class ThornsInsert extends Item {
        ThornsInsert(){
            setRegistryName(NecroCraft.ID,"thorns_radius_insert");
            setUnlocalizedName(NecroCraft.ID+".thorns_radius_insert");
            setCreativeTab(CreativeTabs.MATERIALS);
            setMaxStackSize(16);
        }
        @SideOnly(Side.CLIENT)
        @Override public void addInformation(ItemStack stack,World w,List<String> tool,ITooltipFlag flag){
            tool.add(I18n.format("necrocraft.thorns_socket.insert_hint"));
            tool.add(I18n.format("necrocraft.thorns_socket.recipe"));
        }
    }
    @Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
    public static final class Models{
        @SubscribeEvent public static void models(ModelRegistryEvent e){
            Item item=Item.getItemFromBlock(BLOCK);
            ModelLoader.setCustomModelResourceLocation(item,0,new ModelResourceLocation(item.getRegistryName(),"inventory"));
            ModelLoader.setCustomModelResourceLocation(INSERT,0,new ModelResourceLocation(INSERT.getRegistryName(),"inventory"));
            ModelLoader.setCustomModelResourceLocation(THORNS_INSERT,0,new ModelResourceLocation(THORNS_INSERT.getRegistryName(),"inventory"));
        }
    }
}
