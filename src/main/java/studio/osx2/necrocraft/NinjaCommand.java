package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** Operator command: builds a vagrant's lair beside the mineshaft corridor near the player. */
final class NinjaCommand extends CommandBase {
    @Override public String getName() { return "necro_ninja"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.ninja.usage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        if (world.provider.getDimension() != 0) throw new CommandException("necrocraft.nest.overworld");
        NestSites site = NestSites.mine(world, player.getPosition(), false, key -> false);
        if (site == null) site = NestSites.mineHere(world, player.getPosition(), player.getHorizontalFacing());
        if (site == null) throw new CommandException("necrocraft.ninja.habitat");
        if (!NinjaLair.place(world, site, world.rand, true)) throw new CommandException("necrocraft.nest.failed");
        sender.sendMessage(new TextComponentTranslation("necrocraft.ninja.built"));
    }
}