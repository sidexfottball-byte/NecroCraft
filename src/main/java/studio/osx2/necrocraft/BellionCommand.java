package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.Vec3d;

/** /necro_bellion: calls Bellion as an opponent in front of the player; /necro_bellion gate opens the way to his hall. */
final class BellionCommand extends CommandBase {
    @Override public String getName() { return "necro_bellion"; }

    @Override public String getUsage(ICommandSender sender) { return "/necro_bellion [gate]"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        if (args.length > 0 && args[0].equalsIgnoreCase("gate")) {
            ShadowMonarch.challenge(player, true);
            return;
        }
        EntityBellion bellion = GateDungeon.bellion(player.world);
        Vec3d ahead = Vec3d.fromPitchYaw(0, player.rotationYaw);
        bellion.setLocationAndAngles(player.posX + ahead.x * 8, player.posY, player.posZ + ahead.z * 8, player.rotationYaw + 180, 0);
        bellion.enablePersistence();
        player.world.spawnEntity(bellion);
    }
}