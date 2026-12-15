package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

/** Every open gate, kept with the overworld: the timer runs even while the gate's chunk is not loaded. */
public final class GateData extends WorldSavedData {
    private static final String NAME = "necrocraft_gates";
    private static final int PLAN = 3;

    static final class Gate {
        int id, rank;
        BlockPos pos;
        long deadline;
        /** The room being fought, counted from 1. */
        int stage = 1;
        long raceStart; // Overworld tick + 1; zero until lobby bars open.
        boolean built, spawned, cleared, broken, runeWing;
        /** Monsters of the hall being fought that have not come out yet. */
        int waiting;
        /** The trial of the class change: one room, one keeper, for the player who asked for it. */
        boolean trial;
        /** The way to Bellion: one hall, his own, for the Monarch who asked for it. */
        boolean marshal;
        java.util.UUID owner;

        /** Opened by one player for themselves, and harmless if left alone. */
        boolean private_() { return trial || marshal; }

        /** The last room of an S gate, and of the trial, is Igris's throne hall. */
        boolean royal() { return private_() || rank == GateRules.COUNT - 1; }

        /** The whole dungeon of this rank is the goblins'. */
        boolean goblin() { return !private_() && rank == GateRules.GOBLIN; }

        int[][] rooms() {
            int[][] rooms = GateRules.rooms(rank);
            // The trial has nothing but the lobby and the throne room.
            if (marshal) return new int[][]{rooms[0], {rooms[0][1] + 2, rooms[0][1] + 74, 34}};
            return trial ? new int[][]{rooms[0], {rooms[0][1] + 2, rooms[0][1] + 62, 30}} : rooms;
        }
    }

    /** A broken gate's monsters, which come for the nearest hunter some minutes after the break. */
    static final class Siege {
        final int rank;
        final BlockPos pos;
        long at;

        Siege(int rank, BlockPos pos, long at) {
            this.rank = rank;
            this.pos = pos;
            this.at = at;
        }
    }

    final Map<Integer, Gate> gates = new LinkedHashMap<>();
    final java.util.List<Siege> sieges = new java.util.ArrayList<>();
    private int next = 1;

    public GateData(String name) { super(name); }

    static GateData get(World overworld) {
        GateData data = (GateData) overworld.getMapStorage().getOrLoadData(GateData.class, NAME);
        if (data == null) {
            data = new GateData(NAME);
            overworld.getMapStorage().setData(NAME, data);
        }
        return data;
    }

    Gate open(BlockPos pos, int rank, long now) {
        Gate gate = new Gate();
        gate.id = next++;
        gate.rank = GateRules.clamp(rank);
        gate.pos = pos.toImmutable();
        gate.deadline = now + GateRules.MINUTES[gate.rank] * 1200L;
        gates.put(gate.id, gate);
        markDirty();
        return gate;
    }

    @Override public void readFromNBT(NBTTagCompound nbt) {
        next = Math.max(1, nbt.getInteger("Next"));
        gates.clear();
        sieges.clear();
        NBTTagList coming = nbt.getTagList("Sieges", 10);
        for (int i = 0; i < coming.tagCount(); i++) {
            NBTTagCompound tag = coming.getCompoundTagAt(i);
            sieges.add(new Siege(tag.getInteger("Rank"), BlockPos.fromLong(tag.getLong("Pos")), tag.getLong("At")));
        }
        NBTTagList list = nbt.getTagList("Gates", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            Gate gate = new Gate();
            gate.id = tag.getInteger("Id");
            gate.rank = GateRules.clamp(tag.getInteger("Rank"));
            gate.pos = BlockPos.fromLong(tag.getLong("Pos"));
            gate.deadline = tag.getLong("Deadline");
            gate.stage = Math.max(1, tag.getInteger("Stage"));
            gate.built = tag.getBoolean("Built");
            gate.runeWing = tag.getBoolean("RuneWing");
            gate.raceStart=tag.getLong("RaceStart");
            gate.spawned = tag.getBoolean("Spawned");
            gate.waiting = Math.max(0, tag.getInteger("Waiting"));
            gate.cleared = tag.getBoolean("Cleared");
            gate.broken = tag.getBoolean("Broken");
            gate.trial = tag.getBoolean("Trial");
            gate.marshal = tag.getBoolean("Marshal");
            gate.owner = tag.hasUniqueId("Owner") ? tag.getUniqueId("Owner") : null;
            // A dungeon already built to the old, smaller plan no longer fits: the gate is simply dropped.
            if (gate.built && tag.getInteger("Plan") != PLAN) continue;
            gates.put(gate.id, gate);
        }
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setInteger("Next", next);
        NBTTagList list = new NBTTagList();
        for (Gate gate : gates.values()) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Id", gate.id);
            tag.setInteger("Rank", gate.rank);
            tag.setLong("Pos", gate.pos.toLong());
            tag.setLong("Deadline", gate.deadline);
            tag.setInteger("Stage", gate.stage);
            tag.setBoolean("Built", gate.built);
            tag.setBoolean("RuneWing", gate.runeWing);
            tag.setInteger("Plan", PLAN);
            tag.setLong("RaceStart",gate.raceStart);
            tag.setBoolean("Spawned", gate.spawned);
            tag.setInteger("Waiting", gate.waiting);
            tag.setBoolean("Cleared", gate.cleared);
            tag.setBoolean("Broken", gate.broken);
            tag.setBoolean("Trial", gate.trial);
            tag.setBoolean("Marshal", gate.marshal);
            if (gate.owner != null) tag.setUniqueId("Owner", gate.owner);
            list.appendTag(tag);
        }
        nbt.setTag("Gates", list);
        NBTTagList coming = new NBTTagList();
        for (Siege siege : sieges) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Rank", siege.rank);
            tag.setLong("Pos", siege.pos.toLong());
            tag.setLong("At", siege.at);
            coming.appendTag(tag);
        }
        nbt.setTag("Sieges", coming);
        return nbt;
    }
}
