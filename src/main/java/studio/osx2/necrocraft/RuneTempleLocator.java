package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;

/**
 * Finds the nearest rune temple of the player's own world without generating anything: built ones from the ledger,
 * planned ones from the seed. Used by the map at the cartography table and by the /necro_rune_temple test command.
 */
final class RuneTempleLocator {
    static final int RINGS = 4;
    private static final int CELL = RuneTemplePlacement.SIZE * 16;

    private RuneTempleLocator() {}

    static final class Target {
        final BlockPos pos;
        final int meta;
        final String state;
        final boolean fresh;
        /** The temple's north-west corner (y 0 until it is built) and the open ground south of its gate, y 0. */
        final BlockPos origin, approach;
        Target(BlockPos pos, int meta, String state, boolean fresh, BlockPos origin, BlockPos approach) {
            this.pos = pos; this.meta = meta; this.state = state; this.fresh = fresh; this.origin = origin; this.approach = approach;
        }
    }

    /**
     * @param known bit mask of rune kinds the player already has (their temples are skipped while an unknown one exists)
     * @param only  a single rune kind, or -1 for any
     */
    @Nullable static Target nearest(WorldServer w, BlockPos from, int known, int only) {
        Target best = find(w, from, known, only, true);
        return best != null ? best : find(w, from, known, only, false);
    }

    private static Target find(WorldServer w, BlockPos from, int known, int only, boolean skipKnown) {
        RuneTempleIndex index = RuneTempleIndex.get(w);
        int cellX0 = Math.floorDiv(from.getX(), CELL), cellZ0 = Math.floorDiv(from.getZ(), CELL);
        Target best = null;
        double nearest = Double.MAX_VALUE;
        for (int dx = -RINGS; dx <= RINGS; dx++) {
            for (int dz = -RINGS; dz <= RINGS; dz++) {
                int cellX = cellX0 + dx, cellZ = cellZ0 + dz;
                List<RuneTemplePlacement.Candidate> zone = RuneShrineGenerator.zone(w, cellX, cellZ);
                if (zone.isEmpty()) continue;
                int meta = zone.get(0).meta;
                if (RuneItem.decommissioned(meta) || !RuneItem.active(meta)) continue;
                if (only >= 0 && meta != only) continue;
                if (skipKnown && (known & (1 << meta)) != 0) continue;
                Target t = describe(w, index, zone, meta, cellX, cellZ);
                if (t == null) continue;
                double dist = t.pos.distanceSq(from);
                if (dist < nearest) { nearest = dist; best = t; }
            }
        }
        return best;
    }

    @Nullable private static Target describe(WorldServer w, RuneTempleIndex index, List<RuneTemplePlacement.Candidate> zone,
                                              int meta, int cellX, int cellZ) {
        int span = RuneTempleBigBuilder.SPAN, side = span >> 4;
        if (index.occupiedCell(cellX, cellZ)) {
            RuneTempleIndex.Site site = index.wideSite(cellX, cellZ);
            if (site == null || !TavernRumors.available(w, site)) return null;
            return new Target(site.at(site.plan().entry), site.meta, "built", false, site.origin,
                    new BlockPos(site.origin.getX() + site.plan().entry.getX(), 0, site.origin.getZ() + span + 5));
        }
        RuneTempleIndex.WideBuild work = index.buildingInCell(cellX, cellZ);
        if (work != null) {
            RuneTempleArchitecture.Plan plan = RuneShrineGenerator.constructionPlan(work.meta, work.decoration);
            int entryX = plan == null ? span / 2 : plan.entry.getX();
            return new Target(work.origin.add(span / 2, 0, span / 2), meta, "building", false, work.origin,
                    new BlockPos(work.origin.getX() + entryX, 0, work.origin.getZ() + span + 5));
        }
        // The first spot of the ranked list that the builder has not refused and that is not already old ground.
        ChunkProviderServer provider = w.getChunkProvider() instanceof ChunkProviderServer ? (ChunkProviderServer) w.getChunkProvider() : null;
        int looked = 0;
        for (RuneTemplePlacement.Candidate c : zone) {
            if (index.rejected(c.cx, c.cz)) continue;
            if (provider != null && !index.footprintFresh(c.cx, c.cz)
                    && (provider.isChunkGeneratedAt(c.cx, c.cz) || provider.isChunkGeneratedAt(c.cx + side - 1, c.cz + side - 1))) {
                if (++looked >= 12) return null; // chunks generated before the temples existed never get one
                continue;
            }
            RuneTempleArchitecture.Plan plan = RuneShrineGenerator.constructionPlan(meta,
                    meta == 8 ? RuneTempleIndex.WideBuild.GOTHIC_FLAME : RuneTempleIndex.WideBuild.CLASSIC);
            int entryX = plan == null ? span / 2 : plan.entry.getX();
            return new Target(new BlockPos(c.cx * 16 + span / 2, 64, c.cz * 16 + span / 2), meta, "planned", true,
                    new BlockPos(c.cx * 16, 0, c.cz * 16), new BlockPos(c.cx * 16 + entryX, 0, c.cz * 16 + span + 5));
        }
        return null;
    }

