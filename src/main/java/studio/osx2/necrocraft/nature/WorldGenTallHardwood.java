package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;

/**
 * The tulip poplar of the Appalachian cove forests: a very straight, tall trunk with no branches for a long way
 * and a narrow high crown. Vanilla oak log and leaves.
 */
public class WorldGenTallHardwood extends WorldGenAbstractTree {
    private static final IBlockState LOG = Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.OAK);
    private static final IBlockState LEAVES = Blocks.LEAVES.getDefaultState()
            .withProperty(BlockOldLeaf.VARIANT, BlockPlanks.EnumType.OAK).withProperty(BlockLeaves.CHECK_DECAY, false);

    public WorldGenTallHardwood() { super(false); }

    @Override
    public boolean generate(World world, Random rand, BlockPos pos) {
        int height = 14 + rand.nextInt(8);
        if (pos.getY() < 2 || pos.getY() + height + 2 > 255) return false;
        if (!TreeSpace.soilUnder(world, pos, 1) || !TreeSpace.trunkClear(world, pos, 1, height)) return false;
        if (TreeSpace.logNearby(world, pos.up(2), 2)) return false;
        TreeSpace.dirtUnder(world, pos, 1);
        for (int y = 0; y < height; y++) TreeSpace.log(world, pos.up(y), LOG);
        int crownStart = height - 6 - rand.nextInt(2);
        for (int y = crownStart; y <= height; y++) {
            double t = (double) (y - crownStart) / (height - crownStart);
            double r = 1.4 + 1.6 * Math.sin(Math.PI * Math.min(1, 0.2 + t * 0.85));
            int ir = (int) Math.ceil(r);
            for (int dx = -ir; dx <= ir; dx++) for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 0.2 || d > r - 0.8 && rand.nextInt(3) == 0) continue;
                TreeSpace.leaves(world, pos.add(dx, y, dz), LEAVES);
            }
        }
        return true;
    }
}
