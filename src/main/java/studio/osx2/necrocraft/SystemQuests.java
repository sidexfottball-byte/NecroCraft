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
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.Constants;
import net.minecraft.item.ItemPotion;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The System: a class rank (Apprentice, Adept, Master, Lord) and the quests that lead up it. Each day of the System brings one order
 * that must be carried out and a choice of contracts; one trial opens for each rank, two long chains run alongside, and a
 * few deeds are not told until they are done. Quests that need a stage of their own are played out by {@link Challenges}.
 *
 * <p>The state lives in {@link BestiaryProgress#system}. The rules here only read and write that tag, so they can be
 * tested without a world.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SystemQuests {
    enum Kind {
        NEST, TOWER_PATH, TOWER_HOURGLASS, TOWER_TRIBUTE, TOWER_WAVES, TOWER_BOSS, RAID,
        FLAWLESS, DUEL, HARVEST, METEOR, GATE_RACE, THIEF, SCOUT, MARK, BASTION, HUNT, TAME, SWAMP, SECRET, SLAY
    }

    enum Type { DAILY, MANDATE, TRIAL, CHAIN, HIDDEN }

    /** What a finished quest gives. */
    static final class Reward {
        final int experience, levels, rank;
        Reward(int experience, int levels, int rank) {
            this.experience = experience;
            this.levels = levels;
            this.rank = rank;
        }
    }

    enum Quest {
        FLAWLESS("flawless", Kind.FLAWLESS, 10, Type.DAILY, new Reward(110, 3, 0)),
        DUEL("duel", Kind.DUEL, 1, Type.DAILY, new Reward(120, 3, 0)),
        HARVEST("harvest", Kind.HARVEST, 3, Type.DAILY, new Reward(100, 3, 0)),
        FALLING_STAR("falling_star", Kind.METEOR, 1, Type.DAILY, new Reward(150, 4, 0)),
        GATE_RACE("gate_race", Kind.GATE_RACE, 1, Type.DAILY, new Reward(160, 5, 0)),
        BURGLAR("burglar", Kind.THIEF, 2, Type.DAILY, new Reward(90, 3, 0)),
        SKY_EYES("sky_eyes", Kind.SCOUT, 1, Type.DAILY, new Reward(90, 3, 0)),
        MARK("mark", Kind.MARK, 1, Type.MANDATE, new Reward(130, 3, 0)),
        BASTION("bastion", Kind.BASTION, 1, Type.MANDATE, new Reward(150, 4, 0)),
        MANHUNT("manhunt", Kind.HUNT, 1, Type.MANDATE, new Reward(140, 4, 0)),
        TRIAL_ADEPT("trial_adept", Kind.SLAY, 20, 0, new Reward(200, 5, 1)),
        TRIAL_MASTER("trial_master", Kind.TAME, 1, 1, new Reward(400, 5, 2)),
        TRIAL_LORD("trial_lord", Kind.TOWER_BOSS, 1, 2, new Reward(900, 5, 3)),
        CROWNS("crowns", Kind.TAME, 4, Type.CHAIN, new Reward(800, 10, 0)),
        SWAMP_HEART("swamp_heart", Kind.SWAMP, 4, Type.CHAIN, new Reward(350, 6, 0)),
        UNTOUCHED("untouched", Kind.SECRET, 1, Type.HIDDEN, new Reward(220, 3, 0)),
        CLEAN_CURRENT("clean_current", Kind.SECRET, 1, Type.HIDDEN, new Reward(260, 3, 0)),
        SHARP_EYE("sharp_eye", Kind.SECRET, 1, Type.HIDDEN, new Reward(220, 3, 0));

        final String id;
        final Kind kind;
        final int target;
        final Type type;
        /** The rank needed for a trial, otherwise -1. */
        final int trialRank;
        final Reward reward;

        Quest(String id, Kind kind, int target, Type type, Reward reward) { this(id, kind, target, type, -1, reward); }

        Quest(String id, Kind kind, int target, int trialRank, Reward reward) { this(id, kind, target, Type.TRIAL, trialRank, reward); }

        Quest(String id, Kind kind, int target, Type type, int trialRank, Reward reward) {
            this.id = id;
            this.kind = kind;
            this.target = target;
            this.type = type;
            this.trialRank = trialRank;
            this.reward = reward;
        }

        boolean daily() { return type == Type.DAILY; }
        /** The order of the day: given without asking; a day that ends before it is done costs a penalty. */
        boolean mandate() { return type == Type.MANDATE; }
        /** Resets with each day: the contracts and the order. */
        boolean repeating() { return daily() || mandate(); }
        /** Counted on its own, never taken or dropped. */
        boolean lasting() { return type == Type.CHAIN || type == Type.HIDDEN; }
        /** Played out on request: the page shows a button that begins it. */
        boolean staged() { return this == DUEL || this == FALLING_STAR || mandate(); }

        @Nullable
        static Quest byId(String id) {
            for (Quest quest : values()) if (quest.id.equals(id)) return quest;
            return null;
        }
    }
    static final int MAX_RANK = 3, MAX_ACTIVE = 5, DAILY_OFFERS = 2;
    /** Extra health for each rank, in half hearts. */
    static final int[] RANK_HEALTH = {0, 4, 8, 16};
    private static final UUID HEALTH_ID = UUID.fromString("5c1f6b9e-2a4d-4e07-9c55-6a0e7a1f4d21");
    private static final UUID ARMOR_ID = UUID.fromString("5c1f6b9e-2a4d-4e07-9c55-6a0e7a1f4d22");
    private static final UUID SPEED_ID = UUID.fromString("5c1f6b9e-2a4d-4e07-9c55-6a0e7a1f4d23");
    private static final UUID TOUGH_ID = UUID.fromString("5c1f6b9e-2a4d-4e07-9c55-6a0e7a1f4d24");
    private static final UUID DAMAGE_ID = UUID.fromString("5c1f6b9e-2a4d-4e07-9c55-6a0e7a1f4d25");
    /** The perks of the ranks: armour from the Adept, speed from the Master, toughness and strength from the Lord. */
    static final double[] RANK_ARMOR = {0, 2, 2, 2};
    static final double[] RANK_SPEED = {0, 0, .08, .08};
    static final double[] RANK_TOUGHNESS = {0, 0, 0, 2};
    static final double[] RANK_DAMAGE = {0, 0, 0, 1.5};

    private SystemQuests() {}

    // ------------------------------------------------------------------------------------------------ the rules

    static int dailiesDone(NBTTagCompound book) { return Math.max(0, book.getInteger("DailiesDone")); }

    static int rank(NBTTagCompound book) { return Math.max(0, Math.min(MAX_RANK, book.getInteger("Rank"))); }

    /** The quests worth offering today: the order, two contracts and the trial for the current rank. */
    static List<Quest> offers(NBTTagCompound book, long day, int salt) {
        List<Quest> dailies = new ArrayList<>();
        for (Quest quest : Quest.values()) if (quest.daily() && possible(book, quest)) dailies.add(quest);
        List<Quest> offers = new ArrayList<>();
        offers.add(mandateFor(day));
        int start = Math.floorMod((int) day * 3 + salt, dailies.size());
        for (int i = 0; i < DAILY_OFFERS; i++) offers.add(dailies.get((start + i * 2) % dailies.size()));
        if (rank(book) < MAX_RANK)
            for (Quest quest : Quest.values()) if (quest.type == Type.TRIAL && quest.trialRank == rank(book)) offers.add(quest);
        return offers;
    }

    /** A contract that needs a servant is only offered to someone who has one. */
    private static boolean possible(NBTTagCompound book, Quest quest) {
        if (quest == Quest.BURGLAR) return book.getBoolean("CanThief");
        if (quest == Quest.SKY_EYES) return book.getBoolean("CanParrot");
        return true;
    }

    /** The chains and the hidden deeds, in the order the pages show them. */
    static List<Quest> lasting(Type type) {
        List<Quest> list = new ArrayList<>();
        for (Quest quest : Quest.values()) if (quest.type == type) list.add(quest);
        return list;
    }

    /** Notes how far a chain has come; true when this step finished it. */
    static boolean advance(NBTTagCompound book, Quest quest, int value) {
        int before = book.getInteger("Chain_" + quest.id);
        if (value <= before) return false;
        book.setInteger("Chain_" + quest.id, Math.min(quest.target, value));
        return before < quest.target && value >= quest.target && !doneForever(book, quest);
    }

    /** Records a hidden deed; true the first time. */
    static boolean discover(NBTTagCompound book, Quest quest) {
        if (quest.type != Type.HIDDEN || doneForever(book, quest)) return false;
        book.setInteger("Done2", book.getInteger("Done2") | 1 << quest.ordinal());
        return true;
    }

    /** Takes back a trial that was spoiled, or clears the count of a deed that must be done in one go. */
    static boolean drop(NBTTagCompound book, Quest quest) {
        if (!isActive(book, quest) || ready(book, quest)) return false;
        NBTTagList kept = new NBTTagList();
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++)
            if (!list.getCompoundTagAt(i).getString("Id").equals(quest.id)) kept.appendTag(list.getCompoundTagAt(i));
        book.setTag("Active", kept);
        return true;
    }

    static boolean restart(NBTTagCompound book, Quest quest) {
        int i = index(book, quest);
        if (i < 0 || ready(book, quest) || progressOf(book, quest) == 0) return false;
        NBTTagList list = active(book);
        list.getCompoundTagAt(i).setInteger("Progress", 0);
        book.setTag("Active", list);
        return true;
    }
    /** The order of the day, rotating with the days of the world. */
    static Quest mandateFor(long day) {
        List<Quest> mandates = new ArrayList<>();
        for (Quest quest : Quest.values()) if (quest.mandate()) mandates.add(quest);
        return mandates.get((int) Math.floorMod(day, (long) mandates.size()));
    }

    private static NBTTagList active(NBTTagCompound book) { return book.getTagList("Active", Constants.NBT.TAG_COMPOUND); }

    private static int index(NBTTagCompound book, Quest quest) {
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++) if (list.getCompoundTagAt(i).getString("Id").equals(quest.id)) return i;
        return -1;
    }

    static boolean isActive(NBTTagCompound book, Quest quest) { return index(book, quest) >= 0; }

    static int progressOf(NBTTagCompound book, Quest quest) {
        if (quest.type == Type.HIDDEN) return doneForever(book, quest) ? quest.target : 0;
        if (quest.type == Type.CHAIN) return book.getInteger("Chain_" + quest.id);
        int i = index(book, quest);
        return i < 0 ? 0 : active(book).getCompoundTagAt(i).getInteger("Progress");
    }

    static boolean ready(NBTTagCompound book, Quest quest) {
        if (quest.type == Type.CHAIN) return progressOf(book, quest) >= quest.target && !doneForever(book, quest);
        return progressOf(book, quest) >= quest.target && isActive(book, quest);
    }
    static int activeCount(NBTTagCompound book) { return active(book).tagCount(); }

    /**
     * A new day of the world: the optional contracts that were not handed in are dropped without a word, a trial is kept,
     * and the mandatory order of the day is given. An order that was left unfinished when the day ended costs a penalty.
     */
    static void refresh(NBTTagCompound book, long day) {
        // A book from before the quests were remade keeps its rank; the old quests in it are set aside.
        if (book.getInteger("QuestBook") != 2) {
            book.setInteger("QuestBook", 2);
            book.removeTag("Active");
            book.removeTag("Day");
            book.setInteger("Claimed", 0);
        }
        if (book.getLong("Day") == day && book.hasKey("Day")) return;
        boolean known = book.hasKey("Day");
        NBTTagList kept = new NBTTagList();
        NBTTagList list = active(book);
        int missed = 0;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            Quest quest = Quest.byId(entry.getString("Id"));
            if (quest == null) continue;
            if (quest.mandate()) {
                if (entry.getInteger("Progress") < quest.target) missed++;
                else book.setInteger("Offence", 0);
            } else if (!quest.repeating()) kept.appendTag(entry);
        }
        if (missed > 0 && known) book.setInteger("Penalty", Math.min(3, book.getInteger("Penalty") + missed));
        NBTTagCompound order = new NBTTagCompound();
        order.setString("Id", mandateFor(day).id);
        order.setInteger("Progress", 0);
        kept.appendTag(order);
        book.setTag("Active", kept);
        book.setLong("Day", day);
        book.setInteger("Claimed", 0);
    }
    static boolean doneToday(NBTTagCompound book, Quest quest) { return (book.getInteger("Claimed") >> quest.ordinal() & 1) != 0; }

    static boolean doneForever(NBTTagCompound book, Quest quest) { return !quest.repeating() && (book.getInteger("Done2") >> quest.ordinal() & 1) != 0; }

    /** Takes a quest. Returns false when it is not on offer, already taken or finished, or the book is full. */
    static boolean accept(NBTTagCompound book, Quest quest, long day, int salt) {
        refresh(book, day);
        if (isActive(book, quest) || activeCount(book) >= MAX_ACTIVE || !offers(book, day, salt).contains(quest)) return false;
        if (quest.repeating() ? doneToday(book, quest) : doneForever(book, quest)) return false;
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
        if (quest.mandate()) book.setInteger("Offence", 0);
        if (quest.daily()) book.setInteger("DailiesDone", dailiesDone(book) + 1);
        if (quest.repeating()) book.setInteger("Claimed", book.getInteger("Claimed") | 1 << quest.ordinal());
        else book.setInteger("Done2", book.getInteger("Done2") | 1 << quest.ordinal());
        if (quest.reward.rank > rank(book)) book.setInteger("Rank", Math.min(MAX_RANK, quest.reward.rank));
        return quest.reward;
    }
    // ----------------------------------------------------------------------------------------- in the game

    /** A day of the System is an hour of play, three days of the world: orders do not come one on the heels of another. */
    static final long DAY = 72000L;

    static long day(EntityPlayerMP player) { return player.world.getTotalWorldTime() / DAY; }

    /** Inside a gate or a lair the System leaves the player alone. */
    static boolean inDungeon(EntityPlayerMP player) {
        return player.dimension == GateSystem.ID || player.dimension == LairWorld.ID || player.dimension == 0 && GateSystem.lair(player.getServerWorld(), player.getPosition());
    }

    static int salt(EntityPlayerMP player) { return Math.floorMod(player.getUniqueID().hashCode(), 5); }

    /** Records an event for a player and announces progress. */
    static void event(@Nullable EntityPlayerMP player, Kind kind, int amount) {
        if (player == null) return;
        record(player, kind, amount);
        // A deed done in company counts for the teammates standing by. A duel and a run without a scratch stay one's own.
        if (kind != Kind.FLAWLESS && kind != Kind.DUEL)
            for (EntityPlayerMP mate : HunterTeam.nearMates(player)) record(mate, kind, amount);
    }

    private static void record(EntityPlayerMP player, Kind kind, int amount) {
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
            // The first trial needs no trip to the menu: the rank comes the moment it is done.
            if (quest == Quest.TRIAL_ADEPT) {
                Reward reward = claim(progress.system, quest);
                if (reward != null) grant(player, quest, reward);
                continue;
            }
            BestiaryProgressNetwork.sendNotice(player, 2, new TextComponentTranslation("necrocraft.system.complete"),
                    new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name"));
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

    /** Hands the failures over to the penalty ladder. */
    static void penalize(EntityPlayerMP player, NBTTagCompound book) {
        int missed = book.getInteger("Penalty");
        // A penalty waits until the player is out of the dungeon.
        if (missed <= 0 || inDungeon(player)) return;
        book.setInteger("Penalty", 0);
        PenaltySystem.punish(player, book, missed);
    }

    /** An action chosen on the System page of the bestiary: 0 accept, 1 claim. */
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
                        player.sendStatusMessage(new TextComponentTranslation(quest.daily() ? "necrocraft.system.accepted_daily" : "necrocraft.system.accepted",
                                new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name")), true);                    } else {
                        Reward reward = claim(book, quest);
                        if (reward == null) throw new CommandException("necrocraft.system.not_ready");
                        grant(player, quest, reward);
                    }
                    break;
                }
                case 2: {
                    Quest quest = Quest.byId(id);
                    if (quest == null || !quest.staged() || !isActive(book, quest) || ready(book, quest))
                        throw new CommandException("necrocraft.system.cannot_accept");
                    Challenges.start(player, quest);
                    break;
                }
                case 10:
                case 11:
                case 12: RankSkills.cast(player, action - 10); return;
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
        SystemShop.earn(player, SystemShop.QUEST);
        if (reward.experience > 0) progress.gainPlayerExperience(reward.experience);
        if (reward.levels > 0) player.addExperienceLevel(reward.levels);
        if (reward.rank > 0) {
            applyHealth(player);
            BestiaryProgressNetwork.sendNotice(player, 3, new TextComponentTranslation("necrocraft.system.rank_up"),
                    new TextComponentTranslation("necrocraft.system.rank." + rank(progress.system)));
            player.world.playSound(null, player.getPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1F, 1F);
        }
        BestiaryProgressNetwork.sendProgress(player);
    }

    static void applyHealth(EntityPlayerMP player) {
        PlayerStats.apply(player);
        BestiaryProgress progress = BestiaryProgress.get(player);
        IAttributeInstance health = player.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        if (progress == null || health == null) return;
        AttributeModifier old = health.getModifier(HEALTH_ID);
        if (old != null) health.removeModifier(HEALTH_ID);
        int rank = rank(progress.system);
        int bonus = RANK_HEALTH[rank];
        if (bonus > 0) health.applyModifier(new AttributeModifier(HEALTH_ID, "necrocraft.class_rank", bonus, 0));
        perk(player, SharedMonsterAttributes.ARMOR, ARMOR_ID, RANK_ARMOR[rank], 0);
        perk(player, SharedMonsterAttributes.MOVEMENT_SPEED, SPEED_ID, RANK_SPEED[rank], 2);
        perk(player, SharedMonsterAttributes.ARMOR_TOUGHNESS, TOUGH_ID, RANK_TOUGHNESS[rank], 0);
        perk(player, SharedMonsterAttributes.ATTACK_DAMAGE, DAMAGE_ID, RANK_DAMAGE[rank], 0);
    }

    private static void perk(EntityPlayerMP player, net.minecraft.entity.ai.attributes.IAttribute attribute, UUID id, double amount, int operation) {
        IAttributeInstance instance = player.getEntityAttribute(attribute);
        if (instance == null) return;
        if (instance.getModifier(id) != null) instance.removeModifier(id);
        if (amount != 0) instance.applyModifier(new AttributeModifier(id, "necrocraft.class_perk", amount, operation));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        applyHealth(player);
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null) {
            refresh(progress.system, day(player));
            penalize(player, progress.system);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.player instanceof EntityPlayerMP) applyHealth((EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) applyHealth((EntityPlayerMP) event.player);
    }

    /** Whether an unfinished quest of this kind is in the book: some things only happen while it is wanted. */
    static boolean wants(EntityPlayerMP player, Quest quest) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        return progress != null && isActive(progress.system, quest) && !ready(progress.system, quest);
    }

    /** Brings a chain up to date and says when it is complete. */
    static void chain(@Nullable EntityPlayerMP player, Quest quest, int value) {
        if (player == null) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        if (advance(progress.system, quest, value))
            BestiaryProgressNetwork.sendNotice(player, 2, new TextComponentTranslation("necrocraft.system.chain_done"),
                    new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name"));
    }

    /** A hidden deed is rewarded on the spot. */
    static void hidden(@Nullable EntityPlayerMP player, Quest quest) {
        if (player == null) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !discover(progress.system, quest)) return;
        BestiaryProgressNetwork.sendNotice(player, 3, new TextComponentTranslation("necrocraft.system.hidden_done"),
                new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name"));
        grant(player, quest, quest.reward);
    }

    private static void spoil(EntityPlayerMP player, Quest quest, String why) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !drop(progress.system, quest)) return;
        PenaltySystem.announce(player, "necrocraft.system.spoiled_" + why,
                new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name"));
        BestiaryProgressNetwork.sendSystem(player);
    }

    /** The trial of the Adept starts by itself with the first kill and counts every one after it. */
    private static void slain(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || rank(progress.system) != 0) return;
        accept(progress.system, Quest.TRIAL_ADEPT, day(player), salt(player));
        record(player, Kind.SLAY, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (event.getEntity().world.isRemote) return;
        if (event.getEntityLiving() instanceof EntityPlayerMP) {
            if (event.isCanceled()) return;
            spoil((EntityPlayerMP) event.getEntityLiving(), Quest.TRIAL_LORD, "death");
            return;
        }
        if (!(event.getEntityLiving() instanceof EntityLiving)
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
        if (!PenaltyZone.isZoneMob(event.getEntityLiving())) PenaltySystem.kill(killer);
        // Only blows of the player's own hand count towards the run without a scratch.
        if (!servant) event(killer, Kind.FLAWLESS, 1);
        slain(killer);
        for (EntityPlayerMP mate : HunterTeam.nearMates(killer)) slain(mate);
        if (event.getEntityLiving() instanceof EntityHammerSpider
                && !event.getEntityLiving().getEntityData().getBoolean("Hit" + killer.getUniqueID()))
            hidden(killer, Quest.UNTOUCHED);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingDamageEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP) || event.getAmount() <= 0 || event.isCanceled()) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        if (source instanceof EntityHammerSpider) source.getEntityData().setBoolean("Hit" + player.getUniqueID(), true);
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null && restart(progress.system, Quest.FLAWLESS)) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.system.flawless_broken"), true);
            BestiaryProgressNetwork.sendSystem(player);
        }
    }

    @SubscribeEvent
    public static void onDrink(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP) || !(event.getItem().getItem() instanceof ItemPotion)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
        if (!player.world.getEntitiesWithinAABB(EntityNecromancer.class, player.getEntityBoundingBox().grow(48),
                boss -> Servants.ownerOf(boss) == null && !boss.isPreview()).isEmpty())
            spoil(player, Quest.TRIAL_LORD, "potion");
    }
}
