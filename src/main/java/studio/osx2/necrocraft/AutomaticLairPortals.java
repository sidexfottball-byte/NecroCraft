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
    // Light propagation is synchronous in 1.12. Keep each batch well inside the 50 ms tick: the lair world has no players in it, so a longer batch only costs the build a few more milliseconds per tick.
    private static final long BUILD_BUDGET_NANOS = 22_000_000;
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
        WorldServer lairWorld = LairWorld.get(world.getMinecraftServer());
        if (lairWorld == null) return;
        NaturalLairRoutes routes = NaturalLairRoutes.get(lairWorld);
        BestiaryProgress progress = BestiaryProgress.get(near);
        int level = progress == null ? 1 : PlayerExperience.levelAt(progress.playerExperience());
        // Only a portal the player is strong enough to enter opens; the others wait for the level.
        LairPortalKind[] order = LairPortalKind.NATURAL;
        int from = 0;
        for (int i = 0; i < order.length; i++) if (order[i] == routes.next()) from = i;
        LairPortalKind kind = null;
        for (int i = 0; i < order.length && kind == null; i++) {
            LairPortalKind candidate = order[(from + i) % order.length];
            if (!NecroCraftConfig.GATES.lairsNeedRank || level >= GateRules.LEVELS[candidate.rank()]) kind = candidate;
        }
        if (kind == null) return;
        place(world, near, kind);
        // A blocked site should not prevent all the other dungeons from opening.
        routes.chose(kind);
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

    /** A lair is built once, in the world of the lairs; every portal after it leads to the same one. */
    static boolean open(WorldServer world, EntityPlayerMP player, BlockPos base, EnumFacing facing, LairPortalKind kind)
            throws CommandException {
        return open(world, player, base, facing, kind, null);
    }

    /** Purchases are settled only after the actual spawn, never when work is queued. */
    static boolean open(WorldServer world, EntityPlayerMP player, BlockPos base, EnumFacing facing, LairPortalKind kind,
                        @Nullable RunePortals.Purchase purchase) throws CommandException {
        WorldServer lairs = LairWorld.get(world.getMinecraftServer());
        if (lairs == null) return false;
        NaturalLairRoutes routes = NaturalLairRoutes.get(lairs);
        NaturalLairRoutes.Route route = kind == LairPortalKind.STANDARD ? LairPortals.standardRoute(lairs) : routes.route(kind);
        if (route != null && kind.variant != null && !QueenDungeons.hasRoomsAt(lairs, route.entry)) route = null;
        // Only a new portal selects a destination. Already linked portals retain their own entry.
        if (kind == LairPortalKind.VOID && route != null) {
            for (QueenDungeons.Site site : QueenDungeons.sites(lairs)) {
                if (site.variant == QueenVariant.VOID && site.arrival().equals(route.entry)) {
                    if (site.voidWing == null || site.voidWing.visualVersion < 2) route = null;
                    break;
                }
            }
        }
        if (kind == LairPortalKind.NECROMANCER) {
            NecromancerTower towers = NecromancerTower.get(lairs);
            route=routes.vestibuleRoute();
            NecromancerTower.Tower existing=route==null?null:towers.at(route.entry.offset(route.facing,SpireLayout.ENTRY_OFFSET));
            if(existing==null||!existing.vestibule()||existing.facing!=route.facing||!existing.entry().equals(route.entry))route=null;
        }
        if (route != null) return complete(world, lairs, player, base, facing, kind, route, purchase);

        EnumFacing lairFacing = EnumFacing.SOUTH;
        BlockPos origin = new BlockPos(kind.slot(), QueenDungeonBuilder.BURIED_FLOOR, 0);
        if (kind == LairPortalKind.VOID) {
            // Reserve a second generation lane down the same kind's column. Never rebuild a
            // registered site; ordinary terrain/protection checks still run inside prepare().
            for (int lane = 0; lane < 8; lane++) {
                origin = new BlockPos(kind.slot(), QueenDungeonBuilder.BURIED_FLOOR, lane * 384);
                if (!QueenDungeons.intersectsExisting(lairs,
                        QueenDungeonBuilder.footprint(kind.variant, origin, lairFacing))) break;
                if (lane == 7) throw new CommandException("necrocraft.dungeon.overlap");
            }
        }
        if (kind == LairPortalKind.NECROMANCER) {
            NecromancerTower towers = NecromancerTower.get(lairs);
            // Keep every v5/v6 address. Only newly linked gates may select the v7 vestibule,
            // on a nonoverlapping lane outside the twelve reserved by the previous generator.
            for (int lane = 13; lane <= 24; lane++) {
                BlockPos towerBase = new BlockPos(kind.slot(), 64, -lane * 384);
                NecromancerTower.Tower existing = towers.at(towerBase);
                if (existing != null && existing.vestibule()) {
                    NaturalLairRoutes.Route site = new NaturalLairRoutes.Route(existing.entry(), existing.facing);
                    routes.recordVestibule(site);
                    return complete(world, lairs, player, base, facing, kind, site, purchase);
                }
                if (existing != null || towers.tooClose(towerBase) || !NecromancerCrown.unusedLane(lairs, towerBase)) continue;
                NaturalLairRoutes.Route site = NecromancerTower.lairSite(lairs, towerBase, SpireVestibule.VERSION);
                routes.recordVestibule(site);
                return complete(world, lairs, player, base, facing, kind, site, purchase);
            }
            throw new CommandException("necrocraft.dungeon.overlap");
        }
        requireIdle(world);
        requireIdle(lairs);
        LairBuildWork work;
        if (kind == LairPortalKind.STANDARD) {
            work = SpiderLairCommand.prepare(lairs, player, origin, lairFacing, true, () -> {});
        } else {
            work = QueenDungeonBuilder.prepare(lairs, player, kind.variant, origin, lairFacing, plan -> {
                QueenDungeons.record(lairs, plan);
                routes.record(kind, plan.lobby != null ? plan.lobby : plan.entry, lairFacing);
            });
        }
        queue(world, work, purchase == null ? null : player, () -> {
            NaturalLairRoutes.Route built = kind == LairPortalKind.STANDARD ? LairPortals.standardRoute(lairs) : routes.route(kind);
            if (!complete(world, lairs, player, base, facing, kind, built, purchase) && purchase != null) purchase.failed();
        });
        return true;
    }

    private static boolean complete(WorldServer world, WorldServer lairs, EntityPlayerMP player, BlockPos base,
                                    EnumFacing facing, LairPortalKind kind, @Nullable NaturalLairRoutes.Route route,
                                    @Nullable RunePortals.Purchase purchase) {
        if (route == null || (purchase != null && !purchase.valid())) return false;
        if (!spawn(world, lairs, player, base, facing, kind, route)) return false;
        if (purchase != null) {
            purchase.pay();
            purchase.ritual(world, base, facing, kind.rank());
        }
        return true;
    }

    private static boolean spawn(WorldServer world, WorldServer lairs, EntityPlayerMP player, BlockPos base, EnumFacing facing,
                              LairPortalKind kind, NaturalLairRoutes.Route route) {
        long expiry = LairPortals.lifetimeEnd(world);
        if (LairPortals.spawnLinked(world, lairs, player, base, facing, kind, route, expiry) == null) return false;
        LairEntranceData data = LairEntranceData.get(world);
        data.automaticEntranceUntil = expiry;
        data.markDirty();
        LairPortals.announce(world, base, kind);
        // No gate opens right behind a lair portal either.
        long gateRest = world.getTotalWorldTime() + NecroCraftConfig.GATES.intervalMinutes * 1200L;
        for (EntityPlayerMP each : world.getMinecraftServer().getPlayerList().getPlayers()) {
            BestiaryProgress progress = BestiaryProgress.get(each);
            if (progress != null && progress.system.getLong("GateNext") < gateRest) progress.system.setLong("GateNext", gateRest);
        }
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
