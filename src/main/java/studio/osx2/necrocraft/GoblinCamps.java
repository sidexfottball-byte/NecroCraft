package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Where the goblin camps of a world are and where they are still to come. They are rare, never closer than
 * {@link #APART} blocks to each other, and rise when a player first comes near, once all the ground under them has been generated.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinCamps extends WorldSavedData {
    static final int APART = 1500, FROM_SPAWN = 600, SIGHT = 144;
    private static final String NAME = "necrocraft_goblin_camps";
    private static final int[][] AROUND = {{0, 0}, {32, 0}, {-32, 0}, {0, 32}, {0, -32}};

    private final List<BlockPos> built = new ArrayList<>(), pending = new ArrayList<>();

    public GoblinCamps(String name) { super(name); }

    static GoblinCamps get(World world) {
        GoblinCamps data = (GoblinCamps) world.getPerWorldStorage().getOrLoadData(GoblinCamps.class, NAME);
        if (data == null) {
            data = new GoblinCamps(NAME);
            world.getPerWorldStorage().setData(NAME, data);
        }
        return data;
    }

    /** The camps already built; only their x and z are kept. */
    List<BlockPos> standing() { return built; }

    private static boolean near(BlockPos a, int x, int z, int reach) {
        double dx = a.getX() - x, dz = a.getZ() - z;
        return dx * dx + dz * dz < (double) reach * reach;
    }

    /** A column of the goblin land has been decorated: a camp may be meant for it. */
    static void propose(World world, int x, int z) {
        if (near(world.getSpawnPoint(), x, z, FROM_SPAWN)) return;
        GoblinCamps data = get(world);
        for (BlockPos other : data.built) if (near(other, x, z, APART)) return;
        for (BlockPos other : data.pending) if (near(other, x, z, APART)) return;
        data.pending.add(new BlockPos(x, 0, z));
        data.markDirty();
    }

    /** Somebody has come near enough to see it soon, but nobody stands where it is to rise. */
    private static boolean due(WorldServer world, BlockPos at) {
        boolean near = false;
        for (EntityPlayer player : world.playerEntities) {
            if (near(at, (int) player.posX, (int) player.posZ, GoblinCamp.RADIUS + 2)) return false;
            near |= near(at, (int) player.posX, (int) player.posZ, SIGHT);
        }
        return near;
    }

    /**
     * Brings all the ground under the camp into being, however short the view of the player: a chunk is only finished,
     * trees and all, once its neighbours exist, so one ring more is asked for.
     */
    private static boolean prepare(WorldServer world, BlockPos at) {
        int reach = GoblinCamp.RADIUS + 2, x0 = (at.getX() - reach >> 4) - 1, x1 = at.getX() + reach >> 4,
                z0 = (at.getZ() - reach >> 4) - 1, z1 = at.getZ() + reach >> 4;
        for (int cx = x0 - 1; cx <= x1 + 1; cx++)
            for (int cz = z0 - 1; cz <= z1 + 1; cz++) world.getChunkProvider().provideChunk(cx, cz);
        for (int cx = x0; cx <= x1; cx++)
            for (int cz = z0; cz <= z1; cz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
                if (chunk == null || !chunk.isTerrainPopulated()) return false;
            }
        return true;
    }
    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer) || event.world.provider.getDimension() != 0
                || event.world.getTotalWorldTime() % 40 != 0) return;
        WorldServer world = (WorldServer) event.world;
        GoblinCamps data = get(world);
        for (BlockPos spot : new ArrayList<>(data.pending)) {
            if (!due(world, spot)) continue;
            data.pending.remove(spot);
            data.markDirty();
            // the spot itself, or good ground a little way off
            for (int[] off : AROUND) {
                BlockPos at = spot.add(off[0], 0, off[1]);
                if (!due(world, at) || !prepare(world, at)) continue;
                BlockPos site = GoblinCamp.site(world, at.getX(), at.getZ());
                if (site == null || world.getBiome(site) != GoblinWilds.biome()) continue;
                data.built.add(site);
                GoblinCamp.build(world, site, world.rand, true);
                break;
            }
            // unfit ground is forgotten, so that another spot of this land may be proposed; one spot at a time
            return;
        }
    }

    private static List<BlockPos> read(NBTTagCompound tag, String key, List<BlockPos> into) {
        into.clear();
        int[] flat = tag.getIntArray(key);
        for (int i = 0; i + 1 < flat.length; i += 2) into.add(new BlockPos(flat[i], 0, flat[i + 1]));
        return into;
    }

    private static int[] flat(List<BlockPos> list) {
        int[] flat = new int[list.size() * 2];
        for (int i = 0; i < list.size(); i++) {
            flat[i * 2] = list.get(i).getX();
            flat[i * 2 + 1] = list.get(i).getZ();
        }
        return flat;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        read(tag, "Built", built);
        read(tag, "Pending", pending);
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setIntArray("Built", flat(built));
        tag.setIntArray("Pending", flat(pending));
        return tag;
    }
}
