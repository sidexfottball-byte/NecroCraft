package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/**
 * The shadow army: every creature the player can summon is a shadow with a rank. The rank follows the level of its soul,
 * so it grows in battle, and makes the shadow tougher and stronger. "Arise" raises the whole squad of the summon wheel.
 */
public final class ShadowArmy {
    public static final int SOLDIER = 0, ELITE = 1, KNIGHT = 2, COMMANDER = 3, MARSHAL = 4;
    /** Soul level at which each rank starts. */
    private static final int[] LEVELS = {1, 5, 10, 18, 25};
    public static final int RAISE = 0, SUMMON = 1, SQUAD = 2, TRIAL = 3;

    private ShadowArmy() {}

    public static int grade(int soulLevel) {
        int grade = SOLDIER;
        while (grade < MARSHAL && soulLevel >= LEVELS[grade + 1]) grade++;
        return grade;
    }

    /** The soul level of the next rank, or 0 for a marshal. */
    public static int nextLevel(int soulLevel) {
        int grade = grade(soulLevel);
        return grade == MARSHAL ? 0 : LEVELS[grade + 1];
    }

    public static int healthPercent(int grade) { return grade * 10; }

    public static int damagePercent(int grade) { return grade * 8; }

    /** Soul experience from battle; a new rank is announced. */
    static boolean gain(EntityPlayerMP player, BestiaryProgress progress, ResourceLocation mob, int amount) {
        int before = grade(progress.soul(mob).level());
        if (!progress.gainSoulExperience(mob, amount)) return false;
        int after = grade(progress.soul(mob).level());
        ServantType type = ServantType.byId(mob);
        if (after > before && type != null) {
            player.sendMessage(new TextComponentTranslation("necrocraft.shadow.rankup", name(type),
                    new TextComponentTranslation("necrocraft.shadow.grade." + after)));
            WorldServer world = player.getServerWorld();
            world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, .8F, .6F);
            for (EntityLiving servant : Servants.servantsOf(player))
                if (servant.world == world && ServantType.of(servant) == type) rise(world, servant);
        }
        return true;
    }

    private static TextComponentTranslation name(ServantType type) {
        return new TextComponentTranslation(type.isQueen() ? type.queenVariant.nameKey() : "necrocraft.bestiary.mob." + type.id.getResourcePath());
    }

    static void rise(WorldServer world, EntityLiving servant) {
        world.spawnParticle(EnumParticleTypes.SPELL_WITCH, servant.posX, servant.posY + servant.height * .5, servant.posZ,
                40, servant.width * .4, servant.height * .4, servant.width * .4, 0D);
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, servant.posX, servant.posY + .2, servant.posZ,
                18, servant.width * .4, .1, servant.width * .4, .01D);
    }

    /** The higher ranks trail a little darkness. */
    static void aura(EntityLiving pet, int grade) {
        if (grade < KNIGHT || pet.ticksExisted % (14 - grade * 2) != 0) return;
        ((WorldServer) pet.world).spawnParticle(grade == MARSHAL ? EnumParticleTypes.DRAGON_BREATH : EnumParticleTypes.SPELL_WITCH,
                pet.posX, pet.posY + .1, pet.posZ, grade == MARSHAL ? 3 : 1, pet.width * .4, .05, pet.width * .4, 0D);
    }

    static void act(EntityPlayerMP player, int action, int code) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()) return;
        if (action == TRIAL) {
            // A crowned Monarch has one trial left: the Grand Marshal.
            if (ShadowMonarch.is(progress.system)) ShadowMonarch.challenge(player, false);
            else ShadowMonarch.begin(player);
            return;
        }
        if (action == RAISE) {
            arise(player, progress);
            return;
        }
        ServantType type = ServantType.forShortcut(code);
        if (type == null || !progress.hasUnlocked(type.id)) return;
        if (action == SUMMON) {
            String problem = Servants.raiseAround(player, type);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.summoning." + (problem == null ? "summoned" : problem),
                    type.requiredPlayerLevel), true);
        } else if (action == SQUAD) {
            int there = -1, free = -1;
            for (int slot = 0; slot < progress.summonSlots.length; slot++) {
                if (progress.summonSlots[slot] == code) there = slot;
                else if (progress.summonSlots[slot] == 0 && free < 0) free = slot;
            }
            if (there >= 0) SummonLayout.assign(progress.summonSlots, there, 0);
            else if (free >= 0) SummonLayout.assign(progress.summonSlots, free, code);
            else player.sendStatusMessage(new TextComponentTranslation("necrocraft.shadow.squad_full"), true);
            BestiaryProgressNetwork.sendProgress(player);
        }
    }

    /** Everyone already out comes to the player; the rest of the squad rises while mana and places last. */
    private static void arise(EntityPlayerMP player, BestiaryProgress progress) {
        if (Servants.activeCount(player) > 0) Servants.callArmy(player);
        int raised = 0, chosen = 0;
        String problem = null;
        for (int code : progress.summonSlots) {
            ServantType type = ServantType.forShortcut(code);
            if (type == null) continue;
            chosen++;
            boolean out = false;
            for (EntityLiving servant : Servants.servantsOf(player)) out |= servant.isEntityAlive() && ServantType.of(servant) == type;
            if (out) continue;
            String failed = Servants.raiseAround(player, type);
            if (failed == null) raised++;
            else if (problem == null) problem = failed;
        }
        if (raised > 0) {
            player.getServerWorld().playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_WITHER_AMBIENT,
                    SoundCategory.PLAYERS, .6F, .55F);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.shadow.arise", raised), true);
        } else if (chosen == 0) player.sendStatusMessage(new TextComponentTranslation("necrocraft.shadow.squad_empty"), true);
        else if (problem != null) player.sendStatusMessage(new TextComponentTranslation("necrocraft.summoning." + problem, 0), true);
    }
}
