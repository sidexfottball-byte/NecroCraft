package studio.osx2.necrocraft;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Keep the old registry id readable, archive any stolen items before retiring old thieves. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class RetiredThieves extends WorldSavedData {
    private static final String NAME = "necrocraft_retired_thieves";
    private NBTTagCompound records = new NBTTagCompound();

    public RetiredThieves(String name) { super(name); }
    @Override public void readFromNBT(NBTTagCompound tag) { records = tag.getCompoundTag("Records"); }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) { tag.setTag("Records", records); return tag; }

    @SubscribeEvent public static void onJoin(EntityJoinWorldEvent event) {
        if (!(event.getEntity() instanceof EntityThief)) return;
        EntityThief thief = (EntityThief) event.getEntity();
        if (!event.getWorld().isRemote && !thief.loot.isEmpty()) {
            MapStorage storage = event.getWorld().getMapStorage();
            if (storage == null) storage = event.getWorld().getPerWorldStorage();
            if (storage == null) return;
            RetiredThieves data = (RetiredThieves) storage.getOrLoadData(RetiredThieves.class, NAME);
            if (data == null) {
                data = new RetiredThieves(NAME);
                storage.setData(NAME, data);
            }
            String id = thief.getUniqueID().toString();
            if (!data.records.hasKey(id)) {
                data.records.setTag(id, thief.writeToNBT(new NBTTagCompound()));
                data.markDirty();
            }
        }
        event.setCanceled(true);
        thief.setDead();
    }
}
