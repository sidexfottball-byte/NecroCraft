package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

/**
 * The furnishing of one gate dungeon. The middle aisle, the middle of the master's room and its far end stay clear:
 * the doors, the reward chest, the way out and the master stand there.
 */
final class GateHall {
    private final World world;
    private final int id;
    private final IBlockState wall, fence, accent;
    private final boolean snowy;

    private GateHall(World world, int id, int rank) {
        this.world = world;
        this.id = id;
        wall = GateDungeon.wall(rank);
        snowy = rank == GateDungeon.SNOW_RANK;
        fence = snowy ? Blocks.STAINED_GLASS_PANE.getStateFromMeta(3)
                : (rank < 2 ? Blocks.COBBLESTONE_WALL : rank < 4 ? Blocks.NETHER_BRICK_FENCE : Blocks.IRON_BARS).getDefaultState();
        accent = (snowy ? Blocks.QUARTZ_BLOCK : rank < 2 ? Blocks.MOSSY_COBBLESTONE : rank < 4 ? Blocks.RED_NETHER_BRICK : Blocks.END_BRICKS).getDefaultState();
    }

    private void set(int x, int y, int z, IBlockState state) {
        world.setBlockState(GateDungeon.at(id, x, GateRules.FLOOR + y, z), state, 2);
    }

    /** How far before the far wall the throne's seat stands. */
    static final int SEAT = 4;
    /** Height of the dais over the floor of the hall. */
    static final int DAIS = 2;

    static void furnish(World world, int id, int rank, int[][] rooms, boolean royal, boolean marshal) {
        GateHall hall = new GateHall(world, id, rank);
        hall.lobby(rooms[0]);
        for (int i = 1; i < rooms.length; i++) {
            boolean last = i == rooms.length - 1;
            if (last && marshal) {
                hall.warHall(rooms[i]);
                continue;
            }
            if (last && royal) {
                hall.throneHall(rooms[i]);
                continue;
            }
            hall.shell(rooms[i]);
            if (last) hall.throne(rooms[i]);
            else hall.hall(rooms[i], i);
        }
        if (hall.snowy) for (int[] room : rooms) hall.frost(room);
    }

    /** The snow hall: drifts of snow on the floor and icicles under the vault, the same places for the same gate. */
    private void frost(int[] room) {
        java.util.Random random = new java.util.Random(id * 131L + room[0]);
        int half = room[2], from = room[0], to = room[1], top = GateRules.CEILING - GateRules.FLOOR;
        int drifts = (half * 2 + 1) * (to - from) / 9;
        for (int i = 0; i < drifts; i++) {
            int x = random.nextInt(half * 2 - 1) - half + 1, z = from + 1 + random.nextInt(Math.max(1, to - from - 1)), layers = 1 + random.nextInt(3);
            if (world.isAirBlock(GateDungeon.at(id, x, GateRules.FLOOR + 1, z))
                    && world.getBlockState(GateDungeon.at(id, x, GateRules.FLOOR, z)).isFullBlock())
                set(x, 1, z, Blocks.SNOW_LAYER.getDefaultState().withProperty(net.minecraft.block.BlockSnow.LAYERS, layers));
        }
        int icicles = (half * 2 + 1) * (to - from) / 22;
        for (int i = 0; i < icicles; i++) {
            int x = random.nextInt(half * 2 - 1) - half + 1, z = from + 1 + random.nextInt(Math.max(1, to - from - 1)), length = 1 + random.nextInt(3);
            for (int y = top - 1; y > top - 1 - length; y--) {
                if (!world.isAirBlock(GateDungeon.at(id, x, GateRules.FLOOR + y, z))) break;
                set(x, y, z, Blocks.PACKED_ICE.getDefaultState());
            }
        }
    }

