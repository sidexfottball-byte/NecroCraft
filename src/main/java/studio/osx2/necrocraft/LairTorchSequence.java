package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;

final class LairTorchSequence {
    private static final int IGNITION_INTERVAL = 6;

    private LairTorchSequence() {}

    static void onGateOpened(WorldServer world, BlockPos pos) {
        LairEntranceData data = LairEntranceData.get(world);
        int last = data.layout.gates.length - 1;
        if (data.entrance != null && data.corridorIgnited < 0
                && pos.equals(SpiderLairLayout.at(data, -2, 0, data.layout.gates[last]))) {
            data.corridorIgnited = world.getTotalWorldTime() + 12;
            data.markDirty();
        }
    }

    static void tick(WorldServer world, LairEntranceData data, long now) {
        SpiderLairLayout.Section arena = data.layout.arena;
        boolean arenaOccupied = world.playerEntities.stream().anyMatch(player -> {
            if (!player.isEntityAlive() || player.isSpectator() || !data.layout.insideArena(data, player)) return false;
            BlockPos delta = player.getPosition().subtract(data.entrance);
            return delta.getX() * data.forward.getFrontOffsetX() + delta.getZ() * data.forward.getFrontOffsetZ() >= arena.start + 3;
        });
        if (arenaOccupied && data.arenaIgnited < 0) {
            data.arenaIgnited = now;
            data.markDirty();
        }
        if (data.corridorIgnited >= 0) {
            int next = ignite(world, data, corridor(data.layout), data.corridorTorchStep, data.corridorIgnited, now);
            if (next != data.corridorTorchStep) {
                data.corridorTorchStep = next;
                data.markDirty();
            }
        }
        if (data.arenaIgnited >= 0) {
            int next = ignite(world, data, arena(data.layout), data.arenaTorchStep, data.arenaIgnited, now);
            if (next != data.arenaTorchStep) {
                data.arenaTorchStep = next;
                data.markDirty();
            }
        }
    }

    private static int ignite(WorldServer world, LairEntranceData data, List<Fixture> fixtures, int step,
                              long started, long now) {
        if (step >= fixtures.size() || now < started + (long) step * IGNITION_INTERVAL) return step;
        Fixture fixture = fixtures.get(step);
        BlockPos pos = SpiderLairLayout.at(data, fixture.x, fixture.height, fixture.depth);
        EnumFacing face = fixture.face(data.forward);
        BlockPos support = pos.offset(face.getOpposite());
        if (!world.isBlockLoaded(pos) || !world.isBlockLoaded(support)) return step;
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() == LairDecor.RED_TORCH && !state.getValue(LairDecor.LIT)
                || (state.getBlock() == LairDecor.WALL_TORCH || world.isAirBlock(pos))
                && world.isSideSolid(support, face, false)
                && !data.playerBlocks.contains(pos.toLong())) {
            IBlockState lit = LairDecor.onWall(LairDecor.RED_TORCH, face).withProperty(LairDecor.LIT, true);
            if (world.setBlockState(pos, lit, 3)) {
                world.playSound(null, pos, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, .65F, .67F + world.rand.nextFloat() * .14F);
                world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + .5, pos.getY() + .9, pos.getZ() + .5,
                        6, .12, .08, .12, .018);
            }
        }
        return step + 1;
    }

    static List<Fixture> fixtures(SpiderLairLayout layout) {
        List<Fixture> fixtures = corridor(layout);
        fixtures.addAll(arena(layout));
        return fixtures;
    }

    private static List<Fixture> corridor(SpiderLairLayout layout) {
        List<Fixture> fixtures = new ArrayList<>();
        SpiderLairLayout.Section passage = layout.passages[layout.passages.length - 1];
        int gate = layout.gates[layout.gates.length - 1];
        for (int z = gate + 2; z < passage.end - 1; z += 4) {
            fixtures.add(new Fixture(passage.left + 1, 2, z, 1));
            fixtures.add(new Fixture(passage.right - 1, 2, z, 3));
        }
        return fixtures;
    }

    private static List<Fixture> arena(SpiderLairLayout layout) {
        List<Fixture> fixtures = new ArrayList<>();
        SpiderLairLayout.Section room = layout.arena;
        for (int x = -6; x > room.left + 2; x -= 6) fixtures.add(new Fixture(x, 3, room.start + 1, 0));
        for (int z = room.start + 6; z < room.end - 2; z += 7) fixtures.add(new Fixture(room.left + 1, 3, z, 1));
        for (int x = room.left + 3; x < room.right - 2; x += 6) fixtures.add(new Fixture(x, 3, room.end - 1, 2));
        for (int z = room.start + 6 + 7 * ((room.end - room.start - 9) / 7); z > room.start + 2; z -= 7) {
            fixtures.add(new Fixture(room.right - 1, 3, z, 3));
        }
        for (int x = 6 * ((room.right - 3) / 6); x > 3; x -= 6) fixtures.add(new Fixture(x, 3, room.start + 1, 0));
        return fixtures;
    }

    static final class Fixture {
        final int x, height, depth;
        private final int quarterTurns;

        Fixture(int x, int height, int depth, int quarterTurns) {
            this.x = x;
            this.height = height;
            this.depth = depth;
            this.quarterTurns = quarterTurns;
        }

        EnumFacing face(EnumFacing forward) {
            for (int i = 0; i < quarterTurns; i++) forward = forward.rotateY();
            return forward;
        }
    }
}
