package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The small works of the tribe in its jungle, each fifteen blocks across so that it fits in the ground that is ready
 * while a chunk is decorated: a camp round a fire, a pit with stakes at the bottom and a rope bridge over it, a mine
 * with a timbered way down to a chamber of ore, and a watch post with a tower. The king's fortress is {@link GoblinCamp}.
 */
final class GoblinSites {
    static final int HALF = 7;

    private GoblinSites() {}

    private static void set(World world, BlockPos pos, IBlockState state) { world.setBlockState(pos, state, 2); }

    /** Called for every chunk of the goblin jungle; {@code chunk} is its corner, and the site stands in the ground ready beyond it. */
    static void maybe(World world, Random random, BlockPos chunk) {
        // At most one work per five-chunk square. Leave some squares empty.
        if (Math.floorMod(chunk.getX() >> 4, 5) != 0 || Math.floorMod(chunk.getZ() >> 4, 5) != 0) return;
        int cx = chunk.getX() + 16, cz = chunk.getZ() + 16;
        // the slate slopes are steep: the flattest dry spot near the middle is taken, a ledge, the floor of the ravine or a ridge
        BlockPos spot = null;
        int spread = 19; // reject sheer slopes
        for (int ox = -8; ox <= 8; ox += 4)
            for (int oz = -8; oz <= 8; oz += 4) {
                int x = cx + ox, z = cz + oz;
                if (GoblinCliffHamlet.reserved(world, x, z)) continue;
                int y = GoblinCamp.floor(world, x, z);
                if (y < 40 || y > 140 || world.getBiome(new BlockPos(x, y, z)) != GoblinWilds.biome()) continue;
                int low = y, high = y;
                boolean unsuitable = false;
                // Corner samples miss narrow channels and drop-offs inside the 15x15 pad.
                for (int dx = -HALF; dx <= HALF && !unsuitable; dx++)
                    for (int dz = -HALF; dz <= HALF; dz++) {
                        int h = GoblinCamp.floor(world, x + dx, z + dz);
                        low = Math.min(low, h);
                        high = Math.max(high, h);
                        if (high - low >= spread
                                || world.getBlockState(new BlockPos(x + dx, h - 1, z + dz)).getMaterial().isLiquid()) {
                            unsuitable = true;
                            break;
                        }
                    }
                if (unsuitable) continue;
                spread = high - low;
                spot = new BlockPos(x, spread > 3 ? (low + high + 1) / 2 : y, z);
            }
        if (spot == null) return;
        int x = spot.getX(), y = spot.getY(), z = spot.getZ();
        int pick = random.nextInt(10);
        // Leave the former tent-camp rolls empty instead of changing the mix of the other works.
        // Tent camps are still available through the explicit /necro_goblins small command.
        if (pick < 3) return;
        String kind = pick < 5 ? "pit" : pick < 7 ? "mine" : pick < 9 ? "outpost" : "market";
        if (spread > 3 && !kind.equals("mine")) return;
        // a great mine reaches beyond the ground that is ready: it is noted, and built when somebody comes near
        if (kind.equals("mine")) GoblinDeep.propose(world, new BlockPos(x, y, z));
        else build(world, new BlockPos(x, y, z), kind, random);
    }

    /** Builds one work of the tribe with its middle at {@code middle}: small, pit, mine or outpost. */
    static void build(World world, BlockPos middle, String kind, Random random) {
        if (kind.equals("small")) camp(world, middle, random);
        else if (kind.equals("pit")) pit(world, middle, random);
        else if (kind.equals("mine")) mine(world, middle, random);
        else if (kind.equals("market")) market(world, middle, random);
        else outpost(world, middle, random);
    }

    /** Levels the square: grass on top, dirt below down to the rock, and nothing, trees included, above. */
    private static void level(World world, BlockPos middle, int half, int up) {
        IBlockState coarse = Blocks.DIRT.getStateFromMeta(BlockDirt.DirtType.COARSE_DIRT.getMetadata());
        for (int x = -half; x <= half; x++)
            for (int z = -half; z <= half; z++) {
                BlockPos at = middle.add(x, 0, z);
                for (int y = 0; y <= up; y++) set(world, at.up(y), Blocks.AIR.getDefaultState());
                for (int y = -2; y >= -9 && !world.getBlockState(at.up(y)).getMaterial().blocksMovement(); y--) set(world, at.up(y), Blocks.DIRT.getDefaultState());
                set(world, at.down(), x * x + z * z < 12 ? coarse : Blocks.GRASS.getDefaultState());
            }
    }