    /**
     * Igris's hall, bare and solemn as in a story: a red way between knights of stone and great columns, banners on the
     * walls, fire, and at the far end steps up to the throne under a tall red window.
     */
    private void throneHall(int[] room) {
        int half = room[2], from = room[0], to = room[1], top = GateRules.CEILING - GateRules.FLOOR;
        IBlockState black = Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(15), brick = Blocks.STONEBRICK.getDefaultState(),
                carved = Blocks.STONEBRICK.getStateFromMeta(3), slab = Blocks.STONE_SLAB.getStateFromMeta(5),
                carpet = Blocks.CARPET.getStateFromMeta(14), red = Blocks.STAINED_GLASS.getStateFromMeta(14),
                glow = Blocks.GLOWSTONE.getDefaultState(), gold = Blocks.GOLD_BLOCK.getDefaultState();
        for (int x = -half; x <= half; x++)
            for (int z = from; z <= to; z++) set(x, 0, z, Math.floorMod(x, 5) == 0 || (z - from) % 5 == 0 ? brick : black);
        // The way, with lamps hidden under its borders.
        for (int z = from; z <= to - 10; z++)
            for (int x = -3; x <= 3; x++) {
                if (Math.abs(x) == 3) set(x, 0, z, (z - from) % 4 == 2 ? glow : gold);
                set(x, 1, z, carpet);
            }
        for (int side = -1; side <= 1; side += 2) {
            // Two rows of columns up to the vault.
            for (int z = from + 8; z <= to - 12; z += 10) {
                int cx = side * 14;
                for (int x = -2; x <= 2; x++)
                    for (int dz = -2; dz <= 2; dz++) {
                        boolean corner = Math.abs(x) == 2 && Math.abs(dz) == 2, core = Math.abs(x) < 2 && Math.abs(dz) < 2;
                        if (!corner) {
                            set(cx + x, 1, z + dz, carved);
                            set(cx + x, top - 1, z + dz, carved);
                        }
                        if (core) for (int y = 2; y < top - 1; y++) set(cx + x, y, z + dz, y == 7 || y == 14 ? carved : brick);
                    }
                for (int dz = -1; dz <= 1; dz++) set(cx - side, 5, z + dz, glow);
            }
            // Knights of stone stand guard along the way, with fire between them.
            for (int z = from + 8; z <= to - 14; z += 10) {
                set(side * 7, 1, z, carved);
                set(side * 7, 2, z, GateDecor.STATUE.getDefaultState());
            }
            for (int z = from + 3; z <= to - 11; z += 5) {
                if ((z - from) % 10 == 8) continue;
                set(side * 5, 1, z, GateDecor.BRAZIER.getDefaultState());
            }
            // Banners on the side walls, lamps between them.
            for (int z = from + 5; z <= to - 6; z += 10) {
                for (int y = 8; y <= 14; y += 3) set(side * half, y, z, GateDecor.BANNER.getDefaultState());
                for (int y = 3; y <= 15; y += 4) set(side * (half + 1), y, z + 5 <= to ? z + 5 : z, glow);
                set(side * (half - 2), 1, z + 3, GateDecor.BRAZIER.getDefaultState());
            }
        }
        // The dais: half a block at a time, so that it is walked up, not jumped.
        for (int x = -12; x <= 12; x++) {
            set(x, 1, to - 10, slab);
            set(x, 1, to - 9, brick);
            set(x, 1, to - 8, brick);
            set(x, 2, to - 8, slab);
            for (int z = to - 7; z <= to; z++) {
                set(x, 1, z, brick);
                set(x, 2, z, Math.abs(x) == 12 || z == to - 7 ? carved : black);
            }
        }
        for (int x = -2; x <= 2; x++) {
            set(x, 1, to - 10, Blocks.STONE_SLAB.getStateFromMeta(6));
            set(x, 1, to - 9, Blocks.NETHER_WART_BLOCK.getDefaultState());
            set(x, 1, to - 8, Blocks.NETHER_WART_BLOCK.getDefaultState());
            set(x, 2, to - 8, Blocks.STONE_SLAB.getStateFromMeta(6));
            for (int z = to - 7; z < to - SEAT; z++) set(x, DAIS, z, Blocks.NETHER_WART_BLOCK.getDefaultState());
        }
        for (int side = -1; side <= 1; side += 2) {
            set(side * 4, DAIS + 1, to - SEAT, GateDecor.BRAZIER.getDefaultState());
            set(side * 9, DAIS + 1, to - 6, GateDecor.BRAZIER.getDefaultState());
            set(side * 7, DAIS + 1, to - 2, carved);
            set(side * 7, DAIS + 2, to - 2, GateDecor.STATUE.getDefaultState());
        }
        set(0, DAIS + 1, to - SEAT, GateDecor.THRONE.getDefaultState());
        set(0, DAIS + 1, to - SEAT + 1, GateDecor.THRONE_BACK.getDefaultState());
        set(0, DAIS + 3, to - SEAT + 1, GateDecor.THRONE_BACK.getDefaultState());
        // The tall red window behind it, lit from the other side.
        for (int x = -7; x <= 7; x++)
            for (int y = 5; y <= 17 - Math.abs(x) / 2; y++) {
                boolean lead = x % 3 == 0 || y % 6 == 4;
                set(x, y, to + 1, lead ? Blocks.OBSIDIAN.getDefaultState() : red);
                set(x, y, to + 2, lead ? Blocks.OBSIDIAN.getDefaultState() : Blocks.MAGMA.getDefaultState());
            }
    }

