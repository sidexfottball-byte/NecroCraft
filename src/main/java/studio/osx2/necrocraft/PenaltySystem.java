package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Third timeout sends the player to the worm. Reject obsolete hunters on load. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PenaltySystem {
    private static final String HUNTER_TAG = "NecroCraftHunter";

    private PenaltySystem() {}

    static void punish(EntityPlayerMP player, NBTTagCompound book, int missed) {
        if(missed>=3)apply(player,book,3);
    }

    static void apply(EntityPlayerMP player, NBTTagCompound book, int stage) {
        if(stage==3)PenaltyZone.sentence(book);
    }

    /** The System's animated window, and the same line kept in chat. Its heading is the key with ".title". */
    static void announce(EntityPlayerMP player, String key, Object... args) {
        announce(player, 0, key, args);
    }

    /** Only real openings select the spatial cue, and only for the recipient who gets it. */
    static void announceOpening(EntityPlayerMP player, WorldServer world, BlockPos at, String key, Object... args) {
        announce(player, NoticeCues.opening(player, world, at) ? NoticeCues.SPATIAL_OPEN : 0, key, args);
    }

    private static void announce(EntityPlayerMP player, int flags, String key, Object... args) {
        int kind = tone(key);
        TextComponentTranslation line = new TextComponentTranslation(key, args);
        line.getStyle().setColor(kind == 1 ? TextFormatting.RED : kind == 2 ? TextFormatting.GREEN
                : kind == 3 ? TextFormatting.LIGHT_PURPLE : TextFormatting.AQUA);
        BestiaryProgressNetwork.sendNotice(player, kind | flags, new TextComponentTranslation(key + ".title", args), line);
        player.sendMessage(line);
    }

    /** 0 news, 1 danger, 2 victory, 3 the Monarch and the named shadows. */
    static int tone(String key) {
        if (key.startsWith("necrocraft.monarch.") || key.startsWith("necrocraft.bellion.") || key.startsWith("necrocraft.named.")) return 3;
        if (key.endsWith("debt_paid") || key.endsWith("hunter_slain") || key.endsWith("zone_survived") || key.endsWith("zone_freed") || key.endsWith("worm_killed") || key.endsWith("heart_stopped") || key.endsWith("gate.cleared") || key.endsWith("deserter.saved"))
            return 2;
        if (key.startsWith("necrocraft.penalty.") || key.endsWith("gate.break") || key.endsWith("gate.defeated") || key.endsWith("deserter.caught") || key.endsWith("deserter.escaped")) return 1;
        return 0;
    }

    static void clear(EntityPlayerMP player, NBTTagCompound book) {
        book.setInteger("Offence", 0);
        book.setInteger("Debt", 0);
        book.setBoolean("Hunter", false);
        book.removeTag("Penalty");
        book.removeTag("Failures");
        book.removeTag("QuestNotice");
        PenaltyZone.pardon(player, book);
    }

    @SubscribeEvent
    public static void join(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote || !event.getEntity().getEntityData().hasKey(HUNTER_TAG)) return;
        event.setCanceled(true);
    }

}
