package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Original masonry step, two-faced sign and escape latches for the v7 vestibule. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class SpireVestibuleBlock extends Block {
    static final int HALF=0, SIGN=1, LATCH=5, LAMP=9, CROWN=10;
    private static final PropertyInteger KIND = PropertyInteger.create("kind",0,15);
    static final SpireVestibuleBlock BLOCK = new SpireVestibuleBlock();
    private static final AxisAlignedBB STEP = new AxisAlignedBB(0,0,0,1,.5,1);
    private static final AxisAlignedBB SHADE = new AxisAlignedBB(.20,.03,.20,.80,.99,.80);

    private SpireVestibuleBlock(){
        super(Material.ROCK);
        setRegistryName(NecroCraft.ID,"spire_vestibule");
        setUnlocalizedName("necrocraft.spire_vestibule");
        setDefaultState(blockState.getBaseState().withProperty(KIND,HALF));
        setBlockUnbreakable();
        setResistance(6000000F);
        setSoundType(SoundType.STONE);
        setLightOpacity(0);
    }

    static IBlockState state(int kind){return BLOCK.getStateFromMeta(kind);}
    static IBlockState facing(int kind,EnumFacing side){return state(kind+side.getHorizontalIndex());}
    @Override protected BlockStateContainer createBlockState(){return new BlockStateContainer(this,KIND);}
    @Override public IBlockState getStateFromMeta(int kind){return getDefaultState().withProperty(KIND,kind&15);}
    @Override public int getMetaFromState(IBlockState state){return state.getValue(KIND);}
    @Override public boolean isOpaqueCube(IBlockState state){return false;}
    @Override public boolean isFullCube(IBlockState state){return false;}
    @Override public BlockRenderLayer getBlockLayer(){return BlockRenderLayer.CUTOUT;}
    @Override public int quantityDropped(Random r){return 0;}

    @Override public AxisAlignedBB getBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos){
        int kind=getMetaFromState(state);
        if(kind==HALF)return STEP;
        if(kind==LAMP||kind>=14)return SHADE;
        boolean plaque=kind<LATCH;
        EnumFacing side=EnumFacing.getHorizontal(kind-(plaque?SIGN:kind<LAMP?LATCH:CROWN));
        double near=plaque?.40:.76,far=plaque?.60:1,low=plaque?.16:.20,high=plaque?.96:.80;
        switch(side){
            case SOUTH: return new AxisAlignedBB(.09,low,1-far,.91,high,1-near);
            case WEST: return new AxisAlignedBB(near,low,.09,far,high,.91);
            case EAST: return new AxisAlignedBB(1-far,low,.09,1-near,high,.91);
            default: return new AxisAlignedBB(.09,low,near,.91,high,far);
        }
    }

    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos){
        return getMetaFromState(state)==HALF?STEP:NULL_AABB;
    }

    @Override public int getLightValue(IBlockState state,IBlockAccess world,BlockPos pos){
        int kind=getMetaFromState(state);
        return kind==LAMP?14:kind==HALF?0:kind>=CROWN&&kind<14?8:5;
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e){e.getRegistry().register(BLOCK);}
}