    /**
     * The hall of the Grand Marshal: an army of stone drawn up in ranks that face an empty throne, great swords planted
     * in the floor, a round field of battle before the steps, violet fire under a violet window.
     */
    private void warHall(int[] room) {
        int half = room[2], from = room[0], to = room[1], top = GateRules.CEILING - GateRules.FLOOR;
        IBlockState black = Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(15), brick = Blocks.NETHER_BRICK.getDefaultState(),
                violet = Blocks.PURPUR_BLOCK.getDefaultState(), shaft = Blocks.PURPUR_PILLAR.getDefaultState(),
                carpet = Blocks.CARPET.getStateFromMeta(10), glass = Blocks.STAINED_GLASS.getStateFromMeta(10),
                lamp = Blocks.SEA_LANTERN.getDefaultState(), carved = Blocks.STONEBRICK.getStateFromMeta(3),
                steel = Blocks.IRON_BLOCK.getDefaultState(), dark = Blocks.OBSIDIAN.getDefaultState();
        int middle = to - 28;
        for (int x = -half; x <= half; x++)
            for (int z = from; z <= to; z++) {
                double far = Math.sqrt(x * x + (z - middle) * (z - middle));
                set(x, 0, z, Math.abs(far - 17) < .7 || Math.abs(far - 11) < .5 ? violet
                        : far < 17 && (x == 0 || z == middle || Math.abs(x) == Math.abs(z - middle)) && far > 11 ? lamp
                        : Math.floorMod(x, 6) == 0 || (z - from) % 6 == 0 ? brick : black);
            }
        // Lamps let into the floor over the whole hall, and fire all round the field.
        for (int x = -30; x <= 30; x += 6)
            for (int z = from + 3; z <= to - 12; z += 6) set(x, 0, z, lamp);
        for (int i = 0; i < 12; i++) {
            double angle = (i + .5) * Math.PI / 6;
            set((int) Math.round(Math.cos(angle) * 19), 1, middle + (int) Math.round(Math.sin(angle) * 19), GateDecor.BRAZIER.getDefaultState());
        }
        for (int z = from; z <= middle - 18; z++)
            for (int x = -2; x <= 2; x++) set(x, 1, z, carpet);
        for (int side = -1; side <= 1; side += 2) {
            // The army: ranks of stone knights between the door and the field.
            for (int x = 8; x <= 24; x += 4)
                for (int z = from + 5; z <= middle - 20; z += 5) {
                    set(side * x, 1, z, carved);
                    set(side * x, 2, z, GateDecor.STATUE.getDefaultState());
                }
            for (int z = from + 3; z <= middle - 18; z += 5) set(side * 4, 1, z, GateDecor.BRAZIER.getDefaultState());
            // Great swords driven into the floor round the field.
            for (int z = middle - 12; z <= middle + 12; z += 12) {
                int x = side * (z == middle ? 22 : 20);
                for (int y = 1; y <= 7; y++) set(x, y, z, steel);
                for (int d = -2; d <= 2; d++) set(x, 8, z + d, dark);
                for (int y = 9; y <= 11; y++) set(x, y, z, shaft);
                set(x, 12, z, lamp);
                set(x - side, 1, z, GateDecor.BONES.getDefaultState());
            }
            // Columns by the walls with light let into them, and banners between.
            for (int z = from + 7; z <= to - 6; z += 11) {
                for (int y = 1; y < top; y++) {
                    set(side * (half - 3), y, z, y == 6 || y == 13 ? lamp : shaft);
                    set(side * (half - 3), y, z + 1, y == 6 || y == 13 ? lamp : shaft);
                }
                for (int y = 8; y <= 14; y += 3) set(side * half, y, z + 5, GateDecor.BANNER.getDefaultState());
                set(side * (half - 3), 1, z - 2, GateDecor.OBELISK.getDefaultState());
            }
        }
        // The steps and the empty throne.
        for (int x = -12; x <= 12; x++) {
            set(x, 1, to - 9, Blocks.STONE_SLAB.getStateFromMeta(6));
            for (int z = to - 8; z <= to; z++) set(x, 1, z, violet);
            for (int z = to - 7; z <= to; z++) set(x, 2, z, z == to - 7 ? Blocks.PURPUR_SLAB.getDefaultState() : Math.abs(x) == 12 ? carved : black);
        }
        for (int x = -2; x <= 2; x++)
            for (int z = to - 6; z < to - SEAT; z++) set(x, DAIS, z, violet);
        for (int side = -1; side <= 1; side += 2) {
            set(side * 4, DAIS + 1, to - SEAT, GateDecor.BRAZIER.getDefaultState());
            set(side * 9, DAIS + 1, to - 5, GateDecor.BRAZIER.getDefaultState());
            set(side * 15, 1, to - 6, GateDecor.BRAZIER.getDefaultState());
        }
        set(0, DAIS + 1, to - SEAT, GateDecor.THRONE.getDefaultState());
        set(0, DAIS + 1, to - SEAT + 1, GateDecor.THRONE_BACK.getDefaultState());
        set(0, DAIS + 3, to - SEAT + 1, GateDecor.THRONE_BACK.getDefaultState());
        for (int x = -9; x <= 9; x++)
            for (int y = 5; y <= 18 - Math.abs(x) / 2; y++) {
                boolean lead = x % 3 == 0 || y % 5 == 4;
                set(x, y, to + 1, lead ? dark : glass);
                set(x, y, to + 2, lead ? dark : lamp);
            }
    }

