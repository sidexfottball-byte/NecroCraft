package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Hanging iron links, separate from railings; they do not obstruct walkways. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinChain extends BlockRotatedPillar {
    static final PropertyBool HOIST=PropertyBool.create("hoist");
    static final GoblinChain BLOCK=new GoblinChain();
    private static final AxisAlignedBB Y=new AxisAlignedBB(.3125,0,.3125,.6875,1,.6875);
    private static final AxisAlignedBB X=new AxisAlignedBB(0,.3125,.3125,1,.6875,.6875);
    private static final AxisAlignedBB Z=new AxisAlignedBB(.3125,.3125,0,.6875,.6875,1);
    private GoblinChain(){
        super(Material.IRON);
        setDefaultState(blockState.getBaseState().withProperty(AXIS,EnumFacing.Axis.Y).withProperty(HOIST,false));
        setRegistryName(NecroCraft.ID,"goblin_chain");
        setUnlocalizedName(NecroCraft.ID+".goblin_chain");
        setHardness(2);setResistance(6);setSoundType(SoundType.METAL);setLightOpacity(0);
    }
    static IBlockState axis(EnumFacing.Axis axis){return BLOCK.getDefaultState().withProperty(AXIS,axis);}
    static IBlockState hoist(){return axis(EnumFacing.Axis.Y).withProperty(HOIST,true);}
    @Override protected BlockStateContainer createBlockState(){return new BlockStateContainer(this,AXIS,HOIST);}
    @Override public IBlockState getStateFromMeta(int meta){
        return super.getStateFromMeta(meta).withProperty(HOIST,(meta&1)!=0);
    }
    @Override public int getMetaFromState(IBlockState state){
        return super.getMetaFromState(state)|(state.getValue(HOIST)?1:0);
    }
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e){e.getRegistry().register(BLOCK);}
    @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){
        switch(s.getValue(AXIS)){case X:return X;case Z:return Z;default:return Y;}
    }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){return NULL_AABB;}
    @Override public boolean isFullCube(IBlockState s){return false;}
    @Override public boolean isOpaqueCube(IBlockState s){return false;}
    @Override public net.minecraft.item.Item getItemDropped(IBlockState s,java.util.Random r,int fortune){
        return net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.IRON_BARS);
    }
    @Override public net.minecraft.item.ItemStack getItem(World w,BlockPos p,IBlockState s){
        return new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.IRON_BARS);
    }
    @SideOnly(Side.CLIENT)
    @Override public BlockRenderLayer getBlockLayer(){return BlockRenderLayer.CUTOUT;}
}