    private static void settle(World world, net.minecraft.entity.EntityLiving goblin, BlockPos at, BlockPos home, Random random) {
        goblin.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, random.nextFloat() * 360, 0);
        goblin.enablePersistence();
        if (goblin instanceof EntityGoblin) ((EntityGoblin) goblin).settle(home, 9);
        world.spawnEntity(goblin);
    }

    /** A torch on a wall: it stands against the block on the opposite side of {@code facing}. */
    private static IBlockState torch(EnumFacing facing) {
        return Blocks.TORCH.getDefaultState().withProperty(net.minecraft.block.BlockTorch.FACING, facing);
    }

    private static void fire(World world, BlockPos at) {
        set(world, at.down(), Blocks.NETHERRACK.getDefaultState());
        set(world, at, Blocks.FIRE.getDefaultState());
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            set(world, at.down().offset(side), Blocks.COBBLESTONE.getDefaultState());
            set(world, at.offset(side), Blocks.STONE_SLAB.getStateFromMeta(3));
        }
    }

    private static void furnish(World world, BlockPos middle, int dx, int dz, int kind, float yaw) {
        GoblinCamp.prop(world, middle.add(dx, 0, dz), kind, yaw);
    }

    /** A wild trap on the ground at this column, if there is open ground there. */
    private static void trap(World world, int x, int z, int kind) {
        int y = GoblinCamp.floor(world, x, z);
        BlockPos at = new BlockPos(x, y, z);
        if (!world.isAirBlock(at) || !world.getBlockState(at.down()).getMaterial().blocksMovement()) return;
        EntityGoblinTrap trap = new EntityGoblinTrap(world);
        trap.setLocationAndAngles(x + .5, y, z + .5, 0, 0);
        trap.lay(kind);
        world.spawnEntity(trap);
    }

    /** A ring of traps round a site, out where the visitor walks in: jaws, stakes, nets, fire and darts. */
    private static void traps(World world, BlockPos middle, Random random, int count, int inner, int outer) {
        int[] kinds = {EntityGoblinTrap.JAW, EntityGoblinTrap.SPIKES, EntityGoblinTrap.NET, EntityGoblinTrap.FIRE, EntityGoblinTrap.DARTS, EntityGoblinTrap.SPRING};
        for (int i = 0; i < count; i++) {
            double angle = (i + random.nextDouble() * .8) / count * Math.PI * 2, reach = inner + random.nextInt(outer - inner + 1);
            int x = middle.getX() + (int) Math.round(Math.cos(angle) * reach), z = middle.getZ() + (int) Math.round(Math.sin(angle) * reach);
            trap(world, Math.max(middle.getX() - HALF, Math.min(middle.getX() + HALF, x)), Math.max(middle.getZ() - HALF, Math.min(middle.getZ() + HALF, z)), kinds[random.nextInt(kinds.length)]);
        }
    }

    // ------------------------------------------------------------------------------------------------ the camp

    private static void camp(World world, BlockPos middle, Random random) {
        level(world, middle, HALF, 14);
        fire(world, middle);
        GoblinCamp.prop(world, middle, EntityGoblinProp.CAULDRON, 0);
        GoblinCamp.tent(world, middle.add(-5, 0, 0), EnumFacing.EAST, EnumDyeColor.GREEN);
        GoblinCamp.tent(world, middle.add(4, 0, -4), EnumFacing.WEST, EnumDyeColor.BROWN);
        GoblinCamp.tent(world, middle.add(3, 0, 5), EnumFacing.NORTH, EnumDyeColor.GREEN);
        GoblinCamp.cage(world, middle.add(-4, 0, -5), 2);
        GoblinCamp.prop(world, middle.add(-3, 0, 4), EntityGoblinProp.RACK, 90);
        GoblinCamp.prop(world, middle.add(2, 0, -1), EntityGoblinProp.DRUM, 200);
        GoblinCamp.prop(world, middle.add(-2, 0, -2), EntityGoblinProp.BONES, random.nextInt(360));
        GoblinCamp.prop(world, middle.add(6, 0, 1), EntityGoblinProp.TOTEM, 270);
        GoblinCamp.prop(world, middle.add(0, 0, 6), EntityGoblinProp.SCARECROW, 180);
        GoblinCamp.chest(world, middle.add(5, 0, 3), random);
        furnish(world, middle, 4, 0, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, -6, 3, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, 5, -1, EntityGoblinProp.BRAZIER, 0);
        furnish(world, middle, 6, -6, EntityGoblinProp.BANNER_POLE, 180);
        furnish(world, middle, 6, 5, EntityGoblinProp.GOLD_PILE, 30);
        furnish(world, middle, -6, 5, EntityGoblinProp.STASH, 45);
        furnish(world, middle, -5, 0, EntityGoblinProp.BEDROLL, 90);
        furnish(world, middle, 3, 5, EntityGoblinProp.BEDROLL, 0);
        if (random.nextInt(3) == 0) furnish(world, middle, -1, 5, EntityGoblinProp.RUNE_STONE, 0);
        traps(world, middle, random, 7, 5, 7);
        GoblinCamp.captive(world, middle.add(-4, 0, -5), random.nextBoolean() ? new EntityZombie(world) : new EntitySpider(world), random);
        settle(world, new EntityGoblinWarrior(world), middle.add(1, 0, 2), middle, random);
        settle(world, new EntityGoblinWarrior(world), middle.add(-2, 0, 1), middle, random);
        settle(world, new EntityGoblinGatherer(world), middle.add(2, 0, -3), middle, random);
        if (random.nextBoolean()) settle(world, new EntityGoblinTrapper(world), middle.add(0, 0, -5), middle, random);
    }

    // ------------------------------------------------------------------------------------------------ the pit

    /** A bowl five deep, stakes in the bottom, a caged captive and a chest, vines on the walls, a rope bridge across. */
    private static void pit(World world, BlockPos middle, Random random) {
        int r = 6, y0 = middle.getY();
        int[][] depth = new int[2 * r + 1][2 * r + 1];
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                double d = Math.sqrt(x * x + z * z);
                int deep = d > r ? 0 : (int) Math.round(5 * (1 - (d / r) * (d / r)));
                depth[x + r][z + r] = deep;
                BlockPos top = middle.add(x, -1, z);
                for (int y = 1; y <= 12; y++) set(world, top.up(y), Blocks.AIR.getDefaultState());
                if (d > r + 1.5) continue;
                if (deep == 0) {
                    set(world, top, Blocks.GRASS.getDefaultState());
                    continue;
                }
                for (int y = 0; y < deep; y++) set(world, top.down(y), Blocks.AIR.getDefaultState());
                set(world, top.down(deep), Blocks.DIRT.getStateFromMeta(BlockDirt.DirtType.COARSE_DIRT.getMetadata()));
            }
        // the bridge: planks over the middle with a fence on both sides
        for (int x = -r; x <= r; x++) {
            set(world, middle.add(x, -1, 0), Blocks.PLANKS.getStateFromMeta(1));
            if (Math.abs(x) < r) {
                set(world, middle.add(x, 0, 1), Blocks.OAK_FENCE.getDefaultState());
                set(world, middle.add(x, 0, -1), Blocks.OAK_FENCE.getDefaultState());
            }
            if (Math.abs(x) == r) for (int z = -1; z <= 1; z++) set(world, middle.add(x, 0, z), z == 0 ? Blocks.AIR.getDefaultState() : Blocks.LOG.getDefaultState());
        }
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                int deep = depth[x + r][z + r];
                if (deep == 0 || z == 0) continue;
                BlockPos floor = middle.add(x, -1 - deep, z);
                double d = Math.sqrt(x * x + z * z);
                if (d < 4.2 && Math.abs(x) + Math.abs(z) > 3 && random.nextInt(100) < 55) set(world, floor.up(), GoblinDecor.SPIKES.getDefaultState());
                // vines hang from the wall into the pit
                for (EnumFacing side : EnumFacing.HORIZONTALS) {
                    if (random.nextInt(3) != 0) continue;
                    for (int y = floor.getY() + 1; y <= y0 - 2; y++) {
                        BlockPos here = new BlockPos(floor.getX(), y, floor.getZ());
                        if (!world.isAirBlock(here) || !world.getBlockState(here.offset(side)).isFullBlock()) continue;
                        IBlockState vine = Blocks.VINE.getDefaultState().withProperty(BlockVine.getPropertyFor(side), true);
                        set(world, here, vine);
                    }
                }
            }
        int bottom = y0 - 1 - 5;
        BlockPos base = new BlockPos(middle.getX() - 1, bottom + 1, middle.getZ() + 3);
        for (int x = -2; x <= 0; x++) for (int z = -2; z <= 0; z++) set(world, base.add(x, 0, z), Blocks.AIR.getDefaultState());
        GoblinCamp.cage(world, new BlockPos(middle.getX() + 1, bottom + 1, middle.getZ() - 3), 2);
        GoblinCamp.captive(world, new BlockPos(middle.getX() + 1, bottom + 1, middle.getZ() - 3), random.nextBoolean() ? new EntityPolarBear(world) : new EntityZombie(world), random);
        GoblinCamp.chest(world, new BlockPos(middle.getX() - 3, bottom + 1, middle.getZ() + 3), random);
        GoblinCamp.prop(world, new BlockPos(middle.getX() - 2, bottom + 1, middle.getZ() + 1), EntityGoblinProp.BONES, random.nextInt(360));
        for (int[] at : new int[][]{{-6, -5}, {6, -5}, {-6, 5}, {6, 5}}) {
            BlockPos post = middle.add(at[0], 0, at[1]);
            set(world, post, GoblinDecor.STAKE.getDefaultState());
        }
        GoblinCamp.prop(world, new BlockPos(middle.getX() - 3, bottom + 1, middle.getZ() + 1), EntityGoblinProp.STASH, 20);
        GoblinCamp.prop(world, new BlockPos(middle.getX() + 3, bottom + 1, middle.getZ() + 4), EntityGoblinProp.GOLD_PILE, 70);
        for (int[] at : new int[][]{{6, 2}, {-6, -2}, {6, -2}, {-6, 2}}) furnish(world, middle, at[0], at[1], EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, 0, 7, EntityGoblinProp.BANNER_POLE, 0);
        furnish(world, middle, 0, -7, EntityGoblinProp.BANNER_POLE, 180);
        for (int x : new int[]{-7, 7}) for (int z : new int[]{-6, 0, 6}) trap(world, middle.getX() + x, middle.getZ() + z, z == 0 ? EntityGoblinTrap.NET : EntityGoblinTrap.JAW);
        settle(world, new EntityGoblinWarrior(world), middle.add(-6, 0, 3), middle, random);
        settle(world, new EntityGoblinTrapper(world), middle.add(6, 0, -3), middle, random);
    }

    // ------------------------------------------------------------------------------------------------ the mine

    private static final IBlockState EAST_WEST_RAIL = Blocks.RAIL.getDefaultState().withProperty(net.minecraft.block.BlockRail.SHAPE,
            net.minecraft.block.BlockRailBase.EnumRailDirection.EAST_WEST);

    private static IBlockState wall(Random random) {
        int roll = random.nextInt(6);
        return roll == 0 ? Blocks.MOSSY_COBBLESTONE.getDefaultState() : roll == 1 ? Blocks.STONEBRICK.getDefaultState() : Blocks.COBBLESTONE.getDefaultState();
    }

    /**
     * The great mine: a timber frame in the jungle floor, a long way down in steps, and a hall twenty-five blocks square with
     * the barracks, the mining face, the armoury, the command post and, behind bars, the hoard of the tribe.
     */
    private static void mine(World world, BlockPos middle, Random random) {
        level(world, middle, HALF, 12);
        int y0 = middle.getY(), mx = middle.getX(), mz = middle.getZ();
        IBlockState plank = Blocks.PLANKS.getStateFromMeta(1), air = Blocks.AIR.getDefaultState();
        for (int z : new int[]{-2, 2}) for (int y = 0; y < 4; y++) set(world, middle.add(-6, y, z), GoblinCamp.log(EnumFacing.Axis.Y));
        for (int z = -2; z <= 2; z++) set(world, middle.add(-6, 4, z), GoblinCamp.log(EnumFacing.Axis.Z));
        set(world, middle.add(-6, 5, -2), GoblinDecor.STAKE.getDefaultState());
        set(world, middle.add(-6, 5, 2), GoblinDecor.STAKE.getDefaultState());
        // the way down: twelve steps, five wide, timbered
        for (int i = 0; i < 12; i++) {
            int x = -5 + i, floorY = y0 - 1 - i;
            for (int z = -2; z <= 2; z++) {
                boolean side = Math.abs(z) == 2;
                for (int y = 1; y <= 4; y++) set(world, new BlockPos(mx + x, floorY + y, mz + z), side ? plank : air);
                set(world, new BlockPos(mx + x, floorY, mz + z), side ? plank : Blocks.COBBLESTONE.getDefaultState());
                set(world, new BlockPos(mx + x, floorY + 4, mz + z), plank);
            }
            if (i % 3 == 1) set(world, new BlockPos(mx + x, floorY + 3, mz + 1), torch(EnumFacing.NORTH));
            if (i % 4 == 2) for (int z : new int[]{-1, 1}) set(world, new BlockPos(mx + x, floorY + 3, mz + z * 2), Blocks.LOG.getDefaultState());
        }
        // the hall
        int floorY = y0 - 13, x0 = mx + 7, x1 = mx + 31, z0 = mz - 12, z1 = mz + 12;
        for (int x = x0 - 1; x <= x1 + 1; x++)
            for (int z = z0 - 1; z <= z1 + 1; z++)
                for (int y = 0; y <= 7; y++) {
                    BlockPos at = new BlockPos(x, floorY + y, z);
                    boolean inside = x >= x0 && x <= x1 && z >= z0 && z <= z1;
                    if (x == x0 - 1 && Math.abs(z - mz) <= 2 && y >= 1 && y <= 4) { set(world, at, air); continue; }
                    if (x == x0 - 1 && Math.abs(z - mz) <= 2) continue;
                    if (inside && y >= 1 && y <= 6) set(world, at, air);
                    else if (inside && y == 0) set(world, at, Math.abs(z - mz) <= 1 ? Blocks.STONEBRICK.getDefaultState() : random.nextInt(5) == 0 ? Blocks.GRAVEL.getDefaultState() : random.nextInt(6) == 0 ? Blocks.MOSSY_COBBLESTONE.getDefaultState() : Blocks.COBBLESTONE.getDefaultState());
                    else set(world, at, wall(random));
                }
        // pillars with capitals and a beam along the roof
        for (int x : new int[]{mx + 14, mx + 20, mx + 26}) {
            for (int z : new int[]{mz - 8, mz - 4, mz + 4, mz + 8}) {
                for (int y = 1; y <= 5; y++) set(world, new BlockPos(x, floorY + y, z), GoblinCamp.log(EnumFacing.Axis.Y));
                set(world, new BlockPos(x, floorY + 6, z), Blocks.STONEBRICK.getStateFromMeta(3));
            }
            for (int z = z0; z <= z1; z++) if (z != mz) set(world, new BlockPos(x, floorY + 6, z), GoblinCamp.log(EnumFacing.Axis.Z));
        }
        // ore in the walls, thickest where the miners work
        IBlockState[] ores = {Blocks.IRON_ORE.getDefaultState(), Blocks.COAL_ORE.getDefaultState(), Blocks.GOLD_ORE.getDefaultState(),
                Blocks.EMERALD_ORE.getDefaultState(), Blocks.IRON_ORE.getDefaultState(), Blocks.COAL_ORE.getDefaultState()};
        for (int x = x0; x <= x1; x++)
            for (int y = 1; y <= 5; y++) {
                if (random.nextInt(100) < 45) set(world, new BlockPos(x, floorY + y, z1 + 1), ores[random.nextInt(ores.length)]);
                if (random.nextInt(100) < 18) set(world, new BlockPos(x, floorY + y, z0 - 1), ores[random.nextInt(ores.length)]);
            }
        for (int z = z0; z <= z1; z++)
            for (int y = 1; y <= 5; y++) if (random.nextInt(100) < 22) set(world, new BlockPos(x1 + 1, floorY + y, z), ores[random.nextInt(ores.length)]);
        for (int i = 0; i < 5; i++) set(world, new BlockPos(x0 + 2 + random.nextInt(20), floorY + 1 + random.nextInt(4), z1 + 1), Blocks.DIAMOND_ORE.getDefaultState());
        // the rails run the length of the hall, eastward; the hoard is shut off by bars with a gate in the middle
        for (int x = x0; x <= x1 - 8; x++) set(world, new BlockPos(x, floorY + 1, mz), EAST_WEST_RAIL);
        for (int z = z0; z <= z1; z++)
            for (int y = 1; y <= 5; y++) set(world, new BlockPos(mx + 25, floorY + y, z), Math.abs(z - mz) <= 1 ? air : Blocks.IRON_BARS.getDefaultState());
        BlockPos hall = new BlockPos(mx, floorY + 1, mz);
        // light: a torch to every six blocks on the long walls
        for (int x = x0 + 1; x <= x1 - 1; x += 3) {
            set(world, new BlockPos(x, floorY + 3, z0), torch(EnumFacing.SOUTH));
            set(world, new BlockPos(x, floorY + 3, z1), torch(EnumFacing.NORTH));
        }
        for (int z = z0 + 2; z <= z1 - 2; z += 4) set(world, new BlockPos(x1, floorY + 3, z), torch(EnumFacing.WEST));
        for (int x : new int[]{mx + 14, mx + 20, mx + 26})
            for (int z : new int[]{mz - 8, mz - 4, mz + 4, mz + 8}) {
                set(world, new BlockPos(x - 1, floorY + 3, z), torch(EnumFacing.WEST));
                set(world, new BlockPos(x + 1, floorY + 3, z), torch(EnumFacing.EAST));
            }
        // the barracks: bedrolls in a row, a drum, bones, a rack
        for (int i = 0; i < 4; i++) furnish(world, hall, 9 + i * 2, -10, EntityGoblinProp.BEDROLL, 0);
        furnish(world, hall, 17, -9, EntityGoblinProp.DRUM, 30);
        furnish(world, hall, 8, -6, EntityGoblinProp.RACK, 90);
        furnish(world, hall, 12, -6, EntityGoblinProp.BONES, random.nextInt(360));
        furnish(world, hall, 16, -11, EntityGoblinProp.STASH, 0);
        furnish(world, hall, 8, -11, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, hall, 17, -6, EntityGoblinProp.BRAZIER, 0);
        GoblinCamp.chest(world, hall.add(19, 0, -11), random, true);
        // the mining face: carts, heaps of loose ore, a stash of tools
        furnish(world, hall, 10, 9, EntityGoblinProp.ORE_CART, 0);
        furnish(world, hall, 16, 10, EntityGoblinProp.ORE_CART, 20);
        furnish(world, hall, 8, 11, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, hall, 13, 6, EntityGoblinProp.STASH, 180);
        furnish(world, hall, 18, 6, EntityGoblinProp.BRAZIER, 0);
        for (int x = 10; x <= 15; x++)
            for (int z = 11; z <= 12; z++) {
                int h = x == 12 || x == 13 ? 2 : 1;
                for (int y = 0; y < h; y++) set(world, hall.add(x, y, z), y == 0 ? Blocks.GRAVEL.getDefaultState() : Blocks.COBBLESTONE.getDefaultState());
            }
        GoblinCamp.chest(world, hall.add(19, 0, 11), random, true);
        // the crossing: a cart on the rails, banners, the rune stones
        furnish(world, hall, 21, 0, EntityGoblinProp.ORE_CART, 0);
        furnish(world, hall, 20, -2, EntityGoblinProp.BANNER_POLE, 180);
        furnish(world, hall, 20, 2, EntityGoblinProp.BANNER_POLE, 0);
        furnish(world, hall, 22, -7, EntityGoblinProp.RUNE_STONE, 0);
        furnish(world, hall, 22, 7, EntityGoblinProp.RUNE_STONE, 180);
        // the command post
        furnish(world, hall, 21, 10, EntityGoblinProp.MAP_TABLE, 0);
        furnish(world, hall, 23, 8, EntityGoblinProp.BEDROLL, 90);
        furnish(world, hall, 19, 9, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, hall, 23, 11, EntityGoblinProp.STASH, 200);
        // the hoard behind the bars
        for (int[] at : new int[][]{{27, -8}, {29, -5}, {30, 5}, {27, 8}, {30, -9}})
            furnish(world, hall, at[0], at[1], EntityGoblinProp.GOLD_PILE, random.nextInt(360));
        for (int[] at : new int[][]{{28, -3}, {28, 3}, {26, -10}, {26, 10}}) furnish(world, hall, at[0], at[1], EntityGoblinProp.STASH, 90 + random.nextInt(40));
        for (int[] at : new int[][]{{26, -6}, {26, 6}}) furnish(world, hall, at[0], at[1], EntityGoblinProp.LAMP_POST, 0);
        furnish(world, hall, 30, -2, EntityGoblinProp.BRAZIER, 0);
        furnish(world, hall, 30, 2, EntityGoblinProp.BRAZIER, 0);
        furnish(world, hall, 31, 0, EntityGoblinProp.THRONE, 90);
        furnish(world, hall, 27, -1, EntityGoblinProp.BANNER_POLE, 90);
        furnish(world, hall, 27, 1, EntityGoblinProp.BANNER_POLE, 90);
        for (int[] at : new int[][]{{29, -10}, {29, 10}, {31, -6}, {31, 6}}) GoblinCamp.chest(world, hall.add(at[0], 0, at[1]), random, true);
        // traps: on the steps, in the aisle of the hall and before the gate of the hoard
        int[] steps = {EntityGoblinTrap.SPIKES, EntityGoblinTrap.JAW, EntityGoblinTrap.DARTS, EntityGoblinTrap.NET};
        for (int i = 0; i < 4; i++) {
            EntityGoblinTrap trap = new EntityGoblinTrap(world);
            int step = 2 + i * 3;
            trap.setLocationAndAngles(mx - 5 + step + .5, y0 - step, mz + (i % 2 == 0 ? -1 : 1) + .5, 0, 0);
            trap.lay(steps[i]);
            world.spawnEntity(trap);
        }
        int[] kinds = {EntityGoblinTrap.JAW, EntityGoblinTrap.SPIKES, EntityGoblinTrap.NET, EntityGoblinTrap.FIRE, EntityGoblinTrap.DARTS, EntityGoblinTrap.SPRING};
        for (int[] at : new int[][]{{9, -2}, {11, 2}, {14, -3}, {15, 3}, {18, -2}, {18, 3}, {23, -1}, {23, 2}, {24, 0}, {24, -3}}) {
            EntityGoblinTrap trap = new EntityGoblinTrap(world);
            trap.setLocationAndAngles(hall.getX() + at[0] + .5, hall.getY(), hall.getZ() + at[1] + .5, 0, 0);
            trap.lay(kinds[random.nextInt(kinds.length)]);
            world.spawnEntity(trap);
        }
        // the mouth: spoil heap, cart, lamps, banner, rack
        for (int x = -3; x <= 1; x++)
            for (int z = 3; z <= 6; z++) {
                int h = Math.max(0, 3 - Math.abs(x + 1) - Math.abs(z - 4) / 2);
                for (int y = 0; y < h; y++) set(world, middle.add(x, y, z), y == 0 ? Blocks.GRAVEL.getDefaultState() : Blocks.COBBLESTONE.getDefaultState());
            }
        GoblinCamp.prop(world, middle.add(-4, 0, -4), EntityGoblinProp.RACK, 90);
        GoblinCamp.prop(world, middle.add(2, 0, -5), EntityGoblinProp.DRUM, 40);
        furnish(world, middle, -6, -3, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, -6, 3, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, 4, 2, EntityGoblinProp.ORE_CART, 0);
        furnish(world, middle, -4, 5, EntityGoblinProp.STASH, 200);
        furnish(world, middle, 5, -3, EntityGoblinProp.BANNER_POLE, 270);
        traps(world, middle, random, 6, 4, 7);
        // the people: miners at the face and in the barracks, warriors on the aisle, the best of them at the gate of the hoard
        post(world, new EntityGoblinGatherer(world), hall.add(12, 0, 9));
        post(world, new EntityGoblinGatherer(world), hall.add(15, 0, 8));
        post(world, new EntityGoblinGatherer(world), hall.add(10, 0, 7));
        post(world, new EntityGoblinGatherer(world), hall.add(13, 0, -8));
        post(world, new EntityGoblinWarrior(world), hall.add(16, 0, -2));
        post(world, new EntityGoblinWarrior(world), hall.add(16, 0, 2));
        post(world, new EntityGoblinWarrior(world), hall.add(10, 0, -9));
        post(world, new EntityGoblinDefender(world), hall.add(24, 0, -2));
        post(world, new EntityGoblinDefender(world), hall.add(24, 0, 2));
        post(world, new EntityGoblinShaman(world), hall.add(28, 0, 0));
        settle(world, new EntityGoblinWarrior(world), middle.add(-4, 0, 0), middle, random);
    }

    /** A goblin stands at its post and keeps within a few blocks of it. */
    private static void post(World world, net.minecraft.entity.EntityLiving goblin, BlockPos at) {
        goblin.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, world.rand.nextFloat() * 360, 0);
        goblin.enablePersistence();
        if (goblin instanceof EntityGoblin) ((EntityGoblin) goblin).settle(at, 6);
        world.spawnEntity(goblin);
    }

    // ------------------------------------------------------------------------------------------------ the market

    /** The house of the trader: a counter, shelves with the wares, a bed behind it, lamps and a banner at the door. */
    private static void market(World world, BlockPos middle, Random random) {
        level(world, middle, HALF, 10);
        IBlockState plank = Blocks.PLANKS.getStateFromMeta(3), floor = Blocks.PLANKS.getStateFromMeta(1);
        IBlockState air = Blocks.AIR.getDefaultState();
        for (int x = -5; x <= 5; x++)
            for (int z = -4; z <= 4; z++) {
                boolean edge = Math.abs(x) == 5 || Math.abs(z) == 4, post = Math.abs(x) == 5 && Math.abs(z) == 4;
                set(world, middle.add(x, -1, z), floor);
                for (int y = 0; y < 4; y++) {
                    BlockPos at = middle.add(x, y, z);
                    if (!edge) set(world, at, air);
                    else if (post) set(world, at, Blocks.LOG2.getDefaultState());
                    else if (z == 4 && x == 0 && y < 2) set(world, at, air);
                    else if (y == 1 && (z == -4 && Math.abs(x) <= 2 || Math.abs(x) == 5 && Math.abs(z) <= 1)) set(world, at, Blocks.IRON_BARS.getDefaultState());
                    else set(world, at, y == 0 || y == 3 ? Blocks.LOG.getDefaultState() : plank);
                }
            }
        // gabled roof running along the long side
        for (int x = -6; x <= 6; x++)
            for (int z = -5; z <= 5; z++) {
                int d = Math.abs(z), y = 4 + Math.max(0, 3 - d);
                if (d == 5) continue;
                IBlockState stair = Blocks.JUNGLE_STAIRS.getDefaultState().withProperty(net.minecraft.block.BlockStairs.FACING, z < 0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
                set(world, middle.add(x, y - 1 + (d == 0 ? 1 : 0), z), d == 0 ? Blocks.WOODEN_SLAB.getStateFromMeta(3) : stair);
                if (Math.abs(x) == 5) for (int fill = 4; fill < y - 1; fill++) set(world, middle.add(x, fill, z), plank);
            }
        // counter and shelves
        for (int x = -2; x <= 2; x++) {
            set(world, middle.add(x, 0, 1), Blocks.PLANKS.getStateFromMeta(1));
            set(world, middle.add(x, 1, 1), Blocks.WOODEN_SLAB.getStateFromMeta(1));
        }
        furnish(world, middle, -4, -2, EntityGoblinProp.STASH, 0);
        furnish(world, middle, 4, -2, EntityGoblinProp.STASH, 0);
        furnish(world, middle, -2, -3, EntityGoblinProp.GOLD_PILE, 0);
        furnish(world, middle, 2, -3, EntityGoblinProp.GOLD_PILE, 40);
        furnish(world, middle, 4, 2, EntityGoblinProp.BEDROLL, 90);
        furnish(world, middle, -4, 3, EntityGoblinProp.MAP_TABLE, 0);
        furnish(world, middle, 0, -3, EntityGoblinProp.BRAZIER, 0);
        GoblinCamp.chest(world, middle.add(3, 0, -3), random, false);
        // outside: lamps and a banner by the door, a cart, a brazier
        furnish(world, middle, -2, 6, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, 2, 6, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, 6, 5, EntityGoblinProp.BANNER_POLE, 180);
        furnish(world, middle, -6, 5, EntityGoblinProp.ORE_CART, 0);
        furnish(world, middle, 6, -1, EntityGoblinProp.BRAZIER, 0);
        EntityGoblinTrader trader = new EntityGoblinTrader(world);
        trader.setLocationAndAngles(middle.getX() + .5, middle.getY(), middle.getZ() - .5, 0, 0);
        trader.enablePersistence();
        trader.settle(middle, 4);
        world.spawnEntity(trader);
        post(world, new EntityGoblinWarrior(world), middle.add(-3, 0, 6));
        post(world, new EntityGoblinWarrior(world), middle.add(3, 0, 6));
    }

    // ------------------------------------------------------------------------------------------------ the watch post

    private static void outpost(World world, BlockPos middle, Random random) {
        level(world, middle, HALF, 16);
        GoblinCamp.tower(world, middle);
        for (int[] at : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}, {0, -7}, {0, 7}, {-7, 0}, {7, 0}})
            set(world, middle.add(at[0], 0, at[1]), GoblinDecor.SPIKES.getDefaultState());
        fire(world, middle.add(4, 0, 4));
        GoblinCamp.tent(world, middle.add(-5, 0, 3), EnumFacing.EAST, EnumDyeColor.GREEN);
        GoblinCamp.prop(world, middle.add(4, 0, -4), EntityGoblinProp.TOTEM, 300);
        GoblinCamp.prop(world, middle.add(-4, 0, -4), EntityGoblinProp.BONES, random.nextInt(360));
        GoblinCamp.chest(world, middle.add(5, 0, 1), random);
        furnish(world, middle, -5, -2, EntityGoblinProp.MAP_TABLE, 90);
        furnish(world, middle, 2, 4, EntityGoblinProp.BRAZIER, 0);
        furnish(world, middle, 6, -2, EntityGoblinProp.BANNER_POLE, 270);
        furnish(world, middle, -6, 5, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, 6, 6, EntityGoblinProp.LAMP_POST, 0);
        furnish(world, middle, -4, 4, EntityGoblinProp.BEDROLL, 0);
        furnish(world, middle, 3, -6, EntityGoblinProp.STASH, 330);
        traps(world, middle, random, 6, 5, 7);
        settle(world, new EntityGoblinWarrior(world), middle.add(0, 5, 0), middle, random);
        settle(world, new EntityGoblinWarrior(world), middle.add(3, 0, 3), middle, random);
        settle(world, new EntityGoblinTrapper(world), middle.add(-3, 0, -3), middle, random);
    }
}

