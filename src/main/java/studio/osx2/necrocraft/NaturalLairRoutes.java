package studio.osx2.necrocraft;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

public final class NaturalLairRoutes extends WorldSavedData {
    private static final String NAME = "necrocraft_natural_lair_routes";
    private final Map<LairPortalKind, Route> routes = new EnumMap<>(LairPortalKind.class);
    private LairPortalKind next = LairPortalKind.STANDARD;
    // Keep the old tower's saved address; new gates use this separate destination.
    @Nullable private Route necromancerCrown;
    @Nullable private Route necromancerSpire;
    @Nullable private Route necromancerVestibule;

    @Nullable Route vestibuleRoute(){return necromancerVestibule;}
    void recordVestibule(Route route){necromancerVestibule=route;markDirty();}

    @Nullable Route spireRoute() {return necromancerSpire;}

    void recordSpire(Route route) {necromancerSpire=route; markDirty();}

    @Nullable Route crownRoute() { return necromancerCrown; }

    void recordCrown(Route route) {
        necromancerCrown = route;
        markDirty();
    }

    public NaturalLairRoutes(String name) { super(name); }

    static NaturalLairRoutes get(WorldServer world) {
        NaturalLairRoutes data = (NaturalLairRoutes) world.getPerWorldStorage().getOrLoadData(NaturalLairRoutes.class, NAME);
        if (data == null) {
            data = new NaturalLairRoutes(NAME);
            world.getPerWorldStorage().setData(NAME, data);
        }
        return data;
    }

    LairPortalKind next() { return next; }

    /** After this portal the next one in turn will be offered. */
    void chose(LairPortalKind kind) {
        int at = 0;
        for (int i = 0; i < LairPortalKind.NATURAL.length; i++) if (LairPortalKind.NATURAL[i] == kind) at = i;
        next = LairPortalKind.NATURAL[(at + 1) % LairPortalKind.NATURAL.length];
        markDirty();
    }

    @Nullable Route route(LairPortalKind kind) { return routes.get(kind); }

    Route record(LairPortalKind kind, BlockPos entry, EnumFacing facing) {
        Route route = new Route(entry, facing);
        routes.put(kind, route);
        markDirty();
        return route;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        next = LairPortalKind.byId(nbt.getString("Next"));
        routes.clear();
        necromancerCrown = null;
        necromancerSpire = null;
        necromancerVestibule = null;
        if(nbt.hasKey("NecromancerVestibule",10)){
            NBTTagCompound row=nbt.getCompoundTag("NecromancerVestibule");
            necromancerVestibule=new Route(BlockPos.fromLong(row.getLong("Entry")),EnumFacing.getHorizontal(row.getInteger("Facing")));
        }
        if (nbt.hasKey("NecromancerSpire",10)) {
            NBTTagCompound row=nbt.getCompoundTag("NecromancerSpire");
            necromancerSpire=new Route(BlockPos.fromLong(row.getLong("Entry")),EnumFacing.getHorizontal(row.getInteger("Facing")));
        }
        if (nbt.hasKey("NecromancerCrown", 10)) {
            NBTTagCompound row = nbt.getCompoundTag("NecromancerCrown");
            necromancerCrown = new Route(BlockPos.fromLong(row.getLong("Entry")), EnumFacing.getHorizontal(row.getInteger("Facing")));
        }
        for (LairPortalKind kind : LairPortalKind.values()) {
            if (!nbt.hasKey(kind.id, 10)) continue;
            NBTTagCompound route = nbt.getCompoundTag(kind.id);
            routes.put(kind, new Route(BlockPos.fromLong(route.getLong("Entry")), EnumFacing.getHorizontal(route.getInteger("Facing"))));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setString("Next", next.id);
        for (Map.Entry<LairPortalKind, Route> saved : routes.entrySet()) {
            Route route = saved.getValue();
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("Entry", route.entry.toLong());
            row.setInteger("Facing", route.facing.getHorizontalIndex());
            nbt.setTag(saved.getKey().id, row);
        }
        if (necromancerCrown != null) {
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("Entry", necromancerCrown.entry.toLong());
            row.setInteger("Facing", necromancerCrown.facing.getHorizontalIndex());
            nbt.setTag("NecromancerCrown", row);
        }
        if (necromancerSpire!=null) {
            NBTTagCompound row=new NBTTagCompound();
            row.setLong("Entry",necromancerSpire.entry.toLong());
            row.setInteger("Facing",necromancerSpire.facing.getHorizontalIndex());
            nbt.setTag("NecromancerSpire",row);
        }
        if(necromancerVestibule!=null){
            NBTTagCompound row=new NBTTagCompound();
            row.setLong("Entry",necromancerVestibule.entry.toLong());
            row.setInteger("Facing",necromancerVestibule.facing.getHorizontalIndex());
            nbt.setTag("NecromancerVestibule",row);
        }
        return nbt;
    }

    static final class Route {
        final BlockPos entry;
        final EnumFacing facing;

        Route(BlockPos entry, EnumFacing facing) {
            this.entry = entry;
            this.facing = facing;
        }
    }
}
