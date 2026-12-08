package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;

/** Operator shortcut for testing servant skills: always available, unlike the QA commands. */
final class NecroSkillsCommand extends CommandBase {
    @Override public String getName() { return "necro_skills"; }

    @Override public String getUsage(ICommandSender sender) { return "/necro_skills <max|now>  (max: every servant skill to the top rank; now: every ready skill goes off)"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 1) throw new WrongUsageException(getUsage(sender));
        NecroQaCommand.skills(sender, args[0]);
    }

    @Override public java.util.List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, net.minecraft.util.math.BlockPos pos) {
        return getListOfStringsMatchingLastWord(args, "max", "now");
    }
}