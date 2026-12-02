package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cable network of the Gray Queen's generator room.
 *
 * <p>The player has to carry energy from the source battery to the generator. Every wire between two junctions has a
 * break that is closed with a connector, some wires are burnt through and cannot be repaired, and some junctions have
 * a spur that ends in a grounding plate: letting energy reach one of them is a short circuit. Only one route avoids
 * every ground and every burnt wire, and the player has exactly as many connectors as that route needs.
 *
 * <p>Cells are laid out on a lattice. {@code u} grows from the generator towards the source (local -x) and {@code v}
 * grows towards the gate (local +z).
 */
final class AbyssWiring {
    enum Kind { CABLE_X, CABLE_Z, NODE, SOURCE, GROUND, SCORCH, GENERATOR }

    static final class Cell {
        final int u, v, gap, index;
        final Kind kind;

        Cell(int index, int u, int v, Kind kind, int gap) {
            this.index = index;
            this.u = u;
            this.v = v;
            this.kind = kind;
            this.gap = gap;
        }

        BlockPos local() { return new BlockPos(-5 - u, 1, -22 + v); }
        boolean cable() { return kind == Kind.CABLE_X || kind == Kind.CABLE_Z; }
    }

    static final class State {
        final boolean[] live;
        final boolean connected, shorted;

        State(boolean[] live, boolean connected, boolean shorted) {
            this.live = live;
            this.connected = connected;
            this.shorted = shorted;
        }
    }

    private static final int STEP_U = 5, STEP_V = 4;
    private static final String SOURCE_EDGE = "S";
    /** Lattice nodes with a spur to a grounding plate: column, row, spur direction on u, spur direction on v. */
    private static final int[][] GROUNDED = {{0, 1, -1, 0}, {0, 2, -1, 0}, {1, -2, 0, -1}, {2, -2, 1, 0}, {2, -1, 1, 0}};
    private static final String[] BURNT = {"0,0-1,0", "1,0-2,0", "1,1-2,1"};
    /** The only route that works, from the source side to the generator. */
    private static final String[] ROUTE = {SOURCE_EDGE, "2,0-2,1", "2,1-2,2", "1,2-2,2", "1,1-1,2", "1,0-1,1",
            "1,-1-1,0", "0,-1-1,-1", "0,-1-0,0"};

    static final List<Cell> CELLS;
    static final int GAPS;
    static final int SOLUTION;
    static final int SOURCE_INDEX, GENERATOR_INDEX;
    private static final Map<Integer, Integer> BY_POSITION = new HashMap<>();
    private static final Map<String, Integer> GAP_OF_EDGE = new HashMap<>();

    static {
        List<Cell> cells = new ArrayList<>();
        int gaps = 0;
        int generator = -1, source = -1;
        for (int c = 0; c <= 2; c++) {
            for (int r = -2; r <= 2; r++) {
                boolean center = c == 0 && r == 0;
                if (center) generator = cells.size();
                cells.add(new Cell(cells.size(), c * STEP_U, r * STEP_V, center ? Kind.GENERATOR : Kind.NODE, -1));
            }
        }
        int edgeNumber = 0;
        for (int c = 0; c <= 2; c++) {
            for (int r = -2; r <= 2; r++) {
                if (c < 2) gaps = edge(cells, gaps, c, r, c + 1, r, edgeNumber++);
                if (r < 2) gaps = edge(cells, gaps, c, r, c, r + 1, edgeNumber++);
            }
        }
        for (int k = 1; k <= 4; k++) {
            boolean broken = k == 2;
            if (broken) GAP_OF_EDGE.put(SOURCE_EDGE, gaps);
            cells.add(new Cell(cells.size(), 2 * STEP_U + k, 0, Kind.CABLE_X, broken ? gaps++ : -1));
        }
        source = cells.size();
        cells.add(new Cell(source, 3 * STEP_U, 0, Kind.SOURCE, -1));
        for (int[] node : GROUNDED) {
            int u = node[0] * STEP_U, v = node[1] * STEP_V;
            Kind wire = node[2] != 0 ? Kind.CABLE_X : Kind.CABLE_Z;
            for (int k = 1; k <= 2; k++) cells.add(new Cell(cells.size(), u + node[2] * k, v + node[3] * k, wire, -1));
            cells.add(new Cell(cells.size(), u + node[2] * 3, v + node[3] * 3, Kind.GROUND, -1));
        }
        CELLS = Collections.unmodifiableList(cells);
        GAPS = gaps;
        SOURCE_INDEX = source;
        GENERATOR_INDEX = generator;
        int solution = 0;
        for (String edge : ROUTE) solution |= 1 << GAP_OF_EDGE.get(edge);
        SOLUTION = solution;
        for (Cell cell : cells) BY_POSITION.put(key(cell.u, cell.v), cell.index);
    }

