package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.PlayerNotFoundException;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class QueenDungeonCommand extends CommandBase {
    private static final String TEXT = "necrocraft.dungeon.";
    private static final List<String> SUBCOMMANDS = subcommands();

    @Override public String getName() { return "necro_dungeon"; }
    @Override public String getUsage(ICommandSender sender) { return TEXT + "usage"; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 1 && "list".equals(args[0])) {
            WorldServer world = (WorldServer) sender.getEntityWorld();
            boolean found = false;
            for (QueenDungeons.Site site : QueenDungeons.sites(world)) {
                found = true;
                sender.sendMessage(new TextComponentTranslation(TEXT + "site", new TextComponentTranslation(site.variant.nameKey()),
                        coordinates(site.entry), new TextComponentTranslation(TEXT + (site.defeated ? "cleared" : "ready"))));
            }
            if (!found) sender.sendMessage(new TextComponentTranslation(TEXT + "empty"));
            return;
        }
        boolean visiting = args.length == 2 && "visit".equals(args[0]);
        if (args.length != 1 && !visiting) throw new WrongUsageException(getUsage(sender));
        QueenVariant variant = QueenVariant.byId(args[visiting ? 1 : 0]);
        if (variant == null) throw new WrongUsageException(getUsage(sender));
        Entity entity = sender.getCommandSenderEntity();
        if (!(entity instanceof EntityPlayerMP)) throw new PlayerNotFoundException("commands.generic.player.unspecified");
        EntityPlayerMP player = (EntityPlayerMP) entity;
        WorldServer world = player.getServerWorld();
        TextComponentTranslation title = new TextComponentTranslation(variant.nameKey());
        if (visiting) {
            QueenDungeons.Site nearest = null;
            double distance = Double.POSITIVE_INFINITY;
            for (QueenDungeons.Site site : QueenDungeons.sites(world)) {
                if (site.variant != variant) continue;
                double candidate = player.getDistanceSqToCenter(site.entry);
                if (candidate < distance) {
                    distance = candidate;
                    nearest = site;
                }
            }
            if (nearest == null) throw new CommandException(TEXT + "missing", title);
            BlockPos entry = nearest.entry;
            AxisAlignedBB room = new AxisAlignedBB(entry.getX() + .2, entry.getY(), entry.getZ() + .2,
                    entry.getX() + .8, entry.getY() + 1.8, entry.getZ() + .8);
            if (!LairPortals.loadExistingArea(world, entry, 1) || !ServantAi.safeGround(world, entry)
                    || !world.getCollisionBoxes(player, room).isEmpty() || world.containsAnyLiquid(room)) {
                throw new CommandException(TEXT + "entry_blocked", coordinates(entry));
            }
            enter(player, entry);
            sender.sendMessage(new TextComponentTranslation(TEXT + "visited", title, coordinates(entry)));
            return;
        }
        QueenDungeonBuilder.Plan plan = QueenDungeonBuilder.build(player, variant);
        QueenDungeons.record(world, plan);
        enter(player, plan.entry);
        sender.sendMessage(new TextComponentTranslation(TEXT + "built", title, coordinates(plan.entry)));
    }

    private static void enter(EntityPlayerMP player, BlockPos entry) {
        player.connection.setPlayerLocation(entry.getX() + .5, entry.getY(), entry.getZ() + .5, player.rotationYaw, 0);
    }

    private static String coordinates(BlockPos pos) { return pos.getX() + " " + pos.getY() + " " + pos.getZ(); }

    private static List<String> subcommands() {
        List<String> names = new ArrayList<>(QueenVariant.ids());
        names.add("list");
        names.add("visit");
        return Collections.unmodifiableList(names);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, SUBCOMMANDS);
        if (args.length == 2 && "visit".equals(args[0])) return getListOfStringsMatchingLastWord(args, QueenVariant.ids());
        return Collections.emptyList();
    }
}
