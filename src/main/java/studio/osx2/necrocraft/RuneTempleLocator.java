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
        Target(BlockPos pos, int meta, String state, boolean fresh) { this.pos = pos; this.meta = meta; this.state = state; this.fresh = fresh; }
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
                RuneTemplePlacement.Candidate c = RuneShrineGenerator.candidate(w, cellX, cellZ);
                if (c == null || RuneItem.decommissioned(c.meta) || !RuneItem.active(c.meta)) continue;
                if (only >= 0 && c.meta != only) continue;
                if (skipKnown && (known & (1 << c.meta)) != 0) continue;
                Target t = describe(w, index, c, cellX, cellZ);
                if (t == null) continue;
                double dist = t.pos.distanceSq(from);
                if (dist < nearest) { nearest = dist; best = t; }
            }
        }
        return best;
    }

    @Nullable private static Target describe(WorldServer w, RuneTempleIndex index, RuneTemplePlacement.Candidate c, int cellX, int cellZ) {
        int span = RuneTempleBigBuilder.SPAN, side = span >> 4;
        BlockPos middle = new BlockPos(c.cx * 16 + span / 2, 64, c.cz * 16 + span / 2);
        if (index.occupiedCell(cellX, cellZ)) {
            RuneTempleIndex.Site site = index.wideSite(cellX, cellZ);
            if (site == null || !TavernRumors.available(w, site)) return null;
            return new Target(site.at(site.plan().entry), c.meta, "built", false);
        }
        if (index.buildAt(c.cx, c.cz) != null) return new Target(middle, c.meta, "building", false);
        if (index.surveyed(c.cx, c.cz) < 0) return null; // the terrain or an old structure refused it
        boolean old = false;
        if (w.getChunkProvider() instanceof ChunkProviderServer) {
            ChunkProviderServer provider = (ChunkProviderServer) w.getChunkProvider();
            old = (provider.isChunkGeneratedAt(c.cx, c.cz) || provider.isChunkGeneratedAt(c.cx + side - 1, c.cz + side - 1))
                    && index.surveyed(c.cx, c.cz) == 0;
        }
        if (old) return null; // chunks generated before the temples existed never get one
        return new Target(middle, c.meta, "planned", true);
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
        ItemStack map = ItemMap.setupNewMap(w, t.pos.getX(), t.pos.getZ(), (byte) 2, true, true);
        ItemMap.renderBiomePreviewMap(w, map);
        MapData.addTargetDecoration(map, t.pos, "necrocraft_rune_temple", MapDecoration.Type.TARGET_X);
        return map.setTranslatableName("necrocraft.rune_map.name");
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
