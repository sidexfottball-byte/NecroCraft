package studio.osx2.necrocraft;

import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The last notice on the job board: a squad went into a gate and did not come back. Taking it tears open that gate near
 * the tavern. The hunters wait in its first hall; once the gate is closed they walk home with the player and serve for nothing.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class TavernRescue {
    public static final int PAY = 20;
    private static final String GATE = "NecroRescueGate", WON = "NecroRescueWon", TRAPPED = "NecroTrappedIn";
    private static final String[] NAMES = {"Рагнар", "Ива", "Томас"};

    private TavernRescue() {}

    private static NBTTagCompound book(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

    static boolean take(EntityPlayerMP player, BlockPos board) {
        if (player.dimension != 0 || book(player).hasKey(WON)) return false;
        WorldServer world = player.getServerWorld();
        for (int i = 0; i < 48; i++) {
            double angle = player.getRNG().nextDouble() * Math.PI * 2, far = 34 + player.getRNG().nextInt(26);
            BlockPos at = GateSystem.ground(world, (int) Math.floor(board.getX() + Math.cos(angle) * far),
                    (int) Math.floor(board.getZ() + Math.sin(angle) * far), board.getY());
            if (at == null) continue;
            GateData data = GateData.get(world);
            GateData.Gate gate = data.open(at, 0, world.getTotalWorldTime());
            gate.rescue = true;
            gate.owner = player.getUniqueID();
            data.markDirty();
            book(player).setInteger(GATE, gate.id);
            player.sendMessage(new TextComponentTranslation("necrocraft.rescue.taken", at.getX(), at.getY(), at.getZ())
                    .setStyle(new Style().setColor(TextFormatting.AQUA)));
            return true;
        }
        return false;
    }

    /** The job was dropped: its gate goes out on the next tick. */
    static void forget(EntityPlayer player) {
        NBTTagCompound b = book(player);
        if (!b.hasKey(GATE) || player.getServer() == null) return;
        GateData data = GateData.get(player.getServer().getWorld(0));
        GateData.Gate gate = data.gates.get(b.getInteger(GATE));
        if (gate != null && gate.rescue && player.getUniqueID().equals(gate.owner)) {
            gate.deadline = 0;
            data.markDirty();
        }
        b.removeTag(GATE);
    }

    /** Called while somebody is inside the gate: puts the lost squad into the first hall, once. */
    static void inside(WorldServer world, GateData data, GateData.Gate gate, int[][] rooms) {
        if (gate.rescueSpawned || rooms.length < 2) return;
        int[] room = rooms[1];
        BlockPos middle = GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, room[1] - 3);
        if (!world.isBlockLoaded(middle)) return;
        for (int i = 0; i < 3; i++) {
            EntityMercenary hunter = EntityMercenary.create(world, i * 2);
            BlockPos at = middle.add((i - 1) * 2, 0, 0);
            hunter.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, 180, 0);
            hunter.renderYawOffset = hunter.rotationYawHead = hunter.rotationYaw;
            hunter.enablePersistence();
            hunter.waitAt(null, null, -1);
            hunter.setCustomNameTag(NAMES[i]);
            hunter.getEntityData().setInteger(TRAPPED, gate.id);
            world.spawnEntity(hunter);
        }
        gate.rescueSpawned = true;
        data.markDirty();
    }

    /** The boss is down: the squad is free. They are handed over once the owner is back under the sky. */
    static void cleared(WorldServer world, GateData.Gate gate) {
        for (Entity entity : new java.util.ArrayList<>(world.loadedEntityList))
            if (entity instanceof EntityMercenary && entity.getEntityData().getInteger(TRAPPED) == gate.id
                    && entity.getEntityData().hasKey(TRAPPED)) entity.setDead();
        EntityPlayerMP owner = gate.owner == null ? null : world.getMinecraftServer().getPlayerList().getPlayerByUUID(gate.owner);
        if (owner == null) return;
        book(owner).setBoolean(WON, true);
        owner.sendMessage(new TextComponentTranslation("necrocraft.rescue.found").setStyle(new Style().setColor(TextFormatting.GREEN)));
    }

    /** Time ran out, or the job was dropped. */
    static void lost(WorldServer overworld, GateData.Gate gate) {
        EntityPlayerMP owner = gate.owner == null ? null : overworld.getMinecraftServer().getPlayerList().getPlayerByUUID(gate.owner);
        if (owner == null) return;
        TavernJobs.rescueOver(owner);
        book(owner).removeTag(GATE);
        owner.sendMessage(new TextComponentTranslation("necrocraft.rescue.lost").setStyle(new Style().setColor(TextFormatting.RED)));
    }

    @SubscribeEvent
    public static void home(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 40 != 0) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        NBTTagCompound b = book(player);
        if (player.dimension == 0 && b.hasKey(GATE) && !b.hasKey(WON)
                && !GateData.get(player.getServerWorld()).gates.containsKey(b.getInteger(GATE))) {
            // the gate is gone and nobody told us (the owner was offline)
            b.removeTag(GATE);
            TavernJobs.rescueOver(player);
        }
        if (!b.hasKey(WON) || player.dimension != 0 || !player.isEntityAlive() || player.isSpectator()) return;
        b.removeTag(WON);
        b.removeTag(GATE);
        TavernJobs.rescueOver(player);
        boolean joined = MercenaryCompany.rescued(player, NAMES);
        int emeralds = joined ? PAY : PAY + 15;
        ItemStack pay = new ItemStack(Items.EMERALD, emeralds);
        if (!player.inventory.addItemStackToInventory(pay)) player.dropItem(pay, false);
        TavernRep.add(player, TavernRep.RESCUE);
        player.sendMessage(new TextComponentTranslation(joined ? "necrocraft.rescue.joined" : "necrocraft.rescue.paid", emeralds)
                .setStyle(new Style().setColor(TextFormatting.GREEN)));
    }
}
