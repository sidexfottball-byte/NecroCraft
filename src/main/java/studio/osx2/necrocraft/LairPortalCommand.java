package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;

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
        if (args.length != 0 && args.length != 1 && args.length != 3) throw new CommandException(getUsage(sender));
        Entity entity = sender.getCommandSenderEntity();
        EntityPlayerMP player = entity instanceof EntityPlayerMP ? (EntityPlayerMP) entity : getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        EnumFacing forward = player.getHorizontalFacing();
        BlockPos base = findPortalBase(world, player, forward);
        if (base == null) throw new CommandException(TEXT + "space");

        if (args.length == 1) {
            LairPortalKind kind = LairPortalKind.byId(args[0]);
            if (!kind.id.equals(args[0])) throw new CommandException(getUsage(sender));
            if (kind == LairPortalKind.NECROMANCER) {
                if (!AutomaticLairPortals.open(world,player,base,forward,kind)) throw new CommandException(TEXT+"failed");
                return;
            }
            NaturalLairRoutes.Route route = LairPortals.portalRoute(world, player, kind);
            if (route == null) throw new CommandException(TEXT + "missing", new TextComponentTranslation(kind.nameKey()), kind.id);
            if (LairPortals.spawnLinked(world, player, base, forward, kind, route, LairPortals.lifetimeEnd(world)) == null) {
                throw new CommandException(TEXT + "failed");
            }
            LairPortals.announce(world, base, kind);
            return;
        }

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
            if (entrance.equals(data.entrance) && lairFacing == data.forward) {
                layout = data.layout;
            } else if (layout.expanded()) {
                if (hasArenaGate(world, entrance, lairFacing, SpiderLairLayout.COCOON_VAULT)) layout = SpiderLairLayout.COCOON_VAULT;
                else if (hasArenaGate(world, entrance, lairFacing, SpiderLairLayout.VAULT)) layout = SpiderLairLayout.VAULT;
                else if (hasArenaGate(world, entrance, lairFacing, SpiderLairLayout.DEEP)) layout = SpiderLairLayout.DEEP;
            }
        }
        EntityLairPortal portal = LairPortals.spawnManual(world, player, base, forward, entrance, lairFacing);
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
            BlockPos firstGate = SpiderLairLayout.at(entrance, direction, SpiderLairLayout.gateX(false), 0, layout.gates[0]);
            SpiderGateTile gate = findGate(world, firstGate, direction, false);
            if (gate != null) return gate;
        }
        return null;
    }

    private boolean hasArenaGate(WorldServer world, BlockPos entrance, EnumFacing forward, SpiderLairLayout layout) {
        return findGate(world, layout.arenaGateRoot(entrance, forward), forward, layout.grand) != null;
    }

    private SpiderGateTile findGate(WorldServer world, BlockPos root, EnumFacing forward, boolean grand) {
        // The arena can be outside the loaded area even when the first gate is nearby.
        if (!world.isBlockLoaded(root) && !LairPortals.loadExistingArea(world, root, 0)) return null;
        SpiderGateTile gate = SpiderGate.tile(world, root);
        return gate != null && gate.isMaster() && gate.forward() == forward && gate.grand() == grand ? gate : null;
    }

    private BlockPos findPortalBase(WorldServer world, EntityPlayerMP player, EnumFacing forward) {
        EntityLairPortal sample = new EntityLairPortal(world);
        Vec3d eyes = player.getPositionEyes(1);
        RayTraceResult hit = world.rayTraceBlocks(eyes, eyes.add(player.getLook(1).scale(8)), false, true, false);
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

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, LairPortalKind.commandIds()) : Collections.emptyList();
    }

}
