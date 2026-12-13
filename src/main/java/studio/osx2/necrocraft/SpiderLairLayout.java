package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

enum SpiderLairLayout {
    LEGACY(
            new Section[]{new Section(8, 0, 17, 8), new Section(8, 24, 41, 8)},
            new Section[]{new Section(3, 17, 24, 6), new Section(4, 41, 74, 6)},
            new int[]{21, 43}, new Section(16, 74, 105, 13), 98, false),
    EXPANDED(
            new Section[]{new Section(11, 0, 24, 10), new Section(13, 31, 59, 12),
                    new Section(15, 68, 100, 13), new Section(17, 110, 145, 15)},
            new Section[]{new Section(4, 24, 31, 7), new Section(5, 59, 68, 8),
                    new Section(5, 100, 110, 8), new Section(6, 145, 161, 9)},
            new int[]{27, 63, 104, 150}, new Section(25, 161, 208, 21), 192, false),
    DEEP(
            EXPANDED.rooms,
            new Section[]{EXPANDED.passages[0], EXPANDED.passages[1], EXPANDED.passages[2], new Section(6, 145, 184, 9)},
            EXPANDED.gates, new Section(25, 184, 231, 21), 215, false),
    VAULT(DEEP.rooms, DEEP.passages, DEEP.gates, DEEP.arena, DEEP.bossDepth, true),
    COCOON_VAULT(
            new Section[]{DEEP.rooms[0], DEEP.rooms[1], new Section(15, 68, 148, 13),
                    new Section(17, 158, 193, 15)},
            new Section[]{DEEP.passages[0], DEEP.passages[1], new Section(5, 148, 158, 8),
                    new Section(6, 193, 232, 9)},
            new int[]{27, 63, 152, 198}, new Section(25, 232, 279, 21), 263, true);

    static final int QUEEN_STAGE = 4;

    final Section[] rooms, passages;
    final int[] gates;
    final Section arena;
    final int bossDepth;
    final boolean grand;
    final List<Section> sections = new ArrayList<>();

    SpiderLairLayout(Section[] rooms, Section[] passages, int[] gates, Section arena, int bossDepth, boolean grand) {
        this.rooms = rooms;
        this.passages = passages;
        this.gates = gates;
        this.arena = arena;
        this.bossDepth = bossDepth;
        this.grand = grand;
        for (int i = 0; i < rooms.length; i++) {
            sections.add(rooms[i]);
            sections.add(passages[i]);
        }
        sections.add(arena);
    }

    static BlockPos at(BlockPos entrance, EnumFacing forward, int x, int y, int depth) {
        return entrance.offset(forward, depth).offset(forward.rotateY(), x).add(0, y, 0);
    }

    static BlockPos at(LairEntranceData data, int x, int y, int depth) {
        return at(data.entrance, data.forward, x, y, depth);
    }

    boolean expanded() { return this != LEGACY; }

    static int gateX(boolean grand) { return -(grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH) / 2; }

    BlockPos arenaGateRoot(BlockPos entrance, EnumFacing forward) {
        return at(entrance, forward, gateX(grand), 0, arena.start);
    }

    BlockPos arenaGateRoot(LairEntranceData data) { return arenaGateRoot(data.entrance, data.forward); }

    BlockPos bossHome(LairEntranceData data) { return at(data, 0, 0, bossDepth); }

    boolean insideArena(LairEntranceData data, Entity entity) {
        return data.entrance != null && arena.bounds(data).contains(entity.getPositionVector());
    }

    static final class Section {
        final int left, right, start, end, roof;

        Section(int halfWidth, int start, int end, int roof) {
            this.left = -halfWidth;
            this.right = halfWidth - 1;
            this.start = start;
            this.end = end;
            this.roof = roof;
        }

        AxisAlignedBB bounds(LairEntranceData data) {
            BlockPos a = at(data, left, -1, start);
            BlockPos b = at(data, right, roof, end);
            return new AxisAlignedBB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                    Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1);
        }
    }
}
