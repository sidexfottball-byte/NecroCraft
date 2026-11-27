package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class StaticWoolSkill implements SheepSkill {
    private static final String DAMAGE = "necrocraft.static_wool";
    private final Map<EntitySheep, Charge> charges = new WeakHashMap<>();

    @Override
    public int slot() { return 2; }

    @Override
    public int cooldownSeconds() { return SheepSkills.CONFIG.staticCooldown; }

    boolean tick(EntitySheep sheep, int rank, boolean ready) {
        NecroCraftConfig.SheepSkills config = SheepSkills.CONFIG;
        Charge charge = charges.computeIfAbsent(sheep, Charge::new);
        double dx = sheep.posX - charge.x;
        double dz = sheep.posZ - charge.z;
        double moved = Math.sqrt(dx * dx + dz * dz);
        charge.x = sheep.posX;
        charge.z = sheep.posZ;
        if (sheep.onGround && moved >= config.staticMinRunSpeed && moved <= 1.5) {
            charge.distance = Math.min(config.staticRunDistance, charge.distance + moved);
        }
        if (!ready || charge.distance < config.staticRunDistance || sheep.ticksExisted % 5 != 0) return false;
        List<EntityLiving> enemies = sheep.world.getEntitiesWithinAABB(EntityLiving.class,
                sheep.getEntityBoundingBox().grow(config.staticRadius), mob -> ServantSkills.canControl(mob)
                        && mob.getDistanceSq(sheep) <= config.staticRadius * config.staticRadius
                        && sheep.getEntitySenses().canSee(mob));
        enemies.sort(Comparator.comparingDouble(enemy -> enemy.getDistanceSq(sheep)));
        int limit = (int) Math.round(atRank(config.staticFirstTargets, config.staticLastTargets, rank));
        int sparks = 0;
        for (EntityLiving enemy : enemies) {
            if (enemy.attackEntityFrom(new EntityDamageSource(DAMAGE, sheep).setMagicDamage(), (float) config.staticDamage)) {
                draw(sheep, enemy);
                if (++sparks >= limit) break;
            }
        }
        if (sparks == 0) return false;
        charge.distance = 0;
        sheep.playSound(SoundEvents.BLOCK_NOTE_HAT, .9F, 1.5F);
        return true;
    }

    static boolean isSpark(DamageSource source) { return DAMAGE.equals(source.getDamageType()); }

    private void draw(EntitySheep sheep, EntityLiving enemy) {
        WorldServer world = (WorldServer) sheep.world;
        Vec3d start = sheep.getPositionVector().addVector(0, sheep.height * .6, 0);
        Vec3d span = enemy.getPositionVector().addVector(0, enemy.height * .55, 0).subtract(start);
        int points = Math.max(2, (int) Math.ceil(span.lengthVector() * 5));
        for (int i = 0; i <= points; i++) {
            Vec3d point = start.add(span.scale((double) i / points));
            world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0);
        }
    }

    void reset(EntitySheep sheep) { charges.remove(sheep); }

    void clear() { charges.clear(); }

    private static final class Charge {
        double x;
        double z;
        double distance;

        Charge(EntitySheep sheep) {
            x = sheep.posX;
            z = sheep.posZ;
        }
    }
}
