package studio.osx2.necrocraft;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Separate saved data: legacy rune rooms retain their coordinates, blocks and schema.
 * A survey is recorded only for one candidate per cell; it is not a search of saved chunks.
 * All access is on this World's server thread.
 */
public final class RuneTempleIndex extends WorldSavedData {
    private static final String KEY = "necro_rune_temples";
    private final Map<Long, Integer> surveys = new HashMap<>();
    // A new decoration may use only footprint parts first observed by this release.
    private final Map<Long, Integer> freshFlameSurveys = new HashMap<>();
    private final Map<Long, Site> sites = new HashMap<>();
    private final Map<Long, Site> byChunk = new HashMap<>();
    private final Set<Long> occupiedCells = new HashSet<>();
    // Derived from the finished Sites ledger, including sites discovered by another player.
    private final Map<Long, Site> wideByCell = new HashMap<>();
    private final Map<Long, WideBuild> building = new HashMap<>();
    private final Set<Long> buildingCells = new HashSet<>();
    private static final int WIDE_MASK = 0xffff, WIDE_COLUMNS = 64 * 64;

    public RuneTempleIndex(String name) { super(name); }

    static RuneTempleIndex get(WorldServer world) {
        RuneTempleIndex data = (RuneTempleIndex)world.getPerWorldStorage().getOrLoadData(RuneTempleIndex.class, KEY);
        if (data == null) {
            data = new RuneTempleIndex(KEY);
            world.getPerWorldStorage().setData(KEY, data);
        }
        return data;
    }

    static final class Site {
        final BlockPos origin;
        final int meta, layout;
        final NBTTagCompound state;
        Site(BlockPos origin, int meta, NBTTagCompound state) { this(origin,meta,state,1); }
        Site(BlockPos origin, int meta, NBTTagCompound state, int layout) {
            this.origin = origin.toImmutable();
            this.meta = meta;
            this.state = state;
            this.layout = layout;
        }
        RuneTempleArchitecture.Plan plan() { return RuneTempleArchitecture.get(meta,layout); }
        BlockPos at(BlockPos local) { return origin.add(local); }
    }

    static final class WideBuild {
        static final int CLASSIC = 0, GOTHIC_FLAME = 1;
        final BlockPos origin;
        final int meta, decoration;
        final byte[] foundation;
        int cursor;
        boolean gateSealed;
        long startedTick=-1L,startedNanos;
        WideBuild(BlockPos origin,int meta,byte[] foundation) {
            this(origin,meta,foundation,CLASSIC);
        }
        WideBuild(BlockPos origin,int meta,byte[] foundation,int decoration) {
            if(foundation.length!=WIDE_COLUMNS)throw new IllegalArgumentException("Expected 64x64 foundation");
            if(!supportedDecoration(meta,decoration))throw new IllegalArgumentException("Unknown temple decoration");
            this.origin=origin.toImmutable();
            this.meta=meta;
            this.foundation=foundation.clone();
            this.decoration=decoration;
        }
        static boolean supportedDecoration(int meta,int decoration) {
            return decoration==CLASSIC || meta==8 && decoration==GOTHIC_FLAME;
        }
    }
    private static long cell(int cx,int cz) {
        return ChunkPos.asLong(RuneTemplePlacement.cellForChunk(cx),RuneTemplePlacement.cellForChunk(cz));
    }
    private static long chunk(BlockPos origin){return ChunkPos.asLong(origin.getX()>>4,origin.getZ()>>4);}
    private static boolean aligned(BlockPos pos) { return (pos.getX()&15)==0&&(pos.getZ()&15)==0; }
    boolean occupiedCell(int cellX,int cellZ) { return occupiedCells.contains(ChunkPos.asLong(cellX,cellZ)); }
    WideBuild buildAt(int cx,int cz) { return building.get(ChunkPos.asLong(cx,cz)); }
    void start(WideBuild b) {
        if(registerBuild(b))markDirty();
    }
    private boolean registerBuild(WideBuild b) {
        if(!aligned(b.origin)||!RuneTempleArchitecture.supported(b.meta))return false;
        long key=chunk(b.origin),owner=cell(b.origin.getX()>>4,b.origin.getZ()>>4);
        if(occupiedCells.contains(owner)||building.containsKey(key)||buildingCells.contains(owner))return false;
        building.put(key,b);
        buildingCells.add(owner);
        return true;
    }

