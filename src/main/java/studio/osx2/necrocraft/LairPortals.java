package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.ChunkProviderServer;

import javax.annotation.Nullable;

final class LairPortals {
    private LairPortals() {}

    @Nullable
    static EntityLairPortal spawnManual(WorldServer world, EntityPlayerMP player, BlockPos base, EnumFacing forward,
                                        @Nullable BlockPos entrance, EnumFacing lairFacing) {
        BlockPos nearEntry = null;
        EntityLairPortal exit = null;
        if (entrance != null) {
            BlockPos landing = entrance.offset(lairFacing, 2);
            BlockPos returnLanding = base.offset(forward.getOpposite(), 2);
            if (!EntityLairPortal.clearLanding(world, returnLanding, player)) returnLanding = player.getPosition();
            if (EntityLairPortal.clearLanding(world, landing, player)
                    && EntityLairPortal.clearLanding(world, returnLanding, player)) {
                exit = createExit(world, entrance, lairFacing, base, returnLanding, forward.getOpposite());
                if (exit != null) nearEntry = landing;
            }
        }
        EntityLairPortal portal = new EntityLairPortal(world);
        portal.prepare(base, forward, nearEntry, lairFacing);
        if (exit != null) {
            if (!world.spawnEntity(exit)) return null;
        }
        if (!world.spawnEntity(portal)) {
            if (exit != null) exit.setDead();
            return null;
        }
        return portal;
    }

    static final long TICKS_PER_MINUTE = 60 * 20;

    static long lifetimeEnd(WorldServer world) {
        return world.getTotalWorldTime() + TICKS_PER_MINUTE * NecroCraftConfig.LAIR_PORTALS.entranceLifetimeMinutes;
    }

    @Nullable
    static NaturalLairRoutes.Route standardRoute(WorldServer world) {
        LairEntranceData data = LairEntranceData.get(world);
        return data.entrance == null ? null : new NaturalLairRoutes.Route(data.entrance.offset(data.forward, 2), data.forward);
    }

    @Nullable
    static NaturalLairRoutes.Route findRoute(WorldServer world, EntityPlayerMP player, LairPortalKind kind) {
        if (kind == LairPortalKind.STANDARD) return standardRoute(world);
        QueenDungeons.Site site = QueenDungeons.nearest(world, player, kind.variant);
        return site == null ? null : new NaturalLairRoutes.Route(site.arrival(), site.facing());
    }

    @Nullable
    static NaturalLairRoutes.Route portalRoute(WorldServer world, EntityPlayerMP player, LairPortalKind kind) {
        if (kind == LairPortalKind.STANDARD) return standardRoute(world);
        QueenDungeons.Site site = QueenDungeons.nearestExpanded(world, player, kind.variant);
        return site == null ? null : new NaturalLairRoutes.Route(site.arrival(), site.facing());
    }

    @Nullable
    static EntityLairPortal spawnLinked(WorldServer world, EntityPlayerMP player, BlockPos base, EnumFacing facing,
                                        LairPortalKind kind, NaturalLairRoutes.Route route, long expiresAt) {
        return spawnLinked(world, world, player, base, facing, kind, route, expiresAt);
    }

    /** The way in stands in {@code world}; the lair and the way back out of it are in {@code lair}. */
    @Nullable
    static EntityLairPortal spawnLinked(WorldServer world, WorldServer lair, EntityPlayerMP player, BlockPos base, EnumFacing facing,
                                        LairPortalKind kind, NaturalLairRoutes.Route route, long expiresAt) {
        BlockPos back = base.offset(facing.getOpposite(), 2);
        EntityLairPortal entrance = new EntityLairPortal(world);
        entrance.prepare(base, facing, route.entry, route.facing);
        if (!space(world, entrance) || !EntityLairPortal.clearLanding(world, back, player)
                || !loadExistingArea(lair, route.entry, 1) || !EntityLairPortal.clearLanding(lair, route.entry, player)) return null;
        EntityLairPortal exit = returnPortal(lair, world.provider.getDimension(), kind, route, back, facing.getOpposite());
        if (exit == null) return null;
        if (lair != world) entrance.toDimension(lair.provider.getDimension());
        entrance.setKind(kind);
        entrance.route(true, route.entry);
        entrance.returnsTo(back, facing.getOpposite());
        entrance.expireAt(expiresAt);
        if (!world.spawnEntity(entrance)) return null;
        return entrance;
    }

