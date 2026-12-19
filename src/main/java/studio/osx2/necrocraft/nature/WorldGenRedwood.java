package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.BlockLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;

/**
 * A coast redwood / giant sequoia: a very tall straight column of red bark with a flared foot, bare for more than
 * half its height, then short level limbs carrying dense dark-green sprays in a narrow, rounded crown.
 * Giants have a 2x2 trunk. Foliage is vanilla spruce leaves.
 */
public class WorldGenRedwood extends WorldGenAbstractTree {
    private final boolean thick;
    private final int minHeight, maxHeight;

    public WorldGenRedwood(boolean thick, int minHeight, int maxHeight) {
        super(false);
        this.thick = thick;
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
    }

    @Override
    public boolean generate(World world, Random rand, BlockPos pos) {
        int height = minHeight + rand.nextInt(maxHeight - minHeight + 1);
        int w = thick ? 2 : 1;
        if (pos.getY() < 2 || pos.getY() + height + 3 > 255) return false;
        if (!TreeSpace.soilUnder(world, pos, w) || !TreeSpace.trunkClear(world, pos, w, height)) return false;
        if (TreeSpace.logNearby(world, pos.up(height / 2), thick ? 3 : 2)) return false;

        IBlockState log = NatureBlocks.REDWOOD_LOG.getDefaultState();
        IBlockState leaves = WorldGenGiantSpruce.LEAVES;
        TreeSpace.dirtUnder(world, pos, w);
        for (int y = 0; y < height; y++)
            for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++) TreeSpace.log(world, pos.add(dx, y, dz), log);

        // The flared foot: buttresses one or two blocks high around the base of the giants.
        if (thick) {
            for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) for (int side = 0; side < 2; side++) {
                int ox = f.getFrontOffsetX() > 0 ? 2 : f.getFrontOffsetX() < 0 ? -1 : side;
                int oz = f.getFrontOffsetZ() > 0 ? 2 : f.getFrontOffsetZ() < 0 ? -1 : side;
                int tall = 1 + rand.nextInt(3);
                BlockPos b = pos.add(ox, 0, oz);
                if (!TreeSpace.replaceable(world, b)) continue;
                if (!world.getBlockState(b.down()).isSideSolid(world, b.down(), EnumFacing.UP)) continue;
                for (int y = 0; y < tall; y++) TreeSpace.log(world, b.up(y), log);
            }
        }

        int crownStart = (int) (height * (thick ? 0.55 : 0.45)) + rand.nextInt(3);
        int top = pos.getY() + height - 1;
        double cx = pos.getX() + (w - 1) * 0.5, cz = pos.getZ() + (w - 1) * 0.5;
        double maxR = thick ? 4.2 : 2.8;
        int crown = top - (pos.getY() + crownStart);
        for (int y = pos.getY() + crownStart; y <= top + 1; y++) {
            double t = crown <= 0 ? 0 : (double) (y - pos.getY() - crownStart) / crown;   // 0 bottom, 1 top
            // Narrow column, widest a third of the way up, rounded at the top.
            double r = maxR * (0.55 + 0.45 * Math.sin(Math.PI * Math.min(1, 0.25 + t * 0.9))) * (t > 0.85 ? 1 - (t - 0.85) * 3 : 1);
            if ((y - pos.getY()) % 3 == 0) {
                // Level limbs, short, with a clump of foliage at the end.
                for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
                    if (rand.nextInt(4) == 0) continue;
                    int len = 1 + (int) (r * (0.5 + rand.nextDouble() * 0.5));
                    BlockPos start = new BlockPos(pos.getX() + (f.getFrontOffsetX() > 0 ? w - 1 : 0), y,
                            pos.getZ() + (f.getFrontOffsetZ() > 0 ? w - 1 : 0));
                    IBlockState limb = NatureBlocks.REDWOOD_LOG.axis(f.getAxis() == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : BlockLog.EnumAxis.Z);
                    for (int i = 1; i <= len; i++) TreeSpace.log(world, start.offset(f, i), limb);
                    clump(world, rand, start.offset(f, len), leaves);
                }
            }
            disc(world, rand, cx, y, cz, Math.max(0.8, r * (0.65 + 0.35 * rand.nextDouble())), leaves);
        }
        TreeSpace.leaves(world, new BlockPos(pos.getX(), top + 2, pos.getZ()), leaves);
        return true;
    }

    private void disc(World world, Random rand, double cx, int y, double cz, double r, IBlockState leaves) {
        int ir = (int) Math.ceil(r);
        for (int dx = -ir - 1; dx <= ir + 1; dx++) for (int dz = -ir - 1; dz <= ir + 1; dz++) {
            double px = Math.floor(cx) + dx + 0.5, pz = Math.floor(cz) + dz + 0.5;
            double ox = px - (cx + 0.5), oz = pz - (cz + 0.5);
            double d = Math.sqrt(ox * ox + oz * oz);
            if (d > r + 0.3 || d > r - 0.7 && rand.nextInt(2) == 0) continue;
            TreeSpace.leaves(world, new BlockPos((int) Math.floor(px), y, (int) Math.floor(pz)), leaves);
        }
    }

    private void clump(World world, Random rand, BlockPos at, IBlockState leaves) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 1; dy++) {
            if (Math.abs(dx) + Math.abs(dz) + dy > 2 || dy == 1 && rand.nextInt(2) == 0) continue;
            TreeSpace.leaves(world, at.add(dx, dy, dz), leaves);
        }
    }
}