    /** The temple of one cell as it stands now (built, going up, or still to be placed), or null when nothing is left to go to. */
    @Nullable static Target forCell(WorldServer w, int cellX, int cellZ) {
        List<RuneTemplePlacement.Candidate> zone = RuneShrineGenerator.zone(w, cellX, cellZ);
        if (zone.isEmpty()) return null;
        int meta = zone.get(0).meta;
        if (RuneItem.decommissioned(meta) || !RuneItem.active(meta)) return null;
        return describe(w, RuneTempleIndex.get(w), zone, meta, cellX, cellZ);
    }

    /** True when a map could be drawn from here. Cheap: nothing is generated and no map is created. */
    static boolean available(WorldServer w, EntityPlayerMP player, BlockPos from) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        int known = progress == null ? 0 : TavernRumors.knownRunes(player, progress);
        return nearest(w, from, known, -1) != null;
    }

    /** A map of the nearest temple, or empty when nothing is in reach. */
    static ItemStack makeMap(WorldServer w, EntityPlayerMP player, BlockPos from) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        int known = progress == null ? 0 : TavernRumors.knownRunes(player, progress);
        Target t = nearest(w, from, known, -1);
        if (t == null) return ItemStack.EMPTY;
        // The map is drawn around the nearest temple; the whole list, one temple of every rune, is written on it.
        net.minecraft.nbt.NBTTagList runes = new net.minecraft.nbt.NBTTagList();
        for (int kind : TemplePortals.KINDS) {
            Target k = nearest(w, from, 0, kind);
            if (k == null) continue;
            net.minecraft.nbt.NBTTagCompound e = new net.minecraft.nbt.NBTTagCompound();
            e.setInteger("Meta", k.meta);
            e.setInteger("CellX", RuneTemplePlacement.cellForChunk(k.pos.getX() >> 4));
            e.setInteger("CellZ", RuneTemplePlacement.cellForChunk(k.pos.getZ() >> 4));
            runes.appendTag(e);
        }
        ItemStack map = ItemMap.setupNewMap(w, t.pos.getX(), t.pos.getZ(), (byte) 2, true, true);
        ItemMap.renderBiomePreviewMap(w, map);
        MapData.addTargetDecoration(map, t.pos, "necrocraft_rune_temple", MapDecoration.Type.TARGET_X);
        map.setTranslatableName("necrocraft.rune_map.name");
        // What the map leads to: the cells of the temples. The rune stone reads them when the map is used on it.
        net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
        tag.setTag("Runes", runes);
        map.setTagInfo(TemplePortals.TAG, tag);
        return map;
    }

    // ------------------------------------------------------------------------------------------------ test command

    static final class Command extends CommandBase {
        @Override public String getName() { return "necro_rune_temple"; }

        @Override public String getUsage(ICommandSender sender) { return "/necro_rune_temple locate|go [blood|thunder|frost|flame|thorns|shadow]"; }

        @Override public int getRequiredPermissionLevel() { return 2; }

        @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
            if (args.length == 1) return getListOfStringsMatchingLastWord(args, "locate", "go");
            if (args.length == 2) return getListOfStringsMatchingLastWord(args, "blood", "thunder", "frost", "flame", "thorns", "shadow");
            return new ArrayList<>();
        }

        @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
            if (args.length < 1 || args.length > 2 || !(args[0].equals("locate") || args[0].equals("go")))
                throw new CommandException("commands.generic.usage", getUsage(sender));
            // From the console "locate" measures from the world spawn, which is how the server tests run it.
            EntityPlayerMP player = sender instanceof EntityPlayerMP || args[0].equals("go") ? getCommandSenderAsPlayer(sender) : null;
            if (player != null && player.dimension != 0) throw new CommandException("necrocraft.rune_temple.dimension");
            int only = -1;
            if (args.length == 2) {
                for (int i = 0; i < RuneItem.KINDS.length; i++) if (RuneItem.KINDS[i].equals(args[1])) only = i;
                if (only < 0 || RuneItem.decommissioned(only) || !RuneItem.active(only)
                        || only != 4 && only != 6 && only != 7 && only != 8 && only != 9 && only != 15)
                    throw new CommandException("necrocraft.rune_temple.kind");
            }
            WorldServer w = player != null ? player.getServerWorld() : server.getWorld(0);
            BlockPos here = player != null ? player.getPosition() : w.getSpawnPoint();
            Target t = nearest(w, here, 0, only);
            if (t == null) throw new CommandException("necrocraft.rune_temple.none");
            String name = RuneItem.KINDS[t.meta];
            int blocks = (int) Math.sqrt(t.pos.distanceSq(here));
            sender.sendMessage(new TextComponentString(name + " (" + t.state + "): x=" + t.pos.getX() + " z=" + t.pos.getZ()
                    + ", " + blocks + " blocks"));
            if (args[0].equals("locate")) return;
            if (t.state.equals("planned")) {
                // Pretend every chunk of the footprint has been seen once, so building starts as soon as the area is ready.
                RuneTempleIndex.get(w).force((t.pos.getX() - RuneTempleBigBuilder.SPAN / 2) >> 4, (t.pos.getZ() - RuneTempleBigBuilder.SPAN / 2) >> 4, t.meta);
            }
            int x = t.pos.getX(), z = t.pos.getZ() + RuneTempleBigBuilder.SPAN / 2 + 14;
            int y = Math.max(5, w.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z)).getY() + 1);
            player.connection.setPlayerLocation(x + .5, y, z + .5, 180F, 0F);
            sender.sendMessage(new TextComponentString("Teleported to the south approach. The temple builds itself in a few seconds "
                    + "if its chunks are new; in an old explored area it may refuse."));
        }
    }
}
