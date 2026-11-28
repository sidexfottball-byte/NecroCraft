package studio.osx2.necrocraft;

import net.minecraft.block.BlockColored;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class QaRooms {
    private static final int GATE_RADIUS = 12;
    // Update clients without notifying neighbors or observers outside the rig.
    private static final int BUILD_FLAGS = 2 | 16;
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();
    private static final IBlockState BRICK = Blocks.STONEBRICK.getDefaultState();
    private static final IBlockState TRIM = Blocks.QUARTZ_BLOCK.getDefaultState();
    private static final IBlockState LIGHT = Blocks.GLOWSTONE.getDefaultState();

    private QaRooms() {}

    static BlockPos build(EntityPlayerMP player, String preset) throws CommandException {
        EnumFacing forward = player.getHorizontalFacing();
        BlockPos origin = new BlockPos(player.posX, player.posY, player.posZ).offset(forward, 5);
        Rig rig;
        switch (preset) {
            case "arena": rig = new Rig(origin, forward, 12, 26, 8, 4); break;
            case "gates": rig = new Rig(origin, forward, 5, 39, 9, 2); break;
            case "range": rig = new Rig(origin, forward, 8, 34, 7, 3); break;
            default: throw new CommandException("Unknown QA room: %s", preset);
        }
        WorldServer world = player.getServerWorld();
        rig.preflight(world, player);
        switch (preset) {
            case "arena": rig.arena(); break;
            case "gates": rig.gates(); break;
            case "range": rig.range(); break;
        }
        rig.place(world);
        return rig.at(0, 1, rig.entryDepth);
    }

    static String gate(EntityPlayerMP player, String action) throws CommandException {
        WorldServer world = player.getServerWorld();
        SpiderGateTile gate = nearestGate(world, player);
        if (gate == null) throw new CommandException("No QA gate within %s blocks.", GATE_RADIUS);
        String note = "";
        switch (action) {
            case "status": break;
            case "open":
                checkGateParts(world, player, gate);
                gate.openQa();
                break;
            case "close":
                checkGateParts(world, player, gate);
                if (!gate.closeQa()) note = "; close refused";
                break;
            default: throw new CommandException("Unknown QA gate action: %s", action);
        }
        String design = gate.grand() ? "grand" : Integer.toString(gate.design() + 1);
        return "QA gate " + design + " at " + coordinates(gate.getPos()) + ": " + gate.qaState() + note + ".";
    }

    private static SpiderGateTile nearestGate(WorldServer world, EntityPlayerMP player) {
        BlockPos origin = player.getPosition();
        double best = GATE_RADIUS * GATE_RADIUS;
        SpiderGateTile nearest = null;
        for (int cx = (origin.getX() - GATE_RADIUS) >> 4; cx <= (origin.getX() + GATE_RADIUS) >> 4; cx++) {
            for (int cz = (origin.getZ() - GATE_RADIUS) >> 4; cz <= (origin.getZ() + GATE_RADIUS) >> 4; cz++) {
                Chunk chunk = watchedChunk(world, player, cx, cz);
                if (chunk == null) continue;
                for (TileEntity candidate : chunk.getTileEntityMap().values()) {
                    if (!(candidate instanceof SpiderGateTile) || !((SpiderGateTile) candidate).isQa()) continue;
                    double distance = candidate.getPos().distanceSqToCenter(player.posX, player.posY + .9, player.posZ);
                    if (distance > best) continue;
                    SpiderGateTile master = ((SpiderGateTile) candidate).master();
                    if (master == null || !master.isQa()) continue;
                    if (distance < best || nearest == null || master.getPos().toLong() < nearest.getPos().toLong()) {
                        nearest = master;
                        best = distance;
                    }
                }
            }
        }
        return nearest;
    }

    private static void checkGateParts(WorldServer world, EntityPlayerMP player, SpiderGateTile gate)
            throws CommandException {
        for (BlockPos pos : SpiderGate.cells(gate.getPos(), gate.forward(), gate.grand())) {
            if (watchedChunk(world, player, pos.getX() >> 4, pos.getZ() >> 4) == null) throw notLoaded();
            if (!world.getWorldBorder().contains(pos) || !canEdit(world, player, pos)) throw denied(pos);
            SpiderGateTile part = SpiderGate.tile(world, pos);
            if (part == null || !part.isQa() || !gate.getPos().equals(part.root())) {
                throw new CommandException("The QA gate is incomplete at %s.", coordinates(pos));
            }
        }
    }

    private static Chunk watchedChunk(WorldServer world, EntityPlayerMP player, int x, int z) {
        if (!world.getPlayerChunkMap().isPlayerWatchingChunk(player, x, z)) return null;
        return world.getChunkProvider().getLoadedChunk(x, z);
    }

    private static boolean canEdit(WorldServer world, EntityPlayerMP player, BlockPos pos) {
        return world.isBlockModifiable(player, pos) && player.canPlayerEdit(pos, EnumFacing.UP, ItemStack.EMPTY);
    }

    private static CommandException notLoaded() {
        return new CommandException("The QA fixture crosses unloaded chunks or chunks outside your view. Move or increase the server view distance.");
    }

    private static CommandException denied(BlockPos pos) {
        return new CommandException("You cannot edit the QA fixture at %s.", coordinates(pos));
    }

    private static String coordinates(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static IBlockState mark(EnumDyeColor color) {
        return Blocks.STAINED_HARDENED_CLAY.getDefaultState().withProperty(BlockColored.COLOR, color);
    }

    private static final class Rig {
        final BlockPos origin;
        final EnumFacing forward;
        final int halfWidth, far, height, entryDepth;
        final Map<BlockPos, IBlockState> blocks = new LinkedHashMap<>();
        final List<BlockPos> gates = new ArrayList<>(5);

        Rig(BlockPos origin, EnumFacing forward, int halfWidth, int far, int height, int entryDepth) {
            this.origin = origin;
            this.forward = forward;
            this.halfWidth = halfWidth;
            this.far = far;
            this.height = height;
            this.entryDepth = entryDepth;
        }

        BlockPos at(int x, int y, int z) { return SpiderLairLayout.at(origin, forward, x, y, z); }

        void preflight(WorldServer world, EntityPlayerMP player) throws CommandException {
            BlockPos a = at(-halfWidth, 0, 0);
            BlockPos b = at(halfWidth, height, far);
            BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
            BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ()));
            AxisAlignedBB volume = new AxisAlignedBB(min, max.add(1, 1, 1));
            WorldBorder border = world.getWorldBorder();
            if (min.getY() < 0 || max.getY() >= world.getHeight() || volume.minX < border.minX()
                    || volume.maxX > border.maxX() || volume.minZ < border.minZ() || volume.maxZ > border.maxZ()) {
                throw new CommandException("The QA room would go outside the world's build limits.");
            }
            for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
                for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                    if (watchedChunk(world, player, x, z) == null) throw notLoaded();
                }
            }
            if (QueenDungeons.intersectsExisting(world, volume)) {
                throw new CommandException("The QA room would overlap a real Spider Lair.");
            }
            if (!world.getEntitiesWithinAABB(Entity.class, volume, entity -> !entity.isDead).isEmpty()) {
                throw new CommandException("The QA room site contains an entity. Choose a clear site.");
            }
            for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
                if (world.getBlockState(pos).getBlock() != Blocks.AIR) {
                    throw new CommandException("The QA room site is obstructed at %s. Stand on a flat, open site.", coordinates(pos));
                }
                if (!canEdit(world, player, pos)) throw denied(pos);
            }
        }

        void arena() {
            shell(7);
            floorMark(0, entryDepth, EnumDyeColor.CYAN);
            floorMark(0, entryDepth + 12, EnumDyeColor.PURPLE);
            for (int z = 2; z < far; z += 4) {
                put(-halfWidth + 1, 0, z, LIGHT);
                put(halfWidth - 1, 0, z, LIGHT);
            }
        }

        void gates() {
            shell(3);
            for (int stage = 0; stage <= SpiderLairLayout.QUEEN_STAGE; stage++) {
                boolean grand = stage == SpiderLairLayout.QUEEN_STAGE;
                int z = 5 + stage * 7;
                int left = SpiderLairLayout.gateX(grand);
                int width = grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH;
                int tall = grand ? SpiderGate.BOSS_HEIGHT : SpiderGate.HEIGHT;
                for (int x = -halfWidth; x <= halfWidth; x++) {
                    for (int y = 1; y <= tall + 1; y++) {
                        if (x < left || x >= left + width || y == tall + 1) put(x, y, z, y == tall + 1 ? TRIM : BRICK);
                    }
                    if (x >= left && x < left + width) put(x, 0, z, TRIM);
                }
                for (int side = -1; side <= 1; side += 2) {
                    put(side * (halfWidth - 1), 0, z - 2, LIGHT);
                    put(side * (halfWidth - 1), 0, z + 2, LIGHT);
                }
                BlockPos root = at(left, 1, z);
                gates.add(root);
                for (BlockPos cell : SpiderGate.cells(root, forward, grand)) blocks.put(cell, SpiderGate.BLOCK.getDefaultState());
            }
            floorMark(0, entryDepth, EnumDyeColor.CYAN);
        }

        void range() {
            shell(4);
            floorMark(0, entryDepth, EnumDyeColor.CYAN);
            for (int x = -halfWidth; x <= halfWidth; x++) {
                for (int y = 5; y <= 6; y++) put(x, y, far, BRICK);
            }
            for (int z = 6; z < far; z += 4) {
                put(-halfWidth + 1, 0, z, LIGHT);
                put(halfWidth - 1, 0, z, LIGHT);
                put(0, 0, z, TRIM);
            }
            for (int x = -6; x <= -4; x++) put(x, 1, 11, TRIM);
            for (int x = 4; x <= 6; x++) {
                put(x, 1, 17, TRIM);
                put(x, 2, 17, TRIM);
            }
            IBlockState water = Blocks.WATER.getDefaultState();
            for (int z = 22; z <= 29; z++) {
                for (int x = -4; x <= 4; x++) {
                    boolean rim = Math.abs(x) == 4 || z == 22 || z == 29;
                    put(x, 1, z, rim ? TRIM : water);
                }
            }
        }

        private void shell(int wallHeight) {
            for (int z = 0; z <= far; z++) {
                for (int x = -halfWidth; x <= halfWidth; x++) {
                    put(x, 0, z, BRICK);
                    if (Math.abs(x) == halfWidth || z == 0 || z == far) {
                        for (int y = 1; y <= wallHeight; y++) put(x, y, z, y == wallHeight ? TRIM : BRICK);
                    }
                }
            }
        }

        private void floorMark(int x, int z, EnumDyeColor color) {
            IBlockState dye = mark(color);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) put(x + dx, 0, z + dz, dye);
            }
        }

        private void put(int x, int y, int z, IBlockState state) { blocks.put(at(x, y, z), state); }

        void place(WorldServer world) throws CommandException {
            List<BlockPos> placed = new ArrayList<>(blocks.size());
            boolean complete = false;
            try {
                for (Map.Entry<BlockPos, IBlockState> block : blocks.entrySet()) {
                    BlockPos pos = block.getKey();
                    if (world.getBlockState(pos).getBlock() != Blocks.AIR) throw interrupted(pos);
                    placed.add(pos);
                    if (!world.setBlockState(pos, block.getValue(), BUILD_FLAGS)) throw interrupted(pos);
                }
                for (int stage = 0; stage < gates.size(); stage++) {
                    SpiderLairCommand.linkGate(world, gates.get(stage), forward, stage, stage == SpiderLairLayout.QUEEN_STAGE, true);
                }
                complete = true;
            } finally {
                if (!complete) rollback(world, placed);
            }
        }

        private static CommandException interrupted(BlockPos pos) {
            return new CommandException("The QA room build was interrupted at %s.", coordinates(pos));
        }

        private void rollback(WorldServer world, List<BlockPos> placed) {
            // Disable linked-gate cascading so rollback never touches cells it did not place.
            for (BlockPos pos : placed) {
                if (blocks.get(pos).getBlock() != SpiderGate.BLOCK) continue;
                SpiderGateTile tile = SpiderGate.tile(world, pos);
                if (tile != null) tile.removing = true;
            }
            for (int i = placed.size() - 1; i >= 0; i--) {
                BlockPos pos = placed.get(i);
                if (world.getBlockState(pos).equals(blocks.get(pos))) world.setBlockState(pos, AIR, BUILD_FLAGS);
            }
        }
    }
}
