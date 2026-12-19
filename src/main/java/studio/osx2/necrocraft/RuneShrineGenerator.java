package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Large temples are placed only inside fresh, already populated chunks. No stage requests a chunk.
 * Each cell has a zone and a ranked list of spots in it; the first spot whose ground suits the temple gets it.
 */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RuneShrineGenerator implements IWorldGenerator {
    private static final Logger LOG=LogManager.getLogger("NecroCraft/RuneTemples");
    private static final String NEW="NecroTempleEpoch";
    private static final int MIN_OLD_DISTANCE=192, SPAN=RuneTempleBigBuilder.SPAN, SIDE=SPAN>>4;
    private static final int EPOCH=2, PROBE_COLUMNS=108, DRAW_COLUMNS=84, CHANGES_PER_TICK=720;
    private static final Map<WorldServer,Survey> READYING=new WeakHashMap<>();
    // ChunkDataEvent.Load can run during asynchronous disk IO. Identity keys live as long as the loaded chunk.
    private static final Map<Chunk,Boolean> LEGACY=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<WorldServer,Map<Long,List<RuneTemplePlacement.Candidate>>> CACHE=new WeakHashMap<>();

    private static final class GothicFlamePlan {
        static final RuneTempleArchitecture.Plan PLAN=RuneTempleGothicFlame.plan().finish();
    }

    /** Build-only decoration. Finished Sites retain the original trial blueprint and layout ID. */
    static RuneTempleArchitecture.Plan constructionPlan(int meta,int decoration) {
        if(!RuneTempleIndex.WideBuild.supportedDecoration(meta,decoration))return null;
        return decoration==RuneTempleIndex.WideBuild.GOTHIC_FLAME
            ?GothicFlamePlan.PLAN:RuneTempleArchitecture.get(meta,2);
    }

    private static boolean overworld(World w) {
        return w instanceof WorldServer&&w.provider.getDimension()==0&&w.getWorldType()!=WorldType.FLAT;
    }
    private static boolean band(int x,int z) {
        return freshBand(x)&&freshBand(z);
    }

    private static boolean freshBand(int chunk) {
        int local=Math.floorMod(chunk,RuneTemplePlacement.SIZE);
        return local>=RuneTemplePlacement.LOW && local<=RuneTemplePlacement.HIGH+SIDE-1;
    }

    @SubscribeEvent public static void loaded(ChunkDataEvent.Load e) {
        Chunk c=e.getChunk();
        if(overworld(e.getWorld())&&band(c.x,c.z)&&e.getData().getInteger(NEW)!=EPOCH)LEGACY.put(c,true);
    }
    @SubscribeEvent public static void saved(ChunkDataEvent.Save e) {
        Chunk c=e.getChunk();
        if(overworld(e.getWorld())&&band(c.x,c.z)&&!LEGACY.containsKey(c))e.getData().setInteger(NEW,EPOCH);
    }

    /** The ranked spots of a cell, best first; empty when the whole zone is sea or swamp. */
    static List<RuneTemplePlacement.Candidate> zone(WorldServer w,int cellX,int cellZ) {
        Map<Long,List<RuneTemplePlacement.Candidate>> cp=CACHE.computeIfAbsent(w,key->new LinkedHashMap<Long,List<RuneTemplePlacement.Candidate>>(32,.75F,true){
            @Override protected boolean removeEldestEntry(Map.Entry<Long,List<RuneTemplePlacement.Candidate>> eldest){return size()>128;}
        });
        long key=ChunkPos.asLong(cellX,cellZ);
        List<RuneTemplePlacement.Candidate> known=cp.get(key);
        if(known!=null)return known;
        BiomeProvider bp=w.getBiomeProvider();
        List<RuneTemplePlacement.Candidate> all=Collections.unmodifiableList(
            RuneTemplePlacement.pickAll(w.getSeed(),cellX,cellZ,(meta,cx,cz)->climate(w,bp,meta,cx,cz)));
        cp.put(key,all);return all;
    }
    static RuneTemplePlacement.Candidate candidate(WorldServer w,int cellX,int cellZ) {
        List<RuneTemplePlacement.Candidate> all=zone(w,cellX,cellZ);
        return all.isEmpty()?null:all.get(0);
    }
    private static boolean type(Biome b,Type t){return BiomeDictionary.hasType(b,t);}
    private static boolean sea(Biome b){return type(b,Type.OCEAN)||type(b,Type.RIVER)||type(b,Type.WATER);}
    private static int climate(WorldServer w,BiomeProvider bp,int meta,int cx,int cz) {
        long xx=(long)cx*16,zz=(long)cz*16;
        if(xx < -29999968||xx > 29999895||zz < -29999968||zz > 29999895)return -1;
        BlockPos corner=new BlockPos((int)xx,64,(int)zz),center=corner.add(SPAN/2-1,0,SPAN/2-1);
        if(!w.getWorldBorder().contains(corner)||!w.getWorldBorder().contains(corner.add(SPAN-1,0,SPAN+1)))return -1;
        Biome b=bp.getBiome(center,Biomes.PLAINS);
        if(sea(b)||type(b,Type.SWAMP))return -1;
        int score=10;
        for(int x:new int[]{7,SPAN-8})for(int z:new int[]{7,SPAN-8}){
            Biome edge=bp.getBiome(corner.add(x,0,z),Biomes.PLAINS);
            if(sea(edge)||type(edge,Type.SWAMP))return -1;
            if(edge==b)score+=2; // Avoid straddling sharp terrain, not simply repainting on wet ground.
        }
        switch(meta){
            case 4: // A keep above a broad valley.
                if(type(b,Type.PLAINS)||type(b,Type.SAVANNA))score+=30;
                else if(type(b,Type.HILLS))score+=8;
                break;
            case 5: // Find land on the bank, never put the building in the river.
                for(int i:new int[]{-52,52}){
                    if(type(bp.getBiome(center.add(i,0,0),Biomes.PLAINS),Type.RIVER))score+=20;
                    if(type(bp.getBiome(center.add(0,0,i),Biomes.PLAINS),Type.RIVER))score+=20;
                }
                break;
            case 6:
                if(type(b,Type.MOUNTAIN)||type(b,Type.HILLS))score+=25;
                if(b.getBaseHeight()>=.38F)score+=5;
                if(b.getHeightVariation()>.55F)score-=7; // seek a real ledge, not a sheer mountainside
                break;
            case 7:
                if(type(b,Type.SNOWY))score+=30;else if(type(b,Type.COLD))score+=15;
                break;
            case 8:
                if(type(b,Type.MESA))score+=30;else if(type(b,Type.SANDY)||type(b,Type.DRY))score+=20;
                break;
            case 9:
                if(type(b,Type.FOREST))score+=30;else if(type(b,Type.JUNGLE))score+=8;
                break;
            case 12:
                if(type(b,Type.SANDY)||type(b,Type.DRY))score+=26;else if(type(b,Type.PLAINS))score+=9;
                break;
            case 15:
                if(type(b,Type.HILLS)||type(b,Type.FOREST))score+=16;
                break;
            default:return -1;
        }
        return score;
    }

    @Override public void generate(Random ignored,int cx,int cz,World world,IChunkGenerator generator,IChunkProvider provider) {
        if(!overworld(world)||!band(cx,cz))return;
        WorldServer w=(WorldServer)world;
        Chunk actual=w.getChunkProvider().getLoadedChunk(cx,cz);
        if(actual==null||LEGACY.containsKey(actual))return; // Never cause cascading world generation.
        RuneTempleIndex.get(w).markFresh(cx,cz);
    }
    private static boolean contains(RuneTemplePlacement.Candidate c,int x,int z) {
        return c!=null&&x>=c.cx&&x<c.cx+SIDE&&z>=c.cz&&z<c.cz+SIDE;
    }
    // Before a build, player changes stop the survey. During the brief, visible assembly
    // only that fresh 64x64 footprint is protected; old sites and completed sites are unaffected.
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void placed(BlockEvent.PlaceEvent e) {
        boolean stop=edited(e.getWorld(),e.getPos());
        if(e instanceof BlockEvent.MultiPlaceEvent){
            for(net.minecraftforge.common.util.BlockSnapshot b:((BlockEvent.MultiPlaceEvent)e).getReplacedBlockSnapshots())
                stop|=edited(e.getWorld(),b.getPos());
        }
        if(stop)e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void broken(BlockEvent.BreakEvent e) {
        if(edited(e.getWorld(),e.getPos()))e.setCanceled(true);
    }
    private static boolean edited(World world,BlockPos at) {
        int cx=at.getX()>>4,cz=at.getZ()>>4;
        if(!overworld(world)||!band(cx,cz))return false;
        WorldServer w=(WorldServer)world;
        RuneTempleIndex data=RuneTempleIndex.get(w);
        RuneTempleIndex.WideBuild work=data.buildingInCell(RuneTemplePlacement.cellForChunk(cx),RuneTemplePlacement.cellForChunk(cz));
        if(work!=null){
            int bx=work.origin.getX()>>4,bz=work.origin.getZ()>>4;
            if(cx>=bx&&cx<bx+SIDE&&cz>=bz&&cz<bz+SIDE)return true;
        }
        data.unfresh(cx,cz); // a player's own work: no temple will ever be built over it
        return false;
    }
    private static boolean closeBand(int chunk) {
        int here=Math.floorMod(chunk,RuneTemplePlacement.SIZE);
        return here>=RuneTemplePlacement.LOW-7&&here<=RuneTemplePlacement.HIGH+SIDE+7;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void place(TickEvent.WorldTickEvent e) {
        if(e.phase!=TickEvent.Phase.END||!overworld(e.world)||e.world.playerEntities.isEmpty())return;
        WorldServer w=(WorldServer)e.world;
        Survey scanning=READYING.get(w);
        if(scanning!=null){
            if(advance(w,scanning))return;
            READYING.remove(w); // A departed player or edited footprint never blocks other candidate regions.
        }
        // Existing saved build journals are processed every tick if a nearby player has loaded the site.
        for(EntityPlayer player:w.playerEntities){
            if(player.isSpectator())continue;
            int px=MathHelper.floor(player.posX),pz=MathHelper.floor(player.posZ);
            int cx=px>>4,cz=pz>>4;
            if(!closeBand(cx)||!closeBand(cz))continue;
            int cellX=RuneTemplePlacement.cellForChunk(cx),cellZ=RuneTemplePlacement.cellForChunk(cz);
            RuneTempleIndex data=RuneTempleIndex.get(w);
            RuneTempleIndex.WideBuild work=data.buildingInCell(cellX,cellZ);
            if(work!=null){
                RuneTemplePlacement.Candidate site=new RuneTemplePlacement.Candidate(work.origin.getX()>>4,work.origin.getZ()>>4,work.meta);
                RuneTempleArchitecture.Plan plan=constructionPlan(work.meta,work.decoration);
                if(near(site,px,pz)&&plan!=null&&ready(w,site,plan,false)&&draw(w,data,work,plan))return;
                continue;
            }
            if(w.getTotalWorldTime()%10!=0||data.occupiedCell(cellX,cellZ))continue;
            // Walk down the cell's ranked spots: the first one that is clean, loaded, close and level enough wins.
            int looked=0;
            for(RuneTemplePlacement.Candidate c:zone(w,cellX,cellZ)){
                if(RuneItem.decommissioned(c.meta)||!near(c,px,pz)||data.rejected(c.cx,c.cz)||!data.footprintFresh(c.cx,c.cz))continue;
                int deco=c.meta==8?RuneTempleIndex.WideBuild.GOTHIC_FLAME:RuneTempleIndex.WideBuild.CLASSIC;
                RuneTempleArchitecture.Plan plan=constructionPlan(c.meta,deco);
                if(plan==null||!ready(w,c,plan,true))continue;
                if(++looked>8)break; // the rest next time: a quick look costs a few hundred block reads each
                BlockPos corner=new BlockPos(c.cx<<4,0,c.cz<<4);
                if(RunePuzzleRooms.nearLegacyTemple(w,corner.add(SPAN/2-1,0,SPAN/2-1),MIN_OLD_DISTANCE)){
                    data.reject(c.cx,c.cz);continue;
                }
                Survey next=look(w,c,corner,plan,deco);
                if(next==null){
                    data.reject(c.cx,c.cz);
                    LOG.debug("RUNE_TEMPLE_SPOT_REFUSED meta={} cx={} cz={} reason={}",c.meta,c.cx,c.cz,why);
                    continue;
                }
                LOG.info("RUNE_TEMPLE_SPOT meta={} cx={} cz={} floor={}",c.meta,c.cx,c.cz,next.origin.getY());
                READYING.put(w,next);
                return;
            }
        }
    }
    /** The approach and a coarse grid of the ground, read from the loaded chunks; the full survey follows only for a spot that passes. */
    private static Survey look(WorldServer w,RuneTemplePlacement.Candidate c,BlockPos nw,
                               RuneTempleArchitecture.Plan model,int decoration) {
        Survey s=begin(w,c,nw,model,decoration);
        if(s==null||model.buried)return s;
        int floor=s.origin.getY();
        for(int x=0;x<SPAN;x+=4)for(int z=0;z<SPAN;z+=4){
            int base=bottom(model,x,z);
            if(base==Integer.MAX_VALUE||base>6)continue; // overhangs rest on the building, not on the ground
            int surface=surface(w,nw.add(x,0,z));
            if(surface<0){why="water";return null;}
            if(surface<floor-18||surface>floor+20){why="slope:"+(surface-floor);return null;}
        }
        return s;
    }
    private static boolean near(RuneTemplePlacement.Candidate c,int x,int z){
        return Math.abs((c.cx<<4)+SPAN/2-1-x)<=106 && Math.abs((c.cz<<4)+SPAN/2-1-z)<=106;
    }
    private static boolean watching(WorldServer w,RuneTemplePlacement.Candidate c){
        for(EntityPlayer p:w.playerEntities)if(!p.isSpectator()&&near(c,MathHelper.floor(p.posX),MathHelper.floor(p.posZ)))return true;
        return false;
    }
    private static void reject(RuneTempleIndex d,RuneTemplePlacement.Candidate c,String reason) {
        d.reject(c.cx,c.cz);
        LOG.info("RUNE_TEMPLE_SKIPPED meta={} cx={} cz={} reason={}",c.meta,c.cx,c.cz,reason);
    }
    private static boolean ready(WorldServer w,RuneTemplePlacement.Candidate c,RuneTempleArchitecture.Plan plan,boolean fresh) {
        // The west/north population halo spans the starts of ordinary tree/structure decorators that reach into the site.
        // The south approach is read only outside the footprint. No get-or-create calls are made.
        for(int x=c.cx-1;x<c.cx+SIDE;x++)for(int z=c.cz-1;z<c.cz+SIDE;z++){
            Chunk ch=w.getChunkProvider().getLoadedChunk(x,z);
            if(ch==null||!ch.isTerrainPopulated())return false;
            if(contains(c,x,z)&&LEGACY.containsKey(ch)){
                if(fresh)reject(RuneTempleIndex.get(w),c,"legacy-footprint");
                return false;
            }
        }
        int x0=((c.cx<<4)+plan.entry.getX()-1)>>4, x1=((c.cx<<4)+plan.entry.getX()+1)>>4;
        for(int x=x0;x<=x1;x++)if(w.getChunkProvider().getLoadedChunk(x,c.cz+SIDE)==null)return false;
        return true;
    }

    /** Why the last begin()/depth() said no; read by the caller for the log. Server thread only. */
    private static String why="";

    private static boolean rock(IBlockState s) {
        Block b=s.getBlock();
        return b==Blocks.GRASS||b==Blocks.DIRT||b==Blocks.STONE||b==Blocks.SAND||b==Blocks.GRAVEL
            ||b==Blocks.SANDSTONE||b==Blocks.RED_SANDSTONE||b==Blocks.CLAY||b==Blocks.HARDENED_CLAY
            ||b==Blocks.STAINED_HARDENED_CLAY||b==Blocks.MYCELIUM||b==Blocks.SNOW
            ||b==Blocks.ICE||b==Blocks.PACKED_ICE||b instanceof BlockOre;
    }
    private static boolean foliage(IBlockState s) {
        Block b=s.getBlock();
        return b==Blocks.AIR||b==Blocks.TALLGRASS||b==Blocks.YELLOW_FLOWER||b==Blocks.RED_FLOWER
            ||b==Blocks.DOUBLE_PLANT||b==Blocks.SNOW_LAYER||b==Blocks.DEADBUSH||b==Blocks.VINE
            ||b==Blocks.LOG||b==Blocks.LOG2||b==Blocks.LEAVES||b==Blocks.LEAVES2
            ||b==Blocks.BROWN_MUSHROOM||b==Blocks.RED_MUSHROOM||b==Blocks.BROWN_MUSHROOM_BLOCK||b==Blocks.RED_MUSHROOM_BLOCK
            ||b==Blocks.CACTUS||b==Blocks.REEDS||b==Blocks.COCOA;
    }
    private static boolean natural(WorldServer w,BlockPos p,IBlockState s) {
        return !s.getMaterial().isLiquid()&&(rock(s)||foliage(s))&&w.getTileEntity(p)==null;
    }
    private static int surface(WorldServer w,BlockPos col) {
        BlockPos p=w.getHeight(col).down();
        for(int i=0;i<28&&p.getY()>3;i++,p=p.down()){
            IBlockState s=w.getBlockState(p);
            if(rock(s)&&w.getTileEntity(p)==null)return p.getY();
            if(!foliage(s))return -1;
        }
        return -1;
    }
    private static boolean passable(IBlockState s){
        return s.getMaterial()==Material.AIR||foliage(s)&&!s.getMaterial().blocksMovement()&&s.getBlock()!=Blocks.CACTUS;
    }
    private static final class Survey {
        final RuneTemplePlacement.Candidate course;
        final RuneTempleArchitecture.Plan model;
        final BlockPos origin;
        final int decoration;
        final byte[] foundation=new byte[SPAN*SPAN];
        int cursor;
        Survey(RuneTemplePlacement.Candidate course,RuneTempleArchitecture.Plan plan,BlockPos origin,int decoration){
            this.course=course;this.model=plan;this.origin=origin;this.decoration=decoration;
        }
    }
    private static Survey begin(WorldServer w,RuneTemplePlacement.Candidate c,BlockPos nw,
                                RuneTempleArchitecture.Plan model,int decoration) {
        if(!w.getWorldBorder().contains(nw)||!w.getWorldBorder().contains(nw.add(SPAN-1,0,SPAN+1))){why="border";return null;}
        int[] lane=new int[3]; int open=0;
        for(int i=-1;i<=1;i++){
            BlockPos end=nw.add(model.entry.getX()+i,0,SPAN);
            int h=surface(w,end);
            if(h<5){why="approach-no-ground";return null;}
            lane[i+1]=h;
            if(passable(w.getBlockState(end.up(h+1)))&&passable(w.getBlockState(end.up(h+2))))open++;
        }
        Arrays.sort(lane);
        int floor=lane[1];
        if(open==0){why="approach-blocked";return null;}
        if(lane[2]-lane[0]>4){why="approach-steep";return null;}
        if(floor+model.minY<6||floor+model.maxY>=w.getActualHeight()-2){why="height";return null;}
        return new Survey(c,model,nw.up(floor),decoration);
    }
    private static boolean advance(WorldServer w,Survey s){
        RuneTempleIndex data=RuneTempleIndex.get(w);
        RuneTemplePlacement.Candidate c=s.course;
        if(RuneItem.decommissioned(c.meta)||!watching(w,c)||!data.footprintFresh(c.cx,c.cz)||!ready(w,c,s.model,true))return false;
        int stop=Math.min(SPAN*SPAN,s.cursor+PROBE_COLUMNS);
        for(;s.cursor<stop;s.cursor++){
            int x=s.cursor/SPAN,z=s.cursor%SPAN;
            int depth=depth(w,s.origin,s.model,x,z);
            if(depth<0){reject(data,c,"unsafe-grade-or-obstruction("+why+")");return false;}
            s.foundation[s.cursor]=(byte)depth;
        }
        if(s.cursor==SPAN*SPAN){
            data.start(new RuneTempleIndex.WideBuild(s.origin,c.meta,s.foundation,s.decoration));
            READYING.remove(w);
        }
        return true;
    }
    private static int bottom(RuneTempleArchitecture.Plan model,int x,int z){
        for(int y=model.minY;y<=model.maxY;y++){
            IBlockState future=model.blockAt(x,y,z);
            if(future!=null&&future.getMaterial().blocksMovement())return y;
        }
        return Integer.MAX_VALUE;
    }
    private static int depth(WorldServer w,BlockPos origin,RuneTempleArchitecture.Plan model,int x,int z){
        BlockPos column=origin.add(x,0,z);
        int base=Integer.MAX_VALUE;
        for(int y=model.minY;y<=model.maxY;y++){
            IBlockState future=model.blockAt(x,y,z);
            if(future==null)continue;
            BlockPos b=column.up(y);
            IBlockState old=w.getBlockState(b);
            // Fluid may be sealed behind an underground foundation, but cannot remain in carved walkways.
            if(old.getMaterial().isLiquid()&&(!model.buried||!future.getMaterial().blocksMovement())){why="water";return -1;}
            if(!old.getMaterial().isLiquid()&&!natural(w,b,old)){why="foreign:"+old.getBlock().getRegistryName();return -1;}
            if(base==Integer.MAX_VALUE&&future.getMaterial().blocksMovement())base=y;
        }
        // Eaves and canopy overhangs are supported by the actual building, not filled with pillars.
        if(base==Integer.MAX_VALUE||base>6)return 0;
        BlockPos foot=column.up(base);
        if(!model.buried){
            int surface=surface(w,column);
            if(surface<origin.getY()-18||surface>origin.getY()+20){why="slope:"+(surface-origin.getY());return -1;}
        }
        for(int d=1;d<=24;d++){
            BlockPos b=foot.down(d);
            if(b.getY()<4)break;
            IBlockState old=w.getBlockState(b);
            if(rock(old)&&w.getTileEntity(b)==null)return d-1;
            if(!natural(w,b,old))break;
        }
        // A roof spanning a natural underground pocket is safe; no freestanding sky platforms.
        if(model.buried)return 0;
        why="no-ground";
        return -1;
    }
    private static boolean occupied(WorldServer w,BlockPos column,RuneTempleArchitecture.Plan model,int x,int z,int depth){
        for(EntityPlayer p:w.playerEntities){
            if(p.isSpectator()||Math.abs(p.posX-column.getX()-.5)>1.1||Math.abs(p.posZ-column.getZ()-.5)>1.1)continue;
            int lo=Math.max(model.minY-depth,MathHelper.floor(p.getEntityBoundingBox().minY)-column.getY()-1);
            int hi=Math.min(model.maxY,MathHelper.floor(p.getEntityBoundingBox().maxY)-column.getY()+1);
            int base=depth>0?bottom(model,x,z):Integer.MAX_VALUE;
            for(int y=lo;y<=hi;y++){
                IBlockState f=model.blockAt(x,y,z);
                if(f==null&&depth>0&&y>=base-depth&&y<base)f=Blocks.STONE.getDefaultState();
                if(f!=null&&f.getMaterial().blocksMovement()&&w.getBlockState(column.up(y))!=f)return true;
            }
        }
        return false;
    }
    private static boolean insideConstruction(WorldServer w,BlockPos o,RuneTempleArchitecture.Plan model) {
        AxisAlignedBB area=new AxisAlignedBB(o.getX(),o.getY()+model.minY-1,o.getZ(),
            o.getX()+SPAN,o.getY()+model.maxY+2,o.getZ()+SPAN);
        for(EntityPlayer p:w.playerEntities)
            if(p.isEntityAlive()&&!p.isSpectator()&&p.getEntityBoundingBox().intersects(area))return true;
        return false;
    }
    private static boolean gateVoxel(RuneTempleArchitecture.Plan model,int x,int y,int z) {
        BlockPos p=model.entry;
        return z==p.getZ()&&Math.abs(x-p.getX())<=2&&y>=p.getY()&&y<p.getY()+4;
    }
    private static IBlockState constructionSeal(int x,int y) {
        return (x==0&&y==2?LairDecor.PLAGUE_LIGHT:LairDecor.PLAGUE_BRICK).getDefaultState();
    }
    private static void seal(WorldServer w,RuneTempleIndex.WideBuild build,RuneTempleArchitecture.Plan model) {
        BlockPos floor=build.origin.add(model.entry);
        // Give the intended approach its physical jambs, threshold and lintel before any other columns.
        for(int dx=-3;dx<=3;dx++)for(int dy=-2;dy<=4;dy++){
            IBlockState block=gateVoxel(model,model.entry.getX()+dx,model.entry.getY()+dy,model.entry.getZ())
                ?constructionSeal(dx,dy):model.blockAt(model.entry.getX()+dx,model.entry.getY()+dy,model.entry.getZ());
            BlockPos at=floor.add(dx,dy,0);
            if(block!=null&&w.getBlockState(at)!=block)w.setBlockState(at,block,2);
        }
        build.gateSealed=true;
    }
    private static boolean unseal(WorldServer w,RuneTempleIndex.WideBuild build,RuneTempleArchitecture.Plan model) {
        BlockPos mouth=build.origin.add(model.entry); boolean changed=false;
        for(int dx=-2;dx<=2;dx++)for(int dy=0;dy<4;dy++){
            BlockPos at=mouth.add(dx,dy,0);
            if(w.getBlockState(at)!=constructionSeal(dx,dy))continue; // never erase an unrelated block
            w.setBlockState(at,Blocks.AIR.getDefaultState(),2);changed=true;
        }
        build.gateSealed=false;
        return changed;
    }
    private static boolean draw(WorldServer w,RuneTempleIndex index,RuneTempleIndex.WideBuild build,RuneTempleArchitecture.Plan model){
        // An entrant can leave after reconnect/teleport. Never close or keep building around someone inside.
        if(insideConstruction(w,build.origin,model)){
            return (build.gateSealed||build.cursor==0)&&unseal(w,build,model);
        }
        if(!build.gateSealed)seal(w,build,model);
        if(build.startedTick<0){
            build.startedTick=w.getTotalWorldTime();build.startedNanos=System.nanoTime();
            LOG.info("RUNE_TEMPLE_BUILD_ACTIVE seed={} meta={} origin={} tick={}",
                w.getSeed(),build.meta,build.origin,build.startedTick);
        }
        int writes=0,start=build.cursor;
        for(;build.cursor<SPAN*SPAN&&build.cursor-start<DRAW_COLUMNS&&writes<CHANGES_PER_TICK;build.cursor++){
            int x=build.cursor/SPAN,z=build.cursor%SPAN,depth=build.foundation[build.cursor]&255;
            BlockPos column=build.origin.add(x,0,z);
            if(occupied(w,column,model,x,z,depth))return build.cursor>start;
            if(depth>0){
                int low=bottom(model,x,z);
                for(int y=low-depth;y<low;y++){
                    BlockPos p=column.up(y);
                    IBlockState support=Blocks.STONE.getDefaultState();
                    if(w.getBlockState(p)!=support){w.setBlockState(p,support,2);writes++;}
                }
            }
            for(int y=model.minY;y<=model.maxY;y++){
                IBlockState f=model.blockAt(x,y,z);
                if(f==null||gateVoxel(model,x,y,z))continue;
                BlockPos p=column.up(y);
                if(w.getBlockState(p)!=f){w.setBlockState(p,f,2);writes++;}
            }
        }
        if(build.cursor<SPAN*SPAN)return true;
        RuneTempleIndex.Site site=new RuneTempleIndex.Site(build.origin,build.meta,new net.minecraft.nbt.NBTTagCompound(),2);
        RuneTempleTrials.initialize(w,site);
        unseal(w,build,model);
        index.built(site);
        BlockPos entry=site.at(model.entry);
        for(EntityPlayer p:w.getEntitiesWithinAABB(EntityPlayer.class,new AxisAlignedBB(build.origin).grow(200,300,200)))
            p.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.rune_temple.built",
                site.at(model.entry).getX(),site.at(model.entry).getZ()),true);
        LOG.info("RUNE_TEMPLE_NATURAL seed={} meta={} origin={},{},{} entry={},{},{} rooms=4 layout=2 span=64",
            w.getSeed(),build.meta,site.origin.getX(),site.origin.getY(),site.origin.getZ(),entry.getX(),entry.getY(),entry.getZ());
        if(build.decoration==RuneTempleIndex.WideBuild.GOTHIC_FLAME)
            LOG.info("RUNE_TEMPLE_FLAME_GOTHIC seed={} origin={} layout=2",w.getSeed(),site.origin);
        LOG.info("RUNE_TEMPLE_BUILD_FINISHED meta={} origin={} ticks={} elapsedMs={}",build.meta,build.origin,
            w.getTotalWorldTime()-build.startedTick,(System.nanoTime()-build.startedNanos)/1000000L);
        return true;
    }
}
