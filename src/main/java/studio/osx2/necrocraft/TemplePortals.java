package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;

/**
 * A rune temple map holds the nearest temple of every rune. Used on a rune stone it opens a list; the chosen temple costs
 * a few rune amethysts and the map, and a portal opens beside the stone while another one at the temple's gate leads back.
 * Every walk through either portal costs amethysts again, and both close after twenty minutes, so the road is paid for
 * and never free.
 */
final class TemplePortals {
    static final String TAG = "NecroRuneTemple";
    /** The kinds a temple exists for, in the order of the list. */
    static final int[] KINDS = {4, 6, 7, 8, 9, 15};
    static final int PRICE = 3, FARE = 2, MINUTES = 20;
    private static final int[] HEIGHTS = {0, 1, -1, 2, -2};

    private TemplePortals() {}

    static boolean isTempleMap(ItemStack stack) {
        return stack.getItem() == Items.FILLED_MAP && stack.hasTagCompound() && stack.getTagCompound().hasKey(TAG, 10);
    }

    /** {meta, cellX, cellZ} for every temple written on the map (an older map held just one). */
    static List<int[]> entries(ItemStack map) {
        List<int[]> out = new ArrayList<>();
        NBTTagCompound tag = map.getTagCompound().getCompoundTag(TAG);
        NBTTagList list = tag.getTagList("Runes", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound e = list.getCompoundTagAt(i);
            out.add(new int[] {e.getInteger("Meta"), e.getInteger("CellX"), e.getInteger("CellZ")});
        }
        if (out.isEmpty() && tag.hasKey("Meta")) out.add(new int[] {tag.getInteger("Meta"), tag.getInteger("CellX"), tag.getInteger("CellZ")});
        return out;
    }

    private static boolean stoneOk(EntityPlayerMP player, Entity stone) {
        return stone instanceof EntityGoblinProp && ((EntityGoblinProp) stone).kind() == EntityGoblinProp.RUNE_STONE
                && !stone.isDead && stone.getDistanceSq(player) <= 64;
    }

