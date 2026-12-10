package studio.osx2.necrocraft;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

/** Headless regression for furnishing persistence; real interaction needs a Minecraft world. */
public final class GoblinFurnishingStateCheck {
    public static void main(String[] args) {
        Bootstrap.register();

        for (int kind : new int[]{EntityGoblinProp.LAMP_POST, EntityGoblinProp.BRAZIER}) {
            EntityGoblinProp prop = load(kind, new NBTTagCompound());
            require(prop.isFurnishingLit(), "old saves start lit");
            NBTTagCompound off = new NBTTagCompound();
            off.setBoolean("FurnishingLit", false);
            require(!load(kind, saved(load(kind, off))).isFurnishingLit(), "off state persists");
        }

        for (int kind : new int[]{EntityGoblinProp.ORE_CART, EntityGoblinProp.STASH}) {
            NBTTagCompound state = new NBTTagCompound();
            state.setBoolean("Looted", kind == EntityGoblinProp.STASH);
            NBTTagList items = new NBTTagList();
            items.appendTag(slot(0, new ItemStack(Items.COAL, 7)));
            items.appendTag(slot(8, new ItemStack(Items.IRON_INGOT, 3)));
            items.appendTag(slot(9, new ItemStack(Items.DIAMOND, 1)));
            state.setTag("FurnishingItems", items);
            NBTTagCompound result = saved(load(kind, state));
            require(result.getBoolean("Looted") == (kind == EntityGoblinProp.STASH), "stash flag keeps its value");
            NBTTagList resultItems = result.getTagList("FurnishingItems", Constants.NBT.TAG_COMPOUND);
            require(resultItems.tagCount() == 2, "only the 9 storage slots may be restored");
            assertStack(resultItems, 0, 0, new ItemStack(Items.COAL, 7));
            assertStack(resultItems, 1, 8, new ItemStack(Items.IRON_INGOT, 3));
        }

        NBTTagCompound wild = saved(load(EntityGoblinProp.STASH, new NBTTagCompound()));
        require(!wild.getBoolean("Looted"), "old unopened stashes remain unopened");
        EntityGoblinProp recovered = load(EntityGoblinProp.STASH, new NBTTagCompound());
        recovered.emptied();
        require(saved(recovered).getBoolean("Looted"), "placed stashes cannot renew loot");

        NBTTagCompound full = new NBTTagCompound();
        full.setInteger("StoredGold", 4096);
        require(saved(load(EntityGoblinProp.GOLD_PILE, full)).getInteger("StoredGold") == 32, "gold cap");
        full.setInteger("StoredGold", -7);
        require(!saved(load(EntityGoblinProp.GOLD_PILE, full)).hasKey("StoredGold"), "reject negative gold");
        full.setInteger("StoredGold", 19);
        require(saved(load(EntityGoblinProp.GOLD_PILE, full)).getInteger("StoredGold") == 19, "gold survives save and reload");
        require(!saved(load(EntityGoblinProp.PEN, full)).hasKey("StoredGold"), "other props do not acquire gold state");
        System.out.println("GoblinFurnishingStateCheck passed.");
    }

    private static EntityGoblinProp load(int kind, NBTTagCompound nbt) {
        EntityGoblinProp prop = new EntityGoblinProp(null);
        nbt.setInteger("Kind", kind);
        prop.readEntityFromNBT(nbt);
        require(prop.kind() == kind, "kind must be preserved");
        return prop;
    }

    private static NBTTagCompound saved(EntityGoblinProp prop) {
        NBTTagCompound data = new NBTTagCompound();
        prop.writeEntityToNBT(data);
        return data;
    }

    private static NBTTagCompound slot(int index, ItemStack stack) {
        NBTTagCompound data = stack.writeToNBT(new NBTTagCompound());
        data.setByte("Slot", (byte) index);
        return data;
    }

    private static void assertStack(NBTTagList items, int i, int slot, ItemStack expected) {
        NBTTagCompound data = items.getCompoundTagAt(i);
        require((data.getByte("Slot") & 255) == slot, "slot index changed");
        require(ItemStack.areItemStacksEqual(expected, new ItemStack(data)), "item stack changed");
    }

    private static void require(boolean condition, String note) {
        if (!condition) throw new AssertionError(note);
    }
}
