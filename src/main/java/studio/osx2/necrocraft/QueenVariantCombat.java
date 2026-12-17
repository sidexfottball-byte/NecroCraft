package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Transient, server-owned attacks for the non-Crimson Queens. */
final class QueenVariantCombat {
    private static final String WEB_LOCK = "necrocraft.queen_void_web_until";
    private static final int[] FLOOR_OFFSETS = {0, -1, 1, -2, 2, -3, 3, -4};
    private static final int INFECTION_LIMIT = 24;
    private static final int AREA_LIMIT = 18;

    private enum Move {
        BITE(QueenPose.BITE, 11), ACID_SPIT(QueenPose.ACID_CHARGE, 23), FOG(QueenPose.VENOM, 24),
        INFECTED_WEB(QueenPose.WEB, 22), RAIN(QueenPose.ACID_CHARGE, 34), EPIDEMIC(QueenPose.VENOM, 27),
        JUMP_BEHIND(QueenPose.BLINK_WINDUP, 23), WEB_SHOT(QueenPose.WEB_SHOT, 21),
        RIFT(QueenPose.WEB, 25), ILLUSIONS(QueenPose.BLINK_WINDUP, 22), SWAP(QueenPose.BLINK_WINDUP, 28),
        COLLAPSE(QueenPose.WEB, 25), SHADOW(QueenPose.AIM_LEAP, 27), DARKNESS(QueenPose.VENOM, 28),
        BROOD(QueenPose.BROOD, 21), AMBUSH_BITE(QueenPose.BITE, VoidAmbush.WARN);

        final QueenPose pose;
        final int ticks;

        Move(QueenPose pose, int ticks) { this.pose = pose; this.ticks = ticks; }
    }

    private static final Move[][] PLAGUE = {{Move.ACID_SPIT},{Move.ACID_SPIT},{Move.ACID_SPIT}};
    private static final Move[][] VOID = {
            {Move.JUMP_BEHIND, Move.BITE},
            {Move.JUMP_BEHIND, Move.BITE},
            {Move.JUMP_BEHIND, Move.BITE}
    };
    private static final Move[][] ABYSS = {
            {Move.SHADOW, Move.BITE, Move.SHADOW},
            {Move.DARKNESS, Move.WEB_SHOT, Move.SHADOW, Move.BROOD, Move.BITE},
            {Move.SHADOW, Move.DARKNESS, Move.WEB_SHOT, Move.BROOD, Move.BITE}
    };

    private enum Zone {
        ACID(2.5, 100), FOG(5, 120), WEB(3.1, 135), RIFT(5.2, 100), COLLAPSE(3.25, 40);

        final double radius;
        final int lifetime;

        Zone(double radius, int lifetime) { this.radius = radius; this.lifetime = lifetime; }
    }

    private static final class Cast {
        final Move move;
        final EntityPlayerMP target;
        final long started;
        @Nullable EntityPlayerMP partner;
        @Nullable EntityLivingBase retaliation;
        @Nullable Vec3d mark;
        @Nullable Vec3d partnerMark;
        @Nullable List<Vec3d> spots;

        Cast(Move move, EntityPlayerMP target, long started) {
            this.move = move;
            this.target = target;
            this.started = started;
        }
    }

    private static final class Area {
        final Zone zone;
        final Vec3d center;
        final long until;
        final AxisAlignedBB bounds;

        @Nullable final EntityLivingBase lockedVictim;

        Area(Zone zone, Vec3d center, long now, @Nullable EntityLivingBase lockedVictim) {
            this.lockedVictim = lockedVictim;
            this.zone = zone;
            this.center = center;
            this.until = now + zone.lifetime;
            double r = zone.radius, h = zone == Zone.WEB || zone == Zone.ACID ? 1.25 : 3.5;
            this.bounds = new AxisAlignedBB(center.x - r, center.y - 1, center.z - r,
                    center.x + r, center.y + h, center.z + r);
        }
    }

    private final EntitySpiderQueen queen;
    private final List<Area> areas = new ArrayList<>();
    private final List<EntitySpiderQueen> decoys = new ArrayList<>(VoidAmbush.BAIT_COUNT);
    private final List<EntityLivingBase> infected = new ArrayList<>();
    @Nullable private Cast cast;
    @Nullable private VoidAmbush ambush;
    @Nullable private EntityPlayerMP baitTarget;
    private long epidemicUntil;
    private int pattern, lastPhase, shadowsLeft;
    private double shadowAngle;
    private boolean hidden;

    QueenVariantCombat(EntitySpiderQueen queen) { this.queen = queen; }

    boolean isCasting() { return queen.variant() == QueenVariant.PLAGUE && GreenQueenNewAttacks.busy(queen) || cast != null || ambush != null || queen.variant() == QueenVariant.VOID && VoidQueenArena.busy(queen); }

    static boolean isQaAttack(String action) {
        if ("roots".equals(action) || "molt".equals(action) || "sickle".equals(action) || "ram".equals(action)) return true;
        if ("crown_fracture".equals(action) || "void_gaze".equals(action) || "ring_break".equals(action)) return true;
        return qaMove(action) != null;
    }

    @Nullable
    private static Move qaMove(String action) {
        switch (action) {
            case "acid_spit": return Move.ACID_SPIT;
            case "toxic_fog": return Move.FOG;
            case "infected_web": return Move.INFECTED_WEB;
            case "acid_rain": return Move.RAIN;
            case "epidemic": return Move.EPIDEMIC;
            case "shadow_step": return Move.JUMP_BEHIND;
            case "void_web":
            case "dark_web": return Move.WEB_SHOT;
            case "rift": return Move.RIFT;
            case "illusions": return Move.ILLUSIONS;
            case "swap": return Move.SWAP;
            case "collapse": return Move.COLLAPSE;
            case "shadow_hunt": return Move.SHADOW;
            case "darkness": return Move.DARKNESS;
            case "variant_brood": return Move.BROOD;
            case "variant_bite": return Move.BITE;
            default: return null;
        }
    }

