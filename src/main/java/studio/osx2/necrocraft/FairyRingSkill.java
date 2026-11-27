package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;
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
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class FairyRingSkill implements MooshroomSkill {
    private static final Map<WorldServer, List<Ring>> RINGS = new IdentityHashMap<>();

    @Override
    public int slot() { return 4; }

    @Override
    public int cooldownSeconds() { return MooshroomSkills.CONFIG.ringCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityMooshroom cow, int rank) {
        NecroCraftConfig.MooshroomSkills config = MooshroomSkills.CONFIG;
        WorldServer world = owner.getServerWorld();
        long now = world.getTotalWorldTime();
        Ring ring = new Ring(owner, cow.getPositionVector(), atRank(config.ringFirstRadius, config.ringLastRadius, rank),
                config.ringVerticalReach, now + ParrotSkills.scale(20L * config.ringDuration), now + 20, ParrotSkills.scale((float) config.ringHealing));
        RINGS.computeIfAbsent(world, ignored -> new ArrayList<>()).add(ring);
        ring.draw(world);
        cow.playSound(SoundEvents.BLOCK_NOTE_CHIME, 1, 1.12F);
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
        WorldServer world = (WorldServer) event.world;
        List<Ring> rings = RINGS.get(world);
        if (rings == null) return;
        long now = world.getTotalWorldTime();
        Iterator<Ring> iterator = rings.iterator();
        while (iterator.hasNext()) {
            Ring ring = iterator.next();
            if (now > ring.end || !ring.owner.isEntityAlive() || ring.owner.isSpectator() || ring.owner.world != world
                    || world.getMinecraftServer().getPlayerList().getPlayerByUUID(ring.owner.getUniqueID()) != ring.owner
                    || !world.isBlockLoaded(new BlockPos(ring.center))) {
                iterator.remove();
                continue;
            }
            if (now >= ring.nextPulse) {
                ring.heal(world);
                ring.nextPulse += 20;
            }
            if (now == ring.end) iterator.remove();
            else if (now % 8 == 0) ring.draw(world);
        }
        if (rings.isEmpty()) RINGS.remove(world);
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) RINGS.remove(event.getWorld());
    }

    static void clearSession() { RINGS.clear(); }

    private static final class Ring {
        final EntityPlayerMP owner;
        final Vec3d center;
        final double radius;
        final double verticalReach;
        final long end;
        final float amount;
        long nextPulse;

        Ring(EntityPlayerMP owner, Vec3d center, double radius, double verticalReach, long end, long nextPulse, float amount) {
            this.owner = owner;
            this.center = center;
            this.radius = radius;
            this.verticalReach = verticalReach;
            this.end = end;
            this.nextPulse = nextPulse;
            this.amount = amount;
        }

        void heal(WorldServer world) {
            AxisAlignedBB area = new AxisAlignedBB(center.x, center.y, center.z,
                    center.x, center.y, center.z).grow(radius, verticalReach, radius);
            for (EntityLivingBase ally : world.getEntitiesWithinAABB(EntityLivingBase.class, area, target ->
                    target.isEntityAlive() && target.getHealth() < target.getMaxHealth()
                            && MooshroomSkills.ally(owner, target) && contains(target))) {
                ally.heal(amount);
                world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, ally.posX, ally.posY + ally.height * .7, ally.posZ,
                        4, .22, .24, .22, .02);
            }
        }

        private boolean contains(EntityLivingBase target) {
            double dx = target.posX - center.x;
            double dz = target.posZ - center.z;
            return dx * dx + dz * dz <= radius * radius && Math.abs(target.posY - center.y) <= verticalReach;
        }

        void draw(WorldServer world) {
            int points = Math.max(8, (int) Math.ceil(radius * 5));
            for (int i = 0; i < points; i++) {
                double angle = 2 * Math.PI * i / points;
                world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, center.x + radius * Math.cos(angle),
                        center.y + .19, center.z + radius * Math.sin(angle), 1, 0.0, .02, 0.0, .01);
            }
        }
    }
}
