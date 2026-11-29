package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Trial completion is persistent; in-flight arrows and countdowns belong to the current player session. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PersonalTrials {
    public static final int VOID_WIN = 1, AIM_DONE = 2, ENDURED = 4, ALL = 7;
    private static final int DIAMONDS = 3, LIMIT = 160;
    private PersonalTrials() {}

    static void mark(EntityPlayerMP p, int bit) {
        BestiaryProgress data = BestiaryProgress.get(p);
        if (data == null || (data.personalTrials & bit) != 0) return;
        data.personalTrials |= bit;
        BestiaryProgressNetwork.sendProgress(p);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hurt(LivingDamageEvent e) {
        if (!(e.getEntityLiving() instanceof EntityPlayerMP) || e.getAmount() <= 0) return;
        EntityPlayerMP p = (EntityPlayerMP) e.getEntityLiving();
        float before = p.getHealth(), after = before - e.getAmount();
        // A rescue from a later hit is allowed; this hit must already have been survivable.
        if (after > 0 && after <= 6 && e.getSource().getTrueSource() instanceof EntitySpiderQueen)
            ((EntitySpiderQueen) e.getSource().getTrueSource()).rememberEndurance(p);
        BestiaryProgress data = BestiaryProgress.get(p);
        if (data == null || data.upgradeRank(PlayerUpgrade.UNBROKEN) == 0 || e.getSource().canHarmInCreative()) return;
        long now = PersonalSkills.clock(p);
        if (now < data.resolveUntil) {
            e.setAmount(e.getAmount() * .65F);
        } else if (now >= data.resolveReady && before > 6 && after > 0 && after <= 6) {
            data.resolveUntil = now + 60;
            data.resolveReady = now + 1800;
            p.getServerWorld().spawnParticle(EnumParticleTypes.SPELL_INSTANT, p.posX, p.posY + .85, p.posZ, 22, .35, .66, .35, .03);
            tell(p, "resolve");
        }
    }

    static void action(EntityPlayerMP p, boolean offer) {
        BestiaryProgress data = BestiaryProgress.get(p);
        if (data == null || !p.isEntityAlive() || p.isSpectator() || p.isCreative() || (data.personalTrials & VOID_WIN) == 0
                || (PersonalSkills.unlocked(data) & PersonalSkill.KNIFE.bit()) != 0) return;
        WorldServer w = p.getServerWorld();
        QueenDungeons.Site site = null;
        for (QueenDungeons.Site candidate : QueenDungeons.sites(w)) {
            if (candidate.variant == QueenVariant.VOID && candidate.defeated
                    && (offer ? candidate.bounds.contains(p.getPositionVector()) && p.getDistanceSqToCenter(candidate.rematch) <= 36
                    : candidate.arena.contains(p.getPositionVector()))) { site = candidate; break; }
        }
        if (site == null) { tell(p, offer ? "altar" : "arena"); return; }
        if (offer) {
            if ((data.personalTrials & AIM_DONE) == 0) return;
            int available = 0;
            for (ItemStack stack : p.inventory.mainInventory) if (stack.getItem() == Items.DIAMOND) available += stack.getCount();
            if (available < DIAMONDS) { tell(p, "diamonds"); return; }
            int remaining = DIAMONDS;
            for (ItemStack stack : p.inventory.mainInventory) if (stack.getItem() == Items.DIAMOND && remaining > 0) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
            p.inventory.markDirty();
            p.inventoryContainer.detectAndSendChanges();
            PersonalSkills.unlock(p, PersonalSkill.KNIFE);
            return;
        }
        if ((data.personalTrials & AIM_DONE) != 0 || data.aimTrial != null) return;
        Vec3d forward = new Vec3d(p.getLookVec().x, 0, p.getLookVec().z).normalize();
        if (forward.lengthSquared() < .5) forward = Vec3d.fromPitchYaw(0, p.rotationYaw);
        Vec3d sideways = new Vec3d(-forward.z, 0, forward.x);
        Vec3d[] targets = new Vec3d[3];
        for (int i = 0; i < targets.length; i++) {
            Vec3d point = p.getPositionEyes(1).add(forward.scale(6.0)).add(sideways.scale((i - 1) * 2.2))
                    .addVector(0, i == 1 ? .7 : -.15, 0);
            if (!site.arena.shrink(.6).contains(point) || w.collidesWithAnyBlock(box(point))
                    || w.rayTraceBlocks(p.getPositionEyes(1), point) != null) { tell(p, "space"); return; }
            targets[i] = point;
        }
        data.aimTrial = new Aim(w, site, targets, w.getTotalWorldTime() + 40);
        tell(p, "prepare");
    }

    @SubscribeEvent public static void arrow(EntityJoinWorldEvent e) {
        if (!(e.getEntity() instanceof EntityTippedArrow)) return;
        EntityTippedArrow arrow = (EntityTippedArrow) e.getEntity();
        if (!(arrow.shootingEntity instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) arrow.shootingEntity;
        if (p.getActiveItemStack().getItem() != Items.BOW) return;
        BestiaryProgress data = BestiaryProgress.get(p);
        Aim trial = data == null ? null : data.aimTrial;
        if (trial != null && trial.world == e.getWorld() && trial.arrows.size() < 32 && arrow.ticksExisted == 0) {
            long now = trial.world.getTotalWorldTime();
            if (now >= trial.start && now < trial.start + LIMIT) trial.arrows.add(arrow);
        }
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.player;
        BestiaryProgress data = BestiaryProgress.get(p);
        Aim trial = data == null ? null : data.aimTrial;
        if (trial == null) return;
        long now = trial.world.getTotalWorldTime();
        if (!p.isEntityAlive() || p.isSpectator() || p.isCreative() || p.world != trial.world || !trial.site.defeated
                || !trial.site.arena.contains(p.getPositionVector()) || now >= trial.start + LIMIT) {
            data.aimTrial = null;
            tell(p, "retry");
            return;
        }
        for (EntityTippedArrow arrow : trial.arrows) {
            if (arrow.ticksExisted == 0 || arrow.isDead) continue;
            Vec3d from = new Vec3d(arrow.prevPosX, arrow.prevPosY, arrow.prevPosZ), to = arrow.getPositionVector();
            if (from.squareDistanceTo(to) < .0001) continue;
            net.minecraft.util.math.RayTraceResult wall = trial.world.rayTraceBlocks(from, to);
            if (wall != null) to = wall.hitVec;
            int best = -1;
            double distance = Double.POSITIVE_INFINITY;
            for (int i = 0; i < trial.targets.length; i++) {
                if ((trial.hit & (1 << i)) != 0) continue;
                net.minecraft.util.math.RayTraceResult hit = box(trial.targets[i]).calculateIntercept(from, to);
                if (hit != null && from.squareDistanceTo(hit.hitVec) < distance) {
                    distance = from.squareDistanceTo(hit.hitVec);
                    best = i;
                }
            }
            if (best >= 0) {
                arrow.setDead();
                trial.hit |= 1 << best;
                Vec3d v = trial.targets[best];
                trial.world.spawnParticle(EnumParticleTypes.SPELL_INSTANT, v.x, v.y, v.z, 18, .25, .25, .25, .04);
                if (trial.hit == 7) {
                    data.aimTrial = null;
                    mark(p, AIM_DONE);
                    tell(p, "solved");
                    return;
                }
            }
        }
        trial.arrows.removeIf(a -> a.isDead || a.ticksExisted > LIMIT);
        if (now >= trial.start && (now - trial.start) % 5 == 0) {
            if ((now - trial.start) % 20 == 0) tell(p, "clock", Integer.bitCount(trial.hit), (trial.start + LIMIT - now + 19) / 20);
            for (int i = 0; i < 3; i++) if ((trial.hit & (1 << i)) == 0) {
                Vec3d v = trial.targets[i];
                for (int j = 0; j < 12; j++) {
                    double a = j * Math.PI / 6;
                    Vec3d at = v.addVector(.36 * Math.cos(a) * trial.side.x, .36 * Math.sin(a), .36 * Math.cos(a) * trial.side.z);
                    trial.world.spawnParticle(p, EnumParticleTypes.REDSTONE, false, at.x, at.y, at.z, 0, .75, .30, .98, 1);
                }
                trial.world.spawnParticle(p, EnumParticleTypes.END_ROD, false, v.x, v.y, v.z, 1, 0, 0, 0, 0);
            }
        }
    }

    private static AxisAlignedBB box(Vec3d v) { return new AxisAlignedBB(v.x-.38, v.y-.38, v.z-.38, v.x+.38, v.y+.38, v.z+.38); }
    static void tell(EntityPlayerMP p, String key, Object... args) {
        p.sendStatusMessage(new TextComponentTranslation("necrocraft.trial." + key, args), true);
    }

    static final class Aim {
        final WorldServer world;
        final QueenDungeons.Site site;
        final Vec3d[] targets;
        final Vec3d side;
        final long start;
        final List<EntityTippedArrow> arrows = new ArrayList<>();
        int hit;
        Aim(WorldServer world, QueenDungeons.Site site, Vec3d[] targets, long start) {
            this.world = world;
            this.site = site;
            this.targets = targets;
            this.side = targets[2].subtract(targets[0]).normalize();
            this.start = start;
        }
    }
}
