package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpiderGate extends BlockContainer {
    public static final int WIDTH = 4;
    public static final int HEIGHT = 4;
    public static final int BOSS_WIDTH = 8;
    public static final int BOSS_HEIGHT = 7;
    public static final double POST = .36;
    public static final double TOP = .28;
    public static final double HINGE_DEPTH = .8;
    public static final double FRONT = .36;
    // A player touching the rear of the closed gate must be behind the opening sweep's hinge.
    public static final double BACK = HINGE_DEPTH;
    public static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "spider_gate");
    public static final SpiderGate BLOCK = new SpiderGate();
    public static final Item ITEM = new GateItem().setRegistryName(ID).setUnlocalizedName(NecroCraft.ID + ".spider_gate");

    private SpiderGate() {
        super(Material.IRON);
        setRegistryName(ID);
        setUnlocalizedName(NecroCraft.ID + ".spider_gate");
        setHardness(3.0F);
        setResistance(15.0F);
        setLightOpacity(0);
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) { event.getRegistry().register(BLOCK); }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) { event.getRegistry().register(ITEM); }

    static void registerTile() { GameRegistry.registerTileEntity(SpiderGateTile.class, ID); }

    static List<BlockPos> cells(BlockPos root, EnumFacing forward) {
        return cells(root, forward, false);
    }

    static List<BlockPos> cells(BlockPos root, EnumFacing forward, boolean grand) {
        int width = grand ? BOSS_WIDTH : WIDTH;
        int height = grand ? BOSS_HEIGHT : HEIGHT;
        List<BlockPos> positions = new ArrayList<>(width * height);
        EnumFacing right = forward.rotateY();
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) positions.add(root.up(row).offset(right, column));
        }
        return positions;
    }

    @Nullable
    static SpiderGateTile tile(IBlockAccess world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof SpiderGateTile ? (SpiderGateTile) tile : null;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) { return new SpiderGateTile(); }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.INVISIBLE; }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        SpiderGateTile part = tile(world, pos);
        return part == null ? 0 : part.fixtureLight();
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) { return false; }

    @Override
    public boolean isFullCube(IBlockState state) { return false; }

    @Override
    public int quantityDropped(Random random) { return 0; }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float hitX, float hitY, float hitZ) {
        if (!world.isRemote) {
            SpiderGateTile part = tile(world, pos);
            SpiderGateTile master = part == null ? null : part.master();
            if (master != null) master.openFor(player);
        }
        return true;
    }

    @Override
    public boolean isPassable(IBlockAccess world, BlockPos pos) {
        return leaf(world, pos) == null && lintel(world, pos) == null;
    }

    @Override
    @Nullable
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        AxisAlignedBB panel = leaf(world, pos);
        return panel == null ? lintel(world, pos) : panel;
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB bounds,
                                      List<AxisAlignedBB> collision, @Nullable Entity entity, boolean actual) {
        addCollisionBoxToList(pos, bounds, collision, leaf(world, pos));
        addCollisionBoxToList(pos, bounds, collision, lintel(world, pos));
    }

    @Override
    @Nullable
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        AxisAlignedBB leaf = leaf(world, pos);
        AxisAlignedBB frame = lintel(world, pos);
        RayTraceResult a = leaf == null ? null : rayTrace(pos, start, end, leaf);
        RayTraceResult b = frame == null ? null : rayTrace(pos, start, end, frame);
        if (a == null || b == null) return a == null ? b : a;
        return start.squareDistanceTo(a.hitVec) < start.squareDistanceTo(b.hitVec) ? a : b;
    }

    @Nullable
    private AxisAlignedBB leaf(IBlockAccess world, BlockPos pos) {
        SpiderGateTile part = tile(world, pos);
        if (part == null || !part.linked()) return FULL_BLOCK_AABB;
        SpiderGateTile root = part.master();
        float progress = root == null ? 0 : root.progress(0);
        int width = part.width();
        int column = part.column();
        // The collision plane widens with the swinging leaves; at 90 degrees only the jambs remain.
        double exposed = progress == 1 ? POST : progress == 0 ? width / 2.0
                : POST + (width / 2.0 - POST) * MathHelper.cos(progress * ((float) Math.PI / 2));
        double lo = Math.max(0, column < width / 2 ? 0 : width - exposed - column);
        double hi = Math.min(1, column < width / 2 ? exposed - column : 1);
        return hi > lo ? plane(part.forward().rotateY(), lo, hi, 0, 1) : null;
    }

    @Nullable
    private AxisAlignedBB lintel(IBlockAccess world, BlockPos pos) {
        SpiderGateTile tile = tile(world, pos);
        if (tile == null || !tile.linked() || pos.getY() - tile.root().getY() != tile.height() - 1) return null;
        return plane(tile.forward().rotateY(), 0, 1, 1 - TOP, 1);
    }

    private AxisAlignedBB plane(EnumFacing right, double lo, double hi, double bottom, double top) {
        if (right.getAxisDirection() == EnumFacing.AxisDirection.NEGATIVE) {
            double swap = lo;
            lo = 1 - hi;
            hi = 1 - swap;
        }
        return right.getAxis() == EnumFacing.Axis.X
                ? new AxisAlignedBB(lo, bottom, FRONT, hi, top, BACK)
                : new AxisAlignedBB(FRONT, bottom, lo, BACK, top, hi);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        SpiderGateTile part = tile(world, pos);
        if (!world.isRemote && part != null && part.linked() && !part.removing) {
            List<SpiderGateTile> group = new ArrayList<>();
            for (BlockPos cell : cells(part.root(), part.forward(), part.grand())) {
                if (!world.isBlockLoaded(cell) || cell.equals(pos)) continue;
                SpiderGateTile next = tile(world, cell);
                if (next != null && next.linked() && part.root().equals(next.root())) {
                    next.removing = true;
                    group.add(next);
                }
            }
            for (SpiderGateTile next : group) world.setBlockToAir(next.getPos());
        }
        super.breakBlock(world, pos, state);
        if (!world.isRemote && part != null && part.fixtureLight() > 0) world.checkLightFor(EnumSkyBlock.BLOCK, pos);
    }

    private static final class GateItem extends Item {
        GateItem() { setMaxStackSize(16); }

        @Override
        public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing face,
                                          float hitX, float hitY, float hitZ) {
            if (face != EnumFacing.UP) return EnumActionResult.PASS;
            if (world.isRemote) return EnumActionResult.SUCCESS;
            BlockPos root = pos.up();
            EnumFacing forward = player.getHorizontalFacing();
            List<BlockPos> cells = cells(root, forward);
            ItemStack stack = player.getHeldItem(hand);
            List<BlockSnapshot> snapshots = new ArrayList<>(cells.size());
            for (BlockPos cell : cells) {
                if (cell.getY() >= world.getHeight() || !world.isBlockLoaded(cell)
                        || !world.getWorldBorder().contains(cell) || world.getBlockState(cell).getBlock() != Blocks.AIR
                        || !world.isBlockModifiable(player, cell) || !player.canPlayerEdit(cell, face, stack)
                        || !world.checkNoEntityCollision(new AxisAlignedBB(cell))) return badSpace(player);
                snapshots.add(BlockSnapshot.getBlockSnapshot(world, cell, 2));
            }
            int placed = 0;
            for (BlockPos cell : cells) {
                if (!world.setBlockState(cell, BLOCK.getDefaultState(), 2)) break;
                placed++;
                SpiderGateTile tile = tile(world, cell);
                if (tile == null) break;
                tile.link(root, forward);
            }
            if (placed != cells.size() || tile(world, cells.get(cells.size() - 1)) == null
                    || ForgeEventFactory.onPlayerMultiBlockPlace(player, snapshots, face, hand).isCanceled()) {
                for (int i = 0; i < placed; i++) {
                    SpiderGateTile tile = tile(world, cells.get(i));
                    if (tile != null) tile.removing = true;
                }
                for (int i = placed - 1; i >= 0; i--) {
                    if (world.getBlockState(cells.get(i)).getBlock() == BLOCK) snapshots.get(i).restore(true, false);
                }
                return badSpace(player);
            }
            for (BlockPos cell : cells) {
                SpiderGateTile tile = tile(world, cell);
                if (tile != null) tile.sync();
            }
            if (!player.capabilities.isCreativeMode) stack.shrink(1);
            return EnumActionResult.SUCCESS;
        }

        private EnumActionResult badSpace(EntityPlayer player) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.spider_gate.space"), true);
            return EnumActionResult.FAIL;
        }
    }
}
