package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class QueenArmyData extends WorldSavedData {
    private static final String NAME = "necrocraft_summoned_queens";
    private final Map<UUID, Entry> queens = new HashMap<>();

    public QueenArmyData(String name) { super(name); }

    static QueenArmyData get(WorldServer world) {
        MapStorage storage = world.getMinecraftServer().getWorld(0).getPerWorldStorage();
        QueenArmyData data = (QueenArmyData) storage.getOrLoadData(QueenArmyData.class, NAME);
        if (data == null) {
            data = new QueenArmyData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    static QueenArmyData get(EntityPlayerMP player) { return get(player.getServerWorld()); }

    boolean active(UUID owner) { return queens.containsKey(owner); }
    UUID activeId(UUID owner) { Entry entry=queens.get(owner); return entry==null?null:entry.id; }

    boolean matches(UUID owner, UUID queen) {
        Entry entry = queens.get(owner);
        return entry != null && entry.id.equals(queen);
    }

    void summon(UUID owner, EntitySpiderQueen queen) {
        queens.put(owner, new Entry(queen.getUniqueID(), 1));
        markDirty();
    }

    void update(UUID owner, EntitySpiderQueen queen) {
        Entry entry = queens.get(owner);
        if (entry != null && entry.id.equals(queen.getUniqueID())) {
            float fraction = queen.getHealth() / queen.getMaxHealth();
            if (entry.healthFraction != fraction) {
                entry.healthFraction = fraction;
                markDirty();
            }
        }
    }

    int recall(UUID owner) {
        Entry entry = queens.remove(owner);
        if (entry == null) return -1;
        markDirty();
        return (int) (ServantType.SPIDER_QUEEN.manaCost * .5F * entry.healthFraction);
    }

    @Override public void readFromNBT(NBTTagCompound data) {
        queens.clear();
        NBTTagList list = data.getTagList("Queens", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            if (entry.hasUniqueId("Owner") && entry.hasUniqueId("Queen")) {
                queens.put(entry.getUniqueId("Owner"), new Entry(entry.getUniqueId("Queen"),
                        Math.max(0, Math.min(1, entry.getFloat("HealthFraction")))));
            }
        }
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound data) {
        NBTTagList list = new NBTTagList();
        queens.forEach((owner, entry) -> {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("Owner", owner);
            tag.setUniqueId("Queen", entry.id);
            tag.setFloat("HealthFraction", entry.healthFraction);
            list.appendTag(tag);
        });
        data.setTag("Queens", list);
        return data;
    }

    private static final class Entry {
        final UUID id;
        float healthFraction;

        Entry(UUID id, float healthFraction) {
            this.id = id;
            this.healthFraction = healthFraction;
        }
    }
}
