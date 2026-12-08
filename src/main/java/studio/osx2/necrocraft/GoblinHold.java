package studio.osx2.necrocraft;

import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The gate dungeon of the goblins: their camp under a roof. As in the other gates the middle aisle, the middle of the
 * last room and the place of the way out stay clear.
 */
final class GoblinHold {
    /** How far before the far wall the king's throne stands. */
    static final int SEAT = 5;

    private final World world;
    private final int id;

    private GoblinHold(World world, int id) {
        this.world = world;
        this.id = id;
    }

    static void furnish(World world, int id, int[][] rooms) {
        GoblinHold hold = new GoblinHold(world, id);
        hold.lobby(rooms[0]);
        for (int i = 1; i < rooms.length; i++)
            if (i == rooms.length - 1) hold.court(rooms[i]);
            else hold.yard(rooms[i], i);
    }

    private BlockPos at(int x, int y, int z) { return GateDungeon.at(id, x, GateRules.FLOOR + y, z); }

    private void set(int x, int y, int z, IBlockState state) { world.setBlockState(at(x, y, z), state, 2); }

    private void prop(int x, int z, int kind, float yaw) { GoblinCamp.prop(world, at(x, 1, z), kind, yaw); }

    private void pike(int x, int z, EnumFacing facing) {
        set(x, 1, z, GoblinDecor.PIKE.getDefaultState().withProperty(BlockHorizontal.FACING, facing));
    }

    private void fire(int x, int z) {
        set(x, 0, z, Blocks.NETHERRACK.getDefaultState());
        set(x, 1, z, Blocks.FIRE.getDefaultState());
    }

    /** A trodden way of planks with red cloth down the middle. */
    private void way(int from, int to) {
        IBlockState carpet = Blocks.CARPET.getDefaultState().withProperty(net.minecraft.block.BlockCarpet.COLOR, EnumDyeColor.RED);
        for (int z = from; z <= to; z++)
            for (int x = -3; x <= 3; x++) {
                // lamps let into the sides of the way
                set(x, 0, z, Math.abs(x) == 3 && Math.floorMod(z - from, 5) == 2 ? Blocks.GLOWSTONE.getDefaultState() : Blocks.PLANKS.getStateFromMeta(1));
                if (Math.abs(x) <= 1) set(x, 1, z, carpet);
            }
    }

    /** A post as high as the vault with torches on it, to hold the roof of the cave up. */
    private void post(int x, int z) {
        for (int y = 1; y < GateRules.CEILING - GateRules.FLOOR; y++) set(x, y, z, GoblinCamp.log(EnumFacing.Axis.Y));
        for (EnumFacing side : EnumFacing.HORIZONTALS)
            world.setBlockState(at(x, 4, z).offset(side), Blocks.TORCH.getDefaultState().withProperty(net.minecraft.block.BlockTorch.FACING, side), 2);
    }

    private void lobby(int[] room) {
        way(room[0], room[1]);
        for (int side = -1; side <= 1; side += 2) {
            EnumFacing in = side > 0 ? EnumFacing.WEST : EnumFacing.EAST;
            for (int z = room[0] + 3; z < room[1]; z += 5) pike(side * 5, z, in);
            for (int z = room[0] + 1; z < room[1]; z++) set(side * (room[2]), 1, z, GoblinDecor.SPIKES.getDefaultState());
            prop(side * 8, room[0] + 9, EntityGoblinProp.TOTEM, side > 0 ? 90 : 270);
            fire(side * 8, room[0] + 14);
        }
    }

