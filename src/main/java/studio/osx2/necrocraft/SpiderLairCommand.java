package studio.osx2.necrocraft;

import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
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

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import studio.osx2.necrocraft.SpiderLairLayout.Section;

final class SpiderLairCommand extends CommandBase {
    private static final String TEXT = "necrocraft.spider_lair.";
    private static final SpiderLairLayout PLAN = SpiderLairLayout.COCOON_VAULT;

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
        Entity entity = sender.getCommandSenderEntity();
        buildHere(entity instanceof EntityPlayerMP ? (EntityPlayerMP) entity : getCommandSenderAsPlayer(sender));
    }

    static void buildHere(EntityPlayerMP player) throws CommandException {
        WorldServer world = player.getServerWorld();
        AutomaticLairPortals.requireIdle(world);
        EnumFacing forward = player.getHorizontalFacing();
        BlockPos floor = player.getPosition().offset(forward, 5);
        BlockPos entrance = (QueenDungeonBuilder.buries(world)
                ? new BlockPos(floor.getX(), QueenDungeonBuilder.BURIED_FLOOR, floor.getZ()) : floor).up();
        LairBuildWork work = prepare(world, player, floor, forward, false, () ->
                player.sendMessage(new TextComponentTranslation(TEXT + "built",
                        entrance.getX(), entrance.getY(), entrance.getZ())));
        AutomaticLairPortals.queue(world, work, player, null);
    }

    /** Everything the lair writes when it is buried, its stone skin included. */
    static AxisAlignedBB footprint(BlockPos floor, EnumFacing forward) {
        int half = PLAN.arena.right + 2, roof = PLAN.arena.roof + 1;
        BlockPos a = SpiderLairLayout.at(floor, forward, -half - 1, -1, -1);
        BlockPos b = SpiderLairLayout.at(floor, forward, half, roof, PLAN.arena.end + 1);
        return new AxisAlignedBB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1);
    }

    static LairBuildWork prepare(WorldServer world, EntityPlayerMP player, BlockPos asked, EnumFacing forward,
                                 boolean automatic, LairBuildWork.Finish finish) throws CommandException {
        // Like the Queens' lairs it goes underground; only a flat world keeps the height asked for.
        boolean buried = QueenDungeonBuilder.buries(world);
        BlockPos floor = buried ? new BlockPos(asked.getX(), QueenDungeonBuilder.BURIED_FLOOR, asked.getZ()) : asked;
        Layout layout = new Layout(floor, forward);
        if (buried) {
            for (Section section : PLAN.sections) checkBounds(world, layout, section);
            layout.build();
            layout.bury();
            checkGround(world, player, layout, footprint(floor, forward));
        } else if (automatic) {
            AxisAlignedBB[] sections = new AxisAlignedBB[PLAN.sections.size()];
            for (int i = 0; i < sections.length; i++) {
                sections[i] = checkBounds(world, layout, PLAN.sections.get(i));
            }
            layout.build();
            // Do not generate chunks for a layout that crosses spawn protection.
            for (BlockPos pos : layout.blocks.keySet()) {
                if (!world.isBlockModifiable(player, pos)) {
                    throw new CommandException(TEXT + "obstructed", pos.getX(), pos.getY(), pos.getZ());
                }
            }
            for (AxisAlignedBB section : sections) checkSpace(world, section);
        } else {
            for (Section section : PLAN.sections) checkSpace(world, checkBounds(world, layout, section));
            layout.build();
        }

        return new LairBuildWork(world, () -> new LairBuildWork.Cursor() {
            private final Iterator<Map.Entry<BlockPos, IBlockState>> it = layout.blocks.entrySet().iterator();
            private Map.Entry<BlockPos, IBlockState> block;

            @Override public boolean advance() {
                if (!it.hasNext()) return false;
                block = it.next();
                return true;
            }
            @Override public BlockPos position() { return block.getKey(); }
            @Override public IBlockState state() { return block.getValue(); }
        }, pos -> {
            if (!world.isBlockModifiable(player, pos) || !buried && world.getBlockState(pos).getBlock() != Blocks.AIR) {
                throw new CommandException(TEXT + "obstructed", pos.getX(), pos.getY(), pos.getZ());
            }
        }, () -> {
            for (int stage = 0; stage < PLAN.gates.length; stage++) {
                linkGate(world, layout.gateRoot(PLAN.gates[stage], false), forward, stage, false, false, stage == 1 || stage == 2);
            }
            linkGate(world, layout.gateRoot(PLAN.arena.start, PLAN.grand), forward, SpiderLairLayout.QUEEN_STAGE, PLAN.grand, false);
            if (buried) QueenDungeonBuilder.clearCreatures(world, footprint(floor, forward));
            LairEntranceData.get(world).record(floor.up(), forward, PLAN);
            finish.run();
        }, TEXT + "obstructed", buried ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState());
    }

    /** Underground anything but another lair or somebody's home may be dug through. */
    private static void checkGround(WorldServer world, EntityPlayerMP player, Layout layout, AxisAlignedBB volume)
            throws CommandException {
        if (QueenDungeons.intersectsThemed(world, volume)) throw new CommandException("necrocraft.queen_dungeon.overlap");
        for (BlockPos pos : layout.blocks.keySet()) {
            if (!world.isBlockModifiable(player, pos)) throw new CommandException(TEXT + "obstructed", pos.getX(), pos.getY(), pos.getZ());
        }
        BlockPos min = new BlockPos(volume.minX, volume.minY, volume.minZ);
        BlockPos max = new BlockPos(volume.maxX - 1, volume.maxY - 1, volume.maxZ - 1);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) world.getChunkFromChunkCoords(x, z);
        }
        if (!world.getEntitiesWithinAABB(net.minecraft.entity.player.EntityPlayer.class, volume).isEmpty()) {
            throw new CommandException(TEXT + "occupied");
        }
        for (BlockPos pos : layout.blocks.keySet()) {
            if (QueenDungeonBuilder.lived(world, pos, world.getBlockState(pos))) {
                throw new CommandException(TEXT + "obstructed", pos.getX(), pos.getY(), pos.getZ());
            }
        }
    }

    static void linkGate(WorldServer world, BlockPos root, EnumFacing forward, int stage, boolean grand, boolean qa)
            throws CommandException {
        linkGate(world, root, forward, stage, grand, qa, false);
    }

    static void linkGate(WorldServer world, BlockPos root, EnumFacing forward, int stage, boolean grand, boolean qa,
                         boolean externalLighting) throws CommandException {
        List<BlockPos> cells = SpiderGate.cells(root, forward, grand);
        for (BlockPos part : cells) {
            SpiderGateTile tile = SpiderGate.tile(world, part);
            if (tile == null) throw new CommandException(TEXT + "gate_error");
            tile.link(root, forward, stage, grand, qa, externalLighting);
        }
        for (BlockPos part : cells) SpiderGate.tile(world, part).sync();
    }

    private static AxisAlignedBB checkBounds(WorldServer world, Layout layout, Section section) throws CommandException {
        BlockPos cornerA = layout.at(section.left, 0, section.start);
        BlockPos cornerB = layout.at(section.right, section.roof, section.end);
        BlockPos min = new BlockPos(Math.min(cornerA.getX(), cornerB.getX()), cornerA.getY(), Math.min(cornerA.getZ(), cornerB.getZ()));
        BlockPos max = new BlockPos(Math.max(cornerA.getX(), cornerB.getX()), cornerB.getY(), Math.max(cornerA.getZ(), cornerB.getZ()));
        if (min.getY() < 0 || max.getY() >= world.getHeight()
                || !world.getWorldBorder().contains(min) || !world.getWorldBorder().contains(max)) {
            throw new CommandException(TEXT + "bounds");
        }
        AxisAlignedBB volume = new AxisAlignedBB(min, max.add(1, 1, 1));
        if (QueenDungeons.intersectsThemed(world, volume)) throw new CommandException("necrocraft.queen_dungeon.overlap");
        return volume;
    }

    private static void checkSpace(WorldServer world, AxisAlignedBB volume) throws CommandException {
        BlockPos min = new BlockPos(volume.minX, volume.minY, volume.minZ);
        BlockPos max = new BlockPos(volume.maxX - 1, volume.maxY - 1, volume.maxZ - 1);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) world.getChunkFromChunkCoords(x, z);
        }
        if (!world.getEntitiesWithinAABB(EntityLivingBase.class, volume, EntityLivingBase::isEntityAlive).isEmpty()) {
            throw new CommandException(TEXT + "occupied");
        }
        for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
            if (world.getBlockState(pos).getBlock() != Blocks.AIR) {
                throw new CommandException(TEXT + "obstructed", pos.getX(), pos.getY(), pos.getZ());
            }
        }
    }

    static final class Layout {
        final BlockPos origin;
        final EnumFacing forward;
        final Map<BlockPos, IBlockState> blocks = new LinkedHashMap<>();
        final IBlockState brick = Blocks.STONEBRICK.getDefaultState();
        final IBlockState cracked = brick.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);
        final IBlockState mossy = brick.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
        final IBlockState basalt = Blocks.COBBLESTONE.getDefaultState();
        final IBlockState inlay = Blocks.OBSIDIAN.getDefaultState();
        final IBlockState violet = Blocks.PURPUR_BLOCK.getDefaultState();
        final IBlockState light = LairDecor.LAMP.getDefaultState();
        final IBlockState web = Blocks.WEB.getDefaultState();
        final Palette[] palettes = {
                new Palette(mossy, terracotta(EnumDyeColor.YELLOW)),
                new Palette(Blocks.PRISMARINE.getDefaultState(), terracotta(EnumDyeColor.CYAN)),
                new Palette(Blocks.QUARTZ_BLOCK.getDefaultState(), violet),
                new Palette(Blocks.RED_NETHER_BRICK.getDefaultState(), terracotta(EnumDyeColor.ORANGE)),
                new Palette(terracotta(EnumDyeColor.PURPLE), Blocks.GOLD_BLOCK.getDefaultState())
        };

        Layout(BlockPos origin, EnumFacing forward) {
            this.origin = origin;
            this.forward = forward;
        }

        BlockPos at(int x, int y, int z) { return SpiderLairLayout.at(origin, forward, x, y, z); }

        BlockPos gateRoot(int z, boolean grand) { return at(SpiderLairLayout.gateX(grand), 1, z); }

        void build() { build(true); }

        void build(boolean adorn) {
            int lastPassage = PLAN.passages.length - 1;
            for (int stage = 0; stage < PLAN.rooms.length; stage++) {
                room(PLAN.rooms[stage], stage);
                decorate(PLAN.rooms[stage], stage);
                passage(PLAN.passages[stage], stage == lastPassage);
            }
            Palette queen = palettes[SpiderLairLayout.QUEEN_STAGE];
            room(PLAN.arena, SpiderLairLayout.QUEEN_STAGE);
            arenaFloor(PLAN.arena, PLAN.bossDepth, queen);
            for (int stage = 0; stage < PLAN.gates.length; stage++) {
                Section room = PLAN.rooms[stage];
                roomArch(room.start, palettes[stage]);
                roomArch(room.end, palettes[stage]);
                gate(PLAN.gates[stage], PLAN.passages[stage], palettes[stage], false);
            }
            Section approach = PLAN.passages[lastPassage];
            gate(PLAN.arena.start, approach, queen, PLAN.grand);
            arenaApproach(approach, queen);
            for (LairTorchSequence.Fixture torch : LairTorchSequence.fixtures(PLAN)) {
                put(torch.x, torch.height + 1, torch.depth, LairDecor.onWall(LairDecor.RED_TORCH, torch.face(forward)));
            }
            if (adorn) greyDecor();
            cocoonPassage();
        }

        private void cocoonPassage() {
            Section room = PLAN.rooms[2];
            Palette palette = palettes[2];
            // Keep the existing stonework, arches, quartz/purpur trim and webs.
            // Black out the chamber and its entrance/exit vestibules at generation.
            for (Map.Entry<BlockPos, IBlockState> entry : blocks.entrySet()) {
                BlockPos delta = entry.getKey().subtract(origin);
                int z = delta.getX() * forward.getFrontOffsetX() + delta.getZ() * forward.getFrontOffsetZ();
                if (z >= PLAN.gates[1] && z <= PLAN.gates[2] && entry.getValue() == light)
                    entry.setValue(palette.stone);
            }
            // Alternating stone screens hide the exit and create an uninterrupted,
            // level route around them (no jumps required). Preserve side ribs.
            for (int z = room.start + 12; z < room.end - 7; z += 14) {
                boolean left = ((z - room.start - 12) / 14) % 2 == 0;
                int lo = left ? room.left + 1 : -1;
                int hi = left ? 0 : room.right - 1;
                for (int x = lo; x <= hi; x++) {
                    for (int y = 1; y <= 4; y++) put(x, y, z, y == 4 ? palette.trim : stone(x, y, z));
                    if (x % 4 == 0) put(x, 5, z, web);
                }
            }
            put(3, 2, PLAN.gates[2] - 1, Blocks.STONE_BUTTON.getDefaultState()
                    .withProperty(net.minecraft.block.BlockButton.FACING, forward.getOpposite()));
            for (int i = 0; i < CrimsonCocoonRoom.COUNT; i++) {
                int x = CrimsonCocoonRoom.x(i), z = room.start + CrimsonCocoonRoom.depth(i);
                int y = CrimsonCocoonRoom.height(i) + 1;
                for (int hang = y + 1; hang < room.roof; hang++)
                    put(x, hang, z, SwampCocoons.SILK.getDefaultState());
                put(x, y, z, SwampCocoons.BROOD.getDefaultState());
            }
        }

        /**
         * Digs the lair out of the rock: a stone skin first, then the empty insides, then the lair's own blocks, so
         * that nothing hanging is placed before what holds it. The open front gets a wall.
         */
        void bury() {
            Map<BlockPos, IBlockState> own = new LinkedHashMap<>(blocks);
            blocks.clear();
            IBlockState rock = Blocks.STONE.getDefaultState(), air = Blocks.AIR.getDefaultState();
            for (Section s : PLAN.sections)
                for (int z = s.start - 1; z <= s.end + 1; z++)
                    for (int y = -1; y <= s.roof + 1; y++)
                        for (int x = s.left - 1; x <= s.right + 1; x++)
                            if (!within(x, y, z)) blocks.put(at(x, y, z), rock);
            for (Section s : PLAN.sections)
                for (int z = s.start; z <= s.end; z++)
                    for (int y = 0; y <= s.roof; y++)
                        for (int x = s.left; x <= s.right; x++) blocks.put(at(x, y, z), air);
            for (Map.Entry<BlockPos, IBlockState> block : own.entrySet()) {
                blocks.remove(block.getKey());
                blocks.put(block.getKey(), block.getValue());
            }
            Section first = PLAN.sections.get(0);
            for (int x = first.left; x <= first.right; x++)
                for (int y = 1; y < first.roof; y++)
                    if (blocks.get(at(x, y, first.start)) == air) blocks.put(at(x, y, first.start), brick);
        }

        private boolean within(int x, int y, int z) {
            for (Section s : PLAN.sections)
                if (x >= s.left && x <= s.right && y >= 0 && y <= s.roof && z >= s.start && z <= s.end) return true;
            return false;
        }

        private void greyDecor() {
            Section second=PLAN.rooms[1], third=PLAN.rooms[2], fourth=PLAN.rooms[3];
            EnumFacing right=forward.rotateY();
            blocks.putIfAbsent(at(second.left+2,second.roof-4,second.start+7),LairDecor.onWall(LairDecor.GREY_SAIL,right));
            for (int dz : new int[]{-1,1}) for (int y=second.roof-2;y<second.roof;y++)
                blocks.putIfAbsent(at(second.left+2,y,second.start+7+dz),LairDecor.GREY_TETHER.getDefaultState());

            int niche=third.left+2;
            for (int dz : new int[]{8,11}) {
                blocks.putIfAbsent(at(niche,third.roof-2,third.start+dz),LairDecor.GREY_COCOON.getDefaultState());
                blocks.putIfAbsent(at(niche,third.roof-1,third.start+dz),LairDecor.GREY_TETHER.getDefaultState());
            }
            blocks.putIfAbsent(at(niche,third.roof-1,third.start+9),LairDecor.GREY_CAGE.getDefaultState());
            blocks.putIfAbsent(at(niche,third.roof-1,third.start+7),LairDecor.GREY_DRIPSTONE.getDefaultState());
            blocks.putIfAbsent(at(fourth.right-2,fourth.roof-1,fourth.start+14),LairDecor.GREY_DRIPSTONE.getDefaultState());
            blocks.putIfAbsent(at(fourth.right-2,1,fourth.start+13),LairDecor.GREY_COCOON.getDefaultState());

            // Nine adjoining non-solid panels form one web. Use the world axes so the UVs join in every orientation.
            BlockPos center=at(0,PLAN.arena.roof-4,PLAN.bossDepth);
            for (int z=-1;z<=1;z++) for (int x=-1;x<=1;x++) {
                blocks.putIfAbsent(center.add(x*3,0,z*3),LairDecor.GREY_CROWN.getDefaultState()
                        .withProperty(LairDecor.CROWN_TILE,(z+1)*3+x+1));
            }
            for (int x : new int[]{-3,3}) for (int z : new int[]{-3,3}) {
                for (int y=1;y<=3;y++) blocks.putIfAbsent(center.add(x,y,z),LairDecor.GREY_TETHER.getDefaultState());
            }
        }

        private void shell(Section section, boolean openFarEnd) {
            int opening = SpiderLairLayout.gateX(false);
            for (int z = section.start; z <= section.end; z++) {
                for (int x = section.left; x <= section.right; x++) {
                    put(x, 0, z, stone(x, 0, z));
                    put(x, section.roof, z, stone(x, section.roof, z));
                    boolean side = x == section.left || x == section.right;
                    boolean ends = z == section.start || z == section.end;
                    if (!side && !ends) continue;
                    for (int y = 1; y < section.roof; y++) {
                        boolean entrance = ends && (z == section.start || openFarEnd)
                                && x >= opening && x < opening + SpiderGate.WIDTH && y <= SpiderGate.HEIGHT + 1;
                        if (!entrance) put(x, y, z, stone(x, y, z));
                    }
                }
            }
        }

        private void room(Section section, int stage) {
            boolean arena = stage == SpiderLairLayout.QUEEN_STAGE;
            Palette palette = palettes[stage];
            shell(section, !arena);
            for (int z = section.start + 1; z < section.end; z++) {
                put(section.left, 2, z, palette.stone);
                put(section.right, 2, z, palette.stone);
                put(section.left, section.roof - 2, z, palette.trim);
                put(section.right, section.roof - 2, z, palette.trim);
            }
            // Ribs, low ledges and webs stay near the walls, leaving the center clear.
            int[] ribs = {section.left + 1, section.right - 1};
            for (int z = section.start + 4; z < section.end - 2; z += arena ? 7 : 5) {
                for (int x : ribs) {
                    for (int y = 1; y < section.roof; y++) {
                        IBlockState block = y == section.roof - 2 ? light : y == 2 ? palette.trim
                                : y == 1 ? inlay : palette.stone;
                        put(x, y, z, block);
                    }
                    put(x, section.roof - 2, z + 1, web);
                    put(x, 1, z + 1, palette.stone);
                }
            }
            int edge = arena ? 11 : 5;
            for (int z = section.start + 1; z < section.end; z++) {
                IBlockState block = (z - section.start) % 4 == 0 ? palette.trim : palette.stone;
                put(-edge, 0, z, block);
                put(edge - 1, 0, z, block);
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
            if (arena) arenaEdges(section, palette);
        }

        private void arenaEdges(Section section, Palette palette) {
            for (int x = section.left + 2; x <= section.right - 2; x++) {
                if (x >= -9 && x <= 8) continue;
                put(x, 1, section.end - 2, palette.stone);
                put(x, 1, section.end - 3, x % 4 == 0 ? palette.trim : inlay);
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
            Palette palette = palettes[stage];
            int[] columns = {room.left + 3, room.right - 3};
            for (int z = room.start + 6; z <= room.end - 3; z += 6) {
                for (int x : columns) {
                    put(x, 1, z, palette.stone);
                    put(x, 2, z, palette.trim);
                    put(x, room.roof - 1, z, palette.stone);
                    if (stage >= 2) put(x, room.roof - 2, z, web);
                }
                for (int x = room.left + 2; x < room.right - 1; x++) {
                    put(x, room.roof - 1, z, x % 5 == 0 ? light : x % 2 == 0 ? palette.trim : palette.stone);
                }
            }
            if (stage == 1) {
                for (int x : new int[]{room.left + 5, room.right - 5}) {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -2; dz <= 2; dz++) {
                        put(x + dx, 0, (room.start + room.end) / 2 + dz, palette.trim);
                    }
                }
            }
        }

        private void arenaFloor(Section arena, int center, Palette palette) {
            IBlockState silver = Blocks.SEA_LANTERN.getDefaultState();
            for (int z = arena.start + 10; z < arena.end - 1; z++) {
                for (int x = arena.left + 4; x <= arena.right - 4; x++) {
                    int dist = x * x + (z - center) * (z - center);
                    if (dist >= 69 && dist <= 91 || dist >= 174 && dist <= 205) {
                        put(x, 0, z, (x == 0 || z == center) ? silver : dist <= 91 ? palette.trim : palette.stone);
                    }
                    if (Math.abs(x) == Math.abs(z - center) && dist <= 130) put(x, 0, z, violet);
                }
            }
            int[] columns = {arena.left + 4, arena.right - 4};
            for (int z = arena.start + 12; z < arena.end - 3; z += 9) {
                for (int x : columns) {
                    put(x, 1, z, inlay);
                    put(x, 2, z, palette.trim);
                    put(x, 3, z, light);
                    for (int y = 4; y <= 12; y++) put(x, y, z, y == 11 ? palette.trim : palette.stone);
                    put(x, 12, z + 1, web);
                }
                for (int x = arena.left + 2; x <= arena.right - 2; x++) {
                    put(x, arena.roof - 3, z, x % 7 == 0 ? silver : x % 4 == 0 ? palette.trim : palette.stone);
                    if (Math.abs(x) > 10 && x % 5 == 0) put(x, arena.roof - 4, z, web);
                }
            }

        }

        private void passage(Section section, boolean approach) {
            shell(section, true);
            for (int z = section.start + 2; z < section.end; z += 5) {
                put(section.left + 1, 4, z, web);
                put(section.right - 1, 4, z, web);
                if (!approach) {
                    put(-1, 6, z, light);
                    put(0, 6, z, light);
                }
            }
            for (int z = section.start + 1; z < section.end; z++) {
                put(-2, 0, z, cracked);
                put(1, 0, z, cracked);
            }
        }

        private void roomArch(int z, Palette palette) {
            int left = SpiderLairLayout.gateX(false) - 1;
            int right = left + SpiderGate.WIDTH + 1;
            int top = SpiderGate.HEIGHT + 2;
            for (int y = 1; y < top; y++) {
                IBlockState block = y == top - 2 ? light : y == 2 ? palette.trim : palette.stone;
                put(left, y, z, block);
                put(right, y, z, block);
            }
            for (int x = left; x <= right; x++) put(x, top, z, x == left || x == right ? palette.stone : palette.trim);
        }

        private void gate(int z, Section passage, Palette palette, boolean grand) {
            int left = SpiderLairLayout.gateX(grand) - 1;
            int right = left + (grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH) + 1;
            int cap = (grand ? SpiderGate.BOSS_HEIGHT : SpiderGate.HEIGHT) + 1;
            for (int x = passage.left + 1; x < passage.right; x++) {
                for (int y = 1; y < passage.roof; y++) {
                    boolean jamb = (x == left || x == right) && y < cap;
                    boolean beam = y == cap && x >= left && x <= right;
                    IBlockState block = jamb && y == cap - 2 ? light
                            : beam || (jamb && y == 2) ? palette.trim : jamb ? palette.stone : brick;
                    put(x, y, z, block);
                }
            }
            // Replace the entire opening in the shared passage/arena end wall, leaving floor and cap intact.
            for (BlockPos pos : SpiderGate.cells(gateRoot(z, grand), forward, grand)) {
                blocks.put(pos, SpiderGate.BLOCK.getDefaultState());
            }
        }

        private void arenaApproach(Section passage, Palette palette) {
            int left = SpiderLairLayout.gateX(PLAN.grand);
            int right = left + SpiderGate.BOSS_WIDTH - 1;
            for (int z = passage.end - 8; z <= passage.end; z++) {
                IBlockState block = z == passage.end - 6 || z == passage.end - 2 ? light
                        : (passage.end - z) % 4 == 0 ? palette.trim : palette.stone;
                put(left, 0, z, block);
                put(right, 0, z, block);
            }
        }

        private IBlockState stone(int x, int y, int z) {
            int band = Math.floorMod(x * 11 + y * 7 + z * 5, 17);
            if (band < 3) return basalt;
            if (band < 6) return cracked;
            if (band < 8) return mossy;
            return brick;
        }

        private void put(int x, int y, int z, IBlockState block) { blocks.put(at(x, y, z), block); }

        private static IBlockState terracotta(EnumDyeColor color) {
            return Blocks.STAINED_HARDENED_CLAY.getDefaultState().withProperty(BlockColored.COLOR, color);
        }

        private static final class Palette {
            final IBlockState stone, trim;

            Palette(IBlockState stone, IBlockState trim) {
                this.stone = stone;
                this.trim = trim;
            }
        }
    }

}
