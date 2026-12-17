package studio.osx2.necrocraft;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** All three upper-room attacks. Tell, hit and pose times are deliberately explicit. */
final class NecromancerCrownCombat {
    private static final int TELL = 8, RIFT_HIT = 23, DASH_FIRST = 22, DASH_HIT = 27,
            SEAL_FIRST = 22, SEAL_MIDDLE = 27, SEAL_LAST = 32;
    static final double RIFT_LENGTH = 8, RIFT_OFFSET = 1.20, RIFT_HALF_WIDTH = .56;
    static final double DASH_LENGTH = 4.65, DASH_HALF_WIDTH = .77;
    static final double SEAL_RADIUS = 6.25, SEAL_INNER = 1.28, SEAL_HALF_ANGLE = 37;
    private static final float MELEE_DAMAGE = 11.5F, SEAL_DAMAGE = 14F;

    private Vec3d origin, forward;
    private float yaw;
    private double dashLength;
    private final Set<UUID> hit = new HashSet<>();
    private int cycle;

    static boolean isCrown(int pose) {
        return pose == EntityNecromancer.CROWN_RIFT || pose == EntityNecromancer.CROWN_SHADOW || pose == EntityNecromancer.CROWN_SEAL;
    }

    int choose() {
        int n = cycle;
        cycle = (cycle+1) % 3;
        return EntityNecromancer.CROWN_RIFT + n;
    }

    void reset() {
        origin = null;
        forward = null;
        dashLength = 0;
        hit.clear();
    }

    void charge(WorldServer world, EntityNecromancer boss, int move) {
        reset();
        cue(world,boss.getPositionVector().addVector(0,2.24,0),boss.rotationYaw,
            move == EntityNecromancer.CROWN_SEAL ? NecromancerFx.CROWN_ORBS : NecromancerFx.CAST_CHARGE, .82F, 16);
        sound(world,boss.getPositionVector(),move == EntityNecromancer.CROWN_SHADOW ? "blink_out" : "cast_charge",.86F,.94F);
    }

