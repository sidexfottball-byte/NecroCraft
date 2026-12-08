package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.Vec3d;

/** /necro_igris: calls Igris as an opponent in front of the player, for trying out the fight. */
final class IgrisCommand extends CommandBase {
    @Override public String getName() { return "necro_igris"; }

    @Override public String getUsage(ICommandSender sender) { return "/necro_igris"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        EntityIgris igris = (EntityIgris) GateDungeon.boss(player.world, GateRules.COUNT - 1);
        Vec3d ahead = Vec3d.fromPitchYaw(0, player.rotationYaw);
        igris.setLocationAndAngles(player.posX + ahead.x * 6, player.posY, player.posZ + ahead.z * 6, player.rotationYaw + 180, 0);
        igris.enablePersistence();
        player.world.spawnEntity(igris);
    }
}
