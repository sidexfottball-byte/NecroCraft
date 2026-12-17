package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class StoneQueenCombat {
    private static final double STEP_HEIGHT = 1.0;
    static final double DORMANT_TOP = 0;
    static final double DORMANT_RADIUS = 2.45;
    static final int WAKE_HOLD_TICKS = 50;
    private static final double EMERGE_RADIUS = 3.8;
    private static final double SLING_START_RADIUS = 4.65;
    private static final double SLING_RADIUS = 7.1;
    private static final double SLING_START_SPEED = .10;
    private static final double SLING_ACCELERATION = .0038;
    private static final double DARKNESS_RADIUS = 12;
    private static final QueenPose[][] MOVES = {
            {QueenPose.STONE_CURL, QueenPose.STONE_SWEEP_PREP, QueenPose.BITE},
            {QueenPose.STONE_CAGE_PREP, QueenPose.STONE_SLING, QueenPose.STONE_GLOOM, QueenPose.WEB_SHOT, QueenPose.BITE},
            {QueenPose.STONE_DIG, QueenPose.STONE_VEIL, QueenPose.STONE_GLOOM, QueenPose.STONE_CURL,
                    QueenPose.STONE_SLING, QueenPose.WEB_SHOT, QueenPose.STONE_SWEEP_PREP, QueenPose.STONE_CAGE_PREP, QueenPose.BITE}
    };

    private final EntitySpiderQueen queen;
    private final Set<Integer> struck = new HashSet<>();
    private final List<StoneQueenObject> thread = new ArrayList<>();
    private final WakeHold wakeHold = new WakeHold();
    private final Set<UUID> standingOnBack = new HashSet<>();
    private EntityPlayerMP target;
    private EntityLivingBase biteRetaliator;
    private EntityPlayerMP wakeRider;
    private Vec3d wakeOffset;
    private EntityPlayerMP captive;
    private StoneQueenObject joint;
    private StoneQueenObject rock;
    private Vec3d rockVelocity = Vec3d.ZERO;
    private Vec3d origin, mark, heading;
    private double slingReach;
    private long started, ready, rockExpires;
    private int turn, rotationPhase;
    private boolean quakePending;

    StoneQueenCombat(EntitySpiderQueen queen) { this.queen = queen; }

    void requestQuake() { quakePending = true; }
    boolean quakePending() { return quakePending; }

    boolean awaken(List<EntityPlayerMP> players) {
        if (queen.pose() != QueenPose.STONE_DORMANT) start(QueenPose.STONE_DORMANT);
        queen.settleDormant();
        standingOnBack.clear();
        for (EntityPlayerMP player : players) {
            double x = player.posX - queen.posX, z = player.posZ - queen.posZ;
            double feet = player.posY - queen.posY;
            boolean supported = player.onGround || Math.abs(player.posY - player.prevPosY) < .025;
            if (onDormantBack(x, feet, z, supported) && QueenGrapple.available(player))
                standingOnBack.add(player.getUniqueID());
        }
        UUID readyRider = wakeHold.update(standingOnBack, world().getTotalWorldTime());
        for (EntityPlayerMP player : players) {
            if (player.getUniqueID().equals(readyRider)) {
                target = player;
                wakeRider = player;
                double x = player.posX - queen.posX, z = player.posZ - queen.posZ;
                wakeOffset = new Vec3d(MathHelper.clamp(x, -2.05, 2.05), DORMANT_TOP,
                        MathHelper.clamp(z, -2.05, 2.05));
                return true;
            }
        }
        return false;
    }

    static boolean onDormantBack(double x, double feet, double z, boolean supported) {
        double ax=Math.abs(x), az=Math.abs(z);
        return supported && feet >= DORMANT_TOP - 1.6 && feet <= DORMANT_TOP + 1.3
                && ax <= DORMANT_RADIUS && az <= DORMANT_RADIUS && (ax <= 1.5 || az <= 1.5);
    }

    static final class WakeHold {
        private final Map<UUID, Long> since = new HashMap<>();
        private long lastCheck = Long.MIN_VALUE;

        UUID update(Set<UUID> standing, long now) {
            if (now != lastCheck + 1) since.clear();
            lastCheck = now;
            since.keySet().retainAll(standing);
            for (UUID player : standing) {
                if (now - since.computeIfAbsent(player, id -> now) >= WAKE_HOLD_TICKS) return player;
            }
            return null;
        }

        void clear() { since.clear(); }
    }

    void begin() {
        turn = 0;
        wakeHold.clear();
        start(QueenPose.STONE_WAKE);
        carryRider(0);
        sound(queen.getPositionVector(), SoundEvents.BLOCK_STONE_BREAK, 1.5F, .52F);
    }

    boolean shielded() {
        switch (queen.pose()) {
            case STONE_DORMANT:
            case STONE_WAKE:
            case STONE_HIDDEN:
            case STONE_VEIL:
            case STONE_ROLL: return true;
            default: return false;
        }
    }

    boolean tick(EntityPlayerMP selected, long now, boolean readyToAttack, int phase) {
        tickRock(now);
        QueenPose pose = queen.pose();
        int age = (int) (now - started);
        if (pose == QueenPose.IDLE) {
            if (quakePending && queen.onGround) {
                quakePending = false;
                start(QueenPose.STONE_QUAKE);
                sound(queen.getPositionVector(),SoundEvents.BLOCK_STONE_HIT,1.3F,.52F);
                return true;
            }
            if (selected == null || !readyToAttack || now < ready) return false;
            if (!queen.onGround || queen.squeezed()) return false;
            biteRetaliator = queen.meleeRetaliator();
            if (biteRetaliator != null) {
                mark=biteRetaliator.getPositionVector();
                face(mark);
                start(QueenPose.BITE,9);
                return true;
            }
            target = selected;
            if (rotationPhase!=phase) {
                rotationPhase=phase;
                turn=0;
            }
            double distance=queen.getDistanceSq(target);
            if (phase==3 && distance>26*26 && startHunt()) {
                turn=1;
                return true;
            }
            QueenPose[] moves=MOVES[phase-1];
            for (int i=0;i<moves.length;i++) {
                int slot=(turn+i)%moves.length;
                if (!prepare(moves[slot],distance)) continue;
                turn=(slot+1)%moves.length;
                return true;
            }
            return false;
        }

        switch (pose) {
            case BITE:
                hold();
                if (expired(age)) {
                    EntityLivingBase victim = biteRetaliator == null ? target : biteRetaliator;
                    if (victim != null && (biteRetaliator == null ? queen.combatant(victim) : queen.canLandRetaliation(victim))
                            && queen.canEntityBeSeen(victim) && victim.getDistanceSq(queen) < 25
                            && hit(victim,6,heading,.32,.1)) QueenVariantCombat.abyssBiteEffect(victim);
                    biteRetaliator=null;
                    start(QueenPose.BITE_STRIKE);
                }
                return true;
            case BITE_STRIKE:
            case SPIT_RECOIL:
                hold();
                if (expired(age)) finish(now);
                return true;
            case STONE_WAKE:
                hold();
                carryRider(age);
                if (age % 6 == 0) dust(queen.getPositionVector(), 25, 2.0);
                if (expired(age)) finish(now);
                return true;
            case STONE_QUAKE:
                hold();
                if (age == QueenPose.STONE_QUAKE_HIT) earthquake();
                if (expired(age)) finish(now);
                return true;
            case WEB_SHOT:
                hold();
                if (expired(age)) {
                    if (target!=null && queen.combatant(target) && queen.canEntityBeSeen(target)
                            && queen.getDistanceSq(target)<=16*16) {
                        queen.spawnAttackEntity(new QueenWebShot(world(),queen,target,QueenVariant.ABYSS));
                        sound(queen.getPositionVector(),SoundEvents.ENTITY_LLAMA_SPIT,1.1F,.82F);
                    }
                    start(QueenPose.SPIT_RECOIL);
                }
                return true;
            case STONE_GLOOM:
                hold();
                if (age%5==0) ring(queen.getPositionVector(),DARKNESS_RADIUS);
                if (expired(age)) darkness(now);
                return true;
            case STONE_VEIL:
                hold();
                veil(age,now);
                return true;
            case STONE_CURL:
                hold();
                if (age % 5 == 0) warnLine();
                if (expired(age)) {
                    struck.clear();
                    start(QueenPose.STONE_ROLL);
                }
                return true;
            case STONE_ROLL:
                roll(age, now, phase);
                return true;
            case STONE_CAGE_PREP:
                hold();
                if (age % 5 == 0) ring(mark, 2.05);
                if (expired(age)) catchTarget(now);
                return true;
            case STONE_CAGE:
                hold();
                if (!QueenGrapple.valid(queen, captive) || !queen.combatant(captive)
                        || !QueenGrapple.pin(queen, captive, 0) || joint == null || joint.isDead) {
                    releaseCage(false);
                    finish(now);
                } else if (expired(age)) {
                    QueenGrapple.hurt(captive, DamageSource.causeMobDamage(queen).setDamageBypassesArmor(),
                            EntitySpiderQueen.CONFIG.grabCrushDamage);
                    captive.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.stone.crush"), true);
                    releaseCage(false);
                    finish(now);
                }
                return true;
            case STONE_SWEEP_PREP:
                hold();
                if (age % 5 == 0) sweepWarning();
                if (expired(age)) start(QueenPose.STONE_SWEEP);
                return true;
            case STONE_SWEEP:
                hold();
                if (age == 3) sweep();
                if (expired(age)) stagger();
                return true;
            case STONE_SLING:
                hold();
                sling(age, now);
                return true;
            case STONE_RELEASE:
                hold();
                if (expired(age)) finish(now);
                return true;
            case STONE_DIG:
                hold();
                if (age % 5 == 0) dust(origin, 18, 1.45);
                if (expired(age)) {
                    queen.hideForAmbush(true);
                    start(QueenPose.STONE_HIDDEN);
                }
                return true;
            case STONE_HIDDEN:
                hold();
                hunt(age, now);
                return true;
            case STONE_EMERGE:
                hold();
                if (age == QueenPose.STONE_EMERGE_HIT) impact(mark, EMERGE_RADIUS, 6, 1.68);
                if (expired(age)) stagger();
                return true;
            case STONE_STAGGER:
                hold();
                if (expired(age)) finish(now);
                return true;
            default: return false;
        }
    }

    private boolean prepare(QueenPose move,double distance) {
        switch (move) {
            case STONE_DIG: return startHunt();
            case STONE_VEIL: return startVeil();
            case STONE_GLOOM: if (distance>DARKNESS_RADIUS*DARKNESS_RADIUS) return false; break;
            case STONE_CAGE_PREP:
                if (distance>25 || !QueenGrapple.grabbable(queen,target) || !queen.canEntityBeSeen(target)) return false;
                break;
            case STONE_SWEEP_PREP: if (distance>64) return false; break;
            case STONE_CURL: if (distance>17*17) return false; break;
            case BITE: if (distance>25 || !queen.canEntityBeSeen(target)) return false; break;
            case WEB_SHOT: if (distance>16*16 || !queen.canEntityBeSeen(target)) return false; break;
            case STONE_SLING:
                if (distance>22*22 || distance<6*6 || rock!=null) return false;
                slingReach=clearSlingReach();
                if (slingReach==0) return false;
                break;
            default: return false;
        }
        mark=target.getPositionVector();
        face(mark);
        start(move, move == QueenPose.WEB_SHOT || move == QueenPose.BITE ? 9 : move.warningTicks);
        return true;
    }

    private boolean startVeil() {
        Vec3d feet=target.getPositionVector();
        Vec3d backward=Vec3d.fromPitchYaw(0,target.rotationYaw+180);
        double yaw=Math.atan2(backward.z,backward.x);
        mark=null;
        for (int i=0;i<8;i++) {
            double angle=yaw+i*Math.PI/4;
            Vec3d candidate=ground(feet.addVector(Math.cos(angle)*5.5,0,Math.sin(angle)*5.5));
            if (candidate==null || !fits(candidate)) continue;
            mark=candidate;
            break;
        }
        if (mark==null) return false;
        dust(queen.getPositionVector(),36,1.6);
        sound(queen.getPositionVector(),SoundEvents.BLOCK_FIRE_EXTINGUISH,1.4F,.55F);
        queen.hideForAmbush(true);
        start(QueenPose.STONE_VEIL);
        return true;
    }

    private void veil(int age,long now) {
        if (age >= 12 && age % 5 == 2) {
            world().spawnParticle(EnumParticleTypes.SMOKE_LARGE,mark.x,mark.y+.75,mark.z,11,1.25,.5,1.25,.03);
            sound(mark,SoundEvents.ENTITY_SPIDER_AMBIENT,1.1F,.56F);
        }
        if (!expired(age)) return;
        queen.hideForAmbush(false);
        if (!fits(mark) || target==null || !queen.combatant(target)) {
            finish(now);
            return;
        }
        queen.setPositionAndUpdate(mark.x,mark.y,mark.z);
        face(target.getPositionVector());
        start(QueenPose.STONE_SWEEP_PREP);
    }

    private void darkness(long now) {
        Vec3d center=queen.getPositionVector();
        sound(center,SoundEvents.BLOCK_FIRE_EXTINGUISH,2.1F,.38F);
        for (EntityPlayerMP player:queen.nearbyPlayers()) {
            if (player.getDistanceSq(queen)>DARKNESS_RADIUS*DARKNESS_RADIUS) continue;
            AbyssDarkness.blind(player);
            world().spawnParticle(EnumParticleTypes.SMOKE_LARGE,player.posX,player.posY+.95,player.posZ,23,1.5,1.3,1.5,.05);
        }
        finish(now);
    }

    private boolean startHunt() {
        origin = queen.getPositionVector();
        Vec3d feet = target.getPositionVector();
        double yaw = Math.atan2(feet.z - origin.z, feet.x - origin.x);
        mark = null;
        for (int i = 0; i < 8; i++) {
            double angle = yaw + i * Math.PI / 4;
            Vec3d probe = feet.addVector(Math.cos(angle) * 1.45, 0, Math.sin(angle) * 1.45);
            Vec3d candidate = ground(probe);
            if (candidate == null || !fits(candidate)) continue;
            mark = candidate;
            break;
        }
        if (mark == null) return false;
        start(QueenPose.STONE_DIG);
        return true;
    }

    private void carryRider(int age) {
        EntityPlayerMP rider = wakeRider;
        if (rider == null) return;
        if (!queen.combatant(rider) || !QueenGrapple.available(rider)) {
            wakeRider = null;
            return;
        }
        Vec3d center = queen.getPositionVector();
        double height = 2.50 * QueenPose.stoneRise(age, QueenPose.STONE_WAKE_THROW - 3);
        Vec3d to = center.add(wakeOffset).addVector(0, height, 0);
        Vec3d delta = to.subtract(rider.getPositionVector());
        if (!world().collidesWithAnyBlock(rider.getEntityBoundingBox().offset(delta.x, delta.y, delta.z))) {
            rider.motionX = rider.motionY = rider.motionZ = 0;
            rider.setPositionAndUpdate(to.x, to.y, to.z);
            rider.fallDistance = 0;
        }
        if (age < QueenPose.STONE_WAKE_THROW) return;
        wakeRider = null;
        Vec3d away = horizontal(rider.getPositionVector().subtract(center));
        if (away.lengthSquared() < .01) away = Vec3d.fromPitchYaw(0, rider.rotationYaw);
        launch(rider, away, .36, 1.26);
        sound(center, SoundEvents.ENTITY_IRONGOLEM_HURT, 1.6F, .53F);
        world().setEntityState(queen, (byte) 63);
    }

    private void hunt(int age, long now) {
        double progress = Math.min(1, age / (double) QueenPose.STONE_HIDDEN.warningTicks);
        if (age % 4 == 0) dust(origin.add(mark.subtract(origin).scale(progress)), 18, .8);
        if (age % 8 == 0) sound(origin.add(mark.subtract(origin).scale(progress)), SoundEvents.BLOCK_GRAVEL_BREAK, 1.4F, .55F);
        if (!expired(age)) return;
        if (target != null && queen.combatant(target)) {
            Vec3d live = ground(target.getPositionVector());
            if (live != null && fits(live)) mark = live;
        }
        queen.hideForAmbush(false);
        if (!fits(mark)) {
            finish(now);
            return;
        }
        queen.setPositionAndUpdate(mark.x, mark.y, mark.z);
        if (target != null && queen.combatant(target)) face(target.getPositionVector());
        start(QueenPose.STONE_EMERGE);
        sound(mark, SoundEvents.ENTITY_GENERIC_EXPLODE, .8F, .66F);
    }

    private void roll(int age, long now, int phase) {
        hold();
        Vec3d position = queen.getPositionVector();
        double speed = .37 + Math.min(age, 9) * .065 + (phase - 1) * .055;
        Vec3d next = ground(position.add(heading.scale(speed)));
        AxisAlignedBB body = queen.getEntityBoundingBox();
        double step = next == null ? 0 : next.y - position.y;
        Vec3d proposed = position.addVector(heading.x * speed, step, heading.z * speed);
        AxisAlignedBB advance = body.offset(heading.x * speed, step, heading.z * speed);
        if (!queen.validAttackBody(advance, proposed)
                || !world().getCollisionBoxes(queen, advance).isEmpty()) {
            dust(position.add(heading.scale(queen.width * .45)), 40, 1.6);
            sound(position, SoundEvents.BLOCK_ANVIL_LAND, 1.5F, .56F);
            world().setEntityState(queen, (byte) 63);
            stagger();
            return;
        }
        if (expired(age) || next == null || Math.abs(next.y - position.y) > STEP_HEIGHT) {
            finish(now);
            return;
        }
        Vec3d to = new Vec3d(position.x + heading.x * speed, next.y, position.z + heading.z * speed);
        if (!fits(to)) {
            stagger();
            return;
        }
        queen.setPosition(to.x, to.y, to.z);
        if (age % 3 == 0) dust(position, 12, 1.2);
        for (EntityLivingBase victim : victims(position, 3.9)) {
            if (victim.getDistanceSq(to.x, to.y, to.z) > 3.35 * 3.35
                    || !queen.canEntityBeSeen(victim) || !struck.add(victim.getEntityId())) continue;
            hit(victim, 10, heading, 1.2, .38);
        }
    }

    private void catchTarget(long now) {
        if (target == null || !queen.combatant(target) || !queen.canEntityBeSeen(target)
                || target.getDistanceSq(mark.x, mark.y, mark.z) > 1.9 * 1.9
                || target.getDistanceSq(queen) > 5.3 * 5.3) {
            finish(now);
            return;
        }
        Vec3d at = target.getPositionVector();
        double direction = Math.atan2(at.z - queen.posZ, at.x - queen.posX);
        for (double offset : new double[]{.24, -.24, .47, -.47, 0}) {
            double x = Math.cos(direction + offset), z = Math.sin(direction + offset);
            double radius = (queen.width / 2 + .46) / Math.max(Math.abs(x), Math.abs(z));
            Vec3d point = new Vec3d(queen.posX + x * radius, at.y + 1.18, queen.posZ + z * radius);
            if (at.squareDistanceTo(point) > 3.4 * 3.4
                    || world().rayTraceBlocks(target.getPositionEyes(1), point, false, true, false) != null) continue;
            joint = spawn(StoneQueenObject.JOINT, point);
            if (joint != null) break;
        }
        if (joint == null || !QueenGrapple.cage(queen, target, QueenPose.STONE_CAGE.warningTicks)) {
            releaseCage(false);
            finish(now);
            return;
        }
        captive = target;
        start(QueenPose.STONE_CAGE);
        captive.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.stone.joint"), true);
        sound(at, SoundEvents.BLOCK_STONE_HIT, 1.1F, .5F);
    }

    private void releaseCage(boolean escaped) {
        if (captive != null) {
            if (escaped) QueenGrapple.escape(queen, captive);
            else QueenGrapple.release(queen, captive);
            captive = null;
        }
        if (joint != null) joint.setDead();
        joint = null;
    }

    private void sweep() {
        Vec3d center = queen.getPositionVector();
        for (EntityLivingBase victim : victims(center, 6.0)) {
            Vec3d away = horizontal(victim.getPositionVector().subtract(center));
            if (away.dotProduct(heading) >= .31 && queen.canEntityBeSeen(victim)) hit(victim, 9, away, 1.25, .34);
        }
        sound(center, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6F, .56F);
        dust(center.add(heading.scale(4)), 30, 2.25);
    }

    private void sling(int age, long now) {
        Vec3d center = slingCenter();
        if (age < 7) {
            if (age == 3) dust(center, 14, .75);
            return;
        }
        double duration = QueenPose.STONE_SLING.warningTicks;
        double remaining = Math.max(0, duration - age);
        double aimDistance = Math.hypot(mark.x - center.x, mark.z - center.z);
        double releaseAngle = Math.atan2(heading.z, heading.x)
                - Math.acos(Math.min(1, slingReach / Math.max(.01, aimDistance)));
        // The circular path accelerates and ends on the tangent toward the marked point.
        double angle = releaseAngle - remaining * (SLING_START_SPEED + SLING_ACCELERATION * (age + duration) / 2);
        Vec3d offset = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
        double payout = PlagueArena.ease((age - 7) / (duration - 7));
        double radius = SLING_START_RADIUS + (slingReach - SLING_START_RADIUS) * payout;
        Vec3d point = center.add(offset.scale(radius));
        if (rock == null) {
            rock = spawn(StoneQueenObject.ROCK, point);
            if (rock == null) {
                finish(now);
                return;
            }
            for (int i = 0; i < 6; i++) {
                StoneQueenObject segment = spawn(StoneQueenObject.THREAD, center.add(offset.scale(threadDistance(i, radius))));
                if (segment != null) thread.add(segment);
            }
            sound(point, SoundEvents.BLOCK_GRAVEL_BREAK, 1.2F, .65F);
        }
        Vec3d displacement = point.subtract(rock.center());
        if (!queen.validAttackPoint(point) || world().rayTraceBlocks(center, point, false, true, false) != null
                || !world().getCollisionBoxes(rock,
                rock.getEntityBoundingBox().offset(displacement.x, displacement.y, displacement.z)).isEmpty()) {
            clearThread();
            shatter(rock.center());
            stagger();
            return;
        }
        rock.at(point);
        for (int i = 0; i < thread.size(); i++) thread.get(i).at(center.add(offset.scale(threadDistance(i, radius))));
        double speed = radius * (SLING_START_SPEED + SLING_ACCELERATION * age);
        rockVelocity = new Vec3d(-offset.z * speed, .21, offset.x * speed);
        if (age % (age < 21 ? 9 : 6) == 0) {
            sound(point, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .80F, .58F + age * .006F);
            dust(point, 5, .28);
        }
        if (expired(age)) {
            launchRock(now);
            start(QueenPose.STONE_RELEASE);
        }
    }

    private double clearSlingReach() {
        Vec3d center = slingCenter();
        for (double reach : new double[]{SLING_RADIUS, 5.85, SLING_START_RADIUS}) {
            boolean clear = true;
            for (int step = 0; step < 16; step++) {
                double angle = step * Math.PI / 8;
                Vec3d edge = center.addVector(reach * Math.cos(angle), 0, reach * Math.sin(angle));
                if (!queen.validAttackPoint(edge) || !world().isBlockLoaded(new BlockPos(edge))
                        || world().rayTraceBlocks(center, edge, false, true, false) != null) {
                    clear = false;
                    break;
                }
            }
            if (clear) return reach;
        }
        return 0;
    }

    private static double threadDistance(int segment, double radius) {
        return 3.28 + segment * (radius - 3.77) / 5;
    }

    private void launchRock(long now) {
        clearThread();
        rock.detach();
        rockExpires = now + 34;
        sound(rock.center(), SoundEvents.ENTITY_IRONGOLEM_ATTACK, 1.48F, .63F);
    }

    private void tickRock(long now) {
        if (rock == null || rock.kind() != StoneQueenObject.THROWN_ROCK) return;
        Vec3d from = rock.center(), to = from.add(rockVelocity);
        AxisAlignedBB body = rock.getEntityBoundingBox().expand(rockVelocity.x, rockVelocity.y, rockVelocity.z);
        if (rock.isDead || now >= rockExpires || !queen.validAttackPoint(to)
                || !world().isBlockLoaded(new BlockPos(to)) || !world().getCollisionBoxes(rock, body).isEmpty()) {
            shatter(from);
            return;
        }
        for (EntityLivingBase victim : world().getEntitiesWithinAABB(EntityLivingBase.class, body.grow(.27), queen::combatant)) {
            hit(victim, 10, horizontal(rockVelocity), 1.05, .29);
            shatter(from);
            return;
        }
        rock.at(to);
        rockVelocity = rockVelocity.addVector(0, -.032, 0);
    }

    private void shatter(Vec3d point) {
        dust(point, 29, .67);
        sound(point, SoundEvents.BLOCK_STONE_BREAK, 1.4F, .72F);
        rock.setDead();
        rock = null;
    }

    boolean interrupt(StoneQueenObject object) {
        if (object == joint && queen.pose() == QueenPose.STONE_CAGE) {
            releaseCage(true);
            stagger();
            return true;
        }
        if (thread.contains(object) && rock != null && queen.pose() == QueenPose.STONE_SLING) {
            launchRock(world().getTotalWorldTime());
            stagger();
            return true;
        }
        return false;
    }

    void clear() {
        wakeHold.clear();
        wakeRider = null;
        releaseCage(false);
        clearThread();
        if (rock != null) rock.setDead();
        rock = null;
        queen.hideForAmbush(false);
        struck.clear();
        target = null;
        biteRetaliator = null;
    }

    void reset() {
        clear();
        quakePending = false;
        turn = 0;
        ready = 0;
    }

    private void clearThread() {
        for (StoneQueenObject knot : thread) knot.setDead();
        thread.clear();
    }

    private StoneQueenObject spawn(int kind, Vec3d at) {
        if (!queen.validAttackPoint(at)) return null;
        StoneQueenObject object = new StoneQueenObject(queen, this, kind, at);
        if (world().collidesWithAnyBlock(object.getEntityBoundingBox())) return null;
        return queen.spawnAttackEntity(object) ? object : null;
    }

    private void stagger() {
        start(QueenPose.STONE_STAGGER);
        sound(queen.getPositionVector(), SoundEvents.ENTITY_IRONGOLEM_HURT, 1.3F, .57F);
    }

    private void finish(long now) {
        ready = now + (rotationPhase==3 ? 4 : rotationPhase==2 ? 6 : 8);
        start(QueenPose.IDLE);
    }

    private void start(QueenPose pose) {
        start(pose, pose.warningTicks);
    }

    private void start(QueenPose pose, int duration) {
        hold();
        started = world().getTotalWorldTime();
        queen.setPose(pose, duration);
    }

    private void hold() {
        queen.getNavigator().clearPath();
        queen.motionX = queen.motionZ = 0;
    }

    private void face(Vec3d to) {
        Vec3d direction = horizontal(to.subtract(queen.getPositionVector()));
        heading = direction.lengthSquared() < .01 ? Vec3d.fromPitchYaw(0, queen.rotationYaw) : direction;
        float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
        queen.rotationYaw = queen.renderYawOffset = queen.rotationYawHead = yaw;
    }

    private boolean fits(Vec3d to) {
        AxisAlignedBB bounds = queen.getEntityBoundingBox().offset(to.x - queen.posX, to.y - queen.posY, to.z - queen.posZ);
        return queen.validAttackBody(bounds, to) && world().isBlockLoaded(new BlockPos(to))
                && world().getCollisionBoxes(queen, bounds).isEmpty();
    }

    private Vec3d ground(Vec3d point) {
        BlockPos at = new BlockPos(point);
        for (int dy : new int[]{0, -1, 1, -2, 2}) {
            BlockPos feet = at.up(dy);
            if (world().isBlockLoaded(feet) && ServantAi.safeGround(world(), feet))
                return new Vec3d(point.x, feet.getY(), point.z);
        }
        return null;
    }

    private void warnLine() {
        Vec3d center = queen.getPositionVector();
        Vec3d side = new Vec3d(-heading.z, 0, heading.x);
        for (int i = 2; i < 18; i++) {
            for (int sign : new int[]{-1, 1}) warning(center.add(heading.scale(i)).add(side.scale(sign * 2.3)));
        }
    }

    private void sweepWarning() {
        Vec3d center = queen.getPositionVector();
        double angle = Math.atan2(heading.z, heading.x);
        for (int i = -7; i <= 7; i++) {
            double a = angle + i * .18;
            warning(center.addVector(6 * Math.cos(a), 0, 6 * Math.sin(a)));
        }
    }

    private void ring(Vec3d point, double radius) {
        for (int i = 0; i < 18; i++) {
            double a = i * Math.PI / 9;
            warning(point.addVector(radius * Math.cos(a), 0, radius * Math.sin(a)));
        }
    }

    private void warning(Vec3d point) {
        if (queen.validAttackPoint(point)) world().spawnParticle(EnumParticleTypes.REDSTONE, point.x, point.y + .12,
                point.z, 0, 1, .61, .22, 1);
    }

    private void impact(Vec3d center, double radius, float damage, double lift) {
        dust(center, 50, 2.05);
        world().setEntityState(queen, (byte) 63);
        for (EntityLivingBase victim : victims(center, radius)) {
            if (queen.canEntityBeSeen(victim)) {
                victim.attackEntityFrom(DamageSource.causeMobDamage(queen), damage);
                launch(victim, horizontal(victim.getPositionVector().subtract(center)), .46, lift);
            }
        }
    }

    private void earthquake() {
        Vec3d center = queen.getPositionVector();
        sound(center, SoundEvents.ENTITY_IRONGOLEM_ATTACK, 2.2F, .52F);
        GreySpiderImpact.emit(world(), GreySpiderImpact.Style.HAMMER, center, new Vec3d(0,0,1));
        dust(center, 28, 2.9);
        for (EntityPlayerMP player : queen.nearbyPlayers()) {
            if (player.connection != null) BestiaryProgressNetwork.arenaQuake(player);
        }
        for (EntityLivingBase victim : victims(center, 12)) {
            if (victim.onGround && queen.canEntityBeSeen(victim))
                hit(victim, 5F, horizontal(victim.getPositionVector().subtract(center)), .43, .32);
        }
    }

    private List<EntityLivingBase> victims(Vec3d center, double radius) {
        AxisAlignedBB bounds = new AxisAlignedBB(center.x - radius, center.y - 1, center.z - radius,
                center.x + radius, center.y + 2.4, center.z + radius);
        return world().getEntitiesWithinAABB(EntityLivingBase.class, bounds,
                victim -> queen.combatant(victim) && victim.getDistanceSq(center.x, center.y, center.z) <= radius * radius);
    }

    private boolean hit(EntityLivingBase victim, float damage, Vec3d direction, double force, double lift) {
        if (!victim.attackEntityFrom(DamageSource.causeMobDamage(queen), damage)) return false;
        launch(victim, direction, force, lift);
        return true;
    }

    private static void launch(EntityLivingBase victim, Vec3d direction, double force, double lift) {
        victim.motionX = direction.x * force;
        victim.motionZ = direction.z * force;
        victim.motionY = Math.max(victim.motionY, lift);
        victim.velocityChanged = true;
        if (victim instanceof EntityPlayerMP)
            ((EntityPlayerMP) victim).connection.sendPacket(new SPacketEntityVelocity(victim));
    }

    private void dust(Vec3d point, int count, double width) {
        world().spawnParticle(EnumParticleTypes.BLOCK_DUST, point.x, point.y + .2, point.z,
                count, width, .32, width, .14, Block.getStateId(Blocks.STONE.getDefaultState()));
    }

    private void sound(Vec3d point, SoundEvent event, float volume, float pitch) {
        world().playSound(null, point.x, point.y, point.z, event, SoundCategory.HOSTILE, volume, pitch);
    }

    private WorldServer world() { return (WorldServer) queen.world; }
    private boolean expired(int age) { return age >= queen.poseDuration(); }
    private static Vec3d horizontal(Vec3d vector) { return new Vec3d(vector.x, 0, vector.z).normalize(); }
    private Vec3d slingCenter() { return queen.getPositionVector().addVector(0, 1.7, 0); }
}
