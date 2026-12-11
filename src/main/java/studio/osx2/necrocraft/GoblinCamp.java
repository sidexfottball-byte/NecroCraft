package studio.osx2.necrocraft;

import java.util.List;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The fortress of the tribe, forty five blocks across: beds of stakes, a sharpened palisade with four gates, watch
 * towers in the corners, the king's great hall with the loot, tents, cages with what has been caught, gallows, dead
 * trees hung with cages and skulls, scarecrows, totems, racks and heaps of bones. All of it can be broken and carried
 * away: plain blocks drop themselves, and every furnishing drops itself as an item.
 */
final class GoblinCamp {
    static final int RADIUS = 22;
    private static final String MARK = "NecroCraftGoblinCamp";

    private GoblinCamp() {}

    /** Their own chests, which their gatherers leave alone. */
    static boolean owns(TileEntity chest) { return chest.getTileData().getBoolean(MARK); }

    static void markOwned(TileEntity chest) { chest.getTileData().setBoolean(MARK, true); }

    /** The height of the ground at a column: below trees, plants and snow. */
    static int floor(World world, int x, int z) {
        BlockPos pos = world.getHeight(new BlockPos(x, 0, z));
        while (pos.getY() > 1) {
            IBlockState state = world.getBlockState(pos.down());
            Material material = state.getMaterial();
            if (material.isLiquid() || material.blocksMovement() && material != Material.WOOD && material != Material.LEAVES) break;
            pos = pos.down();
        }
        return pos.getY();
    }

