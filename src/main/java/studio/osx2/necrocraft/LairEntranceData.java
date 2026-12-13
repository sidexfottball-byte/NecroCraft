package studio.osx2.necrocraft;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;

import javax.annotation.Nullable;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.Arrays;
import java.util.List;

public final class LairEntranceData extends WorldSavedData {
    private static final String NAME = "necrocraft_lair_entrance";
    @Nullable BlockPos entrance;
    EnumFacing forward = EnumFacing.NORTH;
    SpiderLairLayout layout = SpiderLairLayout.LEGACY;
    long lastPortalCheck = -1;
    long automaticEntranceUntil;
    @Nullable UUID queen;
    boolean queenDefeated;
    boolean arenaGateInstalled;
    private static final String[] ROOM_TAGS = {"FirstRoom", "SecondRoom", "ThirdRoom", "FourthRoom"};
    final List<Set<UUID>> occupants = Arrays.asList(new HashSet<>(), new HashSet<>(), new HashSet<>(), new HashSet<>());
    int wavesStarted;
    int stitchWave;
    int ceilingWave; // 0 legacy/new, 1–3 current or next, 4 cleared
    final transient StitchRoom stitch = new StitchRoom();
    final CrimsonCocoonRoom cocoonRoom = new CrimsonCocoonRoom();
    int chestsInstalled;
    int bonusChests;
    int enhancedChests;
    int lightingInstalled;
    int lootCocoonsPlaced;
    int broodCocoonsPlaced;
    int chestsMoved;
    int sideDecorInstalled;
    int retiredFixturesPending;
    boolean checkRetiredFixtures;
    static final int FIXTURE_BITS_PER_SECTION = 4;
    static final int FIRST_HUSK = 1 << 20;
    static final int FOURTH_HUSK = 1 << 21;
    long corridorIgnited = -1;
    long arenaIgnited = -1;
    int corridorTorchStep;
    int arenaTorchStep;
    final Set<Long> playerBlocks = new HashSet<>();
    long leftAt = -1;

    public LairEntranceData(String name) { super(name); }

    static LairEntranceData get(WorldServer world) {
        LairEntranceData data = find(world);
        if (data == null) {
            data = new LairEntranceData(NAME);
            world.getPerWorldStorage().setData(NAME, data);
        }
        return data;
    }

    @Nullable
    static LairEntranceData find(WorldServer world) {
        return (LairEntranceData) world.getPerWorldStorage().getOrLoadData(LairEntranceData.class, NAME);
    }

    static boolean intersectsExisting(WorldServer world, AxisAlignedBB bounds) {
        LairEntranceData data = find(world);
        if (data == null || data.entrance == null) return false;
        for (SpiderLairLayout.Section section : data.layout.sections) {
            if (section.bounds(data).intersects(bounds)) return true;
        }
        return false;
    }

