package studio.osx2.necrocraft;

import net.minecraft.command.CommandException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class AutomaticLairPortals {
    private static final org.apache.logging.log4j.Logger LOG = org.apache.logging.log4j.LogManager.getLogger("NecroCraft");
    private static final int PLACEMENT_ATTEMPTS = 32;
    private static final int MIN_DISTANCE = 24;
    private static final int MAX_DISTANCE = 56;
    // Light propagation is synchronous in 1.12. Keep each batch within the server tick budget.
    private static final long BUILD_BUDGET_NANOS = 6_000_000;
    private static final Map<WorldServer, Pending> PENDING = new IdentityHashMap<>();

    private AutomaticLairPortals() {}

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.world;
        Pending job = PENDING.get(world);
        if (job != null) {
            stepBuild(world, job);
            return;
        }
        if (world.provider.getDimension() != 0 || world.playerEntities.isEmpty() || world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
        long now = world.getTotalWorldTime();
        if (now % 20 != 0) return;
        NecroCraftConfig.LairPortals config = NecroCraftConfig.LAIR_PORTALS;
        if (config.spawnChancePercent == 0) return;
        LairEntranceData data = LairEntranceData.get(world);
        if (data.lastPortalCheck >= 0 && now - data.lastPortalCheck < LairPortals.TICKS_PER_MINUTE * config.checkIntervalMinutes) return;
        List<EntityPlayerMP> players = world.getMinecraftServer().getPlayerList().getPlayers().stream()
                .filter(player -> player.world == world && player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                        && !QueenDungeons.contains(world, player.getPosition()) && !SpiderLairCommand.contains(data, player.getPosition()))
                .collect(Collectors.toList());
        if (players.isEmpty()) return;

        boolean initialized = data.lastPortalCheck >= 0;
        data.lastPortalCheck = now;
        data.markDirty();
        if (!initialized || now < data.automaticEntranceUntil || world.rand.nextInt(100) >= config.spawnChancePercent) return;
        EntityPlayerMP near = players.get(world.rand.nextInt(players.size()));
        NaturalLairRoutes routes = NaturalLairRoutes.get(world);
        LairPortalKind kind = routes.next();
        place(world, near, kind);
        // A blocked site should not prevent all the other dungeons from opening.
        routes.advance();
    }

    private static void place(WorldServer world, EntityPlayerMP near, LairPortalKind kind) {
        double distanceRange = MAX_DISTANCE - MIN_DISTANCE;
        BlockPos center = near.getPosition();
        EntityLairPortal preview = new EntityLairPortal(world);
        for (int i = 0; i < PLACEMENT_ATTEMPTS; i++) {
            double angle = world.rand.nextDouble() * 2 * Math.PI;
            double range = MIN_DISTANCE + world.rand.nextDouble() * distanceRange;
            int dx = (int) Math.round(Math.cos(angle) * range);
            int dz = (int) Math.round(Math.sin(angle) * range);
            BlockPos column = center.add(dx, 0, dz);
            if (!world.isBlockLoaded(column) || !world.getWorldBorder().contains(column)) continue;
            BlockPos base = world.getTopSolidOrLiquidBlock(column);
            if (Math.abs(base.getY() - center.getY()) > 24 || QueenDungeons.contains(world, base)
                    || SpiderLairCommand.contains(LairEntranceData.get(world), base)) continue;
            EnumFacing forward = EnumFacing.getFacingFromVector(dx, 0, dz);
            preview.prepare(base, forward, null, forward);
            if (!LairPortals.space(world, preview)
                    || !EntityLairPortal.clearLanding(world, base.offset(forward.getOpposite(), 2), near)) continue;
            try {
                if (open(world, near, base, forward, kind)) return;
            } catch (CommandException unsuitableSite) {
                // Retry later rather than validating dozens of full dungeon footprints in a single tick.
                return;
            } catch (RuntimeException broken) {
                // A malformed plan must cost one attempt, not the server tick.
                LOG.error("Could not prepare the " + kind + " lair", broken);
                return;
            }
        }
    }

    private static boolean open(WorldServer world, EntityPlayerMP player, BlockPos base, EnumFacing facing, LairPortalKind kind)
            throws CommandException {
        NaturalLairRoutes routes = NaturalLairRoutes.get(world);
        NaturalLairRoutes.Route route = LairPortals.portalRoute(world, player, kind);
        if (kind != LairPortalKind.STANDARD) {
            NaturalLairRoutes.Route saved = routes.route(kind);
            // A saved route into a lair in the sky is dropped, so that a buried one is built instead.
            if (saved != null && QueenDungeons.hasRoomsAt(world, saved.entry)
                    && (!QueenDungeonBuilder.buries(world) || saved.entry.getY() < 64)) route = saved;
        }
        if (route != null) return spawn(world, player, base, facing, kind, route);

        EnumFacing buildFacing = facing;
        BlockPos center = player.getPosition();
        BlockPos spawn = world.getSpawnPoint();
        // Ask the world about protection rather than linking to a server-only accessor.
        if (!world.isBlockModifiable(player, spawn)) {
            int low=0, high=256;
            while (high-low>1) {
                int mid=(low+high)/2;
                if (world.isBlockModifiable(player,spawn.east(mid))) high=mid;
                else low=mid;
            }
            int protection=low;
            int margin = kind == LairPortalKind.ABYSS ? QueenDungeonBuilder.ABYSS_HALF_WIDTH + 4 : 27;
            if (Math.abs(center.getX()-spawn.getX())<=protection+margin+3
                    && Math.abs(center.getZ()-spawn.getZ())<=protection+margin+3) {
                EnumFacing away = EnumFacing.getFacingFromVector(base.getX() - spawn.getX(), 0, base.getZ() - spawn.getZ());
                center = spawn.offset(away, protection + margin);
                buildFacing = away.rotateY();
            }
        }
        final EnumFacing destinationFacing = buildFacing;
        LairBuildWork work;
        if (kind == LairPortalKind.STANDARD) {
            BlockPos floor = center.offset(destinationFacing.getOpposite(), 112);
            BlockPos origin = new BlockPos(floor.getX(), 233, floor.getZ());
            if (QueenDungeonBuilder.buries(world)) {
                // Beside the Queens' lairs, which share the same depth.
                BlockPos wanted = new BlockPos(floor.getX(), QueenDungeonBuilder.BURIED_FLOOR, floor.getZ());
                for (int step = 0; step < 12; step++) {
                    origin = wanted.offset(destinationFacing.rotateY(), (step % 2 == 0 ? 1 : -1) * ((step + 1) / 2) * 96);
                    if (!QueenDungeons.intersectsThemed(world, SpiderLairCommand.footprint(origin, destinationFacing))) break;
                }
            }
            work = SpiderLairCommand.prepare(world, player, origin, destinationFacing, true, () -> {});
        } else {
            int height;
            switch (kind) {
                case CRIMSON: height = 169; break;
                // Leave the taller Plague vault below the Crimson stratum (169).
                case PLAGUE: height = 144; break;
                case VOID: height = 199; break;
                // Above the Void roof (215); only a flat world uses these heights.
                case ABYSS: height = 216; break;
                default: throw new IllegalArgumentException(kind.name());
            }
            BlockPos origin = center.offset(destinationFacing.getOpposite(), 60);
            NaturalLairRoutes.Route previous = routes.route(kind);
            if (QueenDungeonBuilder.buries(world)) {
                // Underground they all share one depth, so they have to stand side by side.
                BlockPos wanted = new BlockPos(origin.getX(), QueenDungeonBuilder.BURIED_FLOOR, origin.getZ());
                for (int step = 0; step < 12; step++) {
                    BlockPos candidate = wanted.offset(destinationFacing.rotateY(), (step % 2 == 0 ? 1 : -1) * ((step + 1) / 2) * 96);
                    origin = candidate;
                    if (!QueenDungeons.intersectsExisting(world,
                            QueenDungeonBuilder.footprint(kind.variant, candidate, destinationFacing))) break;
                }
            } else if (previous != null) {
                BlockPos delta = center.subtract(previous.entry);
                EnumFacing right = destinationFacing.rotateY();
                int side = delta.getX() * right.getFrontOffsetX() + delta.getZ() * right.getFrontOffsetZ();
                if (Math.abs(side) < 48 && Math.abs(delta.getX()) < 112 && Math.abs(delta.getZ()) < 112) {
                    origin = origin.offset(right, side < 0 ? -68 : 68);
                }
            }
            work = QueenDungeonBuilder.prepare(player, kind.variant, new BlockPos(origin.getX(), height, origin.getZ()),
                    destinationFacing, plan -> {
                        QueenDungeons.record(world, plan);
                        routes.record(kind, plan.lobby != null ? plan.lobby : plan.entry, destinationFacing);
                    });
        }
        queue(world, work, null, () -> {
            NaturalLairRoutes.Route built = kind == LairPortalKind.STANDARD ? LairPortals.standardRoute(world) : routes.route(kind);
            spawn(world, player, base, facing, kind, built);
        });
        return true;
    }

    private static boolean spawn(WorldServer world, EntityPlayerMP player, BlockPos base, EnumFacing facing,
                              LairPortalKind kind, NaturalLairRoutes.Route route) {
        long expiry = LairPortals.lifetimeEnd(world);
        if (LairPortals.spawnLinked(world, player, base, facing, kind, route, expiry) == null) return false;
        LairEntranceData data = LairEntranceData.get(world);
        data.automaticEntranceUntil = expiry;
        data.markDirty();
        LairPortals.announce(world, base, kind);
        return true;
    }

    static void requireIdle(WorldServer world) throws CommandException {
        if (PENDING.containsKey(world)) throw new CommandException("necrocraft.dungeon.busy");
    }

    static void queue(WorldServer world, LairBuildWork work, @Nullable EntityPlayerMP requester, @Nullable Runnable completed) {
        PENDING.put(world, new Pending(work, requester, completed));
        if (requester != null) requester.sendMessage(new TextComponentTranslation("necrocraft.dungeon.building"));
    }

    private static void stepBuild(WorldServer world, Pending job) {
        long deadline = System.nanoTime() + BUILD_BUDGET_NANOS;
        if (job.rollingBack) {
            if (job.work.undo(deadline)) PENDING.remove(world);
            return;
        }
        try {
            if (!job.work.advance(deadline)) return;
        } catch (CommandException changedSite) {
            job.rollingBack = true;
            if (job.requester != null) job.requester.sendMessage(
                    new TextComponentTranslation(changedSite.getMessage(), changedSite.getErrorObjects()));
            return;
        } catch (RuntimeException broken) {
            // Undo what was written instead of throwing out of every following tick with the job still queued.
            LOG.error("A lair build failed and is being rolled back", broken);
            job.rollingBack = true;
            if (job.requester != null) job.requester.sendMessage(new TextComponentTranslation("necrocraft.dungeon.failed"));
            return;
        }
        PENDING.remove(world);
        if (job.completed != null) job.completed.run();
    }

    static void cancelBuild() {
        for (Pending job : PENDING.values()) job.work.undo(Long.MAX_VALUE);
        PENDING.clear();
    }

    private static final class Pending {
        final LairBuildWork work;
        @Nullable final EntityPlayerMP requester;
        @Nullable final Runnable completed;
        boolean rollingBack;

        Pending(LairBuildWork work, @Nullable EntityPlayerMP requester, @Nullable Runnable completed) {
            this.work = work;
            this.requester = requester;
            this.completed = completed;
        }
    }
}
