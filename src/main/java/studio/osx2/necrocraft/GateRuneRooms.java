package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

/** Public-gate annexes. The east entrance is in the lobby, clear of the main grille and boss arena. */
final class GateRuneRooms {
    private static final int[] META = {-1, 4, 8, 15, 12, 13};
    private static final int HALF = 6, PASSAGE = 5;

    private GateRuneRooms() {}

    static void reveal(WorldServer world, GateData data, GateData.Gate gate, int[] lobby) {
        if (gate.private_() || gate.runeWing || META[gate.rank] < 0 || RuneItem.decommissioned(META[gate.rank])
                || gate.rank != GateRules.COUNT - 1 && gate.stage < 2 && !gate.cleared) return;
        int z = (lobby[0] + lobby[1]) / 2;
        int wall = lobby[2] + 1;
        BlockPos center = GateDungeon.at(gate.id, wall + PASSAGE + HALF + 1, GateRules.FLOOR, z);
        IBlockState masonry = GateDungeon.wall(gate.rank);
        for (int dx = -HALF; dx <= HALF; dx++)
            for (int dz = -HALF; dz <= HALF; dz++) {
                world.setBlockState(center.add(dx, 0, dz), masonry, 2);
                world.setBlockState(center.add(dx, 5, dz), masonry, 2);
                if (Math.abs(dx) == HALF || Math.abs(dz) == HALF)
                    for (int dy = 1; dy <= 4; dy++)
                        world.setBlockState(center.add(dx, dy, dz), masonry, 2);
            }
        int end = wall + PASSAGE + 1; // West wall of the annex.
        for (int x = wall; x <= end; x++)
            for (int dz = -2; dz <= 2; dz++) {
                world.setBlockState(GateDungeon.at(gate.id, x, GateRules.FLOOR, z + dz), masonry, 2);
                world.setBlockState(GateDungeon.at(gate.id, x, GateRules.FLOOR + 4, z + dz), masonry, 2);
                for (int dy = 1; dy <= 3; dy++)
                    world.setBlockState(GateDungeon.at(gate.id, x, GateRules.FLOOR + dy, z + dz),
                            Math.abs(dz) == 2 ? masonry : Blocks.AIR.getDefaultState(), 2);
            }
        // The goblin lobby has a continuous row of spikes. The normal lobby has graves here.
        // Clear only the approach to the new opening, leaving all other decoration untouched.
        for (int x = wall - 2; x < wall; x++)
            for (int dz = -1; dz <= 1; dz++)
                for (int dy = 1; dy <= 3; dy++)
                    world.setBlockState(GateDungeon.at(gate.id, x, GateRules.FLOOR + dy, z + dz),
                            Blocks.AIR.getDefaultState(), 2);
        RuneSites.build(world, center, META[gate.rank]);
        gate.runeWing = true;
        data.markDirty();
    }
}
