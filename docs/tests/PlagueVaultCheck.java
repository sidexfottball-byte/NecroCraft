package studio.osx2.necrocraft;

import java.lang.reflect.*;
import java.io.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Offline plan test: runs the actual builder without changing a save. */
public final class PlagueVaultCheck {
    public static void main(String[] args) throws Exception {
        require(PlagueLightTint.color(15 << 20) == 0xFFFFFF);
        for (int level = 3; level <= 15; level++) {
            int color = PlagueLightTint.color(level << 4);
            require(color < PlagueLightTint.color((level - 1) << 4));
            require((color & 0xFF00) == 0xFF00 && color == PlagueLightTint.color((15 << 20) | (level << 4)));
        }
        Bootstrap.register();
        checkPipeConnections();
        Class<QueenDungeonBuilder> type = QueenDungeonBuilder.class;
        Constructor<?> ctor = type.getDeclaredConstructor(BlockPos.class, EnumFacing.class, int.class, int.class, int.class, int.class);
        ctor.setAccessible(true);
        Method layout = type.getDeclaredMethod("plague"); layout.setAccessible(true);
        Field cellField = type.getDeclaredField("cells"); cellField.setAccessible(true);
        for (EnumFacing direction : EnumFacing.HORIZONTALS) {
            Object builder = ctor.newInstance(new BlockPos(20, 144, 20), direction, 30, 22, 66, -152);
            QueenDungeonBuilder.Plan plan = (QueenDungeonBuilder.Plan) layout.invoke(builder);
            IBlockState[] cells = (IBlockState[]) cellField.get(builder);
            require(plan.rooms.length == 4 && plan.entry.getY() == 145 && plan.home.getY() == 145);
            require(plan.arena.maxY - plan.arena.minY == 23 && plan.arena.maxX - plan.arena.minX == (direction.getAxis() == EnumFacing.Axis.X ? 67 : 61));
            for (int z = -152; z <= 66; z++) {
                require(get(cells, 0, 0, z) != null);
                for (int y=1; y<=2 && z<66; y++) require(get(cells, 0, y, z) == null || get(cells,0,y,z) == SpiderGate.BLOCK);
            }
            for (int i=0; i<plan.rooms.length; i++) {
                for (BlockPos spawn : plan.rooms[i].spawns) {
                    BlockPos d = spawn.subtract(new BlockPos(20, 144, 20));
                    EnumFacing right = direction.rotateY();
                    int x = d.getX()*right.getFrontOffsetX()+d.getZ()*right.getFrontOffsetZ();
                    int z = d.getX()*direction.getFrontOffsetX()+d.getZ()*direction.getFrontOffsetZ()-152;
                    require(get(cells,x,0,z) != null && get(cells,x,1,z) == null && get(cells,x,2,z) == null);
                }
            }
            int acid=0, lamps=0, sacs=0, moss=0;
            for (int z = -152; z <= 66; z++) for (int y = 0; y <= 22; y++) for (int x = -30; x <= 30; x++) {
                Block b=get(cells,x,y,z);
                require(b!=Blocks.WOOL && b!=Blocks.WATER && b!=Blocks.FLOWING_WATER && b!=Blocks.GLOWSTONE);
                if (b==LairDecor.PLAGUE_ACID) {
                    acid++;
                    require(y==1 && Math.abs(x)>=8 && get(cells,x,0,z)==LairDecor.PLAGUE_MOSS);
                    for (int[] step:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) require(get(cells,x+step[0],1,z+step[1]) != null);
                }
                if (b==LairDecor.PLAGUE_LAMP) { lamps++; require(get(cells,x,y+1,z)==LairDecor.CHAIN); }
                if (b==LairDecor.PLAGUE_SAC) sacs++;
                if (b==LairDecor.PLAGUE_MOSS) moss++;
            }
            require(acid>500 && lamps>100 && sacs>30 && moss>1000);
            checkPipeLayout(cells);
            System.out.printf("%s: %d acid cells, %d lamps, %d cocoons sections, %d mossy cobblestone blocks%n",direction,acid,lamps,sacs,moss);
            if (direction == EnumFacing.SOUTH) {
                Block[] palette = {null, LairDecor.PLAGUE_BRICK, LairDecor.PLAGUE_MOSS, Blocks.OBSIDIAN, LairDecor.PLAGUE_LIGHT,
                        LairDecor.PLAGUE_LAMP, LairDecor.CHAIN, LairDecor.PLAGUE_ACID, LairDecor.PLAGUE_SAC, Blocks.WEB,
                        LairDecor.BONE_HEAP, LairDecor.CHAINED_SKELETON, LairDecor.BONES};
                try (OutputStream out = new BufferedOutputStream(new FileOutputStream("build/plague-layout.bin"))) {
                    for (IBlockState state : cells) {
                        int index = java.util.Arrays.asList(palette).indexOf(state == null ? null : state.getBlock());
                        out.write(index < 0 ? 1 : index);
                    }
                }
            }
        }
    }
    static Block get(IBlockState[] cells,int x,int y,int z) {
        IBlockState s=cells[((z+152)*23+y)*61+x+30];
        return s==null?null:s.getBlock();
    }
    private static void checkPipeConnections() {
        PlaguePipe pipe = (PlaguePipe) LairDecor.PLAGUE_PIPE;
        for (int mask = 0; mask < 64; mask++) {
            java.util.Set<BlockPos> neighbours = new java.util.HashSet<>();
            for (EnumFacing face : PlaguePipe.FACES) {
                if ((mask & (1 << face.ordinal())) != 0) neighbours.add(BlockPos.ORIGIN.offset(face));
            }
            IBlockAccess world = (IBlockAccess) Proxy.newProxyInstance(IBlockAccess.class.getClassLoader(),
                    new Class<?>[] {IBlockAccess.class}, (proxy, method, args) -> {
                        if (!method.getName().equals("getBlockState")) throw new AssertionError(method);
                        return neighbours.contains(args[0]) ? pipe.getDefaultState() : Blocks.STONE.getDefaultState();
                    });
            IBlockState actual = pipe.getActualState(pipe.getStateFromMeta(0), world, BlockPos.ORIGIN);
            for (EnumFacing face : PlaguePipe.FACES) {
                require(PlaguePipe.on(actual, face) == neighbours.contains(BlockPos.ORIGIN.offset(face)));
            }
            require(pipe.getMetaFromState(actual) == 0);
        }
        System.out.println("Pipe: verified all 64 adjacent combinations.");
    }

    private static void checkPipeLayout(IBlockState[] cells) {
        java.util.Set<BlockPos> network = new java.util.HashSet<>();
        for (int z = -152; z <= 66; z++) for (int y = 0; y <= 22; y++) for (int x = -30; x <= 30; x++) {
            if (get(cells,x,y,z) != LairDecor.PLAGUE_PIPE) continue;
            require(z > -128 && z < -103 && y >= 2 && (y == 9 || Math.abs(x) >= 10));
            network.add(new BlockPos(x,y,z));
        }
        require(network.size() > 65);
        java.util.ArrayDeque<BlockPos> work = new java.util.ArrayDeque<>();
        BlockPos start = new BlockPos(0,9,-126);
        require(network.remove(start));
        work.add(start);
        while (!work.isEmpty()) {
            BlockPos pos = work.remove();
            for (EnumFacing face : PlaguePipe.FACES) {
                BlockPos neighbor = pos.offset(face);
                if (network.remove(neighbor)) work.add(neighbor);
            }
        }
        require(network.isEmpty());
    }

    static void require(boolean ok) { if(!ok) throw new AssertionError(); }
}
