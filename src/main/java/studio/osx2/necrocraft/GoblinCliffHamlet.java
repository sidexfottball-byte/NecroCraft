package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockRail;
import net.minecraft.block.BlockRailBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** A two-level mining village with up to two districts, built across fresh ravine chunks. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinCliffHamlet extends WorldSavedData {
    private static final String KEY="necrocraft_cliff_hamlets";
    private static final IBlockState AIR=Blocks.AIR.getDefaultState(), STONE=Blocks.STONEBRICK.getDefaultState();
    private static final IBlockState MOSS=Blocks.MOSSY_COBBLESTONE.getDefaultState(), WALL=Blocks.COBBLESTONE_WALL.getDefaultState();
    private static final IBlockState FRAME=Blocks.LOG2.getStateFromMeta(1), SPRUCE=Blocks.PLANKS.getStateFromMeta(1);
    private static final IBlockState OAK=Blocks.PLANKS.getStateFromMeta(5);
    private static final IBlockState FENCE=Blocks.DARK_OAK_FENCE.getDefaultState(), IRON=Blocks.IRON_BARS.getDefaultState();
    private static final IBlockState TYRIAN=Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(12), OCHRE=Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(1);
    private static final IBlockState TEAL=Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(9);
    private static final IBlockState AMBER=Blocks.STAINED_GLASS.getStateFromMeta(1);
    private static final IBlockState TORCH=Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, EnumFacing.UP);
    private static final IBlockState NETH=Blocks.NETHERRACK.getDefaultState(), EMBER=Blocks.MAGMA.getDefaultState();
    private final Set<BlockPos> pending=new LinkedHashSet<>(), finished=new LinkedHashSet<>(), relit=new LinkedHashSet<>();
    public GoblinCliffHamlet(String key){super(key);}
    private static GoblinCliffHamlet get(World w) {
        GoblinCliffHamlet h=(GoblinCliffHamlet)w.getPerWorldStorage().getOrLoadData(GoblinCliffHamlet.class,KEY);
        if(h==null){h=new GoblinCliffHamlet(KEY);w.getPerWorldStorage().setData(KEY,h);}
        return h;
    }
    static boolean built(World w,int x,int z){return get(w).finished.contains(new BlockPos(x,0,z));}
    static boolean fits(World w,int x,int z) {
        for(int dx=-42;dx<=42;dx+=14) for(int dz=-42;dz<=42;dz+=14)
            if(w.getBiomeProvider().getBiome(new BlockPos(x+dx,0,z+dz),null)!=GoblinWilds.biome())return false;
        return true;
    }
    static boolean wingFits(World w,int x,int z,int side) {
        for(int dx:new int[]{-34,-17,0,17,34}) for(int reach:new int[]{34,45,56})
            if(w.getBiomeProvider().getBiome(new BlockPos(x+dx,0,z+side*reach),null)!=GoblinWilds.biome())return false;
        return true;
    }
    static boolean royalFits(World w,int x,int z){return fits(w,x,z)&&wingFits(w,x,z,-1);}
    static boolean reserved(World w,int x,int z){
        int cx=GoblinRavine.centerX(x),cz=GoblinRavine.centerZ(z);
        int dz=z-cz;
        return Math.abs(x-cx)<=46&&Math.abs(dz)<=60&&fits(w,cx,cz)
                &&(Math.abs(dz)<=40||wingFits(w,cx,cz,Integer.signum(dz)));
    }
    static void propose(World w,int x,int z){
        if(x!=GoblinRavine.centerX(x)||z!=GoblinRavine.centerZ(z)||!fits(w,x,z))return;
        GoblinCliffHamlet h=get(w);
        BlockPos at=new BlockPos(x,0,z);
        if(!h.finished.contains(at)&&h.pending.add(at))h.markDirty();
    }
    @SubscribeEvent public static void tick(TickEvent.WorldTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.world instanceof WorldServer)||event.world.provider.getDimension()!=0
                ||event.world.getTotalWorldTime()%10!=0)return;
        WorldServer w=(WorldServer)event.world;
        GoblinCliffHamlet h=get(w);
        for(BlockPos a:h.finished) {
            boolean seen=false;
            for(EntityPlayer player:w.playerEntities)
                if(Math.abs(player.posX-a.getX())<95&&Math.abs(player.posZ-a.getZ())<95){seen=true;break;}
            if(!seen)continue;
            if(w.getTotalWorldTime()%80==0&&!h.relit.contains(a)&&ready(w,a,-56,56)){
                int bulbs=replaceOldLanterns(w,a);
                h.relit.add(a);
                h.markDirty();
                org.apache.logging.log4j.LogManager.getLogger("NecroCraft")
                        .info("Replaced {} old ravine lamps at {}",bulbs,a);
            }
            for(int side:new int[]{-1,1}) {
                smoke(w,a.add(side*8,72,5*side));
                smoke(w,a.add(side*25,92,22*side));
            }
        }
        if(w.getTotalWorldTime()%40!=0)return;
        for(BlockPos at:new ArrayList<>(h.pending)){
            boolean north=wingFits(w,at.getX(),at.getZ(),-1),south=wingFits(w,at.getX(),at.getZ(),1);
            int minZ=north?-56:-33,maxZ=south?56:33;
            boolean near=false, inside=false;
            for(EntityPlayer p:w.playerEntities){
                double dx=Math.abs(p.posX-at.getX()),dz=Math.abs(p.posZ-at.getZ());
                near|=dx<115&&dz<115;
                inside|=!p.isSpectator()&&dx<36&&p.posZ-at.getZ()>minZ&&p.posZ-at.getZ()<maxZ;
            }
            if(!near||inside||!ready(w,at,minZ,maxZ))continue;
            Plan plan=new Plan(w,at,north,south);
            plan.layout();
            h.pending.remove(at);
            h.finished.add(at);
            h.markDirty();
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").info("Cliff hamlet candidate {} wings [{},{}] (planned {})",at,north,south,plan.blocks.size());
            if(plan.canBuild())plan.build();
            else {
                // A blocked extension must not remove the other usable district.
                for(int choice:new int[]{1,2,0}) {
                    if(choice==1&&(!north||!south)||choice==2&&(!south||!north))continue;
                    Plan smaller=new Plan(w,at,choice==1,choice==2);
                    smaller.layout();
                    if(smaller.canBuild()){smaller.build();break;}
                }
            }
            return;
        }
    }
    private static void smoke(WorldServer w,BlockPos p) {
        if(w.isBlockLoaded(p,false)&&w.getBlockState(p.down()).getBlock()==Blocks.MAGMA
                &&w.getBlockState(p.down(2)).getBlock()==Blocks.NETHERRACK){
            w.spawnParticle(EnumParticleTypes.FLAME,p.getX()+.5,p.getY()+.18,p.getZ()+.5,6,.22,.12,.22,.012);
            w.spawnParticle(EnumParticleTypes.SMOKE_LARGE,p.getX()+.5,p.getY()+.68,p.getZ()+.5,4,.15,.18,.15,.017);
        }
    }
    private static boolean ready(WorldServer w,BlockPos a,int minZ,int maxZ){
        for(int x=(a.getX()-35)>>4;x<=(a.getX()+35)>>4;x++)
            for(int z=(a.getZ()+minZ)>>4;z<=(a.getZ()+maxZ)>>4;z++){
                Chunk c=w.getChunkProvider().getLoadedChunk(x,z);
                if(c==null||!c.isTerrainPopulated())return false;
            }
        return true;
    }
    /** Only the exact coordinates and intact signatures emitted by old hamlet plans are eligible. */
    private static int replaceOldLanterns(WorldServer w,BlockPos at){
        Set<BlockPos> street=new LinkedHashSet<>();
        for(int bank:new int[]{-1,1}){
            for(int z=-48;z<=48;z+=12){
                street.add(at.add(bank*10,80,z));
                street.add(at.add(bank*23,93,z));
            }
            for(int wing:new int[]{-1,1}){
                street.add(at.add(bank*10,80,wing*48));
                street.add(at.add(bank*23,93,wing*42));
                street.add(at.add(bank*10,80,wing*22));
            }
            for(int z:new int[]{-11,19})street.add(at.add(bank*8,73,z));
        }
        for(int x:new int[]{-4,4})for(int z:new int[]{-54,-29,29,54})street.add(at.add(x,75,z));
        int changed=0;
        for(BlockPos base:street){
            if(w.getBlockState(base.down()).getBlock()!=Blocks.COBBLESTONE_WALL
                    ||w.getBlockState(base).getBlock()!=Blocks.DARK_OAK_FENCE
                    ||w.getBlockState(base.up()).getBlock()!=Blocks.GLOWSTONE
                    ||w.getBlockState(base.up(2))!=Blocks.WOODEN_SLAB.getStateFromMeta(1))continue;
            clearAndLight(w,base);
            changed++;
        }
        for(int side:new int[]{-1,1}){
            int shaft=side>0?-3:5;
            BlockPos framing=at.add(side*24,80,shaft+2);
            if(w.getBlockState(framing.down())==FRAME&&w.getBlockState(framing)==FRAME
                    &&w.getBlockState(framing.up())==FRAME&&w.getBlockState(framing.up(2)).getBlock()==Blocks.GLOWSTONE
                    &&w.getBlockState(framing.up(3))==FRAME){
                clearAndLight(w,framing); changed++;
            } else if(w.getBlockState(framing.down())==GoblinRavine.DARK_SLATE
                    &&w.getBlockState(framing)==GoblinRavine.DARK_SLATE
                    &&w.getBlockState(framing.up())==GoblinRavine.DARK_SLATE
                    &&w.getBlockState(framing.up(2)).getBlock()==Blocks.GLOWSTONE
                    &&w.getBlockState(framing.up(3))==FRAME
                    &&light(w,at.add(side*25,79,shaft+1))){
                // The side passage can fold around the lamp's frame. Keep the rock buttress intact.
                w.setBlockState(framing.up(2),GoblinRavine.DARK_SLATE,2);
                changed++;
            }
            BlockPos lookout=at.add(side*25,98,-7);
            if(w.getBlockState(lookout.down())==OAK&&w.getBlockState(lookout)==TORCH
                    &&w.isAirBlock(lookout.up())&&w.isAirBlock(lookout.up(2))
                    &&w.getBlockState(lookout.up(3)).getBlock()==Blocks.GLOWSTONE){
                w.setBlockState(lookout.up(3),AIR,2);
                clearAndLight(w,lookout); changed++;
            }
            int target=side>0?15:-16, dir=Integer.signum(target-shaft);
            for(int i=1;i<=Math.abs(target-shaft);i+=5){
                int depth=i>=6&&i<=10?24:22;
                BlockPos drift=at.add(side*(depth+1),79,shaft+dir*i);
                if(w.getBlockState(drift.down())==GoblinRavine.DARK_SLATE&&w.isAirBlock(drift)&&w.isAirBlock(drift.up())
                        &&w.getBlockState(drift.up(2)).getBlock()==Blocks.GLOWSTONE&&w.getBlockState(drift.up(3))==FRAME){
                    clearAndLight(w,drift); changed++;
                }
            }
        }
        for(int i=2;i<=36;i+=6)for(int x:new int[]{-11,-5}){
            BlockPos base=at.add(x,72-i,-39+i);
            if(w.getBlockState(base.down())!=FRAME||w.getBlockState(base).getBlock()!=Blocks.GLOWSTONE
                    ||w.getBlockState(base.up())!=FRAME||w.getBlockState(base.up(2))!=FRAME
                    ||w.getBlockState(base.up(3))!=FRAME)continue;
            clearAndLight(w,base);
            changed++;
        }
        return changed;
    }

    private static void clearAndLight(World w,BlockPos base){
        for(int dy=0;dy<3;dy++)w.setBlockState(base.up(dy),AIR,2);
        light(w,base);
    }

    private static boolean light(World w,BlockPos base){
        if(!w.isBlockLoaded(base)||w.isAirBlock(base.down()))return false;
        for(int dy=0;dy<3;dy++)if(!w.isAirBlock(base.up(dy)))return false;
        for(EntityGoblinProp prop:w.getEntitiesWithinAABB(EntityGoblinProp.class,new AxisAlignedBB(base)))
            if(prop.kind()==EntityGoblinProp.LAMP_POST)return false;
        return w.spawnEntity(new EntityGoblinProp(w,EntityGoblinProp.LAMP_POST,base.getX()+.5,base.getY(),base.getZ()+.5,0));
    }

    private static class Plan {
        final World w; final BlockPos at; final boolean north,south;
        final Map<BlockPos,IBlockState> blocks=new LinkedHashMap<>();
        final Set<BlockPos> lanterns=new LinkedHashSet<>();
        final java.util.List<Room> rooms=new ArrayList<>();
        private boolean minersYard;
        final int minY;
        Plan(World w,BlockPos at,boolean north,boolean south){this(w,at,north,south,14);}
        Plan(World w,BlockPos at,boolean north,boolean south,int minY){
            this.w=w;this.at=at;this.north=north;this.south=south;this.minY=minY;
        }
        void put(int x,int y,int z,IBlockState block){
            if(Math.abs(x)>34||Math.abs(z)>GoblinRavine.HZ||y<minY||y>107)throw new IllegalArgumentException("hamlet bounds");
            blocks.put(at.add(x,y,z),block);
        }
        void box(int x1,int y1,int z1,int x2,int y2,int z2,IBlockState block){
            for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)for(int y=y1;y<=y2;y++)for(int z=z1;z<=z2;z++)put(x,y,z,block);
        }
        void footing(int x,int y,int z,IBlockState block){
            for(int k=y;k>=Math.max(63,y-18);k--){
                BlockPos p=at.add(x,k,z);
                if(w.getBlockState(p).getMaterial().blocksMovement() && k<y-1)break;
                put(x,k,z,block);
            }
        }
        void rail(int x,int y,int z){ put(x,y,z,FENCE); }
        void brazier(int x,int y,int z){
            // The campfires are ember beds with particles, not fire blocks that can burn the wooden decks.
            put(x,y-2,z,NETH);put(x,y-1,z,EMBER);put(x,y,z,AIR);
            for(EnumFacing f:EnumFacing.HORIZONTALS)put(x+f.getFrontOffsetX(),y-1,z+f.getFrontOffsetZ(),STONE);
        }
        /** A lamp post standing on the floor itself; a short timber footing only where there is nothing to stand on. */
        void lamp(int x,int y,int z){
            IBlockState under=blocks.get(at.add(x,y-1,z));
            if(under==null)under=w.getBlockState(at.add(x,y-1,z));
            if(!under.getMaterial().blocksMovement())footing(x,y-1,z,FRAME);
            lantern(x,y,z);
        }
        void lantern(int x,int y,int z){
            for(int dy=0;dy<3;dy++)put(x,y+dy,z,AIR);
            lanterns.add(at.add(x,y,z));
        }
        void bridge(int half,int level,int z,int sag){
            for(int x=-half;x<=half;x++){
                int y=level-(Math.abs(x)<half-4?sag:0);
                box(x,y+1,z-1,x,y+3,z+1,AIR);
                for(int dz=-1;dz<=1;dz++)put(x,y,z+dz,(x+dz)%5==0?OAK:SPRUCE);
                for(int s:new int[]{-1,1}){
                    int q=z+2*s;
                    put(x,y,q,OAK);rail(x,y+1,q);
                    if(Math.abs(x)==half||Math.abs(x)==half-2){
                        footing(x,y-1,q,FRAME);box(x,y,q,x,y+3,q,FRAME);
                        put(x,y+4,q,TORCH);
                    }
                }
            }
        }
        void house(int side,int x,int y,int z,IBlockState trim){
            rooms.add(new Room(side,x,y,z));
            int front=side*x,back=side*(x+6);
            box(front,y+1,z-4,back,y+8,z+4,AIR);
            box(front,y,z-4,back,y,z+4,SPRUCE);
            for(int d=0;d<=6;d++)for(int dz=-4;dz<=4;dz++){
                int xx=side*(x+d), zz=z+dz;
                boolean frame=d==0||d==6;
                if(frame||Math.abs(dz)==4)for(int dy=1;dy<=4;dy++)
                    put(xx,y+dy,zz,frame&&Math.abs(dz)==4 ? FRAME : dy==1 ? STONE : dy==4 ? OAK : trim);
                if(d==0||d==6) for(int a=-3;a<=3;a+=6)footing(xx,y-1,z+a,FRAME);
            }
            // Keep the amber windows without any glowstone behind them.
            for(int dy=1;dy<=2;dy++)put(front,y+dy,z,AIR);
            for(int dz:new int[]{-2,2}){
                put(front,y+2,z+dz,AMBER);
                put(front,y+1,z+dz,Blocks.WOODEN_SLAB.getStateFromMeta(1));
            }
            for(int dz=-5;dz<=5;dz++){
                int h=y+5+(5-Math.abs(dz))/2;
                for(int d=-1;d<=7;d++){
                    int xx=side*(x+d);
                    IBlockState roof=dz==0?Blocks.WOODEN_SLAB.getStateFromMeta(5):Blocks.DARK_OAK_STAIRS.getDefaultState()
                            .withProperty(BlockStairs.FACING,dz<0?EnumFacing.SOUTH:EnumFacing.NORTH);
                    put(xx,h,z+dz,roof);
                    if((d==0||d==6)&&Math.abs(dz)<=4)for(int k=y+4;k<h;k++)put(xx,k,z+dz,k==y+4?FRAME:trim);
                    if((d==-1||d==7)&&dz==0)put(xx,h-1,z,FRAME);
                }
            }
            put(front+side*5,y+5,z+2,STONE);put(front+side*5,y+6,z+2,STONE);put(front+side*5,y+7,z+2,WALL);
            for(int q=-1;q<=1;q++){put(front-side,y,z+q,SPRUCE);put(front-2*side,y,z+q,OAK);}
        }
        void gallery(int side,int x,int level,int z0,int z1){
            for(int z=z0;z<=z1;z++){
                for(int dx=0;dx<3;dx++){
                    int xx=side*(x+dx);
                    put(xx,level,z,z%4==0?OAK:SPRUCE);box(xx,level+1,z,xx,level+3,z,AIR);
                }
                if(z%7!=4)rail(side*x,level+1,z);
                if(z%6==0) footing(side*x,level-1,z,FRAME);
                if(z%12==0)lamp(side*x,level+1,z);
            }
        }
        void stair(int side,int z0,int direction){
            for(int i=0;i<22;i++){
                int z=z0+i*direction,x=12+(int)Math.floor(i*11.0/21),y=78+(int)Math.floor(i*13.0/21);
                for(int extra=0;extra<3;extra++){
                    int xx=(x+extra)*side;
                    put(xx,y,z,SPRUCE);box(xx,y+1,z,xx,y+3,z,AIR);
                }
                if(i%3==0)footing(side*x,y-1,z,FRAME);
                if(i%2==0)rail(side*x,y+1,z);
            }
        }
        void lowerStair(int side){
            for(int i=0;i<13;i++){
                int x=6+i/2,z=side*(8+i),y=71+i*7/12;
                for(int q=0;q<2;q++){
                    int xx=side*(x+q);
                    put(xx,y,z,SPRUCE);box(xx,y+1,z,xx,y+3,z,AIR);
                }
                if(i%3==0)footing(side*x,y-1,z,FRAME);
            }
        }
        void stall(int side,int z,IBlockState dye){
            int x=side*8;
            box(x-2,71,z-2,x+2,71,z+2,SPRUCE);
            for(int a:new int[]{-2,2})for(int b:new int[]{-2,2}){footing(x+a,70,z+b,FRAME);box(x+a,72,z+b,x+a,75,z+b,FENCE);}
            for(int a=-2;a<=2;a++)box(x+a,76,z-3,x+a,76,z+3,a%2==0?dye:OCHRE);
            box(x-side,72,z-2,x-side,72,z+2,OAK);
            put(x,72,z+1,Blocks.CAULDRON.getDefaultState());
            put(x+side,72,z-1,Blocks.CRAFTING_TABLE.getDefaultState());
            lamp(x,72,z+4);
        }
        void palisade(int z){
            for(int x=-11;x<=11;x++){
                if(Math.abs(x)<4||Math.abs(x)>8)continue;
                int y=GoblinCamp.floor(w,at.getX()+x,at.getZ()+z);
                if(y<64||y>81)continue;
                // One wall, sharpened on every other log.
                for(int k=y;k<y+3;k++)put(x,k,z,FRAME);
                if(x%2!=0)put(x,y+3,z,GoblinDecor.STAKE.getDefaultState());
            }
            for(int x:new int[]{-4,4})lamp(x,74,z);
        }
        void mine(int side,int z){
            // Older workings run below the houses; the tribe left the old sleepers and plugged the unsafe end.
            IBlockState rail=Blocks.RAIL.getDefaultState().withProperty(net.minecraft.block.BlockRail.SHAPE,
                    net.minecraft.block.BlockRailBase.EnumRailDirection.EAST_WEST);
            box(side*13,79,z-2,side*33,82,z+2,AIR);
            box(side*13,78,z-2,side*33,78,z+2,GoblinRavine.SLATE);
            for(int d=14;d<=31;d++){
                if(d!=17&&d!=26&&d!=29)put(side*d,79,z,rail);
                if(d==17||d==26)put(side*d,78,z,FRAME);
            }
            // Stone collar predates the goblin timber galleries.
            for(int dz:new int[]{-3,3}){
                box(side*19,78,z+dz,side*20,83,z+dz,STONE);
                put(side*19,79,z+dz,MOSS);
            }
            box(side*19,83,z-2,side*20,83,z+2,STONE);
            box(side*19,84,z-2,side*20,84,z+2,GoblinRavine.DARK_SLATE);
            for(int d:new int[]{20,24,29}){
                for(int dz:new int[]{-2,2})box(side*d,79,z+dz,side*d,82,z+dz,FRAME);
                box(side*d,83,z-2,side*d,83,z+2,FRAME);
            }
            put(side*19,81,z-2,Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING,EnumFacing.SOUTH));
            put(side*19,81,z+2,Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING,EnumFacing.NORTH));
            lantern(side*24,80,z+2);
            box(side*32,79,z-2,side*33,82,z+2,GoblinRavine.DARK_SLATE);
            put(side*31,79,z+1,Blocks.COBBLESTONE.getDefaultState());
            put(side*32,79,z-1,MOSS);
            put(side*32,80,z,IRON);
        }
        void abandonedTrack(int side){
            final IBlockState rail=Blocks.RAIL.getDefaultState().withProperty(net.minecraft.block.BlockRail.SHAPE,
                    net.minecraft.block.BlockRailBase.EnumRailDirection.NORTH_SOUTH);
            int x=side*5;
            for(int z=-27;z<=27;z++){
                if(Math.abs(z+20)<=2)continue; // pedestrian bridge crosses here
                put(x,70,z,z%4==0?FRAME:GoblinRavine.SLATE);
                if(Math.floorMod(z,9)!=2 && Math.abs(z)!=10)put(x,71,z,rail);
                if(z%10==0)put(x+side,71,z,WALL);
            }
            box(x-1,71,27,x+1,71,27,STONE);
            put(x,72,27,FRAME);
        }
        boolean lavaNearHouse(int bank,int z){
            for(int d=12;d<=20;d++)for(int dz=-6;dz<=6;dz++)for(int y=76;y<86;y++){
                Block b=w.getBlockState(at.add(bank*d,y,z+dz)).getBlock();
                if(b==Blocks.LAVA||b==Blocks.FLOWING_LAVA)return true;
            }
            return false;
        }
        void district(int bank,int wing){
            int z=wing*37;
            if(lavaNearHouse(bank,z))z=wing*28;
            house(bank,13,78,z,wing<0?TEAL:TYRIAN);
            house(bank,25,91,wing*46,wing<0?TYRIAN:TEAL);
            lamp(bank*10,79,wing*48);
            lamp(bank*23,92,wing*42);
            // Goods platform and long beams are below the upper bridge rather than above the walk.
            box(bank*9,77,wing*32-1,bank*11,77,wing*32+1,SPRUCE);
            footing(bank*9,76,wing*32,FRAME);
        }
        int drifts=0;
        void crossedDeck(int half,int level,int z,boolean stone){
            for(int x=-half;x<=half;x++){
                for(int dz=-1;dz<=1;dz++){
                    put(x,level,z+dz,stone?(dz==0?MOSS:STONE):((x+dz)%6==0?OAK:SPRUCE));
                    box(x,level+1,z+dz,x,level+3,z+dz,AIR);
                }
                for(int side:new int[]{-1,1}){
                    int edge=z+side*2;
                    put(x,level,edge,stone?STONE:FRAME);
                    put(x,level+1,edge,stone?WALL:FENCE);
                    if(x%6==0){
                        if(stone){footing(x,level-1,edge,STONE);}
                        else put(x,level+2,edge,GoblinChain.axis(EnumFacing.Axis.X));
                    } else if(!stone) put(x,level+2,edge,GoblinChain.axis(EnumFacing.Axis.X));
                }
            }
        }
        void lookout(int side,int z){
            final int x=24*side;
            box(x-2,92,z-2,x+2,103,z+2,AIR);
            for(int dx:new int[]{-2,2})for(int dz:new int[]{-2,2}){
                footing(x+dx,90,z+dz,FRAME);
                box(x+dx,91,z+dz,x+dx,104,z+dz,FRAME);
                put(x+dx,102,z+dz,TYRIAN);
            }
            box(x-2,97,z-2,x+2,97,z+2,OAK);
            for(int d=-1;d<=1;d++){
                put(x+d,98,z-2,STONE);put(x+d,98,z+2,STONE);
                put(x+d,101,z-2,FRAME);put(x+d,101,z+2,FRAME);
            }
            put(x,99,z-2,STONE);put(x,99,z+2,STONE); // two narrow shooting gaps per side
            for(int dz:new int[]{-1,1})put(x+side*2,98,z+dz,STONE);
            put(x+side*2,98,z,STONE);
            box(x-2,103,z-2,x+2,103,z+2,SPRUCE);
            box(x-1,104,z-1,x+1,104,z+1,OAK);
            box(x-2,104,z-2,x-2,105,z-2,FRAME);
            box(x+2,104,z+2,x+2,105,z+2,FRAME);
            put(x,105,z,GoblinDecor.STAKE.getDefaultState());
            for(int y=92;y<=98;y++){
                put(x,y,z-2,FRAME);
                put(x,y,z-1,Blocks.LADDER.getDefaultState().withProperty(net.minecraft.block.BlockLadder.FACING,EnumFacing.SOUTH));
            }
            // Inward opening joins the chain bridge at deck height, away from the ladder.
            box(x-2*side,98,z-1,x-2*side,100,z+1,AIR);
            put(x+side,101,z+1,AIR);
            lantern(x+side,98,z+1);
            // On each rail the bolt plate sits flush to the log corner, with a swivelling eye.
            EnumFacing post=side>0?EnumFacing.EAST:EnumFacing.WEST;
            put(x-side*3,99,z-2,GoblinChainAnchor.fitting(post,false));
            put(x-side*3,99,z+2,GoblinChainAnchor.fitting(post,true));
            for(int dy=100;dy<=101;dy++)put(x-side*3,dy,z+2,GoblinChain.axis(EnumFacing.Axis.Y));
            put(x-side*3,102,z+2,GoblinChainAnchor.fitting(EnumFacing.UP,false));
            put(x-side*3,103,z+2,FRAME);
        }
        void driftSlice(int x,int z,boolean beam){
            int d=(x<0?-1:1);
            for(int q=-1;q<=1;q++){
                put(x+q,78,z,q==0?GoblinRavine.SLATE:GoblinRavine.DARK_SLATE);
                box(x+q,79,z,x+q,81,z,AIR);
                put(x+q,82,z,beam?FRAME:GoblinRavine.DARK_SLATE);
            }
            for(int q:new int[]{-2,2})box(x+q,78,z,x+q,81,z,beam?FRAME:GoblinRavine.DARK_SLATE);
            if(beam)lantern(x+d,79,z);
        }
        void drift(int side,int shaft,int houseZ){
            // Stage independently, so a wet/lava-filled side passage cannot veto the main settlement.
            Plan addition=new Plan(w,at,north,south);
            int dir=Integer.signum(houseZ-shaft), len=Math.abs(houseZ-shaft);
            for(int i=1;i<=len;i++){
                int z=shaft+dir*i;
                int x=side*(i>=6 && i<=10?24:22);
                addition.driftSlice(x,z,i%5==1);
                // Broaden the bends, leaving the central path three blocks wide.
                if(i==6||i==11)for(int q:new int[]{21,22,23,24})
                    addition.box(side*q,79,z,side*q,81,z,AIR);
            }
            // An inconspicuous back exit into the existing miner's cabin.
            for(int q=19;q<=22;q++){
                addition.box(q*side,79,houseZ,q*side,81,houseZ,AIR);
                addition.put(q*side,78,houseZ,q==19?SPRUCE:OAK);
            }
            // Open from the first mine's gallery, not through its rail or terminal bulkhead.
            addition.box(22*side,79,shaft+dir*2,22*side,81,shaft+dir*2,AIR);
            for(Map.Entry<BlockPos,IBlockState> e:addition.blocks.entrySet()){
                BlockPos p=e.getKey();
                if(!w.isBlockLoaded(p)||w.getTileEntity(p)!=null||!naturalAt(w.getBlockState(p).getBlock(),p.getY()))return;
                if(e.getValue().getBlock()==Blocks.AIR){
                    for(EnumFacing f:EnumFacing.VALUES){
                        Block b=w.getBlockState(p.offset(f)).getBlock();
                        if(b==Blocks.LAVA||b==Blocks.FLOWING_LAVA||b==Blocks.WATER||b==Blocks.FLOWING_WATER)return;
                    }
                }
            }
            blocks.putAll(addition.blocks); lanterns.addAll(addition.lanterns); drifts++;
        }
        static int cableHeight(int x){return 101+(5*x*x)/(20*20);}
        static boolean hungAt(int x){
            int half=x<0?-x-1:x;
            return cableHeight(x)==cableHeight(x+1) && (half==1||half==5||half==9||half==13||half==16);
        }
        void suspension(int z){
            for(int railSide:new int[]{-1,1}){
                final int zz=z+railSide*2;
                for(int x=-20;x<=20;x++){
                    int from=cableHeight(x),to=cableHeight(x+1);
                    GoblinRig.Kind panel=to>from?GoblinRig.Kind.RISE:to<from?GoblinRig.Kind.FALL:
                        hungAt(x)?GoblinRig.Kind.TEE:GoblinRig.Kind.STRAIGHT;
                    put(x,Math.min(from,to),zz,GoblinRig.part(panel));
                    if(hungAt(x)){
                        // Cross-timber below the deck, metal shoes gripping its ends,
                        // and the bridle where a vertical hanger crosses the handrail.
                        box(x,96,z-2,x,96,z+2,FRAME);
                        put(x,97,zz,GoblinRig.part(GoblinRig.Kind.SHOE));
                        put(x,99,zz,GoblinRig.part(GoblinRig.Kind.BRIDLE));
                        for(int y=100;y<from;y++)put(x,y,zz,GoblinChain.axis(EnumFacing.Axis.Y));
                    }
                }
                for(int side:new int[]{-1,1}){
                    int shoulder=side*22;
                    box(shoulder,104,zz,shoulder,107,zz,FRAME);
                    put(shoulder,106,zz,GoblinRig.part(GoblinRig.Kind.CROSSHEAD));
                    put(side*21,106,zz,GoblinChainAnchor.fitting(side<0?EnumFacing.WEST:EnumFacing.EAST,false));
                }
            }
        }
        void loadedHoist(){
            // Twin chain runs terminate on the crossbeam and the timber ore cradle.
            box(17,100,9,19,100,10,FRAME);
            for(int z:new int[]{9,10}){
                put(18,99,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
                for(int y=87;y<=98;y++)put(18,y,z,GoblinChain.axis(EnumFacing.Axis.Y));
                put(18,86,z,GoblinRig.part(GoblinRig.Kind.TACKLE));
                put(18,85,z,GoblinRig.part(GoblinRig.Kind.CRADLE));
                put(17,85,z,FRAME);put(19,85,z,FRAME);
            }
        }
        boolean lowerWard, royalHall, upperWorks, cargoLift, abandonedDrift;
        void newWards(){
            Plan surface=new Plan(w,at,north,south);
            GoblinSurfaceWard.build(surface::put,north,south);
            if(untouched(surface)){
                blocks.putAll(surface.blocks);
                lowerWard=north||south;
            }
            if(!north||!w.isAirBlock(at.add(0,43,12)))return;
            Plan lower=new Plan(w,at,north,south);
            GoblinDeepWard.build(lower::put);
            lower.grandDescent();
            GoblinMineWorks.build(lower::put,south);
            Plan overworks=new Plan(w,at,north,south);
            GoblinOverworks.build(overworks::put,(x,y,z)->w.getBlockState(at.add(x,y,z)));
            if(untouched(overworks)){
                lower.blocks.putAll(overworks.blocks);
                upperWorks=true;
                org.apache.logging.log4j.LogManager.getLogger("NecroCraft").info("Built upper mine circuit at {} ({})",at,overworks.blocks.size());
            }
            if(untouched(lower)){
                if(upperWorks){
                    Plan hoist=new Plan(w,at,north,south);
                    GoblinMineLift.build(hoist::put,(x,y,z)->lower.blocks.get(at.add(x,y,z)));
                    if(untouched(hoist)&&blocks.size()+lower.blocks.size()+hoist.blocks.size()<=49500){
                        lower.blocks.putAll(hoist.blocks);
                        cargoLift=true;
                        Plan abandoned=new Plan(w,at,north,south,GoblinAbandonedDrift.LOW);
                        GoblinAbandonedDrift.build(abandoned::put);
                        if(untouched(abandoned)&&keepsRails(lower,abandoned)
                                &&blocks.size()+lower.blocks.size()+abandoned.blocks.size()<=49500){
                            lower.blocks.putAll(abandoned.blocks);
                            abandonedDrift=true;
                        }
                    }
                }
                blocks.putAll(lower.blocks);
                lanterns.addAll(lower.lanterns);
                royalHall=true;
            }
        }
        private boolean keepsRails(Plan old,Plan extra){
            for(Map.Entry<BlockPos,IBlockState> e:extra.blocks.entrySet()){
                IBlockState prior=old.blocks.get(e.getKey());
                if(prior!=null&&prior.getBlock() instanceof net.minecraft.block.BlockRailBase&&prior!=e.getValue())
                    return false;
            }
            return true;
        }
        boolean untouched(Plan extra){
            for(BlockPos p:extra.blocks.keySet()){
                if(!w.isBlockLoaded(p)||w.getTileEntity(p)!=null||!naturalAt(w.getBlockState(p).getBlock(),p.getY())){
                    org.apache.logging.log4j.LogManager.getLogger("NecroCraft")
                        .info("Skipping optional ward obstruction {} at {}",w.getBlockState(p).getBlock().getRegistryName(),p);
                    return false;
                }
            }
            return true;
        }
        void grandDescent(){
            IBlockState stair=Blocks.STONE_BRICK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,EnumFacing.NORTH);
            for(int z=-42;z<=-39;z++){
                box(-10,70,z,-6,70,z,STONE);
                box(-10,71,z,-6,74,z,AIR);
            }
            for(int i=1;i<=36;i++){
                int z=-39+i, y=70-i;
                box(-10,y-1,z,-6,y-1,z,GoblinRavine.DARK_SLATE);
                box(-10,y,z,-6,y,z,stair);
                box(-10,y+1,z,-6,y+4,z,AIR);
                for(int wall:new int[]{-11,-5}){
                    put(wall,y,z,STONE);
                    put(wall,y+1,z,WALL);
                    if(i%6==2){
                        // Visible buttresses under the open section, shorter piers in the rock tunnel.
                        box(wall,Math.max(33,y-7),z,wall,y+4,z,FRAME);
                        lantern(wall,y+2,z);
                    }
                }
                if(i%6==2)box(-11,y+5,z,-5,y+5,z,FRAME);
            }
            for(int wall:new int[]{-12,-4})box(wall,67,-39,wall,77,-39,STONE);
            box(-12,77,-39,-4,77,-39,FRAME);
            for(int x=-11;x<=-5;x++)put(x,76,-39,TYRIAN);
            box(-10,33,-2,-6,33,1,GoblinRavine.SLATE);
            box(-10,34,-2,-6,36,1,AIR);
            box(-8,33,1,-1,33,3,STONE);
            for(int x:new int[]{-11,-5})put(x,34,2,Blocks.TORCH.getDefaultState());
        }
        void roofedMidSpan(){
            final int z=9;
            // A covered west approach for the patrol, and a high open timber truss on the east.
            for(int x:new int[]{-9,-5,5,9}){
                for(int q:new int[]{-2,2})box(x,78,z+q,x,82,z+q,FRAME);
                box(x,82,z-2,x,82,z+2,FRAME);
            }
            for(int x=-10;x<=-4;x++){
                put(x,82,z-2,Blocks.DARK_OAK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,EnumFacing.SOUTH));
                put(x,82,z+2,Blocks.DARK_OAK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,EnumFacing.NORTH));
                put(x,83,z-1,OAK);put(x,83,z+1,OAK);put(x,84,z,Blocks.WOODEN_SLAB.getStateFromMeta(5));
            }
            for(int q:new int[]{-2,2}){
                box(4,82,z+q,10,82,z+q,FRAME);
                put(6,80,z+q,FRAME);put(7,81,z+q,FRAME);put(8,82,z+q,FRAME);
            }
        }
        void layout(){
            for(int s:new int[]{-1,1}){
                int phase=s>0?1:0;
                gallery(s,10,78,north?-51:-25,south?51:25);
                gallery(s,23,91,north?-51:-24,south?51:24);
                house(s,13,78,-16,phase==0?TEAL:TYRIAN);
                house(s,13,78,15,phase==0?TYRIAN:TEAL);
                house(s,25,91,-17,TEAL);
                house(s,25,91,14,TYRIAN);
                stair(s,s>0?24:-24,s>0?-1:1);
                mine(s,s>0?-3:5);abandonedTrack(s);
                stall(s,-15,TEAL);stall(s,15,TYRIAN);lowerStair(s);
                brazier(s*8,72,5*s);
                lamp(s*10,79,-22);lamp(s*10,79,22);
                brazier(s*25,92,22*s);
                if(north) district(s,-1);
                if(south) district(s,1);
            }
            bridge(14,78,0,1);
            bridge(26,91,4,1);
            bridge(8,71,-20,0);
            if(north){bridge(26,91,-36,1);bridge(14,78,-45,1);}
            if(south){bridge(26,91,36,1);bridge(14,78,45,1);}
            palisade(north?-54:-29);palisade(south?54:29);
            // An ore lift and crossbar on the ledge, accenting the silhouette without blocking the main bridge.
            for(int x:new int[]{16,19}) for(int z:new int[]{8,11}){footing(x,80,z,FRAME);box(x,81,z,x,101,z,FRAME);}
            for(int y=86;y<=101;y+=5){box(16,y,8,19,y,8,FRAME);box(16,y,11,19,y,11,FRAME);}
            box(16,101,8,19,101,11,OAK);put(17,102,9,TORCH);loadedHoist();
            box(15,86,9,16,86,10,SPRUCE);
            // Access to the old rail beds, the house galleries, and the fortified skywalk.
            crossedDeck(7,71,24,true);
            bridge(11,78,9,0);roofedMidSpan();
            crossedDeck(22,97,-8,false);
            lookout(-1,-8);lookout(1,-8);
            suspension(-8);
            drift(1,-3,15);drift(-1,5,-16);
            newWards();
            for(Room room:rooms) room.planFixtures();
            planMinersYard();
        }

        /** East lower gallery: a small working balcony, not a second camp. */
        private void planMinersYard(){
            // Run after the houses and bridges: never overwrite a planned building.
            for(int x=6;x<=9;x++) for(int z=-21;z<=-14;z++) for(int y=77;y<=81;y++){
                BlockPos p=at.add(x,y,z);
                IBlockState planned=blocks.get(p);
                if(y>=78 && planned!=null && planned!=AIR)return;
                if(!w.isBlockLoaded(p,false) || w.getTileEntity(p)!=null ||
                   !naturalAt(w.getBlockState(p).getBlock(),p.getY()))return;
            }
            for(int z=-18;z<=-17;z++){
                BlockPos p=at.add(10,79,z);
                IBlockState edge=blocks.get(p);
                if(edge!=FENCE && edge!=AIR)return;
            }
            minersYard=true;
            for(int x=6;x<=9;x++) for(int z=-21;z<=-14;z++){
                put(x,78,z,(x==6||z==-21||z==-14)?OAK:SPRUCE);
                for(int y=79;y<=81;y++)put(x,y,z,AIR);
                if(x==6||z==-21||z==-14)rail(x,79,z);
            }
            // Short braces tie into the gallery; the lower market roof stays untouched.
            for(int z:new int[]{-21,-14})for(int x=7;x<=10;x++)
                if(!blocks.containsKey(at.add(x,77,z)))put(x,77,z,FRAME);
            for(int z=-18;z<=-17;z++)box(10,79,z,10,81,z,AIR);
            // Hidden wooden water trough keeps four little planters moist; the main aisle stays plank.
            put(7,77,-20,OAK);
            put(7,78,-20,Blocks.WATER.getDefaultState());
            put(7,79,-20,Blocks.WOODEN_SLAB.getStateFromMeta(9));
            for(int[] cell:new int[][]{{8,-20},{7,-19},{8,-19},{8,-18}}){
                put(cell[0],78,cell[1],Blocks.FARMLAND.getStateFromMeta(7));
                put(cell[0],79,cell[1],(cell[1]==-19?Blocks.POTATOES:Blocks.CARROTS).getStateFromMeta(6));
            }
            put(7,79,-15,GoblinDecor.SPIKES.getStateFromMeta(1));
        }
        static boolean naturalAt(Block b,int y) {
            // Vanilla carvers/lakes can cut across the new low works after the slate primer.
            return natural(b)||(y<=31&&(b==Blocks.LAVA||b==Blocks.FLOWING_LAVA||b==Blocks.OBSIDIAN));
        }
        static boolean natural(Block b){return !(!GoblinSlate.isSlate(b)&&!GoblinVeins.isOre(b)&&b!=Blocks.AIR&&b!=Blocks.STONE&&b!=Blocks.STAINED_HARDENED_CLAY&&b!=Blocks.CONCRETE&&b!=Blocks.COBBLESTONE&&b!=Blocks.GRASS&&b!=Blocks.DIRT
                        &&b!=Blocks.LOG&&b!=Blocks.LOG2&&b!=Blocks.LEAVES&&b!=Blocks.LEAVES2&&b!=Blocks.GRAVEL
                        &&b!=Blocks.SAND&&b!=Blocks.SANDSTONE&&b!=Blocks.TALLGRASS&&b!=Blocks.DOUBLE_PLANT&&b!=Blocks.DEADBUSH
                        &&b!=Blocks.YELLOW_FLOWER&&b!=Blocks.RED_FLOWER&&b!=Blocks.BROWN_MUSHROOM&&b!=Blocks.RED_MUSHROOM
                        &&b!=Blocks.WATER&&b!=Blocks.FLOWING_WATER&&b!=Blocks.VINE&&b!=Blocks.COAL_ORE&&b!=Blocks.IRON_ORE&&b!=Blocks.GOLD_ORE&&b!=Blocks.DIAMOND_ORE
                        &&b!=Blocks.LAPIS_ORE&&b!=Blocks.REDSTONE_ORE&&b!=Blocks.LIT_REDSTONE_ORE);}
        boolean canBuild(){
            if(blocks.size()>49500)return false;
            int nativeCliff=0;
            for(int x:new int[]{-34,34}) for(int z:new int[]{-12,0,12}){
                int xx=at.getX()+x, zz=at.getZ()+z;
                int actual=GoblinCamp.floor(w,xx,zz)-1;
                if(Math.abs(actual-GoblinRavine.cut(w.getSeed(),xx,zz))<=3)nativeCliff++;
            }
            if(nativeCliff<4)return false;
            // Do not fill over containers, finished buildings, or a noticeably inhabited (old) chunk.
            for(Map.Entry<BlockPos,IBlockState> e:blocks.entrySet()){
                BlockPos p=e.getKey();
                if(w.getChunkFromBlockCoords(p).getInhabitedTime()>4800||w.getTileEntity(p)!=null)return false;
                Block b=w.getBlockState(p).getBlock();
                if(!naturalAt(b,p.getY())){
                    org.apache.logging.log4j.LogManager.getLogger("NecroCraft").info("Skipping cliff hamlet obstruction {} at {}",b.getRegistryName(),p);
                    return false;
                }
            }
            return true;
        }
        void build(){
            for(Map.Entry<BlockPos,IBlockState> p:blocks.entrySet())w.setBlockState(p.getKey(),p.getValue(),2);
            if(cargoLift)GoblinMineLiftControl.register(w,at);
            if(abandonedDrift)org.apache.logging.log4j.LogManager.getLogger("NecroCraft")
                    .info("Built abandoned drift, entry {}, vein {}",at.add(-23,17,12),at.add(-30,9,-12));
            int gate=north?-1:1;
            if(lowerWard){
                inhabit(new EntityGoblinTrader(w),at.add(7,71,42*gate));
                inhabit(new EntityGoblinWarrior(w),at.add(-11,75,46*gate));
            }
            if(royalHall){
                BlockPos quarters=upperWorks?at.add(31,34,16):
                        at.add(GoblinDeepWard.KING_X,GoblinDeepWard.KING_Y,GoblinDeepWard.KING_Z);
                EntityGoblinKing king=new EntityGoblinKing(w);
                king.setLocationAndAngles(quarters.getX()+.5,quarters.getY(),quarters.getZ()+.5,90,0);
                king.enablePersistence();king.settle(quarters,10);
                if(upperWorks)king.hideInMine(at);
                w.spawnEntity(king);
                inhabit(new EntityGoblinDefender(w),at.add(12,16,24));
                inhabit(new EntityGoblinDefender(w),at.add(14,16,17));
                net.minecraft.entity.item.EntityMinecartEmpty cart=new net.minecraft.entity.item.EntityMinecartEmpty(
                        w,at.getX()+3.5,16.0625,at.getZ()+12.5);
                w.spawnEntity(cart);
            }
            inhabit(new EntityGoblinWarrior(w),at.add(-11,79,6));
            inhabit(new EntityGoblinWarrior(w),at.add(11,79,-6));
            inhabit(new EntityGoblinGatherer(w),at.add(-7,72,-14));
            inhabit(new EntityGoblinGatherer(w),at.add(7,72,14));
            inhabit(new EntityGoblinDefender(w),at.add(24,92,-7));
            inhabit(new EntityGoblinWarrior(w),at.add(-23,98,-8));
            inhabit(new EntityGoblinWarrior(w),at.add(23,98,-8));
            if(north){inhabit(new EntityGoblinWarrior(w),at.add(-11,79,-43));inhabit(new EntityGoblinGatherer(w),at.add(24,92,-42));}
            if(south){inhabit(new EntityGoblinWarrior(w),at.add(11,79,43));inhabit(new EntityGoblinGatherer(w),at.add(-24,92,42));}
            furnish();
            Set<BlockPos> placed=new LinkedHashSet<>();
            for(BlockPos base:lanterns)if(light(w,base))placed.add(base);
            for(int side:new int[]{-1,1}){
                int shaft=side>0?-3:5;
                BlockPos framing=at.add(side*24,80,shaft+2);
                BlockPos spare=at.add(side*25,79,shaft+1);
                if(lanterns.contains(framing)&&!placed.contains(framing)&&light(w,spare))placed.add(spare);
            }
            int newLights=placed.size();
            if(get(w).relit.add(at))get(w).markDirty();
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft")
                    .info("Placed {} lit goblin lanterns at {}",newLights,at);
            int wings=(north?1:0)+(south?1:0);
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft")
                    .info("Built cliff hamlet at {} (houses {}, bridges {}, lookouts 2, drifts {}, blocks {}, lower ward {}, royal hall {}, decor {})",at,8+4*wings,6+2*wings,drifts,blocks.size(),lowerWard,royalHall,furnished);
        }
        private static final int[] KEEPSAKES={EntityGoblinProp.TOTEM,EntityGoblinProp.DRUM,EntityGoblinProp.CAULDRON,
                EntityGoblinProp.BONES,EntityGoblinProp.RUNE_STONE,EntityGoblinProp.LOOT,EntityGoblinProp.BRAZIER,
                EntityGoblinProp.THRONE,EntityGoblinProp.STASH,EntityGoblinProp.RACK,EntityGoblinProp.GOLD_PILE,
                EntityGoblinProp.SCARECROW,EntityGoblinProp.BANNER_POLE};
        private static final int[] HUNG_THINGS={EntityGoblinProp.SKULLS,EntityGoblinProp.HANGING,EntityGoblinProp.CAGE};
        int furnished;
        /** Trade furnishings inside the cabins and market stalls, mine furnishings on the work platforms. */
        void furnish(){
            int turn=(int)Math.floorMod(w.getSeed()^at.toLong(),(long)KEEPSAKES.length);
            for(int i=0;i<rooms.size();i++){
                Room room=rooms.get(i);
                room.furnish();
                // Against the back wall, so no two houses in a row are furnished alike.
                decor(room.side*(room.x+5),room.y+1,room.z,KEEPSAKES[(turn+i)%KEEPSAKES.length],room.side>0?90:270);
                if(i%2==0)hang(room.side*(room.x+3),room.y+1,room.z,HUNG_THINGS[(turn+i/2)%HUNG_THINGS.length]);
            }
            if(minersYard){
                // Keep x=9 as the clear route from the two-block opening to the planters and rack.
                decor(7,79,-17,EntityGoblinProp.SCARECROW,45);
                decor(8,79,-16,EntityGoblinProp.RACK,90);
                org.apache.logging.log4j.LogManager.getLogger("NecroCraft")
                        .info("Furnished miner balcony at {}",at.add(8,79,-17));
            }
            for(int s:new int[]{-1,1}){
                // Market stalls: goods beside the cauldron and a pole on the open edge, clear of the counter and posts.
                for(int z:new int[]{-15,15}){
                    decor(s*9,72,z+1,z<0?EntityGoblinProp.STASH:EntityGoblinProp.GOLD_PILE,s>0?90:270);
                    decor(s*10,72,z,EntityGoblinProp.BANNER_POLE,s>0?90:270);
                }
            }
            if(!royalHall)return;
            // Carpenter's yard beside the north loading track; tracks, portals and the anvil row stay clear.
            decor(10,16,-41,EntityGoblinProp.ORE_CART,0);
            decor(15,16,-40,EntityGoblinProp.RACK,270);
            decor(10,16,-39,EntityGoblinProp.LOOT,30);
            // Lower scaffold deck, away from its ladder and the opening.
            decor(-16,23,-41,EntityGoblinProp.RACK,90);
            decor(-14,23,-40,EntityGoblinProp.LOOT,200);
            if(south){
                decor(-18,16,41,EntityGoblinProp.ORE_CART,0);
                decor(-13,16,42,EntityGoblinProp.RACK,270);
                decor(-18,16,43,EntityGoblinProp.LOOT,150);
                decor(9,23,44,EntityGoblinProp.RACK,90);
                decor(11,23,45,EntityGoblinProp.LOOT,20);
            }
            if(!upperWorks)return;
            // Work balconies of the upper circuit: the ring openings, the bench and the king's east side stay free.
            decor(-17,34,-12,EntityGoblinProp.ORE_CART,90);
            decor(-18,34,-8,EntityGoblinProp.RACK,90);
            decor(17,34,-14,EntityGoblinProp.ORE_CART,90);
            decor(16,34,-10,EntityGoblinProp.LAMP_POST,0);
        }
        /** Role-specific furniture along the walls; the entrance and the central aisle stay empty. */
        final class Room {
            final int side,x,y,z;
            final GoblinRoomStock type;
            Room(int side,int x,int y,int z){
                this.side=side;this.x=x;this.y=y;this.z=z;
                type=GoblinRoomStock.forHouse(side,x,z);
            }
            BlockPos pos(int depth,int dy,int dz){return at.add(side*(x+depth),y+dy,z+dz);}
            BlockPos chestPos(){return pos(5,1,3);}
            EnumFacing inward(){return side>0?EnumFacing.WEST:EnumFacing.EAST;}

            void planFixtures(){
                planEntry();
                if(blocks.get(pos(5,0,3))==SPRUCE&&blocks.get(chestPos())==AIR&&blocks.get(chestPos().up())==AIR)
                    put(side*(x+5),y+1,z+3,Blocks.CHEST.getDefaultState()
                            .withProperty(BlockChest.FACING,inward()));
                switch(type){
                    case MINER:
                        // A short unloading siding on the gallery's outer lane. The inner lane and threshold stay clear.
                        IBlockState rail=Blocks.RAIL.getDefaultState().withProperty(BlockRail.SHAPE,
                                BlockRailBase.EnumRailDirection.NORTH_SOUTH);
                        for(int dz=-4;dz<=-2;dz++)fixture(-2,1,dz,rail);
                        fixture(5,1,-3,Blocks.COAL_BLOCK.getDefaultState());
                        fixture(4,1,-3,Blocks.IRON_ORE.getDefaultState());
                        fixture(2,1,3,Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING,EnumFacing.NORTH));
                        fixture(3,1,3,Blocks.CRAFTING_TABLE.getDefaultState());
                        break;
                    case TRADER:
                        fixture(1,1,3,OAK);
                        fixture(2,1,3,Blocks.WOODEN_SLAB.getStateFromMeta(5));
                        fixture(5,1,-3,Blocks.BOOKSHELF.getDefaultState());
                        break;
                    case WORKSHOP:
                        fixture(1,1,3,Blocks.CRAFTING_TABLE.getDefaultState());
                        fixture(2,1,3,Blocks.ANVIL.getStateFromMeta(4+(side>0?1:3)));
                        fixture(5,1,-3,FRAME);
                        fixture(5,2,-3,Blocks.WOODEN_SLAB.getStateFromMeta(1));
                        break;
                    case GUARD:
                        fixture(1,1,3,STONE);
                        fixture(2,1,3,Blocks.CAULDRON.getDefaultState());
                        fixture(5,1,-3,OAK);
                        break;
                    case PANTRY:
                        fixture(1,1,3,SPRUCE);
                        fixture(2,1,3,Blocks.HAY_BLOCK.getDefaultState());
                        fixture(5,1,-3,Blocks.CAULDRON.getDefaultState());
                        break;
                }
                wallTorch(3,-3,EnumFacing.SOUTH); // above the bedroll
                wallTorch(3,3,EnumFacing.NORTH);  // on the chest side, not above its lid
            }
            // Identify the work from across the gallery without making the doorway narrower.
            void planEntry(){
                if(type==GoblinRoomStock.TRADER){
                    for(int dz=-2;dz<=2;dz++){
                        BlockPos tile=pos(-1,4,dz);
                        if(blocks.get(tile)==AIR || blocks.get(tile)==null)
                            put(side*(x-1),y+4,z+dz,Blocks.WOOL.getStateFromMeta(dz%2==0?9:4));
                    }
                } else if(type==GoblinRoomStock.MINER || type==GoblinRoomStock.WORKSHOP) {
                    if(blocks.get(pos(0,3,0))!=AIR)
                        put(side*x,y+3,z,type==GoblinRoomStock.MINER?GoblinRavine.DARK_SLATE:FRAME);
                    for(int dz:new int[]{-1,1}){
                        BlockPos peg=pos(-1,3,dz);
                        if(blocks.get(peg)==AIR || blocks.get(peg)==null)
                            put(side*(x-1),y+3,z+dz,type==GoblinRoomStock.MINER?IRON:
                                Blocks.DARK_OAK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,inward()));
                    }
                }
            }

            void fixture(int depth,int dy,int dz,IBlockState state){
                BlockPos p=pos(depth,dy,dz);
                if(blocks.get(p)==AIR&&blocks.get(p.down())!=null&&blocks.get(p.down()).isFullCube())
                    put(side*(x+depth),y+dy,z+dz,state);
            }
            void wallTorch(int depth,int dz,EnumFacing facing){
                BlockPos candle=pos(depth,2,dz);
                IBlockState wall=blocks.get(candle.offset(facing.getOpposite()));
                if(blocks.get(candle)==AIR&&wall!=null&&wall.isFullCube()){
                    // BlockTorch checks its support on addition; build both walls first.
                    blocks.remove(candle);
                    put(side*(x+depth),y+2,z+dz,GoblinDecor.ROOM_TORCH.getDefaultState()
                            .withProperty(BlockTorch.FACING,facing));
                }
            }
            void furnish(){
                float facing=side>0?90:270;
                decor(side*(x+3),y+1,z-3,EntityGoblinProp.BEDROLL,0);
                TileEntity tile=w.getTileEntity(chestPos());
                if(tile instanceof TileEntityChest)
                    type.fill((TileEntityChest)tile,new java.util.Random(w.getSeed()^chestPos().toLong()));
                if(x==13&&z==-16||x==25&&z==14)
                    decor(side*(x+4),y+1,z+2,EntityGoblinProp.MAP_TABLE,facing);
                else if(x==13&&z==15||x==25&&(z==-17||Math.abs(z)==46))
                    decor(side*(x+4),y+1,z+2,EntityGoblinProp.GOLD_PILE,facing);
                else if(type==GoblinRoomStock.WORKSHOP||type==GoblinRoomStock.PANTRY)
                    decor(side*(x+4),y+1,z+2,EntityGoblinProp.RACK,facing);
                if(type==GoblinRoomStock.MINER && x==13 && z==-16 && side==1 && minersYard){
                    BlockPos stop=pos(-2,1,-3);
                    if(w.getBlockState(stop).getBlock()==Blocks.RAIL && !EntityGoblinRailCart.occupied(w,stop,null))
                        w.spawnEntity(EntityGoblinRailCart.at(w,stop,0));
                }
                BlockPos room=pos(3,1,-2);
                BlockPos post=type==GoblinRoomStock.TRADER?pos(1,1,1):workPost();
                if(!walkable(post)||!walkable(room))return;
                EntityGoblin resident=type==GoblinRoomStock.TRADER?new EntityGoblinTrader(w):
                        type==GoblinRoomStock.GUARD?new EntityGoblinDefender(w):new EntityGoblinGatherer(w);
                resident.setLocationAndAngles(post.getX()+.5,post.getY(),post.getZ()+.5,facing,0);
                resident.enablePersistence();
                resident.settleWithRoom(post,room);
                w.spawnEntity(resident);
            }
            BlockPos workPost(){
                if(type==GoblinRoomStock.MINER)
                    for(int dz:new int[]{-3,3,-2,2,-1,1,0}){
                        BlockPos p=pos(-1,1,dz);
                        if(walkable(p)&&w.getBlockState(p.offset(inward())).getBlock()==Blocks.RAIL)return p;
                    }
                return pos(-1,1,0);
            }
            boolean walkable(BlockPos p){
                return w.isBlockLoaded(p)&&w.isAirBlock(p)&&w.isAirBlock(p.up())
                        &&w.getBlockState(p.down()).isSideSolid(w,p.down(),EnumFacing.UP);
            }
        }
        /** Hangs a thing from the first block above the given place, if it has the room to hang. */
        void hang(int x,int y,int z,int kind){
            BlockPos p=at.add(x,y,z);
            for(int up=3;up<=8;up++){
                BlockPos hold=p.up(up);
                if(!w.isBlockLoaded(hold)||w.isAirBlock(hold))continue;
                if(!w.isAirBlock(hold.down())||!w.getEntitiesWithinAABB(EntityGoblinProp.class,
                        new net.minecraft.util.math.AxisAlignedBB(hold.down(2))).isEmpty())return;
                boolean full=w.getBlockState(hold).isFullBlock();
                if(w.spawnEntity(new EntityGoblinProp(w,kind,hold.getX()+.5,hold.getY()+(full?0:.1),hold.getZ()+.5,0)))furnished++;
                return;
            }
        }
        void decor(int x,int y,int z,int kind,float yaw){
            BlockPos p=at.add(x,y,z);
            if(!w.isBlockLoaded(p)||w.getBlockState(p.down()).getBlock()!=Blocks.PLANKS)return;
            int clear=kind==EntityGoblinProp.BANNER_POLE?4:kind==EntityGoblinProp.LAMP_POST?3:kind==EntityGoblinProp.BEDROLL?1:2;
            for(int k=0;k<clear;k++)if(!w.isAirBlock(p.up(k)))return;
            if(!w.getEntitiesWithinAABB(EntityGoblinProp.class,new net.minecraft.util.math.AxisAlignedBB(p)).isEmpty())return;
            GoblinCamp.prop(w,p,kind,yaw);
            furnished++;
        }
        private void inhabit(EntityLiving e,BlockPos p){
            if(!w.isAirBlock(p)||!w.isAirBlock(p.up()))return;
            e.setPosition(p.getX()+.5,p.getY(),p.getZ()+.5);e.enablePersistence();
            if(e instanceof EntityGoblin)((EntityGoblin)e).settle(p,7);
            w.spawnEntity(e);
        }
    }
    @Override public void readFromNBT(NBTTagCompound n){ read(n.getIntArray("Pending"),pending);read(n.getIntArray("Finished"),finished);read(n.getIntArray("Relit"),relit); }
    private static void read(int[] data,Set<BlockPos> out){
        out.clear();for(int i=0;i+1<data.length;i+=2)out.add(new BlockPos(data[i],0,data[i+1]));
    }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound n){n.setIntArray("Pending",pack(pending));n.setIntArray("Finished",pack(finished));n.setIntArray("Relit",pack(relit));return n;}
    private static int[] pack(Set<BlockPos> in){
        int[] out=new int[in.size()*2];int i=0;
        for(BlockPos p:in){out[i++]=p.getX();out[i++]=p.getZ();}return out;
    }
}