    /**
     * Where a camp at this column would stand, or null: the ground is levelled and small waters are filled in, so only
     * what is mostly water or steep country is refused. The height is that of the middle one of the points looked at.
     */
    static BlockPos site(World world, int x, int z) {
        int step = RADIUS / 2, water = 0, count = 0;
        int[] heights = new int[25];
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                int y = floor(world, x + dx * step, z + dz * step);
                if (world.getBlockState(new BlockPos(x + dx * step, y - 1, z + dz * step)).getMaterial().isLiquid()) water++;
                heights[count++] = y;
            }
        java.util.Arrays.sort(heights);
        // two stray points either way do not count: a pit or a rock
        if (water > 6 || heights[22] - heights[2] > 10 || heights[12] < 50 || heights[12] > 110) return null;
        return new BlockPos(x, heights[12], z);
    }
    static void build(World world, BlockPos middle, Random random, boolean inhabitants) {
        IBlockState dirt = Blocks.DIRT.getStateFromMeta(BlockDirt.DirtType.COARSE_DIRT.getMetadata());
        for (int x = -RADIUS; x <= RADIUS; x++)
            for (int z = -RADIUS; z <= RADIUS; z++) {
                BlockPos at = middle.add(x, 0, z);
                for (int y = 0; y <= 18; y++) set(world, at.up(y), Blocks.AIR.getDefaultState());
                for (int y = -2; y >= -9 && !world.getBlockState(at.up(y)).getMaterial().blocksMovement(); y--) set(world, at.up(y), Blocks.DIRT.getDefaultState());
                int far = x * x + z * z;
                set(world, at.down(), far < 60 || far < 150 && random.nextInt(3) == 0 ? dirt
                        : random.nextInt(14) == 0 ? dirt : Blocks.GRASS.getDefaultState());
            }
        // the fire
        set(world, middle.down(), Blocks.NETHERRACK.getDefaultState());
        set(world, middle, Blocks.FIRE.getDefaultState());
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            set(world, middle.down().offset(side), Blocks.COBBLESTONE.getDefaultState());
            set(world, middle.offset(side), Blocks.STONE_SLAB.getStateFromMeta(3));
            set(world, middle.offset(side).offset(side.rotateY()).down(), Blocks.MOSSY_COBBLESTONE.getDefaultState());
            set(world, middle.offset(side, 4), log(side.rotateY().getAxis()));
        }
        prop(world, middle, EntityGoblinProp.CAULDRON, 180);
        prop(world, middle.add(-5, 0, 2), EntityGoblinProp.DRUM, 250);
        prop(world, middle.add(5, 0, 2), EntityGoblinProp.DRUM, 110);
        walls(world, middle);
        for (EnumFacing side : EnumFacing.HORIZONTALS) gate(world, middle, side);
        for (int x : new int[]{-16, 16})
            for (int z : new int[]{-16, 16}) tower(world, middle.add(x, 0, z));
        greatHall(world, middle.add(0, 0, 12), random);
        tent(world, middle.add(-14, 0, 2), EnumFacing.EAST, EnumDyeColor.BROWN);
        tent(world, middle.add(-14, 0, 8), EnumFacing.EAST, EnumDyeColor.GREEN);
        tent(world, middle.add(14, 0, 3), EnumFacing.WEST, EnumDyeColor.GREEN);
        tent(world, middle.add(14, 0, 9), EnumFacing.WEST, EnumDyeColor.BROWN);
        cage(world, middle.add(-11, 0, -8), 3);
        cage(world, middle.add(9, 0, -11), 2);
        cage(world, middle.add(13, 0, -5), 2);
        gallows(world, middle.add(-5, 0, -15), EnumFacing.SOUTH);
        gallows(world, middle.add(4, 0, -16), EnumFacing.SOUTH);
        gallows(world, middle.add(-17, 0, -4), EnumFacing.NORTH);
        gallows(world, middle.add(17, 0, 1), EnumFacing.SOUTH);
        deadTree(world, middle.add(-11, 0, 15));
        deadTree(world, middle.add(11, 0, 15));
        deadTree(world, middle.add(-8, 0, -1));
        deadTree(world, middle.add(8, 0, -3));
        for (int[] at : new int[][]{{-4, -17}, {5, -11}, {-17, 10}, {17, -10}})
            prop(world, middle.add(at[0], 0, at[1]), EntityGoblinProp.SCARECROW, Math.abs(at[0]) > Math.abs(at[1]) ? at[0] > 0 ? 270 : 90 : 180);
        for (int[] at : new int[][]{{-6, 5}, {6, 5}, {-4, -9}, {4, -8}})
            prop(world, middle.add(at[0], 0, at[1]), EntityGoblinProp.TOTEM, at[0] > 0 ? 130 : 230);
        for (int[] at : new int[][]{{-3, -6}, {3, -5}, {-13, -14}, {-17, 13}, {12, -15}, {10, 5}, {-11, 4}})
            prop(world, middle.add(at[0], 0, at[1]), EntityGoblinProp.BONES, random.nextInt(360));
        prop(world, middle.add(9, 0, 11), EntityGoblinProp.RACK, 270);
        prop(world, middle.add(16, 0, -11), EntityGoblinProp.RACK, 90);
        prop(world, middle.add(-16, 0, -9), EntityGoblinProp.RACK, 90);
        prop(world, middle.add(-10, 0, 8), EntityGoblinProp.RACK, 90);
        if (inhabitants) {
            captive(world, middle.add(-11, 0, -8), new EntityPolarBear(world), random);
            captive(world, middle.add(9, 0, -11), new EntityZombie(world), random);
            captive(world, middle.add(13, 0, -5), new EntitySpider(world), random);
            people(world, middle, random);
        }
    }

    static IBlockState log(EnumFacing.Axis axis) {
        return Blocks.LOG.getDefaultState().withProperty(BlockLog.LOG_AXIS,
                axis == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : axis == EnumFacing.Axis.Z ? BlockLog.EnumAxis.Z : BlockLog.EnumAxis.Y);
    }

    /** The beds of stakes outside and the palisade behind them, with a gap in the middle of each side. */
    private static void walls(World world, BlockPos middle) {
        for (EnumFacing side : EnumFacing.HORIZONTALS)
            for (int i = -RADIUS; i <= RADIUS; i++) {
                BlockPos outer = middle.offset(side, RADIUS).offset(side.rotateY(), i);
                if (Math.abs(i) > 3) set(world, outer, GoblinDecor.SPIKES.getDefaultState());
                if (Math.abs(i) <= 3 || Math.abs(i) > RADIUS - 2) continue;
                BlockPos wall = middle.offset(side, RADIUS - 2).offset(side.rotateY(), i);
                int tall = 2 + Math.floorMod(wall.getX() * 7 + wall.getZ() * 5, 2);
                for (int y = 0; y < tall; y++) set(world, wall.up(y), log(EnumFacing.Axis.Y));
                set(world, wall.up(tall), GoblinDecor.STAKE.getDefaultState());
            }
    }

    /** Two tall posts and a beam with strings of skulls; skulls on stakes watch the road. */
    private static void gate(World world, BlockPos middle, EnumFacing side) {
        EnumFacing across = side.rotateY();
        BlockPos way = middle.offset(side, RADIUS - 2);
        for (int s : new int[]{-3, 3}) {
            BlockPos post = way.offset(across, s);
            for (int y = 0; y < 6; y++) set(world, post.up(y), log(EnumFacing.Axis.Y));
            set(world, post.up(6), GoblinDecor.STAKE.getDefaultState());
            set(world, post.offset(side.getOpposite()).up(2), Blocks.TORCH.getDefaultState().withProperty(net.minecraft.block.BlockTorch.FACING, side.getOpposite()));
            set(world, middle.offset(side, RADIUS - 1).offset(across, s * 4 / 3), GoblinDecor.PIKE.getDefaultState().withProperty(net.minecraft.block.BlockHorizontal.FACING, side));
        }
        for (int s = -2; s <= 2; s++) set(world, way.offset(across, s).up(5), log(across.getAxis()));
        for (int s : new int[]{-2, 0, 2}) set(world, way.offset(across, s).up(6), GoblinDecor.STAKE.getDefaultState());
        hang(world, way.offset(across, -2).up(5), EntityGoblinProp.SKULLS, side.getHorizontalAngle());
        hang(world, way.offset(across, 2).up(5), EntityGoblinProp.SKULLS, side.getHorizontalAngle());
    }

    /** A platform on four logs with a rail, a ladder up one of them and a roof of hide. */
    static void tower(World world, BlockPos at) {
        IBlockState red = Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, EnumDyeColor.RED);
        IBlockState hide = Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, EnumDyeColor.BROWN);
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2, edge = Math.abs(x) == 2 || Math.abs(z) == 2;
                set(world, at.add(x, 4, z), Blocks.PLANKS.getStateFromMeta(1));
                if (corner) for (int y = 0; y < 8; y++) set(world, at.add(x, y, z), log(EnumFacing.Axis.Y));
                else if (edge) set(world, at.add(x, 5, z), Blocks.OAK_FENCE.getDefaultState());
                set(world, at.add(x, 8, z), edge ? hide : red);
                if (!edge) set(world, at.add(x, 9, z), x == 0 && z == 0 ? red : hide);
            }
        set(world, at.add(0, 10, 0), GoblinDecor.STAKE.getDefaultState());
        // the way up, through a hatch beside one of the legs
        set(world, at.add(-1, 4, -2), Blocks.AIR.getDefaultState());
        set(world, at.add(-1, 5, -2), Blocks.AIR.getDefaultState());
        for (int y = 0; y <= 4; y++) set(world, at.add(-1, y, -2), Blocks.LADDER.getDefaultState().withProperty(net.minecraft.block.BlockLadder.FACING, EnumFacing.EAST));
        set(world, at.add(1, 5, 1), Blocks.TORCH.getDefaultState());
    }

    /** A bare trunk with four arms, cages and strings of skulls swinging from them. */
    static void deadTree(World world, BlockPos at) {
        for (int y = 0; y < 8; y++) set(world, at.up(y), log(EnumFacing.Axis.Y));
        set(world, at.up(8), Blocks.OAK_FENCE.getDefaultState());
        set(world, at.up(9), Blocks.OAK_FENCE.getDefaultState());
        int turn = Math.floorMod(at.getX() + at.getZ(), 4), n = 0;
        for (EnumFacing arm : EnumFacing.HORIZONTALS) {
            int height = 5 + (n + turn) % 3;
            for (int out = 1; out <= 2; out++) set(world, at.offset(arm, out).up(height), log(arm.getAxis()));
            set(world, at.offset(arm, 2).up(height + 1), Blocks.OAK_FENCE.getDefaultState());
            if (n % 2 == 0) hang(world, at.offset(arm, 2).up(height), n == 0 ? EntityGoblinProp.CAGE : EntityGoblinProp.HANGING, arm.getHorizontalAngle() + 90);
            else hang(world, at.offset(arm, 2).up(height), EntityGoblinProp.SKULLS, arm.getHorizontalAngle());
            n++;
        }
        prop(world, at.add(1, 0, 1), EntityGoblinProp.BONES, turn * 90);
    }

    /** Iron bars between log posts, under a plank roof that also keeps the sun off whatever sits inside. */
    static void cage(World world, BlockPos at, int half) {
        IBlockState roof = Blocks.WOODEN_SLAB.getDefaultState();
        for (int x = -half; x <= half; x++)
            for (int z = -half; z <= half; z++) {
                boolean edge = Math.abs(x) == half || Math.abs(z) == half;
                boolean corner = Math.abs(x) == half && Math.abs(z) == half;
                set(world, at.add(x, -1, z), Blocks.COBBLESTONE.getDefaultState());
                if (edge) for (int y = 0; y < 3; y++) set(world, at.add(x, y, z), corner ? Blocks.LOG.getDefaultState() : Blocks.IRON_BARS.getDefaultState());
                set(world, at.add(x, 3, z), edge ? log(Math.abs(z) == half ? EnumFacing.Axis.X : EnumFacing.Axis.Z) : roof);
                if (corner) set(world, at.add(x, 4, z), GoblinDecor.STAKE.getDefaultState());
            }
        set(world, at.add(half - 1, -1, half - 1), Blocks.HAY_BLOCK.getDefaultState());
        set(world, at.add(1 - half, -1, 1 - half), Blocks.BONE_BLOCK.getDefaultState());
    }

    static void gallows(World world, BlockPos at, EnumFacing arm) {
        for (int y = 0; y < 5; y++) set(world, at.up(y), Blocks.LOG.getDefaultState());
        set(world, at.up(4).offset(arm), Blocks.OAK_FENCE.getDefaultState());
        set(world, at.up(4).offset(arm, 2), Blocks.OAK_FENCE.getDefaultState());
        hang(world, at.offset(arm, 2).up(4), EntityGoblinProp.HANGING, arm.getHorizontalAngle() + 90);
    }

    static void hang(World world, BlockPos hold, int kind, float yaw) {
        double y = hold.getY() + (world.getBlockState(hold).isFullBlock() ? 0 : .1);
        world.spawnEntity(new EntityGoblinProp(world, kind, hold.getX() + .5, y, hold.getZ() + .5, yaw));
    }

    static void prop(World world, BlockPos at, int kind, float yaw) {
        world.spawnEntity(new EntityGoblinProp(world, kind, at.getX() + .5, at.getY(), at.getZ() + .5, yaw));
    }

    /** The hall of the king: fifteen wide, log posts, hide walls and a high stepped roof, open to the fire. */
    private static void greatHall(World world, BlockPos at, Random random) {
        IBlockState hide = Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, EnumDyeColor.BROWN);
        IBlockState red = Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, EnumDyeColor.RED);
        for (int x = -7; x <= 7; x++)
            for (int z = -4; z <= 4; z++) {
                set(world, at.add(x, -1, z), Blocks.PLANKS.getStateFromMeta(1));
                boolean side = Math.abs(x) == 7, back = z == 4, post = side && (z == -4 || z == 0 || back);
                if (side || back) for (int y = 0; y < 5; y++) set(world, at.add(x, y, z), post ? Blocks.LOG.getDefaultState() : hide);
            }
        // the roof climbs from both ends to a ridge
        for (int x = -7; x <= 7; x++)
            for (int z = -5; z <= 4; z++) {
                int y = 5 + Math.min(3, (7 - Math.abs(x)) / 2);
                set(world, at.add(x, y, z), z == -5 || x == 0 ? red : hide);
                if (z == 4 || z == -4) for (int fill = 5; fill < y; fill++) set(world, at.add(x, fill, z), z == 4 ? hide : Blocks.OAK_FENCE.getDefaultState());
                if (z == -5 && Math.abs(x) % 2 == 1) set(world, at.add(x, y + 1, z), GoblinDecor.STAKE.getDefaultState());
            }
        for (int x : new int[]{-4, 4}) {
            for (int y = 0; y < 6; y++) set(world, at.add(x, y, -4), Blocks.LOG.getDefaultState());
            set(world, at.add(x, 0, -6), GoblinDecor.PIKE.getDefaultState());
            set(world, at.add(x, 3, -5), Blocks.TORCH.getDefaultState().withProperty(net.minecraft.block.BlockTorch.FACING, EnumFacing.NORTH));
            set(world, at.add(x / 4 * 6, 3, 1), Blocks.TORCH.getDefaultState().withProperty(net.minecraft.block.BlockTorch.FACING, x > 0 ? EnumFacing.WEST : EnumFacing.EAST));
        }
        for (int x = -1; x <= 1; x++)
            for (int z = -7; z <= 0; z++)
                set(world, at.add(x, 0, z), Blocks.CARPET.getDefaultState().withProperty(net.minecraft.block.BlockCarpet.COLOR, EnumDyeColor.RED));
        chest(world, at.add(-5, 0, 3), random);
        chest(world, at.add(5, 0, 3), random);
        chest(world, at.add(-6, 0, 3), random);
        prop(world, at.add(0, 0, 2), EntityGoblinProp.GREAT_THRONE, 180);
        prop(world, at.add(-5, 0, 1), EntityGoblinProp.LOOT, 130);
        prop(world, at.add(5, 0, 1), EntityGoblinProp.LOOT, 230);
        prop(world, at.add(-4, 0, 3), EntityGoblinProp.LOOT, 180);
        hang(world, at.add(-3, 7, -1), EntityGoblinProp.SKULLS, 180);
        hang(world, at.add(3, 7, -1), EntityGoblinProp.SKULLS, 180);
        set(world, at.add(6, 0, 3), Blocks.HAY_BLOCK.getDefaultState());
        set(world, at.add(6, 0, -2), Blocks.CRAFTING_TABLE.getDefaultState());
        set(world, at.add(6, 0, -1), Blocks.CAULDRON.getDefaultState());
    }

    static void captive(World world, BlockPos at, EntityLiving mob, Random random) {
        mob.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, random.nextFloat() * 360, 0);
        mob.enablePersistence();
        world.spawnEntity(mob);
    }
    private static void set(World world, BlockPos pos, IBlockState state) { world.setBlockState(pos, state, 2); }
    /** A ridge tent of hides, three deep, open towards the given side. */
    static void tent(World world, BlockPos at, EnumFacing front, EnumDyeColor hide) {
        EnumFacing across = front.rotateY();
        IBlockState wool = Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, hide);
        for (int deep = -1; deep <= 1; deep++) {
            BlockPos row = at.offset(front, deep);
            for (int y = 0; y < 2; y++) {
                set(world, row.offset(across, 2 - y).up(y), wool);
                set(world, row.offset(across, -2 + y).up(y), wool);
            }
            set(world, row.up(2), deep == 1 ? Blocks.LOG.getDefaultState().withProperty(BlockLog.LOG_AXIS,
                    front.getAxis() == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : BlockLog.EnumAxis.Z) : wool);
        }
        BlockPos back = at.offset(front, -1);
        for (int a = -1; a <= 1; a++) set(world, back.offset(across, a), wool);
        set(world, back.up(), wool);
        set(world, at.offset(across), Blocks.CARPET.getDefaultState().withProperty(net.minecraft.block.BlockCarpet.COLOR, EnumDyeColor.RED));
    }

    static void chest(World world, BlockPos pos, Random random) { chest(world, pos, random, false); }

    /** A chest of the goblins; the hoard of a mine is richer than the purse of a camp. */
    static void chest(World world, BlockPos pos, Random random, boolean mine) {
        world.setBlockState(pos, Blocks.CHEST.getDefaultState(), 2);
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEntityChest)) return;
        tile.getTileData().setBoolean(MARK, true);
        if (mine || pos.getY() < 200) {
            GoblinLoot.fill((TileEntityChest) tile, random, mine);
            return;
        }
        ItemStack[] loot = {new ItemStack(Items.EMERALD, 1 + random.nextInt(4)), new ItemStack(Items.IRON_INGOT, 1 + random.nextInt(4)),
                new ItemStack(Items.GOLD_NUGGET, 3 + random.nextInt(9)), new ItemStack(Items.LEATHER, 2 + random.nextInt(5)),
                new ItemStack(Items.BREAD, 1 + random.nextInt(3)), new ItemStack(Items.STRING, random.nextInt(5))};
        for (ItemStack stack : loot) if (!stack.isEmpty()) ((TileEntityChest) tile).setInventorySlotContents(random.nextInt(27), stack);
    }

    private static void people(World world, BlockPos middle, Random random) {
        EntityGoblinKing king = new EntityGoblinKing(world);
        // A small tribe; every other player who has come to the camp brings two more warriors, up to six.
        List<EntityGoblin> people = new ArrayList<>(Arrays.asList(new EntityGoblinWarrior(world), new EntityGoblinWarrior(world),
                new EntityGoblinGatherer(world), new EntityGoblinGatherer(world), new EntityGoblinTrapper(world), king,
                new EntityGoblinDefender(world), new EntityGoblinShaman(world),
                // on a tower
                new EntityGoblinWarrior(world)));
        // The king is on the throne in the great hall, with a defender by the way to it.
        List<int[]> places = new ArrayList<>(Arrays.asList(new int[]{0, -12}, new int[]{7, 4}, new int[]{-2, 3}, new int[]{3, 4},
                new int[]{-5, -3}, new int[]{0, 14}, new int[]{-3, 9}, new int[]{-6, 8}, new int[]{-16, -16}));
        int near = 0;
        for (net.minecraft.entity.player.EntityPlayer player : world.playerEntities)
            if (!player.isSpectator() && Math.abs(player.posX - middle.getX()) <= GoblinCamps.SIGHT
                    && Math.abs(player.posZ - middle.getZ()) <= GoblinCamps.SIGHT) near++;
        int extra = Math.min(6, 2 * Math.max(0, near - 1));
        int[][] more = {{-7, 3}, {0, 8}, {5, -1}, {3, 9}, {2, -17}, {-3, -12}};
        for (int i = 0; i < extra; i++) {
            people.add(new EntityGoblinWarrior(world));
            places.add(more[i]);
        }
        EntityGoblin[] tribe = people.toArray(new EntityGoblin[0]);
        int[][] spots = places.toArray(new int[0][]);
        for (int i = 0; i < tribe.length; i++) {
            boolean up = Math.abs(spots[i][0]) == 16;
            BlockPos at = middle.add(spots[i][0], up ? 5 : 0, spots[i][1]);
            // the king sits a little forward, clear of the back of the throne
            tribe[i].setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + (tribe[i] == king ? .15 : .5), tribe[i] == king ? 180 : random.nextFloat() * 360, 0);
            tribe[i].enablePersistence();
            tribe[i].settle(middle);
            if (tribe[i] == king) king.enthrone(at, 180);
            world.spawnEntity(tribe[i]);
        }
    }
}

