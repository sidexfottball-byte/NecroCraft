package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Squads of hunters for hire: they wait at gates or wander the wilds, join for a share, fight beside their leader, and some
 * of them betray it. The squad is written in the leader's record; the bodies are made again wherever the leader goes.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class MercenaryCompany {
    /** How the traitors among a squad mean to do it. */
    static final int ABANDON = 0, AMBUSH = 1, LOOT = 2;
    static final String[] WAYS = {"abandon", "ambush", "loot"};
    private static final String BOOK = "Mercs", ASKED = "MercAskedGate", ASKED_ALL = "MercAskedGates";
    private static final String[] NAMES = {"Aron", "Bren", "Kaid", "Lorne", "Mira", "Nyx", "Orin", "Petra", "Rhea", "Silas", "Tov", "Vera"};

    private MercenaryCompany() {}

    // ------------------------------------------------------------------------------------------------ the record

    @Nullable
    private static NBTTagCompound record(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        return progress == null || !progress.system.hasKey(BOOK) ? null : progress.system.getCompoundTag(BOOK);
    }

    private static void forget(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null) progress.system.removeTag(BOOK);
    }

    private static List<EntityMercenary> bodies(World world, UUID leader) {
        List<EntityMercenary> all = new ArrayList<>();
        for (Entity entity : world.loadedEntityList)
            if (entity instanceof EntityMercenary && !entity.isDead && ((EntityMercenary) entity).isEntityAlive()
                    && Servants.ownerOf((EntityMercenary) entity) == null && leader.equals(((EntityMercenary) entity).leader()))
                all.add((EntityMercenary) entity);
        return all;
    }

    /** Whether this hired hand has treason in mind. */
    static boolean plots(EntityMercenary hunter) {
        if (hunter.leader() == null || hunter.slot() < 0) return false;
        EntityPlayerMP leader = (EntityPlayerMP) hunter.world.getPlayerEntityByUUID(hunter.leader());
        NBTTagCompound squad = leader == null ? null : record(leader);
        return squad != null && (squad.getInteger("Traitors") & 1 << hunter.slot()) != 0;
    }

    // ------------------------------------------------------------------------------------------------ meeting at a gate

    @SubscribeEvent
    public static void player(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.ticksExisted % 10 != 0 || !player.isEntityAlive() || player.isSpectator()) return;
        NBTTagCompound squad = record(player);
        if (squad != null) lead(player, squad);
        else if (player.dimension == 0 && player.ticksExisted % 40 == 0) {
            offer(player);
            if (player.ticksExisted % 200 == 0) wander(player);
        }
    }

    // ------------------------------------------------------------------------------------------------ on the road

    /** Now and then travellers cross the player's path. Most mean well; some only look as if they did. */
    private static void wander(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        World world = player.world;
        if (progress == null || player.isCreative() || !world.getGameRules().getBoolean("doMobSpawning")) return;
        long now = world.getTotalWorldTime();
        if (now - progress.system.getLong("MercSeen") < 6000 || player.getRNG().nextInt(24) != 0) return;
        if (!world.canSeeSky(player.getPosition().up()) || !world.getEntitiesWithinAABB(EntityMercenary.class,
                player.getEntityBoundingBox().grow(80, 24, 80)).isEmpty()) return;
        // out of the way the player is looking, a short walk off
        double angle = Math.toRadians(player.rotationYaw + 100 + player.getRNG().nextInt(160));
        BlockPos at = new BlockPos(player.posX - Math.sin(angle) * 24, 0, player.posZ + Math.cos(angle) * 24);
        if (!world.isBlockLoaded(at)) return;
        at = world.getTopSolidOrLiquidBlock(at);
        if (world.getBlockState(at.down()).getMaterial().isLiquid() || Math.abs(at.getY() - player.posY) > 12) return;
        progress.system.setLong("MercSeen", now);
        meet(player, at, player.getRNG().nextInt(100) < 40);
    }

    /** A party of travellers at {@code at}; {@code bad} ones are robbers in all but looks. */
    static void meet(EntityPlayerMP player, BlockPos at, boolean bad) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        int level = progress == null ? 1 : PlayerExperience.levelAt(progress.playerExperience());
        muster(player, at, GateRules.highest(level), 2 + player.getRNG().nextInt(3), true, bad);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.merc.seen"), true);
    }

    /** A squad does not wait for a fallen leader, and traitors do not lie in wait for the one who comes back. */
    @SubscribeEvent
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP && record((EntityPlayerMP) event.getEntityLiving()) != null)
            dismiss((EntityPlayerMP) event.getEntityLiving());
    }

    /** Now and then a squad is standing by a gate the player comes up to. */
    private static void offer(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || player.isCreative()) return;
        for (EntityGate tear : player.world.getEntitiesWithinAABB(EntityGate.class, player.getEntityBoundingBox().grow(20, 8, 20))) {
            if (tear.exit() || tear.penalty() || asked(progress, tear.gateId)) continue;
            GateData.Gate gate = GateData.get(player.getServer().getWorld(0)).gates.get(tear.gateId);
            if (gate == null || gate.cleared || gate.private_() || gate.marshal || gate.rescue) continue;
            // one gate is asked about once, however many gates stand close together
            progress.system.setInteger(ASKED, tear.gateId + 1);
            remember(progress, tear.gateId);
            if (player.getRNG().nextInt(100) < 45) gather(player, tear.getPosition(), gate.rank);
        }
    }

    private static boolean asked(BestiaryProgress progress, int gateId) {
        for (int id : progress.system.getIntArray(ASKED_ALL)) if (id == gateId + 1) return true;
        return progress.system.getInteger(ASKED) == gateId + 1;
    }

    private static void remember(BestiaryProgress progress, int gateId) {
        int[] old = progress.system.getIntArray(ASKED_ALL);
        int keep = Math.min(old.length, 63);
        int[] now = new int[keep + 1];
        System.arraycopy(old, old.length - keep, now, 0, keep);
        now[keep] = gateId + 1;
        progress.system.setIntArray(ASKED_ALL, now);
    }

    /** Three to five hunters of different trades, standing beside {@code at}. */
    static void gather(EntityPlayerMP player, BlockPos at, int rank) {
        // a party already waits here: no second one on top of it
        if (player.world.getEntitiesWithinAABB(EntityMercenary.class, new net.minecraft.util.math.AxisAlignedBB(at).grow(24, 12, 24),
                m -> m != null && !m.wild()).size() >= 3) return;
        muster(player, at, rank, 3 + player.getRNG().nextInt(3), false, false);
    }

    static void tavernOffer(EntityPlayerMP player, BlockPos at) {
        if (record(player) != null) {
            player.sendMessage(new TextComponentString("У вас уже есть отряд / You already have a company."));
            return;
        }
        List<EntityMercenary> outstanding=waiting(player);
        if (!outstanding.isEmpty()) { talk(player,outstanding.get(0)); return; }
        muster(player,at,0,4,false,player.getRNG().nextBoolean(),true);
    }

    /**
     * A tavern regular signs on for emeralds. The resident stays in the tavern; a hand of the same trade and name comes
     * out beside the player as a company of one. 0 = hired, 1 = already has a company, 2 = an offer still waits, 3 = too poor.
     */
    static int hireResident(EntityPlayerMP player, EntityMercenary resident, int cost) {
        if (record(player) != null) return 1;
        if (!waiting(player).isEmpty()) return 2;
        int have = 0;
        for (ItemStack stack : player.inventory.mainInventory) if (stack.getItem() == net.minecraft.init.Items.EMERALD) have += stack.getCount();
        if (have < cost) return 3;
        int left = cost;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack.getItem() != net.minecraft.init.Items.EMERALD || left == 0) continue;
            int used = Math.min(left, stack.getCount());
            stack.shrink(used);
            left -= used;
        }
        EntityMercenary hand = EntityMercenary.create(player.world, resident.kind().ordinal());
        BlockPos at = player.getPosition().offset(player.getHorizontalFacing(), 2);
        hand.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, player.rotationYaw + 180, 0);
        hand.renderYawOffset = hand.rotationYawHead = hand.rotationYaw;
        hand.enablePersistence();
        hand.setCustomNameTag(resident.getCustomNameTag());
        hand.waitAt(UUID.randomUUID(), player.getUniqueID(), 0);
        hand.getEntityData().setInteger("MercRank", 0);
        hand.getEntityData().setBoolean("MercTavernOffer", true);
        hand.getEntityData().setBoolean("MercBad", false);
        player.world.spawnEntity(hand);
        accept(player);
        return 0;
    }

    /** A squad brought out of a gate signs on for nothing. False if the player already leads or is being offered another. */
    static boolean rescued(EntityPlayerMP player, String[] names) {
        if (record(player) != null || !waiting(player).isEmpty()) return false;
        UUID squad = UUID.randomUUID();
        for (int i = 0; i < names.length; i++) {
            EntityMercenary hand = EntityMercenary.create(player.world, i * 2);
            double angle = Math.toRadians(player.rotationYaw) + (i - 1) * .9;
            hand.setLocationAndAngles(player.posX - Math.sin(angle) * 2, player.posY, player.posZ + Math.cos(angle) * 2, player.rotationYaw + 180, 0);
            hand.renderYawOffset = hand.rotationYawHead = hand.rotationYaw;
            hand.enablePersistence();
            hand.setCustomNameTag(names[i]);
            hand.waitAt(squad, player.getUniqueID(), i);
            hand.getEntityData().setInteger("MercRank", 0);
            hand.getEntityData().setBoolean("MercTavernOffer", true);
            hand.getEntityData().setBoolean("MercBad", false);
            player.world.spawnEntity(hand);
        }
        accept(player);
        return record(player) != null;
    }

    private static void muster(EntityPlayerMP player, BlockPos at, int rank, int count, boolean wild, boolean bad) {
        muster(player,at,rank,count,wild,bad,false);
    }

    private static void muster(EntityPlayerMP player, BlockPos at, int rank, int count, boolean wild, boolean bad, boolean tavern) {
        List<Integer> kinds = new ArrayList<>();
        for (int i = 0; i < EntityMercenary.Kind.values().length; i++) kinds.add(i);
        Collections.shuffle(kinds, player.getRNG());
        UUID squad = UUID.randomUUID();
        EntityMercenary first = null;
        for (int i = 0; i < count; i++) {
            EntityMercenary hunter = EntityMercenary.create(player.world, kinds.get(i));
            double angle = Math.PI * 2 * i / count;
            double x = at.getX() + .5 + Math.cos(angle) * 3, z = at.getZ() + .5 + Math.sin(angle) * 3;
            int y = at.getY() + 2;
            while (y > at.getY() - 4 && !player.world.getBlockState(new BlockPos(x, y - 1, z)).getMaterial().blocksMovement()) y--;
            hunter.setLocationAndAngles(x, y, z, SpiderAim.yaw(x, z, player.getPositionVector()), 0);
            hunter.renderYawOffset = hunter.rotationYawHead = hunter.rotationYaw;
            hunter.rank(rank);
            hunter.waitAt(squad, player.getUniqueID(), i);
            hunter.setCustomNameTag(NAMES[player.getRNG().nextInt(NAMES.length)]);
            hunter.getEntityData().setInteger("MercRank", rank);
            hunter.getEntityData().setBoolean("MercWild", wild);
            hunter.getEntityData().setBoolean("MercBad", bad);
            if (tavern) hunter.getEntityData().setBoolean("MercTavernOffer", true);
            if (player.world.spawnEntity(hunter) && first == null) first = hunter;
        }
        // travellers speak when the player comes up to them; those at a gate call out at once
        if (first != null && !wild) talk(player, first);
    }

    static void talk(EntityPlayerMP player, EntityMercenary hunter) {
        talk(player, hunter, false);
    }

    static void talk(EntityPlayerMP player, EntityMercenary hunter, boolean interactive) {
        sayOne(player, hunter, hunter.wild() ? "necrocraft.merc.road" : "necrocraft.merc.offer", 3);
        say(player, hunter, "necrocraft.merc.i_am." + hunter.kind().id());
        if (!canAnswerOffer(player) || !eligibleHunter(player, hunter)
                || hunter.offerTicksLeft() == 0 || record(player) != null) return;
        List<EntityMercenary> group = waitingForOffer(player, hunter.squad());
        if (!group.contains(hunter)) return;
        int left = 0;
        for (EntityMercenary member : group) left = Math.max(left, member.offerTicksLeft());
        int category = hunter.getEntityData().getBoolean("MercTavernOffer") ? 2 : hunter.wild() ? 1 : 0;
        MercenaryOfferNetwork.offer(player, hunter.squad(), hunter.getName(), hunter.kind().id(),
                group.size(), category, left, interactive);
    }

    private static void say(EntityPlayerMP player, EntityMercenary hunter, String key) {
        TextComponentString line = new TextComponentString("<" + hunter.getName() + " · ");
        line.appendSibling(new TextComponentTranslation("entity." + hunter.kind().id() + ".name"));
        line.appendText("> ");
        line.getStyle().setColor(TextFormatting.AQUA);
        TextComponentTranslation words = new TextComponentTranslation(key);
        words.getStyle().setColor(TextFormatting.WHITE);
        player.sendMessage(line.appendSibling(words));
    }

    /** One of several ways of saying the same thing. */
    private static void sayOne(EntityPlayerMP player, EntityMercenary hunter, String key, int ways) {
        say(player, hunter, key + player.getRNG().nextInt(ways));
    }

    private static boolean eligibleHunter(EntityPlayerMP player, EntityMercenary hunter) {
        return hunter.world == player.world && hunter.isEntityAlive()
                && hunter.state() == EntityMercenary.WAITING && hunter.squad() != null
                && player.getUniqueID().equals(hunter.leader());
    }

    private static List<EntityMercenary> waiting(EntityPlayerMP player) {
        List<EntityMercenary> all = new ArrayList<>();
        for (EntityMercenary hunter : player.world.getEntitiesWithinAABB(EntityMercenary.class, player.getEntityBoundingBox().grow(24, 8, 24)))
            if (eligibleHunter(player, hunter)) all.add(hunter);
        return all;
    }

    private static List<EntityMercenary> waitingForOffer(EntityPlayerMP player, UUID group) {
        List<EntityMercenary> all = waiting(player);
        all.removeIf(hunter -> !group.equals(hunter.squad()) || hunter.offerTicksLeft() == 0);
        return all;
    }

    private static boolean canAnswerOffer(EntityPlayerMP player) {
        return player != null && player.world != null && !player.world.isRemote
                && player.isEntityAlive() && !player.isSpectator() && BestiaryProgress.get(player) != null;
    }

    /** The packet carries the specific server-issued group, not an order to hire everyone nearby. */
    static boolean answerOffer(EntityPlayerMP player, UUID group, boolean hire) {
        if (group == null || !canAnswerOffer(player) || (hire && record(player) != null)) return false;
        List<EntityMercenary> all = waitingForOffer(player, group);
        if (all.isEmpty()) return false;
        if (hire) accept(player, all);
        else refuse(player, all);
        return true;
    }

    private static void refuse(EntityPlayerMP player) {
        refuse(player, waiting(player));
    }

    private static void refuse(EntityPlayerMP player, List<EntityMercenary> all) {
        if (all.isEmpty()) return;
        EntityMercenary first = all.get(0);
        if (first.wild() && first.getEntityData().getBoolean("MercBad") && player.getRNG().nextInt(100) < 65) {
            sayOne(player, first, "necrocraft.merc.stickup", 2);
            for (EntityMercenary hunter : all) hunter.turnTraitor(player);
            return;
        }
        sayOne(player, first, "necrocraft.merc.refused", 3);
        // good people do not take offence, and share what they have
        if (first.wild() && !first.getEntityData().getBoolean("MercBad")) {
            first.entityDropItem(player.getRNG().nextBoolean() ? new ItemStack(net.minecraft.init.Items.GOLDEN_APPLE)
                    : new ItemStack(net.minecraft.init.Items.COOKED_BEEF, 6), .5F);
            say(player, first, "necrocraft.merc.gift");
        }
        for (EntityMercenary hunter : all) {
            EntityMercFx.show(hunter.world, EntityMercFx.BLINK, hunter);
            hunter.setDead();
        }
    }

    private static void accept(EntityPlayerMP player) {
        accept(player, waiting(player));
    }

    private static void accept(EntityPlayerMP player, List<EntityMercenary> all) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (all.isEmpty() || progress == null || record(player) != null) return;
        int rank = all.get(0).getEntityData().getInteger("MercRank");
        boolean wild = all.get(0).wild(), bad = all.get(0).getEntityData().getBoolean("MercBad");
        boolean tavern = all.get(0).getEntityData().getBoolean("MercTavernOffer");
        NBTTagCompound squad = new NBTTagCompound();
        NBTTagList members = new NBTTagList();
        for (int slot = 0; slot < all.size(); slot++) {
            EntityMercenary hunter = all.get(slot);
            NBTTagCompound one = new NBTTagCompound();
            one.setInteger("Kind", hunter.kind().ordinal());
            one.setString("Name", hunter.getName());
            one.setFloat("Health", hunter.getMaxHealth());
            members.appendTag(one);
            hunter.serve(player.getUniqueID(), slot);
        }
        squad.setTag("Members", members);
        squad.setInteger("Rank", rank);
        // Richer gates and a weak leader tempt them; a great army of shadows puts them off.
        int chance = 30 + rank * 6 + (player.getHealth() < player.getMaxHealth() * .6F ? 20 : 0) - shadows(player) * 6;
        int traitors = 0;
        // travellers are what they are: the good never turn, the bad always mean to
        if ((wild || tavern) ? bad : player.getRNG().nextInt(100) < Math.max(5, chance)) {
            int count = 1 + player.getRNG().nextInt(Math.max(1, all.size() - 2));
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < all.size(); i++) slots.add(i);
            Collections.shuffle(slots, player.getRNG());
            for (int i = 0; i < count; i++) traitors |= 1 << slots.get(i);
        }
        squad.setInteger("Traitors", traitors);
        squad.setInteger("Way", wild ? AMBUSH : player.getRNG().nextInt(3));
        squad.setInteger("Gate", wild || tavern ? -1 : progress.system.getInteger(ASKED) - 1);
        squad.setBoolean("Wild", wild);
        // how long robbers on the road can hold themselves back
        squad.setInteger("Patience", 1200 + player.getRNG().nextInt(3600));
        progress.system.setTag(BOOK, squad);
        sayOne(player, all.get(0), "necrocraft.merc.joined", 3);
    }

    private static int shadows(EntityPlayerMP player) {
        int count = 0;
        for (Entity entity : player.world.loadedEntityList)
            if (entity instanceof net.minecraft.entity.EntityLiving && entity.isEntityAlive()
                    && player.getUniqueID().equals(Servants.ownerOf((net.minecraft.entity.EntityLiving) entity))) count++;
        return count;
    }

    // ------------------------------------------------------------------------------------------------ on the road

    private static void lead(EntityPlayerMP player, NBTTagCompound squad) {
        NBTTagList members = squad.getTagList("Members", 10);
        int left = 0;
        for (int i = 0; i < members.tagCount(); i++) if (!members.getCompoundTagAt(i).getBoolean("Gone")) left++;
        if (left == 0) {
            forget(player);
            return;
        }
        boolean inside = player.dimension == GateSystem.ID;
        GateData data = GateData.get(player.getServer().getWorld(0));
        GateData.Gate gate = data.gates.get(inside ? GateRules.instanceAt(player.posX) : squad.getInteger("Gate"));
        if (squad.getBoolean("Entered") && !inside) {
            // out again, or thrown out: the contract is over
            dismiss(player);
            return;
        }
        if (inside && !squad.getBoolean("Entered")) {
            squad.setBoolean("Entered", true);
            squad.setInteger("Gate", GateRules.instanceAt(player.posX));
        }
        if (!inside && squad.getInteger("Gate") >= 0 && gate == null) {
            dismiss(player);
            return;
        }
        remake(player, squad, members);
        List<EntityMercenary> here = bodies(player.world, player.getUniqueID());
        if (inside && gate != null) plot(player, squad, gate, here);
        else if (!inside && squad.getBoolean("Wild") && !road(player, squad, here)) return;
        chatter(player, squad, here);
    }

    /** Company on the road: robbers wait for their chance, honest folk part after a while. False when it is over. */
    private static boolean road(EntityPlayerMP player, NBTTagCompound squad, List<EntityMercenary> here) {
        if (squad.getBoolean("Turned")) return true;
        int age = squad.getInteger("Age") + 10, traitors = squad.getInteger("Traitors");
        squad.setInteger("Age", age);
        boolean weak = player.getHealth() < player.getMaxHealth() * .5F && age > 200;
        if (traitors != 0 && (weak || age > squad.getInteger("Patience")) && shadows(player) < 4) {
            List<EntityMercenary> false_ = new ArrayList<>();
            for (EntityMercenary hunter : here) if ((traitors & 1 << hunter.slot()) != 0) false_.add(hunter);
            if (false_.isEmpty()) return true;
            squad.setBoolean("Turned", true);
            sayOne(player, false_.get(0), "necrocraft.merc.stickup", 2);
            player.world.playSound(null, player.getPosition(), SoundEvents.ITEM_ARMOR_EQUIP_IRON, SoundCategory.HOSTILE, 1F, .7F);
            for (EntityMercenary hunter : false_) hunter.turnTraitor(player);
        } else if (traitors == 0 && age > 24000 && !here.isEmpty()) {
            say(player, here.get(0), "necrocraft.merc.farewell");
            dismiss(player);
            return false;
        }
        return true;
    }

    /** Bodies that are not where the leader is are made again beside it. */
    private static void remake(EntityPlayerMP player, NBTTagCompound squad, NBTTagList members) {
        List<EntityMercenary> here = bodies(player.world, player.getUniqueID());
        for (int slot = 0; slot < members.tagCount(); slot++) {
            NBTTagCompound one = members.getCompoundTagAt(slot);
            if (one.getBoolean("Gone")) continue;
            boolean found = false;
            for (EntityMercenary hunter : here) found |= hunter.slot() == slot;
            if (found) continue;
            EntityMercenary hunter = EntityMercenary.create(player.world, one.getInteger("Kind"));
            hunter.rank(squad.getInteger("Rank"));
            hunter.setCustomNameTag(one.getString("Name"));
            hunter.setHealth(Math.max(1, one.getFloat("Health")));
            hunter.setLocationAndAngles(player.posX + (slot - 2) * .8, player.posY + .1, player.posZ - 1.2, player.rotationYaw, 0);
            hunter.serve(player.getUniqueID(), slot);
            if (squad.getBoolean("Turned") && (squad.getInteger("Traitors") & 1 << slot) != 0) hunter.turnTraitor(player);
            player.world.spawnEntity(hunter);
        }
        for (EntityMercenary hunter : here) {
            NBTTagCompound one = members.getCompoundTagAt(hunter.slot());
            one.setFloat("Health", hunter.getHealth());
        }
    }

    /** The traitors wait for their moment. */
    private static void plot(EntityPlayerMP player, NBTTagCompound squad, GateData.Gate gate, List<EntityMercenary> here) {
        int traitors = squad.getInteger("Traitors");
        if (traitors == 0 || squad.getBoolean("Turned")) {
            if (gate.cleared && !squad.getBoolean("Paid")) pay(player, squad, gate, here);
            return;
        }
        List<EntityMercenary> false_ = new ArrayList<>(), loyal = new ArrayList<>();
        for (EntityMercenary hunter : here) ((traitors & 1 << hunter.slot()) != 0 ? false_ : loyal).add(hunter);
        if (false_.isEmpty()) {
            if (gate.cleared && !squad.getBoolean("Paid")) pay(player, squad, gate, here);
            return;
        }
        int[][] rooms = gate.rooms();
        int[] last = rooms[rooms.length - 1];
        // nobody dares it against a large army of shadows
        if (shadows(player) >= 4) return;
        int way = squad.getInteger("Way");
        // Keep the betrayal in a Watcher instance, but use the existing post-victory ambush
        // instead of trapping stragglers and attacking players during the statue's freeze.
        if (way == ABANDON && gate.watcher != null && !gate.private_() && gate.rank == EntityStoneWatcher.B_RANK
                && gate.stage == rooms.length - 1) way = AMBUSH;
        switch (way) {
            case ABANDON:
                if (!gate.cleared && gate.stage == rooms.length - 1 && gate.spawned && player.posZ > last[0] + 3) {
                    say(player, false_.get(0), "necrocraft.merc.abandon");
                    seal(player.world, gate.id, last[0] - 1);
                    squad.setBoolean("Turned", true);
                    for (EntityMercenary hunter : false_) {
                        // A straggler on the far side cannot path through the newly sealed grille.
                        if (hunter.posZ < last[0] + 1) {
                            for (int x = -3; x <= 3; x++) {
                                BlockPos at = GateDungeon.at(gate.id, x, GateRules.FLOOR + 1, last[0] + 1);
                                if (!player.world.isAirBlock(at) || !player.world.isAirBlock(at.up())
                                        || !player.world.getBlockState(at.down()).isTopSolid()
                                        || !player.world.checkNoEntityCollision(new net.minecraft.util.math.AxisAlignedBB(at, at.add(1, 2, 1)))) continue;
                                hunter.setPositionAndUpdate(at.getX() + .5, at.getY(), at.getZ() + .5);
                                break;
                            }
                        }
                        hunter.turnTraitor(player);
                    }
                }
                break;
            case AMBUSH:
                if (gate.cleared) {
                    int wait = squad.getInteger("Wait") + 1;
                    squad.setInteger("Wait", wait);
                    // at once on a wounded leader, after a few breaths on a fresh one
                    if (player.getHealth() < player.getMaxHealth() * .6F || wait > 10) {
                        squad.setBoolean("Turned", true);
                        say(player, false_.get(0), "necrocraft.merc.ambush");
                        player.world.playSound(null, player.getPosition(), SoundEvents.ITEM_ARMOR_EQUIP_IRON, SoundCategory.HOSTILE, 1F, .7F);
                        for (EntityMercenary hunter : false_) hunter.turnTraitor(player);
                    }
                }
                break;
            default:
                if (gate.cleared) {
                    int[] room = rooms[rooms.length - 1];
                    NBTTagList loot = empty(player.world, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, (room[0] + room[1]) / 2), 5);
                    squad.setBoolean("Turned", true);
                    say(player, false_.get(0), "necrocraft.merc.loot");
                    // The carrier owns the stolen stacks, never both the record and the body.
                    false_.get(0).takeLoot(loot);
                    for (EntityMercenary hunter : false_) {
                        hunter.turnTraitor(player);
                        gone(squad, hunter); // no duplicate body on contract refresh
                    }
                }
        }
    }

    /** The loyal take their share out of the chest, a stack each, and leave at least half. */
    private static void pay(EntityPlayerMP player, NBTTagCompound squad, GateData.Gate gate, List<EntityMercenary> here) {
        squad.setBoolean("Paid", true);
        int[][] rooms = gate.rooms();
        int[] room = rooms[rooms.length - 1];
        List<EntityMercenary> loyal = new ArrayList<>();
        for (EntityMercenary hunter : here) if (hunter.state() == EntityMercenary.HIRED) loyal.add(hunter);
        if (loyal.isEmpty()) return;
        empty(player.world, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, (room[0] + room[1]) / 2), loyal.size());
        say(player, loyal.get(0), "necrocraft.merc.share");
    }

    /** Takes up to {@code most} stacks, never more than half of them, out of the chest at {@code pos}. */
    private static NBTTagList empty(World world, BlockPos pos, int most) {
        NBTTagList taken = new NBTTagList();
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof IInventory)) return taken;
        IInventory chest = (IInventory) tile;
        List<Integer> full = new ArrayList<>();
        for (int i = 0; i < chest.getSizeInventory(); i++) if (!chest.getStackInSlot(i).isEmpty()) full.add(i);
        Collections.shuffle(full, world.rand);
        for (int i = 0; i < Math.min(most, full.size() / 2); i++) {
            ItemStack stack = chest.removeStackFromSlot(full.get(i));
            taken.appendTag(stack.writeToNBT(new NBTTagCompound()));
        }
        chest.markDirty();
        return taken;
    }

    /** Bars the way back out of the last hall. */
    private static void seal(World world, int id, int z) {
        for (int x = -3; x <= 3; x++)
            for (int y = GateRules.FLOOR + 1; y <= GateRules.FLOOR + 6; y++) {
                BlockPos at = GateDungeon.at(id, x, y, z);
                if (world.isAirBlock(at)) world.setBlockState(at, net.minecraft.init.Blocks.IRON_BARS.getDefaultState(), 3);
            }
        world.playSound(null, GateDungeon.at(id, 0, GateRules.FLOOR + 2, z), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1F, .6F);
    }

    /** Small signs: what one with treason in mind lets slip, among the ordinary talk of the rest. */
    private static void chatter(EntityPlayerMP player, NBTTagCompound squad, List<EntityMercenary> here) {
        int wait = squad.getInteger("Talk") - 10;
        if (wait > 0 || squad.getBoolean("Turned") || here.isEmpty()) {
            squad.setInteger("Talk", Math.max(0, wait));
            return;
        }
        squad.setInteger("Talk", 500 + player.getRNG().nextInt(600));
        EntityMercenary one = here.get(player.getRNG().nextInt(here.size()));
        boolean sly = (squad.getInteger("Traitors") & 1 << one.slot()) != 0 && player.getRNG().nextInt(3) != 0;
        // what is going on round them comes before small talk
        if (!sly && player.getHealth() < player.getMaxHealth() * .4F) say(player, one, "necrocraft.merc.worry");
        else if (!sly && player.world.getDifficulty() != net.minecraft.world.EnumDifficulty.PEACEFUL && !player.world.isDaytime()
                && player.dimension == 0 && player.getRNG().nextBoolean()) say(player, one, "necrocraft.merc.night");
        else say(player, one, (sly ? "necrocraft.merc.sly" : "necrocraft.merc.talk") + player.getRNG().nextInt(sly ? 5 : 6));
    }

    private static void gone(NBTTagCompound squad, EntityMercenary hunter) {
        squad.getTagList("Members", 10).getCompoundTagAt(hunter.slot()).setBoolean("Gone", true);
        if (hunter.state() == EntityMercenary.HIRED) hunter.setDead();
    }

    private static void dismiss(EntityPlayerMP player) {
        for (net.minecraft.world.WorldServer world : player.getServer().worlds)
            for (EntityMercenary hunter : bodies(world, player.getUniqueID())) hunter.setDead();
        forget(player);
    }

    /**
     * The leader's own blows, counted while they come without a pause. One is an accident. A traitor gives itself away at
     * the fourth; an honest hand has had enough at the sixth.
     */
    static void struck(EntityMercenary hunter, EntityPlayerMP leader, int times) {
        NBTTagCompound squad = record(leader);
        if (squad == null) {
            // not hired yet: travellers lose patience, those at a gate simply leave
            if (times >= 4) {
                sayOne(leader, hunter, "necrocraft.merc.enough", 2);
                for (EntityMercenary other : waiting(leader)) {
                    if (hunter.wild()) other.turnTraitor(leader);
                    else other.setDead();
                }
            } else if (times == 1) sayOne(leader, hunter, "necrocraft.merc.hey", 3);
            else say(leader, hunter, "necrocraft.merc.warn");
            return;
        }
        int traitors = squad.getInteger("Traitors");
        if ((traitors & 1 << hunter.slot()) != 0 && times >= 4) {
            squad.setBoolean("Turned", true);
            say(leader, hunter, "necrocraft.merc.caught");
            for (EntityMercenary other : bodies(leader.world, leader.getUniqueID()))
                if ((traitors & 1 << other.slot()) != 0) other.turnTraitor(leader);
        } else if (times >= 6) {
            say(leader, hunter, "necrocraft.merc.quit");
            gone(squad, hunter);
        } else if (times == 1) sayOne(leader, hunter, "necrocraft.merc.hey", 3);
        else if (times == 3 || times == 5) say(leader, hunter, "necrocraft.merc.warn");
    }

    static void fell(EntityMercenary hunter) {
        if (hunter.leader() == null || hunter.slot() < 0 || Servants.ownerOf(hunter) != null) return;
        EntityPlayerMP leader = (EntityPlayerMP) hunter.world.getPlayerEntityByUUID(hunter.leader());
        NBTTagCompound squad = leader == null ? null : record(leader);
        if (squad != null) squad.getTagList("Members", 10).getCompoundTagAt(hunter.slot()).setBoolean("Gone", true);
    }

    static void escaped(EntityMercenary hunter) {
        if (hunter.leader() == null) return;
        EntityPlayerMP leader = (EntityPlayerMP) hunter.world.getPlayerEntityByUUID(hunter.leader());
        if (leader != null) leader.sendStatusMessage(new TextComponentTranslation("necrocraft.merc.escaped", hunter.getName()), false);
    }

    // ------------------------------------------------------------------------------------------------ the command

    static final class Command extends CommandBase {
        @Override public String getName() { return "necro_merc"; }

        @Override public String getUsage(ICommandSender sender) { return "/necro_merc accept|refuse|squad|meet [bad]|betray <abandon|ambush|loot>"; }

        @Override public int getRequiredPermissionLevel() { return 0; }

        @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

        @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
            EntityPlayerMP player = getCommandSenderAsPlayer(sender);
            if (args.length == 0) throw new WrongUsageException(getUsage(sender));
            if (args[0].equals("accept")) accept(player);
            else if (args[0].equals("refuse")) refuse(player);
            else if (!sender.canUseCommand(2, "necro_merc")) throw new CommandException("commands.generic.permission");
            else if (args[0].equals("squad")) {
                // for trying things out: a squad right here, whether or not there is a gate
                dismiss(player);
                EnumFacing ahead = player.getHorizontalFacing();
                BestiaryProgress progress = BestiaryProgress.get(player);
                if (progress != null) progress.system.setInteger(ASKED, 0);
                gather(player, player.getPosition().offset(ahead, 5), 1);
            } else if (args[0].equals("meet")) {
                dismiss(player);
                meet(player, player.getPosition().offset(player.getHorizontalFacing(), 5), args.length > 1 && args[1].equals("bad"));
            } else if (args[0].equals("betray") && args.length > 1) {
                NBTTagCompound squad = record(player);
                int way = java.util.Arrays.asList(WAYS).indexOf(args[1]);
                if (squad == null || way < 0) throw new WrongUsageException(getUsage(sender));
                squad.setInteger("Way", way);
                squad.setInteger("Traitors", 3);
                if (way == AMBUSH && player.dimension != GateSystem.ID) {
                    squad.setBoolean("Turned", true);
                    for (EntityMercenary hunter : bodies(player.world, player.getUniqueID()))
                        if (hunter.slot() < 2) hunter.turnTraitor(player);
                }
            } else throw new WrongUsageException(getUsage(sender));
        }

        @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
            if (args.length == 1) return getListOfStringsMatchingLastWord(args, "accept", "refuse", "squad", "meet", "betray");
            return args.length == 2 ? getListOfStringsMatchingLastWord(args, WAYS) : Collections.<String>emptyList();
        }
    }
}