    boolean qaAttack(WorldServer world, String action, EntityPlayerMP target, List<EntityPlayerMP> players, int phase, long now) {
        if (queen.variant() == QueenVariant.PLAGUE && GreenQueenNewAttacks.force(queen, world, action, target, phase, now)) return true;
        if (queen.variant() == QueenVariant.VOID && VoidQueenArena.force(queen, world, action, target, phase, now)) return true;
        QueenVariant variant = queen.variant();
        Move[][] style = deck(variant);
        if (style == null || action.equals("void_web") && variant != QueenVariant.VOID
                || action.equals("dark_web") && variant != QueenVariant.ABYSS) return false;
        Move move = action.equals("special") ? (variant == QueenVariant.PLAGUE && phase == 1 ? Move.ACID_SPIT : style[phase - 1][0])
                : qaMove(action);
        if (move == null) return false;
        boolean known = false;
        for (Move[] stage : style) for (Move attack : stage) if (attack == move) known = true;
        double distance = queen.getDistanceSq(target);
        if (!known || distance > 24 * 24) return false;
        syncPhase(phase);
        return prepare(world, move, target, players, phase, now, distance, queen.canEntityBeSeen(target));
    }

    @Nullable
    private static Move[][] deck(QueenVariant variant) {
        switch (variant) {
            case PLAGUE: return PLAGUE;
            case VOID: return VOID;
            case ABYSS: return ABYSS;
            default: return null;
        }
    }

    private void syncPhase(int phase) {
        if (lastPhase != phase) {
            pattern = 0;
            lastPhase = phase;
        }
    }

    boolean choose(WorldServer world, EntityPlayerMP target, List<EntityPlayerMP> players, int phase, long now) {
        if (queen.variant() == QueenVariant.PLAGUE) {
            if (GreenQueenNewAttacks.choose(queen, world, target, players, phase, now)) return true;
            java.util.function.Predicate<EntityLivingBase> room=queen.retaliationRoom();
            EntityLivingBase attacker=room==null ? null : DungeonRetaliation.recent(queen,victim ->
                    !(victim instanceof net.minecraft.entity.player.EntityPlayer) && room.test(victim)
                    && queen.getDistanceSq(victim)<=18*18 && queen.canEntityBeSeen(victim));
            if (attacker!=null && beginRetaliationAcid(world,attacker,phase,now)) return true;
        }
        if (queen.variant() == QueenVariant.VOID && VoidQueenArena.choose(queen, world, target, players, phase, now)) return true;
        if (target == null || !queen.combatant(target)) return false;
        Move[][] style = deck(queen.variant());
        if (style == null) return false;
        syncPhase(phase);
        Move[] deck = style[phase - 1];
        double distance = queen.getDistanceSq(target);
        if (distance > 24 * 24) return false;
        boolean visible = queen.canEntityBeSeen(target);
        for (int i = 0; i < deck.length; i++) {
            int step = (pattern + i) % deck.length;
            if (prepare(world, deck[step], target, players, phase, now, distance, visible)) {
                pattern = (step + 1) % deck.length;
                if (queen.variant() == QueenVariant.PLAGUE) GreenQueenNewAttacks.spit(queen, phase, now);
                return true;
            }
        }
        return false;
    }

    private boolean prepare(WorldServer world, Move move, EntityPlayerMP target, List<EntityPlayerMP> players,
                            int phase, long now, double distance, boolean visible) {
        Vec3d mark = null, partnerMark = null;
        EntityPlayerMP partner = null;
        List<Vec3d> spots = null;
        switch (move) {
            case SHADOW:
                if (queen.squeezed() || !queen.onGround || distance > 16 * 16) return false;
                shadowAngle = queen.getRNG().nextDouble() * Math.PI * 2;
                shadowsLeft = phase == 3 ? 3 : 1;
                if (continueShadow(world, target)) return true;
                shadowsLeft = 0;
                return false;
            case BITE:
                if (!visible || distance > 25) return false;
                break;
            case ACID_SPIT:
                if (!visible || distance > 18 * 18) return false;
                mark = floor(world, target.getPositionVector());
                if (mark == null) return false;
                break;
            case INFECTED_WEB:
            case RIFT:
                if (distance > 19 * 19) return false;
                mark = floor(world, target.getPositionVector());
                if (mark == null) return false;
                break;
            case FOG:
            case EPIDEMIC:
                if (distance > (move == Move.FOG ? 8 * 8 : 13 * 13)) return false;
                mark = floor(world, queen.getPositionVector());
                if (mark == null) return false;
                break;
            case RAIN:
            case COLLAPSE:
                spots = spreadMarks(world, target, players, move == Move.RAIN ? 5 : 4);
                if (spots.isEmpty()) return false;
                break;
            case WEB_SHOT:
                if (!visible || distance > 16 * 16) return false;
                break;
            case JUMP_BEHIND:
                if (!queen.onGround || queen.squeezed()) return false;
                Vec3d look = target.getLookVec();
                mark = flank(world, queen, target.getPositionVector(), Math.atan2(-look.z, -look.x), 4.35);
                if (mark == null) return false;
                break;
            case ILLUSIONS:
                if (!queen.onGround || queen.squeezed() || !decoys.isEmpty() || distance > 20 * 20) return false;
                break;
            case SWAP:
                if (!QueenGrapple.available(target) || teleportLocked(target)) return false;
                for (EntityPlayerMP player : players) {
                    if (player != target && QueenGrapple.available(player) && !teleportLocked(player)
                            && target.getDistanceSq(player) > 36) {
                        Vec3d from = target.getPositionVector(), to = player.getPositionVector();
                        if (!safeBody(world, target, to, false) || !safeBody(world, player, from, false)) continue;
                        partner = player;
                        partnerMark = from;
                        mark = to;
                        break;
                    }
                }
                if (mark == null) {
                    Vec3d feet = target.getPositionVector();
                    mark = flank(world, target, feet, Math.atan2(feet.z - queen.posZ, feet.x - queen.posX), 8);
                }
                if (mark == null) return false;
                break;
            case DARKNESS:
                if (distance > 20 * 20) return false;
                break;
            case BROOD:
                if (!queen.onGround || !queen.hasHelperSlot() || distance > 20 * 20) return false;
                break;
        }
        Cast prepared = new Cast(move, target, now);
        prepared.mark = mark;
        prepared.partner = partner;
        prepared.partnerMark = partnerMark;
        prepared.spots = spots;
        begin(prepared);
        return true;
    }

