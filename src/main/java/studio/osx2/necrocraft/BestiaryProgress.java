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
import java.util.Map;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class BestiaryProgress {
    private boolean queenTamed;
    private boolean queenVictoryBonus;
    private int bossTamingFailures;
    private final int[] playerUpgrades = new int[PlayerUpgrade.values().length];
    private static final ResourceLocation KEY = new ResourceLocation(NecroCraft.ID, "bestiary_progress");

    @CapabilityInject(BestiaryProgress.class)
    private static Capability<BestiaryProgress> capability = null;

    private final Map<ResourceLocation, Integer> counts = new HashMap<>();
    private final Map<ResourceLocation, SoulProgress> souls = new HashMap<>();
    private final Map<ServantType, NBTTagCompound> variants = new EnumMap<>(ServantType.class);
    private int playerExperience;
    private int mana = maxManaAtLevel(1);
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
            replacement.summonReadyAt.clear();
            replacement.summonReadyAt.putAll(original.summonReadyAt);
            replacement.skillReadyAt.clear();
            original.skillReadyAt.forEach((type, slots) -> replacement.skillReadyAt.put(type, slots.clone()));
            replacement.goldenEggSeconds = original.goldenEggSeconds;
            replacement.goldenEggReady = original.goldenEggReady;
            replacement.nextSheepBlue = original.nextSheepBlue;
            replacement.goldenEggLastSecond = original.goldenEggLastSecond;
            replacement.queenTamed = original.queenTamed;
            replacement.queenVictoryBonus = original.queenVictoryBonus;
            replacement.bossTamingFailures = original.bossTamingFailures;
            System.arraycopy(original.playerUpgrades, 0, replacement.playerUpgrades, 0, original.playerUpgrades.length);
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
        return (type == null || type.hasSkills()) && hasUnlocked(mob) && updateSoul(mob, soul(mob).raise(skill));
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
        return counts.getOrDefault(mob, 0) >= BestiaryKills.requiredKills(mob);
    }

    int queenTameChance() {
        if (queenTamed) return 0;
        NecroCraftConfig.SpiderQueen config = NecroCraftConfig.SPIDER_QUEEN;
        int chance = (int) Math.min(config.tameChanceCap, config.tameBaseChance + (long) config.tameFailureBonus * bossTamingFailures);
        return queenVictoryBonus ? Math.min(config.tameVictoryCap, chance + config.tameVictoryBonus) : chance;
    }

    void queenTameAttempt(boolean success) {
        queenTamed = success;
        queenVictoryBonus = false;
        if (!success && bossTamingFailures < Integer.MAX_VALUE) bossTamingFailures++;
    }

    void queenVictoryBonus() {
        if (bossTamingFailures > 0 && !queenTamed) queenVictoryBonus = true;
    }

    int upgradeRank(PlayerUpgrade upgrade) { return playerUpgrades[upgrade.ordinal()]; }

    int[] upgradeSnapshot() { return playerUpgrades.clone(); }

    boolean purchaseUpgrade(EntityPlayerMP player, PlayerUpgrade upgrade) {
        if (upgradeRank(upgrade) >= PlayerUpgrade.MAX_RANK || player.experienceLevel < PlayerUpgrade.XP_COST) return false;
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
        return maxManaAtLevel(SoulProgress.levelAt(playerExperience))
                + PlayerUpgrade.RESERVE.manaBonus(upgradeRank(PlayerUpgrade.RESERVE));
    }

    void changeMana(int amount) {
        mana = Math.max(0, Math.min(maxMana(), mana + amount));
    }

    boolean canSummon(ServantType type, long now) {
        return now >= summonReadyAt.getOrDefault(type, 0L);
    }

    void delaySummon(ServantType type, long readyAt) {
        summonReadyAt.put(type, readyAt);
    }

    long skillReadyAt(ServantType type, int slot) {
        long[] slots = skillReadyAt.get(type);
        return slots == null ? 0 : slots[slot];
    }

    void setSkillReadyAt(ServantType type, int slot, long readyAt) {
        skillReadyAt.computeIfAbsent(type, ignored -> new long[SoulProgress.SKILL_COUNT])[slot] = readyAt;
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

    boolean recordKill(ResourceLocation mob) {
        int previous = counts.getOrDefault(mob, 0);
        if (previous >= BestiaryKills.requiredKills(mob)) {
            return false;
        }
        counts.put(mob, previous + 1);
        return true;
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
            data.setBoolean("QueenTamed", progress.queenTamed);
            data.setBoolean("QueenVictoryBonus", progress.queenVictoryBonus);
            data.setInteger("BossTamingFailures", progress.bossTamingFailures);
            data.setIntArray("PlayerUpgrades", progress.playerUpgrades);
            return data;
        }

        @Override
        public void readNBT(Capability<BestiaryProgress> type, BestiaryProgress progress, EnumFacing side, NBTBase nbt) {
            progress.counts.clear();
            progress.souls.clear();
            progress.variants.clear();
            progress.playerExperience = 0;
            progress.mana = maxManaAtLevel(1);
            progress.summonReadyAt.clear();
            progress.skillReadyAt.clear();
            progress.goldenEggSeconds = 0;
            progress.goldenEggReady = false;
            progress.nextSheepBlue = false;
            progress.goldenEggLastSecond = Long.MIN_VALUE;
            progress.queenTamed = false;
            progress.queenVictoryBonus = false;
            progress.bossTamingFailures = 0;
            java.util.Arrays.fill(progress.playerUpgrades, 0);
            if (!(nbt instanceof NBTTagCompound)) {
                return;
            }
            NBTTagCompound data = (NBTTagCompound) nbt;
            progress.queenTamed = data.getBoolean("QueenTamed");
            progress.queenVictoryBonus = data.getBoolean("QueenVictoryBonus");
            progress.bossTamingFailures = Math.max(0, data.getInteger("BossTamingFailures"));
            int[] ranks = data.getIntArray("PlayerUpgrades");
            if (ranks.length == 0) ranks = new int[]{data.getInteger("BossLootLuck")};
            for (int i = 0; i < Math.min(ranks.length, progress.playerUpgrades.length); i++) {
                progress.playerUpgrades[i] = Math.max(0, Math.min(PlayerUpgrade.MAX_RANK, ranks[i]));
            }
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
                for (int slot = 0; slot < SoulProgress.SKILL_COUNT; slot++) {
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
                Class<? extends Entity> entity = EntityList.getClass(mob);
                if ((!"minecraft".equals(mob.getResourceDomain()) && !EntitySpiderQueen.ID.equals(mob)) || entity == null
                        || !EntityLiving.class.isAssignableFrom(entity) || !counts.hasKey(key, NBT.TAG_INT)) {
                    continue;
                }
                int kills = Math.min(counts.getInteger(key), BestiaryKills.requiredKills(mob));
                if (kills > 0) {
                    progress.counts.put(mob, kills);
                }
            }
            NBTTagCompound souls = data.getCompoundTag("Souls");
            for (ResourceLocation mob : progress.counts.keySet()) {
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
