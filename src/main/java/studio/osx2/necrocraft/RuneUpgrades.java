package studio.osx2.necrocraft;

import net.minecraft.item.ItemStack;

/**
 * One place that knows what a rune plate is: which plate belongs to which rune, whether a rune carries it, and how to
 * put it on or take it off. The old storages of Frost, Thorns and the six other runes stay as they are, so runes made
 * before the new table keep their plates.
 */
public final class RuneUpgrades {
    private RuneUpgrades() {}

    /** A single rune that can carry a plate. */
    public static boolean supports(ItemStack rune) {
        return !rune.isEmpty() && rune.getItem() == RuneItem.ITEM && rune.getCount() == 1
                && (FrostSocketStorage.isFrost(rune) || ThornsSocketStorage.isThorns(rune) || RuneInserts.eligible(rune));
    }

    public static boolean installed(ItemStack rune) {
        return FrostSocketStorage.installed(rune) || ThornsSocketStorage.installed(rune) || RuneInserts.installed(rune);
    }

    static void setInstalled(ItemStack rune, boolean on) {
        if (FrostSocketStorage.isFrost(rune)) FrostSocketStorage.setInstalled(rune, on);
        else if (ThornsSocketStorage.isThorns(rune)) ThornsSocketStorage.setInstalled(rune, on);
        else RuneInserts.setInstalled(rune, on);
    }

    /** True for any plate of any rune that is not already marked as something else. */
    public static boolean isPlate(ItemStack stack) {
        if (stack.isEmpty() || stack.hasTagCompound()) return false;
        return stack.getItem() == FrostSocketTable.INSERT || stack.getItem() == FrostSocketTable.THORNS_INSERT
                || stack.getItem() == RuneInserts.ITEM;
    }

    /** The plate this rune takes. */
    public static ItemStack plateFor(ItemStack rune) {
        if (FrostSocketStorage.isFrost(rune)) return new ItemStack(FrostSocketTable.INSERT);
        if (ThornsSocketStorage.isThorns(rune)) return new ItemStack(FrostSocketTable.THORNS_INSERT);
        int index = RuneInserts.index(RuneItem.kind(rune));
        return index < 0 ? ItemStack.EMPTY : new ItemStack(RuneInserts.ITEM, 1, index);
    }

    public static boolean fits(ItemStack rune, ItemStack plate) {
        ItemStack need = plateFor(rune);
        return isPlate(plate) && !need.isEmpty() && plate.getItem() == need.getItem() && plate.getMetadata() == need.getMetadata();
    }

    /** Language key of what the plate does for this rune. */
    public static String ruleKey(ItemStack rune) {
        if (FrostSocketStorage.isFrost(rune)) return "necrocraft.frost_socket.rule";
        if (ThornsSocketStorage.isThorns(rune)) return "necrocraft.thorns_socket.rule";
        int index = RuneInserts.index(RuneItem.kind(rune));
        return index < 0 ? "" : "necrocraft.rune_insert." + RuneInserts.NAMES[index] + ".rule";
    }
}