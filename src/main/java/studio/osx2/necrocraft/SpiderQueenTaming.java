package studio.osx2.necrocraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;

final class SpiderQueenTaming {
    static final int TIME = 200;
    static final int CLICKS = 55;
    private static final Map<EntityPlayerMP, SpiderQueenTaming> RIDERS = new WeakHashMap<>();
    private static long nextId;
    private EntityPlayerMP rider;
    private long id, ends, lastClick;
    private int clicks;

    static void attempt(EntityPlayerMP player, QueenVariant variant) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.guide"), true);
    }

    boolean start(EntitySpiderQueen queen, EntityPlayerMP player) {
        QueenVariant variant = queen.variant();
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || player.isSpectator() || player.isRiding()
                || RIDERS.containsKey(player) || rider != null) return false;
        if (progress.hasTamedQueen(variant)) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.already"), true);
            return false;
        }
        // The saddle-and-clicks taming is gone: a defeated Queen offers her shadow for extraction.
        if (true) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.guide"), true);
            return false;
        }

        int cost = NecroCraftConfig.SPIDER_QUEEN.tameEssences;
        Item essence = SpiderQueenLoot.essence(variant);
        int available = 0;
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack.getItem() == essence) available += stack.getCount();
        }
        if (available < cost) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.need", cost,
                    new TextComponentTranslation(essence.getUnlocalizedName() + ".name")), true);
            return false;
        }
        if (!player.startRiding(queen, true)) return false;
        for (int slot = 0; slot < player.inventory.getSizeInventory() && cost > 0; slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack.getItem() == essence) {
                int take = Math.min(cost, stack.getCount());
                player.inventory.decrStackSize(slot, take);
                cost -= take;
            }
        }
        player.inventory.markDirty();
        rider = player;
        RIDERS.put(player, this);
        id = --nextId;
        ends = queen.world.getTotalWorldTime() + TIME;
        lastClick = Long.MIN_VALUE;
        clicks = 0;
        queen.setPose(QueenPose.TAME_BUCK, TIME);
        send(queen.world.getTotalWorldTime());
        return true;
    }

    static void click(EntityPlayerMP player, long id) {
        SpiderQueenTaming session = RIDERS.get(player);
        if (session == null || session.id != id || !(player.getRidingEntity() instanceof EntitySpiderQueen)) return;
        long now = player.world.getTotalWorldTime();
        if (now >= session.ends || now == session.lastClick || session.clicks >= CLICKS) return;
        session.lastClick = now;
        session.clicks++;
    }

    boolean active() { return rider != null; }

    void tick(EntitySpiderQueen queen, long now) {
        if (rider == null) return;
        if (!rider.isEntityAlive() || rider.world != queen.world || rider.getRidingEntity() != queen) {
            close();
            queen.endTameRide(null);
        } else if (clicks >= CLICKS) {
            EntityPlayerMP owner = rider;
            BestiaryProgress progress = BestiaryProgress.get(owner);
            if (progress == null) {
                close();
                queen.endTameRide(null);
                return;
            }
            send(now);
            close();
            progress.queenTameAttempt(queen.variant(), true);
            BestiaryProgressNetwork.sendProgress(owner);
            owner.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.success",
                    new TextComponentTranslation(queen.variant().nameKey())), false);
            queen.playSound(SoundEvents.ENTITY_HORSE_ANGRY, .65F, .70F);
            queen.completeTameRide();
        } else if (now >= ends) {
            EntityPlayerMP failed = rider;
            close();
            failed.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.tame.thrown"), true);
            queen.endTameRide(failed);
        } else if (now % 4 == 0) send(now);
    }

    private void send(long now) {
        if (rider.connection == null) return;
        BestiaryProgressNetwork.sendQueenGrip(rider, id, clicks * 100 / CLICKS,
                (int)Math.max(0, ends - now), lastClick >= now - 7);
    }

    void close() {
        if (rider == null) return;
        RIDERS.remove(rider);
        rider.dismountRidingEntity();
        if (rider.connection != null) BestiaryProgressNetwork.sendQueenGrip(rider, id, 0, -1, false);
        rider = null;
    }
}