    @Nullable
    private static EntityLairPortal returnPortal(WorldServer world, int homeDimension, LairPortalKind kind, NaturalLairRoutes.Route route,
                                                 BlockPos back, EnumFacing returnFacing) {
        if (!loadExistingArea(world, route.entry, 1)) return null;
        loadNearbyExistingChunks(world, route.entry, 8);
        for (EntityLairPortal existing : world.getEntitiesWithinAABB(EntityLairPortal.class,
                new AxisAlignedBB(route.entry).grow(12, 2, 12), portal -> portal.available() && portal.isReturnFor(route.entry))) {
            // The latest surface gate is a backup for visitors without a ticket or whose original landing was blocked.
            existing.fallbackTo(back, returnFacing);
            if (homeDimension != world.provider.getDimension()) existing.toDimension(homeDimension);
            return existing;
        }
        EntityLairPortal exit = new EntityLairPortal(world);
        int preferred = kind == LairPortalKind.PLAGUE || kind == LairPortalKind.VOID ? -4 : 4;
        // The tower's door stands in front of the arrival, and the path to it is kept clear.
        if (kind == LairPortalKind.NECROMANCER) preferred = 6;
        for (int depth : new int[]{0, 2, 4, 6}) {
            for (int side : new int[]{preferred, -preferred, preferred - Integer.signum(preferred), -preferred + Integer.signum(preferred)}) {
                BlockPos position = route.entry.offset(route.facing, depth).offset(route.facing.rotateY(), side);
                exit.prepare(position, route.facing, back, returnFacing);
                if (!space(world, exit)) continue;
                exit.setKind(kind);
                exit.route(false, route.entry);
                if (homeDimension != world.provider.getDimension()) exit.toDimension(homeDimension);
                return world.spawnEntity(exit) ? exit : null;
            }
        }
        return null;
    }

    @Nullable
    private static EntityLairPortal createExit(WorldServer world, BlockPos entrance, EnumFacing facing,
                                               BlockPos base, BlockPos landing, EnumFacing returnFacing) {
        EntityLairPortal candidate = new EntityLairPortal(world);
        for (int depth : new int[]{4, 8, 12, 6, 10, 14}) {
            for (int side : new int[]{4, -4}) {
                BlockPos position = entrance.offset(facing, depth).offset(facing.rotateY(), side);
                if (position.distanceSq(base) < 16) continue;
                candidate.prepare(position, facing, landing, returnFacing);
                if (space(world, candidate)) return candidate;
            }
        }
        return null;
    }

    static boolean space(WorldServer world, EntityLairPortal portal) {
        AxisAlignedBB space = portal.crossing();
        BlockPos min = new BlockPos(space.minX, space.minY, space.minZ);
        BlockPos max = new BlockPos(space.maxX, space.maxY, space.maxZ);
        return min.getY() >= 1 && max.getY() < world.getHeight() && world.isAreaLoaded(min, max)
                && world.getWorldBorder().contains(min) && world.getWorldBorder().contains(max)
                && ServantAi.safeGround(world, portal.getPosition())
                && world.getCollisionBoxes(portal, space).isEmpty() && !world.containsAnyLiquid(space)
                && world.getEntitiesWithinAABB(EntityLairPortal.class, space.grow(.75), EntityLairPortal::available).isEmpty();
    }

    static boolean loadExistingArea(WorldServer world, BlockPos point, int radius) {
        if (point.getY() < 1 || point.getY() + 2 >= world.getHeight() || !world.getWorldBorder().contains(point)) return false;
        ChunkProviderServer chunks = world.getChunkProvider();
        for (int x = (point.getX() - radius) >> 4; x <= (point.getX() + radius) >> 4; x++) {
            for (int z = (point.getZ() - radius) >> 4; z <= (point.getZ() + radius) >> 4; z++) {
                if (chunks.getLoadedChunk(x, z) == null && chunks.loadChunk(x, z) == null) return false;
            }
        }
        return true;
    }

    private static void loadNearbyExistingChunks(WorldServer world, BlockPos point, int radius) {
        ChunkProviderServer chunks = world.getChunkProvider();
        for (int x = (point.getX() - radius) >> 4; x <= (point.getX() + radius) >> 4; x++) {
            for (int z = (point.getZ() - radius) >> 4; z <= (point.getZ() + radius) >> 4; z++) {
                if (chunks.getLoadedChunk(x, z) == null) chunks.loadChunk(x, z);
            }
        }
    }

    static void announce(WorldServer world, BlockPos base) {
        TextComponentTranslation announcement = new TextComponentTranslation("necrocraft.lair_portal.announce",
                base.getX(), base.getY(), base.getZ());
        announce(world, announcement);
    }

    static void announce(WorldServer world, BlockPos base, LairPortalKind kind) {
        // Told the way the System tells of any gate: these are its gates of rank S.
        for (EntityPlayerMP member : world.getMinecraftServer().getPlayerList().getPlayers())
            if (member.world == world) PenaltySystem.announceOpening(member, world, base, "necrocraft.gate.lair_opened",
                    GateRules.LETTERS[kind.rank()], new TextComponentTranslation(kind.nameKey()), base.getX(), base.getY(), base.getZ());
    }

    private static void announce(WorldServer world, TextComponentTranslation announcement) {
        for (EntityPlayerMP member : world.getMinecraftServer().getPlayerList().getPlayers()) {
            if (member.world == world) member.sendMessage(announcement.createCopy());
        }
    }
}
