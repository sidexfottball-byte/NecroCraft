package studio.osx2.necrocraft.weather;

/** What falls from the sky while it rains in vanilla terms. Thunder on top of snow makes a blizzard. */
public enum WeatherKind {
    RAIN, SNOW, DOWNPOUR;

    public static WeatherKind byName(String name) {
        for (WeatherKind k : values()) if (k.name().equalsIgnoreCase(name)) return k;
        return null;
    }
}