    boolean beginRetaliationBite(EntityLivingBase target,long now) {
        if (queen.variant()!=QueenVariant.VOID || cast!=null || ambush!=null
                || !queen.canLandRetaliation(target)) return false;
        Cast prepared=new Cast(Move.BITE,null,now);
        prepared.retaliation=target;
        begin(prepared);
        return true;
    }

    boolean beginRetaliationAcid(WorldServer world, EntityLivingBase target, int phase, long now) {
        if (queen.variant()!=QueenVariant.PLAGUE || cast!=null || ambush!=null
                || !queen.canLandRetaliation(target)) return false;
        Vec3d mark=floor(world,target.getPositionVector());
        if (mark==null) return false;
        syncPhase(phase);
        Cast prepared=new Cast(Move.ACID_SPIT,null,now);
        prepared.retaliation=target;
        prepared.mark=mark;
        begin(prepared);
        GreenQueenNewAttacks.spit(queen,phase,now);
        return true;
    }

    private void begin(Cast prepared) {
        cast = prepared;
        queen.getNavigator().clearPath();
        queen.motionX = queen.motionZ = 0;
        if (prepared.retaliation!=null && prepared.mark!=null) queen.turnToward(prepared.mark.x,prepared.mark.z);
        else if (prepared.retaliation!=null) queen.turnToward(prepared.retaliation.posX,prepared.retaliation.posZ);
        else queen.turnToward(prepared.target);
        int ticks = prepared.move.ticks;
        if (queen.variant()==QueenVariant.PLAGUE) ticks=Math.max(6, Math.round(ticks*(lastPhase>=3?.56F:.68F)));
        queen.setPose(prepared.move.pose, ticks);
        SoundEvent sound;
        switch (queen.variant()) {
            case PLAGUE: sound = SoundEvents.ENTITY_SLIME_SQUISH; break;
            case VOID: sound = SoundEvents.ENTITY_ENDERMEN_STARE; break;
            default: sound = SoundEvents.ENTITY_SPIDER_AMBIENT; break;
        }
        queen.playSound(sound, prepared.move == Move.SHADOW ? 1.6F : .95F, prepared.move == Move.BITE ? 1.07F : .58F);
    }

    boolean tickWindup(WorldServer world, long now) {
        if (queen.variant() == QueenVariant.PLAGUE && GreenQueenNewAttacks.tick(queen, world, now)) return true;
        if (queen.variant() == QueenVariant.VOID && VoidQueenArena.tick(queen, world, now)) return true;
        if (ambush != null) {
            if (!ambush.waiting(now) || !allUnstruckPresent() || baitTarget == null || !queen.combatant(baitTarget)) {
                clearAmbush(true);
                queen.setPose(QueenPose.RECOVER);
            }
            return true;
        }
        Cast active = cast;
        if (active == null) return false;
        queen.getNavigator().clearPath();
        queen.motionX *= .4;
        queen.motionZ *= .4;
        int age = (int) (now - active.started);
        if (age >= queen.poseDuration()) {
            cast = null;
            release(world, active, now);
        } else {
            if (active.mark != null && active.move != Move.FOG && active.move != Move.EPIDEMIC) {
                queen.turnToward(active.mark.x, active.mark.z);
            } else if (queen.combatant(active.target)) {
                queen.turnToward(active.target);
            }
            if (age % 5 == 0) warn(world, active, age);
        }
        return true;
    }