    private void lobby(int[] room) {
        for (int z = room[0]; z <= room[1]; z++)
            for (int x = -3; x <= 3; x++) set(x, 0, z, Math.abs(x) == 3 ? accent : wall);
        for (int side = -1; side <= 1; side += 2) {
            for (int z = room[0] + 3; z < room[1]; z += 5) set(side * 5, 1, z, GateDecor.BRAZIER.getDefaultState());
            for (int z = room[0] + 2; z < room[1]; z += 3) set(side * (room[2] - 1), 1, z, GateDecor.GRAVE.getDefaultState());
        }
    }

    /** What every fighting room has: a paved way, ribs on the walls and lamps hanging from the vault. */
    private void shell(int[] room) {
        int half = room[2], top = GateRules.CEILING - GateRules.FLOOR;
        for (int z = room[0]; z <= room[1]; z++)
            for (int x = -4; x <= 4; x++) set(x, 0, z, Math.abs(x) == 4 || (z - room[0]) % 8 == 0 ? accent : wall);
        for (int side = -1; side <= 1; side += 2) {
            for (int z = room[0] + 4; z <= room[1] - 3; z += 8)
                for (int y = 1; y < top; y++) set(side * half, y, z, y == 5 || y == 12 ? Blocks.SEA_LANTERN.getDefaultState() : accent);
            for (int z = room[0] + 8; z <= room[1] - 6; z += 12) {
                // A lamp on an iron chain, far over everybody's head.
                for (int y = top - 7; y < top; y++) set(side * 6, y, z, Blocks.IRON_BARS.getDefaultState());
                set(side * 6, top - 8, z, Blocks.GLOWSTONE.getDefaultState());
            }
        }
    }

