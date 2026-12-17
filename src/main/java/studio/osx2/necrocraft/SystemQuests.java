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

/** Serialized quest ordinals are retained for existing save data. */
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
        // Retired world event. Keep this ordinal and an already-earned reward in old books.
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
        boolean staged() { return this == DUEL || mandate(); }

        @Nullable
        static Quest byId(String id) {
            for (Quest quest : values()) if (quest.id.equals(id)) return quest;
            return null;
        }
    }
    static final int MAX_RANK = 3, MAX_ACTIVE = 1, DAILY_OFFERS = 0;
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

    static List<Quest> offers(NBTTagCompound book,long day,int salt) {
        Quest q = current(book);
        return q == null ? java.util.Collections.emptyList() : java.util.Collections.singletonList(q);
    }

    private static Quest current(NBTTagCompound b) {
        if (b.getInteger("QuestBook") != 3 || activeCount(b)==0) return null;
        return Quest.byId(active(b).getCompoundTagAt(0).getString("Id"));
    }

    static void updateRank(BestiaryProgress data) {
        int level = PlayerExperience.levelAt(data.playerExperience());
        data.system.setInteger("Rank", level>=100?3:level>=80?2:level>=40?1:0);
    }

    private static void notice(NBTTagCompound b,int id) {
        b.setInteger("QuestNotice",id);
        b.setInteger("QuestSerial",b.getInteger("QuestSerial")+1);
    }

    private static int interval(EntityPlayerMP p) {
        return (3+p.getRNG().nextInt(2))*24000;
    }

    static void refresh(NBTTagCompound b,long ignored) {
        if(b.getInteger("QuestBook")==3){
            // An unfinished retired quest must not block the queue or count as a failure.
            if(b.hasKey("Active", Constants.NBT.TAG_LIST)
                    && Quest.FALLING_STAR.id.equals(active(b).getCompoundTagAt(0).getString("Id"))
                    && drop(b,Quest.FALLING_STAR) && activeCount(b)==0) {
                b.removeTag("QuestEnd");
                b.removeTag("QuestSpan");
                b.removeTag("QuestNotice");
            }
            return;
        }
        if(b.hasKey("Active"))b.setTag("ArchivedOrders",active(b).copy());
        b.removeTag("Active");
        b.removeTag("Penalty");
        b.removeTag("Debt");
        b.removeTag("Hunter");
        b.removeTag("Offence");
        b.setInteger("QuestBook",3);
        b.setBoolean("QuestEarly",dailiesDone(b)>0 || b.getInteger("Done2")!=0 || b.getInteger("Claimed")!=0);
    }

    private static Quest pick(BestiaryProgress data) {
        NBTTagCompound b=data.system;
        int level=PlayerExperience.levelAt(data.playerExperience());
        boolean early=b.getBoolean("QuestEarly");
        // the first quests are easy, with no level asked: first blood, a run without a scratch, three harvested shadows
        for(Quest easy:new Quest[]{Quest.TRIAL_ADEPT,Quest.FLAWLESS,Quest.HARVEST})
            if(!(easy.repeating()?doneToday(b,easy):doneForever(b,easy)))return easy;
        boolean access=!NecroCraftConfig.GATES.lairsNeedRank || level>=GateRules.LEVELS[LairPortalKind.ABYSS.rank()];
        if(early && access) {
            Quest first=b.getBoolean("PreferCurrent")?Quest.CLEAN_CURRENT:Quest.CROWNS;
            if(!doneForever(b,first))return first;
            Quest other=first==Quest.CROWNS?Quest.CLEAN_CURRENT:Quest.CROWNS;
            if(!doneForever(b,other))return other;
        }
        return level>=GateRules.LEVELS[1]?Quest.GATE_RACE:null;
    }

    static void pulse(EntityPlayerMP p,BestiaryProgress data,long now) {
        NBTTagCompound b=data.system;
        refresh(b,0);
        Quest q=current(b);
        if(q==null) {
            if(b.getInteger("Penalty")>0 || b.getInteger("ZoneTicks")>0)return;
            if(!b.hasKey("QuestNext"))b.setLong("QuestNext",now+interval(p));
            if(now<b.getLong("QuestNext") || (q=pick(data))==null)return;
            NBTTagCompound entry=new NBTTagCompound();
            entry.setString("Id",q.id);
            NBTTagList list=new NBTTagList();list.appendTag(entry);
            b.setTag("Active",list);
            b.removeTag("QuestNext");
            b.removeTag("RaceGate"); b.removeTag("RaceStamp");
            int duration=interval(p);
            b.setInteger("QuestSpan",duration);
            b.setLong("QuestEnd",now+duration);
            b.setBoolean("PreferCurrent",q==Quest.CROWNS);
            if(b.getInteger("Failures")>=3)b.setInteger("Failures",0);
            notice(b,1);
        }
        if(ready(b,q))return;
        long left=b.getLong("QuestEnd")-now;
        if(left<=0) {
            drop(b,q);
            int misses=b.getInteger("Failures")+1;
            b.setInteger("Failures",misses);
            if(misses>=3)b.setInteger("Penalty",3);
            b.setLong("QuestNext",now+interval(p));
            notice(b,5);
            return;
        }
        if(q==Quest.CROWNS){
            int count=0;
            for(QueenVariant variant:QueenVariant.values())if(data.hasTamedQueen(variant))count++;
            b.setInteger("Chain_crowns",Math.max(b.getInteger("Chain_crowns"),count));
            if(ready(b,q)){notice(b,4);return;}
        }
        int stage=b.getInteger("QuestNotice");
        if(left<=6000 && stage<3)notice(b,3);
        else if(left<=b.getInteger("QuestSpan")/2 && stage==1)notice(b,2);
    }

    @SubscribeEvent
    public static void questTick(net.minecraftforge.fml.common.gameevent.TickEvent.PlayerTickEvent e) {
        if(e.phase!=net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END || !(e.player instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)e.player;
        raceCueTick(p);
        if(p.ticksExisted%20!=0 || !p.isEntityAlive() || p.isSpectator())return;
        BestiaryProgress data=BestiaryProgress.get(p);
        if(data==null)return;
        NBTTagCompound b=data.system;
        int old=b.getInteger("QuestSerial"),last=b.getInteger("AppliedQuestRank"),count=b.getInteger("Chain_crowns");
        updateRank(data);
        if(last!=rank(b))applyHealth(p);
        pulse(p,data,p.world.getTotalWorldTime());
        penalize(p,b);
        if(old!=b.getInteger("QuestSerial") || last!=rank(b) || count!=b.getInteger("Chain_crowns")
                || (current(b)!=null && p.ticksExisted%400==0)) BestiaryProgressNetwork.sendSystem(p);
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
    private static NBTTagList active(NBTTagCompound book) { return book.getTagList("Active", Constants.NBT.TAG_COMPOUND); }

    private static int index(NBTTagCompound book, Quest quest) {
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++) if (list.getCompoundTagAt(i).getString("Id").equals(quest.id)) return i;
        return -1;
    }

    static boolean isActive(NBTTagCompound book, Quest quest) { return index(book, quest) >= 0; }

    static int progressOf(NBTTagCompound book, Quest quest) {
        if(!isActive(book,quest))return 0;
        if (quest.type == Type.CHAIN) return book.getInteger("Chain_" + quest.id);
        int i = index(book, quest);
        return i < 0 ? 0 : active(book).getCompoundTagAt(i).getInteger("Progress");
    }

    static boolean ready(NBTTagCompound book, Quest quest) {
        if (quest.type == Type.CHAIN) return progressOf(book, quest) >= quest.target && !doneForever(book, quest);
        return progressOf(book, quest) >= quest.target && isActive(book, quest);
    }
    static int activeCount(NBTTagCompound book) { return active(book).tagCount(); }

    static boolean doneToday(NBTTagCompound book, Quest quest) { return (book.getInteger("Claimed") >> quest.ordinal() & 1) != 0; }

    static boolean doneForever(NBTTagCompound book, Quest quest) { return !quest.repeating() && (book.getInteger("Done2") >> quest.ordinal() & 1) != 0; }

    /** Takes a quest. Returns false when it is not on offer, already taken or finished, or the book is full. */
    static boolean accept(NBTTagCompound book, Quest quest, long day, int salt) {return false;}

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
        if (current(book)!=quest || !ready(book, quest)) return null;
        NBTTagList kept = new NBTTagList();
        NBTTagList list = active(book);
        for (int i = 0; i < list.tagCount(); i++)
            if (!list.getCompoundTagAt(i).getString("Id").equals(quest.id)) kept.appendTag(list.getCompoundTagAt(i));
        book.setTag("Active", kept);
        if (quest.mandate()) book.setInteger("Offence", 0);
        if (quest.daily()) book.setInteger("DailiesDone", dailiesDone(book) + 1);
        if (quest.repeating()) book.setInteger("Claimed", book.getInteger("Claimed") | 1 << quest.ordinal());
        else book.setInteger("Done2", book.getInteger("Done2") | 1 << quest.ordinal());
        book.setBoolean("QuestEarly",true);
        book.setInteger("QuestNotice",0);
        book.removeTag("QuestNext");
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
        if (player == null || !counted(kind)) return;
        record(player, kind, amount);
        // A deed done in company counts for the teammates standing by. A duel and a run without a scratch stay one's own.
        if (kind != Kind.FLAWLESS && kind != Kind.DUEL)
            for (EntityPlayerMP mate : HunterTeam.nearMates(player)) record(mate, kind, amount);
    }

    /** The deeds the System counts: the race with the gates and the easy first quests. */
    private static boolean counted(Kind kind) { return kind == Kind.GATE_RACE || kind == Kind.FLAWLESS || kind == Kind.HARVEST || kind == Kind.SLAY; }

    static void startRace(EntityPlayerMP p,GateData.Gate gate) {
        if(p.isSpectator() || !wants(p,Quest.GATE_RACE))return;
        NBTTagCompound b=BestiaryProgress.get(p).system;
        b.setInteger("RaceGate",gate.id);
        b.setLong("RaceStamp",gate.raceStart);
        BestiaryProgressNetwork.sendSystem(p);
    }

    static int raceTicks(EntityPlayerMP p,NBTTagCompound b) {
        if(p.dimension!=GateSystem.ID || current(b)!=Quest.GATE_RACE || !b.hasKey("RaceStamp")
                || ready(b,Quest.GATE_RACE) || GateRules.instanceAt(p.posX)!=b.getInteger("RaceGate"))return -1;
        long elapsed=p.getServer().getWorld(0).getTotalWorldTime()+1-b.getLong("RaceStamp");
        return (int)Math.max(0,6600L-elapsed);
    }

    // Server-only observations. Loading an existing quest or requesting a UI sync cannot synthesize a cue.
    private static final java.util.Map<EntityPlayerMP, RaceCue> RACE_CUES = new java.util.WeakHashMap<>();

    private static final class RaceCue {
        final int gate, ticks;
        final long stamp;

        RaceCue(int gate, long stamp, int ticks) { this.gate=gate; this.stamp=stamp; this.ticks=ticks; }
    }

    private static void raceCueTick(EntityPlayerMP player) {
        if (player.dimension != GateSystem.ID || !player.isEntityAlive() || player.isSpectator()) {
            RACE_CUES.remove(player);
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(player);
        NBTTagCompound b = progress == null ? null : progress.system;
        int left = b == null ? -1 : raceTicks(player, b);
        if (left < 20 || left > 201) {
            RACE_CUES.remove(player);
            return;
        }
        int id = b.getInteger("RaceGate");
        long stamp = b.getLong("RaceStamp");
        net.minecraft.world.WorldServer world = player.getServer().getWorld(0);
        GateData.Gate gate = GateData.get(world).gates.get(id);
        if (gate == null || gate.rank != 1 || gate.private_() || gate.broken || gate.cleared
                || stamp <= 0L || gate.raceStart != stamp) {
            RACE_CUES.remove(player);
            return;
        }
        RaceCue previous = RACE_CUES.get(player);
        if (previous != null && previous.gate == id && previous.stamp == stamp) {
            if (previous.ticks == left) return;
            if (left + 1 == previous.ticks && NoticeCues.isRaceCue(left)) NoticeCues.race(player, left);
        }
        RACE_CUES.put(player, new RaceCue(id, stamp, left));
    }

    private static void moonDefeated(EntityHollowMoon boss) {
        if(boss.dimension!=GateSystem.ID || !boss.getEntityData().getBoolean("NecroCraftGateBoss"))return;
        net.minecraft.world.WorldServer w=boss.getServer().getWorld(0);
        GateData.Gate gate=GateData.get(w).gates.get(boss.getEntityData().getInteger(GateDungeon.TAG));
        if(gate==null || gate.rank!=1 || gate.private_() || gate.raceStart<=0 || gate.broken || gate.cleared
                || w.getTotalWorldTime()+1-gate.raceStart>6600L)return;
        for(EntityPlayerMP p:boss.getServer().getPlayerList().getPlayers()) {
            if(p.dimension!=GateSystem.ID || !p.isEntityAlive() || p.isSpectator()
                    || GateRules.instanceAt(p.posX)!=gate.id || !wants(p,Quest.GATE_RACE))continue;
            NBTTagCompound b=BestiaryProgress.get(p).system;
            if(b.getInteger("RaceGate")==gate.id && b.getLong("RaceStamp")==gate.raceStart)
                record(p,Kind.GATE_RACE,1);
        }
    }

    private static void record(EntityPlayerMP player, Kind kind, int amount) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        NBTTagCompound b=progress.system;
        if(!counted(kind) && kind!=Kind.SECRET)return;
        Quest q=current(b);
        if(q==null || q.kind!=kind || ready(b,q))return;
        pulse(player,progress,player.world.getTotalWorldTime());
        if(current(b)==q && !progress(b,kind,amount).isEmpty())notice(b,4);
        BestiaryProgressNetwork.sendSystem(player);
    }

    static void penalize(EntityPlayerMP player, NBTTagCompound book) {
        int missed = book.getInteger("Penalty");
        // A penalty waits until the player is out of the dungeon.
        if (missed <= 0 || inDungeon(player) || !player.isEntityAlive() || player.isSpectator()) return;
        book.setInteger("Penalty", 0);
        PenaltySystem.punish(player, book, missed);
    }

    /** An action chosen on the System page of the bestiary: 0 accept, 1 claim. */
    static void act(EntityPlayerMP player, int action, String id) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()) return;
        NBTTagCompound book = progress.system;
        pulse(player,progress,player.world.getTotalWorldTime());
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
        BestiaryProgressNetwork.sendProgress(player);
    }

    static void applyHealth(EntityPlayerMP player) {
        PlayerStats.apply(player);
        BestiaryProgress progress = BestiaryProgress.get(player);
        IAttributeInstance health = player.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        if (progress == null || health == null) return;
        AttributeModifier old = health.getModifier(HEALTH_ID);
        if (old != null) health.removeModifier(HEALTH_ID);
        updateRank(progress);
        int rank = rank(progress.system);
        progress.system.setInteger("AppliedQuestRank",rank);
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
            pulse(player,progress,player.world.getTotalWorldTime());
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

    static void chain(@Nullable EntityPlayerMP player,Quest quest,int value) { /* computed from owned souls in pulse */ }

    static void hidden(@Nullable EntityPlayerMP player,Quest quest) {
        if(player!=null && quest==Quest.CLEAN_CURRENT)record(player,Kind.SECRET,1);
    }

    private static void spoil(EntityPlayerMP player, Quest quest, String why) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !drop(progress.system, quest)) return;
        PenaltySystem.announce(player, "necrocraft.system.spoiled_" + why,
                new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name"));
        BestiaryProgressNetwork.sendSystem(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if(!event.isCanceled() && !event.getEntity().world.isRemote && event.getEntityLiving() instanceof EntityHollowMoon)
            moonDefeated((EntityHollowMoon)event.getEntityLiving());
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
        // Only blows of the player's own hand count towards the run without a scratch.
        if (!servant) event(killer, Kind.FLAWLESS, 1);
        event(killer, Kind.SLAY, 1);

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
