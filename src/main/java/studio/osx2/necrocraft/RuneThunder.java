package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * What the Thunder rune does on its strike beyond the hit itself. The strikes take turns: a pillar of lightning with
 * arcs over the ground, a chain that jumps from body to body, and a volley of thin bolts. The plate makes each of them
 * bigger and one point stronger. There is no vanilla lightning: it is all drawn by {@link ThunderShape}.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
final class RuneThunder {
    private static final String STYLE = "NecroThunderStyle";
    private static final List<Hit> QUEUE = new ArrayList<>();

    private RuneThunder() {}

    private static final class Hit {
        final WorldServer world;
        final EntityPlayerMP owner;
        final UUID victim;
        final float damage;
        final long at;
        Hit(WorldServer world, EntityPlayerMP owner, UUID victim, float damage, long at) {
            this.world = world; this.owner = owner; this.victim = victim; this.damage = damage; this.at = at;
        }
    }

    static void strike(EntityPlayerMP owner, EntityLivingBase hurt, boolean plated) {
        WorldServer world = owner.getServerWorld();
        int style = Math.floorMod(owner.getEntityData().getInteger(STYLE), 3);
        owner.getEntityData().setInteger(STYLE, (style + 1) % 3);
        int seed = world.rand.nextInt(1 << 20);
        long now = world.getTotalWorldTime();
        Vec3d ground = new Vec3d(hurt.posX, hurt.posY, hurt.posZ);
        float damage = plated ? 4F : 3F;
        if (style == ThunderShape.PILLAR) {
            RuneCombatFx.thunder(world, ground, sky(world, ground, 14, 1.2, .6), ThunderShape.PILLAR, plated, seed, 0);
            double radius = plated ? 2.8 : 2.0;
            for (EntityLivingBase other : near(world, owner, hurt, ground, radius, 1.5, null))
                queue(world, owner, other, damage, now + 2);
        } else if (style == ThunderShape.CHAIN) {
            RuneCombatFx.thunder(world, ground, sky(world, ground, 12, .8, .3), ThunderShape.SKY, plated, seed, 0);
            List<EntityLivingBase> chain = new ArrayList<>();
            chain.add(hurt);
            int jumps = plated ? 4 : 2;
            for (int j = 0; j < jumps; j++) {
                EntityLivingBase from = chain.get(chain.size() - 1);
                List<EntityLivingBase> pool = near(world, owner, hurt, from.getPositionVector(), 6.5, 2.5, chain);
                if (pool.isEmpty()) break;
                pool.sort(Comparator.comparingDouble(from::getDistanceSq));
                EntityLivingBase next = pool.get(0);
                chain.add(next);
                int delay = 1 + 3 * j;
                RuneCombatFx.thunder(world, center(from), center(next), ThunderShape.CHAIN, plated, seed + 11 * (j + 1), delay);
                queue(world, owner, next, plated ? 5F : 4F, now + delay + 1);
            }
        } else {
            int bolts = plated ? 5 : 3;
            // The volley picks the enemies around first, nearest first; a bolt with nobody left to hit falls beside the target.
            List<EntityLivingBase> victims = near(world, owner, hurt, ground, 5.0, 2.5, null);
            victims.sort(Comparator.comparingDouble(hurt::getDistanceSq));
            for (int i = 0; i < bolts; i++) {
                double x = ground.x, z = ground.z;
                if (i > 0 && i - 1 < victims.size()) {
                    x = victims.get(i - 1).posX;
                    z = victims.get(i - 1).posZ;
                } else if (i > 0) {
                    double angle = i * 2.4 + world.rand.nextDouble() * .6, r = 1.5 + world.rand.nextDouble() * 1.8;
                    x += Math.cos(angle) * r;
                    z += Math.sin(angle) * r;
                }
                Vec3d at = new Vec3d(x, groundY(world, x, ground.y, z), z);
                int delay = i * 2;
                RuneCombatFx.thunder(world, at, sky(world, at, 14, (i % 2 == 0 ? .9 : -.9), .4), ThunderShape.BOLTS, plated, seed + 7 * i, delay);
                if (i > 0) for (EntityLivingBase other : near(world, owner, hurt, at, 1.3, 1.5, null))
                    queue(world, owner, other, damage, now + delay + 1);
            }
        }
        world.playSound(null, ground.x, ground.y, ground.z, SoundEvents.ENTITY_LIGHTNING_IMPACT, SoundCategory.PLAYERS, .8F, 1.25F);
        world.playSound(null, ground.x, ground.y, ground.z, SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.PLAYERS, .35F, 1.6F);
    }

    private static Vec3d center(EntityLivingBase e) { return new Vec3d(e.posX, e.posY + e.height * .55, e.posZ); }

    /** The point in the sky above {@code ground}; a roof over it brings the bolt down from the roof. */
    private static Vec3d sky(WorldServer w, Vec3d ground, double height, double dx, double dz) {
        Vec3d from = new Vec3d(ground.x, ground.y + .6, ground.z), to = from.addVector(dx, height, dz);
        RayTraceResult hit = w.rayTraceBlocks(from, to, false, true, false);
        return hit == null ? to : new Vec3d(hit.hitVec.x, hit.hitVec.y - .15, hit.hitVec.z);
    }

    private static double groundY(WorldServer w, double x, double refY, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = (int) Math.floor(refY);
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos p = new BlockPos(bx, by + dy, bz);
            if (w.isAirBlock(p) && !w.isAirBlock(p.down())) return p.getY();
        }
        return refY;
    }

    private static List<EntityLivingBase> near(WorldServer w, EntityPlayerMP owner, EntityLivingBase skip, Vec3d at, double radius,
                                               double height, List<EntityLivingBase> not) {
        AxisAlignedBB box = new AxisAlignedBB(at.x - radius, at.y - height, at.z - radius, at.x + radius, at.y + height, at.z + radius);
        List<EntityLivingBase> out = w.getEntitiesWithinAABB(EntityLivingBase.class, box, e ->
                e != skip && e.isEntityAlive() && (not == null || !not.contains(e)) && RuneCombatEffects.hostile(owner, e)
                        && (e.posX - at.x) * (e.posX - at.x) + (e.posZ - at.z) * (e.posZ - at.z) <= radius * radius);
        return new ArrayList<>(out);
    }

    private static void queue(WorldServer w, EntityPlayerMP owner, EntityLivingBase victim, float damage, long at) {
        if (QUEUE.size() < 256) QUEUE.add(new Hit(w, owner, victim.getUniqueID(), damage, at));
    }

    @SubscribeEvent public static void tick(TickEvent.WorldTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.world instanceof WorldServer) || QUEUE.isEmpty()) return;
        WorldServer w = (WorldServer) e.world;
        long now = w.getTotalWorldTime();
        for (java.util.Iterator<Hit> it = QUEUE.iterator(); it.hasNext(); ) {
            Hit h = it.next();
            if (h.world != w || now < h.at) continue;
            it.remove();
            net.minecraft.entity.Entity victim = w.getEntityFromUuid(h.victim);
            EntityPlayerMP owner = h.owner;
            if (!(victim instanceof EntityLivingBase) || owner.isDead || owner.world != w || !victim.isEntityAlive()) continue;
            victim.hurtResistantTime = 0;
            victim.attackEntityFrom(RuneCombatEffects.damage("necroRuneThunder", owner), h.damage);
        }
    }
}