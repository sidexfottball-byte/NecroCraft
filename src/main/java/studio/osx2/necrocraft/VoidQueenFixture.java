package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Encounter props may occupy empty cells only; in the absence of their owner they expire from the chunk tick list. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class VoidQueenFixture {
    private static final FixtureBlock RIB=new FixtureBlock("void_queen_rib",true);
    private static final FixtureBlock STEP=new FixtureBlock("void_queen_step",false);
    private VoidQueenFixture(){}

    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e){e.getRegistry().registerAll(RIB,STEP);}
    static boolean place(WorldServer w,BlockPos pos,boolean rib){
        if(!w.isBlockLoaded(pos)||!w.isAirBlock(pos))return false;
        FixtureBlock block=rib?RIB:STEP;
        if(!w.getEntitiesWithinAABB(EntityLivingBase.class,block.shape.offset(pos),
            e->!(e instanceof EntityPlayer && ((EntityPlayer)e).isSpectator())).isEmpty())return false;
        if(!w.setBlockState(pos,block.getDefaultState(),3))return false;
        w.scheduleUpdate(pos,block,220);
        return true;
    }
    static void clear(WorldServer w,BlockPos pos){
        if(!w.isBlockLoaded(pos))return;
        Block block=w.getBlockState(pos).getBlock();
        if(block==RIB||block==STEP)w.setBlockState(pos,Blocks.AIR.getDefaultState(),3);
    }

    private static final class FixtureBlock extends Block {
        final AxisAlignedBB shape;
        final boolean rib;
        FixtureBlock(String name,boolean rib){
            super(Material.ROCK);
            this.rib=rib;
            shape=rib?new AxisAlignedBB(.12,0,.12,.88,1,.88):FULL_BLOCK_AABB;
            setRegistryName(NecroCraft.ID,name);
            setUnlocalizedName(NecroCraft.ID+"."+name);
            setBlockUnbreakable();
            setResistance(1000);
            setLightLevel(rib?.55f:.4f);
        }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){return shape;}
        @Override public boolean isOpaqueCube(IBlockState s){return false;}
        @Override public boolean isFullCube(IBlockState s){return !rib;}
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w,IBlockState s,BlockPos p,EnumFacing face){
            return rib?BlockFaceShape.UNDEFINED:BlockFaceShape.SOLID;
        }
        @Override public BlockRenderLayer getBlockLayer(){return BlockRenderLayer.CUTOUT;}
        @Override public int quantityDropped(Random rand){return 0;}
        @Override public void updateTick(World w,BlockPos p,IBlockState state,Random rand){
            if(w.getBlockState(p).getBlock()==this)w.setBlockState(p,Blocks.AIR.getDefaultState(),3);
        }
    }
}