    void tick(WorldServer world, EntityNecromancer boss, @Nullable NecromancerTower.Tower tower,
              List<EntityLivingBase> players, int pose, long age) {
        if (!boss.isPreview() && (tower == null || !tower.sky() || tower.crownStage != NecromancerCrown.DUEL)) return;
        if (age == TELL) {
            Vec3d p = boss.getPositionVector();
            origin = p;
            yaw = boss.rotationYaw;
            double radians = Math.toRadians(yaw);
            forward = new Vec3d(-Math.sin(radians),0,Math.cos(radians));
            if (pose == EntityNecromancer.CROWN_RIFT) {
                cue(world,origin,yaw,NecromancerFx.CROWN_RIFT_TELL,(float)RIFT_LENGTH,RIFT_HIT-TELL+1);
            } else if (pose == EntityNecromancer.CROWN_SHADOW) {
                dashLength = dashReach(world,boss,tower);
                cue(world,origin,yaw,NecromancerFx.CROWN_DASH_TELL,(float)dashLength,DASH_HIT-TELL+1);
            } else {
                for (int i = 0; i < 3; i++)
                    cue(world,origin,yaw+i*90,NecromancerFx.CROWN_SEAL_TELL,(float)SEAL_RADIUS,SEAL_FIRST+i*5-TELL+1);
                cue(world,origin,yaw-90,NecromancerFx.CROWN_SAFE,(float)SEAL_RADIUS,SEAL_LAST-TELL+5);
            }
        }
        if (origin == null || forward == null) return;
        if (pose == EntityNecromancer.CROWN_RIFT && age == RIFT_HIT) {
            cue(world,origin,yaw,NecromancerFx.CROWN_RIFT_HIT,(float)RIFT_LENGTH,11);
            sound(world,origin,"cleave_finish",1F,.89F);
            for (EntityLivingBase player : players) {
                Vec3d delta = player.getPositionVector().subtract(origin);
                double l = delta.dotProduct(forward), side = Math.abs(delta.x*forward.z - delta.z*forward.x);
                if (l >= .52 && l <= RIFT_LENGTH && Math.abs(side-RIFT_OFFSET) <= RIFT_HALF_WIDTH && Math.abs(delta.y) <= 1.4)
                    damage(boss,player,MELEE_DAMAGE,false);
            }
        } else if (pose == EntityNecromancer.CROWN_SHADOW) {
            if (age >= DASH_FIRST && age <= DASH_HIT) {
                double d = Math.max(0,dashLength-.72)*(age-DASH_FIRST+1)/(DASH_HIT-DASH_FIRST+1);
                Vec3d next = origin.add(forward.scale(d));
                if (safeMove(world,boss,tower,next)) boss.setPosition(next.x,next.y,next.z);
            }
            if (age == DASH_HIT) {
                double reached = Math.hypot(boss.posX-origin.x,boss.posZ-origin.z)+.79;
                float liveLength = (float)Math.min(dashLength,reached);
                cue(world,origin,yaw,NecromancerFx.CROWN_DASH_HIT,liveLength,9);
                sound(world,boss.getPositionVector(),"cleave",1F,1.10F);
                for (EntityLivingBase player : players) {
                    Vec3d delta = player.getPositionVector().subtract(origin);
                    double l = delta.dotProduct(forward), side = Math.abs(delta.x*forward.z - delta.z*forward.x);
                    if (l >= .18 && l <= liveLength && side <= DASH_HALF_WIDTH && Math.abs(delta.y) <= 1.4)
                        damage(boss,player,MELEE_DAMAGE,false);
                }
            }
        } else if (pose == EntityNecromancer.CROWN_SEAL && (age == SEAL_FIRST || age == SEAL_MIDDLE || age == SEAL_LAST)) {
            int id = (int)(age-SEAL_FIRST)/5;
            float ray = yaw + id*90;
            cue(world,origin,ray,NecromancerFx.CROWN_SEAL_HIT,(float)SEAL_RADIUS,11);
            sound(world,origin,"slam",.95F,.89F+.075F*id);
            double a = Math.toRadians(ray), dx = -Math.sin(a), dz = Math.cos(a);
            double cos = Math.cos(Math.toRadians(SEAL_HALF_ANGLE));
            for (EntityLivingBase player : players) {
                Vec3d d = player.getPositionVector().subtract(origin);
                double r = Math.hypot(d.x,d.z);
                if (r >= SEAL_INNER && r <= SEAL_RADIUS && Math.abs(d.y) <= 1.4 && (d.x*dx+d.z*dz)/r >= cos)
                    damage(boss,player,SEAL_DAMAGE,true);
            }
        }
    }

    private double dashReach(WorldServer world, EntityNecromancer boss, @Nullable NecromancerTower.Tower tower) {
        double len = 0;
        for (double d = .19; d <= DASH_LENGTH-.72; d += .19) {
            Vec3d p = origin.add(forward.scale(d));
            if (!safeMove(world,boss,tower,p)) break;
            len = d;
        }
        return len+.72;
    }

    private static boolean safeMove(WorldServer world, EntityNecromancer boss, @Nullable NecromancerTower.Tower tower, Vec3d p) {
        return (tower == null || NecromancerCrown.upstairs(tower,p,.96))
                && world.getCollisionBoxes(boss,boss.getEntityBoundingBox().offset(p.x-boss.posX,p.y-boss.posY,p.z-boss.posZ)).isEmpty();
    }

    private void damage(EntityNecromancer boss, EntityLivingBase player, float amount, boolean magic) {
        if (!hit.add(player.getUniqueID())) return;
        double x = player.motionX, z = player.motionZ, y = player.motionY;
        DamageSource source = DamageSource.causeMobDamage(boss);
        if (magic) source.setMagicDamage();
        if (player.attackEntityFrom(source,amount)) {
            // A well-timed dodge matters here: don't launch someone off the roof for getting clipped once.
            player.motionX = x + Math.max(-.19,Math.min(.19,player.motionX-x));
            player.motionZ = z + Math.max(-.19,Math.min(.19,player.motionZ-z));
            player.motionY = Math.min(Math.max(.12,y),player.motionY);
            player.velocityChanged = true;
        }
    }

    private static void cue(WorldServer world, Vec3d p, float yaw, int kind, float size, int life) {
        NecromancerFx.emit(world,kind,p.x,p.y,p.z,yaw,size,life);
    }

    private static void sound(WorldServer world, Vec3d p, String id, float vol, float pitch) {
        NecromancerSounds.play(world,new net.minecraft.util.math.BlockPos(p),id,vol,pitch);
    }
}
