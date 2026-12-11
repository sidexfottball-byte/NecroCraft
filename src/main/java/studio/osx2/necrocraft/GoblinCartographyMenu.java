package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import studio.osx2.necrocraft.client.GoblinCartographyScreen;
import studio.osx2.necrocraft.client.GoblinShopScreen;

/** Each open table window has its own temporary ingredients and result. Only the server draws a real map. */
public final class GoblinCartographyMenu extends Container {
    public static final int ID = 0;
    public static final int DRAW = 0;
    public static final int NO_RAVINE = 1, WRONG_DIMENSION = 2;
    private static final int OUT = 3, PLAYER_START = 4;
    private final EntityGoblinProp table;
    private final InventoryBasic materials = new InventoryBasic("goblin.cartography", false, 4);
    private int status, lastStatus = -1;

    private GoblinCartographyMenu(EntityPlayer player, EntityGoblinProp table) {
        this.table = table;
        int[] x = {18, 66, 114, 178};
        for (int i = 0; i < x.length; ++i) {
            final int index = i;
            addSlotToContainer(new Slot(materials, i, x[i], 52) {
                @Override public boolean isItemValid(ItemStack stack) { return accepts(index, stack); }
                @Override public void onSlotChanged() {
                    super.onSlotChanged();
                    if (index != OUT && !table.world.isRemote) status = 0;
                }
            });
        }
        for (int row = 0; row < 3; ++row)
            for (int col = 0; col < 9; ++col)
                addSlotToContainer(new Slot(player.inventory, 9 + row * 9 + col, 24 + col * 18, 129 + row * 18));
        for (int col = 0; col < 9; ++col)
            addSlotToContainer(new Slot(player.inventory, col, 24 + col * 18, 187));
    }

    private static boolean accepts(int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        switch (slot) {
            case 0: return stack.getItem() == Items.MAP || stack.getItem() == GoblinDecor.RAVINE_MAP_DRAFT;
            case 1: return stack.getItem() == Items.DYE && stack.getMetadata() == 0;
            case 2: return stack.getItem() == Items.GOLD_NUGGET;
            default: return false;
        }
    }

    public boolean hasDraft() { return materials.getStackInSlot(0).getItem() == GoblinDecor.RAVINE_MAP_DRAFT; }

    public boolean hasResult() { return !materials.getStackInSlot(OUT).isEmpty(); }

    public boolean canDraw() {
        return !hasResult() && accepts(0, materials.getStackInSlot(0))
                && (hasDraft() || accepts(1, materials.getStackInSlot(1)) && accepts(2, materials.getStackInSlot(2)));
    }

    public int getStatus() { return status; }

    @Override public boolean canInteractWith(EntityPlayer player) {
        return !table.isDead && table.kind() == EntityGoblinProp.MAP_TABLE && !player.isSpectator()
                && player.world == table.world && player.getDistanceSq(table) <= 64;
    }

    @Override public boolean enchantItem(EntityPlayer player, int action) {
        if (table.world.isRemote || action != DRAW || !canInteractWith(player) || !canDraw()) return false;
        if (table.world.provider.getDimension() != 0) {
            status = WRONG_DIMENSION;
        } else {
            ItemStack result = GoblinFurnishingUses.makeRavineMap(table);
            if (result.isEmpty()) {
                status = NO_RAVINE;
            } else {
                boolean oldDraft = hasDraft();
                materials.decrStackSize(0, 1);
                if (!oldDraft) {
                    materials.decrStackSize(1, 1);
                    materials.decrStackSize(2, 1);
                }
                materials.setInventorySlotContents(OUT, result);
                status = 0;
            }
        }
        detectAndSendChanges();
        return true;
    }

    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (lastStatus != status) {
            for (IContainerListener listener : listeners) listener.sendWindowProperty(this, 0, status);
            lastStatus = status;
        }
    }

    @Override public void updateProgressBar(int id, int value) { if (id == 0) status = value; }

    @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= inventorySlots.size()) return ItemStack.EMPTY;
        Slot slot = inventorySlots.get(index);
        if (!slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack source = slot.getStack();
        ItemStack original = source.copy();
        if (index < PLAYER_START) {
            if (!mergeItemStack(source, PLAYER_START, inventorySlots.size(), true)) return ItemStack.EMPTY;
        } else {
            boolean moved = false;
            for (int i = 0; i < OUT; ++i)
                if (accepts(i, source) && mergeItemStack(source, i, i + 1, false)) { moved = true; break; }
            if (!moved) return ItemStack.EMPTY;
        }
        if (source.isEmpty()) slot.putStack(ItemStack.EMPTY); else slot.onSlotChanged();
        slot.onTake(player, source);
        return original;
    }

    @Override public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        if (!table.world.isRemote) clearContainer(player, table.world, materials);
    }

    public static final class Handler implements IGuiHandler {
        private GoblinCartographyMenu open(int id, EntityPlayer player, World world, int x) {
            if (id != ID) return null;
            Entity entity = world.getEntityByID(x);
            if (!(entity instanceof EntityGoblinProp)) return null;
            GoblinCartographyMenu menu = new GoblinCartographyMenu(player, (EntityGoblinProp) entity);
            return menu.canInteractWith(player) ? menu : null;
        }

        private GoblinShopMenu shop(EntityPlayer player,World world,int x){
            Entity entity=world.getEntityByID(x);
            if(!(entity instanceof EntityGoblinTrader))return null;
            GoblinShopMenu window=new GoblinShopMenu(player,(EntityGoblinTrader)entity);
            return window.canInteractWith(player)?window:null;
        }

        @Override public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
            if (id == GoblinKitchenMenu.ID) return GoblinKitchenMenu.open(player, world, x);
            if (id == GoblinBannerMenu.ID) return GoblinBannerMenu.open(player, world, x);
            return id==GoblinShopMenu.ID?shop(player,world,x):open(id, player, world, x);
        }

        @Override public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
            if (id == GoblinKitchenMenu.ID) {
                GoblinKitchenMenu menu = GoblinKitchenMenu.open(player, world, x);
                return menu == null ? null : new studio.osx2.necrocraft.client.GoblinKitchenScreen(menu);
            }
            if (id == GoblinBannerMenu.ID) {
                GoblinBannerMenu menu = GoblinBannerMenu.open(player, world, x);
                return menu == null ? null : new studio.osx2.necrocraft.client.GoblinBannerScreen(menu);
            }
            if(id==GoblinShopMenu.ID){
                GoblinShopMenu window=shop(player,world,x);
                return window==null?null:new GoblinShopScreen(window);
            }
            GoblinCartographyMenu menu = open(id, player, world, x);
            return menu == null ? null : new GoblinCartographyScreen(menu);
        }
    }
}
