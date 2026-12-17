package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;

/** Operator command: opens a gate of a chosen rank in front of the player, or breaks the nearest one at once. */
final class GateCommand extends CommandBase {
    @Override public String getName() { return "necro_gate"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.gate.usage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "E", "D", "C", "B", "A", "S", "elf", "red", "break", "trial") : new ArrayList<>();
    }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        boolean red = args.length > 0 && args[args.length - 1].equalsIgnoreCase("red");
        if (red) args = args.length == 1 ? new String[]{"C"} : Arrays.copyOf(args, args.length - 1);
        if (args.length != 1 || player.dimension != 0) throw new WrongUsageException(getUsage(sender));
        boolean elf = args[0].equalsIgnoreCase("elf");
        if (elf) args = new String[]{"S"};
        if (args[0].equalsIgnoreCase("trial")) {
            ShadowMonarch.begin(player, true);
            return;
        }
        if (args[0].equalsIgnoreCase("break")) {
            GateData.Gate nearest = null;
            for (GateData.Gate gate : GateData.get(server.getWorld(0)).gates.values())
                if (!gate.cleared && (nearest == null || gate.pos.distanceSq(player.getPosition()) < nearest.pos.distanceSq(player.getPosition())))
                    nearest = gate;
            if (nearest == null) player.sendMessage(new TextComponentTranslation("necrocraft.gate.none"));
            else nearest.deadline = 0;
            return;
        }
        int rank = Arrays.asList(GateRules.LETTERS).indexOf(args[0].toUpperCase(java.util.Locale.ROOT));
        if (rank < 0) throw new WrongUsageException(getUsage(sender));
        Vec3d look = player.getLookVec();
        double length = Math.max(.01, Math.sqrt(look.x * look.x + look.z * look.z));
        BlockPos pos = GateSystem.ground(player.getServerWorld(), (int) Math.floor(player.posX + look.x / length * 7),
                (int) Math.floor(player.posZ + look.z / length * 7), (int) player.posY);
        if (pos == null) player.sendMessage(new TextComponentTranslation("necrocraft.gate.no_ground"));
        else {
            GateData.Gate opened = GateSystem.open(player.getServerWorld(), pos, rank);
            opened.red = red;
            opened.elven = elf;
            GateData.get(server.getWorld(0)).markDirty();
        }
    }
}
