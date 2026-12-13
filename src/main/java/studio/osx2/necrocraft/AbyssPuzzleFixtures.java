package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class AbyssPuzzleFixtures {
    private static final PropertyInteger KIND=PropertyInteger.create("kind",0,10);
    /** 0 lies on the floor; 1 and 2 hang under an arch whose lintel runs east-west or north-south. */
    private static final PropertyInteger HUNG=PropertyInteger.create("hung",0,2);
    static final Block SOURCE=new Optic("abyss_beam_source",true);
    static final Block MIRROR=new Optic("abyss_mirror_pedestal",false);
    static final Block RECEIVER=new Optic("abyss_beam_receiver",false);
    static final Block RUNE=new RunePlate();

    private AbyssPuzzleFixtures() {}

    @SubscribeEvent public static void register(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(SOURCE,MIRROR,RECEIVER,RUNE);
    }

    static void registerTile() {GameRegistry.registerTileEntity(Beam.class,SOURCE.getRegistryName());}

    static IBlockState optic(Block block,EnumFacing facing) {
        return block.getDefaultState().withProperty(BlockHorizontal.FACING,facing);
    }

    static IBlockState rune(int kind) {return RUNE.getDefaultState().withProperty(KIND,kind);}

    static boolean interactive(Block block) {return block==MIRROR || block==RUNE;}

    static final class Trace {
        final List<BlockPos> corners;
        final BlockPos receiver;
        final int turns;
        Trace(List<BlockPos> corners,BlockPos receiver,int turns) {
            this.corners=corners; this.receiver=receiver; this.turns=turns;
        }
    }

    static Trace trace(World world,BlockPos start,EnumFacing dir) {
        return trace(start,dir,pos->world.isBlockLoaded(pos,false)?world.getBlockState(pos):null);
    }

    static Trace trace(BlockPos start,EnumFacing dir,Function<BlockPos,IBlockState> stateAt) {
        List<BlockPos> corners=new ArrayList<>(5);
        corners.add(start);
        BlockPos at=start;
        int turns=0;
        for (int step=0;step<120;step++) {
            BlockPos next=at.offset(dir);
            IBlockState state=stateAt.apply(next);
            if (state==null) break;
            at=next;
            if (state.getBlock()==MIRROR) {
                EnumFacing route=reflect(state.getValue(BlockHorizontal.FACING),dir);
                if (route==null || turns>=12 || corners.contains(at)) break;
                corners.add(at);
                dir=route;
                turns++;
            } else if (state.getBlock()==RECEIVER) {
                corners.add(at);
                return new Trace(corners,state.getValue(BlockHorizontal.FACING)==dir.getOpposite()?at:null,turns);
            } else if (state.getMaterial().blocksMovement()) break;
        }
        if (!corners.get(corners.size()-1).equals(at)) corners.add(at);
        return new Trace(corners,null,turns);
    }

    static EnumFacing reflect(EnumFacing facing,EnumFacing travel) {
        EnumFacing entry=travel.getOpposite();
        if (entry==facing) return facing.rotateY();
        if (entry==facing.rotateY()) return facing;
        return null;
    }

    public static final class Beam extends TileEntity {
        private List<BlockPos> corners=Collections.emptyList();
        private long updated=Long.MIN_VALUE;

        public List<BlockPos> corners() {
            if (world!=null && world.getTotalWorldTime()!=updated) {
                updated=world.getTotalWorldTime();
                IBlockState state=world.getBlockState(pos);
                corners=state.getBlock()==SOURCE?trace(world,pos,state.getValue(BlockHorizontal.FACING)).corners:
                        Collections.emptyList();
            }
            return corners;
        }

        @Override public AxisAlignedBB getRenderBoundingBox() {return new AxisAlignedBB(pos).grow(38,1,38);}
        @Override public double getMaxRenderDistanceSquared() {return 80*80;}
    }

    private static final class Optic extends BlockHorizontal {
        private static final AxisAlignedBB BODY=new AxisAlignedBB(.06,0,.06,.94,.91,.94);
        private final boolean beam;

        Optic(String name,boolean beam) {
            super(Material.ROCK);
            this.beam=beam;
            setRegistryName(NecroCraft.ID,name);
            setUnlocalizedName(NecroCraft.ID+"."+name);
            setBlockUnbreakable();
            setLightOpacity(0);
            setDefaultState(blockState.getBaseState().withProperty(FACING,EnumFacing.NORTH).withProperty(LairDecor.LIT,false));
        }
        @Override protected BlockStateContainer createBlockState() {return new BlockStateContainer(this,FACING,LairDecor.LIT);}
        @Override public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(FACING,EnumFacing.getHorizontal(meta&3)).withProperty(LairDecor.LIT,(meta&4)!=0);
        }
        @Override public int getMetaFromState(IBlockState state) {
            return state.getValue(FACING).getHorizontalIndex()|(state.getValue(LairDecor.LIT)?4:0);
        }
        @Override public boolean isFullCube(IBlockState state) {return false;}
        @Override public boolean isOpaqueCube(IBlockState state) {return false;}
        @Override public AxisAlignedBB getBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {return BODY;}
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {return BODY;}
        @Override public int getLightValue(IBlockState state,IBlockAccess world,BlockPos pos) {
            return beam?8:state.getValue(LairDecor.LIT)?11:this==MIRROR?3:4;
        }
        @Override public boolean hasTileEntity(IBlockState state) {return beam;}
        @Override public TileEntity createTileEntity(World world,IBlockState state) {return beam?new Beam():null;}
        @Override public boolean onBlockActivated(World world,BlockPos pos,IBlockState state,EntityPlayer player,EnumHand hand,
                                                   EnumFacing side,float x,float y,float z) {return this==MIRROR;}
    }

    private static final class RunePlate extends Block {
        private static final AxisAlignedBB PLATE=new AxisAlignedBB(.06,0,.06,.94,.10,.94);
        private static final AxisAlignedBB HUNG_X=new AxisAlignedBB(.06,.06,.38,.94,.94,.62), HUNG_Z=new AxisAlignedBB(.38,.06,.06,.62,.94,.94);
        RunePlate() {
            super(Material.ROCK);
            setRegistryName(NecroCraft.ID,"abyss_rune_plate");
            setUnlocalizedName(NecroCraft.ID+".abyss_rune_plate");
            setBlockUnbreakable();
            setLightOpacity(0);
            setDefaultState(blockState.getBaseState().withProperty(KIND,0).withProperty(HUNG,0));
        }
        @Override protected BlockStateContainer createBlockState() {return new BlockStateContainer(this,KIND,HUNG);}
        /** A plate with nothing under it and stone over it is a tablet hung from that stone. */
        @Override public IBlockState getActualState(IBlockState state,IBlockAccess world,BlockPos pos) {
            if (!world.isAirBlock(pos.down()) || !world.getBlockState(pos.up()).getMaterial().blocksMovement())
                return state.withProperty(HUNG,0);
            boolean northSouth=world.getBlockState(pos.up().north()).getMaterial().blocksMovement()
                    || world.getBlockState(pos.up().south()).getMaterial().blocksMovement();
            return state.withProperty(HUNG,northSouth?2:1);
        }
        @Override public IBlockState getStateFromMeta(int meta) {return rune(Math.min(10,meta&15));}
        @Override public int getMetaFromState(IBlockState state) {return state.getValue(KIND);}
        @Override public int getLightValue(IBlockState state,IBlockAccess world,BlockPos pos) {
            int kind=state.getValue(KIND);
            if (kind>=4 && kind<=6) return 11;
            if (kind==10) return 8;
            if (kind>=1 && kind<=3) return 6;
            return kind>=7 && kind<=9?4:0;
        }
        @Override public boolean isFullCube(IBlockState state) {return false;}
        @Override public boolean isOpaqueCube(IBlockState state) {return false;}
        @Override public boolean isPassable(IBlockAccess world,BlockPos pos) {return true;}
        @Override public AxisAlignedBB getBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {
            int hung=getActualState(state,world,pos).getValue(HUNG);
            return hung==0?PLATE:hung==1?HUNG_X:HUNG_Z;
        }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {return NULL_AABB;}
        @Override public boolean onBlockActivated(World world,BlockPos pos,IBlockState state,EntityPlayer player,EnumHand hand,
                                                   EnumFacing side,float x,float y,float z) {return true;}
    }
}
