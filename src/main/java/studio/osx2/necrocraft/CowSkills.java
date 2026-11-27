package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;

final class CowSkills {
    static final NecroCraftConfig.CowSkills CONFIG = NecroCraftConfig.COW_SKILLS;
    private static final CowSkill[] SKILLS = {new CowGrazingSkill(), new CowBellSkill(),
            new MilkFountainSkill(), new LivingWallSkill(), new HerdStampedeSkill()};

    private CowSkills() {}

    static void command(EntityPlayerMP owner, int slot) {
        if (slot < 0 || slot >= SKILLS.length || !owner.isEntityAlive() || owner.isSpectator()) return;
        BestiaryProgress progress = BestiaryProgress.get(owner);
        CowSkill skill = SKILLS[slot];
        int rank = progress == null ? 0 : skill.unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        EntityCow cow = (EntityCow) ServantSkills.nearest(owner, ServantType.COW, CONFIG.commandRange);
        if (cow == null) {
            status(owner, "no_cow");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(ServantType.COW, slot) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
        } else if (skill.activate(owner, cow, rank)) {
            ParrotSkills.record(owner, cow, () -> skill.activate(owner, cow, rank));
            progress.setSkillReadyAt(ServantType.COW, slot, now + 20L * skill.cooldownSeconds());
        }
    }

    static boolean ally(EntityPlayerMP owner, Entity entity) {
        return entity == owner || owner.getUniqueID().equals(Servants.ownerOf(entity));
    }

    static boolean stationary(EntityCreature cow) {
        return CowGrazingSkill.isGrazing(cow) || LivingWallSkill.isGuarding(cow);
    }

    static boolean available(EntityCow cow, EntityPlayerMP owner) {
        return cow.isEntityAlive() && owner.isEntityAlive() && !owner.isSpectator() && cow.world == owner.world
                && cow.world.getEntityByID(cow.getEntityId()) == cow
                && owner.getServer().getPlayerList().getPlayerByUUID(owner.getUniqueID()) == owner;
    }

    static Vec3d facing(EntityPlayerMP owner) {
        float yaw = owner.rotationYaw * ((float) Math.PI / 180.0F);
        return new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
    }

    static void status(EntityPlayerMP owner, String key, Object... args) {
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.cow_skill." + key, args), true);
    }
}
