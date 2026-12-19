package studio.osx2.necrocraft.nature;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.IPlantable;

/** Small helpers shared by the tree generators: where a tree may stand and how blocks are put down. */
final class TreeSpace {
    private TreeSpace() {}

    /** Grass, dirt or podzol under every trunk column. */
    static boolean soilUnder(World world, BlockPos pos, int w) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++) {
            BlockPos down = pos.add(dx, -1, dz);
            IBlockState s = world.getBlockState(down);
            if (!s.getBlock().canSustainPlant(s, world, down, EnumFacing.UP, (IPlantable) Blocks.SAPLING)) return false;
        }
        return true;
    }

    static void dirtUnder(World world, BlockPos pos, int w) {
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++) {
            BlockPos down = pos.add(dx, -1, dz);
            IBlockState s = world.getBlockState(down);
            s.getBlock().onPlantGrow(s, world, down, pos);
        }
    }

    static boolean trunkClear(World world, BlockPos pos, int w, int height) {
        for (int y = 0; y < height; y++) for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < w; dz++) {
            BlockPos p = pos.add(dx, y, dz);
            if (!replaceable(world, p)) return false;
        }
        return true;
    }

    /** Another trunk too close: trees in the same forest keep their distance. */
    static boolean logNearby(World world, BlockPos centre, int radius) {
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (dx == 0 && dz == 0) continue;
            if (world.getBlockState(centre.add(dx, 0, dz)).getMaterial() == Material.WOOD) return true;
        }
        return false;
    }

    static boolean replaceable(World world, BlockPos p) {
        if (p.getY() < 1 || p.getY() > 255) return false;
        IBlockState s = world.getBlockState(p);
        Block b = s.getBlock();
        return b.isAir(s, world, p) || b.isLeaves(s, world, p) || s.getMaterial() == Material.PLANTS
                || s.getMaterial() == Material.VINE || b == Blocks.SNOW_LAYER || b == Blocks.TALLGRASS
                || b == Blocks.DOUBLE_PLANT || b == Blocks.SAPLING;
    }

    static void log(World world, BlockPos p, IBlockState log) {
        if (p.getY() < 1 || p.getY() > 255) return;
        IBlockState s = world.getBlockState(p);
        if (replaceable(world, p) || s.getMaterial() == Material.WOOD && s.getBlock() != Blocks.PLANKS)
            world.setBlockState(p, log, 2);
    }

    static void leaves(World world, BlockPos p, IBlockState leaves) {
        if (p.getY() < 1 || p.getY() > 255) return;
        IBlockState s = world.getBlockState(p);
        Block b = s.getBlock();
        if (b.isAir(s, world, p) || b == Blocks.SNOW_LAYER || s.getMaterial() == Material.VINE
                || b == Blocks.TALLGRASS || b == Blocks.DOUBLE_PLANT)
            world.setBlockState(p, leaves, 2);
    }
}
