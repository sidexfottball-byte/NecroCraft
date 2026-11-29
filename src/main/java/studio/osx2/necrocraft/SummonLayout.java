package studio.osx2.necrocraft;

/** Five shortcuts, zero is empty. Moves an existing assignment rather than duplicating it. */
public final class SummonLayout {
    public static final int SLOTS=5;
    private SummonLayout() {}
    public static boolean validSlot(int slot) { return slot>=0 && slot<SLOTS; }
    public static void assign(int[] slots,int slot,int code) {
        if (!validSlot(slot) || code<0 || slots.length!=SLOTS) return;
        for(int i=0;code!=0 && i<SLOTS;i++) if(i!=slot && slots[i]==code) {
            slots[i]=slots[slot];
            break;
        }
        slots[slot]=code;
    }
}
