package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;

import javax.annotation.Nullable;

final class PigSkills {
    static final NecroCraftConfig.PigSkills CONFIG = NecroCraftConfig.PIG_SKILLS;
    private static final PigTreasureSkill TREASURE = new PigTreasureSkill();
    private static final MudBathSkill MUD = new MudBathSkill();
    private static final PigRollSkill ROLL = new PigRollSkill();
    private static final PigPotionSkill POTION = new PigPotionSkill();
    private static final PiggyBankSkill BANK = new PiggyBankSkill();

    private PigSkills() {}

    static void command(EntityPlayerMP owner, int slot) {
        if (!owner.isEntityAlive() || owner.isSpectator()) return;
        if (slot == 2) {
            EntityPig aimed = (EntityPig) ServantSkills.aimedServant(owner, ServantType.PIG);
            if (aimed != null) push(owner, aimed);
            else status(owner, "aim_pig");
            return;
        }
        PigSkill.Command skill;
        switch (slot) {
            case 0: skill = TREASURE; break;
            case 1: skill = MUD; break;
            case 4: skill = BANK; break;
            default: return;
        }
        EntityPig pig = (EntityPig) ServantSkills.nearest(owner, ServantType.PIG, CONFIG.commandRange);
        if (pig == null) {
            status(owner, "no_pig");
            return;
        }
        use(owner, pig, skill);
    }

    static void push(EntityPlayerMP owner, EntityPig pig) {
        if (available(owner, pig) && Servants.servantsOf(owner).contains(pig)) use(owner, pig, ROLL);
    }

    private static void use(EntityPlayerMP owner, EntityPig pig, PigSkill.Command skill) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = progress == null ? 0 : skill.unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(ServantType.PIG, skill.slot()) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
        } else if (skill.activate(owner, pig, rank)) {
            ParrotSkills.record(owner, pig, () -> skill.activate(owner, pig, rank));
            cooldown(progress, skill, now);
        }
    }

    static boolean tick(EntityPig pig, @Nullable EntityPlayerMP owner) {
        if (owner != null && available(owner, pig) && pig.getDistanceSq(owner) <= CONFIG.commandRange * CONFIG.commandRange
                && pig.ticksExisted % 3 == 0) {
            POTION.findNearbyPots(pig, owner);
        }
        return ROLL.tick(pig, owner) || TREASURE.tick(pig, owner);
    }

    static boolean busy(EntityCreature pig) { return PigRollSkill.rolling(pig) || PigTreasureSkill.guiding(pig); }

    static boolean catchImpact(EntityPig pig, EntityPlayerMP owner, EntityPotion potion, Vec3d point) {
        return POTION.catchImpact(pig, owner, potion, point);
    }

    static boolean available(EntityPlayerMP owner, EntityPig pig) {
        return owner.isEntityAlive() && !owner.isSpectator() && pig.isEntityAlive() && owner.world == pig.world
                && owner.world.getEntityByID(pig.getEntityId()) == pig
                && owner.getUniqueID().equals(Servants.ownerOf(pig))
                && owner.getServer().getPlayerList().getPlayerByUUID(owner.getUniqueID()) == owner;
    }

    static Vec3d facing(EntityPlayerMP owner) {
        float yaw = owner.rotationYaw * ((float) Math.PI / 180.0F);
        return new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
    }

    static void cooldown(BestiaryProgress progress, PigSkill skill, long now) {
        progress.setSkillReadyAt(ServantType.PIG, skill.slot(), now + 20L * skill.cooldownSeconds());
    }

    static void status(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.pig_skill." + key, args), true);
    }

    static void clearSession() {
        PigTreasureSkill.clearSession();
        PigRollSkill.clearSession();
        MudBathSkill.clearSession();
        PiggyBankSkill.clearSession();
    }
}
