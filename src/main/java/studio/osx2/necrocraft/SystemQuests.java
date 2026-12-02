package studio.osx2.necrocraft;

import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.play.server.SPacketTitle;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The System: a class rank (Apprentice, Adept, Master, Lord), a few daily contracts and one trial per rank. Trials send
 * the player to the Necromancer's tower and its surroundings; each rank raises health and gives a free upgrade rank.
 *
 * <p>The state lives in {@link BestiaryProgress#system}. The rules here only read and write that tag, so they can be
 * tested without a world.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SystemQuests {
    enum Kind { UNDEAD, MONSTER, SERVANT, NEST, TOWER_PATH, TOWER_HOURGLASS, TOWER_TRIBUTE, TOWER_WAVES, TOWER_BOSS, QUEEN, RAID }

    /** What a finished quest gives. */
    static final class Reward {
        final int experience, levels, rank;
        @Nullable final PlayerUpgrade upgrade;

        Reward(int experience, int levels, @Nullable PlayerUpgrade upgrade, int rank) {
            this.experience = experience;
            this.levels = levels;
            this.upgrade = upgrade;
            this.rank = rank;
        }
    }

    enum Quest {
        UNDEAD_HUNT("undead_hunt", Kind.UNDEAD, 15, -1, new Reward(60, 2, null, 0)),
        SERVANT_WORK("servant_work", Kind.SERVANT, 10, -1, new Reward(60, 2, null, 0)),
        MONSTER_HUNTER("monster_hunter", Kind.MONSTER, 30, -1, new Reward(90, 3, null, 0)),
        NEST_RAID("nest_raid", Kind.NEST, 1, -1, new Reward(110, 4, null, 0)),
        TOWER_CLIMB("tower_climb", Kind.TOWER_WAVES, 1, -1, new Reward(160, 5, null, 0)),
        RAID_DEFENDER("raid_defender", Kind.RAID, 1, -1, new Reward(140, 5, null, 0)),
        TRIAL_ADEPT("trial_adept", Kind.TOWER_PATH, 1, 0, new Reward(200, 0, PlayerUpgrade.RESERVE, 1)),
        TRIAL_MASTER("trial_master", Kind.NEST, 3, 1, new Reward(400, 0, PlayerUpgrade.FLOW, 2)),
        TRIAL_LORD("trial_lord", Kind.TOWER_BOSS, 1, 2, new Reward(900, 0, PlayerUpgrade.LUCK, 3));

        final String id;
        final Kind kind;
        final int target;
        /** -1 for daily contracts, otherwise the rank that has to be held to take the trial. */
        final int trialRank;
        final Reward reward;

        Quest(String id, Kind kind, int target, int trialRank, Reward reward) {
            this.id = id;
            this.kind = kind;
            this.target = target;
            this.trialRank = trialRank;
            this.reward = reward;
        }

        boolean daily() { return trialRank < 0; }

        @Nullable
        static Quest byId(String id) {
            for (Quest quest : values()) if (quest.id.equals(id)) return quest;
            return null;
        }
    }

    static final int MAX_RANK = 3, MAX_ACTIVE = 4, DAILY_OFFERS = 3;
    /** Extra health for each rank, in half hearts. */
    static final int[] RANK_HEALTH = {0, 4, 8, 16};
    private static final UUID HEALTH_ID = UUID.fromString("5c1f6b9e-2a4d-4e07-9c55-6a0e7a1f4d21");

    private SystemQuests() {}

    // ------------------------------------------------------------------------------------------------ the rules

    static int rank(NBTTagCompound book) { return Math.max(0, Math.min(MAX_RANK, book.getInteger("Rank"))); }

    /** The quests worth offering today: three rotating daily contracts and the trial for the current rank. */
    static List<Quest> offers(NBTTagCompound book, long day, int salt) {
        List<Quest> dailies = new ArrayList<>();
        for (Quest quest : Quest.values()) if (quest.daily()) dailies.add(quest);
        List<Quest> offers = new ArrayList<>();
        int start = Math.floorMod((int) day * 5 + salt, dailies.size());
        for (int i = 0; i < DAILY_OFFERS; i++) offers.add(dailies.get((start + i * 2) % dailies.size()));
        if (rank(book) < MAX_RANK)
            for (Quest quest : Quest.values()) if (quest.trialRank == rank(book)) offers.add(quest);
        return offers;
    }

    private static NBTTagList active(NBTTagCompound book) { return book.getTagList("Active", Constants.NBT.TAG_COMPOUND); }

    private static int index(NBTTagCompound book, Quest quest) {
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++) if (list.getCompoundTagAt(i).getString("Id").equals(quest.id)) return i;
        return -1;
    }

    static boolean isActive(NBTTagCompound book, Quest quest) { return index(book, quest) >= 0; }

    static int progressOf(NBTTagCompound book, Quest quest) {
        int i = index(book, quest);
        return i < 0 ? 0 : active(book).getCompoundTagAt(i).getInteger("Progress");
    }

    static boolean ready(NBTTagCompound book, Quest quest) { return progressOf(book, quest) >= quest.target && isActive(book, quest); }

    static int activeCount(NBTTagCompound book) { return active(book).tagCount(); }

    /** Daily contracts that were not finished before midnight are dropped. */
    static void refresh(NBTTagCompound book, long day) {
        if (book.getLong("Day") == day && book.hasKey("Day")) return;
        NBTTagList kept = new NBTTagList();
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++) {
            Quest quest = Quest.byId(list.getCompoundTagAt(i).getString("Id"));
            if (quest != null && !quest.daily()) kept.appendTag(list.getCompoundTagAt(i));
        }
        book.setTag("Active", kept);
        book.setLong("Day", day);
        book.setInteger("Claimed", 0);
    }

    static boolean doneToday(NBTTagCompound book, Quest quest) { return (book.getInteger("Claimed") >> quest.ordinal() & 1) != 0; }

    static boolean doneForever(NBTTagCompound book, Quest quest) { return !quest.daily() && (book.getInteger("Trials") >> quest.ordinal() & 1) != 0; }

    /** Takes a quest. Returns false when it is not on offer, already taken or finished, or the book is full. */
    static boolean accept(NBTTagCompound book, Quest quest, long day, int salt) {
        refresh(book, day);
        if (isActive(book, quest) || activeCount(book) >= MAX_ACTIVE || !offers(book, day, salt).contains(quest)) return false;
        if (quest.daily() ? doneToday(book, quest) : doneForever(book, quest)) return false;
        NBTTagCompound entry = new NBTTagCompound();
        entry.setString("Id", quest.id);
        entry.setInteger("Progress", 0);
        NBTTagList list = active(book);
        list.appendTag(entry);
        book.setTag("Active", list);
        return true;
    }

    /** Counts {@code amount} events of {@code kind}; returns the quests that just became ready. */
    static List<Quest> progress(NBTTagCompound book, Kind kind, int amount) {
        List<Quest> finished = new ArrayList<>();
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            Quest quest = Quest.byId(entry.getString("Id"));
            if (quest == null || quest.kind != kind) continue;
            int before = entry.getInteger("Progress");
            if (before >= quest.target) continue;
            int now = Math.min(quest.target, before + amount);
            entry.setInteger("Progress", now);
            if (now >= quest.target) finished.add(quest);
        }
        book.setTag("Active", list);
        return finished;
    }

    /** Hands in a finished quest. Returns its reward, or null when it is not ready. */
    @Nullable
    static Reward claim(NBTTagCompound book, Quest quest) {
        if (!ready(book, quest)) return null;
        NBTTagList kept = new NBTTagList();
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++)
            if (!list.getCompoundTagAt(i).getString("Id").equals(quest.id)) kept.appendTag(list.getCompoundTagAt(i));
        book.setTag("Active", kept);
        if (quest.daily()) book.setInteger("Claimed", book.getInteger("Claimed") | 1 << quest.ordinal());
        else book.setInteger("Trials", book.getInteger("Trials") | 1 << quest.ordinal());
        if (quest.reward.rank > rank(book)) book.setInteger("Rank", Math.min(MAX_RANK, quest.reward.rank));
        return quest.reward;
    }

    // ----------------------------------------------------------------------------------------- in the game

    static long day(EntityPlayerMP player) { return player.world.getTotalWorldTime() / 24000L; }

    static int salt(EntityPlayerMP player) { return Math.floorMod(player.getUniqueID().hashCode(), 5); }

    /** Records an event for a player and announces progress. */
    static void event(@Nullable EntityPlayerMP player, Kind kind, int amount) {
        if (player == null) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        refresh(progress.system, day(player));
        boolean any = false;
        NBTTagList list = active(progress.system);
        for (int i = 0; i < list.tagCount(); i++) {
            Quest quest = Quest.byId(list.getCompoundTagAt(i).getString("Id"));
            if (quest != null && quest.kind == kind) any = true;
        }
        if (!any) return;
        List<Quest> finished = progress(progress.system, kind, amount);
        BestiaryProgressNetwork.sendSystem(player);
        for (Quest quest : finished) {
            player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE, new TextComponentTranslation("necrocraft.system.complete")));
            player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.SUBTITLE, new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name")));
            player.world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, .7F, 1.4F);
        }
        if (finished.isEmpty()) {
            for (Quest quest : Quest.values()) {
                if (quest.kind == kind && isActive(progress.system, quest))
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.system.progress",
                            new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name"),
                            progressOf(progress.system, quest), quest.target), true);
            }
        }
    }

    /** An action chosen on the System page of the bestiary: 0 accept, 1 claim, 2 gate, 3 return, 4 locate. */
    static void act(EntityPlayerMP player, int action, String id) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()) return;
        NBTTagCompound book = progress.system;
        refresh(book, day(player));
        try {
            switch (action) {
                case 0:
                case 1: {
                    Quest quest = Quest.byId(id);
                    if (quest == null) throw new CommandException("necrocraft.system.unknown_quest");
                    if (action == 0) {
                        if (!accept(book, quest, day(player), salt(player))) throw new CommandException("necrocraft.system.cannot_accept");
                        player.sendStatusMessage(new TextComponentTranslation("necrocraft.system.accepted",
                                new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name")), true);
                    } else {
                        Reward reward = claim(book, quest);
                        if (reward == null) throw new CommandException("necrocraft.system.not_ready");
                        grant(player, quest, reward);
                    }
                    break;
                }
                case 2: SystemCommand.gate(player, book); break;
                case 3: SystemCommand.back(player, book); break;
                case 4: SystemCommand.track(player); break;
                default: break;
            }
        } catch (CommandException e) {
            player.sendStatusMessage(new TextComponentTranslation(e.getMessage(), e.getErrorObjects()), true);
        }
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** Gives the reward of a claimed quest. */
    static void grant(EntityPlayerMP player, Quest quest, Reward reward) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        if (reward.experience > 0) progress.gainPlayerExperience(reward.experience);
        if (reward.levels > 0) player.addExperienceLevel(reward.levels);
        if (reward.upgrade != null && progress.grantUpgrade(reward.upgrade))
            player.sendMessage(new TextComponentTranslation("necrocraft.system.upgrade", new TextComponentTranslation("necrocraft.upgrade." + reward.upgrade.name().toLowerCase())));
        if (reward.rank > 0) {
            applyHealth(player);
            player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE, new TextComponentTranslation("necrocraft.system.rank_up")));
            player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.SUBTITLE, new TextComponentTranslation("necrocraft.system.rank." + rank(progress.system))));
            player.world.playSound(null, player.getPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1F, 1F);
        }
        BestiaryProgressNetwork.sendProgress(player);
    }

    static void applyHealth(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        IAttributeInstance health = player.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        if (progress == null || health == null) return;
        AttributeModifier old = health.getModifier(HEALTH_ID);
        if (old != null) health.removeModifier(HEALTH_ID);
        int bonus = RANK_HEALTH[rank(progress.system)];
        if (bonus > 0) health.applyModifier(new AttributeModifier(HEALTH_ID, "necrocraft.class_rank", bonus, 0));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) applyHealth((EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.player instanceof EntityPlayerMP) applyHealth((EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) applyHealth((EntityPlayerMP) event.player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (event.getEntity().world.isRemote || !(event.getEntityLiving() instanceof EntityLiving)
                || !(event.getEntityLiving() instanceof IMob) || Servants.ownerOf(event.getEntityLiving()) != null) return;
        Entity source = event.getSource().getTrueSource();
        EntityPlayerMP killer = null;
        boolean servant = false;
        if (source instanceof EntityPlayerMP) {
            killer = (EntityPlayerMP) source;
        } else if (source instanceof EntityLiving) {
            UUID owner = Servants.ownerOf(source);
            if (owner != null && source.getServer() != null) {
                killer = source.getServer().getPlayerList().getPlayerByUUID(owner);
                servant = true;
            }
        }
        if (killer == null) return;
        event(killer, Kind.MONSTER, 1);
        if (event.getEntityLiving().isEntityUndead()) event(killer, Kind.UNDEAD, 1);
        if (servant) event(killer, Kind.SERVANT, 1);
    }
}
