package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class MudBathSkill implements PigSkill.Command {
    private static final UUID SLOW = UUID.fromString("6f3f6f2a-eaf7-4f2d-b188-3ec231a5ee35");
    private static final Map<WorldServer, Mud> WORLDS = new IdentityHashMap<>();

    @Override
    public int slot() { return 1; }

    @Override
    public int cooldownSeconds() { return PigSkills.CONFIG.mudCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityPig pig, int rank) {
        WorldServer world = owner.getServerWorld();
        BlockPos floor = new BlockPos(pig.posX, pig.posY - .1, pig.posZ);
        if (!pig.onGround || !world.isBlockLoaded(floor)
                || world.getBlockState(floor).getCollisionBoundingBox(world, floor) == null) {
            PigSkills.status(owner, "mud_ground");
            return false;
        }
        NecroCraftConfig.PigSkills config = PigSkills.CONFIG;
        long duration = ServantSkills.durationTicks(config.mudFirstSeconds, config.mudLastSeconds, rank);
        Puddle puddle = new Puddle(pig.getPositionVector(), world.getTotalWorldTime() + duration, ParrotSkills.scale((double) config.mudRadius));
        WORLDS.computeIfAbsent(world, ignored -> new Mud()).puddles.add(puddle);
        puddle.draw(world);
        pig.playSound(SoundEvents.ENTITY_GENERIC_SPLASH, 1, .8F);
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
        WorldServer world = (WorldServer) event.world;
        Mud mud = WORLDS.get(world);
        if (mud == null) return;
        Set<EntityLiving> inside = Collections.newSetFromMap(new IdentityHashMap<>());
        long now = world.getTotalWorldTime();
        Iterator<Puddle> puddles = mud.puddles.iterator();
        while (puddles.hasNext()) {
            Puddle puddle = puddles.next();
            if (now >= puddle.until || !world.isBlockLoaded(new BlockPos(puddle.center))) {
                puddles.remove();
                continue;
            }
            if (now % 8 == 0) puddle.draw(world);
            inside.addAll(world.getEntitiesWithinAABB(EntityLiving.class, puddle.bounds, enemy ->
                    enemy.onGround && ServantSkills.canControl(enemy) && puddle.contains(enemy)));
        }
        for (EntityLiving enemy : mud.affected) if (!inside.contains(enemy)) setSlow(enemy, false);
        for (EntityLiving enemy : inside) setSlow(enemy, true);
        mud.affected = inside;
        if (mud.puddles.isEmpty()) WORLDS.remove(world);
    }

    private static void setSlow(EntityLiving enemy, boolean active) {
        IAttributeInstance speed = enemy.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if (speed == null) return;
        AttributeModifier current = speed.getModifier(SLOW);
        double amount = -PigSkills.CONFIG.mudSlowness;
        if (current != null && (!active || current.getAmount() != amount)) {
            speed.removeModifier(current);
            current = null;
        }
        if (active && current == null) speed.applyModifier(new AttributeModifier(SLOW, "NecroCraft mud", amount, 2).setSaved(false));
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) {
            Mud mud = WORLDS.remove(event.getWorld());
            if (mud != null) mud.affected.forEach(enemy -> setSlow(enemy, false));
        }
    }

    static void clearSession() {
        WORLDS.values().forEach(mud -> mud.affected.forEach(enemy -> setSlow(enemy, false)));
        WORLDS.clear();
    }

    private static final class Mud {
        final List<Puddle> puddles = new ArrayList<>();
        Set<EntityLiving> affected = Collections.newSetFromMap(new IdentityHashMap<>());
    }

    private static final class Puddle {
        final Vec3d center;
        final long until;
        final double radius;
        final AxisAlignedBB bounds;

        Puddle(Vec3d center, long until, double radius) {
            this.center = center;
            this.until = until;
            this.radius = radius;
            bounds = new AxisAlignedBB(center.x - radius, center.y - .85, center.z - radius,
                    center.x + radius, center.y + 1.1, center.z + radius);
        }

        boolean contains(EntityLiving enemy) {
            double dx = enemy.posX - center.x;
            double dz = enemy.posZ - center.z;
            return Math.abs(enemy.posY - center.y) <= .85 && dx * dx + dz * dz <= radius * radius;
        }

        void draw(WorldServer world) {
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 12;
                double r = i % 2 == 0 ? radius : radius * .55;
                world.spawnParticle(EnumParticleTypes.BLOCK_DUST, center.x + Math.cos(angle) * r, center.y + .12,
                        center.z + Math.sin(angle) * r, 2, .18, .02, .18, .01,
                        Block.getStateId(Blocks.DIRT.getDefaultState()));
            }
        }
    }
}
