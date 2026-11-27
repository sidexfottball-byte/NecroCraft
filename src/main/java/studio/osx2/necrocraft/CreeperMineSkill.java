package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.WeakHashMap;

final class CreeperMineSkill implements CreeperSkill {
    private static final String INVISIBLE_BEFORE_MINE = "necrocraft.creeper_mine_invisible";
    private static final Map<EntityCreature, Mine> ARMED = new WeakHashMap<>();

    @Override
    public int slot() { return 3; }

    @Override
    public int cooldownSeconds() { return CreeperSkills.CONFIG.mineCooldown; }

    void arm(EntityPlayerMP owner, EntityCreeper creeper) {
        if (!creeper.onGround || creeper.isInWater() || creeper.isInLava() || creeper.isRiding()
                || creeper.isBeingRidden() || creeper.getLeashed()) {
            CreeperSkills.status(owner, "mine_ground");
            return;
        }
        EntityCreeperMineVisual bush = new EntityCreeperMineVisual(creeper.world);
        bush.prepare(creeper, owner);
        if (!creeper.world.spawnEntity(bush)) return;
        creeper.getNavigator().clearPath();
        creeper.setAttackTarget(null);
        creeper.getEntityData().setBoolean(INVISIBLE_BEFORE_MINE, creeper.isInvisible());
        creeper.setInvisible(true);
        ARMED.put(creeper, new Mine(creeper.getPositionVector(), bush));
        creeper.playSound(SoundEvents.BLOCK_GRASS_PLACE, .8F, .9F);
        CreeperSkills.status(owner, "mine_armed");
    }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCreeper creeper, int rank, boolean alternate) {
        if (!armed(creeper)) return false;
        restore(creeper);
        NecroCraftConfig.CreeperSkills config = CreeperSkills.CONFIG;
        double radius = atRank(config.mineFirstRadius, config.mineLastRadius, rank);
        CreeperSkills.blast(creeper, CreeperSkills.middle(creeper), radius, (float) config.mineDamage);
        ParrotSkills.recordMine(owner, parrot -> {
            CreeperSkills.blast(parrot, CreeperSkills.middle(parrot), ParrotSkills.scale(radius),
                    ParrotSkills.scale((float) config.mineDamage));
            return true;
        });
        creeper.attackEntityFrom(DamageSource.OUT_OF_WORLD, Float.MAX_VALUE);
        return true;
    }

    boolean tick(EntityCreeper creeper, EntityPlayerMP owner) {
        Mine mine = ARMED.get(creeper);
        if (mine == null) return false;
        if (owner == null || !CreeperSkills.active(owner, creeper) || mine.bush.isDead
                || mine.position.squareDistanceTo(creeper.getPositionVector()) > .49
                || creeper.isRiding() || creeper.isBeingRidden() || creeper.getLeashed()) {
            restore(creeper);
            return false;
        }
        creeper.getNavigator().clearPath();
        creeper.motionX = creeper.motionZ = 0;
        if (!creeper.isInvisible()) creeper.setInvisible(true);
        return true;
    }

    static boolean armed(EntityCreature servant) { return ARMED.containsKey(servant); }

    static void restore(EntityCreeper creeper) {
        Mine mine = ARMED.remove(creeper);
        if (mine != null) mine.bush.setDead();
        NBTTagCompound data = creeper.getEntityData();
        if (data.hasKey(INVISIBLE_BEFORE_MINE)) {
            creeper.setInvisible(data.getBoolean(INVISIBLE_BEFORE_MINE));
            data.removeTag(INVISIBLE_BEFORE_MINE);
        }
    }

    static void clearSession() { ARMED.clear(); }

    private static final class Mine {
        final Vec3d position;
        final EntityCreeperMineVisual bush;

        Mine(Vec3d position, EntityCreeperMineVisual bush) {
            this.position = position;
            this.bush = bush;
        }
    }
}
