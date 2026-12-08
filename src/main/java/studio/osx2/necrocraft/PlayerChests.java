package studio.osx2.necrocraft;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.block.BlockChest;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Chests a player has placed. Vagrants leave these alone; only found chests (dungeons, mines, carts, lairs) are theirs. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PlayerChests extends WorldSavedData {
    static final String NAME = "necrocraft_player_chests";
    private final Set<Long> placed = new HashSet<>();

    public PlayerChests(String name) { super(name); }

    public PlayerChests() { this(NAME); }

    static PlayerChests get(World world) {
        MapStorage storage = world.getMapStorage();
        PlayerChests data = storage == null ? null : (PlayerChests) storage.getOrLoadData(PlayerChests.class, NAME);
        if (data == null) {
            data = new PlayerChests(NAME);
            if (storage != null) storage.setData(NAME, data);
        }
        return data;
    }

    boolean has(BlockPos pos) { return placed.contains(pos.toLong()); }

    @SubscribeEvent
    public static void placed(BlockEvent.PlaceEvent event) {
        if (event.getWorld().isRemote || !(event.getPlacedBlock().getBlock() instanceof BlockChest)) return;
        PlayerChests data = get(event.getWorld());
        data.placed.add(event.getPos().toLong());
        data.markDirty();
    }

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent event) {
        if (event.getWorld().isRemote || !(event.getState().getBlock() instanceof BlockChest)) return;
        PlayerChests data = get(event.getWorld());
        if (data.placed.remove(event.getPos().toLong())) data.markDirty();
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        placed.clear();
        NBTTagList list = tag.getTagList("Chests", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) placed.add(list.getCompoundTagAt(i).getLong("Pos"));
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (long pos : placed) {
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("Pos", pos);
            list.appendTag(row);
        }
        tag.setTag("Chests", list);
        return tag;
    }
}