    private void register(Site site) {
        int cx=site.origin.getX()>>4, cz=site.origin.getZ()>>4;
        sites.put(ChunkPos.asLong(cx,cz),site);
        long owner=cell(cx,cz);
        occupiedCells.add(owner);
        if(site.layout==2)wideByCell.put(owner,site);
        int span=site.layout==2?4:2;
        for(int x=cx;x<cx+span;x++)for(int z=cz;z<cz+span;z++)byChunk.put(ChunkPos.asLong(x,z),site);
    }
    Site find(BlockPos pos) { return byChunk.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4)); }

    /** Local ledger lookup only. No surveyed, predicted, or in-progress footprints. */
    Site nearestLarge(BlockPos from,int range,Predicate<Site> allowed) {
        int cellSpan=RuneTemplePlacement.SIZE*16;
        int x0=Math.floorDiv(from.getX()-range,cellSpan), x1=Math.floorDiv(from.getX()+range,cellSpan);
        int z0=Math.floorDiv(from.getZ()-range,cellSpan), z1=Math.floorDiv(from.getZ()+range,cellSpan);
        Site best=null;
        long nearest=(long)range*range;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            Site s=wideByCell.get(ChunkPos.asLong(x,z));
            if(s==null||!RuneItem.active(s.meta))continue;
            BlockPos door=s.at(s.plan().entry);
            long dx=(long)door.getX()-from.getX(), dz=(long)door.getZ()-from.getZ();
            long sq=dx*dx+dz*dz;
            if(sq>nearest||(best!=null&&sq==nearest)||!allowed.test(s))continue;
            nearest=sq;best=s;
        }
        return best;
    }

    Site wideSite(int cellX,int cellZ) { return wideByCell.get(ChunkPos.asLong(cellX,cellZ)); }
    /** Test command: treat every chunk of this footprint as freshly seen, so the normal builder may start. */
    void force(int cx,int cz,int meta) {
        long key=ChunkPos.asLong(cx,cz);
        if(sites.containsKey(key)||building.containsKey(key))return;
        surveys.put(key,WIDE_MASK);
        if(meta==8)freshFlameSurveys.put(key,WIDE_MASK);
        markDirty();
    }
    int surveyed(int cx, int cz) { return surveys.getOrDefault(ChunkPos.asLong(cx,cz),0); }
    boolean freshFlameFootprint(int cx,int cz) {
        return freshFlameSurveys.getOrDefault(ChunkPos.asLong(cx,cz),0)==WIDE_MASK;
    }
    void observe(int cx,int cz,int bit) { observe(cx,cz,bit,false); }
    void observe(int cx,int cz,int bit,boolean newFlameChunk) {
        long key=ChunkPos.asLong(cx,cz);
        int prior=surveys.getOrDefault(key,0);
        if(bit<=0||(bit&~WIDE_MASK)!=0||prior<0||sites.containsKey(key)||(prior&bit)!=0)return;
        surveys.put(key,prior|bit);
        if(newFlameChunk)freshFlameSurveys.merge(key,bit,(a,b)->a|b);
        markDirty();
    }
    void reject(int cx,int cz) {
        long key=ChunkPos.asLong(cx,cz);
        if(sites.containsKey(key)||building.containsKey(key)||surveys.getOrDefault(key,0)<0)return;
        surveys.put(key,-1);
        freshFlameSurveys.remove(key);
        markDirty();
    }
    void built(Site site) {
        long key=chunk(site.origin);
        if(sites.containsKey(key))return;
        long cell=cell(site.origin.getX()>>4,site.origin.getZ()>>4);
        if(site.layout==2&&occupiedCells.contains(cell))return;
        register(site);
        if(building.remove(key)!=null)buildingCells.remove(cell);
        surveys.remove(key);
        freshFlameSurveys.remove(key);
        markDirty();
    }
    @Override public void readFromNBT(NBTTagCompound tag) {
        surveys.clear();freshFlameSurveys.clear();sites.clear();byChunk.clear();
        occupiedCells.clear();wideByCell.clear();building.clear();buildingCells.clear();
        NBTTagList pending=tag.getTagList("WideSurvey",10);
        for(int i=0;i<pending.tagCount();i++){
            NBTTagCompound n=pending.getCompoundTagAt(i);
            int mask=n.getInteger("Mask");
            if(mask>=-1&&mask<=WIDE_MASK) {
                long chunk=n.getLong("Chunk");
                surveys.put(chunk,mask);
                int artMask=n.getInteger("FreshFlame");
                if(mask>0&&artMask>0&&(artMask&~mask)==0)freshFlameSurveys.put(chunk,artMask);
            }
        }
        NBTTagList ledger=tag.getTagList("Sites",10);
        for(int i=0;i<ledger.tagCount();i++){
            NBTTagCompound n=ledger.getCompoundTagAt(i);
            int meta=n.getInteger("Meta");
            int layout=n.hasKey("Layout",99)?n.getInteger("Layout"):1;
            if(!RuneTempleArchitecture.supported(meta)||(layout!=1&&layout!=2))continue;
            BlockPos origin=BlockPos.fromLong(n.getLong("Origin"));
            if(!aligned(origin))continue;
            register(new Site(origin,meta,n.getCompoundTag("Trial"),layout));
        }
        NBTTagList builds=tag.getTagList("Building",10);
        for(int i=0;i<builds.tagCount();i++){
            NBTTagCompound n=builds.getCompoundTagAt(i);
            byte[] foundation=n.getByteArray("Foundation");
            int meta=n.getInteger("Meta"),decoration=n.getInteger("Decoration");
            if(foundation.length!=WIDE_COLUMNS||!WideBuild.supportedDecoration(meta,decoration))continue;
            registerBuild(new WideBuild(BlockPos.fromLong(n.getLong("Origin")),meta,foundation,decoration));
        }
    }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList pending=new NBTTagList(),ledger=new NBTTagList(),builds=new NBTTagList();
        for(Map.Entry<Long,Integer> s:surveys.entrySet()){
            NBTTagCompound n=new NBTTagCompound();n.setLong("Chunk",s.getKey());n.setInteger("Mask",s.getValue());
            int artMask=freshFlameSurveys.getOrDefault(s.getKey(),0);
            if(artMask!=0)n.setInteger("FreshFlame",artMask);
            pending.appendTag(n);
        }
        for(Site s:sites.values()){
            NBTTagCompound n=new NBTTagCompound();
            n.setLong("Origin",s.origin.toLong());n.setInteger("Meta",s.meta);n.setTag("Trial",s.state.copy());
            if(s.layout!=1)n.setInteger("Layout",s.layout);
            ledger.appendTag(n);
        }
        for(WideBuild b:building.values()){
            NBTTagCompound n=new NBTTagCompound();
            n.setLong("Origin",b.origin.toLong());n.setInteger("Meta",b.meta);
            if(b.decoration!=WideBuild.CLASSIC)n.setInteger("Decoration",b.decoration);
            n.setByteArray("Foundation",b.foundation.clone());builds.appendTag(n);
        }
        tag.setInteger("Version",2);tag.removeTag("Survey");
        tag.setTag("WideSurvey",pending);tag.setTag("Sites",ledger);tag.setTag("Building",builds);return tag;
    }
}
