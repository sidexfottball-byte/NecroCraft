package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class PigTreasureSkill implements PigSkill.Command {
    private static final Map<EntityCreature, Route> ROUTES = new WeakHashMap<>();
    private static final int[] HEIGHTS = {0, 1, -1};

    @Override
    public int slot() { return 0; }

    @Override
    public int cooldownSeconds() { return PigSkills.CONFIG.treasureCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityPig pig, int rank) {
        if (PigSkills.busy(pig) || pig.isBeingRidden() || pig.isRiding() || pig.getLeashed()) {
            PigSkills.status(owner, "busy");
            return false;
        }
        NecroCraftConfig.PigSkills config = PigSkills.CONFIG;
        WorldServer world = owner.getServerWorld();
        double radius = atRank(config.treasureFirstRange, config.treasureLastRange, rank);
        List<BlockPos> chests = findChests(world, pig, radius);
        for (BlockPos chest : chests) {
            for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                for (int dy : HEIGHTS) {
                    BlockPos stand = chest.offset(side).add(0, dy, 0);
                    if (!world.isBlockLoaded(stand.up()) || !ServantAi.safeGround(world, stand)) continue;
                    if (pig.getDistanceSqToCenter(stand) < 1.8) {
                        found(owner, pig, chest);
                        return true;
                    }
                    Path path = pathTo(pig, stand, radius + 6);
                    if (path == null) continue;
                    ROUTES.put(pig, new Route(chest, stand, radius + 6, world.getTotalWorldTime() + ParrotSkills.scale(20L * config.treasureGuideSeconds)));
                    pig.getNavigator().setPath(path, config.treasureSpeed);
                    PigSkills.status(owner, "treasure_follow");
                    return true;
                }
            }
        }
        PigSkills.status(owner, "treasure_none");
        return false;
    }

    private static List<BlockPos> findChests(WorldServer world, EntityPig pig, double radius) {
        BlockPos min = new BlockPos(pig.posX - radius, 0, pig.posZ - radius);
        BlockPos max = new BlockPos(pig.posX + radius, 0, pig.posZ + radius);
        List<BlockPos> result = new ArrayList<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
                if (chunk == null) continue;
                chunk.getTileEntityMap().forEach((pos, tile) -> {
                    if (tile instanceof TileEntityChest && pig.getDistanceSqToCenter(pos) <= radius * radius
                            && chestAt(world, pos)) result.add(pos);
                });
            }
        }
        result.sort(Comparator.comparingDouble(pig::getDistanceSqToCenter));
        return result;
    }

    private static Path pathTo(EntityPig pig, BlockPos stand, double range) {
        IAttributeInstance attribute = pig.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE);
        AttributeModifier extra = null;
        if (attribute != null && attribute.getAttributeValue() < range) {
            extra = new AttributeModifier("NecroCraft chest search", range - attribute.getAttributeValue(), 0).setSaved(false);
            attribute.applyModifier(extra);
        }
        try {
            Path path = pig.getNavigator().getPathToPos(stand);
            PathPoint end = path == null ? null : path.getFinalPathPoint();
            return end != null && end.x == stand.getX() && end.y == stand.getY() && end.z == stand.getZ() ? path : null;
        } finally {
            if (extra != null) attribute.removeModifier(extra);
        }
    }

    private static boolean chestAt(WorldServer world, BlockPos position) {
        if (!world.isBlockLoaded(position)) return false;
        Block block = world.getBlockState(position).getBlock();
        return block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST;
    }

    boolean tick(EntityPig pig, EntityPlayerMP owner) {
        Route route = ROUTES.get(pig);
        if (route == null) return false;
        WorldServer world = (WorldServer) pig.world;
        if (owner == null || !PigSkills.available(owner, pig) || pig.isRiding() || pig.isBeingRidden() || pig.getLeashed()
                || world.getTotalWorldTime() >= route.end || !chestAt(world, route.chest)) {
            ROUTES.remove(pig);
            pig.getNavigator().clearPath();
            if (owner != null && owner.world == world) PigSkills.status(owner, "treasure_lost");
            return false;
        }
        if (pig.getDistanceSqToCenter(route.stand) < 1.8) {
            ROUTES.remove(pig);
            pig.getNavigator().clearPath();
            found(owner, pig, route.chest);
            return false;
        }
        int waitDistance = PigSkills.CONFIG.treasureWaitDistance;
        if (pig.getDistanceSq(owner) > (double) waitDistance * waitDistance) {
            pig.getNavigator().clearPath();
        } else if (pig.getNavigator().noPath() && pig.ticksExisted % 10 == 0) {
            Path path = pathTo(pig, route.stand, route.pathRange);
            if (path != null) pig.getNavigator().setPath(path, PigSkills.CONFIG.treasureSpeed);
        }
        return true;
    }

    private static void found(EntityPlayerMP owner, EntityPig pig, BlockPos chest) {
        pig.getLookHelper().setLookPosition(chest.getX() + .5, chest.getY() + .5, chest.getZ() + .5, 40, 30);
        pig.playSound(SoundEvents.ENTITY_PIG_AMBIENT, 1, 1.2F);
        owner.getServerWorld().spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,
                chest.getX() + .5, chest.getY() + 1.05, chest.getZ() + .5, 10, .3, .15, .3, .02);
        PigSkills.status(owner, "treasure_found");
    }

    static boolean guiding(EntityCreature pig) { return ROUTES.containsKey(pig); }

    static void clearSession() { ROUTES.clear(); }

    private static final class Route {
        final BlockPos chest;
        final BlockPos stand;
        final double pathRange;
        final long end;

        Route(BlockPos chest, BlockPos stand, double pathRange, long end) {
            this.chest = chest;
            this.stand = stand;
            this.pathRange = pathRange;
            this.end = end;
        }
    }
}