    void record(BlockPos entrance, EnumFacing forward, SpiderLairLayout layout) {
        if (!entrance.equals(this.entrance) || forward != this.forward || layout != this.layout) {
            queen = null;
            queenDefeated = false;
            arenaGateInstalled = false;
            occupants.forEach(Set::clear);
            wavesStarted = 0; ceilingWave = 0; stitchWave = 0; stitch.reset(); cocoonRoom.newSite();
            chestsInstalled = 0;
            bonusChests = 0;
            enhancedChests = lightingInstalled = 0;
            lootCocoonsPlaced = broodCocoonsPlaced = 0;
            chestsMoved = sideDecorInstalled = corridorTorchStep = arenaTorchStep = 0;
            retiredFixturesPending = 0;
            checkRetiredFixtures = false;
            corridorIgnited = arenaIgnited = -1;
            playerBlocks.clear();
            leftAt = -1;
        }
        this.entrance = entrance;
        this.forward = forward;
        this.layout = layout;
        markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        entrance = nbt.hasKey("Entrance") ? BlockPos.fromLong(nbt.getLong("Entrance")) : null;
        forward = EnumFacing.getHorizontal(nbt.getInteger("Facing"));
        layout = nbt.getBoolean("CocoonVaultLayout") ? SpiderLairLayout.COCOON_VAULT
                : nbt.getBoolean("VaultLayout") ? SpiderLairLayout.VAULT
                : nbt.getBoolean("DeepLayout") ? SpiderLairLayout.DEEP
                : nbt.getBoolean("ExpandedLayout") ? SpiderLairLayout.EXPANDED : SpiderLairLayout.LEGACY;
        lastPortalCheck = nbt.hasKey("LastPortalCheck") ? nbt.getLong("LastPortalCheck") : -1;
        automaticEntranceUntil = nbt.getLong("AutomaticEntranceUntil");
        queen = nbt.hasUniqueId("ArenaQueen") ? nbt.getUniqueId("ArenaQueen") : null;
        queenDefeated = nbt.getBoolean("ArenaQueenDefeated");
        arenaGateInstalled = nbt.getBoolean("ArenaGateInstalled");
        wavesStarted = nbt.getInteger("WavesStarted");
        stitchWave = nbt.getInteger("StitchWave");
        ceilingWave = Math.max(0, Math.min(4, nbt.getInteger("CeilingWave")));
        stitch.reset();
        cocoonRoom.read(nbt.getCompoundTag("CocoonPassage"));
        chestsInstalled = nbt.getInteger("RoomChests");
        bonusChests = nbt.getInteger("RoomBonusLoot");
        enhancedChests = nbt.getInteger("RoomEnhancedLoot");
        lightingInstalled = nbt.getInteger("LairRemainsFixtures");
        lootCocoonsPlaced = nbt.getInteger("LairLootCocoons");
        broodCocoonsPlaced = nbt.getInteger("LairBroodCocoons");
        chestsMoved = nbt.getInteger("LairSideChests");
        sideDecorInstalled = nbt.getInteger("LairSideDecor");
        // Earlier dress passes could leave fixtures in loaded chunks even before setting their completion bits.
        int roomBits = (1 << (layout.rooms.length * FIXTURE_BITS_PER_SECTION)) - 1;
        int arenaBits = 15 << (SpiderLairLayout.QUEEN_STAGE * FIXTURE_BITS_PER_SECTION);
        retiredFixturesPending = entrance == null ? 0 : nbt.hasKey("RetiredFixturesPending")
                ? nbt.getInteger("RetiredFixturesPending") & (roomBits | arenaBits | FIRST_HUSK | FOURTH_HUSK)
                : roomBits | arenaBits;
        if (entrance != null && layout.grand && nbt.getInteger("RetiredFixturesVersion") < 2)
            retiredFixturesPending |= FIRST_HUSK | FOURTH_HUSK;
        checkRetiredFixtures = retiredFixturesPending != 0;
        corridorIgnited = nbt.hasKey("CorridorIgnited") ? nbt.getLong("CorridorIgnited") : -1;
        arenaIgnited = nbt.hasKey("ArenaIgnited") ? nbt.getLong("ArenaIgnited") : -1;
        corridorTorchStep = nbt.getInteger("CorridorTorchStep");
        arenaTorchStep = nbt.getInteger("ArenaTorchStep");
        playerBlocks.clear();
        NBTTagList placed = nbt.getTagList("LairPlayerBlocks", 10);
        for (int i = 0; i < placed.tagCount(); i++) playerBlocks.add(placed.getCompoundTagAt(i).getLong("Pos"));
        leftAt = nbt.hasKey("LastExpeditionExit") ? nbt.getLong("LastExpeditionExit") : -1;
        for (int i = 0; i < ROOM_TAGS.length; i++) readRoom(nbt.getTagList(ROOM_TAGS[i], 10), occupants.get(i));
        // Completed pre-relay expeditions may be resumed from beyond the second gate.
        if (!nbt.hasKey("StitchWave") && (wavesStarted & 2) != 0 && occupants.get(1).isEmpty()) stitchWave = 4;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        if (entrance != null) nbt.setLong("Entrance", entrance.toLong());
        nbt.setInteger("Facing", forward.getHorizontalIndex());
        nbt.setBoolean("ExpandedLayout", layout.expanded());
        nbt.setBoolean("DeepLayout", layout == SpiderLairLayout.DEEP || layout.grand);
        nbt.setBoolean("VaultLayout", layout.grand);
        nbt.setBoolean("CocoonVaultLayout", layout == SpiderLairLayout.COCOON_VAULT);
        nbt.setTag("CocoonPassage", cocoonRoom.write());
        nbt.setLong("LastPortalCheck", lastPortalCheck);
        nbt.setLong("AutomaticEntranceUntil", automaticEntranceUntil);
        if (queen != null) nbt.setUniqueId("ArenaQueen", queen);
        nbt.setBoolean("ArenaQueenDefeated", queenDefeated);
        nbt.setBoolean("ArenaGateInstalled", arenaGateInstalled);
        nbt.setInteger("WavesStarted", wavesStarted);
        nbt.setInteger("StitchWave", stitchWave);
        nbt.setInteger("CeilingWave", ceilingWave);
        nbt.setInteger("RoomChests", chestsInstalled);
        nbt.setInteger("RoomBonusLoot", bonusChests);
        nbt.setInteger("RoomEnhancedLoot", enhancedChests);
        nbt.setInteger("LairRemainsFixtures", lightingInstalled);
        nbt.setInteger("LairLootCocoons", lootCocoonsPlaced);
        nbt.setInteger("LairBroodCocoons", broodCocoonsPlaced);
        nbt.setInteger("LairSideChests", chestsMoved);
        nbt.setInteger("LairSideDecor", sideDecorInstalled);
        nbt.setInteger("RetiredFixturesPending", retiredFixturesPending);
        nbt.setInteger("RetiredFixturesVersion", 2);
        if (corridorIgnited >= 0) nbt.setLong("CorridorIgnited", corridorIgnited);
        if (arenaIgnited >= 0) nbt.setLong("ArenaIgnited", arenaIgnited);
        nbt.setInteger("CorridorTorchStep", corridorTorchStep);
        nbt.setInteger("ArenaTorchStep", arenaTorchStep);
        NBTTagList placed = new NBTTagList();
        for (long pos : playerBlocks) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setLong("Pos", pos);
            placed.appendTag(entry);
        }
        nbt.setTag("LairPlayerBlocks", placed);
        if (leftAt >= 0) nbt.setLong("LastExpeditionExit", leftAt);
        for (int i = 0; i < ROOM_TAGS.length; i++) nbt.setTag(ROOM_TAGS[i], writeRoom(occupants.get(i)));
        return nbt;
    }

    private static void readRoom(NBTTagList list, Set<UUID> occupants) {
        occupants.clear();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            if (entry.hasUniqueId("Mob")) occupants.add(entry.getUniqueId("Mob"));
        }
    }

    private static NBTTagList writeRoom(Set<UUID> occupants) {
        NBTTagList list = new NBTTagList();
        for (UUID id : occupants) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setUniqueId("Mob", id);
            list.appendTag(entry);
        }
        return list;
    }
}
