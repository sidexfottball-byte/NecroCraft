package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** /necro_tavern: builds the Copper Mug 30 blocks in front of the player, to look at it without searching the world. */
final class TavernCommand extends CommandBase {
    @Override public String getName() { return "necro_tavern"; }

    @Override public String getUsage(ICommandSender sender) { return "/necro_tavern [raid]"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 1 && args[0].equals("raid")) {
            WorldServer world = sender.getCommandSenderEntity() != null ? (WorldServer) sender.getCommandSenderEntity().world : server.getWorld(0);
            BlockPos from = sender.getCommandSenderEntity() != null ? sender.getCommandSenderEntity().getPosition() : world.getSpawnPoint();
            sender.sendMessage(new net.minecraft.util.text.TextComponentString(TavernRaid.force(world, from) ? "Raid called" : "No tavern in 120 blocks that can be raided"));
            return;
        }
        if (args.length == 1 && args[0].equals("light")) {
            // measures the block light on the floor of the hall built at the spawn (or ahead of the player)
            WorldServer world = server.getWorld(0);
            BlockPos o = world.getSpawnPoint();
            if (sender.getCommandSenderEntity() instanceof EntityPlayerMP) {
                EntityPlayerMP p = (EntityPlayerMP) sender.getCommandSenderEntity();
                Vec3d ahead = Vec3d.fromPitchYaw(0, p.rotationYaw);
                o = new BlockPos(p.posX + ahead.x * 30, p.posY, p.posZ + ahead.z * 30);
                world = (WorldServer) p.world;
            }
            int cells = 0, dark = 0, min = 15, sum = 0;
            for (int x = -17; x <= 17; x++) for (int z = -9; z <= 9; z++) for (int level = 0; level < 2; level++) {
                BlockPos at = o.add(x, level == 0 ? 1 : 6, z);
                if (!world.isAirBlock(at) || !world.getBlockState(at.down()).isTopSolid()) continue;
                int light = world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, at);
                cells++; sum += light; min = Math.min(min, light);
                if (light < 8) {
                    dark++;
                    if (dark <= 14) sender.sendMessage(new net.minecraft.util.text.TextComponentString("dark " + x + " " + (level == 0 ? 1 : 6) + " " + z + " = " + light));
                }
            }
            sender.sendMessage(new net.minecraft.util.text.TextComponentString("Hall floor cells " + cells + ", darkest " + min + ", average " + (cells == 0 ? 0 : sum / cells) + ", below 8: " + dark));
            return;
        }
        // From the console there is no player: build at the world spawn.
        if (!(sender.getCommandSenderEntity() instanceof EntityPlayerMP)) {
            WorldServer world = server.getWorld(0);
            BlockPos spawn = world.getSpawnPoint();
            NaturalTavern.buildAt(world, spawn);
            sender.sendMessage(new net.minecraft.util.text.TextComponentString("Tavern built at spawn"));
            return;
        }
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        Vec3d ahead = Vec3d.fromPitchYaw(0, player.rotationYaw);
        BlockPos at = new BlockPos(player.posX + ahead.x * 30, player.posY, player.posZ + ahead.z * 30);
        NaturalTavern.buildAt((WorldServer) player.world, at);
        player.sendMessage(new net.minecraft.util.text.TextComponentString("Таверна построена: " + at.getX() + " " + at.getY() + " " + at.getZ()));
    }
}
