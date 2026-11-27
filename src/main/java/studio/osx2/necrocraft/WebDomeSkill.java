package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityLlamaSpit;
import net.minecraft.entity.projectile.EntityShulkerBullet;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.IThrowableEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WebDomeSkill implements SpiderSkill {
    private static final Map<WorldServer, List<Dome>> DOMES = new IdentityHashMap<>();

    @Override
    public int slot() { return 4; }

    @Override
    public int cooldownSeconds() { return SpiderSkills.CONFIG.domeCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySpider spider, int rank) {
        NecroCraftConfig.SpiderSkills config = SpiderSkills.CONFIG;
        WorldServer world = owner.getServerWorld();
        List<Dome> domes = DOMES.computeIfAbsent(world, ignored -> new ArrayList<>());
        if (ParrotSkills.isCopy() && domes.stream().anyMatch(dome -> dome.owner == owner
                && dome.until > world.getTotalWorldTime())) return false;
        domes.removeIf(dome -> dome.owner == owner);
        Dome dome = new Dome(owner, spider, atRank(config.domeFirstRadius, config.domeLastRadius, rank),
                world.getTotalWorldTime() + ParrotSkills.scale(20L * config.domeDuration));
        dome.remember(world);
        domes.add(dome);
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
        WorldServer world = (WorldServer) event.world;
        List<Dome> domes = DOMES.get(world);
        if (domes == null) return;
        Iterator<Dome> iterator = domes.iterator();
        while (iterator.hasNext()) {
            Dome dome = iterator.next();
            if (!dome.active(world)) {
                iterator.remove();
                continue;
            }
            dome.blockCrossings(world);
            if (world.getTotalWorldTime() % 5 == 0) dome.draw(world);
        }
        if (domes.isEmpty()) DOMES.remove(world);
    }

    @SubscribeEvent
    public static void impact(ProjectileImpactEvent event) {
        Entity projectile = event.getEntity();
        List<Dome> domes = DOMES.get(projectile.world);
        if (domes == null || event.getRayTraceResult() == null || event.getRayTraceResult().hitVec == null) return;
        Entity shooter = shooter(projectile);
        for (Dome dome : domes) {
            if (dome.active((WorldServer) projectile.world) && !dome.owns(shooter)
                    && dome.crosses(projectile.getPositionVector(), event.getRayTraceResult().hitVec)) {
                event.setCanceled(true);
                projectile.setDead();
                return;
            }
        }
    }

    @SubscribeEvent
    public static void attack(LivingAttackEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        List<Dome> domes = DOMES.get(target.world);
        if (domes == null || source == null || source.world != target.world || SpiderSkills.boss(source)) return;
        for (Dome dome : domes) {
            if (dome.active((WorldServer) target.world) && !dome.allows(source)
                    && dome.crosses(middle(source), middle(target))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) DOMES.remove(event.getWorld());
    }

    private static Entity shooter(Entity entity) {
        if (entity instanceof EntityArrow) return ((EntityArrow) entity).shootingEntity;
        if (entity instanceof EntityFireball) return ((EntityFireball) entity).shootingEntity;
        if (entity instanceof EntityThrowable) return ((EntityThrowable) entity).getThrower();
        if (entity instanceof EntityLlamaSpit) return ((EntityLlamaSpit) entity).owner;
        if (entity instanceof IThrowableEntity) return ((IThrowableEntity) entity).getThrower();
        return null;
    }

    private static boolean projectile(Entity entity) {
        return entity instanceof IProjectile || entity instanceof EntityFireball
                || entity instanceof EntityShulkerBullet || entity instanceof IThrowableEntity;
    }

    private static Vec3d middle(Entity entity) {
        return entity.getPositionVector().addVector(0, entity.height * .5, 0);
    }

    private static final class Dome {
        final EntityPlayerMP owner;
        final EntitySpider spider;
        final Vec3d center;
        final double radius;
        final long until;
        final AxisAlignedBB search;
        final Map<Entity, Vec3d> positions = new HashMap<>();

        Dome(EntityPlayerMP owner, EntitySpider spider, double radius, long until) {
            this.owner = owner;
            this.spider = spider;
            this.center = spider.getPositionVector();
            this.radius = radius;
            this.until = until;
            double reach = radius + 8;
            search = new AxisAlignedBB(center.x - reach, center.y - reach, center.z - reach,
                    center.x + reach, center.y + reach, center.z + reach);
        }

        boolean active(WorldServer world) {
            return world.getTotalWorldTime() < until && owner.world == world && owner.isEntityAlive()
                    && world.getMinecraftServer().getPlayerList().getPlayerByUUID(owner.getUniqueID()) == owner
                    && spider.isEntityAlive() && world.getEntityByID(spider.getEntityId()) == spider;
        }

        boolean allows(Entity entity) {
            return owns(entity) || SpiderSkills.boss(entity)
                    || entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator();
        }

        boolean owns(Entity entity) { return entity != null && SpiderSkills.ally(owner, entity); }

        boolean crosses(Vec3d start, Vec3d end) {
            double radiusSq = radius * radius;
            boolean fromInside = center.squareDistanceTo(start) < radiusSq;
            boolean toInside = center.squareDistanceTo(end) < radiusSq;
            if (fromInside != toInside) return true;
            if (fromInside) return false;
            Vec3d path = end.subtract(start);
            double lengthSq = path.lengthSquared();
            if (lengthSq < 1e-8) return false;
            double closest = center.subtract(start).dotProduct(path) / lengthSq;
            return closest > 0 && closest < 1 && start.add(path.scale(closest)).squareDistanceTo(center) < radiusSq;
        }

        private List<Entity> nearby(WorldServer world) {
            return world.getEntitiesWithinAABB(Entity.class, search, entity -> entity.isEntityAlive()
                    && (entity instanceof EntityLivingBase || projectile(entity)));
        }

        void remember(WorldServer world) {
            for (Entity entity : nearby(world)) positions.put(entity, middle(entity));
        }

        void blockCrossings(WorldServer world) {
            List<Entity> entities = nearby(world);
            Map<Entity, Vec3d> next = new HashMap<>();
            for (Entity entity : entities) {
                if (allows(entity) || (projectile(entity) && owns(shooter(entity)))) continue;
                Vec3d current = middle(entity);
                Vec3d previous = positions.get(entity);
                if (previous == null) {
                    previous = new Vec3d(entity.prevPosX, entity.prevPosY + entity.height * .5, entity.prevPosZ);
                }
                if (crosses(previous, current)) {
                    if (projectile(entity)) {
                        entity.setDead();
                        continue;
                    }
                    if (entity.isRiding()) entity.dismountRidingEntity();
                    entity.setPositionAndUpdate(previous.x, previous.y - entity.height * .5, previous.z);
                    entity.motionX = entity.motionY = entity.motionZ = 0;
                    entity.velocityChanged = true;
                    if (entity instanceof EntityLiving) ((EntityLiving) entity).getNavigator().clearPath();
                    current = previous;
                }
                next.put(entity, current);
            }
            positions.clear();
            positions.putAll(next);
        }

        void draw(WorldServer world) {
            for (int ring = 0; ring < 5; ring++) {
                double angle = Math.PI * ring / 8;
                double ringRadius = radius * Math.cos(angle);
                double y = center.y + radius * Math.sin(angle);
                int points = Math.max(1, (int) Math.ceil(ringRadius * 3));
                for (int i = 0; i < points; i++) {
                    double step = i * 2 * Math.PI / points;
                    world.spawnParticle(EnumParticleTypes.SPELL_INSTANT,
                            center.x + ringRadius * Math.cos(step), y, center.z + ringRadius * Math.sin(step),
                            1, 0.0, 0.0, 0.0, 0);
                }
            }
        }
    }
}
