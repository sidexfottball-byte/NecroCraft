package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Shared puzzle solution; inventory delivery and entitlement are personal, never a shared item entity. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RuneSites {
    private static final String EARNED = "RuneDiscoveries", PENDING = "RuneDeliveries";

    static void build(WorldServer w, BlockPos center, int meta) {
        if (RuneItem.active(meta)) RunePuzzleRooms.build(w,center,meta);
    }

    @SubscribeEvent public static void take(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntityPlayer() instanceof EntityPlayerMP) || e.getHand() != EnumHand.MAIN_HAND) return;
        EntityPlayerMP player = (EntityPlayerMP)e.getEntityPlayer();
        if (player.isSpectator() || !player.isEntityAlive() || player.getDistanceSqToCenter(e.getPos()) > 36) return;
        WorldServer w = player.getServerWorld();
        int meta = RunePuzzleRooms.atAltar(w,e.getPos());
        if (RuneItem.decommissioned(meta)){e.setCanceled(true);retiredSource(player);return;}
        if (!RuneItem.active(meta)) return;
        e.setCanceled(true);
        if (meta == 13 || meta == 14) {
            tell(player,"boss");
            return;
        }
        BlockPos center = e.getPos().subtract(RunePuzzleRooms.altar(BlockPos.ORIGIN));
        if (RuneSentinel.locked(RunePuzzleRooms.get(w).room(center))) {tell(player,"sentinel");return;}
        if (!RunePuzzleRooms.earned(w,center,player)) tell(player,"unsolved");
        else if (!award(player,meta)) tell(player,"claimed");
    }

    static void retiredSource(EntityPlayerMP p){tell(p,"source_retired");}

    private static void tell(EntityPlayerMP p,String key) {
        p.sendStatusMessage(new TextComponentTranslation("necrocraft.rune."+key),true);
    }

    static int earnedMask(BestiaryProgress progress) {
        return progress.system.getInteger(EARNED);
    }

    static boolean award(EntityPlayerMP player, int meta) {
        if (!RuneItem.active(meta) || player.isSpectator()) return false;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return false;
        NBTTagCompound book = progress.system;
        int bit = 1 << meta;
        if ((book.getInteger(EARNED) & bit) != 0) return false;
        book.setInteger(EARNED,book.getInteger(EARNED) | bit);
        book.setInteger(PENDING,book.getInteger(PENDING) | bit);
        if (!deliver(player,book,meta)) tell(player,"pending");
        return true;
    }

    private static boolean deliver(EntityPlayerMP p, NBTTagCompound book, int meta) {
        int free = p.inventory.getFirstEmptyStack();
        if (free < 0 || !p.isEntityAlive()) return false;
        p.inventory.setInventorySlotContents(free,new ItemStack(RuneItem.ITEM,1,meta));
        book.setInteger(PENDING,book.getInteger(PENDING) & ~(1 << meta));
        p.inventory.markDirty();
        p.inventoryContainer.detectAndSendChanges();
        RuneItem.acquired(p,meta);
        return true;
    }

    @SubscribeEvent public static void retry(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof EntityPlayerMP)
                || e.player.ticksExisted%20 != 0 || !e.player.isEntityAlive() || e.player.isSpectator()) return;
        EntityPlayerMP p = (EntityPlayerMP)e.player;
        BestiaryProgress progress = BestiaryProgress.get(p);
        if (progress == null) return;
        int pending = progress.system.getInteger(PENDING) & progress.system.getInteger(EARNED);
        for (int i=0; pending!=0 && i<RuneItem.KINDS.length; i++)
            if ((pending & (1<<i)) != 0 && RuneItem.active(i) && !deliver(p,progress.system,i)) return;
    }
}
