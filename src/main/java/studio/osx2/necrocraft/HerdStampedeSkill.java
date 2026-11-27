package studio.osx2.necrocraft;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

final class HerdStampedeSkill implements CowSkill {
    @Override
    public int slot() { return 4; }

    @Override
    public int cooldownSeconds() { return CowSkills.CONFIG.herdCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCow cow, int rank) {
        NecroCraftConfig.CowSkills config = CowSkills.CONFIG;
        Vec3d forward = CowSkills.facing(owner);
        Vec3d side = new Vec3d(forward.z, 0, -forward.x);
        double distance = atRank(config.herdRankOneRange, config.herdRankSixRange, rank);
        Set<UUID> hit = new HashSet<>();
        boolean spawned = false;
        for (int lane = -1; lane <= 1; lane++) {
            Vec3d start = cow.getPositionVector().add(side.scale(lane * 1.05));
            EntityCowPhantom phantom = new EntityCowPhantom(cow.world);
            phantom.prepare(owner, cow, start, forward, distance, hit);
            if (phantom.canOccupy(start) && cow.world.spawnEntity(phantom)) spawned = true;
        }
        if (spawned) {
            cow.playSound(SoundEvents.ENTITY_COW_AMBIENT, 1, .55F);
        } else {
            CowSkills.status(owner, "herd_space");
        }
        return spawned;
    }
}
