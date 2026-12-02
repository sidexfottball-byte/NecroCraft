package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.EnumSkyBlock;

final class AbyssLightRoom {
    static final int GENERATORS = 3;
    static final int COMPLETE = (1 << GENERATORS) - 1;
    private static final int[] ORDER = {2, 0, 1};
    enum Start { STARTED, ALREADY, WRONG }
    // Positions are relative to the center of the boss gate at floor level.
    // Each circuit starts with its generator, followed by its hanging lights.
    static final BlockPos[][] CIRCUITS = {
            {new BlockPos(-4, 2, -11), new BlockPos(-6, 4, -11), new BlockPos(2, 4, -11)},
            {new BlockPos(4, 2, -7), new BlockPos(6, 4, -8), new BlockPos(-2, 5, -7)},
            {new BlockPos(-4, 2, -3), new BlockPos(-6, 4, -4), new BlockPos(3, 5, -4)}
    };
    static final BlockPos[] DOOR_LIGHTS = {new BlockPos(-5, 4, -1), new BlockPos(4, 4, -1)};
    static final BlockPos[][] WIDE_CIRCUITS = {
            {new BlockPos(-5, 2, -22), new BlockPos(-10, 4, -23), new BlockPos(-4, 4, -21), new BlockPos(5, 4, -22)},
            {new BlockPos(7, 2, -14), new BlockPos(12, 4, -15), new BlockPos(4, 5, -14), new BlockPos(-6, 4, -13)},
            {new BlockPos(-5, 2, -5), new BlockPos(-11, 4, -7), new BlockPos(-3, 5, -6), new BlockPos(9, 4, -7)}
    };

    final BlockPos center;
    final EnumFacing forward;
    final BlockPos[][] circuits;
    int powered;
    long overloadedUntil;
    AbyssGeneratorDefense defense;

    AbyssLightRoom(BlockPos gate, EnumFacing forward, int powered) {
        this(gate, forward, powered, false);
    }

    AbyssLightRoom(BlockPos gate, EnumFacing forward, int powered, boolean wide) {
        this.center = gate.down().offset(forward.rotateY(), -SpiderLairLayout.gateX(true));
        this.forward = forward;
        this.circuits = wide ? WIDE_CIRCUITS : CIRCUITS;
        this.powered = powered & COMPLETE;
        if (this.powered != COMPLETE) {
            int prefix = 0;
            for (int generator : ORDER) {
                if ((this.powered & 1 << generator) == 0) break;
                prefix |= 1 << generator;
            }
            this.powered = prefix;
        }
    }

    boolean complete() { return powered == COMPLETE; }

    int running() { return Integer.bitCount(powered); }

    String engraving(int generator) { return "necrocraft.abyss_light.engraving."+generator; }

    int generatorAt(BlockPos pos, Block block) {
        for (int i = 0; i < GENERATORS; i++) {
            BlockPos oldLever = worldPos(circuits[i][0]);
            if ((block == AbyssControls.GENERATOR && (oldLever.down().equals(pos) || oldLever.equals(pos)))
                    || (block == net.minecraft.init.Blocks.LEVER && oldLever.equals(pos))) return i;
        }
        return -1;
    }

    Start start(int generator) {
        if ((powered & 1 << generator) != 0) return Start.ALREADY;
        if (generator != ORDER[running()]) {
            powered = 0;
            return Start.WRONG;
        }
        powered |= 1 << generator;
        return Start.STARTED;
    }

    void apply(World world) {
        for (int i = 0; i < GENERATORS; i++) {
            boolean lit = (powered & (1 << i)) != 0;
            BlockPos[] circuit = circuits[i];
            BlockPos oldLever = worldPos(circuit[0]);
            EnumFacing face = circuit[0].getX() < 0 ? forward.rotateY() : forward.rotateYCCW();
            BlockPos generator = oldLever.down();
            if (world.isBlockLoaded(oldLever, false) && world.getBlockState(oldLever).getBlock() == AbyssControls.GENERATOR)
                generator = oldLever;
            AbyssControls.apply(world, generator, oldLever, AbyssControls.GENERATOR, face,
                    lit || defense!=null && defense.running && i==0);
            for (int j = 1; j < circuit.length; j++) set(world, circuit[j], LairDecor.GREY_CAGE, LairDecor.LIT, lit);
        }
        for (BlockPos light : DOOR_LIGHTS) set(world, light, LairDecor.GREY_CAGE, LairDecor.LIT, complete());
    }

    BlockPos worldPos(BlockPos local) {
        return SpiderLairLayout.at(center, forward, local.getX(), local.getY(), local.getZ());
    }

    private void set(World world, BlockPos local, Block block, PropertyBool property, boolean value) {
        BlockPos pos = worldPos(local);
        if (!world.isBlockLoaded(pos, false)) return;
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() == block && state.getValue(property) != value) {
            world.setBlockState(pos, state.withProperty(property, value), 2);
            world.checkLightFor(EnumSkyBlock.BLOCK, pos);
        }
    }
}