    private void pillar(int cx, int cz) {
        int top = GateRules.CEILING - GateRules.FLOOR;
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2, corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                if (!corner) {
                    set(cx + x, 1, cz + z, accent);
                    set(cx + x, top - 1, cz + z, accent);
                }
                if (edge) continue;
                for (int y = 1; y < top; y++) set(cx + x, y, cz + z, y == 5 || y == 13 ? Blocks.SEA_LANTERN.getDefaultState() : wall);
            }
    }

    private void hall(int[] room, int number) {
        int half = room[2], from = room[0], to = room[1];
        // Two rows of great columns.
        for (int side = -1; side <= 1; side += 2)
            for (int z = from + 10; z <= to - 8; z += 14) pillar(side * 11, z);
        for (int side = -1; side <= 1; side += 2) {
            // Railings along the way, broken in places.
            for (int z = from + 4; z <= to - 4; z++)
                if ((z - from) % 9 < 5) set(side * 6, 1, z, fence);
            // Braziers where the railings end.
            for (int z = from + 9; z <= to - 4; z += 9) set(side * 6, 1, z, GateDecor.BRAZIER.getDefaultState());
            // A raised gallery along each wall, with steps up and a rail.
            for (int z = from + 2; z <= to - 2; z++) {
                boolean stair = (z - from) % 12 >= 5 && (z - from) % 12 <= 7;
                for (int x = half - 5; x < half; x++) set(side * x, 1, z, wall);
                if (stair) set(side * (half - 6), 1, z, Blocks.STONE_SLAB.getDefaultState());
                else set(side * (half - 5), 2, z, fence);
                if ((z - from) % 6 == 3) set(side * (half - 2), 2, z, (z - from) % 12 == 3 ? GateDecor.OBELISK.getDefaultState()
                        : GateDecor.GRAVE.getDefaultState());
            }
        }
        // Ruined walls to hide behind, staggered from room to room.
        int[][] ruins = {{-16, 13}, {15, 22}, {-14, 31}, {16, 40}};
        for (int[] ruin : ruins) {
            int x = number % 2 == 0 ? -ruin[0] : ruin[0], z = from + ruin[1];
            if (z > to - 4) continue;
            for (int dx = -3; dx <= 3; dx++) {
                int height = Math.abs(dx) == 3 ? 1 : Math.floorMod(dx * 5 + z, 3) == 0 ? 2 : 3;
                for (int y = 1; y <= height; y++) set(x + dx, y, z, y == height && height < 3 ? accent : wall);
            }
            set(x + 2, 1, z + 1, GateDecor.BONES.getDefaultState());
            set(x - 1, 1, z - 2, GateDecor.BONES.getDefaultState());
        }
        scatter(room, 18);
    }

    private void throne(int[] room) {
        int half = room[2], from = room[0], to = room[1];
        int middle = (from + to) / 2;
        // A ring of columns round the field of battle and obelisks inside it.
        for (int side = -1; side <= 1; side += 2) {
            for (int z = from + 9; z <= to - 9; z += 14) pillar(side * (half - 9), z);
            for (int z = from + 7; z <= to - 7; z += 11) set(side * 13, 1, z, GateDecor.OBELISK.getDefaultState());
            for (int z = from + 3; z <= to - 3; z += 6) set(side * (half - 2), 1, z, GateDecor.GRAVE.getDefaultState());
            // Rails shut off the throne, leaving the middle open.
            for (int x = 6; x <= half - 12; x++) set(side * x, 1, to - 12, fence);
            set(side * 5, 1, to - 12, GateDecor.BRAZIER.getDefaultState());
            set(side * 8, 1, to - 2, GateDecor.BRAZIER.getDefaultState());
        }
        // The seal in the floor.
        for (int x = -9; x <= 9; x++)
            for (int z = -9; z <= 9; z++) {
                double far = Math.sqrt(x * x + z * z);
                if (Math.abs(far - 9) < .6 || Math.abs(far - 5) < .5) set(x, 0, middle + z, accent);
                else if ((x == 0 || z == 0 || Math.abs(x) == Math.abs(z)) && far > 5 && far < 9) set(x, 0, middle + z, Blocks.SEA_LANTERN.getDefaultState());
            }
        // The throne against the far wall.
        for (int x = -4; x <= 4; x++) {
            set(x, 1, to, accent);
            for (int y = 2; y <= 9 - Math.abs(x); y++) set(x, y, to, x == 0 && y > 5 ? Blocks.GLOWSTONE.getDefaultState() : wall);
        }
        scatter(room, 14);
    }

    /** Heaps of bones, always in the same places for the same gate. */
    private void scatter(int[] room, int count) {
        java.util.Random random = new java.util.Random(id * 31L + room[0]);
        for (int i = 0; i < count; i++) {
            int x = (7 + random.nextInt(room[2] - 14)) * (random.nextBoolean() ? 1 : -1);
            int z = room[0] + 3 + random.nextInt(room[1] - room[0] - 5);
            if (world.isAirBlock(GateDungeon.at(id, x, GateRules.FLOOR + 1, z))) set(x, 1, z, GateDecor.BONES.getDefaultState());
        }
    }
}
