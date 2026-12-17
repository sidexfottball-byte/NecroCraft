package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import static studio.osx2.necrocraft.NecromancerCrownPlan.DECK;

/** Adds a distinct exchange to the actual roof duel. Never associated with floor sentinels, a shadow or a preview. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NecromancerCrownSoul {
    private static final String TAG = "necrocraft.crown_lamp_pair";
    private static final String SLOT = "necrocraft.crown_lamp_slot";
    private static final int CALLING = 1, WARD = 2, CLEAR = 3;
    private static final int FIRST = 30, SECOND = 52, THIRD = 74, LINK_AT = 10, CAST_LAMPS = 30;
    private static final int[] COVER_Z = {-3, -2, 2, 3};
    private static final int[] PAD_X = {11, 12, 10, 13, 9, 14, 8, 15, 7};
    private static final int[] PAD_Z = {4, 5, 3};
    private static final double REACH = 12.5;
    private static final float SUMMON_HEALTH = .53F;

    private UUID drainTarget;
    private int priorCrownMoves;
    private long drainAgain;
    // Not persisted: all the relevant chunks must be loaded together for this many ticks
    // before recovering from a truly missing entity. Actual deaths persist immediately.
    private final int[] absent = new int[2];

    static boolean duel(@Nullable NecromancerTower.Tower tower) {
        return tower != null && tower.sky() && tower.crownStage == NecromancerCrown.DUEL && !tower.bossDead;
    }

    static boolean guarded(NecromancerTower.Tower tower) {
        int state = tower.crownSoul.getInteger("Pair");
        return state == CALLING || state == WARD;
    }

    static float damageCap(NecromancerTower.Tower tower, EntityNecromancer boss, float incoming) {
        if (tower.crownSoul.getInteger("Pair") != 0) return incoming;
        // Don't skip the once-per-roof encounter with a single burst. An old mid-duel save
        // beneath the new threshold remains at its actual health, never gets healed.
        return Math.min(incoming, Math.max(0, boss.getHealth() - boss.getMaxHealth() * SUMMON_HEALTH));
    }

    void noteOriginalMove() { priorCrownMoves++; }

    void prepare(WorldServer w, NecromancerTower.Tower tower, @Nullable EntityPlayer target) {
        if (target == null || target.isCreative() || target.isSpectator()) return;
        NBTTagCompound state = tower.crownSoul;
        if (state.getInteger("Pair") == 0) {
            int age = state.getInteger("DuelTicks");
            if (age <= 380) {
                state.setInteger("DuelTicks", age + 1);
                if (age % 20 == 0) dirty(w);
            }
        }
        // Retrofit the empty roof of an old unfinished duel without erasing any existing block.
        // On new runs each cover has two full-width columns and is clear of the stair, boss and reward.
        if (w.getTotalWorldTime() % 10 == 0 && !state.getBoolean("Cover")) {
            for (int z : COVER_Z) for (int y = 0; y < 3; y++) {
                BlockPos p = roof(tower, 6, z).up(y);
                if (!w.isBlockLoaded(p) || w.isAirBlock(p)
                        && !w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(p)).isEmpty()) return;
            }
            for (int z : COVER_Z) for (int y = 0; y < 3; y++) {
                BlockPos p = roof(tower, 6, z).up(y);
                IBlockState material = y == 1 ? NecromancerStep.anchored() : Blocks.NETHER_BRICK.getDefaultState();
                if (w.isAirBlock(p)) w.setBlockState(p, material, 3);
            }
            state.setBoolean("Cover", true);
            dirty(w);
        }
    }

    boolean shouldCall(NecromancerTower.Tower tower, WorldServer w, EntityNecromancer boss, EntityPlayer target) {
        return !target.isCreative() && !target.isSpectator() && w.getDifficulty() != EnumDifficulty.PEACEFUL
                && tower.crownSoul.getInteger("Pair") == 0
                && (tower.crownSoul.getInteger("DuelTicks") >= 360
                    || boss.getHealth() <= boss.getMaxHealth() * SUMMON_HEALTH + .024F);
    }

    void call(WorldServer w, NecromancerTower.Tower tower, EntityNecromancer boss) {
        NBTTagCompound state = tower.crownSoul;
        state.setInteger("Pair", CALLING);
        state.setLong("CallAt", w.getTotalWorldTime());
        dirty(w);
        startCall(w, tower, boss);
    }

    private static void startCall(WorldServer w, NecromancerTower.Tower tower, EntityNecromancer boss) {
        boss.setCrownLampWard(2);
        boss.play(EntityNecromancer.CROWN_CALL);
        tell(w, tower, "lamp_call");
        sfx(w, boss.getPositionVector(), "crown_lamp_call", 1.05F, 1F);
        for (int slot = 0; slot < 2; slot++) {
            BlockPos p = findPad(w, tower, slot, null);
            if (p != null) {
                tower.crownSoul.setLong("Pad" + slot, p.toLong());
                glyph(w,p,NecromancerFx.CROWN_LAMP_TELL,CAST_LAMPS,.84F);
            }
        }
        dirty(w);
    }

    /** Returns true to keep original attacks (including Soul Drain) out while the pair is up. */
    boolean hold(WorldServer w, NecromancerTower.Tower tower, EntityNecromancer boss, @Nullable EntityPlayer target) {
        NBTTagCompound state = tower.crownSoul;
        if (!guarded(tower)) return false;
        long now = w.getTotalWorldTime();
        if (state.getInteger("Pair") == CALLING) {
            if (target == null || target.isSpectator() || target.isCreative()) {
                // A paused or rejoined call gets its full warning; it is still the same once-per-roof encounter.
                if (boss.pose() == EntityNecromancer.CROWN_CALL) boss.play(EntityNecromancer.IDLE);
                state.setLong("CallAt", now);
                return true;
            }
            if (boss.pose() != EntityNecromancer.CROWN_CALL) {
                startCall(w,tower,boss);
                return true;
            }
            int callAge = Math.round(boss.poseSeconds(0) * 20F);
            if (callAge == CAST_LAMPS || callAge > CAST_LAMPS && now % 5 == 0) {
                if (spawnPair(w,tower,target)) { state.setInteger("Pair",WARD); dirty(w); }
                // Arena protected by other mods, or every alternate nascent pad deliberately sealed:
                // never trap a legitimate win behind entities which the server will not allow to spawn.
                else if (now - state.getLong("CallAt") >= 185) finish(w,tower,boss,true);
                return true;
            }
            return true;
        }

        int down = state.getInteger("Down") & 3;
        boolean loaded = roofLoaded(w,tower);
        for (int slot = 0; slot < 2; slot++) {
            int bit = 1 << slot;
            if ((down & bit) != 0) continue;
            Entity entity = state.hasUniqueId("Lamp" + slot) ? w.getEntityFromUuid(state.getUniqueId("Lamp" + slot)) : null;
            if (!ours(tower,entity,slot) && loaded) {
                EntitySealLamp survivor = liveLamp(w,tower,slot);
                if (survivor != null) {
                    entity = survivor;
                    state.setUniqueId("Lamp" + slot, survivor.getUniqueID());
                    dirty(w);
                }
            }
            if (ours(tower,entity,slot)) {
                absent[slot] = 0;
                if (!entity.isEntityAlive()) down |= bit;
            } else if (loaded && (++absent[slot] >= 100 || w.getDifficulty() == EnumDifficulty.PEACEFUL)) {
                // A command/peaceful change/third-party removal erases the mob without a death event.
                // Do not create a replacement (particularly not while a saved entity loads in another chunk).
                down |= bit;
            } else if (!loaded) absent[slot] = 0;
        }
        if (down != state.getInteger("Down")) {
            state.setInteger("Down",down);
            dirty(w);
            if (down != 3) tell(w,tower,"lamp_left");
        }
        boss.setCrownLampWard(2 - Integer.bitCount(down));
        if (down == 3) finish(w,tower,boss,false);
        return true;
    }

    private static boolean spawnPair(WorldServer w, NecromancerTower.Tower tower, EntityPlayer target) {
        if (!roofLoaded(w,tower) || w.getDifficulty() == EnumDifficulty.PEACEFUL) return false;
        NBTTagCompound state = tower.crownSoul;
        EntitySealLamp[] wards = new EntitySealLamp[2];
        List<EntitySealLamp> made = new ArrayList<>();
        for (int slot = 0; slot < 2; slot++) {
            EntitySealLamp prior = liveLamp(w,tower,slot);
            if (prior != null) { wards[slot] = prior; continue; }
            BlockPos p = state.hasKey("Pad" + slot,4) ? BlockPos.fromLong(state.getLong("Pad" + slot)) : null;
            if (p == null || !safePad(w,p,null)) p = findPad(w,tower,slot,null);
            if (p == null) { for (EntitySealLamp orphan : made) orphan.setDead(); return false; }
            EntitySealLamp lamp = new EntitySealLamp(w);
            lamp.enablePersistence();
            lamp.getEntityData().setLong(TAG,tower.base.toLong());
            lamp.getEntityData().setInteger(SLOT,slot);
            lamp.setLocationAndAngles(p.getX()+.5,p.getY(),p.getZ()+.5,tower.facing.getHorizontalAngle(),0);
            if (!w.spawnEntity(lamp)) { for (EntitySealLamp orphan : made) orphan.setDead(); return false; }
            lamp.setAttackTarget(target);
            state.setLong("Pad" + slot,p.toLong());
            wards[slot] = lamp;
            made.add(lamp);
        }
        for (int slot = 0; slot < 2; slot++)
            state.setUniqueId("Lamp" + slot,wards[slot].getUniqueID());
        for (EntitySealLamp lamp : made) glyph(w,lamp.getPosition(),NecromancerFx.CROWN_LAMP_RISE,23,1.02F);
        dirty(w);
        return true;
    }

    private static void finish(WorldServer w, NecromancerTower.Tower tower, EntityNecromancer boss, boolean obstructed) {
        tower.crownSoul.setInteger("Pair",CLEAR);
        boss.setCrownLampWard(0);
        if (!obstructed) {
            sfx(w,boss.getPositionVector(),"crown_lamp_break",1.14F,.98F);
            glyph(w,boss.getPosition(),NecromancerFx.CROWN_LAMP_FALL,23,1.30F);
            tell(w,tower,"lamp_down");
        } else {
            // Clean up any orphan left by a partial crash-save outside of the normal atomic spawn.
            cleanup(w,tower);
            tell(w,tower,"lamp_obstructed");
        }
        dirty(w);
    }

    private static void cleanup(WorldServer w, NecromancerTower.Tower t) {
        for (EntitySealLamp e : w.getEntitiesWithinAABB(EntitySealLamp.class,roofArea(t), l -> ours(t,l,0) || ours(t,l,1))) e.setDead();
    }

    static void bossFinished(WorldServer w, @Nullable NecromancerTower.Tower t) {
        if (t != null && t.sky() && guarded(t)) {
            t.crownSoul.setInteger("Pair",CLEAR);
            cleanup(w,t);
            dirty(w);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void lampDied(LivingDeathEvent event) {
        if (!(event.getEntityLiving() instanceof EntitySealLamp) || event.isCanceled()) return;
        EntitySealLamp lamp = (EntitySealLamp) event.getEntityLiving();
        if (!bound(lamp) || !(lamp.world instanceof WorldServer)) return;
        WorldServer w = (WorldServer) lamp.world;
        NecromancerTower.Tower tower = owner(w,lamp);
        int slot = lamp.getEntityData().getInteger(SLOT);
        if (!duel(tower) || tower.crownSoul.getInteger("Pair") != WARD || !ours(tower,lamp,slot)
                || !lamp.getUniqueID().equals(tower.crownSoul.getUniqueId("Lamp" + slot))) return;
        int down = tower.crownSoul.getInteger("Down") | (1 << slot);
        tower.crownSoul.setInteger("Down",down);
        if (down != 3) tell(w,tower,"lamp_left");
        dirty(w);
    }

    static boolean bound(EntitySealLamp lamp) {
        return lamp.getEntityData().hasKey(TAG,4) && Servants.ownerOf(lamp) == null;
    }

    static java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> retaliationRoom(EntitySealLamp lamp) {
        if (!bound(lamp)) return null;
        return actor -> {
            if (!(lamp.world instanceof WorldServer) || actor.world!=lamp.world
                    || (actor!=lamp && !NecromancerTower.outsideTowerRoster(actor))) return false;
            NecromancerTower.Tower t=owner((WorldServer)lamp.world,lamp);
            return duel(t) && guarded(t) && NecromancerCrown.upstairs(t,actor.getPositionVector(),0);
        };
    }

    /** Roof-only stance. The entity and its locked straight beam are otherwise the original Lampada. */
    static boolean placeLamp(EntitySealLamp lamp) {
        if (!bound(lamp)) return true;
        if (!(lamp.world instanceof WorldServer)) return false;
        WorldServer w = (WorldServer) lamp.world;
        NecromancerTower.Tower t = owner(w,lamp);
        int slot = lamp.getEntityData().getInteger(SLOT);
        if (!duel(t) || !guarded(t) || (t.crownSoul.getInteger("Down") & 1 << slot) != 0) {
            lamp.setDead();
            return false;
        }
        NBTTagCompound state = t.crownSoul;
        if (state.getInteger("Pair") == WARD && state.hasUniqueId("Lamp" + slot)
                && !state.getUniqueId("Lamp" + slot).equals(lamp.getUniqueID())) { lamp.setDead(); return false; }
        BlockPos pad = BlockPos.fromLong(state.getLong("Pad" + slot));
        if (!NecromancerCrown.upstairs(t,centre(pad), .80)) return false;
        if (lamp.getDistanceSq(pad.getX()+.5,pad.getY(),pad.getZ()+.5) > .035) {
            if (!safePad(w,pad,lamp)) {
                BlockPos alternative = findPad(w,t,slot,lamp);
                if (alternative == null) {
                    if (roofLoaded(w,t) && !NecromancerCrown.upstairs(t,lamp.getPositionVector(),.0)) lamp.setDead();
                    return false;
                }
                pad = alternative;
                state.setLong("Pad" + slot,pad.toLong());
                dirty(w);
            }
            lamp.setPositionAndUpdate(pad.getX()+.5,pad.getY(),pad.getZ()+.5);
            lamp.motionY = 0;
        }
        EntityPlayer closest = null;
        double score = Double.POSITIVE_INFINITY;
        for (EntityPlayer p : w.playerEntities) if (eligible(t,p)) {
            double cost = lamp.getDistanceSq(p) + (lamp.canEntityBeSeen(p) ? 0 : 240);
            if (cost < score) { closest = p; score = cost; }
        }
        if (lamp.actionTick()==0) lamp.setAttackTarget(closest);
        return true;
    }

    @Nullable EntityPlayer nearestFighter(WorldServer w, NecromancerTower.Tower t, EntityNecromancer boss) {
        EntityPlayer best = null;
        double distance = 30 * 30;
        for (EntityPlayer p : w.playerEntities) if (eligible(t,p) && p.getDistanceSq(boss) < distance) {
            distance = p.getDistanceSq(boss); best = p;
        }
        return best;
    }

    boolean canDrain(WorldServer w, NecromancerTower.Tower t, EntityNecromancer boss, EntityPlayer target, long now) {
        if (guarded(t) || priorCrownMoves < 1 || now < drainAgain || !eligible(t,target)) return false;
        return target.getDistanceSq(boss) <= REACH * REACH && lineClear(w,boss,target);
    }

    void startDrain(WorldServer w, EntityNecromancer boss, EntityPlayer target, long now) {
        drainTarget = target.getUniqueID();
        drainAgain = now + 288;
        boss.setCrownSoulTarget(target.getEntityId());
        boss.setCrownSoulPulse(0);
        boss.play(EntityNecromancer.CROWN_DRAIN);
        target.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.soul_drain_tell"),true);
        sfx(w,boss.getPositionVector(),"soul_drain_charge",1.2F,1F);
    }

    /** Only the original locked player can be drained. A real block or directional shield snaps the link immediately. */
    boolean drain(WorldServer w, NecromancerTower.Tower t, EntityNecromancer boss, long age) {
        EntityPlayer p = drainTarget == null ? null : w.getPlayerEntityByUUID(drainTarget);
        if (eligible(t,p) && age < LINK_AT) return true;
        if (p == null || !eligible(t,p) || p.getDistanceSq(boss) > REACH * REACH
                || !lineClear(w,boss,p) || shield(boss,p)) {
            if (boss.crownSoulTarget() >= 0) {
                boolean blocked = p != null && eligible(t,p) && shield(boss,p);
                if (p != null) p.sendStatusMessage(new TextComponentTranslation(blocked
                        ? "necrocraft.tower.soul_drain_shield" : "necrocraft.tower.soul_drain_broken"),true);
                sfx(w,boss.getPositionVector(),"soul_drain_break",.98F,1F);
            }
            clearDrain(boss);
            return false;
        }
        if (age == FIRST || age == SECOND || age == THIRD) {
            // A supernatural channel bypasses ordinary metal armor, not absorption or Forge's other hooks.
            // No movement control, poison or lingering damage follows any of the three strikes.
            double vx = p.motionX, vy = p.motionY, vz = p.motionZ;
            if (p.attackEntityFrom(DamageSource.causeMobDamage(boss).setMagicDamage().setDamageBypassesArmor(),2F)) {
                p.motionX = vx; p.motionY = vy; p.motionZ = vz;
                boss.setCrownSoulPulse((int) w.getTotalWorldTime());
                sfx(w,p.getPositionVector(),"soul_drain_pulse",1.02F,age == FIRST ? .96F : age == SECOND ? 1.07F : 1.18F);
            }
        }
        return true;
    }

    void clearDrain(EntityNecromancer boss) {
        drainTarget = null;
        boss.setCrownSoulTarget(-1);
    }

    @Nullable EntityPlayer drainingPlayer(World w) { return drainTarget == null ? null : w.getPlayerEntityByUUID(drainTarget); }

    private static boolean shield(EntityNecromancer boss, EntityPlayer p) {
        if (!p.isActiveItemStackBlocking()) return false;
        Vec3d incoming = boss.getPositionVector().subtract(p.getPositionVector());
        if (incoming.lengthSquared() < .001) return false;
        Vec3d look = p.getLook(1);
        return look.x * incoming.x + look.z * incoming.z > .0001;
    }

    private static boolean lineClear(WorldServer w, EntityNecromancer boss, EntityPlayer p) {
        Vec3d from = boss.getPositionVector().addVector(0,1.71,0);
        Vec3d to = p.getPositionVector().addVector(0,p.getEyeHeight()*.73,0);
        RayTraceResult ray = w.rayTraceBlocks(from,to,false,true,false);
        return ray == null || ray.typeOfHit != RayTraceResult.Type.BLOCK;
    }

    private static boolean eligible(NecromancerTower.Tower t, @Nullable EntityPlayer p) {
        return p != null && p.isEntityAlive() && !p.isCreative() && !p.isSpectator()
                && NecromancerCrown.upstairs(t,p.getPositionVector(),.0);
    }

    @Nullable private static NecromancerTower.Tower owner(WorldServer w, EntitySealLamp e) {
        return NecromancerTower.get(w).at(BlockPos.fromLong(e.getEntityData().getLong(TAG)));
    }

    private static boolean ours(NecromancerTower.Tower t, @Nullable Entity e, int slot) {
        return e instanceof EntitySealLamp && slot >= 0 && slot < 2 && bound((EntitySealLamp)e)
                && t.base.toLong() == e.getEntityData().getLong(TAG) && slot == e.getEntityData().getInteger(SLOT);
    }

    @Nullable private static EntitySealLamp liveLamp(WorldServer w, NecromancerTower.Tower t, int slot) {
        List<EntitySealLamp> found = w.getEntitiesWithinAABB(EntitySealLamp.class,roofArea(t),
                e -> e.isEntityAlive() && ours(t,e,slot));
        return found.isEmpty() ? null : found.get(0);
    }

    private static AxisAlignedBB roofArea(NecromancerTower.Tower t) {
        return new AxisAlignedBB(NecromancerCrown.home(t)).grow(13,5,14);
    }

    private static boolean roofLoaded(WorldServer w, NecromancerTower.Tower t) {
        // Only the two supply sides and their reachable area, not unused void ring chunks.
        BlockPos home = NecromancerCrown.home(t);
        return w.isAreaLoaded(home.add(-10,0,-10),home.add(10,4,10),true);
    }

    private static BlockPos roof(NecromancerTower.Tower t, int x, int z) {
        return NecromancerCrown.pad(t,x,DECK+1,z);
    }

    @Nullable private static BlockPos findPad(WorldServer w, NecromancerTower.Tower t, int slot, @Nullable Entity except) {
        for (int z : PAD_Z) for (int x : PAD_X) {
            BlockPos p = roof(t,x,slot == 0 ? z : -z);
            if (NecromancerCrown.upstairs(t,centre(p),1.25) && safePad(w,p,except)) return p;
        }
        return null;
    }

    private static boolean safePad(WorldServer w, BlockPos p, @Nullable Entity except) {
        return w.isBlockLoaded(p) && w.getBlockState(p.down()).isSideSolid(w,p.down(),EnumFacing.UP)
                && w.isAirBlock(p) && w.isAirBlock(p.up())
                && w.getEntitiesWithinAABB(EntityLivingBase.class,new AxisAlignedBB(p).expand(0,1,0),e -> e != except).isEmpty();
    }

    private static Vec3d centre(BlockPos p) { return new Vec3d(p.getX()+.5,p.getY(),p.getZ()+.5); }

    private static void glyph(WorldServer w, BlockPos p, int kind, int life, float size) {
        NecromancerFx.emit(w,kind,p.getX()+.5,p.getY()+.035,p.getZ()+.5,0,size,life);
    }
    private static void sfx(WorldServer w, Vec3d p, String id, float v, float pitch) {
        NecromancerSounds.play(w,p.x,p.y,p.z,id,v,pitch);
    }
    private static void tell(WorldServer w, NecromancerTower.Tower t, String key) {
        for (EntityPlayer p : w.playerEntities) if (eligible(t,p))
            p.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.soul_" + key),true);
    }
    private static void dirty(WorldServer w) { NecromancerTower.get(w).markDirty(); }
}
