package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class AbyssBoulderRoom {
    static final int STAGE = 2;
    static final BlockPos SWITCH = new BlockPos(-2, 2, -11);
    static final BlockPos WALL_SWITCH = new BlockPos(-4, 2, -12);
    static final BlockPos WIDE_SWITCH = new BlockPos(-4, 2, -25);
    static final BlockPos[] LIGHTS = {new BlockPos(-5, 4, -10), new BlockPos(5, 4, -10),
            new BlockPos(-5, 5, -5), new BlockPos(5, 5, -5), new BlockPos(0, 4, -2)};
    static final BlockPos[] ROCKS = {new BlockPos(-5, 1, -8), new BlockPos(5, 1, -8), new BlockPos(-5, 1, -4),
            new BlockPos(5, 1, -4), new BlockPos(-5, 1, -2)};
    static final BlockPos[] WIDE_LIGHTS = {new BlockPos(-7, 5, -23), new BlockPos(7, 5, -23),
            new BlockPos(-12, 5, -15), new BlockPos(12, 5, -15), new BlockPos(0, 5, -13),
            new BlockPos(-8, 5, -7), new BlockPos(8, 5, -7), new BlockPos(0, 4, -2)};
    static final BlockPos[] WIDE_ROCKS = {new BlockPos(-8, 1, -21), new BlockPos(8, 1, -21),
            new BlockPos(-8, 1, -12), new BlockPos(8, 1, -12), new BlockPos(-8, 1, -5)};
    private static final PropertyBool EYES = PropertyBool.create("eyes");
    static final Block ROCK = new Rock();
    private static final int DARK = 1, SEEN = 2;

    final BlockPos center;
    final EnumFacing forward;
    final int hidingRock;
    private final BlockPos[] lights, rocks;
    private final boolean wide;
    int progress;

    AbyssBoulderRoom(BlockPos gate, EnumFacing forward, int hidingRock, int progress) {
        this(gate, forward, hidingRock, progress, false);
    }

    AbyssBoulderRoom(BlockPos gate, EnumFacing forward, int hidingRock, int progress, boolean wide) {
        this.center = gate.down().offset(forward.rotateY(), -SpiderLairLayout.gateX(false));
        this.forward = forward;
        this.wide = wide;
        this.rocks = wide ? WIDE_ROCKS : ROCKS;
        this.lights = wide ? WIDE_LIGHTS : LIGHTS;
        this.hidingRock = Math.floorMod(hidingRock, rocks.length);
        this.progress = progress & (DARK | SEEN);
    }

    boolean dark() { return (progress & DARK) != 0; }
    boolean seen() { return (progress & SEEN) != 0; }
    void toggle() {
        progress ^= DARK;
        if (dark()) progress |= SEEN;
    }

    BlockPos worldPos(BlockPos local) {
        return SpiderLairLayout.at(center, forward, local.getX(), local.getY(), local.getZ());
    }

    BlockPos hidingPlace() { return worldPos(rocks[hidingRock]); }
    BlockPos switchPosition() { return worldPos(wide ? WIDE_SWITCH : WALL_SWITCH); }
    BlockPos oldSwitch() { return wide ? switchPosition() : worldPos(SWITCH); }

    void apply(World world, boolean unfolded) {
        if (wide) {
            BlockPos support=switchPosition().offset(forward.getOpposite());
            if (world.isBlockLoaded(support,false) && world.isAirBlock(support))
                world.setBlockState(support,Blocks.STONEBRICK.getDefaultState(),2);
        }
        AbyssControls.apply(world, switchPosition(), oldSwitch(), AbyssControls.SWITCH, forward, !dark());
        for (BlockPos light : lights) set(world, worldPos(light), LairDecor.GREY_CAGE, LairDecor.LIT, !dark());
        BlockPos rock = hidingPlace();
        if (unfolded && world.isBlockLoaded(rock, false) && world.getBlockState(rock).getBlock() == ROCK) {
            world.setBlockToAir(rock);
        } else if (!unfolded && world.isBlockLoaded(rock, false)) {
            if (world.getBlockState(rock).getBlock() == Blocks.AIR) {
                EnumFacing inward = rocks[hidingRock].getX() < 0 ? forward.rotateY() : forward.rotateYCCW();
                world.setBlockState(rock, rock(inward).withProperty(EYES, dark()), 2);
            } else set(world, rock, ROCK, EYES, dark());
        }
    }

    void switchFixtures(WorldServer world, AxisAlignedBB bounds) {
        BlockPos min = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
        BlockPos max = new BlockPos(bounds.maxX - .01, bounds.maxY + 2, bounds.maxZ - .01);
        for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
            if (!world.isBlockLoaded(pos, false)) continue;
            Block block = world.getBlockState(pos).getBlock();
            if (block == LairDecor.GREY_CAGE && QueenDungeons.protectedAt(world, pos)) set(world, pos, block, LairDecor.LIT, !dark());
            else if (block == LairDecor.ABYSS_LAMP && QueenDungeons.protectedAt(world, pos)) {
                world.setBlockState(pos, LairDecor.GREY_CAGE.getDefaultState().withProperty(LairDecor.LIT, !dark()), 2);
                world.checkLightFor(EnumSkyBlock.BLOCK, pos);
            }
        }
    }

    private static void set(World world, BlockPos pos, Block block, PropertyBool property, boolean value) {
        if (!world.isBlockLoaded(pos, false)) return;
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() == block && state.getValue(property) != value) {
            world.setBlockState(pos, state.withProperty(property, value), 2);
            if (block == LairDecor.GREY_CAGE) world.checkLightFor(EnumSkyBlock.BLOCK, pos);
        }
    }

    static IBlockState rock(EnumFacing facing) { return ROCK.getDefaultState().withProperty(BlockHorizontal.FACING, facing); }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) { event.getRegistry().register(ROCK); }

    static void registerTile() {
        GameRegistry.registerTileEntity(Eyes.class, ROCK.getRegistryName());
    }

    public static final class Eyes extends TileEntity {
        public boolean isRock() {return world!=null && world.getBlockState(pos).getBlock()==ROCK;}
        @Override public AxisAlignedBB getRenderBoundingBox() {return new AxisAlignedBB(pos).grow(.65,.35,.65);}
        public boolean visible() {
            IBlockState current = world.getBlockState(pos);
            return current.getBlock() == ROCK && current.getValue(EYES);
        }
        public EnumFacing facing() { return world.getBlockState(pos).getValue(BlockHorizontal.FACING); }
    }

    private static final class Rock extends BlockHorizontal {
        private static final AxisAlignedBB SHAPE = new AxisAlignedBB(.05, 0, .05, .95, .82, .95);

        Rock() {
            super(Material.ROCK);
            setRegistryName(NecroCraft.ID, "abyss_boulder");
            setUnlocalizedName(NecroCraft.ID + ".abyss_boulder");
            setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(EYES, false));
            setHardness(2);
        }

        @Override public EnumBlockRenderType getRenderType(IBlockState s) {return EnumBlockRenderType.INVISIBLE;}
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, EYES); }
        @Override public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(EYES, (meta & 4) != 0);
        }
        @Override public int getMetaFromState(IBlockState state) {
            return state.getValue(FACING).getHorizontalIndex() | (state.getValue(EYES) ? 4 : 0);
        }
        @Override public boolean isFullCube(IBlockState s) { return false; }
        @Override public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing face) {
            return BlockFaceShape.UNDEFINED;
        }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return SHAPE; }
        @Override public boolean hasTileEntity(IBlockState s) { return true; }
        @Override public TileEntity createTileEntity(World world, IBlockState state) { return new Eyes(); }
    }
}
