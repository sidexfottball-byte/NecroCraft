package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** A bolted termination beside the tower beam. It remains ornamental, like the chain. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinChainAnchor extends Block {
    static final PropertyDirection POST=PropertyDirection.create("post",f->f==EnumFacing.EAST||f==EnumFacing.WEST||f==EnumFacing.UP);
    static final PropertyBool RISER=PropertyBool.create("riser");
    static final GoblinChainAnchor BLOCK=new GoblinChainAnchor();
    private static final AxisAlignedBB CENTER=new AxisAlignedBB(0,.25,.25,1,.75,.75);
    private static final AxisAlignedBB SHAFT=new AxisAlignedBB(.25,0,.25,.75,1,.75);

    private GoblinChainAnchor(){
        super(Material.IRON);
        setRegistryName(NecroCraft.ID,"goblin_chain_anchor");
        setUnlocalizedName(NecroCraft.ID+".goblin_chain_anchor");
        setHardness(2);setResistance(6);setSoundType(SoundType.METAL);setLightOpacity(0);
        setDefaultState(blockState.getBaseState().withProperty(POST,EnumFacing.EAST).withProperty(RISER,false));
    }
    static IBlockState fitting(EnumFacing post,boolean riser){return BLOCK.getDefaultState().withProperty(POST,post).withProperty(RISER,riser);}
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e){e.getRegistry().register(BLOCK);}
    @Override protected BlockStateContainer createBlockState(){return new BlockStateContainer(this,POST,RISER);}
    @Override public IBlockState getStateFromMeta(int m){
        return fitting((m&3)==2 ? EnumFacing.UP : (m&3)==1 ? EnumFacing.WEST : EnumFacing.EAST,(m&4)!=0);
    }
    @Override public int getMetaFromState(IBlockState s){
        EnumFacing post=s.getValue(POST);
        return (post==EnumFacing.UP?2:post==EnumFacing.WEST?1:0)|(s.getValue(RISER)?4:0);
    }
    @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){
        return s.getValue(POST)==EnumFacing.UP?SHAFT:s.getValue(RISER)?new AxisAlignedBB(0,.25,.25,1,1,.75):CENTER;
    }
    @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){return NULL_AABB;}
    @Override public boolean isFullCube(IBlockState s){return false;}
    @Override public boolean isOpaqueCube(IBlockState s){return false;}
    @Override public Item getItemDropped(IBlockState s,java.util.Random r,int fortune){return Item.getItemFromBlock(Blocks.IRON_BARS);}
}
