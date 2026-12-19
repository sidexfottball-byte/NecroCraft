package studio.osx2.necrocraft.weather;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.NecroCraftConfig;

/**
 * Server side of the regional weather: draws new regions when a spell of rain starts, keeps clients in sync,
 * lets snow settle and water freeze where it snows (through {@link #canSnowAt} and {@link #canBlockFreeze}, called
 * by the Overworld provider), and melts snow that fell in warm biomes once the snow has stopped there.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WeatherServer {
    private static final Random RAND = new Random();
    /** World generation puts its own snow cover down by biome; inside chunk population vanilla rules apply. */
    private static int populating;
    private static boolean wasRaining;
    private static boolean loaded;

    private WeatherServer() {}

    static boolean on() { return NecroCraftConfig.WEATHER.enabled; }

    /** Used by the Overworld provider. Null means: use the vanilla rule. */
    public static Boolean canSnowAt(World world, BlockPos pos, boolean checkLight) {
        if (world.isRemote || !on() || populating > 0 || world.provider.getDimension() != 0 || !world.isRaining()) return null;
        if (RegionalWeather.kindAt(world, pos) != WeatherKind.SNOW) return false;
        if (!checkLight) return true;
        if (pos.getY() < 0 || pos.getY() >= 256 || world.getLightFor(EnumSkyBlock.BLOCK, pos) >= 10) return false;
        IBlockState s = world.getBlockState(pos);
        return s.getBlock().isAir(s, world, pos) && Blocks.SNOW_LAYER.canPlaceBlockAt(world, pos);
    }

    /** Used by the Overworld provider. Null means: use the vanilla rule. Snowfall also freezes still water anywhere. */
    public static Boolean canBlockFreeze(World world, BlockPos pos, boolean byWater) {
        if (world.isRemote || !on() || populating > 0 || world.provider.getDimension() != 0 || !world.isRaining()) return null;
        if (RegionalWeather.kindAt(world, pos) != WeatherKind.SNOW) return null;
        if (pos.getY() < 0 || pos.getY() >= 256 || world.getLightFor(EnumSkyBlock.BLOCK, pos) >= 10) return false;
        IBlockState s = world.getBlockState(pos);
        Block b = s.getBlock();
        if ((b != Blocks.WATER && b != Blocks.FLOWING_WATER) || s.getValue(BlockLiquid.LEVEL) != 0) return false;
        if (!byWater) return true;
        return !(water(world, pos.west()) && water(world, pos.east()) && water(world, pos.north()) && water(world, pos.south()));
    }

    private static boolean water(World world, BlockPos p) { return world.getBlockState(p).getMaterial() == Material.WATER; }

    @SubscribeEvent public static void populateStart(PopulateChunkEvent.Pre event) { if (!event.getWorld().isRemote) populating++; }

    @SubscribeEvent public static void populateEnd(PopulateChunkEvent.Post event) {
        if (!event.getWorld().isRemote && populating > 0) populating--;
    }

    @SubscribeEvent
    public static void worldLoad(WorldEvent.Load event) {
        World world = event.getWorld();
        if (world.isRemote || world.provider.getDimension() != 0) return;
        populating = 0;
        wasRaining = world.isRaining();
        loaded = true;
        RegionalWeather.enabled = on();
        apply(world);
    }

    @SubscribeEvent
    public static void worldUnload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote && event.getWorld().provider.getDimension() == 0) loaded = false;
    }

    /** Updates the server's copy of the regional weather from the saved state and sends it to every client. */
    static void apply(World world) {
        WeatherState state = WeatherState.get(world);
        RegionalWeather.salt = RegionalWeather.saltFor(world.getSeed(), state.epoch);
        RegionalWeather.forced = state.forced;
        RegionalWeather.regionSize = NecroCraftConfig.WEATHER.regionSize;
        RegionalWeather.warmSnowPercent = NecroCraftConfig.WEATHER.warmSnowPercent;
        RegionalWeather.enabled = on();
        WeatherNet.sendAll(sync());
    }

    static WeatherNet.Sync sync() {
        return new WeatherNet.Sync(RegionalWeather.enabled, RegionalWeather.salt, RegionalWeather.forced,
                RegionalWeather.regionSize, RegionalWeather.warmSnowPercent);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) WeatherNet.send((EntityPlayerMP) event.player, sync());
    }

    @SubscribeEvent public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) WeatherNet.send((EntityPlayerMP) event.player, sync());
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote || event.world.provider.getDimension() != 0) return;
        WorldServer world = (WorldServer) event.world;
        if (!loaded) return;
        if (on() != RegionalWeather.enabled) apply(world);
        if (!on()) return;
        boolean raining = world.isRaining();
        if (raining && !wasRaining) {
            // A new spell of weather: draw the regions anew.
            WeatherState state = WeatherState.get(world);
            state.epoch++;
            state.markDirty();
            apply(world);
        }
        wasRaining = raining;
        if (NecroCraftConfig.WEATHER.meltInWarmBiomes) melt(world, raining);
    }

    /**
     * Snow that fell in a biome vanilla keeps snow-free (and ice that formed on its water) melts again once it no longer
     * snows there: quickly by day, slowly by night. Snow in snowy biomes and on high peaks stays, as in vanilla.
     */
    private static void melt(WorldServer world, boolean raining) {
        long time = world.getWorldTime() % 24000;
        boolean day = time < 12500;
        List<Chunk> chunks = new ArrayList<>(world.getChunkProvider().getLoadedChunks());
        for (Chunk chunk : chunks) {
            if (RAND.nextInt(day ? 3 : 12) != 0) continue;
            int x = (chunk.x << 4) + RAND.nextInt(16), z = (chunk.z << 4) + RAND.nextInt(16);
            BlockPos top = world.getPrecipitationHeight(new BlockPos(x, 0, z));
            if (!world.isAreaLoaded(top, 1)) continue;
            IBlockState at = world.getBlockState(top);
            BlockPos below = top.down();
            boolean snow = at.getBlock() == Blocks.SNOW_LAYER;
            boolean ice = !snow && world.getBlockState(below).getBlock() == Blocks.ICE
                    && world.getBlockState(below.down()).getMaterial() == Material.WATER;
            if (!snow && !ice) continue;
            if (world.getBiome(top).getTemperature(top) < 0.15F) continue;
            if (raining && RegionalWeather.kindAt(world, top) == WeatherKind.SNOW) continue;
            if (snow) world.setBlockToAir(top);
            else world.setBlockState(below, Blocks.WATER.getDefaultState());
        }
    }

    /** /necro_weather: forces a kind for the whole world, or draws new regions. */
    static void force(World overworld, int kind) {
        WeatherState state = WeatherState.get(overworld);
        state.forced = kind;
        state.markDirty();
        apply(overworld);
    }

    static void reroll(World overworld) {
        WeatherState state = WeatherState.get(overworld);
        state.epoch++;
        state.markDirty();
        apply(overworld);
    }
}
