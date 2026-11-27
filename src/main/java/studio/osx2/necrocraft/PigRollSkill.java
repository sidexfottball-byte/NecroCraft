package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PigRollSkill implements PigSkill.Command {
    private static final String INVISIBLE_BEFORE_ROLL = "necrocraft.pig_roll_invisible";
    private static final Map<EntityCreature, Roll> ROLLS = new WeakHashMap<>();

    @Override
    public int slot() { return 2; }

    @Override
    public int cooldownSeconds() { return PigSkills.CONFIG.rollCooldown; }

    @SubscribeEvent
    public static void push(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof EntityPig) || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || event.getHand() != EnumHand.MAIN_HAND || !event.getEntityPlayer().isSneaking()
                || !event.getEntityPlayer().getUniqueID().equals(Servants.ownerOf(event.getTarget()))) return;
        Item held = event.getItemStack().getItem();
        if (held == Items.SADDLE || held == Items.CARROT_ON_A_STICK || held == Items.LEAD) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        PigSkills.push((EntityPlayerMP) event.getEntityPlayer(), (EntityPig) event.getTarget());
    }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityPig pig, int rank) {
        if (PigSkills.busy(pig) || pig.isBeingRidden() || pig.isRiding() || pig.getLeashed() || !pig.onGround) {
            PigSkills.status(owner, "roll_ground");
            return false;
        }
        NecroCraftConfig.PigSkills config = PigSkills.CONFIG;
        Vec3d facing = PigSkills.facing(owner);
        double distance = atRank(config.rollFirstRange, config.rollLastRange, rank);
        long duration = (long) Math.ceil(distance / config.rollSpeed) + 4;
        EntityPigRollVisual visual = new EntityPigRollVisual(pig.world);
        visual.prepare(pig, owner.rotationYaw, pig.world.getTotalWorldTime() + duration);
        if (!pig.world.spawnEntity(visual)) return false;
        pig.getEntityData().setBoolean(INVISIBLE_BEFORE_ROLL, pig.isInvisible());
        pig.setInvisible(true);
        pig.getNavigator().clearPath();
        pig.playSound(SoundEvents.ENTITY_PIG_AMBIENT, 1, .85F);
        ROLLS.put(pig, new Roll(facing, distance, config.rollSpeed, ParrotSkills.scale((float) config.rollKnockback), visual));
        return true;
    }

    boolean tick(EntityPig pig, EntityPlayerMP owner) {
        Roll roll = ROLLS.get(pig);
        if (roll == null) return false;
        if (owner == null || !PigSkills.available(owner, pig) || roll.remaining <= .001 || roll.visual.isDead
                || pig.isBeingRidden() || pig.isRiding() || pig.getLeashed()) {
            restoreOnJoin(pig);
            return false;
        }
        pig.getNavigator().clearPath();
        Vec3d start = pig.getPositionVector();
        AxisAlignedBB before = pig.getEntityBoundingBox();
        double step = Math.min(roll.remaining, roll.speed);
        pig.motionX = pig.motionZ = 0;
        pig.move(MoverType.SELF, roll.forward.x * step, -.08, roll.forward.z * step);
        double dx = pig.posX - start.x, dz = pig.posZ - start.z;
        if (dx * dx + dz * dz < .0001) {
            restoreOnJoin(pig);
            return false;
        }
        roll.remaining -= Math.sqrt(dx * dx + dz * dz);
        roll.visual.setPosition(pig.posX, pig.posY, pig.posZ);
        scatter(pig, roll, before.union(pig.getEntityBoundingBox()).grow(.22, .12, .22));
        ((WorldServer) pig.world).spawnParticle(EnumParticleTypes.CLOUD,
                pig.posX, pig.posY + .12, pig.posZ, 3, .21, .04, .21, .02);
        return true;
    }

    private static void scatter(EntityPig pig, Roll roll, AxisAlignedBB swept) {
        for (EntityLiving enemy : pig.world.getEntitiesWithinAABB(EntityLiving.class, swept,
                target -> ServantSkills.canControl(target) && !roll.hits.contains(target.getUniqueID()))) {
            if (!pig.getEntitySenses().canSee(enemy)) continue;
            roll.hits.add(enemy.getUniqueID());
            enemy.getNavigator().clearPath();
            enemy.knockBack(pig, roll.knockback, -roll.forward.x, -roll.forward.z);
        }
    }

    static boolean rolling(EntityCreature pig) { return ROLLS.containsKey(pig); }

    static void restoreOnJoin(EntityPig pig) {
        Roll roll = ROLLS.remove(pig);
        if (roll != null) roll.visual.setDead();
        NBTTagCompound data = pig.getEntityData();
        if (data.hasKey(INVISIBLE_BEFORE_ROLL)) {
            pig.setInvisible(data.getBoolean(INVISIBLE_BEFORE_ROLL));
            data.removeTag(INVISIBLE_BEFORE_ROLL);
        }
    }

    static void clearSession() { ROLLS.clear(); }

    private static final class Roll {
        final Vec3d forward;
        final double speed;
        final EntityPigRollVisual visual;
        final Set<UUID> hits = new HashSet<>();
        double remaining;

        final float knockback;

        Roll(Vec3d forward, double remaining, double speed, float knockback, EntityPigRollVisual visual) {
            this.knockback = knockback;
            this.forward = forward;
            this.remaining = remaining;
            this.speed = speed;
            this.visual = visual;
        }
    }
}
