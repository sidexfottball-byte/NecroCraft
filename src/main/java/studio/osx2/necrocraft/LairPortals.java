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
    static EntityLairPortal spawn(WorldServer world, EntityPlayerMP player, BlockPos base, EnumFacing forward,
                                  @Nullable BlockPos entrance, EnumFacing lairFacing, boolean automatic,
                                  long entranceUntil, long exitUntil) {
        BlockPos nearEntry = null;
        EntityLairPortal exit = null;
        if (entrance != null) {
            BlockPos landing = entrance.offset(lairFacing, 2);
            BlockPos returnLanding = base.offset(forward.getOpposite(), 2);
            if (!EntityLairPortal.clearLanding(world, returnLanding, player) && !automatic) returnLanding = player.getPosition();
            boolean lairLoaded = !automatic || loadExistingArea(world, landing, 1);
            if (lairLoaded && EntityLairPortal.clearLanding(world, landing, player)
                    && EntityLairPortal.clearLanding(world, returnLanding, player)) {
                exit = createExit(world, entrance, lairFacing, base, returnLanding, forward.getOpposite(), automatic);
                if (exit != null) nearEntry = landing;
            }
        }
        if (automatic && exit == null) return null;
        EntityLairPortal portal = new EntityLairPortal(world);
        portal.prepare(base, forward, nearEntry, lairFacing);
        portal.expireAt(entranceUntil);
        if (exit != null) {
            exit.expireAt(exitUntil);
            if (!world.spawnEntity(exit)) return null;
        }
        if (!world.spawnEntity(portal)) {
            if (exit != null) exit.setDead();
            return null;
        }
        return portal;
    }

    @Nullable
    private static EntityLairPortal createExit(WorldServer world, BlockPos entrance, EnumFacing facing,
                                               BlockPos base, BlockPos landing, EnumFacing returnFacing, boolean automatic) {
        EntityLairPortal candidate = new EntityLairPortal(world);
        // Automatic exits use different positions from manually placed ones.
        int[] depths = automatic ? new int[]{6, 10, 14, 4, 8, 12} : new int[]{4, 8, 12, 6, 10, 14};
        for (int depth : depths) {
            for (int side : new int[]{4, -4}) {
                BlockPos position = entrance.offset(facing, depth).offset(facing.rotateY(), side);
                if (position.distanceSq(base) < 16 || (automatic && !loadExistingArea(world, position, 2))) continue;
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

    static void announce(WorldServer world, BlockPos base) {
        TextComponentTranslation announcement = new TextComponentTranslation("necrocraft.lair_portal.announce",
                base.getX(), base.getY(), base.getZ());
        for (EntityPlayerMP member : world.getMinecraftServer().getPlayerList().getPlayers()) {
            if (member.world == world) member.sendMessage(announcement.createCopy());
        }
    }
}
