package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * The characteristics of the System. Every level above the first gives points; the points raise the player and, in the
 * Strength, Intellect and Agility branches, open the personal skills. Skills already learned in other ways stay.
 */
public final class PlayerStats {
    public static final int STRENGTH = 0, AGILITY = 1, VITALITY = 2, INTELLECT = 3, LUCK = 4, COUNT = 5;
    public static final int PER_LEVEL = 1, CAP = 40, MANA_PER_INTELLECT = 5;
    /** Experience levels paid to take every point back. */
    public static final int RESET_LEVELS = 5;
    /** Points a branch needs for its first, second and third skill. */
    public static final int[] TIERS = {5, 12, 20};
    public static final int[] BRANCHES = {STRENGTH, INTELLECT, AGILITY};
    public static final PersonalSkill[][] SKILLS = {
            {PersonalSkill.SLASH, PersonalSkill.KNIFE, PersonalSkill.BLOOD},
            {PersonalSkill.CIRCLE, PersonalSkill.CLEANSE, PersonalSkill.DOMAIN},
            {PersonalSkill.STEP, PersonalSkill.EXCHANGE, PersonalSkill.DECOY}};

    private static final String KEY = "Stats", LEGACY = "StatLegacyBonus";
    private static final int MAX_LEGACY = 2 * (SoulProgress.MAX_LEVEL - 1);

    static int legacyBonus(NBTTagCompound book) {
        return Math.max(0, Math.min(MAX_LEGACY, book.getInteger(LEGACY)));
    }

    static void migrate(NBTTagCompound book, int oldXP, boolean existing) {
        if (!book.hasKey(LEGACY))
            book.setInteger(LEGACY, existing ? 2 * (SoulProgress.levelAt(oldXP) - 1) : 0);
    }
    private static final UUID[] IDS = {
            UUID.fromString("9a4d1c52-7e10-4b6f-8a21-3f5c0d9e1a01"), UUID.fromString("9a4d1c52-7e10-4b6f-8a21-3f5c0d9e1a02"),
            UUID.fromString("9a4d1c52-7e10-4b6f-8a21-3f5c0d9e1a03"), UUID.fromString("9a4d1c52-7e10-4b6f-8a21-3f5c0d9e1a04"),
            UUID.fromString("9a4d1c52-7e10-4b6f-8a21-3f5c0d9e1a05"), UUID.fromString("9a4d1c52-7e10-4b6f-8a21-3f5c0d9e1a06")};

    private PlayerStats() {}

    static int[] read(NBTTagCompound book) {
        int[] saved = book.getIntArray(KEY), stats = new int[COUNT];
        for (int i = 0; i < COUNT && i < saved.length; i++) stats[i] = Math.max(0, Math.min(CAP, saved[i]));
        return stats;
    }

    public static int free(int level, int[] stats, int legacy) {
        int spent = 0;
        for (int value : stats) spent += value;
        return Math.max(0, PER_LEVEL * (level - 1) + Math.max(0, Math.min(MAX_LEGACY, legacy)) - spent);
    }

    /** Puts one point into a characteristic; false when there is none to spend or it is full. */
    static boolean raise(NBTTagCompound book, int level, int stat) {
        int[] stats = read(book);
        if (stat < 0 || stat >= COUNT || stats[stat] >= CAP || free(level, stats, legacyBonus(book)) <= 0) return false;
        stats[stat]++;
        book.setIntArray(KEY, stats);
        return true;
    }

    /** Takes every point back; false when none is spent. */
    static boolean clear(NBTTagCompound book) {
        boolean spent = false;
        for (int value : read(book)) spent |= value > 0;
        if (spent) book.setIntArray(KEY, new int[COUNT]);
        return spent;
    }

    static void reset(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()) return;
        if (!player.isCreative() && player.experienceLevel < RESET_LEVELS) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.window.reset_poor", RESET_LEVELS), true);
            return;
        }
        if (!clear(progress.system)) return;
        if (!player.isCreative()) player.addExperienceLevel(-RESET_LEVELS);
        apply(player);
        // Health and mana above the new ceilings are cut at once.
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
        progress.changeMana(0);
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** The personal skills opened by the points alone. */
    static int skillMask(NBTTagCompound book) {
        int[] stats = read(book);
        int mask = 0;
        for (int branch = 0; branch < BRANCHES.length; branch++)
            for (int tier = 0; tier < TIERS.length; tier++)
                if (stats[BRANCHES[branch]] >= TIERS[tier]) mask |= SKILLS[branch][tier].bit();
        return mask;
    }

    static void spend(EntityPlayerMP player, int stat) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()) return;
        if (!raise(progress.system, PlayerExperience.levelAt(progress.playerExperience()), stat)) return;
        apply(player);
        BestiaryProgressNetwork.sendProgress(player);
    }

    static void apply(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        int[] stats = read(progress.system);
        // One point per level stays; each point now gives something you can feel.
        modifier(player, SharedMonsterAttributes.ATTACK_DAMAGE, IDS[0], stats[STRENGTH] * .5, 0);
        modifier(player, SharedMonsterAttributes.MOVEMENT_SPEED, IDS[1], stats[AGILITY] * .007, 2);
        modifier(player, SharedMonsterAttributes.ATTACK_SPEED, IDS[4], stats[AGILITY] * .02, 2);
        modifier(player, SharedMonsterAttributes.MAX_HEALTH, IDS[2], stats[VITALITY], 0);
        modifier(player, SharedMonsterAttributes.ARMOR, IDS[5], stats[VITALITY] * .1, 0);
        modifier(player, SharedMonsterAttributes.LUCK, IDS[3], stats[LUCK] * .3, 0);
    }

    private static void modifier(EntityPlayerMP player, IAttribute attribute, UUID id, double amount, int operation) {
        IAttributeInstance instance = player.getEntityAttribute(attribute);
        if (instance == null) return;
        if (instance.getModifier(id) != null) instance.removeModifier(id);
        if (amount != 0) instance.applyModifier(new AttributeModifier(id, "necrocraft.stat", amount, operation));
    }
}