    private void yard(int[] room, int number) {
        int half = room[2], from = room[0], to = room[1];
        way(from, to);
        for (int side = -1; side <= 1; side += 2) {
            EnumFacing in = side > 0 ? EnumFacing.WEST : EnumFacing.EAST;
            float toward = side > 0 ? 90 : 270;
            // stakes along the walls
            for (int z = from + 1; z < to; z++)
                for (int x = half - 1; x <= half; x++) set(side * x, 1, z, GoblinDecor.SPIKES.getDefaultState());
            for (int z = from + 7; z <= to - 6; z += 14) post(side * 11, z);
            for (int z = from + 4; z <= to - 4; z += 10) pike(side * 5, z, in);
            for (int z = from + 9; z <= to - 6; z += 18) fire(side * 8, z);
            GoblinCamp.deadTree(world, at(side * 17, 1, from + (number % 2 == 0 ? 36 : 12)));
            GoblinCamp.tent(world, at(side * 17, 1, from + (number % 2 == 0 ? 12 : 36)), in, side > 0 ? EnumDyeColor.GREEN : EnumDyeColor.BROWN);
            GoblinCamp.cage(world, at(side * 17, 1, from + 24), 3);
            GoblinCamp.hang(world, at(side * 17, 4, from + 24), EntityGoblinProp.HANGING, toward);
            GoblinCamp.gallows(world, at(side * 13, 1, to - 5), EnumFacing.NORTH);
            prop(side * 7, from + 17, EntityGoblinProp.SCARECROW, toward);
            prop(side * 9, from + 30, EntityGoblinProp.RACK, toward);
            prop(side * 13, from + 6, EntityGoblinProp.BONES, from % 360);
            prop(side * 6, from + 41, EntityGoblinProp.BONES, to % 360);
            prop(side * 13, from + 31, EntityGoblinProp.LOOT, toward);
        }
        prop(number % 2 == 0 ? 8 : -8, from + 23, EntityGoblinProp.CAULDRON, 180);
        prop(number % 2 == 0 ? -8 : 8, from + 23, EntityGoblinProp.DRUM, 180);
    }

    /** The court of the king: the great throne at the far end before a wall of stakes, gold and fire around. */
    private void court(int[] room) {
        int half = room[2], from = room[0], to = room[1], seat = to - SEAT;
        way(from, seat - 2);
        IBlockState red = Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, EnumDyeColor.RED);
        for (int x = -10; x <= 10; x++) {
            int tall = 3 + Math.floorMod(x * 7, 3);
            for (int y = 1; y <= tall; y++) set(x, y, to - 1, GoblinCamp.log(EnumFacing.Axis.Y));
            set(x, tall + 1, to - 1, GoblinDecor.STAKE.getDefaultState());
        }
        // two long banners on the far wall
        for (int x : new int[]{-8, -7, 7, 8})
            for (int y = Math.abs(x) == 7 ? 6 : 7; y <= 15; y++) set(x, y, to + 1, y == 15 ? GoblinCamp.log(EnumFacing.Axis.X) : red);
        prop(0, seat, EntityGoblinProp.GREAT_THRONE, 180);
        for (int side = -1; side <= 1; side += 2) {
            EnumFacing in = side > 0 ? EnumFacing.WEST : EnumFacing.EAST;
            float toward = side > 0 ? 90 : 270;
            for (int z = from + 1; z < to - 1; z++) set(side * half, 1, z, GoblinDecor.SPIKES.getDefaultState());
            for (int z = from + 6; z <= to - 12; z += 8) pike(side * 5, z, in);
            for (int z = from + 10; z <= to - 14; z += 16) post(side * 14, z);
            prop(side * 6, seat, EntityGoblinProp.LOOT, toward);
            prop(side * 8, seat - 2, EntityGoblinProp.LOOT, 180);
            prop(side * 10, to - 3, EntityGoblinProp.TOTEM, 180);
            prop(side * 9, seat - 6, EntityGoblinProp.DRUM, toward);
            fire(side * 6, seat - 4);
            fire(side * 14, to - 4);
            GoblinCamp.cage(world, at(side * 21, 1, to - 20), 3);
            GoblinCamp.hang(world, at(side * 21, 4, to - 20), EntityGoblinProp.HANGING, toward);
            GoblinCamp.deadTree(world, at(side * 21, 1, from + 15));
            GoblinCamp.gallows(world, at(side * 18, 1, to - 6), EnumFacing.NORTH);
            prop(side * 10, from + 14, EntityGoblinProp.SCARECROW, toward);
            prop(side * 12, to - 22, EntityGoblinProp.BONES, to % 360);
        }
    }
}
