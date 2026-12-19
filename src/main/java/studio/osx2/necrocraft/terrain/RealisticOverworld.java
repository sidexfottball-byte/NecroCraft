package studio.osx2.necrocraft.terrain;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldType;
import net.minecraft.world.gen.IChunkGenerator;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import studio.osx2.necrocraft.NecroCraftConfig;
import studio.osx2.necrocraft.weather.WeatherServer;

/**
 * The ordinary Overworld, except that new worlds of the Default and Large Biomes types get
 * {@link RealisticChunkGenerator}. A small marker file in the save remembers the choice, so a
 * world never switches generator halfway (that would leave walls where old and new chunks meet).
 * It also carries the regional weather's snow and ice rules, for every Overworld (old worlds too).
 */
public class RealisticOverworld extends WorldProviderSurface {
    private static final Logger LOG = LogManager.getLogger("NecroCraft/terrain");
    static final String MARKER = "necrocraft_terrain.txt";
    static final String REALISTIC = "realistic", VANILLA = "vanilla";

    @Override
    public IChunkGenerator createChunkGenerator() {
        if (useRealistic())
            return new RealisticChunkGenerator(world, world.getSeed(), world.getWorldInfo().isMapFeaturesEnabled(),
                    world.getWorldInfo().getGeneratorOptions());
        return super.createChunkGenerator();
    }

    /** Regional weather: snow settles wherever it snows, not only in cold biomes (see weather/RegionalWeather). */
    @Override
    public boolean canSnowAt(BlockPos pos, boolean checkLight) {
        Boolean regional = WeatherServer.canSnowAt(world, pos, checkLight);
        return regional != null ? regional : super.canSnowAt(pos, checkLight);
    }

    @Override
    public boolean canBlockFreeze(BlockPos pos, boolean byWater) {
        Boolean regional = WeatherServer.canBlockFreeze(world, pos, byWater);
        return regional != null ? regional : super.canBlockFreeze(pos, byWater);
    }

    private boolean useRealistic() {
        if (world == null || world.isRemote || getDimension() != 0) return false;
        WorldType type = world.getWorldType();
        if (type != WorldType.DEFAULT && type != WorldType.LARGE_BIOMES) return false;
        File dir = world.getSaveHandler().getWorldDirectory();
        if (dir == null) return false;
        File marker = new File(dir, MARKER);
        try {
            if (marker.isFile()) return REALISTIC.equals(new String(Files.readAllBytes(marker.toPath()), StandardCharsets.UTF_8).trim());
        } catch (IOException e) {
            LOG.warn("Could not read {}, keeping vanilla terrain", marker, e);
            return false;
        }
        // No marker yet: only a world that has never run gets the new terrain.
        boolean fresh = world.getWorldInfo().getWorldTotalTime() == 0 && !hasRegionFiles(new File(dir, "region"));
        boolean realistic = fresh && NecroCraftConfig.REALISTIC_TERRAIN.enabled;
        try {
            Files.write(marker.toPath(), (realistic ? REALISTIC : VANILLA).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOG.warn("Could not write {}", marker, e);
        }
        LOG.info("Overworld terrain for this save: {}", realistic ? "real places" : "vanilla");
        return realistic;
    }

    private static boolean hasRegionFiles(File region) {
        String[] names = region.list();
        if (names == null) return false;
        for (String n : names) if (n.endsWith(".mca") || n.endsWith(".mcr")) return true;
        return false;
    }

    /** Makes every Overworld (server and client side) use this provider. Call in pre-init. */
    public static void install() {
        try {
            for (Field f : DimensionType.class.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType() != Class.class) continue;
                f.setAccessible(true);
                Object current = f.get(DimensionType.OVERWORLD);
                if (current != WorldProviderSurface.class && current != RealisticOverworld.class) {
                    LOG.warn("Another mod already replaced the Overworld ({}); realistic terrain stays off", current);
                    return;
                }
                f.set(DimensionType.OVERWORLD, RealisticOverworld.class);
                return;
            }
            LOG.warn("Overworld provider field not found; realistic terrain stays off");
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.error("Could not install realistic terrain", e);
        }
    }
}
