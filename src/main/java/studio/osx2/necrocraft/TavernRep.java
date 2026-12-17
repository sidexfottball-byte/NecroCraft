package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;

/**
 * Standing with the Copper Mug. Points come from jobs off the board, beaten raids, rescued squads and wins in the shadow
 * arena. Four ranks: a higher one hires residents for less, is greeted by name and is poured the better drinks.
 */
public final class TavernRep {
    private static final String KEY = "NecroTavernRep";
    public static final int[] AT = {0, 60, 180, 400};
    private static final int[] HIRE = {8, 6, 5, 3};
    public static final int JOB = 12, HARD_JOB = 25, QUEEN_JOB = 60, RAID = 40, RESCUE = 70, ARENA = 15;

    private TavernRep() {}

    private static NBTTagCompound book(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

    public static int points(EntityPlayer player) { return Math.max(0, book(player).getInteger(KEY)); }

    public static int rank(int points) {
        int rank = 0;
        for (int i = 1; i < AT.length; i++) if (points >= AT[i]) rank = i;
        return rank;
    }

    public static int rank(EntityPlayer player) { return rank(points(player)); }

    static int hireCost(EntityPlayer player) { return HIRE[rank(player)]; }

    static void add(EntityPlayer player, int amount) {
        if (player.world.isRemote || amount <= 0) return;
        int before = points(player), after = Math.min(100000, before + amount);
        book(player).setInteger(KEY, after);
        player.sendMessage(new TextComponentTranslation("necrocraft.rep.gain", amount, after).setStyle(new Style().setColor(TextFormatting.AQUA)));
        if (rank(after) > rank(before)) {
            player.sendMessage(new TextComponentTranslation("necrocraft.rep.up", new TextComponentTranslation("necrocraft.rep." + rank(after)), HIRE[rank(after)])
                    .setStyle(new Style().setColor(TextFormatting.GOLD).setBold(true)));
            player.world.playSound(null, player.getPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, .8F, 1F);
        }
    }
}
