package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

/** /necro_goblins camp: builds a goblin camp ahead of the player, with its tribe. For trying things out. */
final class GoblinCommand extends CommandBase {
    @Override public String getName() { return "necro_goblins"; }

    @Override public String getUsage(ICommandSender sender) { return "/necro_goblins camp|caught"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        // as if a goblin sent to rob the tribe had just been taken
        if (args.length == 1 && args[0].equals("caught")) {
            Desertion.caught(player);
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
