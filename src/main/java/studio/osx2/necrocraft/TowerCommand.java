package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** Operator command: marks a Necromancer tower site twelve blocks ahead; the tower rises while you stand near. */
final class TowerCommand extends CommandBase {
    @Override public String getName() { return "necro_tower"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.tower.usage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        if (world.provider.getDimension() != 0) throw new CommandException("necrocraft.nest.overworld");
        BlockPos target = player.getPosition().offset(player.getHorizontalFacing(), 14);
        if (!NecromancerTower.site(world, target, world.rand, true)) throw new CommandException("necrocraft.tower.failed");
        sender.sendMessage(new TextComponentTranslation("necrocraft.tower.marked"));
    }
}