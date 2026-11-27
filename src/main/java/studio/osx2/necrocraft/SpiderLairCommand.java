package studio.osx2.necrocraft;

import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import studio.osx2.necrocraft.SpiderLairLayout.Section;

final class SpiderLairCommand extends CommandBase {
    private static final String TEXT = "necrocraft.spider_lair.";

    static boolean contains(LairEntranceData data, BlockPos pos) {
        if (data.entrance == null) return false;
        BlockPos delta = pos.subtract(data.entrance);
        int y = delta.getY() + 1;
        if (y < 0 || y > data.layout.arena.roof) return false;
        EnumFacing right = data.forward.rotateY();
        int x = delta.getX() * right.getDirectionVec().getX() + delta.getZ() * right.getDirectionVec().getZ();
        int depth = delta.getX() * data.forward.getDirectionVec().getX() + delta.getZ() * data.forward.getDirectionVec().getZ();
        for (Section section : data.layout.sections) {
            if (x >= section.left && x <= section.right && depth >= section.start
                    && depth <= section.end && y <= section.roof) return true;
        }
        return false;
    }

    @Override
    public String getName() { return "necro_lair"; }

    @Override
    public String getUsage(ICommandSender sender) { return TEXT + "usage"; }

    @Override
    public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 0) throw new CommandException(getUsage(sender));
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        EnumFacing forward = player.getHorizontalFacing();
        Layout layout = new Layout(player.getPosition().offset(forward, 5), forward);
        for (Section section : SpiderLairLayout.DEEP.sections) checkSpace(world, layout, section);
        layout.build();

        List<BlockPos> placed = new ArrayList<>(layout.blocks.size());
        try {
            for (Map.Entry<BlockPos, IBlockState> block : layout.blocks.entrySet()) {
                BlockPos pos = block.getKey();
                if (!world.isBlockModifiable(player, pos) || world.getBlockState(pos).getBlock() != Blocks.AIR
                        || !world.setBlockState(pos, block.getValue(), 2)) {
                    throw new CommandException(TEXT + "obstructed", pos.getX(), pos.getY(), pos.getZ());
                }
                placed.add(pos);
            }
            for (BlockPos root : layout.gates) {
                for (BlockPos part : SpiderGate.cells(root, forward)) {
                    SpiderGateTile tile = SpiderGate.tile(world, part);
                    if (tile == null) throw new CommandException(TEXT + "gate_error");
                    tile.link(root, forward);
                }
                for (BlockPos part : SpiderGate.cells(root, forward)) SpiderGate.tile(world, part).sync();
            }
        } catch (CommandException exception) {
            for (int i = placed.size() - 1; i >= 0; i--) {
                BlockPos pos = placed.get(i);
                if (world.getBlockState(pos).equals(layout.blocks.get(pos))) world.setBlockToAir(pos);
            }
            throw exception;
        }
        LairEntranceData.get(world).record(layout.origin.up(), forward, SpiderLairLayout.DEEP);
        player.sendMessage(new TextComponentTranslation(TEXT + "built",
                layout.origin.getX(), layout.origin.getY() + 1, layout.origin.getZ()));
    }

    private static void checkSpace(WorldServer world, Layout layout, Section section) throws CommandException {
        BlockPos cornerA = layout.at(section.left, 0, section.start);
        BlockPos cornerB = layout.at(section.right, section.roof, section.end);
        BlockPos min = new BlockPos(Math.min(cornerA.getX(), cornerB.getX()), cornerA.getY(), Math.min(cornerA.getZ(), cornerB.getZ()));
        BlockPos max = new BlockPos(Math.max(cornerA.getX(), cornerB.getX()), cornerB.getY(), Math.max(cornerA.getZ(), cornerB.getZ()));
        if (min.getY() < 0 || max.getY() >= world.getHeight()
                || !world.getWorldBorder().contains(min) || !world.getWorldBorder().contains(max)) {
            throw new CommandException(TEXT + "bounds");
        }
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) world.getChunkFromChunkCoords(x, z);
        }
        if (!world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(min, max.add(1, 1, 1)),
                EntityLivingBase::isEntityAlive).isEmpty()) throw new CommandException(TEXT + "occupied");
        for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
            if (world.getBlockState(pos).getBlock() != Blocks.AIR) {
                throw new CommandException(TEXT + "obstructed", pos.getX(), pos.getY(), pos.getZ());
            }
        }
    }

    private static final class Layout {
        final BlockPos origin;
        final EnumFacing forward;
        final EnumFacing right;
        final Map<BlockPos, IBlockState> blocks = new LinkedHashMap<>();
        final List<BlockPos> gates = new ArrayList<>();
        final IBlockState brick = Blocks.STONEBRICK.getDefaultState();
        final IBlockState cracked = brick.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);
        final IBlockState mossy = brick.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
        final IBlockState basalt = Blocks.COBBLESTONE.getDefaultState();
        final IBlockState inlay = Blocks.OBSIDIAN.getDefaultState();
        final IBlockState violet = Blocks.PURPUR_BLOCK.getDefaultState();
        final IBlockState light = LairDecor.LAMP.getDefaultState();
        final IBlockState web = Blocks.WEB.getDefaultState();

        Layout(BlockPos origin, EnumFacing forward) {
            this.origin = origin;
            this.forward = forward;
            this.right = forward.rotateY();
        }

        BlockPos at(int x, int y, int z) { return SpiderLairLayout.at(origin, forward, x, y, z); }

        void build() {
            SpiderLairLayout layout = SpiderLairLayout.DEEP;
            for (int i = 0; i < layout.rooms.length; i++) {
                room(layout.rooms[i], false);
                decorate(layout.rooms[i], i);
                passage(layout.passages[i]);
            }
            room(layout.arena, true);
            arenaFloor(layout.arena, layout.bossDepth);
            for (int i = 0; i < layout.gates.length; i++) gate(layout.gates[i], layout.passages[i]);
            gate(layout.arena.start, layout.passages[layout.passages.length - 1]);
            for (LairTorchSequence.Fixture torch : LairTorchSequence.fixtures(layout)) {
                put(torch.x, torch.height + 1, torch.depth, LairDecor.onWall(LairDecor.RED_TORCH, torch.face(forward)));
            }
        }

        private void shell(Section section, boolean openFarEnd) {
            for (int z = section.start; z <= section.end; z++) {
                for (int x = section.left; x <= section.right; x++) {
                    put(x, 0, z, stone(x, 0, z));
                    put(x, section.roof, z, stone(x, section.roof, z));
                    boolean side = x == section.left || x == section.right;
                    boolean ends = z == section.start || z == section.end;
                    if (!side && !ends) continue;
                    for (int y = 1; y < section.roof; y++) {
                        boolean entrance = ends && (z == section.start || openFarEnd) && x >= -2 && x <= 1 && y <= 5;
                        if (!entrance) put(x, y, z, stone(x, y, z));
                    }
                }
            }
        }

        private void room(Section section, boolean arena) {
            shell(section, !arena);
            // Ribs, low ledges and webs stay near the walls, leaving the center clear.
            for (int z = section.start + 4; z < section.end - 2; z += arena ? 7 : 5) {
                for (int x : new int[]{section.left + 1, section.right - 1}) {
                    for (int y = 1; y < section.roof; y++) {
                        put(x, y, z, y == section.roof - 2 ? light : y == 1 ? inlay : brick);
                    }
                    put(x, section.roof - 2, z + 1, web);
                    put(x, 1, z + 1, violet);
                }
            }
            for (int z = section.start + 1; z < section.end; z++) {
                int edge = arena ? 11 : 5;
                for (int x : new int[]{-edge, edge - 1}) {
                    if ((z - section.start) % 4 == 0) put(x, 0, z, violet);
                }
            }
            for (int x : new int[]{section.left + 2, section.right - 2}) {
                for (int z : new int[]{section.start + 2, section.end - 2}) {
                    put(x, 1, z, basalt);
                    put(x, 2, z, web);
                }
            }
            if (!arena) {
                for (int x : new int[]{-4, 3}) {
                    for (int offset : new int[]{4, 10, 14}) put(x, 0, section.start + offset, light);
                }
            }
            if (arena) arenaEdges(section);
        }

        private void arenaEdges(Section section) {
            for (int x = section.left + 2; x <= section.right - 2; x++) {
                if (x >= -9 && x <= 8) continue;
                put(x, 1, section.end - 2, brick);
                put(x, 1, section.end - 3, mossy);
                if (Math.floorMod(x, 4) == 0) put(x, 2, section.end - 2, web);
            }
            for (int x : new int[]{-11, -6, 5, 10}) {
                put(x, section.roof - 1, section.end - 7, light);
                put(x, section.roof - 1, section.start + 7, light);
            }
            for (int x : new int[]{-8, -3, 2, 7}) {
                for (int offset : new int[]{6, 14, 22, 28}) put(x, 0, section.start + offset, light);
            }
        }

        private void decorate(Section room, int stage) {
            IBlockState border;
            IBlockState accent;
            switch (stage) {
                case 0:
                    border = mossy;
                    accent = Blocks.COBBLESTONE_WALL.getDefaultState();
                    break;
                case 1:
                    border = Blocks.PRISMARINE.getDefaultState();
                    accent = Blocks.STAINED_GLASS.getDefaultState().withProperty(BlockStainedGlass.COLOR, EnumDyeColor.LIME);
                    break;
                case 2:
                    border = Blocks.QUARTZ_BLOCK.getDefaultState();
                    accent = Blocks.SEA_LANTERN.getDefaultState();
                    break;
                default:
                    border = Blocks.RED_NETHER_BRICK.getDefaultState();
                    accent = Blocks.REDSTONE_BLOCK.getDefaultState();
                    break;
            }
            for (int z = room.start + 3; z <= room.end - 3; z++) {
                for (int x : new int[]{-5, 4}) {
                    if ((z - room.start) % 3 != 0) put(x, 0, z, border);
                }
                if ((z - room.start) % 6 != 0) continue;
                for (int x : new int[]{room.left + 3, room.right - 3}) {
                    put(x, 0, z, light);
                    put(x, 1, z, border);
                    put(x, 2, z, accent);
                    put(x, room.roof - 1, z, border);
                    if (stage >= 2) put(x, room.roof - 2, z, web);
                }
                for (int x = room.left + 2; x < room.right - 1; x++) {
                    put(x, room.roof - 1, z, x % 5 == 0 ? light : border);
                }
            }
            if (stage == 1) {
                for (int x : new int[]{room.left + 5, room.right - 5}) {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -2; dz <= 2; dz++) {
                        put(x + dx, 0, (room.start + room.end) / 2 + dz, accent);
                    }
                }
            }
        }

        private void arenaFloor(Section arena, int center) {
            IBlockState red = Blocks.RED_NETHER_BRICK.getDefaultState();
            IBlockState silver = Blocks.SEA_LANTERN.getDefaultState();
            for (int z = arena.start + 10; z < arena.end - 1; z++) {
                for (int x = arena.left + 4; x <= arena.right - 4; x++) {
                    int dist = x * x + (z - center) * (z - center);
                    if (dist >= 69 && dist <= 91 || dist >= 174 && dist <= 205) {
                        put(x, 0, z, (x == 0 || z == center) ? silver : red);
                    }
                    if (Math.abs(x) == Math.abs(z - center) && dist <= 130) put(x, 0, z, violet);
                }
            }
            for (int z = arena.start + 12; z < arena.end - 3; z += 9) {
                for (int x : new int[]{arena.left + 4, arena.right - 4}) {
                    put(x, 1, z, inlay);
                    put(x, 2, z, red);
                    put(x, 3, z, light);
                    for (int y = 4; y <= 12; y++) put(x, y, z, y == 11 ? violet : inlay);
                    put(x, 12, z + 1, web);
                }
                for (int x = arena.left + 2; x <= arena.right - 2; x++) {
                    put(x, arena.roof - 3, z, x % 7 == 0 ? silver : red);
                    if (Math.abs(x) > 10 && x % 5 == 0) put(x, arena.roof - 4, z, web);
                }
            }
            for (int z = arena.start + 2; z <= arena.start + 9; z++) put(-3, 0, z, violet);
            put(-3, 0, arena.start + 6, Blocks.GLOWSTONE.getDefaultState());
        }

        private void passage(Section section) {
            shell(section, true);
            for (int z = section.start + 2; z < section.end; z += 5) {
                put(section.left + 1, 4, z, web);
                put(section.right - 1, 4, z, web);
                if (section != SpiderLairLayout.DEEP.passages[3]) {
                    put(-1, 6, z, light);
                    put(0, 6, z, light);
                }
            }
            for (int z = section.start + 1; z < section.end; z++) {
                put(-2, 0, z, cracked);
                put(1, 0, z, cracked);
            }
        }

        private void gate(int z, Section passage) {
            for (int x = passage.left + 1; x < passage.right; x++) {
                for (int y = 1; y < passage.roof; y++) put(x, y, z, y == 5 && (x == -2 || x == 1) ? violet : brick);
            }
            BlockPos root = at(-2, 1, z);
            gates.add(root);
            for (BlockPos pos : SpiderGate.cells(root, forward)) blocks.put(pos, SpiderGate.BLOCK.getDefaultState());
        }

        private IBlockState stone(int x, int y, int z) {
            int band = Math.floorMod(x * 11 + y * 7 + z * 5, 17);
            if (band < 3) return basalt;
            if (band < 6) return cracked;
            if (band < 8) return mossy;
            return brick;
        }

        private void put(int x, int y, int z, IBlockState block) { blocks.put(at(x, y, z), block); }
    }

}
