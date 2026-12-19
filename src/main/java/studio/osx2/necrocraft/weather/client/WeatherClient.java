package studio.osx2.necrocraft.weather.client;

import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.weather.RegionalWeather;
import studio.osx2.necrocraft.weather.WeatherKind;

/**
 * Client side of the regional weather: installs {@link RegionalWeatherRenderer} on the Overworld, adds the rain
 * splashes and sound vanilla skips in dry biomes, silences the rain sound where it snows, and closes the fog in
 * downpours and blizzards.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class WeatherClient {
    static int ticks;
    private static final Random RAND = new Random();
    private static int soundCounter;
    private static float fog = 1;

    private WeatherClient() {}

    /** Called when the server's settings arrive and when a world loads: installs or removes the renderer. */
    public static void refresh() {
        World world = Minecraft.getMinecraft().world;
        if (world == null || world.provider.getDimension() != 0) return;
        boolean ours = world.provider.getWeatherRenderer() instanceof RegionalWeatherRenderer;
        if (RegionalWeather.active() && !ours) world.provider.setWeatherRenderer(new RegionalWeatherRenderer());
        else if (!RegionalWeather.active() && ours) world.provider.setWeatherRenderer(null);
    }

    @SubscribeEvent public static void worldLoad(WorldEvent.Load event) { if (event.getWorld().isRemote) refresh(); }

    @SubscribeEvent public static void disconnected(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft.getMinecraft().addScheduledTask(() -> fog = 1);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.isGamePaused()) return;
        ticks++;
        if (!RegionalWeather.active() || mc.world.provider.getDimension() != 0) return;
        if (ticks % 100 == 0) refresh();
        splashes(mc);
    }

    private static boolean vanillaRains(Biome biome, BlockPos pos) {
        return biome.canRain() && biome.getTemperature(pos) >= 0.15F;
    }

    /** Splashes and rain sound for columns where it rains now but vanilla would not show rain (deserts, cold biomes). */
    private static void splashes(Minecraft mc) {
        World world = mc.world;
        float f = world.getRainStrength(1);
        if (!mc.gameSettings.fancyGraphics) f /= 2;
        if (f <= 0) return;
        Entity entity = mc.getRenderViewEntity();
        if (entity == null) return;
        BlockPos at = new BlockPos(entity);
        int count = (int) (100 * f * f);
        if (mc.gameSettings.particleSetting == 1) count >>= 1;
        else if (mc.gameSettings.particleSetting == 2) count = 0;
        int hits = 0;
        double sx = 0, sy = 0, sz = 0;
        for (int i = 0; i < count; i++) {
            BlockPos top = world.getPrecipitationHeight(at.add(RAND.nextInt(10) - RAND.nextInt(10), 0, RAND.nextInt(10) - RAND.nextInt(10)));
            if (top.getY() > at.getY() + 10 || top.getY() < at.getY() - 10) continue;
            Biome biome = world.getBiome(top);
            if (vanillaRains(biome, top) || RegionalWeather.kindAt(world, top) == WeatherKind.SNOW) continue;
            BlockPos ground = top.down();
            IBlockState s = world.getBlockState(ground);
            if (s.getMaterial() == Material.AIR || s.getMaterial() == Material.LAVA) continue;
            AxisAlignedBB box = s.getBoundingBox(world, ground);
            double px = ground.getX() + RAND.nextDouble(), py = ground.getY() + 0.1 + box.maxY, pz = ground.getZ() + RAND.nextDouble();
            world.spawnParticle(EnumParticleTypes.WATER_DROP, px, py, pz, 0, 0, 0);
            if (RAND.nextInt(++hits) == 0) { sx = px; sy = py - 1; sz = pz; }
        }
        if (hits > 0 && RAND.nextInt(3) < soundCounter++) {
            soundCounter = 0;
            if (sy > at.getY() + 1 && world.getPrecipitationHeight(at).getY() > MathHelper.floor((float) at.getY()))
                world.playSound(sx, sy, sz, SoundEvents.WEATHER_RAIN_ABOVE, SoundCategory.WEATHER, 0.1F, 0.5F, false);
            else
                world.playSound(sx, sy, sz, SoundEvents.WEATHER_RAIN, SoundCategory.WEATHER, 0.2F, 1.0F, false);
        }
    }

    /** No patter of rain while it snows around you. */
    @SubscribeEvent
    public static void sound(PlaySoundEvent event) {
        if (!RegionalWeather.active()) return;
        String name = event.getName();
        if (!"weather.rain".equals(name) && !"weather.rain.above".equals(name)) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.world.provider.getDimension() != 0 || mc.getRenderViewEntity() == null) return;
        BlockPos at = mc.world.getPrecipitationHeight(new BlockPos(mc.getRenderViewEntity()));
        if (RegionalWeather.kindAt(mc.world, at) == WeatherKind.SNOW) event.setResultSound(null);
    }

    /** Downpours and blizzards close in the view; the change is smoothed so walking between regions is gradual. */
    @SubscribeEvent
    public static void fog(EntityViewRenderEvent.RenderFogEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!RegionalWeather.active() || mc.world == null || mc.world.provider.getDimension() != 0) { fog = 1; return; }
        float partial = (float) event.getRenderPartialTicks();
        float rain = mc.world.getRainStrength(partial), thunder = mc.world.getThunderStrength(partial);
        float target = 1;
        if (rain > 0) {
            Entity e = event.getEntity();
            BlockPos at = mc.world.getPrecipitationHeight(new BlockPos(e));
            if (e.posY >= at.getY() - 8) {
                WeatherKind kind = RegionalWeather.kindAt(mc.world, at);
                float k = kind == WeatherKind.DOWNPOUR ? 0.35F : kind == WeatherKind.SNOW ? 0.75F - 0.5F * thunder : 1 - 0.25F * thunder;
                target = 1 - (1 - k) * rain;
            }
        }
        fog += (target - fog) * 0.02F;
        if (fog > 0.995F) return;
        float far = event.getFarPlaneDistance();
        float end = far * fog;
        GlStateManager.setFogEnd(end);
        GlStateManager.setFogStart(event.getFogMode() == -1 ? 0 : end * (0.75F * fog));
    }
}
