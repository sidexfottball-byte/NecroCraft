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
        /** A red gate shuts behind the hunters: the only way out is over its boss, and it pays twice. */
        boolean red;
        /** The gate of a rescue job from the tavern board. */
        boolean rescue, rescueSpawned;
        /** An S gate of the forest elves instead of Igris's court. */
        boolean elven;
        /** Monsters of the hall being fought that have not come out yet. */
        int waiting;
        /** The trial of the class change: one room, one keeper, for the player who asked for it. */
        boolean trial;
        /** The way to Bellion: one hall, his own, for the Monarch who asked for it. */
        boolean marshal;
        java.util.UUID owner;
        /** Only newly opened public A gates opt in. An old linked gate keeps its original boss. */
        boolean frostFinal, frostDefeated;
        java.util.UUID frostBoss;
        NBTTagCompound frostState;
        long frostBackupAt;
        /** A new public E portal opts in at opening, never by loading or building an older save. */
        boolean metro, metroDefeated, metroLit;
        // N18 is a separate build plan, not a save migration. Stage zero is its active vestibule.
        boolean metroWorks;
        int metroWave, metroRoster, metroDone, metroBraceBreaks;
        long metroAfter;
        java.util.UUID metroBoss;
        NBTTagCompound metroState;
        long metroBackupAt;
        /** Null on old public B saves with the vanilla Host. An unloaded boss is not a defeated boss. */
        java.util.UUID watcher;
        boolean watcherDefeated;
        /** Optional recovery snapshot for a missing Watcher; old saves load with no snapshot. */
        NBTTagCompound watcherState;

        /** Opened by one player for themselves, and harmless if left alone. */
        boolean private_() { return trial || marshal; }

        /** The last room of an S gate, and of the trial, is Igris's throne hall. */
        boolean royal() { return private_() || rank == GateRules.COUNT - 1 && !elven; }

        /** The whole dungeon of this rank is the goblins'. */
        boolean goblin() { return !private_() && rank == GateRules.GOBLIN; }

        int[][] rooms() {
            int[][] rooms = GateRules.rooms(rank);
            // The trial has nothing but the lobby and the throne room.
            if (metro && rank==0 && !private_()) return MetroGateLayout.rooms();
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
            gate.red = tag.getBoolean("Red");
            gate.rescue = tag.getBoolean("Rescue");
            gate.elven = false; // S gates are Igris's alone: an old elven one becomes his too
            gate.rescueSpawned = tag.getBoolean("RescueSpawned");
            gate.raceStart=tag.getLong("RaceStart");
            gate.spawned = tag.getBoolean("Spawned");
            gate.waiting = Math.max(0, tag.getInteger("Waiting"));
            gate.cleared = tag.getBoolean("Cleared");
            gate.broken = tag.getBoolean("Broken");
            gate.trial = tag.getBoolean("Trial");
            gate.marshal = tag.getBoolean("Marshal");
            gate.frostFinal = false; // gates saved with the old Frost Elf boss get the new elves instead
            if (gate.frostFinal && tag.hasUniqueId("FrostElfBoss")) {
                gate.frostBoss = tag.getUniqueId("FrostElfBoss");
                gate.frostDefeated = tag.getBoolean("FrostElfDefeated");
                if (tag.hasKey("FrostElfState", 10)) gate.frostState = tag.getCompoundTag("FrostElfState");
            }
            gate.metro=gate.rank==0 && !gate.private_() && tag.getBoolean("MetroE");
            if (gate.metro) {
                gate.metroLit=tag.getBoolean("MetroLit");
                gate.metroWorks=tag.getBoolean("MetroWorks");
                if(gate.metroWorks) {
                    gate.stage=Math.max(0,Math.min(2,tag.getInteger("Stage")));
                    gate.metroWave=Math.max(0,Math.min(1,tag.getInteger("MetroWave")));
                    gate.metroRoster=Math.max(0,Math.min(5,tag.getInteger("MetroRoster")));
                    gate.metroDone=tag.getInteger("MetroDone") & 31;
                    gate.metroBraceBreaks=tag.getInteger("MetroBraceBreaks") & 15;
                    gate.metroAfter=tag.getLong("MetroAfter");
                }
                gate.metroBoss=tag.hasUniqueId("MetroBoss")?tag.getUniqueId("MetroBoss"):null;
                gate.metroDefeated=tag.getBoolean("MetroDefeated");
                if(tag.hasKey("MetroState",10)) gate.metroState=tag.getCompoundTag("MetroState");
            }
            gate.owner = tag.hasUniqueId("Owner") ? tag.getUniqueId("Owner") : null;
            gate.watcher = tag.hasUniqueId("StoneWatcher") ? tag.getUniqueId("StoneWatcher") : null;
            gate.watcherDefeated = gate.watcher != null && tag.getBoolean("StoneWatcherDefeated");
            if (gate.watcher != null && tag.hasKey("StoneWatcherState", 10))
                gate.watcherState = tag.getCompoundTag("StoneWatcherState");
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
            if (gate.red) tag.setBoolean("Red", true);
            if (gate.elven) tag.setBoolean("Elven", true);
            if (gate.rescue) { tag.setBoolean("Rescue", true); tag.setBoolean("RescueSpawned", gate.rescueSpawned); }
            tag.setInteger("Plan", PLAN);
            tag.setLong("RaceStart",gate.raceStart);
            tag.setBoolean("Spawned", gate.spawned);
            tag.setInteger("Waiting", gate.waiting);
            tag.setBoolean("Cleared", gate.cleared);
            tag.setBoolean("Broken", gate.broken);
            tag.setBoolean("Trial", gate.trial);
            tag.setBoolean("Marshal", gate.marshal);
            if (gate.frostFinal) {
                tag.setBoolean("FrostElfFinal", true);
                if (gate.frostBoss != null) {
                    tag.setUniqueId("FrostElfBoss", gate.frostBoss);
                    if (gate.frostDefeated) tag.setBoolean("FrostElfDefeated", true);
                    if (gate.frostState != null) tag.setTag("FrostElfState", gate.frostState.copy());
                }
            }
            if(gate.metro) {
                tag.setBoolean("MetroE",true);
                if(gate.metroWorks) {
                    tag.setBoolean("MetroWorks",true);
                    tag.setInteger("MetroWave",gate.metroWave);
                    tag.setInteger("MetroRoster",gate.metroRoster);
                    tag.setInteger("MetroDone",gate.metroDone);
                    tag.setInteger("MetroBraceBreaks",gate.metroBraceBreaks);
                    tag.setLong("MetroAfter",gate.metroAfter);
                }
                if(gate.metroLit) tag.setBoolean("MetroLit",true);
                if(gate.metroBoss!=null) tag.setUniqueId("MetroBoss",gate.metroBoss);
                if(gate.metroDefeated) tag.setBoolean("MetroDefeated",true);
                if(gate.metroState!=null) tag.setTag("MetroState",gate.metroState.copy());
            }
            if (gate.owner != null) tag.setUniqueId("Owner", gate.owner);
            if (gate.watcher != null) {
                tag.setUniqueId("StoneWatcher", gate.watcher);
                if (gate.watcherDefeated) tag.setBoolean("StoneWatcherDefeated", true);
                if (gate.watcherState != null) tag.setTag("StoneWatcherState", gate.watcherState);
            }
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
