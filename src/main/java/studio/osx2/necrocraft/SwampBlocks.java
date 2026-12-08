package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class SwampBlocks {
    static final Block LOG=setup(new Log(),"mangrove_log",2,"axe");
    static final Block PLANKS=setup(new Solid(Material.WOOD,SoundType.WOOD),"mangrove_planks",2,"axe");
    static final Block ROOTS=setup(new Limb(true),"mangrove_roots",1,"axe");
    static final Block TWIG=setup(new Limb(false),"mangrove_twig",.65F,"axe");
    static final Block MUDDY_ROOTS=setup(new Solid(Material.GROUND,SoundType.GROUND),"muddy_mangrove_roots",.7F,"shovel");
    static final Block MUD=setup(new Solid(Material.GROUND,SoundType.GROUND),"swamp_mud",.5F,"shovel");
    static final Block LEAVES=setup(new Leaves(),"mangrove_leaves",.2F,"shears");
    private static final Block[] BLOCKS={LOG,PLANKS,ROOTS,MUDDY_ROOTS,MUD,LEAVES,TWIG};
    private static final String VERTICAL_TRUNKS = "NecroCraftVerticalMangroves";

    private static Block setup(Block block,String name,float hardness,String tool) {
        block.setRegistryName(NecroCraft.ID,name).setUnlocalizedName(NecroCraft.ID+"."+name)
                .setCreativeTab(CreativeTabs.BUILDING_BLOCKS).setHardness(hardness);
        block.setHarvestLevel(tool,0);
        return block;
    }

    static IBlockState log(EnumFacing.Axis axis) {return LOG.getDefaultState().withProperty(BlockRotatedPillar.AXIS,axis);}
    static boolean soil(Block block) {return block==net.minecraft.init.Blocks.DIRT || block==net.minecraft.init.Blocks.GRASS || block==MUD;}

    public static boolean isMangroveRoot(Block block) {
        return block == ROOTS || block == MUDDY_ROOTS || block == LOG;
    }

    @SubscribeEvent public static void registerBlocks(RegistryEvent.Register<Block> e) {e.getRegistry().registerAll(BLOCKS);}
    @SubscribeEvent public static void registerItems(RegistryEvent.Register<Item> e) {
        for(Block block:BLOCKS) e.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
    }

    @SubscribeEvent public static void repairTrunks(ChunkDataEvent.Load event) {
        World world = event.getWorld();
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || InfectedSwamp.biome() == null || event.getData().getBoolean(VERTICAL_TRUNKS)) return;
        Chunk chunk = event.getChunk();
        byte swamp = (byte) Biome.getIdForBiome(InfectedSwamp.biome());
        if (repairTrunks(chunk.getBlockStorageArray(), chunk.getBiomeArray(), swamp, world.getSeaLevel())) chunk.markDirty();
    }

    @SubscribeEvent public static void saveTrunks(ChunkDataEvent.Save event) {
        if (event.getWorld() instanceof WorldServer && event.getWorld().provider.getDimension() == 0) {
            event.getData().setBoolean(VERTICAL_TRUNKS, true);
        }
    }

    static boolean repairTrunks(ExtendedBlockStorage[] sections, byte[] biomes, byte swamp, int sea) {
        IBlockState old = log(EnumFacing.Axis.X);
        IBlockState vertical = log(EnumFacing.Axis.Y);
        boolean changed = false;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (biomes[z * 16 + x] != swamp) continue;
            for (int y = Math.max(1, sea - 2); y <= Math.min(253, sea + 10); y++) {
                if (stored(sections, x, y, z) != old) continue;
                Block footing = stored(sections, x, y - 1, z).getBlock();
                boolean rooted = footing == ROOTS;
                boolean onRuin = (footing == MUD || footing == Blocks.STONEBRICK)
                        && hasAdjacentLog(sections, x, y, z);
                if (!rooted && !onRuin) continue;
                int end = y;
                while (end < 256 && stored(sections, x, end, z) == old) end++;
                if (end - y < (rooted ? 4 : 8)) continue;
                // Change only metadata. Chunk neighbors, lighting and block positions are untouched.
                for (int trunk = y; trunk < end; trunk++) {
                    sections[trunk >> 4].set(x, trunk & 15, z, vertical);
                }
                changed = true;
                y = end - 1;
            }
        }
        return changed;
    }

    private static boolean hasAdjacentLog(ExtendedBlockStorage[] sections, int x, int y, int z) {
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            int nx = x + side.getFrontOffsetX(), nz = z + side.getFrontOffsetZ();
            if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16
                    && stored(sections, nx, y, nz).getBlock() == LOG) return true;
        }
        return false;
    }

    private static IBlockState stored(ExtendedBlockStorage[] sections, int x, int y, int z) {
        ExtendedBlockStorage section = sections[y >> 4];
        return section == null ? Blocks.AIR.getDefaultState() : section.get(x, y & 15, z);
    }

    @Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelRegistryEvent e) {
            for(Block block:BLOCKS) ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block),0,
                    new ModelResourceLocation(block.getRegistryName(),"inventory"));
        }
    }

    private static final class Log extends BlockRotatedPillar {
        Log() {
            super(Material.WOOD);
            setDefaultState(blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
            setSoundType(SoundType.WOOD);
        }
        @Override public boolean isWood(IBlockAccess world,BlockPos pos) {return true;}
        @Override public int damageDropped(IBlockState state) {return 0;}
    }

    private static final class Solid extends Block {
        Solid(Material material,SoundType sound) {super(material);setSoundType(sound);}
    }

    private static final class Limb extends Block {
        private static final EnumFacing[] FACES = EnumFacing.values();
        private static final PropertyBool[] CONNECTIONS = new PropertyBool[FACES.length];
        private static final AxisAlignedBB STEM = new AxisAlignedBB(.38, 0, .38, .62, 1, .62);
        static {
            for (EnumFacing face : FACES) CONNECTIONS[face.ordinal()] = PropertyBool.create(face.getName());
        }

        private final boolean root;

        Limb(boolean root) {
            super(Material.WOOD);
            this.root = root;
            setLightOpacity(0);
            setSoundType(SoundType.WOOD);
            IBlockState state = blockState.getBaseState();
            for (PropertyBool connection : CONNECTIONS) state = state.withProperty(connection, false);
            setDefaultState(state);
        }

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, CONNECTIONS); }
        @Override public int getMetaFromState(IBlockState state) { return 0; }
        @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState(); }

        @Override public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
            for (EnumFacing face : FACES) {
                IBlockState neighbor = world.getBlockState(pos.offset(face));
                Block block = neighbor.getBlock();
                boolean connected = isMangroveRoot(block) || block == TWIG
                        || root && face == EnumFacing.UP && block == LairDecor.PLAGUE_LAMP
                        || root && face == EnumFacing.DOWN && neighbor.getMaterial().isSolid();
                state = state.withProperty(CONNECTIONS[face.ordinal()], connected);
            }
            return state;
        }

        @Override public boolean isOpaqueCube(IBlockState state) {return false;}
        @Override public boolean isFullCube(IBlockState state) {return false;}
        @Override public Item getItemDropped(IBlockState state,java.util.Random random,int fortune) {
            return root ? net.minecraft.init.Items.STICK : Item.getItemFromBlock(this);
        }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world,IBlockState state,BlockPos pos,EnumFacing face) {
            return BlockFaceShape.UNDEFINED;
        }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state,IBlockAccess world,BlockPos pos) {
            return root ? STEM : NULL_AABB;
        }
    }

    private static final class Leaves extends Block {
        Leaves() {
            super(Material.LEAVES);
            setLightOpacity(1);
            setSoundType(SoundType.PLANT);
        }
        @Override public boolean isOpaqueCube(IBlockState state) {return false;}
        @Override public boolean isFullCube(IBlockState state) {return false;}
        @Override public boolean isLeaves(IBlockState state,IBlockAccess world,BlockPos pos) {return true;}
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world,IBlockState state,BlockPos pos,EnumFacing face) {
            return BlockFaceShape.UNDEFINED;
        }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() {return BlockRenderLayer.CUTOUT_MIPPED;}
    }
}
