package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.world.World;

public final class GoblinKitchenMenu extends Container {
    public static final int ID = 8;
    private final EntityGoblinProp pot;
    private int selected = -1;
    private int locked = 0;
    private GoblinKitchenMenu(EntityGoblinProp pot) { this.pot = pot; }
    public static GoblinKitchenMenu open(EntityPlayer player, World world, int target) {
        Entity e = world.getEntityByID(target);
        if (!(e instanceof EntityGoblinProp)) return null;
        GoblinKitchenMenu menu = new GoblinKitchenMenu((EntityGoblinProp)e);
        return menu.canInteractWith(player) ? menu : null;
    }
    public int selected() { return selected; }
    public boolean busy() { return locked != 0; }
    @Override public boolean canInteractWith(EntityPlayer player) {
        return !pot.isDead && pot.kind() == EntityGoblinProp.CAULDRON && !player.isSpectator()
            && player.world == pot.world && player.getDistanceSq(pot) <= 64D;
    }
    @Override public boolean enchantItem(EntityPlayer player, int action) {
        return !pot.world.isRemote && canInteractWith(player) && pot.kitchen().choose(action, player);
    }
    @Override public void addListener(IContainerListener listener) {
        super.addListener(listener);
        listener.sendWindowProperty(this, 0, pot.kitchen().recipeId());
        listener.sendWindowProperty(this, 1, pot.kitchen().canChoose() ? 0 : 1);
    }
    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (pot.world.isRemote) return;
        int next = pot.kitchen().recipeId(), busy = pot.kitchen().canChoose() ? 0 : 1;
        for (IContainerListener listener : listeners) {
            if (next != selected) listener.sendWindowProperty(this, 0, next);
            if (busy != locked) listener.sendWindowProperty(this, 1, busy);
        }
        selected = next;
        locked = busy;
    }
    @Override public void updateProgressBar(int id, int value) {
        if (id == 0) selected = value;
        if (id == 1) locked = value;
    }
}
