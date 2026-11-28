package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class CreeperSkills {
    static final NecroCraftConfig.CreeperSkills CONFIG = NecroCraftConfig.CREEPER_SKILLS;
    private static final String BLAST_DAMAGE = "necrocraft.creeper_blast";
    private static final CreeperMineSkill MINE = new CreeperMineSkill();
    private static final ImplosionSkill IMPLOSION = new ImplosionSkill();
    private static final CreeperSkill[] SKILLS = {new FalseHissSkill(), new CreeperFireworkSkill(),
            new RocketJumpSkill(), MINE, IMPLOSION};

    private CreeperSkills() {}

    static void command(EntityPlayerMP owner, int slot, boolean alternate) {
        if (slot < 0 || slot >= SKILLS.length || !owner.isEntityAlive() || owner.isSpectator()) return;
        CreeperSkill skill = SKILLS[slot];
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = progress == null ? 0 : skill.unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(ServantType.CREEPER, slot) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
            return;
        }
        EntityCreeper mine = skill == MINE ? find(owner, true) : null;
        EntityCreeper creeper = mine == null ? find(owner, false) : mine;
        if (creeper == null) {
            status(owner, "no_creeper");
            return;
        }
        if (skill == MINE && mine == null) {
            MINE.arm(owner, creeper);
        } else if (skill.activate(owner, creeper, rank, alternate)) {
            if (skill != MINE) ParrotSkills.record(owner, creeper, () ->
                    !busy(creeper) && skill.activate(owner, creeper, rank, alternate));
            progress.setSkillReadyAt(ServantType.CREEPER, slot, now + 20L * skill.cooldownSeconds());
        }
    }

    @Nullable
    private static EntityCreeper find(EntityPlayerMP owner, boolean armed) {
        double range = CONFIG.commandRange;
        EntityCreeper nearest = null;
        double nearestDistance = range * range;
        for (EntityLiving servant : Servants.servantsOf(owner)) {
            if (!(servant instanceof EntityCreeper)) continue;
            EntityCreeper creeper = (EntityCreeper) servant;
            double distance = creeper.getDistanceSq(owner);
            if (distance <= nearestDistance && (nearest == null || distance < nearestDistance)
                    && active(owner, creeper) && (armed ? CreeperMineSkill.armed(creeper) : !busy(creeper))) {
                nearest = creeper;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    static boolean active(EntityPlayerMP owner, EntityCreeper creeper) {
        return owner.isEntityAlive() && !owner.isSpectator() && creeper.isEntityAlive() && owner.world == creeper.world
                && owner.getUniqueID().equals(Servants.ownerOf(creeper)) && owner.world.getEntityByID(creeper.getEntityId()) == creeper
                && owner.getServer().getPlayerList().getPlayerByUUID(owner.getUniqueID()) == owner;
    }

    static boolean tick(EntityCreeper creeper, @Nullable EntityPlayerMP owner) {
        creeper.setCreeperState(-1);
        return MINE.tick(creeper, owner) || IMPLOSION.tick(creeper, owner) || RocketJumpSkill.jumping(creeper);
    }

    static boolean busy(EntityCreature servant) {
        return CreeperMineSkill.armed(servant) || ImplosionSkill.charging(servant) || RocketJumpSkill.jumping(servant);
    }

    static boolean hostile(EntityLivingBase target) {
        return target instanceof IMob && ServantAi.isAttackable(target);
    }

    static boolean isBlast(DamageSource source) { return BLAST_DAMAGE.equals(source.getDamageType()); }

    static Vec3d middle(EntityLivingBase target) { return target.getPositionVector().addVector(0, target.height * .55, 0); }

    static void blast(EntityCreature creeper, Vec3d center, double radius, float damage) {
        WorldServer world = (WorldServer) creeper.world;
        AxisAlignedBB area = new AxisAlignedBB(center.x, center.y, center.z, center.x, center.y, center.z).grow(radius);
        DamageSource source = new EntityDamageSource(BLAST_DAMAGE, creeper).setExplosion();
        for (EntityLivingBase target : world.getEntitiesWithinAABB(EntityLivingBase.class, area,
                mob -> hostile(mob) && center.squareDistanceTo(middle(mob)) <= radius * radius)) {
            if (world.rayTraceBlocks(center, middle(target), false, true, false) == null) {
                target.attackEntityFrom(source, damage);
            }
        }
        world.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0);
        creeper.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1.7F, .9F);
    }

    @SubscribeEvent
    public static void preventVanillaIgnition(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerMP) || !(event.getTarget() instanceof EntityCreeper)
                || Servants.ownerOf(event.getTarget()) == null || event.getItemStack().getItem() != Items.FLINT_AND_STEEL) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        status((EntityPlayerMP) event.getEntityPlayer(), "use_skills");
    }

    @SubscribeEvent
    public static void preventVanillaExplosion(ExplosionEvent.Start event) {
        EntityLivingBase source = event.getExplosion().getExplosivePlacedBy();
        if (source instanceof EntityCreeper && Servants.ownerOf(source) != null) event.setCanceled(true);
    }

    static void status(EntityPlayerMP owner, String key, Object... args) {
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.creeper_skill." + key, args), true);
    }

    static void clearSession() {
        CreeperControl.clearSession();
        CreeperMineSkill.clearSession();
        ImplosionSkill.clearSession();
        RocketJumpSkill.clearSession();
    }
}
