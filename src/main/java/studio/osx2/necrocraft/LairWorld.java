package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

/** The world of the Queens' lairs and the Necromancer's tower: one dark dimension, every dungeon far from the others. */
public final class LairWorld {
    public static final int ID = 7743;
    /** Where the lair of each kind stands: a row of sites, far enough apart for the biggest of them. */
    static final int SPACING = 400;
    static DimensionType type;

    private LairWorld() {}

    static void register() {
        // Kept loaded: a lair is built while nobody is inside it.
        type = DimensionType.register("necro_lairs", "_lairs", ID, LairDimension.class, true);
        DimensionManager.registerDimension(ID, type);
    }

    @Nullable
    static WorldServer get(MinecraftServer server) { return server == null ? null : server.getWorld(ID); }

    static boolean is(net.minecraft.world.World world) { return world.provider.getDimension() == ID; }
}