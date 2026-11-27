package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.Map;
import java.util.WeakHashMap;

final class CowGrazingSkill implements CowSkill {
    private static final Map<EntityCreature, Grazing> GRAZING = new WeakHashMap<>();

    @Override
    public int slot() { return 0; }

    @Override
    public int cooldownSeconds() { return CowSkills.CONFIG.grazeCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCow cow, int rank) {
        NecroCraftConfig.CowSkills config = CowSkills.CONFIG;
        if (CowSkills.stationary(cow)) {
            CowSkills.status(owner, "busy");
            return false;
        }
        if (cow.getDistanceSq(owner) > config.grazeHealRange * config.grazeHealRange
                || owner.getHealth() >= owner.getMaxHealth() || !cow.onGround) {
            CowSkills.status(owner, "graze_target");
            return false;
        }
        BlockPos grass = new BlockPos(cow.posX, cow.posY - .1, cow.posZ);
        if (cow.world.getBlockState(grass).getBlock() != Blocks.GRASS) {
            CowSkills.status(owner, "graze_target");
            return false;
        }
        float healing = (float) atRank(config.grazeRankOneHealing, config.grazeRankSixHealing, rank);
        owner.heal(healing);
        cow.getNavigator().clearPath();
        GRAZING.put(cow, new Grazing(grass, cow.world.getTotalWorldTime() + config.grazeAnimationTicks));
        cow.playSound(SoundEvents.ENTITY_GENERIC_EAT, .9F, 1);
        chew(cow);
        return true;
    }

    private static void chew(EntityCow cow) {
        WorldServer world = (WorldServer) cow.world;
        Vec3d forward = Vec3d.fromPitchYaw(0, cow.renderYawOffset);
        world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, cow.posX + forward.x * .65,
                cow.posY + .45, cow.posZ + forward.z * .65,
                12, .22, .12, .22, .08, Block.getStateId(Blocks.GRASS.getDefaultState()));
    }

    static boolean isGrazing(EntityCreature cow) { return GRAZING.containsKey(cow); }

    static boolean tick(EntityCow cow) {
        Grazing grazing = GRAZING.get(cow);
        if (grazing == null) return false;
        if (cow.world.getTotalWorldTime() >= grazing.end || !cow.onGround
                || cow.world.getBlockState(grazing.grass).getBlock() != Blocks.GRASS) {
            GRAZING.remove(cow);
            return false;
        }
        Vec3d forward = Vec3d.fromPitchYaw(0, cow.renderYawOffset);
        cow.getNavigator().clearPath();
        cow.getLookHelper().setLookPosition(cow.posX + forward.x * .65, cow.posY + .12,
                cow.posZ + forward.z * .65, 20, 55);
        if (cow.ticksExisted % 8 == 0) chew(cow);
        return true;
    }

    static void clearSession() { GRAZING.clear(); }

    private static final class Grazing {
        final BlockPos grass;
        final long end;

        Grazing(BlockPos grass, long end) {
            this.grass = grass;
            this.end = end;
        }
    }
}
