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
        LairDecor.registerTile();
        checkValveMotion();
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
                for (int y=1; y<=2 && z<66; y++) require(get(cells, 0, y, z) == null || get(cells,0,y,z) == SpiderGate.BLOCK
                        || get(cells,0,y,z) == LairDecor.PLAGUE_MOAT && y == 1 && z >= -117 && z <= -114);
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
            checkPump(plan, cells);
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
        IBlockState s=state(cells,x,y,z);
        return s==null?null:s.getBlock();
    }
    static IBlockState state(IBlockState[] cells,int x,int y,int z) { return cells[((z+152)*23+y)*61+x+30]; }

    private static void checkPump(QueenDungeonBuilder.Plan plan, IBlockState[] cells) {
        final int front = -128;
        PlaguePumpRoom pump = plan.pump;
        require(pump != null && plan.rooms[0].spawns.length == 0);
        require(get(cells,-9,2,front+7) == LairDecor.PLAGUE_VALVE && get(cells,9,2,front+19) == LairDecor.PLAGUE_VALVE);
        require(pump.valveAt(pump.valve(0)) == 0 && pump.valveAt(pump.valve(1)) == 1 && pump.valveAt(plan.entry) < 0);
        for (int z = 1; z <= 24; z++) {
            boolean moat = z >= PlaguePumpRoom.MOAT_FIRST && z <= PlaguePumpRoom.MOAT_LAST;
            // Direct route to the gate; each station is reachable from the adjacent dry aisle.
            require(get(cells,0,1,front+z) == (moat ? LairDecor.PLAGUE_MOAT : null));
            if (moat) for (int x=-7; x<=7; x++) {
                require(get(cells,x,1,front+z) == LairDecor.PLAGUE_MOAT && get(cells,x,0,front+z) != null);
                require(get(cells,x,2,front+z) == null);
            }
        }
        for (int i=1; i<=8; i++) for (int y=1; y<=2; y++) {
            require(get(cells,-i,y,front+7) == null && get(cells,i,y,front+19) == null);
        }
        for (int z = 2; z <= 21; z++) for (int y = 2; y <= 9; y++) for (int x = -10; x <= 10; x++) {
            IBlockState s = state(cells,x,y,front+z);
            if (s == null || s.getBlock() != LairDecor.PLAGUE_PIPE) continue;
            int phase = s.getValue(PlaguePipe.FLOW);
            require(phase != 0 && phase == PlaguePumpRoom.flow(0,x,y,z));
            require(s.getBlock().getStateFromMeta(phase).getValue(PlaguePipe.FLOW) == phase);
            require(PlaguePumpRoom.flow(1,x,y,z) == (x <= 0 ? 0 : phase));
            require(PlaguePumpRoom.flow(2,x,y,z) == 0);
        }
        int t = PumpMotion.DURATION;
        require(!pump.begin(1,100) && pump.begin(0,100) && !pump.begin(0,101) && !pump.begin(1,101));
        pump = PlaguePumpRoom.read(pump.write());
        require(pump.forward == plan.pump.forward && pump.valve(0).equals(plan.pump.valve(0)));
        require(!pump.advance(99+t) && pump.advance(100+t) && pump.stage == PlaguePumpRoom.DRAINED);
        require(!pump.begin(0,200) && pump.begin(1,200) && !pump.advance(199+t));
        require(pump.advance(200+t) && !pump.advance(201+t));
        pump = PlaguePumpRoom.read(pump.write());
        require(pump.stage == PlaguePumpRoom.COMPLETE && !pump.begin(1,500));
        for (Block fixture : new Block[]{LairDecor.PLAGUE_GAUGE,LairDecor.PLAGUE_SIGHT,LairDecor.PLAGUE_OUTLET}) {
            for (EnumFacing f : EnumFacing.HORIZONTALS) for (boolean active : new boolean[]{true,false}) {
                IBlockState s = LairDecor.onWall(fixture,f).withProperty(LairDecor.PUMP_ACTIVE,active);
                require(fixture.getStateFromMeta(fixture.getMetaFromState(s)) == s);
            }
        }
        System.out.println("Pump: route, ordering, independent branches, indicator metadata and persisted stages verified.");
    }
    private static void checkValveMotion() {
        require(PumpMotion.angle(-1, true) == 0 && PumpMotion.angle(0, false) == 132);
        require(PumpMotion.angle(PumpMotion.TURN, true) == 138);
        require(PumpMotion.angle(PumpMotion.DURATION, true) == 132 && PumpMotion.angle(500, false) == 0);
        float previous = 0;
        for (int i = 1; i <= PumpMotion.DURATION * 20; i++) {
            float age = i / 20F;
            float angle = PumpMotion.angle(age, true);
            require(Math.abs(angle - previous) <= .7F);
            require(age <= PumpMotion.TURN ? angle >= previous - .001F : angle <= previous + .001F);
            require(Math.abs(angle + PumpMotion.angle(age, false) - 132) < .001F);
            previous = angle;
        }
        net.minecraft.nbt.NBTTagCompound saved = new net.minecraft.nbt.NBTTagCompound();
        saved.setBoolean("OpenPose", true);
        saved.setLong("TurnStart", 123);
        PumpValveTile tile = new PumpValveTile();
        tile.readFromNBT(saved);
        net.minecraft.nbt.NBTTagCompound roundTrip = tile.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
        require(roundTrip.getBoolean("OpenPose") && roundTrip.getLong("TurnStart") == 123);
        System.out.println("Valve: sampled motion, settling and persisted target verified.");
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
