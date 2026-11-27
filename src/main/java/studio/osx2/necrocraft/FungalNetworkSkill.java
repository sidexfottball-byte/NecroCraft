package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;

import java.util.Comparator;

final class FungalNetworkSkill implements MooshroomSkill {
    static final int MAX_MARKS = 2048;

    @Override
    public int slot() { return 3; }

    @Override
    public int cooldownSeconds() { return MooshroomSkills.CONFIG.networkCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityMooshroom cow, int rank) {
        NecroCraftConfig.MooshroomSkills config = MooshroomSkills.CONFIG;
        double radius = atRank(config.networkFirstRadius, config.networkLastRadius, rank);
        int[] ids = cow.world.getEntitiesWithinAABB(EntityLivingBase.class, cow.getEntityBoundingBox().grow(radius),
                target -> target.onGround && MooshroomSkills.hostile(target) && target.getDistanceSq(cow) <= radius * radius)
                .stream().sorted(Comparator.comparingDouble(target -> target.getDistanceSq(cow))).limit(MAX_MARKS)
                .mapToInt(Entity::getEntityId).toArray();
        if (ids.length == 0) {
            MooshroomSkills.status(owner, "no_marks");
            return false;
        }
        BestiaryProgressNetwork.sendFungalMarks(owner, ids, (int) Math.min(Integer.MAX_VALUE, ParrotSkills.scale(20L * config.networkDuration)));
        cow.playSound(SoundEvents.BLOCK_NOTE_CHIME, .85F, 1.35F);
        MooshroomSkills.status(owner, "marks", ids.length);
        return true;
    }
}
