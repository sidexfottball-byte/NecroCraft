package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.IWorldGenerator;

/**
 * The home of an underground vagrant: a furnished chamber beside an abandoned mineshaft corridor, with a bed, chests, a
 * crafting table and a torch. The thief who lives there keeps his loot in those chests.
 */
public final class NinjaLair extends WorldSavedData {
    static final String NAME = "necrocraft_ninja_lairs";
    private static final int SPACING = 40, CHANCE = 14, WILD_SPACING = 160, WILD_CHANCE = 40;
    private final Set<String> mines = new HashSet<>();
    private final List<BlockPos> homes = new ArrayList<>();

    public NinjaLair(String name) { super(name); }

    public NinjaLair() { this(NAME); }

    static NinjaLair get(World world) {
        MapStorage storage = world.getMapStorage();
        NinjaLair data = storage == null ? null : (NinjaLair) storage.getOrLoadData(NinjaLair.class, NAME);
        if (data == null) {
            data = new NinjaLair(NAME);
            if (storage != null) storage.setData(NAME, data);
        }
        return data;
    }

    boolean mineOccupied(String key) { return mines.contains(key); }

    private boolean tooClose(BlockPos pos) { return near(pos, SPACING); }

    private boolean near(BlockPos pos, int range) {
        for (BlockPos home : homes) {
            double x = home.getX() - pos.getX(), z = home.getZ() - pos.getZ();
            if (x * x + z * z < (double) range * range) return true;
        }
        return false;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        mines.clear();
        homes.clear();
        NBTTagList list = tag.getTagList("Mines", Constants.NBT.TAG_STRING);
        for (int i = 0; i < list.tagCount(); i++) mines.add(list.getStringTagAt(i));
        NBTTagList places = tag.getTagList("Homes", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < places.tagCount(); i++) homes.add(BlockPos.fromLong(places.getCompoundTagAt(i).getLong("Pos")));
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (String key : mines) list.appendTag(new net.minecraft.nbt.NBTTagString(key));
        tag.setTag("Mines", list);
        NBTTagList places = new NBTTagList();
        for (BlockPos home : homes) {
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("Pos", home.toLong());
            places.appendTag(row);
        }
        tag.setTag("Homes", places);
        return tag;
    }

    /** Builds the chamber and puts the thief in it. */
    static boolean place(WorldServer world, NestSites site, Random random, boolean force) {
        NinjaLair data = get(world);
        if (!force && (data.tooClose(site.floor) || SpiderNests.get(world).tooClose(site.floor, 24))) return false;
        site.blocks.forEach((p, state) -> world.setBlockState(p, state, 2));
        BlockPos floor = site.floor.up();
        EnumFacing back = site.entrance.getOpposite(), side = site.entrance.rotateY();

        BlockPos foot = floor.offset(back, 2).offset(side, 2);
        IBlockState bed = Blocks.BED.getDefaultState().withProperty(BlockHorizontal.FACING, back).withProperty(BlockBed.OCCUPIED, false);
        world.setBlockState(foot, bed.withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT), 2);
        world.setBlockState(foot.offset(back), bed.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD), 2);

        for (BlockPos chest : new BlockPos[] {floor.offset(back, 3).offset(side, -1), floor.offset(back, 2).offset(side, -3)}) {
            world.setBlockState(chest, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, site.entrance), 2);
            TileEntity tile = world.getTileEntity(chest);
            if (tile instanceof TileEntityChest) SwampLoot.fill((TileEntityChest) tile, random, false);
        }
        world.setBlockState(floor.offset(site.entrance, 1).offset(side, 3), Blocks.CRAFTING_TABLE.getDefaultState(), 2);
        world.setBlockState(floor.offset(back, 1).offset(side, -3), Blocks.TORCH.getDefaultState(), 2);

        BlockPos home = floor.offset(back, 1);
        data.mines.add(site.mine);
        data.homes.add(home);
        data.markDirty();
        EntityThief thief = new EntityThief(world);
        thief.setLocationAndAngles(home.getX() + .5, home.getY(), home.getZ() + .5, random.nextFloat() * 360F, 0);
        thief.setHome(home);
        thief.setBed(foot, back);
        thief.enablePersistence();
        world.spawnEntity(thief);
        return true;
    }

    /** World generation: lairs beside mineshaft corridors, and hidden in plain rock anywhere else in the overworld. */
    public static final class Generator implements IWorldGenerator {
        @Override public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator, IChunkProvider provider) {
            if (world.provider.getDimension() != 0 || !(world instanceof WorldServer)) return;
            WorldServer server = (WorldServer) world;
            NinjaLair data = get(world);
            if (random.nextInt(CHANCE) == 0) {
                NestSites site = NestSites.mine(server, new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8), true, data::mineOccupied);
                if (site != null && place(server, site, random, false)) return;
            }
            if (random.nextInt(WILD_CHANCE) != 0) return;
            // The middle of the populated area, so that the chamber never touches an unloaded chunk.
            BlockPos column = new BlockPos(chunkX * 16 + 16, 0, chunkZ * 16 + 16);
            if (data.near(column, WILD_SPACING)) return;
            for (int attempt = 0; attempt < 8; attempt++) {
                NestSites site = NestSites.buried(server, column.up(14 + random.nextInt(32)), EnumFacing.HORIZONTALS[random.nextInt(4)]);
                if (site != null && place(server, site, random, false)) return;
            }
        }
    }
}