package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** Only human fighters trigger rooms. Hired expedition members also contribute to wave budgets. */
final class DungeonParty {
    private DungeonParty() {}
    static final int MAX_BONUS = 2;

    static boolean online(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP) || player instanceof FakePlayer || !player.isEntityAlive()) return false;
        EntityPlayerMP human = (EntityPlayerMP) player;
        MinecraftServer server = human.getServer();
        return server != null && human.connection != null && human.connection.player == human
                && server.getPlayerList().getPlayerByUUID(human.getUniqueID()) == human;
    }

    static boolean fighter(EntityPlayer player) {
        return online(player) && !player.isSpectator() && !player.isCreative();
    }

    static int count(Iterable<? extends EntityPlayer> players) {
        Set<UUID> members = new HashSet<>();
        for (EntityPlayer p : players) if (fighter(p)) members.add(p.getUniqueID());
        return members.size();
    }

    static int expedition(Iterable<? extends EntityPlayer> candidates, Predicate<Entity> inside) {
        Set<UUID> owners = new HashSet<>();
        int hired = 0;
        for (EntityPlayer p : candidates) {
            if (fighter(p) && inside.test(p) && owners.add(p.getUniqueID()))
                hired += escorts((EntityPlayerMP)p, inside);
        }
        return owners.size() + hired;
    }

    /** MercenaryCompany.remake keys its bodies by owner and index in Mercs.Members.
     * Count slots, never bodies: retries on dimension transfer cannot double the budget. */
    private static int escorts(EntityPlayerMP p, Predicate<Entity> inside) {
        BestiaryProgress progress = BestiaryProgress.get(p);
        if (progress == null || !progress.system.hasKey("Mercs", 10)) return 0;
        NBTTagCompound contract = progress.system.getCompoundTag("Mercs");
        boolean entered = contract.getBoolean("Entered");
        if (entered && (p.dimension != GateSystem.ID ||
                contract.getInteger("Gate") != GateRules.instanceAt(p.posX))) return 0;
        NBTTagList slots = contract.getTagList("Members", 10);
        int n = Math.min(32, slots.tagCount());
        if (n == 0) return 0;
        int seen = 0, present = 0;
        for (Entity entity : p.world.loadedEntityList) {
            if (!(entity instanceof EntityMercenary)) continue;
            EntityMercenary npc = (EntityMercenary)entity;
            int slot = npc.slot();
            if (slot < 0 || slot >= n || !p.getUniqueID().equals(npc.leader())) continue;
            int bit = 1 << slot;
            seen |= bit;
            if (npc.state() == 1 && npc.isEntityAlive() && !npc.isDead &&
                    Servants.ownerOf(npc) == null && inside.test(npc) &&
                    npc.kind().ordinal() == slots.getCompoundTagAt(slot).getInteger("Kind"))
                present |= bit;
        }
        int hostile = contract.getBoolean("Turned") ? contract.getInteger("Traitors") : 0;
        int total = 0;
        for (int i = 0; i < n; i++) {
            NBTTagCompound member = slots.getCompoundTagAt(i);
            int bit = 1 << i;
            if ((hostile & bit) != 0 || member.getBoolean("Gone") || !member.hasKey("Kind", 99)
                    || member.getInteger("Kind") < 0 || member.getInteger("Kind") >= EntityMercenary.Kind.values().length) continue;
            // Before the first lead() tick, the owner can already be in the destination
            // while bodies are still in the source dimension. Never override a located body.
            if ((present & bit) != 0 || (!entered && (seen & bit) == 0 && member.getFloat("Health") > 0)) total++;
        }
        return total;
    }

    static int bonus(int fighters) {
        return fighters < 2 ? 0 : fighters < 4 ? 1 : MAX_BONUS;
    }

    static int bonus(WorldServer world, AxisAlignedBB room) {
        return bonus(expedition(world.playerEntities, e -> room.intersects(e.getEntityBoundingBox())));
    }

    static int crimson(WorldServer world, LairEntranceData site) {
        if (site == null || site.entrance == null) return 0;
        return bonus(expedition(world.playerEntities, e -> {
            for (SpiderLairLayout.Section section : site.layout.sections)
                if (section.bounds(site).intersects(e.getEntityBoundingBox())) return true;
            return false;
        }));
    }
}
