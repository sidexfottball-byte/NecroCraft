package studio.osx2.necrocraft.weather;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Weather that is not dictated by the biome. Vanilla still decides when it rains and thunders (so /weather and
 * /toggledownfall work as before); this class decides what falls, region by region: rain, snow or a foggy
 * downpour. Every time a new spell of weather starts, the regions are drawn again. The biome only shifts the
 * odds (snow is likelier in the north, downpours in the jungle), so any weather can come anywhere, even snow in
 * the desert. Server and client compute the same answer from the synced {@link #salt}.
 */
public final class RegionalWeather {
    private RegionalWeather() {}

    /** Synced from the server; the client only renders regional weather while the server says it is on. */
    static volatile boolean enabled;
    static volatile long salt;
    /** A kind forced for the whole world by /necro_weather, or -1. */
    static volatile int forced = -1;
    static volatile int regionSize = 640;
    static volatile int warmSnowPercent = 100;

    public static boolean active() { return enabled; }

    /** The kind of precipitation at a column (y matters only for snow on high peaks). */
    public static WeatherKind kindAt(World world, BlockPos pos) {
        int f = forced;
        if (f >= 0 && f < WeatherKind.values().length) return WeatherKind.values()[f];
        Biome biome = world.getBiome(pos);
        double r = field(pos.getX(), pos.getZ());
        float temp = biome.getDefaultTemperature();
        double snow, rain;
        if (biome.getEnableSnow() || temp < 0.15F) { snow = 0.70; rain = 0.20; }
        else if (!biome.canRain()) { snow = 0.30; rain = 0.50; }          // deserts, savannas, mesas
        else if (biome.getRainfall() >= 0.85F) { snow = 0.08; rain = 0.32; } // jungles, swamps
        else { snow = temp > 0.75F ? 0.15 : 0.22; rain = 0.55; }
        if (!(biome.getEnableSnow() || temp < 0.15F)) {
            double s = snow * warmSnowPercent / 100.0;
            rain += (snow - s) * 0.6;
            snow = s;
        }
        WeatherKind kind = r < snow ? WeatherKind.SNOW : r < snow + rain ? WeatherKind.RAIN : WeatherKind.DOWNPOUR;
        // Rain turns to snow on high cold peaks, as in vanilla.
        if (kind != WeatherKind.SNOW && pos.getY() >= 110 && biome.getTemperature(pos) < 0.15F) kind = WeatherKind.SNOW;
        return kind;
    }

    /** A smooth random field in [0, 1], about uniform, with features {@link #regionSize} blocks across. */
    static double field(double x, double z) {
        double size = Math.max(64, regionSize);
        double fx = x / size, fz = z / size;
        int ix = (int) Math.floor(fx), iz = (int) Math.floor(fz);
        double tx = smooth(fx - ix), tz = smooth(fz - iz);
        long s = salt;
        double a = cell(s, ix, iz), b = cell(s, ix + 1, iz), c = cell(s, ix, iz + 1), d = cell(s, ix + 1, iz + 1);
        double v = (a + (b - a) * tx) * (1 - tz) + (c + (d - c) * tx) * tz;
        // Blending pulls values towards 0.5; stretch them back to roughly uniform.
        double u = 0.5 + (v - 0.5) * 1.55;
        return u < 0 ? 0 : u > 0.999 ? 0.999 : u;
    }

    private static double smooth(double t) { return t * t * (3 - 2 * t); }

    private static double cell(long salt, int x, int z) {
        long h = salt ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    static long saltFor(long seed, int epoch) {
        long h = seed * 0x5DEECE66DL + epoch * 0x9E3779B97F4A7C15L + 0x1F2E3D4CL;
        h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
        return h ^ (h >>> 33);
    }
}
