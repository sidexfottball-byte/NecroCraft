package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;

/**
 * A tall, narrow spruce of the big North American conifer forests (white spruce, Sitka spruce):
 * a long straight trunk bare at the bottom, then drooping whorls of branches that get shorter towards a
 * spire-like top. Thin trees have a 1x1 trunk, old giants a 2x2 one. Vanilla spruce log and leaves only.
 */
public class WorldGenGiantSpruce extends WorldGenAbstractTree {
    static final IBlockState LOG = Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.SPRUCE);
    static final IBlockState LEAVES = Blocks.LEAVES.getDefaultState()
            .withProperty(BlockOldLeaf.VARIANT, BlockPlanks.EnumType.SPRUCE).withProperty(BlockLeaves.CHECK_DECAY, false);

    private final int minHeight, maxHeight;
    private final boolean thick;

    public WorldGenGiantSpruce(int minHeight, int maxHeight, boolean thick) {
        super(false);
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.thick = thick;
    }

    @Override
    public boolean generate(World world, Random rand, BlockPos pos) {
        int height = minHeight + rand.nextInt(maxHeight - minHeight + 1);
        int w = thick ? 2 : 1;
        if (pos.getY() < 2 || pos.getY() + height + 3 > 255) return false;
        if (!TreeSpace.soilUnder(world, pos, w) || !TreeSpace.trunkClear(world, pos, w, height)) return false;
        if (TreeSpace.logNearby(world, pos.up(Math.max(3, height / 3)), thick ? 3 : 2)) return false;

        TreeSpace.dirtUnder(world, pos, w);
        for (int y = 0; y < height; y++)
            for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++) TreeSpace.log(world, pos.add(dx, y, dz), LOG);

        double cx = pos.getX() + (w - 1) * 0.5, cz = pos.getZ() + (w - 1) * 0.5;
        int bare = (int) (height * (thick ? 0.34 : 0.26)) + rand.nextInt(3);
        int top = pos.getY() + height - 1;
        double maxR = thick ? Math.min(5.6, 3.0 + height * 0.06) : Math.min(4.3, 1.9 + height * 0.08);
        int canopy = top - (pos.getY() + bare);
        for (int y = top; y >= pos.getY() + bare; y--) {
            int fromTop = top - y;
            double t = canopy <= 0 ? 1 : (double) fromTop / canopy;
            // Wide whorl, then two shorter layers: the stepped look of a real spruce.
            double whorl = fromTop % 3 == 0 ? 1.0 : fromTop % 3 == 1 ? 0.72 : 0.5;
            double r = maxR * (0.16 + 0.84 * Math.pow(t, 0.9)) * whorl;
            if (fromTop < 2) r = 0.9;
            if (y > top - 6 && r < 1.2) r = Math.max(r, 0.9);
            disc(world, rand, cx, y, cz, r);
            if (whorl == 1.0 && r >= 3.2) branches(world, pos, y, w, (int) r - 1);
        }
        // The spire.
        for (int y = 1; y <= 2; y++) TreeSpace.leaves(world, new BlockPos(pos.getX(), top + y, pos.getZ()), LEAVES);
        return true;
    }

    private void disc(World world, Random rand, double cx, int y, double cz, double r) {
        int ir = (int) Math.ceil(r);
        for (int dx = -ir - 1; dx <= ir + 1; dx++) for (int dz = -ir - 1; dz <= ir + 1; dz++) {
            double px = Math.floor(cx) + dx + 0.5, pz = Math.floor(cz) + dz + 0.5;
            double ox = px - (cx + 0.5), oz = pz - (cz + 0.5);
            double d = Math.sqrt(ox * ox + oz * oz);
            if (d > r + 0.35) continue;
            if (d > r - 0.6 && rand.nextInt(3) == 0) continue;   // ragged edge
            TreeSpace.leaves(world, new BlockPos((int) Math.floor(px), y, (int) Math.floor(pz)), LEAVES);
        }
    }

    /** Short horizontal limbs under the wide whorls, so the outer leaves stay attached and do not decay. */
    private void branches(World world, BlockPos pos, int y, int w, int length) {
        for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
            BlockPos start = new BlockPos(pos.getX() + (f.getFrontOffsetX() > 0 ? w - 1 : 0), y,
                    pos.getZ() + (f.getFrontOffsetZ() > 0 ? w - 1 : 0));
            IBlockState limb = LOG.withProperty(BlockLog.LOG_AXIS, f.getAxis() == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : BlockLog.EnumAxis.Z);
            for (int i = 1; i <= length; i++) TreeSpace.log(world, start.offset(f, i), limb);
        }
    }
}
