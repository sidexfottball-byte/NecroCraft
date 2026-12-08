package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

/** Operator command: hands out a penalty at once, or lifts them all, so that each can be tried. */
final class PenaltyCommand extends CommandBase {
    @Override public String getName() { return "necro_penalty"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.penalty.usage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "debt", "hunter", "zone", "clear", "stalk", "grab", "inhale", "slam", "spit", "swallow") : new ArrayList<>();
    }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || args.length != 1) throw new WrongUsageException(getUsage(sender));
        switch (args[0]) {
            case "debt": PenaltySystem.apply(player, progress.system, 1); break;
            case "hunter": PenaltySystem.apply(player, progress.system, 2); break;
            case "zone": PenaltySystem.apply(player, progress.system, 3); break;
            case "clear": PenaltySystem.clear(player, progress.system); break;
            // For trying the worm's movements one at a time, while already in the zone.
            case "stalk": worm(player, EntitySandWorm.STALK); break;
            case "grab": worm(player, EntitySandWorm.GRAB); break;
            case "inhale": worm(player, EntitySandWorm.INHALE); break;
            case "slam": worm(player, EntitySandWorm.SLAM); break;
            case "spit": worm(player, EntitySandWorm.SPIT); break;
            case "swallow": PenaltyZone.swallow(player); break;
            default: throw new WrongUsageException(getUsage(sender));
        }
        BestiaryProgressNetwork.sendProgress(player);
    }

    private static void worm(EntityPlayerMP player, int attack) throws CommandException {
        if (!PenaltyZone.command(player, attack)) throw new CommandException("necrocraft.penalty.no_worm");
    }
}
