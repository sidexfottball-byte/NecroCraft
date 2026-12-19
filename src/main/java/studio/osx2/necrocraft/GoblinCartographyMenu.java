package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketSetSlot;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import studio.osx2.necrocraft.client.GoblinCartographyScreen;
import studio.osx2.necrocraft.client.GoblinShopScreen;

/** Each open table window has its own temporary ingredients and result. Only the server draws a real map. */
public final class GoblinCartographyMenu extends Container {
    public static final int ID = 0;
    public static final int DRAW = 0, RUNE = 1;
    public static final int NO_RAVINE = 1, WRONG_DIMENSION = 2, NO_TEMPLE = 3;
    private static final int OUT = 3, PLAYER_START = 4;
    private final EntityGoblinProp table;
    private final InventoryBasic materials = new InventoryBasic("goblin.cartography", false, 4);
    private int status, lastStatus = -1;
    private final EntityPlayer owner;

    private GoblinCartographyMenu(EntityPlayer player, EntityGoblinProp table) {
        this.table = table;
        this.owner = player;
        int[] x = {18, 66, 114};
        for (int i = 0; i < x.length; ++i) {
            final int index = i;
            addSlotToContainer(new Slot(materials, i, x[i], 52) {
                @Override public boolean isItemValid(ItemStack stack) { return accepts(index, stack); }
                @Override public void onSlotChanged() {
                    super.onSlotChanged();
                    if (!table.world.isRemote) refresh();
                }
            });
        }
        addSlotToContainer(new Slot(materials, OUT, 178, 52) {
            @Override public boolean isItemValid(ItemStack stack) { return false; }
            // The slot shows a cheap stand-in; the real map is only drawn at the moment somebody takes it.
            @Override public ItemStack decrStackSize(int amount) {
                if (!table.world.isRemote) {
                    ItemStack real = build();
                    if (real.isEmpty()) { refresh(); return ItemStack.EMPTY; }
                    materials.setInventorySlotContents(OUT, real);
                }
                return super.decrStackSize(amount);
            }
            @Override public ItemStack onTake(EntityPlayer taker, ItemStack stack) {
                if (!table.world.isRemote) { consume(); refresh(); }
                return super.onTake(taker, stack);
            }
        });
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
            case 1: return ink(stack) || amethyst(stack);
            case 2: return stack.getItem() == Items.GOLD_NUGGET;
            default: return false;
        }
    }

    private static boolean ink(ItemStack stack) { return stack.getItem() == Items.DYE && stack.getMetadata() == 0; }

    private static boolean amethyst(ItemStack stack) { return stack.getItem() == RuneAmethyst.ITEM; }

    public boolean hasDraft() { return materials.getStackInSlot(0).getItem() == GoblinDecor.RAVINE_MAP_DRAFT; }

    public boolean hasResult() { return !materials.getStackInSlot(OUT).isEmpty(); }

    public boolean canDraw() {
        return !hasResult() && accepts(0, materials.getStackInSlot(0))
                && (hasDraft() || ink(materials.getStackInSlot(1)) && accepts(2, materials.getStackInSlot(2)));
    }

    /** A rune temple map: a blank map, a rune amethyst and a gold nugget. */
    public boolean canRune() {
        return !hasResult() && materials.getStackInSlot(0).getItem() == Items.MAP
                && amethyst(materials.getStackInSlot(1)) && accepts(2, materials.getStackInSlot(2));
    }

    public int getStatus() { return status; }

    @Override public boolean canInteractWith(EntityPlayer player) {
        return !table.isDead && table.kind() == EntityGoblinProp.MAP_TABLE && !player.isSpectator()
                && player.world == table.world && player.getDistanceSq(table) <= 64;
    }

    private boolean usedDraft, usedRune;
    private Boolean ravineKnown;

    /** The plain stand-in for the map that will be drawn on taking. */
    private ItemStack preview() {
        ItemStack stand = new ItemStack(Items.FILLED_MAP);
        stand.setTranslatableName(usedRune ? "necrocraft.rune_map.name" : "goblin.cartography.map.ravine.name");
        return stand;
    }

    /** The real map, drawn once, when it is taken. */
    private ItemStack build() {
        if (!(owner instanceof net.minecraft.entity.player.EntityPlayerMP) || table.world.provider.getDimension() != 0) return ItemStack.EMPTY;
        return usedRune
                ? RuneTempleLocator.makeMap((net.minecraft.world.WorldServer) table.world, (net.minecraft.entity.player.EntityPlayerMP) owner, table.getPosition())
                : GoblinFurnishingUses.makeRavineMap(table);
    }

    /** Like a workbench: whenever the ingredients change the finished map lies in the result slot. Taking it pays for it. */
    private void refresh() {
        if (table.world.isRemote) return;
        materials.setInventorySlotContents(OUT, ItemStack.EMPTY);
        ItemStack result = ItemStack.EMPTY;
        int state = 0;
        usedRune = canRune();
        usedDraft = hasDraft();
        if (usedRune || canDraw()) {
            if (table.world.provider.getDimension() != 0 || !(owner instanceof net.minecraft.entity.player.EntityPlayerMP)) {
                state = WRONG_DIMENSION;
            } else if (usedRune) {
                if (RuneTempleLocator.available((net.minecraft.world.WorldServer) table.world,
                        (net.minecraft.entity.player.EntityPlayerMP) owner, table.getPosition())) result = preview();
                else state = NO_TEMPLE;
            } else {
                if (ravineKnown == null) ravineKnown = GoblinCommand.findVillage(table.world, table.getPosition(), 150) != null;
                if (ravineKnown) result = preview();
                else state = NO_RAVINE;
            }
        }
        status = state;
        materials.setInventorySlotContents(OUT, result);
        // Like the workbench: the game holds back slot updates while it answers a click, so the result is sent by hand,
        // and the finished map shows up the moment the ingredients are in.
        if (owner instanceof net.minecraft.entity.player.EntityPlayerMP)
            ((net.minecraft.entity.player.EntityPlayerMP) owner).connection.sendPacket(new SPacketSetSlot(windowId, OUT, result));
    }

    private void consume() {
        if (usedRune) {
            materials.decrStackSize(0, 1);
            materials.decrStackSize(1, 1);
            materials.decrStackSize(2, 1);
        } else {
            materials.decrStackSize(0, 1);
            if (!usedDraft) {
                materials.decrStackSize(1, 1);
                materials.decrStackSize(2, 1);
            }
        }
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
        if (index == OUT && !table.world.isRemote) {
            ItemStack real = build();
            if (real.isEmpty()) { refresh(); return ItemStack.EMPTY; }
            slot.putStack(real);
        }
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
        if (!table.world.isRemote) {
            materials.setInventorySlotContents(OUT, ItemStack.EMPTY); // a map nobody paid for is never handed out
            clearContainer(player, table.world, materials);
        }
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
            if (id == RuneTableMenu.ID) return RuneTableMenu.open(player, world, x, y, z);
            return id==GoblinShopMenu.ID?shop(player,world,x):open(id, player, world, x);
        }

        @Override public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
            if (id == GoblinKitchenMenu.ID) {
                GoblinKitchenMenu menu = GoblinKitchenMenu.open(player, world, x);
                return menu == null ? null : new studio.osx2.necrocraft.client.GoblinKitchenScreen(menu);
            }
            if (id == RuneTableMenu.ID) {
                RuneTableMenu menu = RuneTableMenu.open(player, world, x, y, z);
                return menu == null ? null : new studio.osx2.necrocraft.client.RuneTableScreen(menu);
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
