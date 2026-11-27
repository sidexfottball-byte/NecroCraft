package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WebTripwireSkill implements SpiderSkill {
    private static final Map<UUID, Trap> TRAPS = new HashMap<>();

    @Override
    public int slot() { return 1; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySpider spider, int rank) {
        NecroCraftConfig.SpiderSkills config = SpiderSkills.CONFIG;
        RayTraceResult hit = owner.rayTrace(config.tripwireReach, 1);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || hit.sideHit == null) {
            SpiderSkills.status(owner, "trap_aim");
            return false;
        }
        WorldServer world = owner.getServerWorld();
        BlockPos block = hit.getBlockPos();
        Vec3d point = hit.hitVec.add(new Vec3d(hit.sideHit.getDirectionVec()).scale(.04));
        if (spider.getDistanceSq(point.x, point.y, point.z) > config.tripwireReach * config.tripwireReach
                || !world.isBlockModifiable(owner, block)) {
            SpiderSkills.status(owner, "trap_aim");
            return false;
        }
        Trap trap = TRAPS.get(owner.getUniqueID());
        if (trap == null || trap.spider != spider || trap.end != null || !trap.valid(world)) {
            TRAPS.put(owner.getUniqueID(), new Trap(spider, block, point));
            SpiderSkills.status(owner, "trap_first");
            return true;
        }
        if (block.equals(trap.firstBlock) || point.squareDistanceTo(trap.start) > config.tripwireReach * config.tripwireReach
                || world.rayTraceBlocks(trap.start, point, false, true, false) != null) {
            SpiderSkills.status(owner, "trap_second");
            return false;
        }
        trap.end = point;
        trap.lastBlock = block;
        trap.hold = ServantSkills.durationTicks(config.tripwireFirstSeconds, config.tripwireLastSeconds, rank);
        SpiderSkills.status(owner, "trap_ready");
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote || TRAPS.isEmpty()) return;
        WorldServer world = (WorldServer) event.world;
        Iterator<Map.Entry<UUID, Trap>> iterator = TRAPS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Trap> entry = iterator.next();
            Trap trap = entry.getValue();
            if (trap.spider.world != world) continue;
            EntityPlayerMP owner = world.getMinecraftServer().getPlayerList().getPlayerByUUID(entry.getKey());
            if (owner == null || !owner.isEntityAlive() || owner.world != world || !trap.valid(world)) {
                iterator.remove();
                continue;
            }
            if (trap.end == null) continue;
            if (world.getTotalWorldTime() % 8 == 0) draw(world, trap.start, trap.end);
            AxisAlignedBB search = new AxisAlignedBB(trap.start.x, trap.start.y, trap.start.z,
                    trap.end.x, trap.end.y, trap.end.z).grow(1);
            for (EntityLiving enemy : world.getEntitiesWithinAABB(EntityLiving.class, search, ServantSkills::canControl)) {
                AxisAlignedBB body = enemy.getEntityBoundingBox().grow(.03);
                if ((body.contains(trap.start) || body.contains(trap.end) || body.calculateIntercept(trap.start, trap.end) != null)
                        && PinArrowSkill.hold(enemy, trap.hold)) {
                    SpiderSkills.status(owner, "trap_triggered", enemy.getDisplayName());
                    iterator.remove();
                    break;
                }
            }
        }
    }

    private static void draw(WorldServer world, Vec3d start, Vec3d end) {
        Vec3d span = end.subtract(start);
        int points = Math.max(1, (int) Math.ceil(span.lengthVector() * 3));
        for (int i = 0; i <= points; i++) {
            Vec3d point = start.add(span.scale((double) i / points));
            world.spawnParticle(EnumParticleTypes.SPELL_INSTANT, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0);
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) TRAPS.values().removeIf(trap -> trap.spider.world == event.getWorld());
    }

    private static final class Trap {
        final EntitySpider spider;
        final BlockPos firstBlock;
        final Vec3d start;
        BlockPos lastBlock;
        Vec3d end;
        long hold;

        Trap(EntitySpider spider, BlockPos firstBlock, Vec3d start) {
            this.spider = spider;
            this.firstBlock = firstBlock;
            this.start = start;
        }

        boolean valid(WorldServer world) {
            return spider.isEntityAlive() && world.getEntityByID(spider.getEntityId()) == spider
                    && world.isBlockLoaded(firstBlock) && !world.isAirBlock(firstBlock)
                    && (end == null || world.isAreaLoaded(firstBlock, lastBlock) && !world.isAirBlock(lastBlock)
                        && world.rayTraceBlocks(start, end, false, true, false) == null);
        }
    }
}
