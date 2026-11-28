package studio.osx2.necrocraft;

import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.BlockStone;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.border.WorldBorder;

import java.util.function.IntBinaryOperator;
import java.util.function.IntUnaryOperator;

final class QueenDungeonBuilder {
    private static final String TEXT = "necrocraft.queen_dungeon.";
    // Send client updates without notifying adjacent blocks or observers.
    private static final int BUILD_FLAGS = 2 | 16;
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();
    private static final IBlockState BRICK = Blocks.STONEBRICK.getDefaultState();
    private static final IBlockState MOSS = BRICK.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
    private static final IBlockState CRACKED = BRICK.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);
    private static final IBlockState ROCK = Blocks.STONE.getDefaultState();
    private static final IBlockState ANDESITE = ROCK.withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE);
    private static final IBlockState RUBBLE = Blocks.COBBLESTONE.getDefaultState();
    private static final IBlockState NETHER = Blocks.NETHER_BRICK.getDefaultState();
    private static final IBlockState RED_BRICK = Blocks.RED_NETHER_BRICK.getDefaultState();
    private static final IBlockState OBSIDIAN = Blocks.OBSIDIAN.getDefaultState();
    private static final IBlockState GLOW = Blocks.GLOWSTONE.getDefaultState();
    private static final IBlockState WHITE_LIGHT = Blocks.SEA_LANTERN.getDefaultState();
    private static final IBlockState WEB = Blocks.WEB.getDefaultState();
    private static final IBlockState PURPUR = Blocks.PURPUR_BLOCK.getDefaultState();
    private static final IBlockState END_BRICK = Blocks.END_BRICKS.getDefaultState();

    static final class Plan {
        final QueenVariant variant;
        final BlockPos entry, home, rematch;
        final AxisAlignedBB bounds, arena;

        private Plan(QueenVariant variant, BlockPos entry, BlockPos home, BlockPos rematch,
                     AxisAlignedBB bounds, AxisAlignedBB arena) {
            this.variant = variant;
            this.entry = entry;
            this.home = home;
            this.rematch = rematch;
            this.bounds = bounds;
            this.arena = arena;
        }
    }

    private final BlockPos origin;
    private final EnumFacing forward, right;
    private final int halfWidth, height, back, width;
    private final AxisAlignedBB bounds;
    // Compose into local cells before writing any world blocks. Null cells stay empty.
    private final IBlockState[] cells;

    private QueenDungeonBuilder(EntityPlayerMP player, int halfWidth, int height, int back) throws CommandException {
        this.forward = player.getHorizontalFacing();
        this.right = forward.rotateY();
        this.origin = player.getPosition().offset(forward, 5);
        this.halfWidth = halfWidth;
        this.height = height;
        this.back = back;
        this.width = 2 * halfWidth + 1;
        this.bounds = volume(0);
        preflight(player.getServerWorld(), player);
        this.cells = new IBlockState[width * (height + 1) * (back + 1)];
    }

    static Plan build(EntityPlayerMP player, QueenVariant variant) throws CommandException {
        QueenDungeonBuilder layout;
        Plan plan;
        switch (variant) {
            case CRIMSON:
                layout = new QueenDungeonBuilder(player, 17, 11, 49);
                plan = layout.crimson();
                break;
            case PLAGUE:
                layout = new QueenDungeonBuilder(player, 17, 11, 53);
                plan = layout.plague();
                break;
            case ABYSS:
                layout = new QueenDungeonBuilder(player, 18, 12, 52);
                plan = layout.abyss();
                break;
            case VOID:
                layout = new QueenDungeonBuilder(player, 18, 16, 55);
                plan = layout.voidRuin();
                break;
            default:
                throw new IllegalArgumentException(variant.name());
        }
        layout.place(player.getServerWorld(), player);
        return plan;
    }

    private Plan crimson() {
        IBlockState red = clay(EnumDyeColor.RED);
        IBlockState coal = clay(EnumDyeColor.BLACK);
        hall(-7, 7, 0, 8, 6, NETHER);
        doorway(-7, 7, 0, 6, -2, 2, 1, 4, RED_BRICK);
        doorway(-7, 7, 8, 6, -4, 4, 1, 4, RED_BRICK);
        hall(-5, 5, 9, 16, 6, NETHER);
        for (int z : new int[]{3, 7, 11, 15}) {
            int side = z <= 7 ? 6 : 4;
            put(-side, 3, z, GLOW);
            put(side, 3, z, GLOW);
            box(-side, 5, z, side, 5, z, RED_BRICK);
        }
        hall(-halfWidth, halfWidth, 17, back, height, NETHER);
        doorway(-halfWidth, halfWidth, 17, height, -4, 4, 1, 5, RED_BRICK);
        box(-halfWidth, 1, back, halfWidth, height, back, RED_BRICK);

        // Flush battle squares leave a full cross of unobstructed charge and knockback lanes.
        for (int side : new int[]{-1, 1}) {
            int left = side < 0 ? -13 : 6;
            int right = side < 0 ? -6 : 13;
            for (int start : new int[]{22, 37}) {
                box(left, 0, start, right, 0, start + 7, RED_BRICK);
                box(left + 1, 0, start + 1, right - 1, 0, start + 6, coal);
                box(left + 2, 0, start + 2, right - 2, 0, start + 5, red);
                put(left + 1, 0, start + 1, GLOW);
                put(right - 1, 0, start + 6, GLOW);
            }
            for (int z : new int[]{21, 30, 36, 45}) {
                column(side * 16, z, 1, 9, RED_BRICK);
                column(side * 15, z, 1, 3, OBSIDIAN);
                put(side * 15, 4, z, GLOW);
                column(side * 15, z, 5, 8, red);
            }
        }
        for (int z : new int[]{18, 32, 47}) {
            box(-16, 10, z, 16, 10, z, RED_BRICK);
            put(-5, 9, z, GLOW);
            put(5, 9, z, GLOW);
        }
        box(-7, 2, 48, 7, 2, 48, OBSIDIAN);
        box(-5, 3, 48, 5, 5, 48, coal);
        for (int x : new int[]{-4, 4}) {
            column(x, 48, 3, 8, RED_BRICK);
            put(x, 6, 47, GLOW);
        }
        sigil(0, 0, 33, RED_BRICK, red);
        return plan(QueenVariant.CRIMSON, 1, 33, 4, 0, 5, 17, red);
    }

    private Plan plague() {
        IBlockState lime = clay(EnumDyeColor.LIME);
        IBlockState green = clay(EnumDyeColor.GREEN);
        IBlockState glass = glass(EnumDyeColor.LIME);
        hall(-6, 6, 0, 10, 7, MOSS);
        box(-5, 1, 1, 5, 1, 10, BRICK);
        doorway(-6, 6, 0, 7, -2, 2, 1, 5, MOSS);
        doorway(-6, 6, 10, 7, -3, 3, 2, 5, CRACKED);
        hall(-4, 4, 11, 18, 7, MOSS);
        box(-3, 1, 11, 3, 1, 18, BRICK);
        for (int z : new int[]{3, 7, 12, 16}) {
            int side = z <= 7 ? 5 : 3;
            for (int x : new int[]{-side, side}) {
                column(x, z, 3, 6, MOSS);
                put(x, 3, z, GLOW);
                put(x - Integer.signum(x), 3, z, glass);
                put(x, 3, z + 1, WEB);
            }
        }

        // The channels are depressed, inlaid masonry, not a second damage system.
        int front = 19;
        IntUnaryOperator cistern = z -> halfWidth - Math.max(0, 4 - Math.min(z - front, back - z));
        chamber(front, cistern, (x, z) -> height, -3, 3, 2, 6, MOSS);
        for (int z = front + 1; z < back; z++) {
            for (int x = -cistern.applyAsInt(z) + 2; x <= cistern.applyAsInt(z) - 2; x++) {
                int side = Math.abs(x);
                boolean deck = side <= 5 || Math.abs(z - 36) <= 3 || side >= 8 && side <= 13
                        && (z >= 25 && z <= 31 || z >= 41 && z <= 47)
                        || side <= 13 && (Math.abs(z - 28) <= 1 || Math.abs(z - 44) <= 1);
                if (deck) {
                    put(x, 1, z, side == 5 || z == 33 || z == 39 ? CRACKED : BRICK);
                } else {
                    put(x, 0, z, (x + z & 3) == 0 ? green : lime);
                    if ((x + z & 7) == 0) put(x, 0, z, GLOW);
                }
            }
        }
        box(-3, 1, front, 3, 1, front, BRICK);
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{24, 32, 40, 48}) {
                int x = side * 15;
                column(x, z, 1, 9, CRACKED);
                put(x, 4, z, GLOW);
                put(x - side, 4, z, glass);
                put(x - side, 5, z, WEB);
                put(x - side * 2, 6, z, WEB);
            }
            for (int z : new int[]{28, 44}) sigil(side * 10, 1, z, green, GLOW);
        }
        for (int z : new int[]{26, 36, 46}) {
            box(-14, 10, z, 14, 10, z, CRACKED);
            for (int x : new int[]{-12, -8, 8, 12}) {
                put(x, 9, z, GLOW);
                put(x, 8, z, glass);
                put(x, 7, z + 1, WEB);
            }
        }
        sigil(0, 1, 36, green, lime);
        return plan(QueenVariant.PLAGUE, 2, 36, -4, 1, 5, front, lime);
    }

    private Plan abyss() {
        IBlockState slate = clay(EnumDyeColor.GRAY);
        hall(-6, 6, 0, 8, 6, RUBBLE);
        doorway(-6, 6, 0, 6, -2, 2, 1, 4, ANDESITE);
        doorway(-6, 6, 8, 6, -5, 1, 1, 4, ANDESITE);
        hall(-11, 2, 9, 18, 7, ROCK);
        doorway(-11, 2, 9, 7, -5, 1, 1, 4, ANDESITE);
        box(-7, 0, 9, -2, 0, 18, ANDESITE);
        column(-10, 11, 1, 6, RUBBLE);
        column(1, 15, 1, 6, RUBBLE);
        put(-10, 4, 10, WHITE_LIGHT);
        put(1, 4, 17, WHITE_LIGHT);
        box(-10, 5, 9, -8, 6, 12, WEB);
        box(-1, 5, 12, 1, 6, 15, WEB);

        int front = 19;
        IntUnaryOperator cavern = z -> halfWidth - Math.max(0, 5 - Math.min(z - front, back - z));
        chamber(front, cavern, (x, z) -> height - Math.abs(x) / 5 - ((x * 3 + z * 7 & 3) == 0 ? 1 : 0),
                -8, -1, 1, 5, ROCK);
        // Mottled floor and perimeter darkness, with light only on the route and a few glints in the walls.
        for (int z = front + 1; z < back; z++) {
            int side = cavern.applyAsInt(z);
            for (int x = 1 - side; x < side; x++) {
                int grain = (x * 13 + z * 7) & 15;
                if (grain < 4) put(x, 0, z, Math.abs(x) <= 6 ? ANDESITE : RUBBLE);
                if (grain == 9 && Math.abs(x) > 11) put(x, 0, z, OBSIDIAN);
            }
            if ((z & 3) == 0) {
                for (int sign : new int[]{-1, 1}) {
                    int x = sign * (side - 1);
                    column(x, z, 1, 6, RUBBLE);
                    put(x - sign, 6, z, WEB);
                    put(x - sign * 2, 7, z, WEB);
                    put(x - sign * 3, 8, z + 1, WEB);
                }
            }
        }
        // Side pillars interrupt sightlines without blocking the spine or either side of the chamber.
        stalagmite(-11, 28, 6);
        stalagmite(11, 29, 5);
        stalagmite(-11, 42, 5);
        stalagmite(11, 41, 6);
        for (int z : new int[]{24, 35, 46}) {
            int x = z == 24 ? -4 : 0;
            put(x - 2, 0, z, WHITE_LIGHT);
            put(x + 2, 0, z, ANDESITE);
            for (int dx = -8; dx <= 8; dx++) {
                put(x + dx, 7 + Math.abs(dx) / 4, z + dx / 3, WEB);
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{23, 34, 47}) {
                int x = side * (cavern.applyAsInt(z) - 1);
                put(x, 4, z, WHITE_LIGHT);
                put(x, 3, z, OBSIDIAN);
                put(x, 5, z, WEB);
            }
        }
        sigil(0, 0, 36, OBSIDIAN, ANDESITE);
        return plan(QueenVariant.ABYSS, 1, 36, 4, 0, 5, front, slate);
    }

    private Plan voidRuin() {
        IBlockState violet = clay(EnumDyeColor.PURPLE);
        IBlockState glass = glass(EnumDyeColor.PURPLE);
        hall(-7, 7, 0, 9, 8, NETHER);
        doorway(-7, 7, 0, 8, -2, 2, 1, 5, OBSIDIAN);
        doorway(-7, 7, 9, 8, -4, 4, 1, 6, PURPUR);
        hall(-5, 5, 10, 20, 8, NETHER);
        box(-2, 0, 1, 2, 0, 20, violet);
        for (int z : new int[]{4, 8, 12, 17}) {
            int side = z < 10 ? 6 : 4;
            for (int x : new int[]{-side, side}) {
                column(x, z, 1, 7, PURPUR);
                put(x, 3, z, WHITE_LIGHT);
                put(x - Integer.signum(x), 3, z, glass);
            }
            box(-side, 7, z, side, 7, z, PURPUR);
        }

        int front = 21;
        IntBinaryOperator vault = (x, z) -> height - (Math.abs(x) + 1) / 2;
        chamber(front, z -> halfWidth, vault, -4, 4, 1, 6, NETHER);
        box(-2, 0, front, 2, 0, back - 1, violet);
        for (int z : new int[]{25, 33, 41, 49}) {
            for (int x = -17; x <= 17; x++) {
                int spring = vault.applyAsInt(x, z) - 1;
                put(x, spring, z, PURPUR);
                if ((x & 1) != 0) put(x, spring + 1, z, PURPUR);
            }
            for (int side : new int[]{-1, 1}) {
                int x = side * 17;
                column(x, z, 1, 6, PURPUR);
                column(side * 16, z, 1, 3, OBSIDIAN);
                put(x, 4, z, WHITE_LIGHT);
                put(side * 16, 4, z, glass);
                put(side * 11, vault.applyAsInt(side * 11, z) - 2, z, Blocks.END_ROD.getDefaultState());
            }
        }
        for (int z : new int[]{30, 45}) {
            box(-13, 0, z, 13, 0, z, violet);
            for (int side : new int[]{-1, 1}) {
                int x = side * 9;
                box(x - 3, 0, z - 3, x + 3, 0, z + 3, END_BRICK);
                box(x - 2, 0, z - 2, x + 2, 0, z + 2, OBSIDIAN);
                sigil(x, 0, z, violet, WHITE_LIGHT);
            }
        }
        sigil(0, 0, 37, PURPUR, violet);
        box(-5, 1, 53, 5, 1, 54, OBSIDIAN);
        box(-3, 2, 54, 3, 8, 54, violet);
        for (int x : new int[]{-4, 4}) {
            column(x, 54, 2, 9, PURPUR);
            put(x, 4, 53, WHITE_LIGHT);
            put(x, 4, 52, glass);
        }
        column(0, 54, 3, 7, WHITE_LIGHT);
        column(0, 53, 3, 7, glass);
        return plan(QueenVariant.VOID, 1, 37, -4, 0, 5, front, violet);
    }

    private void stalagmite(int x, int z, int top) {
        box(x - 1, 1, z - 1, x + 1, 2, z + 1, RUBBLE);
        column(x, z, 2, top, ROCK);
        put(x + Integer.signum(x), 3, z, OBSIDIAN);
        put(x + Integer.signum(x), 4, z, WEB);
        put(x, top, z, WEB);
    }

    private Plan plan(QueenVariant variant, int feetY, int homeZ, int markerX, int markerY, int markerZ,
                      int arenaFront, IBlockState accent) {
        sigil(markerX, markerY, markerZ, accent, GLOW);
        return new Plan(variant, at(0, feetY, 2), at(0, feetY, homeZ), at(markerX, markerY, markerZ),
                bounds, volume(arenaFront));
    }

    private void sigil(int x, int y, int z, IBlockState arms, IBlockState center) {
        box(x - 1, y, z, x + 1, y, z, arms);
        box(x, y, z - 1, x, y, z + 1, arms);
        put(x, y, z, center);
    }

    private void hall(int left, int right, int front, int rear, int roof, IBlockState state) {
        box(left, 0, front, right, 0, rear, state);
        box(left, roof, front, right, roof, rear, state);
        box(left, 1, front, left, roof - 1, rear, state);
        box(right, 1, front, right, roof - 1, rear, state);
    }

    private void doorway(int left, int right, int z, int roof, int gapLeft, int gapRight,
                         int gapBottom, int gapTop, IBlockState state) {
        box(left, 1, z, gapLeft - 1, roof - 1, z, state);
        box(gapRight + 1, 1, z, right, roof - 1, z, state);
        box(gapLeft, 1, z, gapRight, gapBottom - 1, z, state);
        box(gapLeft, gapTop + 1, z, gapRight, roof - 1, z, state);
    }

    private void chamber(int front, IntUnaryOperator wall, IntBinaryOperator ceiling, int gapLeft,
                         int gapRight, int gapBottom, int gapTop, IBlockState state) {
        for (int z = front; z <= back; z++) {
            int span = wall.applyAsInt(z);
            int previous = z == front ? span : wall.applyAsInt(z - 1);
            int next = z == back ? span : wall.applyAsInt(z + 1);
            for (int x = -span; x <= span; x++) {
                int roof = ceiling.applyAsInt(x, z);
                int roofTop = roof;
                if (x > -span) roofTop = Math.max(roofTop, ceiling.applyAsInt(x - 1, z));
                if (x < span) roofTop = Math.max(roofTop, ceiling.applyAsInt(x + 1, z));
                if (z > front && Math.abs(x) <= previous) roofTop = Math.max(roofTop, ceiling.applyAsInt(x, z - 1));
                if (z < back && Math.abs(x) <= next) roofTop = Math.max(roofTop, ceiling.applyAsInt(x, z + 1));
                if (z == front && x >= gapLeft && x <= gapRight) {
                    column(x, z, 0, gapBottom - 1, state);
                    column(x, z, gapTop + 1, roofTop, state);
                } else if (z == front || z == back || Math.abs(x) == span || Math.abs(x) > Math.min(previous, next)) {
                    column(x, z, 0, roofTop, state);
                } else {
                    put(x, 0, z, state);
                    column(x, z, roof, roofTop, state);
                }
            }
        }
    }

    private void column(int x, int z, int bottom, int top, IBlockState state) {
        box(x, bottom, z, x, top, z, state);
    }

    private void box(int x1, int y1, int z1, int x2, int y2, int z2, IBlockState state) {
        for (int z = z1; z <= z2; z++) {
            for (int y = y1; y <= y2; y++) {
                int i = index(x1, y, z);
                for (int x = x1; x <= x2; x++) cells[i++] = state;
            }
        }
    }

    private void put(int x, int y, int z, IBlockState state) {
        cells[index(x, y, z)] = state;
    }

    private int index(int x, int y, int z) {
        return (z * (height + 1) + y) * width + x + halfWidth;
    }

    private BlockPos at(int x, int y, int z) {
        return SpiderLairLayout.at(origin, forward, x, y, z);
    }

    private void locate(int index, BlockPos.MutableBlockPos pos) {
        int x = index % width - halfWidth;
        int row = index / width;
        int y = row % (height + 1);
        int z = row / (height + 1);
        pos.setPos(origin.getX() + x * right.getFrontOffsetX() + z * forward.getFrontOffsetX(), origin.getY() + y,
                origin.getZ() + x * right.getFrontOffsetZ() + z * forward.getFrontOffsetZ());
    }

    private AxisAlignedBB volume(int front) {
        BlockPos a = at(-halfWidth, 0, front);
        BlockPos b = at(halfWidth, height, back);
        return new AxisAlignedBB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1);
    }

    private void preflight(WorldServer world, EntityPlayerMP player) throws CommandException {
        WorldBorder border = world.getWorldBorder();
        if (bounds.minY < 0 || bounds.maxY > world.getHeight() || bounds.minX < border.minX()
                || bounds.maxX > border.maxX() || bounds.minZ < border.minZ() || bounds.maxZ > border.maxZ()) {
            throw new CommandException(TEXT + "bounds");
        }
        BlockPos min = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
        BlockPos max = new BlockPos(bounds.maxX - 1, bounds.maxY - 1, bounds.maxZ - 1);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                if (world.getChunkProvider().getLoadedChunk(x, z) == null) throw new CommandException(TEXT + "unloaded");
            }
        }
        if (QueenDungeons.intersectsExisting(world, bounds)) throw new CommandException(TEXT + "overlap");
        if (!world.getEntitiesWithinAABB(EntityLivingBase.class, bounds, EntityLivingBase::isEntityAlive).isEmpty()) {
            throw new CommandException(TEXT + "occupied");
        }
        for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
            if (world.getBlockState(pos).getBlock() != Blocks.AIR) throw atError("obstructed", pos);
            if (!canEdit(world, player, pos)) throw atError("denied", pos);
        }
    }

    private void place(WorldServer world, EntityPlayerMP player) throws CommandException {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int attempted = -1;
        boolean complete = false;
        try {
            for (int i = 0; i < cells.length; i++) {
                IBlockState state = cells[i];
                if (state == null) continue;
                locate(i, pos);
                if (world.getBlockState(pos).getBlock() != Blocks.AIR) throw atError("obstructed", pos);
                if (!canEdit(world, player, pos)) throw atError("denied", pos);
                attempted = i;
                if (!world.setBlockState(pos, state, BUILD_FLAGS)) throw atError("interrupted", pos);
            }
            complete = true;
        } finally {
            if (!complete) {
                for (int i = attempted; i >= 0; i--) {
                    IBlockState state = cells[i];
                    if (state == null) continue;
                    locate(i, pos);
                    if (world.getBlockState(pos).equals(state)) world.setBlockState(pos, AIR, BUILD_FLAGS);
                }
            }
        }
    }

    private static boolean canEdit(WorldServer world, EntityPlayerMP player, BlockPos pos) {
        return world.isBlockModifiable(player, pos) && player.canPlayerEdit(pos, EnumFacing.UP, ItemStack.EMPTY);
    }

    private static CommandException atError(String key, BlockPos pos) {
        return new CommandException(TEXT + key, pos.getX(), pos.getY(), pos.getZ());
    }

    private static IBlockState clay(EnumDyeColor color) {
        return Blocks.STAINED_HARDENED_CLAY.getDefaultState().withProperty(BlockColored.COLOR, color);
    }

    private static IBlockState glass(EnumDyeColor color) {
        return Blocks.STAINED_GLASS.getDefaultState().withProperty(BlockStainedGlass.COLOR, color);
    }
}
