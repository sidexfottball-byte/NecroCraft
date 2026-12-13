package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;

/** /necro_goblins camp: builds a goblin camp ahead of the player, with its tribe. For trying things out. */
final class GoblinCommand extends CommandBase {
    @Override public String getName() { return "necro_goblins"; }

    @Override public String getUsage(ICommandSender sender) { return "/necro_goblins find|go|village|camp|small|pit|mine|outpost|market|caught|bait|tower|passage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    private static final int STEP = 48, REACH = 6000;

    /** Nearest goblin wilds: square rings around the player, sampled from the biome map (no chunks are loaded). */
    /** The nearest point of the ravine grid that holds a hamlet or has room for one, ring by ring outwards. */
    static BlockPos findVillage(World world, BlockPos from) { return findVillage(world, from, 0); }

    /** As above, skipping the hamlets closer than {@code skip} blocks: the one the player stands in, for a map drawn there. */
    static BlockPos findVillage(World world, BlockPos from, int skip) {
        int gx = Math.floorDiv(from.getX() + GoblinRavine.GRID / 2, GoblinRavine.GRID);
        int gz = Math.floorDiv(from.getZ() - GoblinRavine.ANCHOR_Z + GoblinRavine.GRID / 2, GoblinRavine.GRID);
        Biome wanted = GoblinWilds.biome();
        for (int ring = 0; ring * GoblinRavine.GRID <= REACH; ring++) {
            BlockPos best = null;
            double bestDist = Double.MAX_VALUE;
            for (int i = -ring; i <= ring; i++) for (int j = -ring; j <= ring; j++) {
                if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
                int x = (gx + i) * GoblinRavine.GRID, z = GoblinRavine.ANCHOR_Z + (gz + j) * GoblinRavine.GRID;
                double d = (x - from.getX()) * (double) (x - from.getX()) + (z - from.getZ()) * (double) (z - from.getZ());
                if (d >= bestDist || d < (double) skip * skip || world.getBiomeProvider().getBiome(new BlockPos(x, 0, z), null) != wanted) continue;
                if (GoblinCliffHamlet.built(world, x, z) || GoblinCliffHamlet.fits(world, x, z)) { bestDist = d; best = new BlockPos(x, 0, z); }
            }
            if (best != null) return best;
        }
        return null;
    }

    static BlockPos findBiome(World world, BlockPos from) {
        Biome wanted = GoblinWilds.biome();
        BiomeProvider provider = world.getBiomeProvider();
        for (int ring = 0; ring * STEP <= REACH; ring++) {
            int r = ring * STEP;
            BlockPos best = null;
            double bestDist = Double.MAX_VALUE;
            for (int i = -ring; i <= ring; i++) {
                for (int side = 0; side < 4; side++) {
                    if (ring == 0 && side > 0) break;
                    int dx = side < 2 ? i * STEP : (side == 2 ? r : -r), dz = side < 2 ? (side == 0 ? r : -r) : i * STEP;
                    int x = from.getX() + dx, z = from.getZ() + dz;
                    if (provider.getBiome(new BlockPos(x, 0, z), null) == wanted) {
                        double d = dx * (double) dx + dz * (double) dz;
                        if (d < bestDist) { bestDist = d; best = new BlockPos(x, 0, z); }
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = sender.getCommandSenderEntity() instanceof EntityPlayerMP ? (EntityPlayerMP) sender.getCommandSenderEntity() : getCommandSenderAsPlayer(sender);
        // as if a goblin sent to rob the tribe had just been taken
        if (args.length == 1 && args[0].equals("caught")) {
            Desertion.caught(player);
            return;
        }
        if (args.length == 1 && (args[0].equals("find") || args[0].equals("go"))) {
            BlockPos found = findBiome(player.world, player.getPosition());
            if (found == null) {
                sender.sendMessage(new TextComponentTranslation("necrocraft.goblin.find_none"));
                return;
            }
            int dist = (int) Math.sqrt(found.distanceSq(player.posX, found.getY(), player.posZ));
            if (args[0].equals("find")) {
                sender.sendMessage(new TextComponentTranslation("necrocraft.goblin.find", found.getX(), found.getZ(), dist));
                return;
            }
            player.world.getChunkFromChunkCoords(found.getX() >> 4, found.getZ() >> 4); // makes the chunk exist so the surface is known
            int y = GoblinCamp.floor(player.world, found.getX(), found.getZ()) + 1;
            player.dismountRidingEntity();
            player.setPositionAndUpdate(found.getX() + .5, y, found.getZ() + .5);
            player.fallDistance = 0;
            sender.sendMessage(new TextComponentTranslation("necrocraft.goblin.go", found.getX(), y, found.getZ()));
            return;
        }
        if (args.length == 1 && args[0].equals("village")) {
            BlockPos center = findVillage(player.world, player.getPosition());
            if (center == null) {
                sender.sendMessage(new TextComponentTranslation("necrocraft.goblin.village_none"));
                return;
            }
            boolean built = GoblinCliffHamlet.built(player.world, center.getX(), center.getZ());
            // Down the ravine floor, 70 blocks along the trench: near enough for the hamlet to rise, outside the ground it is built on.
            int x = center.getX(), z = center.getZ() + 70;
            player.world.getChunkFromChunkCoords(x >> 4, z >> 4);
            int y = GoblinCamp.floor(player.world, x, z) + 1;
            player.dismountRidingEntity();
            player.connection.setPlayerLocation(x + .5, y, z + .5, 180, 10);
            player.fallDistance = 0;
            GoblinCliffHamlet.propose(player.world, center.getX(), center.getZ());
            sender.sendMessage(new TextComponentTranslation(built ? "necrocraft.goblin.village_built" : "necrocraft.goblin.village_new", center.getX(), center.getZ()));
            return;
        }
        if (args.length == 1 && args[0].equals("id")) {
            sender.sendMessage(new net.minecraft.util.text.TextComponentString("biome id " + net.minecraft.world.biome.Biome.getIdForBiome(GoblinWilds.biome())
                    + ", here: " + player.world.getBiome(player.getPosition()).getRegistryName()));
            return;
        }
        // the trappers' works, put up at once ahead of the player
        int work = args.length == 1 ? java.util.Arrays.asList(GoblinTrapWorks.KINDS).indexOf(args[0]) : -1;
        if (work >= 0) {
            double facing = Math.toRadians(player.rotationYaw);
            BlockPos at = new BlockPos(Math.floor(player.posX - Math.sin(facing) * 8), 0, Math.floor(player.posZ + Math.cos(facing) * 8));
            BlockPos ground = new BlockPos(at.getX(), GoblinCamp.floor(player.world, at.getX(), at.getZ()), at.getZ());
            for (Runnable step : GoblinTrapWorks.plan(player.world, ground, work, player.getRNG())) step.run();
            return;
        }
        if (args.length == 1 && (args[0].equals("small") || args[0].equals("pit") || args[0].equals("mine") || args[0].equals("outpost") || args[0].equals("market"))) {
            double look = Math.toRadians(player.rotationYaw);
            BlockPos at = new BlockPos(Math.floor(player.posX - Math.sin(look) * 14), 0, Math.floor(player.posZ + Math.cos(look) * 14));
            GoblinSites.build(player.world, new BlockPos(at.getX(), GoblinCamp.floor(player.world, at.getX(), at.getZ()), at.getZ()), args[0], player.getRNG());
            return;
        }
        double yaw = Math.toRadians(player.rotationYaw);
        int x = (int) Math.floor(player.posX - Math.sin(yaw) * 34), z = (int) Math.floor(player.posZ + Math.cos(yaw) * 34);
        BlockPos site = GoblinCamp.site(player.world, x, z);
        if (site == null) {
            sender.sendMessage(new TextComponentTranslation("necrocraft.goblin.no_site"));
            return;
        }
        GoblinCamp.build(player.world, site, player.getRNG(), true);
        sender.sendMessage(new TextComponentTranslation("necrocraft.goblin.camp", site.getX(), site.getY(), site.getZ()));
    }
}