    private AbyssWiring() {}

    private static int edge(List<Cell> cells, int gaps, int c1, int r1, int c2, int r2, int number) {
        String name = c1 + "," + r1 + "-" + c2 + "," + r2;
        boolean horizontal = r1 == r2;
        boolean burnt = false;
        for (String edge : BURNT) burnt |= edge.equals(name);
        int length = horizontal ? 4 : 3;
        int slot = horizontal && number % 2 == 1 ? 2 : 1;
        for (int k = 1; k <= length; k++) {
            int u = c1 * STEP_U + (horizontal ? k : 0), v = r1 * STEP_V + (horizontal ? 0 : k);
            Kind wire = horizontal ? Kind.CABLE_X : Kind.CABLE_Z;
            if (k - 1 == slot) {
                if (burnt) {
                    cells.add(new Cell(cells.size(), u, v, Kind.SCORCH, -1));
                } else {
                    GAP_OF_EDGE.put(name, gaps);
                    cells.add(new Cell(cells.size(), u, v, wire, gaps++));
                }
            } else {
                cells.add(new Cell(cells.size(), u, v, wire, -1));
            }
        }
        return gaps;
    }

    private static int key(int u, int v) { return (u + 64) * 256 + (v + 64); }

    /** Gap index for a lattice edge such as {@code "2,0-2,1"} or {@code "S"}; -1 when the edge is burnt or unknown. */
    static int gapForEdge(String edge) {
        Integer gap = GAP_OF_EDGE.get(edge);
        return gap == null ? -1 : gap;
    }

    /** Gap indices of the working route, source side first. */
    static int[] solutionGaps() {
        int[] result = new int[ROUTE.length];
        for (int i = 0; i < ROUTE.length; i++) result[i] = GAP_OF_EDGE.get(ROUTE[i]);
        return result;
    }

    static Cell gapCell(int gap) {
        for (Cell cell : CELLS) if (cell.gap == gap) return cell;
        return null;
    }

    private static boolean conducts(Cell cell, int bridged) {
        switch (cell.kind) {
            case SCORCH: return false;
            case CABLE_X:
            case CABLE_Z: return cell.gap < 0 || (bridged >> cell.gap & 1) != 0;
            default: return true;
        }
    }

    private static boolean links(Cell cell, int du, int dv) {
        switch (cell.kind) {
            case CABLE_X: return du != 0;
            case CABLE_Z: return dv != 0;
            default: return true;
        }
    }

    /** Follows the energy from the source through every closed connection. */
    static State evaluate(int bridged) {
        boolean[] live = new boolean[CELLS.size()];
        int[] queue = new int[CELLS.size()];
        int head = 0, tail = 0;
        queue[tail++] = SOURCE_INDEX;
        live[SOURCE_INDEX] = true;
        boolean connected = false, shorted = false;
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (head < tail) {
            Cell cell = CELLS.get(queue[head++]);
            if (cell.kind == Kind.GENERATOR) connected = true;
            if (cell.kind == Kind.GROUND) shorted = true;
            for (int[] step : around) {
                Integer next = BY_POSITION.get(key(cell.u + step[0], cell.v + step[1]));
                if (next == null || live[next]) continue;
                Cell other = CELLS.get(next);
                if (!conducts(other, bridged) || !links(cell, step[0], step[1]) || !links(other, -step[0], -step[1])) continue;
                live[next] = true;
                queue[tail++] = next;
            }
        }
        return new State(live, connected, shorted);
    }

    /** Block for a cell. The generator itself is placed by the light room. */
    static IBlockState state(Cell cell, boolean live, boolean bridged, EnumFacing right, EnumFacing forward) {
        switch (cell.kind) {
            case CABLE_X:
            case CABLE_Z:
                int mode = cell.gap >= 0 && !bridged ? 1 : live ? 2 : 0;
                return AbyssControls.cable(cell.kind == Kind.CABLE_X ? right : forward, mode);
            case NODE: return LairDecor.GREY_CAGE.getDefaultState().withProperty(LairDecor.LIT, live);
            case SOURCE: return LairDecor.GREY_CAGE.getDefaultState().withProperty(LairDecor.LIT, true);
            case GROUND: return Blocks.IRON_TRAPDOOR.getDefaultState();
            case SCORCH: return Blocks.COAL_BLOCK.getDefaultState();
            default: return null;
        }
    }

    static IBlockState initialState(Cell cell, EnumFacing right, EnumFacing forward) {
        return state(cell, false, false, right, forward);
    }
}
