package studio.osx2.necrocraft;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The 40 pieces of tavern furniture of the Copper Mug. The Blockbench models come from docs/art/tavern_furniture.js.
 * Tables, benches and settles join end to end, lamps light and go out, cupboards open, you can sit on every seat.
 * Nothing here ticks, so a hall full of them costs nothing.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class TavernFurniture {
    static final PropertyBool LINK_L = PropertyBool.create("link_l"), LINK_R = PropertyBool.create("link_r"), ON = PropertyBool.create("on");

    private enum Kind { PLAIN, LINK, LIGHT, OPEN, FULL }

    private static final java.util.Map<String, Block> BY_NAME = new java.util.LinkedHashMap<String, Block>();

    // name, kind, box in 1/16 (minX,minY,minZ,maxX,maxY,maxZ, facing north), seat height in 1/16 (0 = no seat), light when on, collides
    private static Block add(String name, Kind kind, double[] box, double seat, int light, boolean collides) {
        Def def = new Def(name, kind, box, seat, light, collides);
        Block block = kind == Kind.LINK ? new Linked(def) : kind == Kind.PLAIN ? new Piece(def) : new Toggled(def);
        BY_NAME.put(name, block);
        return block;
    }

    private static double[] b(double a, double b, double c, double d, double e, double f) { return new double[]{a, b, c, d, e, f}; }

    public static final Block CHAIR = add("tavern_chair", Kind.PLAIN, b(2, 0, 2, 14, 16, 14), 10, 0, true);
    public static final Block STOOL = add("tavern_stool", Kind.PLAIN, b(3.5, 0, 3.5, 12.5, 10.5, 12.5), 10.5, 0, true);
    public static final Block BENCH = add("tavern_bench", Kind.LINK, b(0, 0, 3.5, 16, 9, 12.5), 9, 0, true);
    public static final Block ARMCHAIR = add("tavern_armchair", Kind.PLAIN, b(0, 0, 2, 16, 16, 14), 11, 0, true);
    public static final Block BAR_STOOL = add("tavern_bar_stool", Kind.PLAIN, b(3.5, 0, 3.5, 12.5, 14.5, 12.5), 14.5, 0, true);
    public static final Block SETTLE = add("tavern_settle", Kind.LINK, b(0, 0, 3, 16, 16, 14), 9, 0, true);
    public static final Block THRONE = add("tavern_throne", Kind.PLAIN, b(0, 0, 1.5, 16, 16, 14.5), 8.5, 0, true);
    public static final Block TABLE = add("tavern_table", Kind.LINK, b(0, 0, 0.4, 16, 15.6, 15.6), 0, 0, true);
    public static final Block ROUND_TABLE = add("tavern_round_table", Kind.PLAIN, b(0.6, 0, 0.6, 15.4, 15.2, 15.4), 0, 0, true);
    public static final Block BAR_COUNTER = add("tavern_bar_counter", Kind.LINK, b(0, 0, 0, 16, 14.6, 16), 0, 0, true);
    public static final Block SIDE_TABLE = add("tavern_side_table", Kind.PLAIN, b(2, 0, 2, 14, 14.2, 14), 0, 0, true);
    public static final Block DESK = add("tavern_desk", Kind.PLAIN, b(0, 0, 2, 16, 16, 14), 0, 0, true);
    public static final Block SERVING_CART = add("tavern_serving_cart", Kind.PLAIN, b(0, 0, 1, 16, 16, 15), 0, 0, true);
    public static final Block KEG = add("tavern_keg", Kind.PLAIN, b(2.7, 0, 2.7, 13.3, 14.6, 13.3), 0, 0, true);
    public static final Block KEG_STACK = add("tavern_keg_stack", Kind.PLAIN, b(0.2, 0, 0.4, 15.8, 14, 15), 0, 0, true);
    public static final Block BARREL_OPEN = add("tavern_barrel_open", Kind.PLAIN, b(2.6, 0, 2.6, 13.4, 12, 13.4), 0, 0, true);
    public static final Block CRATE = add("tavern_crate", Kind.PLAIN, b(0.6, 0, 0.6, 15.4, 16, 15.4), 0, 0, true);
    public static final Block WINE_RACK = add("tavern_wine_rack", Kind.PLAIN, b(0, 0, 3, 16, 16, 13), 0, 0, true);
    public static final Block CUPBOARD = add("tavern_cupboard", Kind.OPEN, b(0, 0, 1.2, 16, 16, 14), 0, 0, true);
    public static final Block WARDROBE = add("tavern_wardrobe", Kind.OPEN, b(0, 0, 1, 16, 16, 14), 0, 0, true);
    public static final Block CHEST = add("tavern_chest", Kind.OPEN, b(0.6, 0, 2.6, 15.4, 13, 13.4), 0, 0, true);
    public static final Block SHELF = add("tavern_shelf", Kind.PLAIN, b(0, 0, 8.4, 16, 16, 15.5), 0, 0, true);
    public static final Block BOOKSHELF = add("tavern_bookshelf", Kind.PLAIN, b(0, 0, 7.5, 16, 16, 15), 0, 0, true);
    public static final Block HANGING_LANTERN = add("tavern_hanging_lantern", Kind.LIGHT, b(5, 1, 5, 11, 16, 11), 0, 15, false);
    public static final Block FLOOR_LAMP = add("tavern_floor_lamp", Kind.LIGHT, b(4, 0, 4, 12, 16, 12), 0, 14, true);
    public static final Block CHANDELIER = add("tavern_chandelier", Kind.LIGHT, b(1, 5.8, 1, 15, 16, 15), 0, 15, false);
    public static final Block IRON_CHANDELIER = add("tavern_iron_chandelier", Kind.LIGHT, b(2, 8, 2, 14, 16, 14), 0, 15, false);
    public static final Block CANDELABRA = add("tavern_candelabra", Kind.LIGHT, b(2.6, 0, 4.5, 13.4, 14, 11.5), 0, 13, false);
    public static final Block SCONCE = add("tavern_sconce", Kind.LIGHT, b(5, 5, 8.8, 11, 14, 15), 0, 13, false);
    public static final Block CANDLE_PLATE = add("tavern_candle_plate", Kind.LIGHT, b(4, 0, 4, 12, 6, 12), 0, 10, false);
    public static final Block BRAZIER = add("tavern_brazier", Kind.LIGHT, b(1.5, 0, 1.5, 14.5, 15.5, 14.5), 0, 15, true);
    public static final Block SIGN_MUG = add("tavern_sign_mug", Kind.PLAIN, b(2.6, 3.6, 1.5, 13.4, 14.8, 16), 0, 0, false);
    public static final Block SIGN_SWORD = add("tavern_sign_sword", Kind.PLAIN, b(2.6, 3.6, 1.5, 13.4, 14.8, 16), 0, 0, false);
    public static final Block MENU_BOARD = add("tavern_menu_board", Kind.PLAIN, b(1.4, 0, 5, 14.6, 16, 11), 0, 0, true);
    public static final Block ANTLERS = add("tavern_antlers", Kind.PLAIN, b(1.2, 3.5, 9.8, 14.8, 16, 15), 0, 0, false);
    public static final Block WALL_CLOCK = add("tavern_wall_clock", Kind.PLAIN, b(3.5, 0, 12.2, 12.5, 12.5, 14.6), 0, 0, false);
    public static final Block MUG = add("tavern_mug", Kind.FULL, b(5.8, 0, 5.8, 11.8, 5, 10.7), 0, 0, false);
    public static final Block PLATE = add("tavern_plate", Kind.FULL, b(2.6, 0, 2.6, 13.4, 3, 13.4), 0, 0, false);
    public static final Block LUTE = add("tavern_lute", Kind.PLAIN, b(3, 0, 2, 13, 3, 16), 0, 0, false);
    public static final Block DICE_BOARD = add("tavern_dice_board", Kind.PLAIN, b(0.6, 0, 0.6, 15.4, 2, 15.4), 0, 0, false);

    public static final Block BED = add("tavern_bed", Kind.PLAIN, b(1,0,1,15,12,15), 0, 0, true);
    public static final Block HAY_BED = add("tavern_hay_bed", Kind.PLAIN, b(1,0,1.2,15,5,14.8), 0, 0, true);
    public static final Block CRADLE = add("tavern_cradle", Kind.PLAIN, b(1.5,0,3.5,14.5,8,12.5), 0, 0, true);
    public static final Block COOKING_POT = add("tavern_cooking_pot", Kind.PLAIN, b(3,0,3,13,14.2,13), 0, 12, true);
    public static final Block SPIT_ROAST = add("tavern_spit_roast", Kind.PLAIN, b(1,0,5.5,16,13,10.5), 0, 13, true);
    public static final Block BREAD_OVEN = add("tavern_bread_oven", Kind.PLAIN, b(1,0,2.2,15,16,15), 0, 12, true);
    public static final Block BUTCHER_BLOCK = add("tavern_butcher_block", Kind.PLAIN, b(2.5,0,2.5,13.5,14.5,13.5), 0, 0, true);
    public static final Block MEAT_RACK = add("tavern_meat_rack", Kind.PLAIN, b(1,0,6,15,16,10), 0, 0, true);
    public static final Block HERB_BUNDLE = add("tavern_herb_bundle", Kind.PLAIN, b(4.6,3,4.6,11.4,16,11.4), 0, 0, false);
    public static final Block APPLE_BASKET = add("tavern_apple_basket", Kind.PLAIN, b(2.6,0,2.6,13.4,12,13.4), 0, 0, true);
    public static final Block FORGE = add("tavern_forge", Kind.PLAIN, b(0,0,3,16,16,15), 0, 13, true);
    public static final Block ANVIL = add("tavern_anvil", Kind.PLAIN, b(0,0,4,15.5,11.4,12), 0, 0, true);
    public static final Block GRINDSTONE = add("tavern_grindstone", Kind.PLAIN, b(1.5,0,3,16,11,13), 0, 0, true);
    public static final Block SPINNING_WHEEL = add("tavern_spinning_wheel", Kind.PLAIN, b(2,0,3,14.5,11.5,13), 0, 0, true);
    public static final Block LOOM = add("tavern_loom", Kind.PLAIN, b(1,0,2.4,15,16,5), 0, 0, true);
    public static final Block ALCHEMY_TABLE = add("tavern_alchemy_table", Kind.PLAIN, b(1,0,3,15,16,13), 0, 0, true);
    public static final Block MORTAR = add("tavern_mortar", Kind.PLAIN, b(5,0,5,11,9.8,11), 0, 0, false);
    public static final Block SCALES = add("tavern_scales", Kind.PLAIN, b(1,0,5,15,10,11), 0, 0, false);
    public static final Block QUEST_BOARD = add("tavern_quest_board", Kind.PLAIN, b(0.5,0.5,12.6,15.5,15.5,14.8), 0, 0, false);
    public static final Block MAP_TABLE = add("tavern_map_table", Kind.PLAIN, b(0,0,0,16,16,16), 0, 0, true);
    public static final Block GLOBE = add("tavern_globe", Kind.PLAIN, b(3.8,0,3.8,12.2,13.4,12.2), 0, 0, false);
    public static final Block LECTERN = add("tavern_lectern", Kind.PLAIN, b(2,0,2,14,13.5,13), 0, 0, true);
    public static final Block CHESS_TABLE = add("tavern_chess_table", Kind.PLAIN, b(1,0,1,15,15,15), 0, 0, true);
    public static final Block TRAINING_DUMMY = add("tavern_training_dummy", Kind.PLAIN, b(1,0,3,15,16,13), 0, 0, true);
    public static final Block WEAPON_RACK = add("tavern_weapon_rack", Kind.PLAIN, b(0.5,0,11.6,15.5,14,14.5), 0, 0, true);
    public static final Block ARMOR_STAND = add("tavern_armor_stand", Kind.PLAIN, b(2,0,3,14,16,13), 0, 0, true);
    public static final Block SHIELD_WALL = add("tavern_shield_wall", Kind.PLAIN, b(1,3,12.3,15,13,14), 0, 0, false);
    public static final Block BANNER_POLE = add("tavern_banner_pole", Kind.PLAIN, b(2,0,4,14,16,12), 0, 0, true);
    public static final Block TAPESTRY = add("tavern_tapestry", Kind.PLAIN, b(0,1,13,16,16,14.8), 0, 0, false);
    public static final Block WALL_MIRROR = add("tavern_wall_mirror", Kind.PLAIN, b(3,1,13.3,13,15,15), 0, 0, false);
    public static final Block CANDLE_STAND = add("tavern_candle_stand", Kind.LIGHT, b(4,0,4,12,16,12), 0, 12, true);
    public static final Block TORCH_BRACKET = add("tavern_torch_bracket", Kind.LIGHT, b(6,2,9,10,15.5,15), 0, 14, false);
    public static final Block SHUTTERS = add("tavern_shutters", Kind.PLAIN, b(0,1,13,16,15,14.8), 0, 0, false);
    public static final Block HEARTH = add("tavern_hearth", Kind.PLAIN, b(0,0,1,16,16,16), 0, 15, true);
    public static final Block WASH_BASIN = add("tavern_wash_basin", Kind.PLAIN, b(2,0,2,14,15,14), 0, 0, true);
    public static final Block BATH_TUB = add("tavern_bath_tub", Kind.PLAIN, b(0,0,1.8,16,12,14.2), 0, 0, true);
    public static final Block HAY_BALE = add("tavern_hay_bale", Kind.PLAIN, b(1,0,2.8,15,14.5,13.2), 0, 0, true);
    public static final Block SACK_PILE = add("tavern_sack_pile", Kind.PLAIN, b(1,0,2,15,10.6,15), 0, 0, true);
    public static final Block FIREWOOD_STACK = add("tavern_firewood_stack", Kind.PLAIN, b(0.6,0,2,15.4,14.4,14), 0, 0, true);
    public static final Block RUG = add("tavern_rug", Kind.PLAIN, b(0.5,0,1,15.5,1.4,15), 0, 0, false);

    private static final Block[] BLOCKS = BY_NAME.values().toArray(new Block[0]);

    private TavernFurniture() {}

    /** The block of a piece by its short name, for the builders ("table", "chair"...). */
    public static Block named(String shortName) { return BY_NAME.get("tavern_" + shortName); }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) { event.getRegistry().registerAll(BLOCKS); }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        for (Block block : BLOCKS) event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        @SubscribeEvent
        public static void register(ModelRegistryEvent event) {
            for (Block block : BLOCKS)
                ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), 0,
                        new net.minecraft.client.renderer.block.model.ModelResourceLocation(block.getRegistryName(), "inventory"));
        }
    }

    public static boolean isSeat(Block block) { return block instanceof Piece && ((Piece) block).def.seat > 0; }

    public static boolean isFurniture(Block block) { return block instanceof Piece; }

    /** How high above the block's floor a sitter's seat is, in blocks. */
    public static double seatHeight(Block block) { return block instanceof Piece ? ((Piece) block).def.seat : 0; }

    /** A state for a builder: the piece turned to a side, lit or open as asked. */
    public static IBlockState place(String shortName, EnumFacing facing, boolean on) {
        Block block = named(shortName);
        IBlockState state = block.getDefaultState().withProperty(BlockHorizontal.FACING, facing);
        return block instanceof Toggled ? state.withProperty(ON, on) : state;
    }

    private static final class Def {
        final String name;
        final Kind kind;
        final AxisAlignedBB box;
        final double seat;
        final int light;
        final boolean collides;

        Def(String name, Kind kind, double[] b, double seat, int light, boolean collides) {
            this.name = name;
            this.kind = kind;
            this.box = new AxisAlignedBB(b[0] / 16, b[1] / 16, b[2] / 16, b[3] / 16, b[4] / 16, b[5] / 16);
            this.seat = seat / 16;
            this.light = light;
            this.collides = collides;
        }

        boolean wall() {
            return name.endsWith("sconce") || name.endsWith("shelf") || name.endsWith("sign_mug") || name.endsWith("sign_sword") || name.endsWith("antlers") || name.endsWith("clock")
                    || name.endsWith("quest_board") || name.endsWith("tapestry") || name.endsWith("wall_mirror") || name.endsWith("shield_wall")
                    || name.endsWith("torch_bracket") || name.endsWith("shutters") || name.endsWith("weapon_rack");
        }
    }

    /** A piece with a facing only. */
    private static class Piece extends Block {
        final Def def;

        Piece(Def def) {
            super(Material.WOOD);
            this.def = def;
            setRegistryName(NecroCraft.ID, def.name);
            setUnlocalizedName(NecroCraft.ID + "." + def.name);
            setHardness(1F);
            setSoundType(def.name.contains("lantern") || def.name.contains("candel") || def.name.contains("brazier") || def.name.contains("chandelier")
                    || def.name.contains("sconce") || def.name.contains("lamp") ? SoundType.METAL : SoundType.WOOD);
            setLightOpacity(0);
            setCreativeTab(CreativeTabs.DECORATIONS);
            setDefaultState(startState(blockState.getBaseState()));
        }

        IBlockState startState(IBlockState base) { return base.withProperty(BlockHorizontal.FACING, EnumFacing.NORTH); }

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, new IProperty[]{BlockHorizontal.FACING}); }

        @Override public IBlockState getStateFromMeta(int meta) { return startState(getDefaultState()).withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta & 3)); }

        @Override public int getMetaFromState(IBlockState state) { return state.getValue(BlockHorizontal.FACING).getHorizontalIndex(); }

        @Override public IBlockState withRotation(IBlockState state, Rotation rotation) {
            return state.withProperty(BlockHorizontal.FACING, rotation.rotate(state.getValue(BlockHorizontal.FACING)));
        }

        @Override public IBlockState withMirror(IBlockState state, Mirror mirror) { return state.withRotation(mirror.toRotation(state.getValue(BlockHorizontal.FACING))); }

        /** Seats and cupboards face the builder; lines of tables follow the builder's gaze; wall pieces put their back on the wall clicked. */
        @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta,
                EntityLivingBase placer, EnumHand hand) {
            EnumFacing look = placer.getHorizontalFacing();
            EnumFacing face = def.kind == Kind.LINK && def.seat == 0 || def.name.equals("tavern_bench") ? look : look.getOpposite();
            if (def.wall() && side.getAxis().isHorizontal()) face = side;
            return startState(getDefaultState()).withProperty(BlockHorizontal.FACING, face);
        }

        AxisAlignedBB turned(IBlockState state) {
            AxisAlignedBB s = def.box;
            switch (state.getValue(BlockHorizontal.FACING)) {
                case EAST: return new AxisAlignedBB(1 - s.maxZ, s.minY, s.minX, 1 - s.minZ, s.maxY, s.maxX);
                case SOUTH: return new AxisAlignedBB(1 - s.maxX, s.minY, 1 - s.maxZ, 1 - s.minX, s.maxY, 1 - s.minZ);
                case WEST: return new AxisAlignedBB(s.minZ, s.minY, 1 - s.maxX, s.maxZ, s.maxY, 1 - s.minX);
                default: return s;
            }
        }

        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return turned(state); }

        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return def.collides ? turned(state) : NULL_AABB;
        }

        @Override public boolean isOpaqueCube(IBlockState state) { return false; }

        @Override public boolean isFullCube(IBlockState state) { return false; }

        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) { return BlockFaceShape.UNDEFINED; }

        @SideOnly(Side.CLIENT)
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

        @Override public int getLightValue(IBlockState state) { return def.light; }

        @Override public void onBlockClicked(World world, BlockPos pos, EntityPlayer player) {
            if (def.name.endsWith("training_dummy")) TavernUses.hitDummy(world, pos, player);
        }

        @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                EnumFacing side, float hx, float hy, float hz) {
            if (hand != EnumHand.MAIN_HAND || player.isSneaking() || player.isSpectator()) return false;
            return use(world, pos, state, player);
        }

        boolean use(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
            if (def.seat > 0) return sit(world, pos, player);
            String n = def.name.substring("tavern_".length());
            if (TavernUses.use(n, world, pos, state, player)) return true;
            if (n.equals("bookshelf") || n.equals("menu_board") || n.equals("sign_mug") || n.equals("sign_sword")) return talk(world, player, "necrocraft.tavern.rumor." + world.rand.nextInt(8), null);
            if (n.equals("wall_clock")) {
                long t = (world.getWorldTime() + 6000) % 24000;
                return talk(world, player, "necrocraft.tavern.clock", new Object[]{String.format("%02d:%02d", t / 1000, t % 1000 * 60 / 1000)});
            }
            if (n.equals("dice_board")) {
                int a = 1 + world.rand.nextInt(6), c = 1 + world.rand.nextInt(6);
                if (!world.isRemote) world.playSound(null, pos, SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON, SoundCategory.BLOCKS, .8F, 1.4F);
                return talk(world, player, "necrocraft.tavern.dice", new Object[]{a, c});
            }
            if (n.equals("lute")) {
                float pitch = (float) Math.pow(2, (new int[]{0, 2, 4, 7, 9, 12, 7, 4}[world.rand.nextInt(8)] - 5) / 12D);
                if (!world.isRemote) world.playSound(null, pos, SoundEvents.BLOCK_NOTE_HARP, SoundCategory.BLOCKS, 1.2F, pitch);
                return true;
            }
            if (n.startsWith("keg") || n.equals("barrel_open")) {
                if (!world.isRemote) world.playSound(null, pos, SoundEvents.ITEM_BUCKET_FILL, SoundCategory.BLOCKS, .5F, 1.5F);
                return talk(world, player, "necrocraft.tavern.keg", null);
            }
            if (n.equals("wine_rack") || n.equals("shelf")) {
                if (!world.isRemote) world.playSound(null, pos, SoundEvents.BLOCK_GLASS_HIT, SoundCategory.BLOCKS, .6F, 1.2F);
                return true;
            }
            if (n.equals("crate")) {
                if (!world.isRemote) world.playSound(null, pos, SoundEvents.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, .6F, 1F);
                return true;
            }
            return false;
        }

        private boolean talk(World world, EntityPlayer player, String key, Object[] args) {
            if (!world.isRemote) player.sendStatusMessage(args == null ? new TextComponentTranslation(key) : new TextComponentTranslation(key, args), true);
            return true;
        }

        private boolean sit(World world, BlockPos pos, EntityPlayer player) {
            if (world.isRemote) return true;
            if (player.isRiding()) return true;
            List<EntityTavernSeat> taken = world.getEntitiesWithinAABB(EntityTavernSeat.class, new AxisAlignedBB(pos));
            if (!taken.isEmpty()) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.tavern.taken"), true);
                return true;
            }
            // The rider's feet hang about 0.45 below the cushion; the player model is lifted 0.35 above the seat entity.
            EntityTavernSeat seat = new EntityTavernSeat(world, pos, pos.getX() + .5, pos.getY() + def.seat - .1, pos.getZ() + .5);
            world.spawnEntity(seat);
            player.startRiding(seat, true);
            return true;
        }
    }

    /** A piece that joins a neighbour of its own kind along its length. */
    private static final class Linked extends Piece {
        Linked(Def def) { super(def); }

        @Override IBlockState startState(IBlockState base) { return base.withProperty(BlockHorizontal.FACING, EnumFacing.NORTH).withProperty(LINK_L, false).withProperty(LINK_R, false); }

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, new IProperty[]{BlockHorizontal.FACING, LINK_L, LINK_R}); }

        @Override public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
            EnumFacing face = state.getValue(BlockHorizontal.FACING);
            return state.withProperty(LINK_L, joins(world, pos.offset(face.rotateYCCW()), face)).withProperty(LINK_R, joins(world, pos.offset(face.rotateY()), face));
        }

        private boolean joins(IBlockAccess world, BlockPos at, EnumFacing face) {
            IBlockState other = world.getBlockState(at);
            return other.getBlock() == this && other.getValue(BlockHorizontal.FACING).getAxis() == face.getAxis();
        }
    }

    /** A piece with two looks: a lamp lit or out, a cupboard open or shut, a mug full or empty. */
    private static final class Toggled extends Piece {
        Toggled(Def def) { super(def); }

        @Override IBlockState startState(IBlockState base) {
            return base.withProperty(BlockHorizontal.FACING, EnumFacing.NORTH).withProperty(ON, def.kind != Kind.OPEN);
        }

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, new IProperty[]{BlockHorizontal.FACING, ON}); }

        @Override public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(ON, (meta & 4) != 0);
        }

        @Override public int getMetaFromState(IBlockState state) { return state.getValue(BlockHorizontal.FACING).getHorizontalIndex() | (state.getValue(ON) ? 4 : 0); }

        @Override public int getLightValue(IBlockState state) { return def.kind == Kind.LIGHT && state.getValue(ON) ? def.light : 0; }

        @Override boolean use(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
            boolean on = state.getValue(ON);
            SoundEvent sound;
            float pitch;
            switch (def.kind) {
                case LIGHT: sound = on ? SoundEvents.BLOCK_FIRE_EXTINGUISH : SoundEvents.ITEM_FLINTANDSTEEL_USE; pitch = on ? 1.6F : 1F; break;
                case OPEN:
                    sound = def.name.endsWith("chest") ? (on ? SoundEvents.BLOCK_CHEST_CLOSE : SoundEvents.BLOCK_CHEST_OPEN)
                            : (on ? SoundEvents.BLOCK_WOODEN_DOOR_CLOSE : SoundEvents.BLOCK_WOODEN_DOOR_OPEN);
                    pitch = 1.1F; break;
                default:
                    sound = def.name.endsWith("mug") ? (on ? SoundEvents.ENTITY_GENERIC_DRINK : SoundEvents.ITEM_BOTTLE_FILL) : (on ? SoundEvents.ENTITY_GENERIC_EAT : SoundEvents.BLOCK_WOOD_PLACE);
                    pitch = on ? .9F : 1.2F;
            }
            if (world.isRemote) return true;
            world.setBlockState(pos, state.withProperty(ON, !on), 3);
            world.playSound(null, pos, sound, SoundCategory.BLOCKS, .6F, pitch);
            return true;
        }
    }
}
