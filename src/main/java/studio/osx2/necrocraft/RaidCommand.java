package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.ArrayList;
import java.util.List;

/** /necro_raid start|stop: operator tool to test the manual goblin invasion. */
final class RaidCommand extends CommandBase {
    @Override public String getName() { return "necro_raid"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.raid.usage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "start", "stop", "star") : new ArrayList<>();
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 1) throw new CommandException("necrocraft.raid.usage");
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        net.minecraft.world.WorldServer world = server.getWorld(0);
        if ("start".equals(args[0])) {
            if (!GoblinInvasion.start(world, player)) throw new CommandException("necrocraft.raid.cannot");
        } else if ("star".equals(args[0])) {
            if (!SoulMeteor.fall(world, player)) throw new CommandException("necrocraft.raid.cannot");
        } else if ("stop".equals(args[0])) {
            GoblinInvasion.stop(world, true);
            sender.sendMessage(new TextComponentTranslation("necrocraft.raid.stopped"));
        } else throw new CommandException("necrocraft.raid.usage");
    }
}