    /** A map was used on the stone: send the list of temples that can still be reached. */
    static void use(EntityPlayerMP player, Entity stone, ItemStack map) {
        if (!stoneOk(player, stone)) return;
        if (player.dimension != 0) { RunePortals.say(player, "overworld"); return; }
        WorldServer world = player.getServerWorld();
        List<int[]> entries = entries(map), rows = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            int[] e = entries.get(i);
            RuneTempleLocator.Target t = RuneTempleLocator.forCell(world, e[1], e[2]);
            if (t == null) continue;
            double dx = t.pos.getX() - player.posX, dz = t.pos.getZ() - player.posZ;
            rows.add(new int[] {i, e[0], 0, (int) Math.sqrt(dx * dx + dz * dz)});
        }
        if (rows.isEmpty()) { RunePortals.say(player, "temple_none"); return; }
        RunePortals.sendTempleList(player, stone.getEntityId(), rows);
    }

    /** Where a portal can stand around {@code around}: ground in front of it for the one who arrives, and room for the oval. */
    @Nullable private static BlockPos[] spot(WorldServer world, BlockPos around, EnumFacing first, int near, int far, EntityPlayerMP player) {
        EntityLairPortal sample = new EntityLairPortal(world);
        for (int dy : HEIGHTS) for (int turn = 0; turn < 4; turn++) {
            EnumFacing side = EnumFacing.getHorizontal((first.getHorizontalIndex() + turn) & 3);
            for (int distance = near; distance <= far; distance++) {
                BlockPos candidate = around.offset(side, distance).up(dy);
                sample.prepare(candidate, side, null, side);
                BlockPos arrival = candidate.offset(side.getOpposite(), 2);
                if (LairPortals.space(world, sample) && EntityLairPortal.clearLanding(world, arrival, player))
                    return new BlockPos[] {candidate, arrival, BlockPos.ORIGIN.offset(side)};
            }
        }
        return null;
    }

    /** Open ground in front of the temple's gate. A temple still to come has its chunks made now, so there is ground to land on. */
    @Nullable private static BlockPos landing(WorldServer world, RuneTempleLocator.Target target, EntityPlayerMP player,
                                              List<Chunk> opened) {
        BlockPos from = target.approach;
        ChunkProviderServer chunks = world.getChunkProvider();
        int cx = from.getX() >> 4, cz = from.getZ() >> 4;
        for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) {
            boolean had = chunks.getLoadedChunk(x, z) != null;
            Chunk chunk = target.fresh ? world.getChunkFromChunkCoords(x, z) : (had ? chunks.getLoadedChunk(x, z) : chunks.loadChunk(x, z));
            if (chunk == null) return null;
            if (!had) opened.add(chunk);
        }
        for (int r = 0; r <= 12; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            BlockPos top = world.getTopSolidOrLiquidBlock(from.add(dx, 0, dz));
            if (world.getBlockState(top.down()).getMaterial().isLiquid()) continue;
            if (EntityLairPortal.clearLanding(world, top, player)) return top;
        }
        return null;
    }

    /** The player picked entry {@code index} of the map in the hand: pay and open the portals. */
    static void open(EntityPlayerMP player, int stoneId, int index) {
        WorldServer world = player.getServerWorld();
        Entity stoneEntity = world.getEntityByID(stoneId);
        ItemStack map = player.getHeldItemMainhand();
        if (!stoneOk(player, stoneEntity) || !isTempleMap(map)) return;
        if (player.dimension != 0) { RunePortals.say(player, "overworld"); return; }
        List<int[]> entries = entries(map);
        if (index < 0 || index >= entries.size()) return;
        int[] entry = entries.get(index);
        RuneTempleLocator.Target target = RuneTempleLocator.forCell(world, entry[1], entry[2]);
        if (target == null) { RunePortals.say(player, "temple_none"); return; }
        boolean free = player.isCreative();
        if (!free && RuneAmethyst.count(player) < PRICE) { RunePortals.say(player, "poor", PRICE - RuneAmethyst.count(player)); return; }

        // Everything is found first; nothing is spent or opened unless both portals have a place.
        BlockPos[] home = spot(world, stoneEntity.getPosition(), player.getHorizontalFacing(), 3, 6, player);
        if (home == null) { RunePortals.say(player, "no_room"); return; }
        List<Chunk> opened = new ArrayList<>();
        BlockPos arrival = landing(world, target, player, opened);
        BlockPos[] gate = arrival == null ? null : spot(world, arrival, EnumFacing.SOUTH, 2, 4, player);
        if (gate == null) {
            release(world, opened);
            RunePortals.say(player, "temple_blocked");
            return;
        }
        // The one who arrives is in front of the portal, on the side of its opposite.
        EnumFacing homeSide = EnumFacing.getFacingFromVector(home[2].getX(), 0, home[2].getZ());
        EnumFacing gateSide = EnumFacing.getFacingFromVector(gate[2].getX(), 0, gate[2].getZ());
        long closes = world.getTotalWorldTime() + 20L * 60 * MINUTES;
        EntityLairPortal way = new EntityLairPortal(world);
        way.prepare(home[0], homeSide, arrival, gateSide.getOpposite());
        way.temple(1);
        way.expireAt(closes);
        EntityLairPortal back = new EntityLairPortal(world);
        back.prepare(gate[0], gateSide, home[1], homeSide.getOpposite());
        back.temple(2);
        way.rising(!target.state.equals("built"));
        back.expireAt(closes);
        if (!world.spawnEntity(way)) { release(world, opened); RunePortals.say(player, "failed"); return; }
        if (!world.spawnEntity(back)) { way.setDead(); release(world, opened); RunePortals.say(player, "failed"); return; }
        // A temple still to come rises when the first visitor stands before it: its ground counts as untouched.
        if (target.fresh) RuneTempleIndex.get(world).force(target.origin.getX() >> 4, target.origin.getZ() >> 4, target.meta);
        release(world, opened);
        if (!free) {
            RuneAmethyst.take(player, PRICE);
            map.shrink(1);
        }
        world.playSound(null, stoneEntity.getPosition(), SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, .8F, 1.4F);
        RunePortals.say(player, "temple_opened", MINUTES, FARE);
    }

    /** Chunks this deal opened go back to the disk; the portal stays in them and wakes when somebody comes. */
    private static void release(WorldServer world, List<Chunk> opened) {
        ChunkProviderServer chunks = world.getChunkProvider();
        for (Chunk chunk : opened)
            if (!world.getPlayerChunkMap().contains(chunk.x, chunk.z)) chunks.queueUnload(chunk);
    }
}