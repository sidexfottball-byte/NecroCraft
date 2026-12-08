package studio.osx2.necrocraft;

import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockRail;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockStone;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityMinecartEmpty;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * The mine that hides a lair gate: a stone mound with a timbered tunnel, rails and a cart. The gate stands at the far
 * end of the tunnel, so that going into the lair is going down the mine. The look follows the kind of lair.
 *
 * <p>Local coordinates: x to the right of the gate's facing, z forward from the gate (the visitor comes from negative z),
 * y up from the gate's base.
 */
final class MineGate {
    static final int HALF = 4, FRONT = -8, BACK = 2, FLOOR = -1, TOP = 6;

    private MineGate() {}

    private static int hash(int x, int y, int z) {
        int h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791);
        return Math.floorMod(h ^ (h >>> 15), 100);
    }

    /** The highest wall block of the mound at a lateral offset. */
    static int top(int lx) {
        int a = Math.abs(lx);
        return a >= 4 ? 3 : a == 3 ? 4 : a == 2 ? 5 : 6;
    }

    static boolean frameRow(int lz) { return lz == -7 || lz == -5 || lz == -3 || lz == -1; }

    /** Whether a cell belongs to the corridor that the gate sits at the end of (air, the portal's own cell row included). */
    static boolean corridor(int lx, int y, int lz) {
        return Math.abs(lx) <= 2 && y >= 0 && y <= 3 && lz >= -7 && lz <= 0;
    }

    private static IBlockState wall(LairPortalKind kind, int h) {
        switch (kind) {
            case CRIMSON:
                return h < 35 ? Blocks.NETHER_BRICK.getDefaultState() : h < 60 ? Blocks.RED_NETHER_BRICK.getDefaultState()
                        : h < 85 ? Blocks.NETHERRACK.getDefaultState() : Blocks.MAGMA.getDefaultState();
            case PLAGUE:
                return h < 40 ? Blocks.MOSSY_COBBLESTONE.getDefaultState() : h < 65 ? Blocks.COBBLESTONE.getDefaultState()
                        : h < 90 ? Blocks.STONEBRICK.getDefaultState().withProperty(net.minecraft.block.BlockStoneBrick.VARIANT, net.minecraft.block.BlockStoneBrick.EnumType.MOSSY)
                        : Blocks.SLIME_BLOCK.getDefaultState();
            case VOID:
                return h < 40 ? Blocks.OBSIDIAN.getDefaultState() : h < 70 ? Blocks.PURPUR_BLOCK.getDefaultState()
                        : h < 90 ? Blocks.END_BRICKS.getDefaultState() : Blocks.COAL_BLOCK.getDefaultState();
            case ABYSS:
                return h < 35 ? Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE)
                        : h < 65 ? Blocks.STONE.getDefaultState() : h < 85 ? Blocks.COBBLESTONE.getDefaultState() : Blocks.COAL_ORE.getDefaultState();
            default:
                return h < 38 ? Blocks.COBBLESTONE.getDefaultState() : h < 62 ? Blocks.MOSSY_COBBLESTONE.getDefaultState()
                        : h < 80 ? Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE)
                        : h < 92 ? Blocks.STONE.getDefaultState() : Blocks.COAL_ORE.getDefaultState();
        }
    }

    private static BlockPlanks.EnumType wood(LairPortalKind kind) {
        switch (kind) {
            case CRIMSON: return BlockPlanks.EnumType.DARK_OAK;
            case PLAGUE: return BlockPlanks.EnumType.JUNGLE;
            case VOID: return BlockPlanks.EnumType.DARK_OAK;
            case ABYSS: return BlockPlanks.EnumType.SPRUCE;
            default: return BlockPlanks.EnumType.OAK;
        }
    }

    private static IBlockState fence(LairPortalKind kind) {
        switch (wood(kind)) {
            case DARK_OAK: return Blocks.DARK_OAK_FENCE.getDefaultState();
            case JUNGLE: return Blocks.JUNGLE_FENCE.getDefaultState();
            case SPRUCE: return Blocks.SPRUCE_FENCE.getDefaultState();
            default: return Blocks.OAK_FENCE.getDefaultState();
        }
    }

    /**
     * The block the mine wants at a local cell, or null when the cell is outside the mine or left as it is. Air means
     * "clear this cell". The rails run along the facing axis; {@code eastWest} picks their shape.
     */
    @Nullable
    static IBlockState blockAt(LairPortalKind kind, int lx, int y, int lz, boolean eastWest, int salt) {
        if (Math.abs(lx) > HALF || lz < FRONT + 1 || lz > BACK || y < FLOOR || y > TOP) return null;
        int h = hash(lx + salt, y, lz - salt);
        if (y == FLOOR) return kind == LairPortalKind.PLAGUE && h < 25 ? Blocks.MOSSY_COBBLESTONE.getDefaultState()
                : h < 30 ? Blocks.GRAVEL.getDefaultState() : h < 55 ? Blocks.COBBLESTONE.getDefaultState() : Blocks.STONE.getDefaultState();
        if (corridor(lx, y, lz)) {
            if (frameRow(lz)) {
                if (y == 3) return Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT, wood(kind));
                if (Math.abs(lx) == 2 && y <= 2) return fence(kind);
            }
            if (y == 0 && lx == 0 && lz <= -1) return Blocks.RAIL.getDefaultState().withProperty(BlockRail.SHAPE,
                    eastWest ? BlockRail.EnumRailDirection.EAST_WEST : BlockRail.EnumRailDirection.NORTH_SOUTH);
            if (y == 0 && Math.abs(lx) == 2 && (lz == -2 || lz == -4) && h < 70)
                return kind == LairPortalKind.CRIMSON ? Blocks.QUARTZ_ORE.getDefaultState() : h < 35 ? Blocks.COAL_ORE.getDefaultState() : Blocks.IRON_ORE.getDefaultState();
            return Blocks.AIR.getDefaultState();
        }
        if (y > top(lx)) return null;
        // The entrance arch is timbered and the ceiling above the tunnel is planked on every frame.
        if (lz == -7 && Math.abs(lx) == 3 && y <= 3) return Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT, wood(kind));
        if (y == 4 && Math.abs(lx) <= 2 && frameRow(lz)) return Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT, wood(kind));
        return wall(kind, h);
    }

    /** Builds the mine around a gate that has just been placed. Does nothing where the ground is wet or unloaded. */
    static void build(WorldServer world, BlockPos base, EnumFacing facing, LairPortalKind kind) {
        EnumFacing right = facing.rotateY();
        boolean eastWest = facing.getAxis() == EnumFacing.Axis.X;
        BlockPos a = at(base, facing, right, -HALF - 1, FLOOR - 8, FRONT - 7), b = at(base, facing, right, HALF + 1, TOP + 1, BACK + 1);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), 1, Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.min(250, TOP + base.getY() + 2), Math.max(a.getZ(), b.getZ()));
        if (!world.isAreaLoaded(min, max)) return;
        int salt = Math.floorMod((int) base.toLong(), 97);
        for (int lx = -HALF; lx <= HALF; lx++)
            for (int lz = FRONT + 1; lz <= BACK; lz++)
                for (int y = FLOOR; y <= TOP; y++)
                    if (world.getBlockState(at(base, facing, right, lx, y, lz)).getMaterial().isLiquid()) return;
        for (int lx = -HALF; lx <= HALF; lx++) {
            for (int lz = FRONT + 1; lz <= BACK; lz++) {
                // Fill the ground under the mound so that it does not hang over a slope.
                BlockPos floor = at(base, facing, right, lx, FLOOR, lz);
                for (int depth = 1; depth <= 8 && world.getBlockState(floor.down(depth)).getBlock().isReplaceable(world, floor.down(depth)); depth++)
                    world.setBlockState(floor.down(depth), Blocks.COBBLESTONE.getDefaultState(), 2);
                for (int y = FLOOR; y <= TOP; y++) {
                    IBlockState state = blockAt(kind, lx, y, lz, eastWest, salt);
                    if (state == null) continue;
                    BlockPos pos = at(base, facing, right, lx, y, lz);
                    if (lx == 0 && y == 0 && lz == 0) continue;
                    world.setBlockState(pos, state, 2);
                }
            }
        }
        // Torches on the tunnel walls, cobwebs in the corners.
        Random random = new Random(base.toLong());
        for (int lz : new int[]{-6, -2}) {
            for (int side = -1; side <= 1; side += 2) {
                BlockPos torch = at(base, facing, right, 2 * side, 2, lz);
                EnumFacing inward = side > 0 ? right.getOpposite() : right;
                if (world.isAirBlock(torch)) world.setBlockState(torch, Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, inward), 2);
            }
        }
        for (int i = 0; i < 14; i++) {
            int lx = random.nextInt(5) - 2, y = 1 + random.nextInt(3), lz = -7 + random.nextInt(8);
            BlockPos web = at(base, facing, right, lx, y, lz);
            if (corridor(lx, y, lz) && world.isAirBlock(web) && (Math.abs(lx) == 2 || y == 3) && !(lx == 0 && lz >= -1))
                world.setBlockState(web, Blocks.WEB.getDefaultState(), 2);
        }
        // The sign over the mouth, and a cart on the rails.
        BlockPos sign = at(base, facing, right, 0, 3, FRONT);
        world.setBlockState(sign, Blocks.WALL_SIGN.getDefaultState().withProperty(BlockWallSign.FACING, facing.getOpposite()), 2);
        TileEntity tile = world.getTileEntity(sign);
        if (tile instanceof TileEntitySign) {
            TileEntitySign text = (TileEntitySign) tile;
            text.signText[0] = new TextComponentString("");
            text.signText[1] = new TextComponentString("ШАХТА ЗАКРЫТА");
            text.signText[2] = new TextComponentString("Вход воспрещён");
            text.signText[3] = new TextComponentString("");
            tile.markDirty();
        }
        for (int side = -1; side <= 1; side += 2) {
            BlockPos brazier = at(base, facing, right, 3 * side, 0, FRONT);
            if (world.getBlockState(brazier).getBlock().isReplaceable(world, brazier)) world.setBlockState(brazier, LairDecor.NECRO_BRAZIER.getDefaultState(), 2);
            BlockPos crystal = at(base, facing, right, 2 * side, 0, 0);
            if (world.isAirBlock(crystal)) world.setBlockState(crystal, LairDecor.NECRO_CRYSTAL.getDefaultState(), 2);
        }
        BlockPos cart = at(base, facing, right, 0, 0, -4);
        EntityMinecartEmpty minecart = new EntityMinecartEmpty(world, cart.getX() + .5, cart.getY() + .0625, cart.getZ() + .5);
        world.spawnEntity(minecart);
        // A worn path leads away from the mouth.
        for (int lz = FRONT - 1; lz >= FRONT - 6; lz--) {
            for (int lx = -1; lx <= 1; lx++) {
                if (random.nextInt(3) == 0) continue;
                BlockPos ground = world.getTopSolidOrLiquidBlock(at(base, facing, right, lx, 0, lz)).down();
                if (world.getBlockState(ground).getMaterial().isLiquid()) continue;
                world.setBlockState(ground, random.nextBoolean() ? Blocks.GRAVEL.getDefaultState() : Blocks.COBBLESTONE.getDefaultState(), 2);
            }
        }
    }

    private static BlockPos at(BlockPos base, EnumFacing facing, EnumFacing right, int lx, int y, int lz) {
        return base.offset(facing, lz).offset(right, lx).up(y);
    }
}
