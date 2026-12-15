package studio.osx2.necrocraft;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;

/** Legacy storage only. Read raw entities from the chunk even though there is no longer a registered mob. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class RetiredThieves extends WorldSavedData {
    private static final String NAME = "necrocraft_retired_thieves";
    private static final String OLD = NecroCraft.ID + ":thief";
    private NBTTagCompound records = new NBTTagCompound();
    public RetiredThieves(String name) { super(name); }
    @Override public void readFromNBT(NBTTagCompound tag) { records = tag.getCompoundTag("Records"); }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) { tag.setTag("Records", records); return tag; }

    @SubscribeEvent public static void missing(RegistryEvent.MissingMappings<EntityEntry> event) {
        for (RegistryEvent.MissingMappings.Mapping<EntityEntry> entry : event.getAllMappings())
            if (OLD.equals(entry.key.toString())) entry.ignore();
    }

    @SubscribeEvent public static void load(ChunkDataEvent.Load event) {
        if (event.getWorld() == null || event.getWorld().isRemote) return;
        NBTTagList entities = event.getData().getCompoundTag("Level").getTagList("Entities", 10);
        for (int i = 0; i < entities.tagCount(); ++i) archive(event, entities.getCompoundTagAt(i));
    }

    private static void archive(ChunkDataEvent.Load event, NBTTagCompound tag) {
        NBTTagList passengers = tag.getTagList("Passengers", 10);
        for (int i = 0; i < passengers.tagCount(); ++i) archive(event, passengers.getCompoundTagAt(i));
        if (!OLD.equals(tag.getString("id")) || tag.getTagList("ThiefLoot",10).hasNoTags()) return;
        MapStorage storage = event.getWorld().getMapStorage();
        if (storage == null) storage = event.getWorld().getPerWorldStorage();
        if (storage == null) return;
        synchronized (storage) {
            RetiredThieves data = (RetiredThieves) storage.getOrLoadData(RetiredThieves.class, NAME);
            if (data == null) {
                data = new RetiredThieves(NAME);
                storage.setData(NAME, data);
            }
            String id = tag.hasUniqueId("UUID") ? tag.getUniqueId("UUID").toString()
                    : java.util.UUID.nameUUIDFromBytes(tag.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
            if (!data.records.hasKey(id)) {
                data.records.setTag(id, tag.copy());
                data.markDirty();
            }
        }
    }
}
