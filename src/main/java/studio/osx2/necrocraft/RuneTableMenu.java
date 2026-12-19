package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketSetSlot;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The rune table window. A rune goes in the left slot, its plate in the middle one, and the finished rune lies in the
 * result slot at once, like at a workbench or an anvil. A plated rune alone gives back the plain rune and its plate.
 */
public final class RuneTableMenu extends Container {
    public static final int ID = 9;
    public static final int RUNE = 0, PLATE = 1, OUT = 2, PLAYER_START = 3;
    /** What the window says; the screen reads it from the slots, so nothing extra has to travel. */
    public static final String HINT = "hint", NEED_RUNE = "need_rune", NONE = "none", NEED_PLATE = "need_plate",
            WRONG = "wrong", ALREADY = "already", INSTALL = "ready_install", REMOVE = "ready_remove";
    private final World world;
    private final BlockPos table;
    private final EntityPlayer owner;
    private final InventoryBasic bench = new InventoryBasic("rune.table", false, 3);
    private boolean removing;

    private RuneTableMenu(EntityPlayer player, World world, BlockPos table) {
        this.world = world;
        this.table = table;
        this.owner = player;
        addSlotToContainer(new Slot(bench, RUNE, 30, 50) {
            @Override public boolean isItemValid(ItemStack stack) { return !stack.isEmpty() && stack.getItem() == RuneItem.ITEM; }
            @Override public int getSlotStackLimit() { return 1; }
            @Override public void onSlotChanged() { super.onSlotChanged(); refresh(); }
        });
        addSlotToContainer(new Slot(bench, PLATE, 80, 50) {
            @Override public boolean isItemValid(ItemStack stack) { return RuneUpgrades.isPlate(stack); }
            @Override public void onSlotChanged() { super.onSlotChanged(); refresh(); }
        });
        addSlotToContainer(new Slot(bench, OUT, 134, 50) {
            @Override public boolean isItemValid(ItemStack stack) { return false; }
            @Override public ItemStack onTake(EntityPlayer taker, ItemStack stack) {
                if (!world.isRemote) pay(taker);
                return super.onTake(taker, stack);
            }
        });
        for (int row = 0; row < 3; ++row)
            for (int col = 0; col < 9; ++col)
                addSlotToContainer(new Slot(player.inventory, 9 + row * 9 + col, 8 + col * 18, 128 + row * 18));
        for (int col = 0; col < 9; ++col)
            addSlotToContainer(new Slot(player.inventory, col, 8 + col * 18, 186));
    }

    static RuneTableMenu open(EntityPlayer player, World world, int x, int y, int z) {
        RuneTableMenu menu = new RuneTableMenu(player, world, new BlockPos(x, y, z));
        return menu.canInteractWith(player) ? menu : null;
    }

    @Override public boolean canInteractWith(EntityPlayer player) {
        IBlockState state = world.getBlockState(table);
        return state.getBlock() == FrostSocketTable.BLOCK && !player.isSpectator()
                && player.getDistanceSq(table.getX() + .5, table.getY() + .5, table.getZ() + .5) <= 64;
    }

    /** What the window is saying now, from the two input slots. */
    public String state() {
        ItemStack rune = bench.getStackInSlot(RUNE), plate = bench.getStackInSlot(PLATE);
        if (rune.isEmpty()) return plate.isEmpty() ? HINT : NEED_RUNE;
        if (!RuneUpgrades.supports(rune)) return NONE;
        if (RuneUpgrades.installed(rune)) return plate.isEmpty() ? REMOVE : ALREADY;
        if (plate.isEmpty()) return NEED_PLATE;
        return RuneUpgrades.fits(rune, plate) ? INSTALL : WRONG;
    }

    public ItemStack runeInTable() { return bench.getStackInSlot(RUNE); }

    public boolean hasResult() { return !bench.getStackInSlot(OUT).isEmpty(); }

    /** Like a workbench: whenever the inputs change the finished rune lies in the result slot. */
    private void refresh() {
        if (world.isRemote) return;
        ItemStack result = ItemStack.EMPTY;
        String state = state();
        removing = REMOVE.equals(state);
        if (INSTALL.equals(state) || removing) {
            result = bench.getStackInSlot(RUNE).copy();
            RuneUpgrades.setInstalled(result, INSTALL.equals(state));
        }
        bench.setInventorySlotContents(OUT, result);
        // The game holds back slot updates while it answers a click, so the result is sent by hand.
        if (owner instanceof EntityPlayerMP)
            ((EntityPlayerMP) owner).connection.sendPacket(new SPacketSetSlot(windowId, OUT, result));
    }

    /** The result was taken: the plain rune is gone, and a plate is either used up or handed back. */
    private void pay(EntityPlayer taker) {
        ItemStack old = bench.getStackInSlot(RUNE);
        if (removing) {
            ItemStack plate = RuneUpgrades.plateFor(old);
            if (!plate.isEmpty() && !taker.inventory.addItemStackToInventory(plate)) taker.dropItem(plate, false);
        } else {
            bench.decrStackSize(PLATE, 1);
        }
        bench.setInventorySlotContents(RUNE, ItemStack.EMPTY);
        refresh();
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= inventorySlots.size()) return ItemStack.EMPTY;
        Slot slot = inventorySlots.get(index);
        if (!slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack source = slot.getStack();
        ItemStack original = source.copy();
        if (index < PLAYER_START) {
            if (!mergeItemStack(source, PLAYER_START, inventorySlots.size(), true)) return ItemStack.EMPTY;
        } else if (source.getItem() == RuneItem.ITEM) {
            if (!mergeItemStack(source, RUNE, RUNE + 1, false)) return ItemStack.EMPTY;
        } else if (RuneUpgrades.isPlate(source)) {
            if (!mergeItemStack(source, PLATE, PLATE + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (source.isEmpty()) slot.putStack(ItemStack.EMPTY); else slot.onSlotChanged();
        if (index == OUT) slot.onTake(player, source);
        return original;
    }

    @Override public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        if (!world.isRemote) {
            bench.setInventorySlotContents(OUT, ItemStack.EMPTY); // a result nobody paid for is never handed out
            clearContainer(player, world, bench);
        }
    }
}