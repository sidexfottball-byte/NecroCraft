package studio.osx2.necrocraft;

public final class IgrisMusicCheck {
    public static void main(String[] args) {
        GateData.Gate gate = new GateData.Gate();
        gate.id = 3;
        gate.rank = GateRules.COUNT - 1;
        gate.built = true;
        int[] last = gate.rooms()[gate.rooms().length - 1];
        double x = gate.id * GateRules.SPACING + .5, y = GateRules.FLOOR + 1;
        check(GateSystem.igrisRoomBounds(gate) == null, "Before clearing halls");
        gate.stage = gate.rooms().length - 1;
        int[] room = GateSystem.igrisRoomBounds(gate);
        check(room != null, "Boss hall unlocked");
        check(!GateRules.insideRoom(gate.id, room, x, y, last[0] - 1), "Before entrance");
        check(GateRules.insideRoom(gate.id, room, x, y, last[0] + 1), "Entry");
        check(!GateRules.insideRoom(gate.id, room, x + GateRules.SPACING, y, last[0] + 1), "Other instance");
        check(!GateRules.insideRoom(gate.id, room, x, y, last[1] + 2), "After room");
        gate.cleared = true;
        check(GateSystem.igrisRoomBounds(gate) == null, "Boss defeated");
        gate.cleared = false;
        gate.marshal = true;
        check(GateSystem.igrisRoomBounds(gate) == null, "Bellion untouched");
        gate.marshal = false; gate.trial = true; gate.stage = 1;
        check(GateSystem.igrisRoomBounds(gate) != null, "Igris trial");
        gate.broken = true;
        check(GateSystem.igrisRoomBounds(gate) == null, "Broken gate");
        System.out.println("Igris music room checks passed");
    }
    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
    }
}
