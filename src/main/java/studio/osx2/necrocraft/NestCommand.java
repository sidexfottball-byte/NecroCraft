package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** Operator command: builds one spider nest a few blocks in front of the player, for testing. */
final class NestCommand extends CommandBase {
    @Override public String getName() { return "necro_nest"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.nest.usage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        if (world.provider.getDimension() != 0) throw new CommandException("necrocraft.nest.overworld");
        BlockPos target = player.getPosition().offset(player.getHorizontalFacing(), 8);
        if (!SpiderNests.place(world, target, world.rand, true)) throw new CommandException("necrocraft.nest.failed");
        sender.sendMessage(new TextComponentTranslation("necrocraft.nest.built"));
    }
}
