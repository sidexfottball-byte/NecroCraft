package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.List;
import java.util.stream.Collectors;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class AutomaticLairPortals {
    private static final long TICKS_PER_MINUTE = 60 * 20;
    private static final int PLACEMENT_ATTEMPTS = 32;
    private static final int MIN_DISTANCE = 24;
    private static final int MAX_DISTANCE = 56;

    private AutomaticLairPortals() {}

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.provider.getDimension() != 0 || event.world.playerEntities.isEmpty()) return;
        WorldServer world = (WorldServer) event.world;
        long now = world.getTotalWorldTime();
        if (now % 20 != 0) return;
        NecroCraftConfig.LairPortals config = NecroCraftConfig.LAIR_PORTALS;
        if (config.spawnChancePercent == 0) return;
        LairEntranceData data = LairEntranceData.get(world);
        if (data.entrance == null || (data.lastPortalCheck >= 0
                && now - data.lastPortalCheck < TICKS_PER_MINUTE * config.checkIntervalMinutes)) return;
        List<EntityPlayerMP> players = world.getMinecraftServer().getPlayerList().getPlayers().stream()
                .filter(player -> player.world == world && player.isEntityAlive() && !player.isSpectator())
                .collect(Collectors.toList());
        if (players.isEmpty()) return;

        boolean initialized = data.lastPortalCheck >= 0;
        data.lastPortalCheck = now;
        data.markDirty();
        if (!initialized || now < data.automaticEntranceUntil || world.rand.nextInt(100) >= config.spawnChancePercent) return;
        EntityPlayerMP near = players.get(world.rand.nextInt(players.size()));
        long entranceUntil = now + TICKS_PER_MINUTE * config.entranceLifetimeMinutes;
        long exitUntil = entranceUntil + TICKS_PER_MINUTE * config.returnGraceMinutes;
        if (place(world, near, data, entranceUntil, exitUntil)) {
            data.automaticEntranceUntil = entranceUntil;
            data.markDirty();
        }
    }

    private static boolean place(WorldServer world, EntityPlayerMP near, LairEntranceData data, long entranceUntil, long exitUntil) {
        double distanceRange = MAX_DISTANCE - MIN_DISTANCE;
        BlockPos center = near.getPosition();
        EntityLairPortal preview = new EntityLairPortal(world);
        for (int i = 0; i < PLACEMENT_ATTEMPTS; i++) {
            double angle = world.rand.nextDouble() * 2 * Math.PI;
            double range = MIN_DISTANCE + world.rand.nextDouble() * distanceRange;
            int dx = (int) Math.round(Math.cos(angle) * range);
            int dz = (int) Math.round(Math.sin(angle) * range);
            BlockPos column = center.add(dx, 0, dz);
            if (!world.isBlockLoaded(column) || !world.getWorldBorder().contains(column)) continue;
            BlockPos base = world.getTopSolidOrLiquidBlock(column);
            EnumFacing forward = EnumFacing.getFacingFromVector(dx, 0, dz);
            preview.prepare(base, forward, null, forward);
            if (!LairPortals.space(world, preview)
                    || !EntityLairPortal.clearLanding(world, base.offset(forward.getOpposite(), 2), near)) continue;
            EntityLairPortal portal = LairPortals.spawn(world, near, base, forward, data.entrance, data.forward,
                    true, entranceUntil, exitUntil);
            if (portal == null) return false;
            LairPortals.announce(world, base);
            return true;
        }
        return false;
    }
}
