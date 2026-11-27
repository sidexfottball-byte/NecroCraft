package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.IdentityHashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WebHarpoonSkill implements SpiderSkill {
    private static final Map<Entity, Pull> PULLS = new IdentityHashMap<>();

    @Override
    public int slot() { return 2; }

    @Override
    public int cooldownSeconds() { return SpiderSkills.CONFIG.harpoonCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySpider spider, int rank) {
        NecroCraftConfig.SpiderSkills config = SpiderSkills.CONFIG;
        double reach = atRank(config.harpoonFirstReach, config.harpoonLastReach, rank);
        Entity target = ServantSkills.aim(owner, reach, WebHarpoonSkill::validTarget);
        if (target == null || target.getDistanceSq(spider) > reach * reach) {
            SpiderSkills.status(owner, "harpoon_target");
            return false;
        }
        Vec3d source = spider.getPositionVector().addVector(0, .5, 0);
        Vec3d destination = target.getPositionVector().addVector(0, target.height * .5, 0);
        if (owner.world.rayTraceBlocks(source, destination, false, true, false) != null) {
            SpiderSkills.status(owner, "harpoon_target");
            return false;
        }
        draw(owner.getServerWorld(), source, destination);
        int ticks = (int) Math.ceil(reach / config.harpoonPullSpeed) + 4;
        PULLS.put(target, new Pull(spider, owner.world.getTotalWorldTime() + ticks));
        return true;
    }

    private static boolean validTarget(Entity target) {
        return target.isEntityAlive() && !target.isRiding() && !target.isBeingRidden()
                && (target instanceof EntityItem || target instanceof EntityLiving && ServantSkills.canControl((EntityLiving) target));
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
        WorldServer world = (WorldServer) event.world;
        PULLS.entrySet().removeIf(entry -> entry.getValue().world == world && !move(world, entry.getKey(), entry.getValue()));
    }

    private static boolean move(WorldServer world, Entity target, Pull pull) {
        EntitySpider spider = pull.spider;
        if (world.getTotalWorldTime() >= pull.until || spider.world != world || target.world != world
                || !spider.isEntityAlive() || !validTarget(target) || world.getEntityByID(spider.getEntityId()) != spider
                || world.getEntityByID(target.getEntityId()) != target) return false;
        Vec3d source = spider.getPositionVector().addVector(0, .5, 0);
        Vec3d from = target.getPositionVector().addVector(0, target.height * .5, 0);
        Vec3d delta = source.subtract(from);
        double distance = delta.lengthVector();
        double stop = (spider.width + target.width) * .5;
        if (distance <= stop || world.rayTraceBlocks(source, from, false, true, false) != null) return false;
        if (world.getTotalWorldTime() % 5 == 0) draw(world, source, from);

        Vec3d step = delta.scale(Math.min(distance - stop, SpiderSkills.CONFIG.harpoonPullSpeed) / distance);
        if (target instanceof EntityLiving) ((EntityLiving) target).getNavigator().clearPath();
        target.motionX = target.motionY = target.motionZ = 0;
        target.move(MoverType.SELF, step.x, step.y, step.z);
        target.fallDistance = 0;
        return target.getPositionVector().addVector(0, target.height * .5, 0).squareDistanceTo(from) > .0001;
    }

    private static void draw(WorldServer world, Vec3d source, Vec3d destination) {
        Vec3d span = destination.subtract(source);
        int steps = Math.max(2, (int) (span.lengthVector() * 3));
        for (int i = 0; i <= steps; i++) {
            Vec3d point = source.add(span.scale((double) i / steps));
            world.spawnParticle(EnumParticleTypes.SPELL_INSTANT, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0);
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) PULLS.values().removeIf(pull -> pull.world == event.getWorld());
    }

    private static final class Pull {
        final EntitySpider spider;
        final WorldServer world;
        final long until;

        Pull(EntitySpider spider, long until) {
            this.spider = spider;
            this.world = (WorldServer) spider.world;
            this.until = until;
        }
    }
}
