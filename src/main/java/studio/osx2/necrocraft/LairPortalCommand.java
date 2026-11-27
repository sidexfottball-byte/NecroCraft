package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

final class LairPortalCommand extends CommandBase {
    private static final String TEXT = "necrocraft.lair_portal.";

    @Override
    public String getName() { return "necro_portal"; }

    @Override
    public String getUsage(ICommandSender sender) { return TEXT + "usage"; }

    @Override
    public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 0 && args.length != 3) throw new CommandException(getUsage(sender));
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        EnumFacing forward = player.getHorizontalFacing();
        BlockPos base = findPortalBase(world, player, forward);
        if (base == null) throw new CommandException(TEXT + "space");

        LairEntranceData data = LairEntranceData.get(world);
        BlockPos entrance = args.length == 3 ? parseBlockPos(sender, args, 0, false) : data.entrance;
        EnumFacing lairFacing = data.forward;
        SpiderLairLayout layout = data.layout;
        if (args.length == 3) {
            SpiderGateTile gate = findFirstGate(world, entrance, SpiderLairLayout.EXPANDED);
            layout = gate == null ? SpiderLairLayout.LEGACY : SpiderLairLayout.EXPANDED;
            if (gate == null) gate = findFirstGate(world, entrance, layout);
            if (gate == null) throw new CommandException(TEXT + "old_lair");
            lairFacing = gate.forward();
            if (layout.expanded()) {
                BlockPos deepGate = SpiderLairLayout.at(entrance, lairFacing, -2, 0, SpiderLairLayout.DEEP.arena.start);
                SpiderGateTile deep = SpiderGate.tile(world, deepGate);
                if (deep != null && deep.isMaster() && deep.forward() == lairFacing) layout = SpiderLairLayout.DEEP;
                if (entrance.equals(data.entrance) && lairFacing == data.forward) layout = data.layout;
            }
        }
        EntityLairPortal portal = LairPortals.spawn(world, player, base, forward, entrance, lairFacing, false, 0, 0);
        if (portal == null) throw new CommandException(TEXT + "failed");
        LairPortals.announce(world, base);
        if (!portal.linked()) {
            player.sendMessage(new TextComponentTranslation(TEXT + (entrance == null ? "unlinked" : "lair_space")));
        } else if (args.length == 3) {
            data.record(entrance, lairFacing, layout);
        }
    }

    private SpiderGateTile findFirstGate(WorldServer world, BlockPos entrance, SpiderLairLayout layout) {
        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            BlockPos firstGate = SpiderLairLayout.at(entrance, direction, -2, 0, layout.gates[0]);
            if (!world.isBlockLoaded(firstGate)) continue;
            SpiderGateTile gate = SpiderGate.tile(world, firstGate);
            if (gate != null && gate.isMaster() && gate.forward() == direction) return gate;
        }
        return null;
    }

    private BlockPos findPortalBase(WorldServer world, EntityPlayerMP player, EnumFacing forward) {
        EntityLairPortal sample = new EntityLairPortal(world);
        RayTraceResult hit = player.rayTrace(8, 1);
        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK && hit.sideHit == EnumFacing.UP) {
            BlockPos aimed = hit.getBlockPos().up();
            sample.prepare(aimed, forward, null, forward);
            if (LairPortals.space(world, sample)) return aimed;
        }
        for (int distance = 3; distance <= 6; distance++) {
            BlockPos base = player.getPosition().offset(forward, distance);
            sample.prepare(base, forward, null, forward);
            if (LairPortals.space(world, sample)) return base;
        }
        return null;
    }

}
