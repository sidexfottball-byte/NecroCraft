package studio.osx2.necrocraft;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

final class DungeonCocoons {
    private static final int[] DEPTHS = {3,5,2,6,1,0,-1};
    private static final int[] SIDES = {4,5,3,6,2,7};
    private static final int[] LEVELS = {0,-1,1,-2,2};
    private DungeonCocoons() {}

    static boolean install(WorldServer world, BlockPos id, BlockPos origin, EnumFacing forward, EnumFacing side,
                           AxisAlignedBB bounds, boolean themed, boolean loot, boolean cave, int offset) {
        for (int depth : DEPTHS) for (int width : SIDES) for (int level : LEVELS) {
            BlockPos floor = origin.offset(forward,offset+depth).offset(side,width).up(level);
            if (!bounds.contains(new Vec3d(floor.getX()+.5,floor.getY()+.5,floor.getZ()+.5))
                    || !world.isBlockLoaded(floor) || !world.isAirBlock(floor) || !world.isAirBlock(floor.up())
                    || !ServantAi.safeGround(world,floor)) continue;
            QueenMarker marker = QueenMarker.fixture(world,id,floor,loot ? 1.05 : .75,themed,loot,cave);
            if (marker != null && world.spawnEntity(marker)) return true;
        }
        return false;
    }
}
