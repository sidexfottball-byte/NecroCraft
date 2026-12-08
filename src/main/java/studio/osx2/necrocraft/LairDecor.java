package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.model.ModelBakery;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.potion.PotionEffect;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.Random;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class LairDecor {
    static final Block TORCH = new Fixture("lair_torch", .93F, new AxisAlignedBB(.24, 0, .24, .76, .96, .76));
    static final Block LAMP = new Fixture("lair_lamp", .96F, Block.FULL_BLOCK_AABB);
    static final Block CAGE = new Fixture("lair_cage_lamp", 1F, new AxisAlignedBB(.20, .08, .20, .80, 1, .80));
    static final Block IDOL = new Fixture("lair_spider_idol", .27F, new AxisAlignedBB(.07, 0, .07, .93, .95, .93));
    static final Block BONES = new Fixture("lair_bones", 0, new AxisAlignedBB(.08, 0, .08, .92, .40, .92));
    static final Block WALL_TORCH = new WallFixture("lair_wall_torch", .96F);
    static final PropertyBool LIT = PropertyBool.create("lit");
    private static final PropertyInteger HEAP_SIZE = PropertyInteger.create("size", 0, 3);
    static final Block RED_TORCH = new RedFixture();
    static final Block PLAGUE_LAMP = new Fixture("plague_lantern", 1F, new AxisAlignedBB(.20, 0, .20, .80, 1, .80));
    static final Block PLAGUE_LIGHT = new Fixture("plague_lightstone", 1F, Block.FULL_BLOCK_AABB);
    static final Block ABYSS_LAMP = new Fixture("abyss_lantern", 0F, new AxisAlignedBB(.19, .08, .19, .81, 1, .81));
    static final Block ABYSS_LIGHT = new AbyssLightstone();
    static final Block PLAGUE_SAC = new Fixture("plague_cocoon", 0F, new AxisAlignedBB(.18, 0, .18, .82, 1, .82));
    static final PropertyBool GALLERY_LOOSE = PropertyBool.create("loose");
    static final PropertyInteger THREAD_AXIS = PropertyInteger.create("axis", 0, 2);
    static final Block GALLERY_COCOON = new GalleryFixture(false);
    static final Block GALLERY_THREAD = new GalleryFixture(true);
    static final Block GALLERY_HANGER = new Fixture("plague_gallery_hanger", 0, new AxisAlignedBB(.4, 0, .4, .6, 1, .6));
    static final PropertyInteger MURAL_STATE = PropertyInteger.create("mark",0,2);
    static final Block GLYPH_FANG = new Mural("plague_glyph_fang");
    static final Block GLYPH_PAW = new Mural("plague_glyph_paw");
    static final Block GLYPH_SKULL = new Mural("plague_glyph_skull");
    private static final Block[] GLYPHS = {GLYPH_FANG,GLYPH_PAW,GLYPH_SKULL,
            new Mural("plague_glyph_eye"),new Mural("plague_glyph_crown"),new Mural("plague_glyph_moth")};

    static Block glyph(int index) { return GLYPHS[index]; }
    static final String[] STORY_NAMES = {"expedition", "valve", "thread", "burial", "flood", "wall", "bow", "sword", "rescue"};
    static final Block[] STORY = new Block[STORY_NAMES.length];
    static { for (int i=0;i<STORY.length;i++) STORY[i]=new StoryFixture("plague_story_"+STORY_NAMES[i]); }
    static final Block CAPTIVE_SLUMP = new WallFixture("plague_captive_slump",0,new AxisAlignedBB(.04,0,.04,.96,1.95,.96));
    static final Block CAPTIVE_HANG = new WallFixture("plague_captive_hang",0,new AxisAlignedBB(.04,0,.04,.96,1.95,.96));
    static final Block SEATED_REMAINS = new WallFixture("plague_seated_remains",0,new AxisAlignedBB(.08,0,.08,.92,1.45,.92));
    static final Block DRIPSTONE = new Fixture("plague_dripstone",0,new AxisAlignedBB(.13,.05,.13,.87,1,.87));
    static final Block DRIPSTONE_ROOT = new Fixture("plague_dripstone_root",0,new AxisAlignedBB(.12,0,.12,.88,1,.88));
    static final Block HARPOON_ANCHOR = new Fixture("plague_harpoon_anchor",0,Block.FULL_BLOCK_AABB);
    static final Block PLAGUE_ACID = new AcidFixture();
    static final Block PLAGUE_MOAT = new AcidFixture("plague_moat");
    static final Block PLAGUE_PIT = new AcidFixture("plague_pit");
    static final PropertyInteger OVERFLOW_PHASE = PropertyInteger.create("phase",0,2);
    static final Block OVERFLOW_CHANNEL = new OverflowChannel();
    static final Block OVERFLOW_LATCH = new OverflowLatch();
    static final Block PLAGUE_MOSS = new Fixture("plague_moss", 0, Block.FULL_BLOCK_AABB);
    static final Block PLAGUE_BRICK = new Fixture("plague_brick", 0, Block.FULL_BLOCK_AABB);
    static final Block PLAGUE_CRACKED = new Fixture("plague_cracked", 0, Block.FULL_BLOCK_AABB);
    static final Block PLAGUE_HUSK = new Fixture("plague_husk", 0, Block.FULL_BLOCK_AABB);
    static final Block PLAGUE_PIPE = new PlaguePipe();
    public static final Block PLAGUE_VALVE = new ValveFixture();
    static final PropertyBool PUMP_ACTIVE = PropertyBool.create("active");
    static final Block PLAGUE_GAUGE = new PumpIndicator("plague_gauge");
    static final Block PLAGUE_SIGHT = new PumpIndicator("plague_sight");
    static final Block PLAGUE_OUTLET = new PumpIndicator("plague_outlet");
    static final Block WALL_WEB = new WallFixture("lair_wall_web", 0);
    static final Block BONE_HEAP = new HeapFixture();
    static final Block CHAIN = new Fixture("lair_chain", 0, new AxisAlignedBB(.31, 0, .31, .69, 1, .69));
    static final Block CHAINED_SKELETON = new WallFixture("lair_chained_skeleton", 0,
            new AxisAlignedBB(.05, 0, .05, .95, 1.95, .95));
    static final Block GREY_HUSK = new WallFixture("grey_husk",0,new AxisAlignedBB(.05,0,.05,.95,.50,.95));
    static final Block GREY_LARGE_HUSK = new WallFixture("grey_large_husk",0,new AxisAlignedBB(.02,0,.02,.98,.70,.98));
    static final Block GREY_SAIL = new StoryFixture("grey_web_sail");
    static final PropertyInteger CROWN_TILE = PropertyInteger.create("tile",0,8);
    static final Block GREY_CROWN = new CrownFixture();
    static final Block GREY_TETHER = new Fixture("grey_web_tether",0,new AxisAlignedBB(.38,0,.38,.62,1,.62));
    static final Block GREY_COCOON = new Fixture("grey_cocoon",0,new AxisAlignedBB(.18,0,.18,.82,1,.82));
    static final Block GREY_DRIPSTONE = new Fixture("grey_dripstone",0,new AxisAlignedBB(.13,.05,.13,.87,1,.87));
    static final Block GREY_CAGE = new GreyCage();
    static final Block NECRO_BRAZIER = new Glow("necro_brazier", 1F, new AxisAlignedBB(.1, 0, .1, .9, .95, .9), true);
    static final Block NECRO_PILLAR = new Glow("necro_pillar", .55F, new AxisAlignedBB(.1, 0, .1, .9, 1, .9), true);
    static final Block NECRO_CHANDELIER = new Glow("necro_chandelier", 1F, new AxisAlignedBB(.1, .3, .1, .9, 1, .9), false);
    static final Block NECRO_CRYSTAL = new Glow("necro_crystal", .8F, new AxisAlignedBB(.15, 0, .15, .85, .9, .85), true);
    private static final Block[] BLOCKS = {TORCH, LAMP, CAGE, IDOL, BONES, WALL_TORCH, WALL_WEB,
            BONE_HEAP, CHAIN, CHAINED_SKELETON, RED_TORCH, PLAGUE_LAMP, PLAGUE_LIGHT, PLAGUE_SAC, PLAGUE_ACID,
            PLAGUE_MOSS, PLAGUE_BRICK, PLAGUE_CRACKED, PLAGUE_HUSK, PLAGUE_PIPE,
            PLAGUE_VALVE, PLAGUE_GAUGE, PLAGUE_SIGHT, PLAGUE_OUTLET, PLAGUE_MOAT, PLAGUE_PIT, GALLERY_COCOON, GALLERY_THREAD, GALLERY_HANGER,
            GLYPH_FANG, GLYPH_PAW, GLYPH_SKULL, GLYPHS[3], GLYPHS[4], GLYPHS[5], OVERFLOW_CHANNEL, OVERFLOW_LATCH,
            CAPTIVE_SLUMP, CAPTIVE_HANG, SEATED_REMAINS, DRIPSTONE, DRIPSTONE_ROOT, HARPOON_ANCHOR,
            GREY_HUSK, GREY_LARGE_HUSK, GREY_SAIL, GREY_CROWN, GREY_TETHER,GREY_COCOON,GREY_DRIPSTONE,GREY_CAGE,
            ABYSS_LAMP, ABYSS_LIGHT, NECRO_BRAZIER, NECRO_PILLAR, NECRO_CHANDELIER, NECRO_CRYSTAL};

    static boolean isPumpIndicator(IBlockState state) { return state.getBlock() instanceof PumpIndicator; }

    private LairDecor() {}

    static void registerTile() {
        GameRegistry.registerTileEntity(Remains.class, new ResourceLocation(NecroCraft.ID, "lair_remains"));
        GameRegistry.registerTileEntity(PumpValveTile.class, new ResourceLocation(NecroCraft.ID, "plague_valve"));
    }

    public static final class Remains extends TileEntity {
        public boolean heap() { return getBlockType() == BONE_HEAP; }
        public int pose() {
            Block block=getBlockType();
            return block==CAPTIVE_SLUMP ? 1 : block==CAPTIVE_HANG ? 2 : block==SEATED_REMAINS ? 3 : 0;
        }

        public int heapSize() { return world.getBlockState(pos).getValue(HEAP_SIZE); }

        @Override public AxisAlignedBB getRenderBoundingBox() {
            return heap() ? new AxisAlignedBB(pos.add(-2, 0, -2), pos.add(3, 7, 3))
                    : new AxisAlignedBB(pos, pos.add(1, 2, 1));
        }
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(BLOCKS);
        event.getRegistry().registerAll(STORY);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        for (Block block : BLOCKS) event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
        for (Block block : STORY) event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        public static final ModelResourceLocation VALVE_WHEEL = new ModelResourceLocation(
                new ResourceLocation(NecroCraft.ID, "plague_valve_wheel"), "inventory");
        private static final EnumFacing[] LIGHT_FACES = EnumFacing.values();

        @SubscribeEvent
        public static void registerColors(ColorHandlerEvent.Block event) {
            event.getBlockColors().registerBlockColorHandler((state, world, pos, face) -> {
                if (world == null || pos == null || face < 0 || face >= LIGHT_FACES.length) return 0xFFFFFF;
                // Sample the open side of this face, not the interior of the opaque stone.
                int light = world.getCombinedLight(pos.offset(LIGHT_FACES[face]), 0);
                return PlagueLightTint.color(light);
            }, PLAGUE_MOSS, PLAGUE_BRICK, PLAGUE_CRACKED);
        }

        @SubscribeEvent
        public static void register(ModelRegistryEvent event) {
            ModelBakery.registerItemVariants(Item.getItemFromBlock(PLAGUE_VALVE),
                    new ResourceLocation(NecroCraft.ID, "plague_valve_wheel"));
            for (Block block : BLOCKS) {
                ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), 0,
                        new ModelResourceLocation(block.getRegistryName(), "inventory"));
            }
            for (Block block : STORY) ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block),0,
                    new ModelResourceLocation(block.getRegistryName(),"inventory"));
        }
    }

    static IBlockState onWall(Block block, EnumFacing towardRoom) {
        return block.getDefaultState().withProperty(BlockHorizontal.FACING, towardRoom);
    }

    static boolean overlapsHeap(World world, AxisAlignedBB area) {
        BlockPos from = new BlockPos(area.minX - 2, area.minY - 7, area.minZ - 2);
        BlockPos to = new BlockPos(area.maxX + 2, area.maxY, area.maxZ + 2);
        for (BlockPos pos : BlockPos.getAllInBoxMutable(from, to)) {
            if (!world.isBlockLoaded(pos)) continue;
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() == BONE_HEAP && state.getBoundingBox(world, pos).offset(pos).intersects(area)) return true;
        }
        return false;
    }

    public static boolean isHeap(IBlockState state) { return state.getBlock() == BONE_HEAP; }

    static IBlockState heap(int size) {
        return BONE_HEAP.getDefaultState().withProperty(HEAP_SIZE, size);
    }

    private static final class HeapFixture extends Fixture {
        HeapFixture() {
            super("lair_bone_heap", 0, new AxisAlignedBB(-1.10, 0, -1.10, 2.10, 6.5, 2.10));
            setDefaultState(blockState.getBaseState().withProperty(HEAP_SIZE, 0));
        }

        @Override protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, HEAP_SIZE);
        }

        @Override public IBlockState getStateFromMeta(int meta) { return heap(meta & 3); }
        @Override public int getMetaFromState(IBlockState state) { return state.getValue(HEAP_SIZE); }

        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            int size = state.getValue(HEAP_SIZE);
            double halfWidth = size == 1 ? .88 : size == 3 ? 1.75 : 1.30;
            return new AxisAlignedBB(.5 - halfWidth, 0, .5 - halfWidth, .5 + halfWidth, size == 1 ? 2 : size == 3 ? 6.3 : 4.6,
                    .5 + halfWidth);
        }
    }

    private static class Fixture extends Block {
        private final AxisAlignedBB bounds;

        Fixture(String id, float light, AxisAlignedBB bounds) {
            super(Material.ROCK);
            this.bounds = bounds;
            setRegistryName(NecroCraft.ID, id);
            setUnlocalizedName(NecroCraft.ID + "." + id);
            setCreativeTab(CreativeTabs.DECORATIONS);
            setHardness(1.45F);
            setResistance(5);
            setSoundType(SoundType.STONE);
            // The decorations of spider nests are loose bones and webbing: quick to break, and they give something back.
            if (id.equals("lair_bones")) { setHardness(.3F); setSoundType(SoundType.GROUND); }
            else if (id.equals("lair_bone_heap")) { setHardness(1.0F); setSoundType(SoundType.GROUND); }
            else if (id.equals("grey_cocoon") || id.equals("grey_husk") || id.equals("grey_large_husk")) { setHardness(.5F); setSoundType(SoundType.CLOTH); }
            else if (id.equals("grey_dripstone")) setHardness(1.1F);
            setLightOpacity(bounds == FULL_BLOCK_AABB ? 255 : 0);
            setLightLevel(light);
        }

        private boolean loots() {
            return this == BONES || this == BONE_HEAP || this == GREY_COCOON || this == GREY_DRIPSTONE
                    || this == GREY_HUSK || this == GREY_LARGE_HUSK;
        }

        /** Nest decorations can be broken by hand; the rest of the lair furniture keeps its usual rules. */
        @Override public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) {
            return loots() || super.canHarvestBlock(world, pos, player);
        }

        @Override
        public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
            if (!loots()) {
                super.getDrops(drops, world, pos, state, fortune);
                return;
            }
            Random random = world instanceof World ? ((World) world).rand : new Random();
            if (this == BONES) {
                drops.add(new ItemStack(Items.BONE, 1 + random.nextInt(2)));
            } else if (this == BONE_HEAP) {
                // A bigger pile gives more: bones, a few arrows, rarely a skull.
                int size = state.getPropertyKeys().contains(HEAP_SIZE) ? state.getValue(HEAP_SIZE) : 1;
                drops.add(new ItemStack(Items.BONE, 2 + size * 2 + random.nextInt(3)));
                if (random.nextInt(3) == 0) drops.add(new ItemStack(Items.ARROW, 1 + random.nextInt(2 + size)));
                if (random.nextInt(14) == 0) drops.add(new ItemStack(Items.SKULL, 1, 0));
                if (random.nextInt(4) == 0) drops.add(new ItemStack(Items.DYE, 1 + random.nextInt(2), 15));
            } else if (this == GREY_COCOON) {
                drops.add(new ItemStack(Items.STRING, 2 + random.nextInt(3)));
                if (random.nextInt(3) == 0) drops.add(new ItemStack(Items.SPIDER_EYE));
                if (random.nextInt(8) == 0) drops.add(new ItemStack(Item.getItemFromBlock(Blocks.WEB)));
            } else if (this == GREY_DRIPSTONE) {
                drops.add(new ItemStack(Item.getItemFromBlock(Blocks.COBBLESTONE), 1 + random.nextInt(2)));
                if (random.nextInt(3) == 0) drops.add(new ItemStack(Items.FLINT));
            } else {
                drops.add(new ItemStack(Items.STRING, 1 + random.nextInt(2)));
                if (random.nextInt(5) == 0) drops.add(new ItemStack(Items.SPIDER_EYE));
            }
        }

        @Override public boolean isOpaqueCube(IBlockState state) { return isFullCube(state); }
        @Override public boolean isFullCube(IBlockState state) { return bounds == FULL_BLOCK_AABB; }
        @Override public boolean isFullBlock(IBlockState state) { return isFullCube(state); }
        @Override public boolean hasTileEntity(IBlockState state) {
            return this==BONE_HEAP || this==CHAINED_SKELETON || this==CAPTIVE_SLUMP || this==CAPTIVE_HANG || this==SEATED_REMAINS;
        }

        @Nullable @Override public TileEntity createTileEntity(World world, IBlockState state) {
            return hasTileEntity(state) ? new Remains() : null;
        }

        @Override public EnumBlockRenderType getRenderType(IBlockState state) {
            return hasTileEntity(state) ? EnumBlockRenderType.INVISIBLE : EnumBlockRenderType.MODEL;
        }

        @Override
        public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
            return isFullCube(state) ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
        }

        @Override
        public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return bounds;
        }

        @Nullable @Override
        public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return isFullCube(state) ? FULL_BLOCK_AABB : NULL_AABB;
        }

        @SideOnly(Side.CLIENT) @Override
        public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
            if (this == PLAGUE_LAMP) {
                for (int i = 0; i < 2; i++) world.spawnParticle(EnumParticleTypes.REDSTONE,
                        pos.getX() + .5 + (random.nextDouble() - .5) * .8, pos.getY() + .22 + random.nextDouble() * .6,
                        pos.getZ() + .5 + (random.nextDouble() - .5) * .8, .015, .93, .14);
                return;
            }
            if (this != TORCH || random.nextInt(3) != 0) return;
            double x = pos.getX() + .5, y = pos.getY() + .86, z = pos.getZ() + .5;
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0, .033, 0);
            if (random.nextBoolean()) {
                world.spawnParticle(EnumParticleTypes.FLAME, x + (random.nextDouble() - .5) * .13, y - .08, z,
                        0, .012, 0);
            }
        }
    }

    /** The necromancer's glowing furniture: soul fire, runes and crystals, with animated textures and particles. */
    private static final class Glow extends Fixture {
        private final AxisAlignedBB shape;
        private final boolean solid;

        Glow(String id, float light, AxisAlignedBB shape, boolean solid) {
            super(id, light, shape);
            this.shape = shape;
            this.solid = solid;
            setHardness(2F);
        }

        @Nullable @Override
        public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return solid ? shape : NULL_AABB;
        }

        @SideOnly(Side.CLIENT) @Override
        public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

        @SideOnly(Side.CLIENT) @Override
        public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
            double x = pos.getX() + .5, z = pos.getZ() + .5;
            if (this == NECRO_BRAZIER) {
                for (int i = 0; i < 2; i++)
                    world.spawnParticle(EnumParticleTypes.REDSTONE, x + (random.nextDouble() - .5) * .45, pos.getY() + .75 + random.nextDouble() * .4,
                            z + (random.nextDouble() - .5) * .45, .1, 1, .35);
                if (random.nextInt(3) == 0) world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, pos.getY() + 1.1, z, 0, .04, 0);
                if (random.nextInt(6) == 0) world.spawnParticle(EnumParticleTypes.SPELL_MOB, x, pos.getY() + 1, z, .2, 1, .45);
            } else if (this == NECRO_CHANDELIER) {
                if (random.nextInt(2) == 0) world.spawnParticle(EnumParticleTypes.REDSTONE, x + (random.nextDouble() - .5) * .8, pos.getY() + .65,
                        z + (random.nextDouble() - .5) * .8, .1, 1, .35);
                if (random.nextInt(8) == 0) world.spawnParticle(EnumParticleTypes.DRIP_WATER, x + (random.nextDouble() - .5) * .6, pos.getY() + .3, z + (random.nextDouble() - .5) * .6, 0, 0, 0);
            } else if (this == NECRO_CRYSTAL) {
                if (random.nextInt(2) == 0) world.spawnParticle(EnumParticleTypes.ENCHANTMENT_TABLE, x, pos.getY() + .7, z,
                        (random.nextDouble() - .5) * .6, .5 + random.nextDouble() * .4, (random.nextDouble() - .5) * .6);
            } else if (this == NECRO_PILLAR && random.nextInt(4) == 0) {
                world.spawnParticle(EnumParticleTypes.SPELL_MOB, x + (random.nextDouble() - .5) * .7, pos.getY() + random.nextDouble(),
                        z + (random.nextDouble() - .5) * .7, .2, 1, .45);
            }
        }
    }
    private static final class GalleryFixture extends Fixture {
        GalleryFixture(boolean thread) {
            super(thread ? "plague_tether" : "plague_gallery_cocoon", 0,
                    thread ? new AxisAlignedBB(.25,0,.25,.75,1,.75) : new AxisAlignedBB(.16,0,.16,.84,1,.84));
            setDefaultState(getStateFromMeta(0));
        }

        @Override protected BlockStateContainer createBlockState() {
            // Both blocks share one metadata format, including the axis of the tether.
            return new BlockStateContainer(this,GALLERY_LOOSE,THREAD_AXIS);
        }
        @Override public IBlockState getStateFromMeta(int meta) {
            return blockState.getBaseState().withProperty(GALLERY_LOOSE,(meta & 4) != 0).withProperty(THREAD_AXIS,Math.min(2,meta & 3));
        }
        @Override public int getMetaFromState(IBlockState state) { return state.getValue(THREAD_AXIS) | (state.getValue(GALLERY_LOOSE) ? 4 : 0); }
        @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                                  EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (this != GALLERY_COCOON || hand != EnumHand.MAIN_HAND || player.isSpectator()) return false;
            if (world instanceof net.minecraft.world.WorldServer) {
                QueenDungeons.useGallery((net.minecraft.world.WorldServer)world,pos,player);
            }
            return true;
        }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rng) {
            if (this == GALLERY_THREAD && !state.getValue(GALLERY_LOOSE) && rng.nextInt(4) == 0) {
                world.spawnParticle(EnumParticleTypes.REDSTONE,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,.74,.9,.74);
            }
        }
    }

    private static class AcidFixture extends Fixture {
        AcidFixture() { this("plague_acid"); }
        AcidFixture(String id) { super(id, .54F, new AxisAlignedBB(0, 0, 0, 1, .875, 1)); }

        @Override public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
            if (world.isRemote || !(entity instanceof EntityPlayer)) return;
            EntityPlayer player = (EntityPlayer) entity;
            PotionEffect active = player.getActivePotionEffect(MobEffects.POISON);
            if (player.isCreative() || player.isSpectator()
                    || !getBoundingBox(state, world, pos).offset(pos).intersects(player.getEntityBoundingBox())) return;
            if (this == PLAGUE_PIT && player.ticksExisted % 20 == 0)
                player.attackEntityFrom(SpiderQueenLoot.PLAGUE_ACID, 3F);
            if (active != null && active.getDuration() > 60) return;
            if (active == null || active.getAmplifier() == 0) player.addPotionEffect(new PotionEffect(MobEffects.POISON, 80));
        }

        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.TRANSLUCENT; }

        @SideOnly(Side.CLIENT) @Override public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world,
                                                                              BlockPos pos, EnumFacing facing) {
            return !(world.getBlockState(pos.offset(facing)).getBlock() instanceof AcidFixture)
                    && super.shouldSideBeRendered(state, world, pos, facing);
        }

        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
            if (random.nextInt(5) == 0) world.spawnParticle(EnumParticleTypes.SPELL_MOB,
                    pos.getX() + random.nextDouble(), pos.getY() + .89, pos.getZ() + random.nextDouble(), .12, .79, .20);
        }
    }

    private static final class OverflowChannel extends AcidFixture {
        private static final AxisAlignedBB GRATE = new AxisAlignedBB(0,0,0,1,.125,1);
        OverflowChannel() { super("plague_overflow_channel"); setLightLevel(0); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this,OVERFLOW_PHASE); }
        @Override public int getMetaFromState(IBlockState s) { return s.getValue(OVERFLOW_PHASE); }
        @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(OVERFLOW_PHASE,Math.min(2,meta)); }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p) {
            return s.getValue(OVERFLOW_PHASE)==PlagueOverflow.FLOODED ? super.getBoundingBox(s,w,p) : GRATE;
        }
        @Override public void onEntityCollidedWithBlock(World w,BlockPos p,IBlockState s,Entity e) {
            if (s.getValue(OVERFLOW_PHASE)!=PlagueOverflow.FLOODED || w.isRemote || !(e instanceof EntityPlayer)) return;
            super.onEntityCollidedWithBlock(w,p,s,e);
            EntityPlayer player=(EntityPlayer)e;
            if (!player.isCreative() && !player.isSpectator() && player.ticksExisted%12==0
                    && getBoundingBox(s,w,p).offset(p).intersects(player.getEntityBoundingBox())) {
                player.attackEntityFrom(SpiderQueenLoot.PLAGUE_ACID,3F);
                player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS,20,1));
            }
        }
        @SideOnly(Side.CLIENT) @Override public void randomDisplayTick(IBlockState s,World w,BlockPos p,Random random) {
            int phase=s.getValue(OVERFLOW_PHASE);
            if (phase==PlagueOverflow.FLOODED) super.randomDisplayTick(s,w,p,random);
            if (phase==PlagueOverflow.WARNING && random.nextInt(6)==0) w.spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                    p.getX()+.5,p.getY()+.1,p.getZ()+.5,0,.045,0);
        }
    }

    private static final class OverflowLatch extends WallFixture {
        OverflowLatch() { super("plague_overflow_latch",0); }
        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this,BlockHorizontal.FACING,LIT); }
        @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | (s.getValue(LIT) ? 4 : 0); }
        @Override public IBlockState getStateFromMeta(int meta) { return super.getStateFromMeta(meta).withProperty(LIT,(meta&4)!=0); }
        @Override public boolean onBlockActivated(World w,BlockPos p,IBlockState s,EntityPlayer player,
                                                  EnumHand hand,EnumFacing side,float x,float y,float z) {
            if (hand!=EnumHand.MAIN_HAND || player.isSpectator()) return false;
            if (w instanceof net.minecraft.world.WorldServer) QueenDungeons.useOverflow((net.minecraft.world.WorldServer)w,p,player);
            return true;
        }
    }

    private static final class AbyssLightstone extends Fixture {
        AbyssLightstone() {
            super("abyss_lightstone",0,Block.FULL_BLOCK_AABB);
            setDefaultState(getDefaultState().withProperty(LIT,false));
        }

        @Override protected BlockStateContainer createBlockState() {return new BlockStateContainer(this,LIT);}
        @Override public int getMetaFromState(IBlockState state) {return state.getValue(LIT)?1:0;}
        @Override public IBlockState getStateFromMeta(int meta) {return getDefaultState().withProperty(LIT,(meta&1)!=0);}
        @Override public int getLightValue(IBlockState state,IBlockAccess world,BlockPos pos) {
            return state.getValue(LIT)?15:0;
        }
    }

    private static final class GreyCage extends Fixture {
        GreyCage() {
            super("grey_cage_lamp", 0, new AxisAlignedBB(.20, .08, .20, .80, 1, .80));
            setDefaultState(getDefaultState().withProperty(LIT, true));
        }

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, LIT); }

        // Old cage lamps used metadata zero and were always lit.
        @Override public int getMetaFromState(IBlockState state) { return state.getValue(LIT) ? 0 : 1; }
        @Override public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(LIT, (meta & 1) == 0);
        }

        @Override public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
            return state.getValue(LIT) ? 11 : 0;
        }
    }

    private static final class RedFixture extends WallFixture {
        RedFixture() {
            super("lair_red_torch", 0);
            setDefaultState(getDefaultState().withProperty(LIT, false));
        }

        @Override protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, BlockHorizontal.FACING, LIT);
        }

        @Override public IBlockState getStateFromMeta(int meta) {
            return super.getStateFromMeta(meta).withProperty(LIT, (meta & 4) != 0);
        }

        @Override public int getMetaFromState(IBlockState state) {
            return super.getMetaFromState(state) | (state.getValue(LIT) ? 4 : 0);
        }

        @Override public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
            return state.getValue(LIT) ? 15 : 0;
        }

        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() {
            return BlockRenderLayer.CUTOUT;
        }

        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            double side = 5.5 / 16, front = 6.85 / 16, bottom = 4.5 / 16;
            double top = (state.getValue(LIT) ? 15.8 : 12.05) / 16;
            switch (state.getValue(BlockHorizontal.FACING)) {
                case EAST: return new AxisAlignedBB(0, bottom, side, 1 - front, top, 1 - side);
                case SOUTH: return new AxisAlignedBB(side, bottom, 0, 1 - side, top, 1 - front);
                case WEST: return new AxisAlignedBB(front, bottom, side, 1, top, 1 - side);
                default: return new AxisAlignedBB(side, bottom, front, 1 - side, top, 1);
            }
        }
    }

    private static final class ValveFixture extends WallFixture {
        ValveFixture() { super("plague_valve", 0); }

        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return getBoundingBox(state,world,pos);
        }

        @Override public boolean hasTileEntity(IBlockState state) { return true; }
        @Override public TileEntity createTileEntity(World world, IBlockState state) { return new PumpValveTile(); }
        @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }

        @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                                  EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (hand != EnumHand.MAIN_HAND || player.isSpectator()) return false;
            if (!world.isRemote && world.getTileEntity(pos) instanceof PumpValveTile) {
                PumpValveTile tile = (PumpValveTile) world.getTileEntity(pos);
                if (!(world instanceof net.minecraft.world.WorldServer)
                        || !QueenDungeons.usePumpValve((net.minecraft.world.WorldServer)world, pos, player, tile)) tile.turn();
            }
            return true;
        }
    }

    private static final class Mural extends WallFixture {
        Mural(String name) { super(name, 0); }

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this,BlockHorizontal.FACING,MURAL_STATE); }
        @Override public IBlockState getStateFromMeta(int meta) { return super.getStateFromMeta(meta).withProperty(MURAL_STATE,Math.min(2,meta >> 2 & 3)); }
        @Override public int getMetaFromState(IBlockState s) { return super.getMetaFromState(s) | s.getValue(MURAL_STATE)<<2; }

        @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState s, EntityPlayer player,
                                                  EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (hand != EnumHand.MAIN_HAND || player.isSpectator()) return false;
            if (world instanceof net.minecraft.world.WorldServer) {
                return QueenDungeons.useOssuary((net.minecraft.world.WorldServer)world,pos,player);
            }
            return true;
        }

        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

        @Override public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos pos) {
            switch (s.getValue(BlockHorizontal.FACING)) {
                case NORTH: return new AxisAlignedBB(0,0,.98,1,1,1);
                case EAST: return new AxisAlignedBB(0,0,0,.02,1,1);
                case SOUTH: return new AxisAlignedBB(0,0,0,1,1,.02);
                default: return new AxisAlignedBB(.98,0,0,1,1,1);
            }
        }
    }

    private static final class PumpIndicator extends WallFixture {
        PumpIndicator(String id) {
            super(id, 0);
            setDefaultState(getDefaultState().withProperty(PUMP_ACTIVE, true));
        }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return this==PLAGUE_SIGHT || this==PLAGUE_OUTLET ? getBoundingBox(state,world,pos) : NULL_AABB;
        }
        @Override protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, BlockHorizontal.FACING, PUMP_ACTIVE);
        }
        @Override public IBlockState getStateFromMeta(int meta) {
            return super.getStateFromMeta(meta).withProperty(PUMP_ACTIVE, (meta & 4) == 0);
        }
        @Override public int getMetaFromState(IBlockState state) {
            return super.getMetaFromState(state) | (state.getValue(PUMP_ACTIVE) ? 0 : 4);
        }
    }

    private static final class CrownFixture extends Fixture {
        CrownFixture() {
            super("grey_web_crown",0,new AxisAlignedBB(0,.45,0,1,.55,1));
            setDefaultState(blockState.getBaseState().withProperty(CROWN_TILE,4));
        }
        @Override protected BlockStateContainer createBlockState() {return new BlockStateContainer(this,CROWN_TILE);}
        @Override public int getMetaFromState(IBlockState state) {return state.getValue(CROWN_TILE);}
        @Override public IBlockState getStateFromMeta(int meta) {return getDefaultState().withProperty(CROWN_TILE,meta>=0&&meta<9?meta:4);}
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() {return BlockRenderLayer.CUTOUT;}
    }

    private static final class StoryFixture extends WallFixture {
        StoryFixture(String id) { super(id,0,new AxisAlignedBB(0,0,0,1,1,1)); }
        @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    }

    private static class WallFixture extends Fixture {
        WallFixture(String id, float light) {
            this(id, light, new AxisAlignedBB(.08, .05, .08, .92, 1, .92));
        }

        WallFixture(String id, float light, AxisAlignedBB bounds) {
            super(id, light, bounds);
            setDefaultState(blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH));
        }

        @Override protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, BlockHorizontal.FACING);
        }

        @Override public IBlockState getStateFromMeta(int meta) { return onWall(this, EnumFacing.getHorizontal(meta & 3)); }
        @Override public int getMetaFromState(IBlockState state) { return state.getValue(BlockHorizontal.FACING).getHorizontalIndex(); }

        @Override public IBlockState withRotation(IBlockState state, Rotation rotation) {
            return state.withProperty(BlockHorizontal.FACING, rotation.rotate(state.getValue(BlockHorizontal.FACING)));
        }

        @Override public IBlockState withMirror(IBlockState state, Mirror mirror) {
            return withRotation(state, mirror.toRotation(state.getValue(BlockHorizontal.FACING)));
        }

        @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
                float hitX, float hitY, float hitZ, int meta, EntityLivingBase user) {
            return onWall(this, side.getAxis().isHorizontal() ? side : user.getHorizontalFacing().getOpposite());
        }

        @SideOnly(Side.CLIENT) @Override
        public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
            if ((this != WALL_TORCH && (this != RED_TORCH || !state.getValue(LIT))) || random.nextInt(3) != 0) return;
            EnumFacing face = state.getValue(BlockHorizontal.FACING);
            double x = pos.getX() + .5 - face.getFrontOffsetX() * .07;
            double z = pos.getZ() + .5 - face.getFrontOffsetZ() * .07;
            if (this == RED_TORCH) {
                world.spawnParticle(EnumParticleTypes.REDSTONE, x, pos.getY() + .91, z, 1, .13, .09);
            } else {
                world.spawnParticle(EnumParticleTypes.FLAME, x, pos.getY() + .91, z, 0, .012, 0);
            }
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, pos.getY() + .97, z, 0, .025, 0);
        }
    }
}
