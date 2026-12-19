package studio.osx2.necrocraft.weather;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

/** Saved with the Overworld: which spell of weather this is (the regions are drawn anew for each) and a forced kind. */
public class WeatherState extends WorldSavedData {
    static final String NAME = "necrocraft_weather";
    int epoch;
    int forced = -1;

    public WeatherState(String name) { super(name); }

    static WeatherState get(World world) {
        WeatherState s = (WeatherState) world.getPerWorldStorage().getOrLoadData(WeatherState.class, NAME);
        if (s == null) {
            s = new WeatherState(NAME);
            world.getPerWorldStorage().setData(NAME, s);
        }
        return s;
    }

    @Override public void readFromNBT(NBTTagCompound nbt) {
        epoch = nbt.getInteger("epoch");
        forced = nbt.hasKey("forced") ? nbt.getInteger("forced") : -1;
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setInteger("epoch", epoch);
        nbt.setInteger("forced", forced);
        return nbt;
    }
}
