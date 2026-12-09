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
 * The great mines of the goblins reach thirty blocks and more underground, further than the ground that is ready while a
 * chunk is decorated. They are noted at first and built when a player comes near, once the chunks over them exist.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinDeep extends WorldSavedData {
    private static final String NAME = "necrocraft_goblin_mines";
    private static final int SIGHT = 100;

    private final List<BlockPos> pending = new ArrayList<>();

    public GoblinDeep(String name) { super(name); }

    static GoblinDeep get(World world) {
        GoblinDeep data = (GoblinDeep) world.getPerWorldStorage().getOrLoadData(GoblinDeep.class, NAME);
        if (data == null) {
            data = new GoblinDeep(NAME);
            world.getPerWorldStorage().setData(NAME, data);
        }
        return data;
    }

    static void propose(World world, BlockPos mouth) {
        GoblinDeep data = get(world);
        data.pending.add(mouth);
        data.markDirty();
    }

    private static boolean prepared(WorldServer world, BlockPos mouth) {
        int x0 = (mouth.getX() - 12 >> 4) - 1, x1 = (mouth.getX() + 40 >> 4) + 1, z0 = (mouth.getZ() - 18 >> 4) - 1, z1 = (mouth.getZ() + 18 >> 4) + 1;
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
                || event.world.getTotalWorldTime() % 60 != 0) return;
        WorldServer world = (WorldServer) event.world;
        GoblinDeep data = get(world);
        for (BlockPos mouth : new ArrayList<>(data.pending)) {
            boolean near = false, on = false;
            for (EntityPlayer player : world.playerEntities) {
                double dx = player.posX - mouth.getX(), dz = player.posZ - mouth.getZ();
                near |= Math.abs(dx) < SIGHT && Math.abs(dz) < SIGHT;
                on |= dx > -12 && dx < 40 && Math.abs(dz) < 18;
            }
            if (!near || on || !prepared(world, mouth)) continue;
            data.pending.remove(mouth);
            data.markDirty();
            GoblinSites.build(world, mouth, "mine", world.rand);
            return;
        }
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        pending.clear();
        int[] flat = tag.getIntArray("Pending");
        for (int i = 0; i + 2 < flat.length; i += 3) pending.add(new BlockPos(flat[i], flat[i + 1], flat[i + 2]));
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        int[] flat = new int[pending.size() * 3];
        for (int i = 0; i < pending.size(); i++) {
            flat[i * 3] = pending.get(i).getX();
            flat[i * 3 + 1] = pending.get(i).getY();
            flat[i * 3 + 2] = pending.get(i).getZ();
        }
        tag.setIntArray("Pending", flat);
        return tag;
    }
}