    private void warn(WorldServer world, Cast active, int age) {
        Vec3d mark = active.mark;
        switch (active.move) {
            case AMBUSH_BITE:
                ring(world,mark,2.25,14);
                return;
            case RAIN:
            case COLLAPSE:
                for (Vec3d spot : active.spots) {
                    ring(world, spot, active.move == Move.RAIN ? Zone.ACID.radius : Zone.COLLAPSE.radius, 12);
                    if (active.move == Move.RAIN && age >= 15) {
                        double above = (queen.poseDuration() - age) * .23;
                        world.spawnParticle(EnumParticleTypes.SLIME, spot.x, spot.y + above, spot.z,
                                5, .38, .2, .38, .065);
                    }
                }
                if (active.move == Move.RAIN && age == 5) {
                    queen.playSound(SoundEvents.ENTITY_LLAMA_SPIT, 1.25F, .62F);
                    world.spawnParticle(EnumParticleTypes.SLIME, queen.posX, queen.posY + queen.height + 1,
                            queen.posZ, 22, 2.2, .45, 2.2, .24);
                }
                return;
            case SHADOW:
                ring(world, mark, 3.8, 15);
                if (age == 15) queen.playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, 1.75F, .44F);
                break;
            case SWAP:
                if (active.partnerMark != null) ring(world, active.partnerMark, 1.3, 10);
                if (queen.combatant(active.target)) ring(world, active.target.getPositionVector(), 1.0, 10);
                ring(world, mark, 1.35, 10);
                break;
            case JUMP_BEHIND: ring(world, mark, 2.5, 12); break;
            case INFECTED_WEB: ring(world, mark, Zone.WEB.radius, 14); break;
            case RIFT: ring(world, mark, Zone.RIFT.radius, 18); break;
            case FOG: ring(world, mark, Zone.FOG.radius, 18); break;
            case EPIDEMIC: ring(world, mark, 8, 20); break;
            case ACID_SPIT: ring(world, mark, Zone.ACID.radius, 12); break;
            case WEB_SHOT:
                if (queen.combatant(active.target)) {
                    Vec3d mouth = queen.getPositionVector().addVector(0, queen.height * .53, 0);
                    Vec3d thread = active.target.getPositionVector().addVector(0, .85, 0).subtract(mouth);
                    for (int i = 1; i <= 6; i++) dust(world, mouth.add(thread.scale(i / 7D)), queen.variant().color);
                }
                break;
            default: break;
        }
        if (active.move != Move.SHADOW) aura(world, queen.getPositionVector().addVector(0, queen.height * .6, 0), 5);
    }

    private void release(WorldServer world, Cast active, long now) {
        if (active.retaliation!=null && active.move==Move.BITE) {
            EntityLivingBase victim=active.retaliation;
            if (queen.canLandRetaliation(victim) && queen.getDistanceSq(victim)<=25 && queen.canEntityBeSeen(victim))
                bite(world,victim);
            queen.setPose(QueenPose.BITE_STRIKE);
            return;
        }
        EntityPlayerMP target = active.target;
        boolean valid = queen.combatant(target);
        switch (active.move) {
            case AMBUSH_BITE:
                if (valid && VoidAmbush.withinMark(target.posX-active.mark.x,target.posY-active.mark.y,target.posZ-active.mark.z)
                        && queen.getDistanceSq(target)<=25 && queen.canEntityBeSeen(target)) bite(world,target);
                queen.setPose(QueenPose.BITE_STRIKE);
                return;
            case BITE:
                if (valid && queen.getDistanceSq(target) <= 25 && queen.canEntityBeSeen(target)) bite(world, target);
                queen.setPose(QueenPose.BITE_STRIKE);
                return;
            case ACID_SPIT:
                if (queen.validAttackPoint(active.mark)) {
                    Vec3d aim = active.mark.addVector(0, .02, 0);
                    Vec3d mouth = queen.getPositionVector().addVector(0, queen.height * .57, 0);
                    Vec3d forward = aim.subtract(mouth).normalize();
                    queen.spawnAttackEntity(new QueenAcidShot(world, queen, mouth.add(forward.scale(queen.width * .26)),
                            aim, active.retaliation));
                    queen.playSound(SoundEvents.ENTITY_LLAMA_SPIT, 1.2F, .72F);
                }
                queen.setPose(QueenPose.SPIT_RECOIL);
                return;
            case FOG: addArea(Zone.FOG, active.mark, now); break;
            case INFECTED_WEB: addArea(Zone.WEB, active.mark, now); break;
            case RIFT: addArea(Zone.RIFT, active.mark, now); break;
            case RAIN:
                for (Vec3d spot : active.spots) acidImpact(world, spot);
                queen.setPose(QueenPose.SPIT_RECOIL);
                return;
            case EPIDEMIC:
                infected.clear();
                epidemicUntil = now + 125;
                for (EntityLivingBase nearby : combatants(world, active.mark, 8, 4)) {
                    if (nearby.getDistanceSq(active.mark.x, active.mark.y, active.mark.z) <= 64) infect(nearby);
                }
                queen.playSound(SoundEvents.ENTITY_SLIME_SQUISH, 1.25F, .45F);
                break;
            case JUMP_BEHIND:
                if (valid && safeBody(world, queen, active.mark, true)) {
                    blink(world, queen, active.mark);
                    queen.turnToward(target);
                    if (queen.getDistanceSq(target) <= 25) {
                        begin(new Cast(Move.BITE, target, now));
                        return;
                    }
                    queen.setPose(QueenPose.BLINK_ARRIVAL);
                    return;
                }
                break;
            case WEB_SHOT:
                if (valid && queen.getDistanceSq(target) <= 16 * 16 && queen.canEntityBeSeen(target)) {
                    queen.spawnAttackEntity(new QueenWebShot(world, queen, target, queen.variant()));
                    queen.playSound(SoundEvents.ENTITY_LLAMA_SPIT, 1.12F, .86F);
                }
                queen.setPose(QueenPose.SPIT_RECOIL);
                return;
            case ILLUSIONS:
                if (valid && illusions(world, target, now)) return;
                break;
            case SWAP:
                if (valid) shiftPlayers(world, active);
                break;
            case COLLAPSE:
                for (Vec3d spot : active.spots) addArea(Zone.COLLAPSE, spot, now);
                queen.playSound(SoundEvents.BLOCK_PORTAL_TRIGGER, 1.15F, .62F);
                break;
            case BROOD: queen.callBrood(world, true); break;
            case DARKNESS: darkness(world); break;
            case SHADOW:
                reveal();
                if (queen.onGround && queen.validAttackPoint(active.mark)) {
                    queen.playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, 1.6F, .72F);
                    queen.launchShadowLeap(active.mark);
                    return;
                }
                shadowsLeft = 0;
                break;
        }
        queen.setPose(QueenPose.RECOVER);
    }

    private void bite(WorldServer world, EntityLivingBase target) {
        float damage = (float) EntitySpiderQueen.CONFIG.biteDamage;
        DamageSource source = DamageSource.causeMobDamage(queen);
        if (queen.variant() == QueenVariant.VOID) {
            damage *= .75F;
            source = voidDamage();
        } else if (queen.variant() == QueenVariant.PLAGUE) {
            damage *= .8F;
        }
        if (!target.attackEntityFrom(source, damage)) return;
        if (queen.variant() == QueenVariant.PLAGUE) {
            if (SpiderQueenLoot.applyVenom(target, 20 * EntitySpiderQueen.CONFIG.poisonSeconds) && target instanceof EntityPlayerMP) queen.ritualPoison((EntityPlayerMP)target);
        } else if (queen.variant() == QueenVariant.ABYSS) {
            abyssBiteEffect(target);
        }
        aura(world, target.getPositionVector().addVector(0, .85, 0), 13);
    }

    static void abyssBiteEffect(EntityLivingBase target) {
        target.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 85, 0, false, false));
        target.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 45, 0, false, false));
    }

    private DamageSource voidDamage() {
        return new EntityDamageSource("indirectMagic", queen).setDamageBypassesArmor().setMagicDamage();
    }

    static boolean teleportLocked(EntityLivingBase target) {
        return target.getEntityData().getLong(WEB_LOCK) > target.world.getTotalWorldTime();
    }

    static void webHit(WorldServer world, EntityPlayerMP target, QueenVariant variant) {
        Vec3d point = target.getPositionVector();
        if (variant == QueenVariant.VOID) {
            target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 33, 6, false, false));
            target.getEntityData().setLong(WEB_LOCK, world.getTotalWorldTime() + 33);
            world.spawnParticle(EnumParticleTypes.PORTAL, point.x, point.y + .75, point.z, 26, .58, .8, .58, .19);
        } else if (variant == QueenVariant.ABYSS) {
            target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 76, 2, false, false));
            target.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 72, 0, false, false));
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, point.x, point.y + .75, point.z, 16, .56, .6, .56, .035);
        }
        world.playSound(null, target.getPosition(), SoundEvents.BLOCK_CLOTH_HIT, SoundCategory.HOSTILE, .95F, .6F);
    }

    void tickEffects(WorldServer world, long now) {
        if (now % 5 != 0) return;

        for (int i = areas.size() - 1; i >= 0; --i) {
            Area area = areas.get(i);
            if (now >= area.until) {
                if (area.zone == Zone.COLLAPSE) collapse(world, area);
                areas.remove(i);
            } else {
                tickArea(world, area, now);
            }
        }
        if (now >= epidemicUntil) {
            infected.clear();
        } else if (now % 20 == 0) {
            int sources = infected.size();
            for (int i = 0; i < sources && infected.size() < INFECTION_LIMIT; i++) {
                EntityLivingBase source = infected.get(i);
                if (!queen.combatant(source) || !SpiderQueenLoot.hasVenom(source)) continue;
                Vec3d origin = source.getPositionVector();
                aura(world, origin.addVector(0, .8, 0), 5);
                for (EntityLivingBase neighbor : combatants(world, origin, 3.7, 2.5)) {
                    if (neighbor != source && neighbor.getDistanceSq(source) <= 3.7 * 3.7 && source.canEntityBeSeen(neighbor)) {
                        infect(neighbor);
                    }
                }
            }
        }
    }

    private void infect(EntityLivingBase victim) {
        if (infected.size() >= INFECTION_LIMIT || infected.contains(victim)) return;
        if (SpiderQueenLoot.applyVenom(victim, Math.max(70, 20 * EntitySpiderQueen.CONFIG.poisonSeconds))) {
            queen.ritualPoison(victim);
            infected.add(victim);
        }
    }

    private void addArea(Zone zone, Vec3d center, long now) {
        addArea(zone,center,now,null);
    }

    private void addArea(Zone zone, Vec3d center, long now, @Nullable EntityLivingBase lockedVictim) {
        if (!queen.validAttackPoint(center)) return;
        if (areas.size() >= AREA_LIMIT) areas.remove(0);
        areas.add(new Area(zone, center, now, lockedVictim));
    }

    void acidImpact(WorldServer world, Vec3d impact) { acidImpact(world,impact,null); }

    void acidImpact(WorldServer world, Vec3d impact, @Nullable EntityLivingBase lockedVictim) {
        Vec3d center = floor(world, impact);
        if (center == null) return;
        createAcidPool(world, center, lockedVictim);
        Vec3d origin = center.addVector(0, .35, 0);
        // Keep the normal AOE unchanged. A targeted reply can affect only its original
        // recipient, and only while they are inside the actual blocked-or-landed splash.
        Iterable<EntityLivingBase> victims = lockedVictim == null ? combatants(world, center, 1.85, 2.5)
                : queen.canLandRetaliation(lockedVictim) ? java.util.Collections.singleton(lockedVictim)
                : java.util.Collections.emptyList();
        for (EntityLivingBase victim : victims) {
            if (victim.getDistanceSq(center.x, center.y, center.z) <= 3.5
                    && world.rayTraceBlocks(origin, victim.getPositionEyes(1), false, true, false) == null) {
                victim.attackEntityFrom(SpiderQueenLoot.PLAGUE_ACID, 3F);
                if (SpiderQueenLoot.applyVenom(victim, 60)) queen.ritualPoison(victim);
            }
        }
    }

    void broodPool(WorldServer world, Vec3d impact) {
        Vec3d center = floor(world, impact);
        if (center == null) return;
        createAcidPool(world, center, null);
    }

    private void createAcidPool(WorldServer world, Vec3d center, @Nullable EntityLivingBase lockedVictim) {
        addArea(Zone.ACID, center, world.getTotalWorldTime(), lockedVictim);
        world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_FIRE_EXTINGUISH,
                SoundCategory.HOSTILE, 1.0F, 1.24F);
        world.spawnParticle(EnumParticleTypes.SLIME, center.x, center.y + .35, center.z, 25, .72, .48, .72, .12);
        ring(world, center, Zone.ACID.radius, 16);
    }

    private void tickArea(WorldServer world, Area area, long now) {
        Vec3d center = area.center;
        double r = area.zone.radius;
        boolean pulls = area.zone == Zone.RIFT || area.zone == Zone.COLLAPSE;
        if (now % 10 == 0) {
            ring(world, center, r, 14);
            aura(world, center.addVector(0, area.zone == Zone.FOG ? 1.15 : .35, 0),
                    area.zone == Zone.FOG ? 15 : 7);
            if (area.zone == Zone.COLLAPSE && area.until - now <= 14) {
                world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_PORTAL_AMBIENT,
                        SoundCategory.HOSTILE, .65F, 1.65F);
            }
        }
        if (!pulls && now % 20 != 0) return;
        Vec3d source = center.addVector(0, .35, 0);
        for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class, area.bounds,
                candidate -> area.lockedVictim == null ? queen.combatant(candidate)
                        : area.lockedVictim == candidate && queen.canLandRetaliation(candidate))) {
            if (victim.posY < area.bounds.minY || victim.posY > area.bounds.maxY) continue;
            double dx = center.x - victim.posX, dz = center.z - victim.posZ;
            double dist = dx * dx + dz * dz;
            if (dist >= r * r) continue;
            if (world.rayTraceBlocks(source, victim.getPositionEyes(1), false, true, false) != null) continue;
            switch (area.zone) {
                case ACID:
                case FOG:
                case WEB:
                    if (SpiderQueenLoot.applyVenom(victim, area.zone == Zone.WEB ? 65 : 50)) queen.ritualPoison(victim);
                    if (area.zone == Zone.WEB) {
                        victim.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 28, 2, false, false));
                    } else if (area.zone == Zone.ACID) {
                        victim.attackEntityFrom(SpiderQueenLoot.PLAGUE_ACID, 2F);
                    }
                    break;
                case RIFT:
                case COLLAPSE:
                    if (dist < .40) break;
                    double pull = (area.zone == Zone.RIFT ? .42 : .30) / Math.sqrt(dist);
                    victim.addVelocity(dx * pull, 0, dz * pull);
                    victim.velocityChanged = true;
                    break;
            }
        }
    }

    private void collapse(WorldServer world, Area area) {
        Vec3d p = area.center;
        world.playSound(null, p.x, p.y, p.z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.25F, 1.34F);
        world.spawnParticle(EnumParticleTypes.PORTAL, p.x, p.y + .55, p.z, 61, 1.35, 1.15, 1.35, .39);
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, p.x, p.y + .6, p.z, 13, .92, .55, .92, .085);
        DamageSource source = voidDamage();
        Vec3d origin = p.addVector(0, .35, 0);
        for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class, area.bounds, queen::combatant)) {
            if (world.rayTraceBlocks(origin, victim.getPositionEyes(1), false, true, false) != null) continue;
            if (victim.getDistanceSq(p.x, p.y, p.z) <= area.zone.radius * area.zone.radius
                    && victim.attackEntityFrom(source, 8F)) {
                Vec3d away = victim.getPositionVector().subtract(p).normalize();
                victim.addVelocity(away.x * .9, .2, away.z * .9);
                victim.velocityChanged = true;
            }
        }
    }

    private List<EntityLivingBase> combatants(WorldServer world, Vec3d p, double r, double height) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(
                p.x - r, p.y - height, p.z - r, p.x + r, p.y + height, p.z + r), queen::combatant);
    }

    private List<Vec3d> spreadMarks(WorldServer world, EntityPlayerMP target, List<EntityPlayerMP> players, int count) {
        List<Vec3d> spots = new ArrayList<>(count);
        addMark(spots, floor(world, target.getPositionVector()));
        for (EntityPlayerMP player : players) {
            if (spots.size() >= count) break;
            if (player != target && queen.getDistanceSq(player) <= 24 * 24) addMark(spots, floor(world, player.getPositionVector()));
        }
        double a = queen.getRNG().nextDouble() * Math.PI * 2;
        Vec3d feet = target.getPositionVector();
        for (int i = 0; i < 16 && spots.size() < count; i++) {
            double radius = i < 8 ? 4.25 : 7.5;
            double angle = a + i * Math.PI / 4;
            Vec3d point = feet.addVector(radius * Math.cos(angle), 0, radius * Math.sin(angle));
            addMark(spots, floor(world, point));
        }
        return spots;
    }

    private static void addMark(List<Vec3d> spots, @Nullable Vec3d point) {
        if (point == null) return;
        for (Vec3d previous : spots) if (previous.squareDistanceTo(point) < 13) return;
        spots.add(point);
    }

    private boolean illusions(WorldServer world, EntityPlayerMP target, long now) {
        Vec3d feet = target.getPositionVector();
        double a = queen.getRNG().nextDouble() * Math.PI * 2;
        Vec3d hide = flank(world,queen,feet,a+Math.PI/2,10);
        Vec3d here = queen.getPositionVector();
        if (hide == null) hide=here;
        List<Vec3d> spots = baitSpots(world,feet,hide,a);
        if (spots.size()<VoidAmbush.BAIT_COUNT && hide!=here) {
            List<Vec3d> stationary = baitSpots(world,feet,here,a);
            if (stationary.size()>spots.size()) {spots=stationary;hide=here;}
        }
        if (spots.size()!=VoidAmbush.BAIT_COUNT) return false;
        VoidAmbush prepared = new VoidAmbush(now);
        for (Vec3d spot:spots) {
            EntitySpiderQueen copy = new EntitySpiderQueen(world);
            float yaw = (float) (Math.toDegrees(Math.atan2(target.posZ - spot.z, target.posX - spot.x)) - 90);
            copy.prepareDecoy(this,spot,yaw,prepared.expires);
            copy.setHealth(copy.getMaxHealth() * (queen.getHealth()/queen.getMaxHealth()));
            if (!queen.spawnAttackEntity(copy)) {
                for (EntitySpiderQueen spawned:decoys) spawned.setDead();
                decoys.clear();
                return false;
            }
            decoys.add(copy);
        }
        for (Vec3d spot:spots) portal(world,spot,22);
        ambush=prepared;
        baitTarget=target;
        portal(world,queen.getPositionVector(),25);
        queen.hideForAmbush(true);
        if (hide!=here) relocate(queen,hide);
        queen.setPose(QueenPose.BLINK_WINDUP,VoidAmbush.WAIT);
        baitProgress(target,0);
        return true;
    }

    private List<Vec3d> baitSpots(WorldServer world,Vec3d target,Vec3d hide,double angle) {
        return VoidAmbush.arrange(angle,(dx,dz)->{
            Vec3d spot=floor(world,target.addVector(dx,0,dz));
            return spot!=null && VoidAmbush.separated(spot.x-hide.x,spot.z-hide.z)
                    && safeBody(world,queen,spot,true)?spot:null;
        },p->p.x,p->p.z);
    }

    boolean baitAlive(EntitySpiderQueen copy) {
        return ambush != null && decoys.contains(copy) && queen.isEntityAlive() && queen.world == copy.world
                && queen.world.getEntityByID(queen.getEntityId()) == queen;
    }

    private boolean allUnstruckPresent() {
        for (int i=0;i<decoys.size();i++) {
            EntitySpiderQueen copy=decoys.get(i);
            if (!ambush.struck(i) && (copy.isDead || queen.world.getEntityByID(copy.getEntityId())!=copy)) return false;
        }
        return decoys.size()==VoidAmbush.BAIT_COUNT;
    }

    private static void baitProgress(EntityPlayerMP player,int hits) {
        player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.queen.void.bait_progress",hits,VoidAmbush.BAIT_COUNT),true);
    }

    void springBait(EntitySpiderQueen copy, EntityPlayerMP attacker) {
        if (copy.isDead || !baitAlive(copy) || !queen.combatant(attacker) || !queen.partyContains(attacker)
                || attacker.getDistanceSq(copy)>32*32) return;
        WorldServer world=(WorldServer)queen.world;
        long now=world.getTotalWorldTime();
        if (!allUnstruckPresent() || !ambush.hit(decoys.indexOf(copy),now)) return;
        dispel(copy);
        PersonalSkills.unlock(attacker,PersonalSkill.VOID_SENSE);
        baitProgress(attacker,ambush.count());
        if (!ambush.complete()) return;
        // The disappearing copies must not block the real queen's landing check.
        clearAmbush(false);
        Vec3d mark=attacker.getPositionVector();
        Vec3d rear=Vec3d.fromPitchYaw(0,attacker.rotationYaw+180);
        Vec3d at=null;
        double direction=Math.atan2(rear.z,rear.x);
        for(int i=0;i<7 && at==null;i++) {
            double angle=direction+(i%2==0?-1:1)*((i+1)/2)*.16;
            Vec3d feet=floor(world,mark.addVector(Math.cos(angle)*4.25,0,Math.sin(angle)*4.25));
            if(feet!=null && VoidAmbush.behind(feet.x-mark.x,feet.z-mark.z,rear.x,rear.z)
                    && Math.abs(feet.y-mark.y)<=1.6 && safeBody(world,queen,feet,true)
                    && world.rayTraceBlocks(feet.addVector(0,queen.getEyeHeight(),0),attacker.getPositionEyes(1),false,true,false)==null) at=feet;
        }
        if (at==null) {
            portal(world,queen.getPositionVector(),24);
            queen.setPose(QueenPose.RECOVER);
            return;
        }
        relocate(queen,at);
        portal(world,at,31);
        world.playSound(null,at.x,at.y,at.z,SoundEvents.ENTITY_ENDERMEN_TELEPORT,SoundCategory.HOSTILE,1.15F,.73F);
        Cast strike=new Cast(Move.AMBUSH_BITE,attacker,now);
        strike.mark=mark;
        begin(strike);
        ring(world,mark,2.25,14);
    }

    private void clearAmbush(boolean warn) {
        if (ambush == null) return;
        ambush=null;
        baitTarget=null;
        queen.hideForAmbush(false);
        for(EntitySpiderQueen copy:decoys) if(!copy.isDead) {
            if(warn || queen.isEntityAlive()) dispel(copy); else copy.setDead();
        }
        decoys.clear();
        if(warn) portal((WorldServer)queen.world,queen.getPositionVector(),24);
    }

    static void dispel(EntitySpiderQueen decoy) {
        portal((WorldServer) decoy.world, decoy.getPositionVector(), 22);
        decoy.setDead();
    }

    private void shiftPlayers(WorldServer world, Cast active) {
        EntityPlayerMP a = active.target;
        EntityPlayerMP b = active.partner;
        if (!QueenGrapple.available(a) || teleportLocked(a) || !safeBody(world, a, active.mark, b == null)) return;
        if (b != null && (!queen.combatant(b) || !QueenGrapple.available(b) || teleportLocked(b)
                || !safeBody(world, b, active.partnerMark, false))) return;
        blink(world, a, active.mark);
        if (b != null) blink(world, b, active.partnerMark);
    }

    private void darkness(WorldServer world) {
        queen.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 2.1F, .38F);
        for (EntityPlayerMP player : queen.nearbyPlayers()) {
            player.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, lastPhase == 3 ? 108 : 85, 0, false, false));
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, player.posX, player.posY + .95, player.posZ,
                    28, 2, 1.4, 2, .065);
        }
    }

    boolean continueShadow(WorldServer world, @Nullable EntityPlayerMP target) {
        if (shadowsLeft <= 0 || target == null || !queen.combatant(target) || !queen.onGround || queen.squeezed()) {
            shadowsLeft = 0;
            return false;
        }
        Vec3d feet = target.getPositionVector();
        Vec3d ground = floor(world, feet);
        if (ground == null) return false;
        Vec3d origin = flank(world, queen, feet, shadowAngle, 7.1);
        shadowAngle += Math.PI * .69;
        if (origin == null && (queen.getDistanceSq(target) > 12 * 12 || !queen.canEntityBeSeen(target))) {
            shadowsLeft = 0;
            return false;
        }
        Cast hunt = new Cast(Move.SHADOW, target, world.getTotalWorldTime());
        hunt.mark = queen.boundedLanding(ground);
        if (!queen.validAttackPoint(hunt.mark)) return false;
        shadowsLeft--;
        hidden = true;
        queen.setInvisible(true);
        if (origin != null) {
            aura(world, queen.getPositionVector().addVector(0, 1.0, 0), 15);
            relocate(queen, origin);
        }
        begin(hunt);
        return true;
    }

    boolean personalWindow() { return cast != null; }

    void cancelWindup() {
        if (queen.variant() == QueenVariant.PLAGUE) GreenQueenNewAttacks.clear(queen);
        if (queen.variant() == QueenVariant.VOID) VoidQueenArena.clear(queen);
        clearAmbush(false);
        cast = null;
        shadowsLeft = 0;
        reveal();
    }

    private void reveal() {
        if (!hidden) return;
        hidden = false;
        queen.setInvisible(false);
    }

    void clear() {
        cancelWindup();
        areas.clear();
        infected.clear();
        epidemicUntil = 0;
        for (EntitySpiderQueen decoy : decoys) if (!decoy.isDead) decoy.setDead();
        decoys.clear();
        pattern = lastPhase = 0;
    }

    private void aura(WorldServer world, Vec3d point, int count) {
        EnumParticleTypes type;
        switch (queen.variant()) {
            case PLAGUE: type = EnumParticleTypes.SLIME; break;
            case VOID: VoidGuardianFx.emit(world,19,point.x,point.y,point.z,count,.64); return;
            default: type = EnumParticleTypes.SMOKE_LARGE; break;
        }
        world.spawnParticle(type, point.x, point.y, point.z, count, .64, .45, .64, .055);
    }

    private void ring(WorldServer world, Vec3d mark, double radius, int count) {
        int color = queen.variant().color;
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            if (queen.variant() == QueenVariant.VOID && radius == 2.5 && count == 12) {
                VoidGuardianFx.emit(world,19,mark.x + Math.cos(a)*radius,mark.y+.13,mark.z+Math.sin(a)*radius,1,.044);
                continue;
            }
            dust(world, mark.x + Math.cos(a) * radius, mark.y + .13, mark.z + Math.sin(a) * radius, color);
        }
    }

    private static void dust(WorldServer world, Vec3d at, int color) {
        dust(world, at.x, at.y, at.z, color);
    }

    private static void dust(WorldServer world, double x, double y, double z, int color) {
        world.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, 0,
                (color >> 16 & 255) / 255D, (color >> 8 & 255) / 255D, (color & 255) / 255D, 1);
    }

    static void tickBrood(EntityLiving spider, EntitySpiderQueen queen) {
        EntityLivingBase target = queen.getAttackTarget();
        if (target != null && !queen.combatant(target)) target = null;
        if (!spider.isSwingInProgress && !spider.isHandActive())
            spider.setAttackTarget(DungeonRetaliation.prefer(spider,target,e->true));
        target=spider.getAttackTarget();
        WorldServer world = (WorldServer) spider.world;
        int tick = spider.ticksExisted + spider.getEntityId();
        switch (queen.variant()) {
            case PLAGUE:
                if (tick % 9 == 0) world.spawnParticle(EnumParticleTypes.SLIME, spider.posX, spider.posY + .36,
                        spider.posZ, 3, .24, .15, .24, .025);
                break;
            case VOID:
                if (target != null && tick % 52 == 0 && spider.getDistanceSq(target) > 12) {
                    QueenVariantCombat combat = queen.variantCombat();
                    if (combat == null) break;
                    Vec3d next = combat.flank(world, spider, target.getPositionVector(), spider.getRNG().nextDouble() * Math.PI * 2, 2.7);
                    if (next != null) blink(world, spider, next);
                }
                break;
            case ABYSS:
                if (tick % 20 == 0) spider.addPotionEffect(new PotionEffect(MobEffects.INVISIBILITY, 24, 0, false, false));
                break;
            default: break;
        }
    }

    @Nullable
    private Vec3d flank(WorldServer world, EntityLivingBase actor, Vec3d center, double angle, double radius) {
        for (int i = 0; i < 10; i++) {
            double direction = angle + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 5;
            double distance = i < 6 ? radius : radius + 1.25;
            Vec3d point = floor(world, center.addVector(Math.cos(direction) * distance, 0, Math.sin(direction) * distance));
            if (point != null && (actor != queen || queen.getDistanceSq(point.x, point.y, point.z) >= 9)
                    && safeBody(world, actor, point, true)) return point;
        }
        return null;
    }

    @Nullable
    private Vec3d floor(WorldServer world, Vec3d point) {
        BlockPos at = new BlockPos(point);
        for (int y : FLOOR_OFFSETS) {
            BlockPos pos = at.up(y);
            Vec3d feet = new Vec3d(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            if (queen.validAttackPoint(feet) && world.isBlockLoaded(pos.up()) && ServantAi.safeGround(world, pos)
                    && !world.getBlockState(pos).getMaterial().blocksMovement()) return feet;
        }
        return null;
    }

    private boolean safeBody(WorldServer world, EntityLivingBase actor, Vec3d to, boolean empty) {
        BlockPos feet = new BlockPos(to);
        AxisAlignedBB body = actor.getEntityBoundingBox().offset(to.x - actor.posX, to.y - actor.posY, to.z - actor.posZ);
        return queen.validAttackBody(body, to)
                && world.isAreaLoaded(new BlockPos(body.minX, body.minY - 1, body.minZ), new BlockPos(body.maxX, body.maxY, body.maxZ))
                && ServantAi.safeGround(world, feet) && !world.getBlockState(feet).getMaterial().isLiquid()
                && !world.collidesWithAnyBlock(body) && (!empty || world.checkNoEntityCollision(body, actor));
    }

    private static void blink(WorldServer world, EntityLivingBase actor, Vec3d to) {
        boolean isVoid = actor instanceof EntitySpiderQueen && ((EntitySpiderQueen) actor).variant() == QueenVariant.VOID;
        if (isVoid) VoidGuardianFx.emit(world,19,actor.posX,actor.posY+.9,actor.posZ,17,.8);
        else portal(world, actor.getPositionVector(), 17);
        relocate(actor, to);
        if (isVoid) VoidGuardianFx.emit(world,19,to.x,to.y+.9,to.z,23,.8);
        else portal(world, to, 23);
        world.playSound(null, to.x, to.y, to.z, SoundEvents.ENTITY_ENDERMEN_TELEPORT, SoundCategory.HOSTILE, .95F, .74F);
    }

    private static void relocate(EntityLivingBase actor, Vec3d to) {
        if (actor instanceof EntityLiving) ((EntityLiving) actor).getNavigator().clearPath();
        actor.motionX = actor.motionY = actor.motionZ = 0;
        actor.fallDistance = 0;
        actor.setPositionAndUpdate(to.x, to.y, to.z);
        actor.velocityChanged = true;
    }

    private static void portal(WorldServer world, Vec3d point, int count) {
        world.spawnParticle(EnumParticleTypes.PORTAL, point.x, point.y + .9, point.z, count, .8, .75, .8, .19);
    }
}
