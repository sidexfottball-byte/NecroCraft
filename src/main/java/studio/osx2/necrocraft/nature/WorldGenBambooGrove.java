package studio.osx2.necrocraft.nature;

import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;

/** A dense bamboo grove (like Arashiyama in Kyoto): many stalks of uneven height, a few blocks apart at most. */
public class WorldGenBambooGrove extends WorldGenerator {
    private final int stalks, radius;

    public WorldGenBambooGrove(int stalks, int radius) {
        this.stalks = stalks;
        this.radius = radius;
    }

    @Override
    public boolean generate(World world, Random rand, BlockPos centre) {
        IBlockState bamboo = NatureBlocks.BAMBOO.getDefaultState();
        int placed = 0;
        for (int i = 0; i < stalks; i++) {
            int dx = rand.nextInt(radius * 2 + 1) - radius, dz = rand.nextInt(radius * 2 + 1) - radius;
            if (dx * dx + dz * dz > radius * radius + 1) continue;
            BlockPos base = world.getHeight(centre.add(dx, 0, dz));
            if (base.getY() < 2 || base.getY() > 240 || !world.isAirBlock(base) || !NatureBlocks.BAMBOO.canStay(world, base)) continue;
            if (world.getBlockState(base.down()).getBlock() == NatureBlocks.BAMBOO) continue;
            if (world.getBlockState(base.down()).getMaterial().isLiquid()) continue;
            int h = BlockBamboo.maxHeight(base) - rand.nextInt(4);
            for (int y = 0; y < h; y++) {
                BlockPos p = base.up(y);
                if (!world.isAirBlock(p)) break;
                world.setBlockState(p, bamboo, 2);
            }
            placed++;
        }
        return placed > 0;
    }
}
