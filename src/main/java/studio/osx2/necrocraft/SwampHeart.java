package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class SwampHeart extends WorldSavedData {
    private static final String NAME="necrocraft_swamp_heart";
    private static final String PROGRESS="NecroCraftHeartRunes";
    private static final int RADIUS=13;
    private final List<Heart> hearts=new ArrayList<>();

    public SwampHeart(String name) {super(name);}

    static Predicate<BlockPos> clearing(World world,BlockPos start) {
        List<BlockPos> centers=new ArrayList<>();
        for(int x=Math.floorDiv(start.getX()-RADIUS-16,96);x<=Math.floorDiv(start.getX()+15+RADIUS-16,96);x++) {
            for(int z=Math.floorDiv(start.getZ()-RADIUS-16,96);z<=Math.floorDiv(start.getZ()+15+RADIUS-16,96);z++) {
                BlockPos center=SwampScenery.heartCenter(x,z,world.getSeed());
                if(Math.abs(center.getX()-start.getX()-8)>RADIUS+8 || Math.abs(center.getZ()-start.getZ()-8)>RADIUS+8) continue;
                if(SwampScenery.zone(center,p->world.getBiomeProvider().getBiome(p)==InfectedSwamp.biome())==SwampScenery.Zone.DEEP)
                    centers.add(center);
            }
        }
        return p->centers.stream().anyMatch(c->Math.abs(p.getX()-c.getX())+Math.abs(p.getZ()-c.getZ())<=RADIUS+3
                && Math.max(Math.abs(p.getX()-c.getX()),Math.abs(p.getZ()-c.getZ()))<=RADIUS);
    }

    static void generate(World world,BlockPos column,Random random) { build(world,column,random,false); }

    /**
     * Builds the Heart at a column. The normal run gives up silently on unsuitable ground, which left the swamp without its
     * Heart; {@code force} builds anyway at sea level, replacing whatever stands there.
     */
    static boolean build(World world,BlockPos column,Random random,boolean force) {
        if(!world.isAreaLoaded(column.add(-12,0,-12),column.add(12,0,12),false)) return false;
        BlockPos center=force?new BlockPos(column.getX(),world.getSeaLevel(),column.getZ()):world.getHeight(column);
        if(!force && Math.abs(center.getY()-world.getSeaLevel())>1) return false;
        Predicate<BlockPos> allowed=p->Math.max(Math.abs(p.getX()-center.getX()),Math.abs(p.getZ()-center.getZ()))<=12
                && (force || world.getBiome(p)==InfectedSwamp.biome());
        Map<BlockPos,IBlockState> plan=SwampScenery.heart(world::getBlockState,allowed,center,random);
        if(plan.isEmpty()) return false;

        Heart heart=new Heart(center,random.nextInt(6));
        IBlockState moss=Blocks.MOSSY_COBBLESTONE.getDefaultState();
        for(int i=0;i<3;i++) {
            BlockPos rune=heart.fragment(i), panel=heart.panel(i);
            for(BlockPos p:new BlockPos[]{rune,rune.north(),rune.down(),rune.down(2),panel,panel.north(),
                    heart.chest(),heart.chest().up(2)}) {
                if(!force && (!allowed.test(p) || !InfectedSwamp.canReplace(world.getBlockState(p))
                        && !(p.getY()<center.getY() && SwampBlocks.soil(world.getBlockState(p).getBlock())))) return false;
            }
            plan.put(rune.down(2),moss);
            plan.put(rune.down(),moss);
            plan.put(rune.north(),moss);
            plan.put(rune,LairDecor.onWall(LairDecor.glyph(heart.glyph(i)),EnumFacing.SOUTH));
            for(int step=1;step<=2;step++) {
                BlockPos ledge=rune.south(step);
                if(!force && (!allowed.test(ledge) || !InfectedSwamp.canReplace(world.getBlockState(ledge))
                        || !InfectedSwamp.canReplace(world.getBlockState(ledge.up())))) return false;
                plan.put(ledge.down(),moss);
                plan.put(ledge,Blocks.AIR.getDefaultState());
                plan.put(ledge.up(),Blocks.AIR.getDefaultState());
            }
            plan.put(panel.north(),moss);
            int symbol=Math.floorMod(heart.rotation+i*2+2,6);
            plan.put(panel,LairDecor.onWall(LairDecor.glyph(symbol),EnumFacing.SOUTH));
        }
        anchorWalls(world,heart,plan);
        heart.wallsInstalled=true;
        plan.put(heart.chest().up(2),SwampBlocks.log(EnumFacing.Axis.X));
        plan.put(heart.chest(),Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING,EnumFacing.EAST));
        plan.forEach((p,state)->world.setBlockState(p,state,2));
        SwampHeart data=data(world,true);
        data.hearts.add(heart);
        data.markDirty();
        return true;
    }

    private final java.util.Map<Long,Integer> tries=new java.util.HashMap<>();

    /**
     * Hearts that never got built (the area was unloaded or the ground unsuitable when the chunk was made) are tried again
     * when a player is near; the fourth try builds it by force.
     */
    @SubscribeEvent public static void rebuildMissing(TickEvent.WorldTickEvent event) {
        World world=event.world;
        if(event.phase!=TickEvent.Phase.END || world.isRemote || world.provider.getDimension()!=0
                || world.getTotalWorldTime()%100!=7 || world.playerEntities.isEmpty() || InfectedSwamp.biome()==null) return;
        SwampHeart data=data(world,true);
        if(data==null) return;
        for(EntityPlayer player:world.playerEntities) {
            for(int cx=Math.floorDiv((int)player.posX-96-16,96);cx<=Math.floorDiv((int)player.posX+96-16,96);cx++) {
                for(int cz=Math.floorDiv((int)player.posZ-96-16,96);cz<=Math.floorDiv((int)player.posZ+96-16,96);cz++) {
                    BlockPos center=SwampScenery.heartCenter(cx,cz,world.getSeed());
                    if(Math.abs(center.getX()-player.posX)>80 || Math.abs(center.getZ()-player.posZ)>80 || data.has(center)) continue;
                    if(SwampScenery.zone(center,p->world.getBiomeProvider().getBiome(p)==InfectedSwamp.biome())!=SwampScenery.Zone.DEEP) continue;
                    long key=center.toLong();
                    int tried=data.tries.getOrDefault(key,0);
                    if(tried>=4) continue;
                    if(!world.isAreaLoaded(center.add(-12,0,-12),center.add(12,0,12),false)) continue;
                    data.tries.put(key,tried+1);
                    build(world,center,new Random(world.getSeed()^key),tried>=3);
                    data.markDirty();
                    return;
                }
            }
        }
    }

    /** Builds the Heart at {@code center} by force; false if the area is not loaded. */
    static boolean forceBuild(World world,BlockPos center) {
        if(!build(world,center,new Random(world.getSeed()^center.toLong()),true)) return false;
        SwampHeart data=data(world,true);
        if(data!=null) data.markDirty();
        return true;
    }

    boolean has(BlockPos center) {
        for(Heart heart:hearts) if(Math.abs(heart.center.getX()-center.getX())<=1 && Math.abs(heart.center.getZ()-center.getZ())<=1) return true;
        return false;
    }

    /** Admin command: the nearest spot (within 600 blocks) where a Heart should stand but does not yet, or null. */
    static BlockPos missingNearest(World world,BlockPos from) {
        SwampHeart data=data(world,false);
        BlockPos best=null;
        for(int cx=Math.floorDiv(from.getX()-600-16,96);cx<=Math.floorDiv(from.getX()+600-16,96);cx++) {
            for(int cz=Math.floorDiv(from.getZ()-600-16,96);cz<=Math.floorDiv(from.getZ()+600-16,96);cz++) {
                BlockPos center=SwampScenery.heartCenter(cx,cz,world.getSeed());
                if(SwampScenery.zone(center,p->world.getBiomeProvider().getBiome(p)==InfectedSwamp.biome())!=SwampScenery.Zone.DEEP) continue;
                if(data!=null && data.has(center)) continue;
                if(best==null || center.distanceSq(from)<best.distanceSq(from)) best=center;
            }
        }
        return best;
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if(event.getWorld().isRemote || event.getHand()!=EnumHand.MAIN_HAND) return;
        SwampHeart data=data(event.getWorld(),false);
        if(data==null) return;
        for(Heart heart:data.hearts) {
            if(heart.solved || event.getPos().distanceSq(heart.center)>200) continue;
            EntityPlayer player=event.getEntityPlayer();
            NBTTagCompound progress=progress(player,heart);
            if(heart.chest().equals(event.getPos())) {
                event.setCanceled(true);
                message(player,"locked");
                return;
            }
            for(int i=0;i<3;i++) {
                if(heart.fragment(i).equals(event.getPos())) {
                    progress.setInteger("Found",progress.getInteger("Found") | 1<<i);
                    message(player,"fragment",i+1,glyphName(heart.glyph(i)),Integer.bitCount(progress.getInteger("Found")));
                    if(player instanceof net.minecraft.entity.player.EntityPlayerMP)
                        SystemQuests.chain((net.minecraft.entity.player.EntityPlayerMP)player,SystemQuests.Quest.SWAMP_HEART,Integer.bitCount(progress.getInteger("Found")));
                    event.setCanceled(true);
                    return;
                }
                if(!heart.panel(i).equals(event.getPos())) continue;
                event.setCanceled(true);
                if(progress.getInteger("Found")!=7) {
                    message(player,"search");
                    return;
                }
                int next=progress.getInteger("Next");
                if(i!=Math.floorMod(next-1,3)) {
                    progress.setInteger("Next",0);
                    message(player,"reset");
                } else if(next==2) {
                    TileEntity tile=event.getWorld().getTileEntity(heart.chest());
                    if(tile instanceof TileEntityChest)
                        SwampLoot.fill((TileEntityChest)tile,event.getWorld().rand,true);
                    heart.solved=true;
                    data.markDirty();
                    message(player,"solved");
                    if(player instanceof net.minecraft.entity.player.EntityPlayerMP)
                        SystemQuests.chain((net.minecraft.entity.player.EntityPlayerMP)player,SystemQuests.Quest.SWAMP_HEART,4);
                } else {
                    progress.setInteger("Next",next+1);
                    message(player,"aligned",next+1);
                }
                return;
            }
        }
    }

    @SubscribeEvent public static void protect(BlockEvent.BreakEvent event) {
        if(event.getPlayer().isCreative()) return;
        SwampHeart data=data(event.getWorld(),false);
        if(data!=null && data.locked(event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent public static void anchorExistingWalls(TickEvent.WorldTickEvent event) {
        World world=event.world;
        if(event.phase!=TickEvent.Phase.END || world.isRemote || world.provider.getDimension()!=0
                || world.getTotalWorldTime()%40!=0 || world.playerEntities.isEmpty()) return;
        SwampHeart data=data(world,false);
        if(data==null) return;
        for(Heart heart:data.hearts) {
            if(heart.wallsInstalled || !world.isAreaLoaded(heart.center.add(-9,0,-9),heart.center.add(9,0,9),false)
                    || world.getClosestPlayer(heart.center.getX()+.5,heart.center.getY(),heart.center.getZ()+.5,40,false)==null)
                continue;
            Map<BlockPos,IBlockState> repairs=new LinkedHashMap<>();
            anchorWalls(world,heart,repairs);
            repairs.forEach((p,state)->world.setBlockState(p,state,2));
            heart.wallsInstalled=true;
            data.markDirty();
        }
    }

    private static void anchorWalls(World world,Heart heart,Map<BlockPos,IBlockState> plan) {
        IBlockState masonry=Blocks.MOSSY_COBBLESTONE.getDefaultState();
        for(int i=0;i<3;i++) {
            for(BlockPos rune:new BlockPos[]{heart.fragment(i),heart.panel(i)}) {
                int glyph=rune.equals(heart.fragment(i))?heart.glyph(i):heart.glyph((i+1)%3);
                IBlockState expected=LairDecor.onWall(LairDecor.glyph(glyph),EnumFacing.SOUTH);
                if(plan.getOrDefault(rune,world.getBlockState(rune))!=expected
                        || plan.getOrDefault(rune.north(),world.getBlockState(rune.north()))!=masonry) continue;
                for(int depth=1;depth<=10;depth++) {
                    BlockPos base=rune.north().down(depth);
                    IBlockState old=plan.getOrDefault(base,world.getBlockState(base));
                    if(!InfectedSwamp.canReplace(old) || old.getBlock().hasTileEntity(old)) break;
                    plan.put(base,masonry);
                }
            }
        }
    }

    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate event) {
        SwampHeart data=data(event.getWorld(),false);
        if(data!=null) event.getAffectedBlocks().removeIf(data::locked);
    }

    private boolean locked(BlockPos pos) {
        for(Heart h:hearts) if(!h.solved && pos.distanceSq(h.center)<=200) {
            if(h.chest().equals(pos)) return true;
            for(int i=0;i<3;i++) if(h.fragment(i).equals(pos) || h.panel(i).equals(pos)
                    || h.panel(i).north().equals(pos) || h.fragment(i).north().equals(pos)
                    || h.panel(i).north().down().equals(pos) || h.fragment(i).north().down().equals(pos)
                    || h.fragment(i).down().equals(pos)) return true;
        }
        return false;
    }

    /** Centre of the nearest generated Heart of the swamp, or null if none has been built yet. */
    static BlockPos nearest(World world,BlockPos from) {
        SwampHeart state=data(world,false);
        if(state==null) return null;
        BlockPos best=null;
        for(Heart heart:state.hearts) {
            if(best==null || heart.center.distanceSq(from)<best.distanceSq(from)) best=heart.center;
        }
        return best;
    }

    private static SwampHeart data(World world,boolean create) {
        if(world.isRemote || world.provider.getDimension()!=0) return null;
        MapStorage storage=world.getMapStorage();
        SwampHeart state=(SwampHeart)storage.getOrLoadData(SwampHeart.class,NAME);
        if(state==null && create) {
            state=new SwampHeart(NAME);
            storage.setData(NAME,state);
        }
        return state;
    }

    private static NBTTagCompound progress(EntityPlayer player,Heart heart) {
        NBTTagCompound entity=player.getEntityData();
        NBTTagCompound persisted=entity.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        entity.setTag(EntityPlayer.PERSISTED_NBT_TAG,persisted);
        NBTTagCompound study=persisted.getCompoundTag(PROGRESS);
        if(study.getLong("Heart")!=heart.center.toLong()) study=new NBTTagCompound();
        study.setLong("Heart",heart.center.toLong());
        persisted.setTag(PROGRESS,study);
        return study;
    }

    private static TextComponentTranslation glyphName(int glyph) {
        return new TextComponentTranslation("necrocraft.heart.glyph."+glyph);
    }

    private static void message(EntityPlayer player,String key,Object... values) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.heart."+key,values),true);
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        hearts.clear();
        net.minecraft.nbt.NBTTagList entries=tag.getTagList("Hearts",Constants.NBT.TAG_COMPOUND);
        for(int i=0;i<entries.tagCount();i++) {
            NBTTagCompound entry=entries.getCompoundTagAt(i);
            Heart heart=new Heart(BlockPos.fromLong(entry.getLong("Center")),Math.floorMod(entry.getInteger("Rotation"),6));
            heart.solved=entry.getBoolean("Solved");
            heart.wallsInstalled=entry.getBoolean("WallsInstalled");
            hearts.add(heart);
        }
        tries.clear();
        NBTTagCompound attempts=tag.getCompoundTag("Tries");
        for(String key:attempts.getKeySet()) {
            try { tries.put(Long.parseLong(key),attempts.getInteger(key)); } catch(NumberFormatException ignored) {}
        }
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        net.minecraft.nbt.NBTTagList entries=new net.minecraft.nbt.NBTTagList();
        for(Heart heart:hearts) {
            NBTTagCompound entry=new NBTTagCompound();
            entry.setLong("Center",heart.center.toLong());
            entry.setInteger("Rotation",heart.rotation);
            entry.setBoolean("Solved",heart.solved);
            entry.setBoolean("WallsInstalled",heart.wallsInstalled);
            entries.appendTag(entry);
        }
        tag.setTag("Hearts",entries);
        NBTTagCompound attempts=new NBTTagCompound();
        tries.forEach((key,count)->attempts.setInteger(Long.toString(key),count));
        tag.setTag("Tries",attempts);
        return tag;
    }

    private static final class Heart {
        final BlockPos center;
        final int rotation;
        boolean solved;
        boolean wallsInstalled;

        Heart(BlockPos center,int rotation) {this.center=center;this.rotation=rotation;}
        BlockPos chest() {return center.add(3,0,3);}
        BlockPos panel(int i) {return center.add(2+i,1,5);}
        BlockPos fragment(int i) {
            if(i==0) return center.add(-8,1,2);
            if(i==1) return center.add(2,1,-8);
            return center.add(8,1,2);
        }
        int glyph(int i) {return (rotation+i*2)%6;}
    }
}
