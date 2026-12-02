package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class AbyssControls {
    static final Block GENERATOR = new Control("abyss_generator", true);
    static final Block SWITCH = new Control("abyss_wall_switch", false);
    static final Block CABLE = new Cable();
    public static final Item CONNECTOR = new Item().setRegistryName(NecroCraft.ID,"abyss_connector")
            .setUnlocalizedName(NecroCraft.ID+".abyss_connector");
    private static final IBlockState PEDESTAL =
            Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CHISELED);

    private AbyssControls() {}

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(GENERATOR, SWITCH, CABLE);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(CONNECTOR);
    }

    static IBlockState cable(EnumFacing direction,int mode) {
        return CABLE.getStateFromMeta(mode*2+(direction.getAxis()==EnumFacing.Axis.X?1:0));
    }

    private static final class Cable extends Block {
        private static final PropertyBool ACROSS=PropertyBool.create("across");
        private static final PropertyInteger MODE=PropertyInteger.create("mode",0,2);
        private static final AxisAlignedBB ALONG_Z=new AxisAlignedBB(.31,.22,0,.69,.52,1);
        private static final AxisAlignedBB ALONG_X=new AxisAlignedBB(0,.22,.31,1,.52,.69);

        Cable() {
            super(Material.IRON);
            setRegistryName(NecroCraft.ID,"abyss_cable");
            setUnlocalizedName(NecroCraft.ID+".abyss_cable");
            setBlockUnbreakable();
            setLightOpacity(0);
            setDefaultState(blockState.getBaseState().withProperty(ACROSS,false).withProperty(MODE,0));
        }

        @Override protected BlockStateContainer createBlockState() {return new BlockStateContainer(this,ACROSS,MODE);}
        @Override public int getMetaFromState(IBlockState state) {return state.getValue(MODE)*2+(state.getValue(ACROSS)?1:0);}
        @Override public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(ACROSS,(meta&1)!=0).withProperty(MODE,Math.min(2,(meta&15)>>1));
        }
        @Override public boolean isFullCube(IBlockState state) {return false;}
        @Override public boolean isOpaqueCube(IBlockState state) {return false;}
        @Override public boolean isPassable(IBlockAccess world,BlockPos pos) {return true;}
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {return NULL_AABB;}
        @Override public AxisAlignedBB getBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {
            return state.getValue(ACROSS)?ALONG_X:ALONG_Z;
        }
        @Override public boolean onBlockActivated(World world,BlockPos pos,IBlockState state,EntityPlayer player,
                                                   EnumHand hand,EnumFacing side,float x,float y,float z) {return true;}
    }

    static IBlockState state(Block block, EnumFacing facing, boolean powered) {
        return block.getDefaultState().withProperty(BlockHorizontal.FACING, facing).withProperty(LairDecor.LIT, powered);
    }

    static boolean isControl(Block block) {
        return block == GENERATOR || block == SWITCH || block == Blocks.LEVER;
    }

    static boolean isLegacy(World world, BlockPos pos) {
        return world.isBlockLoaded(pos, false) && world.getBlockState(pos).getBlock() == Blocks.LEVER
                && world.getBlockState(pos.down()).equals(PEDESTAL);
    }

    static void apply(World world, BlockPos pos, BlockPos oldLever, Block block, EnumFacing facing, boolean powered) {
        if (!world.isBlockLoaded(pos, false)) return;
        IBlockState current = world.getBlockState(pos);
        IBlockState desired = state(block, facing, powered);
        if (current.getBlock() == block) {
            if (!current.equals(desired)) world.setBlockState(pos, desired, 2);
            return;
        }
        if (!isLegacy(world, oldLever)) return;

        boolean eligible = block == GENERATOR ? current.equals(PEDESTAL) : current.getBlock() == Blocks.AIR
                && world.isSideSolid(pos.offset(facing.getOpposite()), facing, false);
        if (eligible && world.setBlockState(pos, desired, 2 | 16)) {
            world.setBlockState(oldLever, Blocks.AIR.getDefaultState(), 2 | 16);
            if (block == SWITCH) world.setBlockState(oldLever.down(), Blocks.AIR.getDefaultState(), 2 | 16);
        } else {
            IBlockState lever = world.getBlockState(oldLever);
            if (lever.getValue(BlockLever.POWERED) != powered)
                world.setBlockState(oldLever, lever.withProperty(BlockLever.POWERED, powered), 2);
        }
    }

    private static final class Control extends BlockHorizontal {
        private static final AxisAlignedBB CASE = new AxisAlignedBB(0, 0, 0, 1, .99, 1);
        private final boolean generator;

        Control(String id, boolean generator) {
            super(Material.ROCK);
            this.generator = generator;
            setRegistryName(NecroCraft.ID, id);
            setUnlocalizedName(NecroCraft.ID + "." + id);
            setHardness(2);
            setLightOpacity(0);
            setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(LairDecor.LIT, false));
        }

        @Override protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, FACING, LairDecor.LIT);
        }

        @Override public int getMetaFromState(IBlockState state) {
            return state.getValue(FACING).getHorizontalIndex() | (state.getValue(LairDecor.LIT) ? 4 : 0);
        }

        @Override public IBlockState getStateFromMeta(int meta) {
            return state(this, EnumFacing.getHorizontal(meta & 3), (meta & 4) != 0);
        }

        @Override public IBlockState withRotation(IBlockState state, Rotation rotation) {
            return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override public IBlockState withMirror(IBlockState state, Mirror mirror) {
            return withRotation(state, mirror.toRotation(state.getValue(FACING)));
        }

        @Override public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
            return generator ? (state.getValue(LairDecor.LIT) ? 10 : 0) : 2;
        }

        @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                                   EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
            return hand == EnumHand.MAIN_HAND;
        }

        @Override public boolean isFullCube(IBlockState state) { return false; }
        @Override public boolean isOpaqueCube(IBlockState state) { return false; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
            return BlockFaceShape.UNDEFINED;
        }

        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return generator ? CASE : NULL_AABB;
        }

        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            if (generator) return CASE;
            switch (state.getValue(FACING)) {
                case NORTH: return new AxisAlignedBB(.16, .15, .50, .84, .89, 1);
                case SOUTH: return new AxisAlignedBB(.16, .15, 0, .84, .89, .50);
                case WEST: return new AxisAlignedBB(.50, .15, .16, 1, .89, .84);
                default: return new AxisAlignedBB(0, .15, .16, .50, .89, .84);
            }
        }
    }
}
