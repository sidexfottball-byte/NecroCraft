package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;

/**
 * Maples. The Japanese maple (momiji) is small, with a short dark trunk that forks low into spreading limbs and a
 * wide, layered, umbrella-like crown. The sugar maple of New England is a tall oak-barked tree with a big oval crown.
 */
public class WorldGenMaple extends WorldGenAbstractTree {
    private static final IBlockState DARK_LOG = Blocks.LOG2.getDefaultState().withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
    private static final IBlockState OAK_LOG = Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.OAK);

    private final BlockMapleLeaves.Color color;
    private final boolean sugar;

    public WorldGenMaple(boolean notify, BlockMapleLeaves.Color color, boolean sugar) {
        super(notify);
        this.color = color;
        this.sugar = sugar;
    }

    @Override
    public boolean generate(World world, Random rand, BlockPos pos) {
        int trunk = sugar ? 4 + rand.nextInt(3) : 2 + rand.nextInt(2);
        int crownH = sugar ? 6 + rand.nextInt(3) : 3 + rand.nextInt(2);
        if (pos.getY() < 2 || pos.getY() + trunk + crownH + 2 > 255) return false;
        if (!TreeSpace.soilUnder(world, pos, 1) || !TreeSpace.trunkClear(world, pos, 1, trunk + 1)) return false;
        if (TreeSpace.logNearby(world, pos.up(1), 1)) return false;
        IBlockState log = sugar ? OAK_LOG : DARK_LOG;
        IBlockState leaves = NatureBlocks.MAPLE_LEAVES.natural(color);
        TreeSpace.dirtUnder(world, pos, 1);
        for (int y = 0; y < trunk; y++) TreeSpace.log(world, pos.up(y), log);

        // Limbs fan out from the top of the trunk.
        int limbs = sugar ? 3 + rand.nextInt(2) : 3 + rand.nextInt(3);
        BlockPos fork = pos.up(trunk - 1);
        double angle0 = rand.nextDouble() * Math.PI * 2;
        double spread = sugar ? 2.2 : 3.2;
        for (int i = 0; i < limbs; i++) {
            double a = angle0 + i * Math.PI * 2 / limbs + (rand.nextDouble() - 0.5) * 0.6;
            double len = spread * (0.7 + 0.5 * rand.nextDouble());
            int rise = sugar ? 3 + rand.nextInt(3) : 1 + rand.nextInt(2);
            int steps = (int) Math.ceil(Math.max(len, rise)) + 1;
            BlockPos end = fork;
            for (int s = 1; s <= steps; s++) {
                double f = (double) s / steps;
                BlockPos p = fork.add(MathHelper.floor(Math.cos(a) * len * f + 0.5), MathHelper.floor(rise * f + 0.5),
                        MathHelper.floor(Math.sin(a) * len * f + 0.5));
                boolean flat = Math.abs(p.getY() - end.getY()) == 0 && !p.equals(end);
                TreeSpace.log(world, p, flat ? log.withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.NONE) : log);
                end = p;
            }
            crown(world, rand, end, sugar ? 2.6 : 2.4, sugar ? 3 : 2, leaves);
        }
        // A cap over the middle so the crown has no hole.
        crown(world, rand, fork.up(sugar ? crownH - 3 : 2), sugar ? 3.0 : 2.6, sugar ? 3 : 1, leaves);
        return true;
    }

    /** A flattened blob of leaves: an umbrella for the Japanese maple, an oval for the sugar maple. */
    private void crown(World world, Random rand, BlockPos c, double r, int thickness, IBlockState leaves) {
        int ir = (int) Math.ceil(r);
        for (int dy = -1; dy <= thickness; dy++) {
            double layer = r * (dy < 0 ? 0.55 : 1 - Math.max(0, dy - thickness * 0.4) / (thickness + 1.0) * 0.9);
            for (int dx = -ir; dx <= ir; dx++) for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > layer + 0.3 || d > layer - 0.8 && rand.nextInt(3) == 0) continue;
                TreeSpace.leaves(world, c.add(dx, dy, dz), leaves);
            }
        }
    }
}
