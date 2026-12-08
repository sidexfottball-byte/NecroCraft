package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class BestiaryProgress {
    private final Map<QueenVariant, QueenTaming> queenTaming = new EnumMap<>(QueenVariant.class);
    private final int[] playerUpgrades = new int[PlayerUpgrade.values().length];
    /** Class rank, contracts and trials of the System; see {@link SystemQuests}. */
    NBTTagCompound system = new NBTTagCompound();
    private static final ResourceLocation KEY = new ResourceLocation(NecroCraft.ID, "bestiary_progress");

    @CapabilityInject(BestiaryProgress.class)
    private static Capability<BestiaryProgress> capability = null;

    private final Map<ResourceLocation, Integer> counts = new HashMap<>();
    private final Map<ResourceLocation, SoulProgress> souls = new HashMap<>();
    private final Map<ServantType, NBTTagCompound> variants = new EnumMap<>(ServantType.class);
    private int playerExperience;
    private int mana = maxManaAtLevel(1);
    RestorationCircle circle;
    long circleReadyAt;
    int personalUnlocked;
    int personalTrials;
    PersonalTrials.Aim aimTrial;
    long resolveUntil, resolveReady;
    int personalLayout = PersonalSkill.DEFAULT_LAYOUT;
    final int[] summonSlots = new int[SummonLayout.SLOTS];
    final long[] personalReady = new long[PersonalSkill.values().length];
    long domainUntil;
    net.minecraft.world.World domainWorld;
    private final Map<ServantType, Long> summonReadyAt = new EnumMap<>(ServantType.class);
    private final Map<ServantType, long[]> skillReadyAt = new EnumMap<>(ServantType.class);
    private int goldenEggSeconds;
    private boolean goldenEggReady;
    private boolean nextSheepBlue;
    private long goldenEggLastSecond = Long.MIN_VALUE;

    private BestiaryProgress() {}

    static void register() {
        CapabilityManager.INSTANCE.register(BestiaryProgress.class, new Storage(), BestiaryProgress::new);
    }

    @Nullable
    static BestiaryProgress get(EntityPlayer player) {
        return player.getCapability(capability, null);
    }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof EntityPlayerMP) {
            event.addCapability(KEY, new Provider());
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerMP)) {
            return;
        }
        // Forge also clones the player when they return from the End.
        BestiaryProgress original = get(event.getOriginal());
        BestiaryProgress replacement = get(event.getEntityPlayer());
        if (original != null && replacement != null) {
            replacement.counts.clear();
            replacement.counts.putAll(original.counts);
            replacement.souls.clear();
            replacement.souls.putAll(original.souls);
            replacement.variants.clear();
            replacement.variants.putAll(original.variants);
            replacement.playerExperience = original.playerExperience;
            replacement.mana = original.mana;
            replacement.circleReadyAt = original.circleReadyAt;
            replacement.personalUnlocked = original.personalUnlocked;
            replacement.personalTrials = original.personalTrials;
            replacement.resolveReady = original.resolveReady;
            replacement.personalLayout = original.personalLayout;
            System.arraycopy(original.summonSlots,0,replacement.summonSlots,0,SummonLayout.SLOTS);
            System.arraycopy(original.personalReady, 0, replacement.personalReady, 0, original.personalReady.length);
            replacement.summonReadyAt.clear();
            replacement.summonReadyAt.putAll(original.summonReadyAt);
            replacement.skillReadyAt.clear();
            original.skillReadyAt.forEach((type, slots) -> replacement.skillReadyAt.put(type, slots.clone()));
            replacement.goldenEggSeconds = original.goldenEggSeconds;
            replacement.goldenEggReady = original.goldenEggReady;
            replacement.nextSheepBlue = original.nextSheepBlue;
            replacement.goldenEggLastSecond = original.goldenEggLastSecond;
            replacement.queenTaming.clear();
            replacement.queenTaming.putAll(original.queenTaming);
            System.arraycopy(original.playerUpgrades, 0, replacement.playerUpgrades, 0, original.playerUpgrades.length);
            replacement.system = original.system.copy();
        }
    }

    Map<ResourceLocation, Integer> snapshot() {
        return new HashMap<>(counts);
    }

    Map<ResourceLocation, SoulProgress> soulSnapshot() {
        return new HashMap<>(souls);
    }

    int playerExperience() {
        return playerExperience;
    }

    boolean gainPlayerExperience(int amount) {
        int next = SoulProgress.cappedExperience((long) playerExperience + Math.max(0, amount));
        if (next == playerExperience) {
            return false;
        }
        playerExperience = next;
        return true;
    }

    boolean gainSoulExperience(ResourceLocation mob, int amount) {
        return hasUnlocked(mob) && updateSoul(mob, soul(mob).gain(amount));
    }

    boolean raiseRank(ResourceLocation mob, int skill) {
        ServantType type = ServantType.byId(mob);
        return type != null && (skill >= SoulProgress.SKILL_COUNT || type.hasSkills())
                && hasUnlocked(mob) && updateSoul(mob, soul(mob).raise(skill));
    }

    void captureVariant(ServantType type, EntityLivingBase victim) {
        NBTTagCompound variant = ServantVariant.capture(victim);
        if (variant != null) variants.put(type, variant);
    }

    @Nullable
    NBTTagCompound variant(ServantType type) {
        return variants.get(type);
    }

    SoulProgress soul(ResourceLocation mob) {
        return souls.getOrDefault(mob, SoulProgress.EMPTY);
    }

    private boolean updateSoul(ResourceLocation mob, SoulProgress next) {
        if (next == soul(mob)) {
            return false;
        }
        souls.put(mob, next);
        return true;
    }

    boolean hasUnlocked(ResourceLocation mob) {
        QueenVariant queen = QueenVariant.fromSoul(mob);
        return (queen != null && hasTamedQueen(queen))
                || counts.getOrDefault(mob, 0) >= BestiaryKills.requiredKills(mob);
    }

    boolean hasTamedQueen(QueenVariant variant) {
        return queenTaming.getOrDefault(variant, QueenTaming.EMPTY).tamed;
    }

    int queenTameChance(QueenVariant variant) {
        QueenTaming state = queenTaming.getOrDefault(variant, QueenTaming.EMPTY);
        if (state.tamed) return 0;
        NecroCraftConfig.SpiderQueen config = NecroCraftConfig.SPIDER_QUEEN;
        int chance = (int) Math.min(config.tameChanceCap, config.tameBaseChance + (long) config.tameFailureBonus * state.failures);
        return state.victoryBonus ? Math.min(config.tameVictoryCap, chance + config.tameVictoryBonus) : chance;
    }

    void queenTameAttempt(QueenVariant variant, boolean success) {
        QueenTaming state = queenTaming.getOrDefault(variant, QueenTaming.EMPTY);
        int failures = !success && state.failures < Integer.MAX_VALUE ? state.failures + 1 : state.failures;
        queenTaming.put(variant, new QueenTaming(success, false, failures));
    }

    void queenVictoryBonus(QueenVariant variant) {
        QueenTaming state = queenTaming.get(variant);
        if (state != null && state.failures > 0 && !state.tamed && !state.victoryBonus) {
            queenTaming.put(variant, new QueenTaming(false, true, state.failures));
        }
    }

    int upgradeRank(PlayerUpgrade upgrade) { return playerUpgrades[upgrade.ordinal()]; }

    /** Free rank from the System, up to the maximum. */
    boolean grantUpgrade(PlayerUpgrade upgrade) {
        if (playerUpgrades[upgrade.ordinal()] >= upgrade.maxRank()) return false;
        playerUpgrades[upgrade.ordinal()]++;
        return true;
    }

    int[] upgradeSnapshot() { return playerUpgrades.clone(); }

    boolean purchaseUpgrade(EntityPlayerMP player, PlayerUpgrade upgrade) {
        if (upgradeRank(upgrade) >= upgrade.maxRank() || player.experienceLevel < PlayerUpgrade.XP_COST
                || upgrade == PlayerUpgrade.UNBROKEN && (personalTrials & PersonalTrials.ENDURED) == 0) return false;
        player.addExperienceLevel(-PlayerUpgrade.XP_COST);
        playerUpgrades[upgrade.ordinal()]++;
        return true;
    }

    int mana() {
        return mana;
    }

    public static int maxManaAtLevel(int level) {
        return 100 + 5 * level;
    }

    int maxMana() {
        int full = maxManaAtLevel(SoulProgress.levelAt(playerExperience))
                + PlayerStats.read(system)[PlayerStats.INTELLECT] * PlayerStats.MANA_PER_INTELLECT
                + PlayerUpgrade.RESERVE.manaBonus(upgradeRank(PlayerUpgrade.RESERVE));
        if (ShadowMonarch.is(system)) full += full * ShadowMonarch.MANA_PERCENT / 100;
        // A debt to the System takes half of the reserve until it is worked off.
        return system.getInteger("Debt") > 0 ? full / 2 : full;
    }

    void changeMana(int amount) {
        mana = Math.max(0, Math.min(maxMana(), mana + amount));
    }

    boolean canSummon(ServantType type, long now) {
        return now >= summonReadyAt.getOrDefault(summonCooldownType(type), 0L);
    }

    void delaySummon(ServantType type, long readyAt) {
        summonReadyAt.put(summonCooldownType(type), readyAt);
    }

    private static ServantType summonCooldownType(ServantType type) {
        // All Queens share the existing death cooldown and its original save key.
        return type.isQueen() ? ServantType.SPIDER_QUEEN : type;
    }

    long skillReadyAt(ServantType type, int slot) {
        long[] slots = skillReadyAt.get(type);
        return slots == null ? 0 : slots[slot];
    }

    void setSkillReadyAt(ServantType type, int slot, long readyAt) {
        skillReadyAt.computeIfAbsent(type, ignored -> new long[SoulProgress.NODE_COUNT])[slot] = readyAt;
    }

    boolean goldenEggReady() {
        return goldenEggReady;
    }

    boolean useNextSheepColor() {
        boolean blue = nextSheepBlue;
        nextSheepBlue = !blue;
        return blue;
    }

    boolean advanceGoldenEgg(long second, int interval) {
        if (goldenEggReady || goldenEggLastSecond == second) {
            return false;
        }
        goldenEggLastSecond = second;
        if (goldenEggSeconds < interval) {
            goldenEggSeconds++;
        }
        if (goldenEggSeconds < interval) {
            return false;
        }
        goldenEggReady = true;
        goldenEggSeconds = 0;
        return true;
    }

    boolean consumeGoldenEgg() {
        if (!goldenEggReady) {
            return false;
        }
        goldenEggReady = false;
        return true;
    }

    /** Kills no longer open a creature: shadow extraction does. Old saves keep what they had counted. */
    boolean recordKill(ResourceLocation mob) {
        return false;
    }

    /** A successful extraction opens the creature for good. */
    /** Takes a shadow back out of the book; what it has learned is kept for when it is won again. */
    void forget(ResourceLocation mob) {
        counts.remove(mob);
    }

    void extract(ResourceLocation mob) {
        counts.put(mob, BestiaryKills.requiredKills(mob));
    }

    private static final class QueenTaming {
        static final QueenTaming EMPTY = new QueenTaming(false, false, 0);
        final boolean tamed;
        final boolean victoryBonus;
        final int failures;

        QueenTaming(boolean tamed, boolean victoryBonus, int failures) {
            this.tamed = tamed;
            this.victoryBonus = victoryBonus;
            this.failures = Math.max(0, failures);
        }
    }

    private static final class Storage implements Capability.IStorage<BestiaryProgress> {
        @Override
        public NBTTagCompound writeNBT(Capability<BestiaryProgress> type, BestiaryProgress progress, EnumFacing side) {
            NBTTagCompound data = new NBTTagCompound();
            NBTTagCompound counts = new NBTTagCompound();
            progress.counts.forEach((mob, kills) -> counts.setInteger(mob.toString(), kills));
            data.setTag("Kills", counts);
            data.setInteger("PlayerExperience", progress.playerExperience);
            NBTTagCompound souls = new NBTTagCompound();
            progress.souls.forEach((mob, soul) -> {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setInteger("Experience", soul.experience());
                entry.setIntArray("Ranks", soul.savedRanks());
                souls.setTag(mob.toString(), entry);
            });
            data.setTag("Souls", souls);
            NBTTagCompound variants = new NBTTagCompound();
            progress.variants.forEach((servant, variant) -> variants.setTag(servant.id.toString(), variant));
            data.setTag("Variants", variants);
            data.setInteger("Mana", progress.mana);
            data.setLong("CircleReadyAt", progress.circleReadyAt);
            data.setInteger("PersonalUnlocked", progress.personalUnlocked);
            data.setInteger("PersonalTrials", progress.personalTrials);
            data.setLong("ResolveReady", progress.resolveReady);
            data.setInteger("PersonalLayoutV2", progress.personalLayout);
            NBTTagCompound shortcuts = new NBTTagCompound();
            for (int i=0;i<SummonLayout.SLOTS;i++) {
                ServantType servant = ServantType.forShortcut(progress.summonSlots[i]);
                if (servant!=null) shortcuts.setString(Integer.toString(i),servant.id.toString());
            }
            data.setTag("SummonShortcuts",shortcuts);
            for (PersonalSkill skill : PersonalSkill.values()) data.setLong("PersonalReady_" + skill.id, progress.personalReady[skill.ordinal()]);
            NBTTagCompound cooldowns = new NBTTagCompound();
            progress.summonReadyAt.forEach((servant, readyAt) -> cooldowns.setLong(servant.id.toString(), readyAt));
            data.setTag("SummonReadyAt", cooldowns);
            NBTTagCompound skills = new NBTTagCompound();
            progress.skillReadyAt.forEach((servant, slots) -> {
                NBTTagCompound timers = new NBTTagCompound();
                for (int slot = 0; slot < slots.length; slot++) {
                    timers.setLong(Integer.toString(slot), slots[slot]);
                }
                skills.setTag(servant.id.toString(), timers);
            });
            data.setTag("SkillReadyAt", skills);
            data.setInteger("GoldenEggSeconds", progress.goldenEggSeconds);
            data.setBoolean("GoldenEggReady", progress.goldenEggReady);
            data.setBoolean("NextSheepBlue", progress.nextSheepBlue);
            NBTTagCompound taming = new NBTTagCompound();
            progress.queenTaming.forEach((variant, state) -> {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setBoolean("Tamed", state.tamed);
                entry.setBoolean("VictoryBonus", state.victoryBonus);
                entry.setInteger("Failures", state.failures);
                taming.setTag(variant.id, entry);
            });
            data.setTag("QueenTaming", taming);
            data.setIntArray("PlayerUpgrades", progress.playerUpgrades);
            data.setTag("System", progress.system.copy());
            return data;
        }

        @Override
        public void readNBT(Capability<BestiaryProgress> type, BestiaryProgress progress, EnumFacing side, NBTBase nbt) {
            progress.counts.clear();
            progress.souls.clear();
            progress.variants.clear();
            progress.playerExperience = 0;
            progress.mana = maxManaAtLevel(1);
            progress.circle = null;
            progress.circleReadyAt = 0;
            progress.summonReadyAt.clear();
            progress.skillReadyAt.clear();
            progress.goldenEggSeconds = 0;
            progress.goldenEggReady = false;
            progress.nextSheepBlue = false;
            progress.goldenEggLastSecond = Long.MIN_VALUE;
            progress.queenTaming.clear();
            java.util.Arrays.fill(progress.playerUpgrades, 0);
            if (!(nbt instanceof NBTTagCompound)) {
                return;
            }
            NBTTagCompound data = (NBTTagCompound) nbt;
            progress.circleReadyAt = Math.max(0, data.getLong("CircleReadyAt"));
            progress.personalUnlocked = data.getInteger("PersonalUnlocked") & PersonalSkill.mask();
            progress.personalTrials = data.getInteger("PersonalTrials") & PersonalTrials.ALL;
            progress.resolveReady = Math.max(0, data.getLong("ResolveReady"));
            progress.resolveUntil = 0;
            int layout = data.hasKey("PersonalLayoutV2") ? data.getInteger("PersonalLayoutV2")
                    : data.hasKey("PersonalLayout") ? PersonalSkill.migrateLayout(data.getInteger("PersonalLayout")) : PersonalSkill.DEFAULT_LAYOUT;
            progress.personalLayout = PersonalSkill.validLayout(layout) ? layout : PersonalSkill.DEFAULT_LAYOUT;
            java.util.Arrays.fill(progress.summonSlots,0);
            NBTTagCompound shortcuts = data.getCompoundTag("SummonShortcuts");
            for (int i=0;i<SummonLayout.SLOTS;i++) for (ServantType servant:ServantType.values()) {
                if (!servant.isRemoved() && servant.id.toString().equals(shortcuts.getString(Integer.toString(i)))) {
                    SummonLayout.assign(progress.summonSlots,i,servant.ordinal()+1);
                    break;
                }
            }
            for (PersonalSkill skill : PersonalSkill.values()) progress.personalReady[skill.ordinal()] = Math.max(0, data.getLong("PersonalReady_" + skill.id));
            if (data.hasKey("QueenTaming", NBT.TAG_COMPOUND)) {
                NBTTagCompound taming = data.getCompoundTag("QueenTaming");
                for (QueenVariant variant : QueenVariant.values()) {
                    if (taming.hasKey(variant.id, NBT.TAG_COMPOUND)) {
                        NBTTagCompound entry = taming.getCompoundTag(variant.id);
                        progress.queenTaming.put(variant, new QueenTaming(entry.getBoolean("Tamed"),
                                entry.getBoolean("VictoryBonus"), entry.getInteger("Failures")));
                    }
                }
            } else if (data.hasKey("QueenTamed") || data.hasKey("QueenVictoryBonus") || data.hasKey("BossTamingFailures")) {
                progress.queenTaming.put(QueenVariant.CRIMSON, new QueenTaming(data.getBoolean("QueenTamed"),
                        data.getBoolean("QueenVictoryBonus"), data.getInteger("BossTamingFailures")));
            }
            int[] ranks = data.getIntArray("PlayerUpgrades");
            if (ranks.length == 0) ranks = new int[]{data.getInteger("BossLootLuck")};
            for (int i = 0; i < Math.min(ranks.length, progress.playerUpgrades.length); i++) {
                progress.playerUpgrades[i] = Math.max(0, Math.min(PlayerUpgrade.values()[i].maxRank(), ranks[i]));
            }
            progress.system = data.getCompoundTag("System");
            progress.goldenEggReady = data.getBoolean("GoldenEggReady");
            progress.nextSheepBlue = data.getBoolean("NextSheepBlue");
            if (!progress.goldenEggReady) {
                progress.goldenEggSeconds = Math.max(0, data.getInteger("GoldenEggSeconds"));
            }
            progress.playerExperience = SoulProgress.cappedExperience(data.getInteger("PlayerExperience"));
            if (data.hasKey("Mana", NBT.TAG_INT)) {
                progress.mana = Math.max(0, Math.min(progress.maxMana(), data.getInteger("Mana")));
            }
            if (data.hasKey("SummonReadyAt", NBT.TAG_COMPOUND)) {
                NBTTagCompound cooldowns = data.getCompoundTag("SummonReadyAt");
                for (ServantType servant : ServantType.values()) {
                    long readyAt = cooldowns.getLong(servant.id.toString());
                    if (readyAt > 0) {
                        progress.summonReadyAt.put(servant, readyAt);
                    }
                }
            } else if (data.getLong("ZombieReadyAt") > 0) {
                progress.summonReadyAt.put(ServantType.ZOMBIE, data.getLong("ZombieReadyAt"));
            }
            NBTTagCompound skills = data.getCompoundTag("SkillReadyAt");
            for (ServantType servant : ServantType.values()) {
                NBTTagCompound timers = skills.getCompoundTag(servant.id.toString());
                for (int slot = 0; slot < SoulProgress.NODE_COUNT; slot++) {
                    long readyAt = timers.getLong(Integer.toString(slot));
                    if (readyAt > 0) {
                        progress.setSkillReadyAt(servant, slot, readyAt);
                    }
                }
            }
            // Earlier versions stored kill counts directly at the root.
            NBTTagCompound counts = data.hasKey("Kills", NBT.TAG_COMPOUND) ? data.getCompoundTag("Kills") : data;
            for (String key : counts.getKeySet()) {
                ResourceLocation mob = new ResourceLocation(key);
                if (!counts.hasKey(key, NBT.TAG_INT)) continue;
                ServantType named = ServantType.byId(mob);
                if (QueenVariant.fromSoul(mob) == null && (named == null || !named.isNamed())) {
                    if (!"minecraft".equals(mob.getResourceDomain()) && SpiderFieldGuide.of(mob)==null && !EntityThief.ID.equals(mob) && !EntityGoblinGatherer.ID.equals(mob)) continue;
                    Class<? extends Entity> entity = EntityList.getClass(mob);
                    if (entity == null || !EntityLiving.class.isAssignableFrom(entity)) continue;
                }
                int kills = Math.min(counts.getInteger(key), BestiaryKills.requiredKills(mob));
                if (kills > 0) {
                    progress.counts.put(mob, kills);
                }
            }
            NBTTagCompound souls = data.getCompoundTag("Souls");
            Set<ResourceLocation> knownSouls = new HashSet<>(progress.counts.keySet());
            for (QueenVariant queen : QueenVariant.values()) {
                if (progress.hasTamedQueen(queen)) knownSouls.add(queen.soulId);
            }
            for (ResourceLocation mob : knownSouls) {
                if (progress.hasUnlocked(mob) && souls.hasKey(mob.toString(), NBT.TAG_COMPOUND)) {
                    NBTTagCompound entry = souls.getCompoundTag(mob.toString());
                    progress.souls.put(mob, SoulProgress.restore(entry.getInteger("Experience"), entry.getIntArray("Ranks")));
                }
            }
            NBTTagCompound variants = data.getCompoundTag("Variants");
            for (ServantType servant : ServantType.values()) {
                String key = servant.id.toString();
                if (progress.hasUnlocked(servant.id) && variants.hasKey(key, NBT.TAG_COMPOUND)) {
                    progress.variants.put(servant, variants.getCompoundTag(key));
                }
            }
        }
    }

    private static final class Provider implements ICapabilitySerializable<NBTTagCompound> {
        private final BestiaryProgress progress = new BestiaryProgress();

        @Override
        public boolean hasCapability(Capability<?> type, @Nullable EnumFacing facing) {
            return type == capability;
        }

        @Nullable
        @Override
        public <T> T getCapability(Capability<T> type, @Nullable EnumFacing facing) {
            return hasCapability(type, facing) ? capability.cast(progress) : null;
        }

        @Override
        public NBTTagCompound serializeNBT() {
            return (NBTTagCompound) capability.writeNBT(progress, null);
        }

        @Override
        public void deserializeNBT(NBTTagCompound nbt) {
            capability.readNBT(progress, null, nbt);
        }
    }
}
