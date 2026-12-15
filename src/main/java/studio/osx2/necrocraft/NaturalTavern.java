package studio.osx2.necrocraft;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockColored;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;

/** The Copper Mug. Candidate chunks are recorded as they populate; never load neighbors to place it. */
@Mod.EventBusSubscriber(modid="necrocraft")
public final class NaturalTavern {
    private static final String KEY="NecrocraftCopperMug";
    private static final int GRID=16, SPAN_X=24, SPAN_Z=17;
    private static final IBlockState DARK=Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT,BlockPlanks.EnumType.DARK_OAK),
      SPRUCE=Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT,BlockPlanks.EnumType.SPRUCE),
      LOG=Blocks.LOG2.getDefaultState().withProperty(BlockNewLog.VARIANT,BlockPlanks.EnumType.DARK_OAK),
      STONE=Blocks.STONEBRICK.getDefaultState(), COBBLE=Blocks.COBBLESTONE.getDefaultState(),
      RED=Blocks.RED_NETHER_BRICK.getDefaultState(), BLACK=Blocks.NETHER_BRICK.getDefaultState(),
      RAIL=Blocks.DARK_OAK_FENCE.getDefaultState(), IRON=Blocks.IRON_BARS.getDefaultState(),
      GOLD=Blocks.GLOWSTONE.getDefaultState(), TABLE=Blocks.DARK_OAK_FENCE.getDefaultState(),
      GLASS=Blocks.STAINED_GLASS_PANE.getDefaultState().withProperty(net.minecraft.block.BlockStainedGlassPane.COLOR,EnumDyeColor.ORANGE),
      CARPET=Blocks.CARPET.getDefaultState().withProperty(BlockColored.COLOR,EnumDyeColor.RED);
    public static final class Survey extends WorldSavedData {
      final NBTTagCompound sites=new NBTTagCompound();
      public Survey(String key){super(key);}
      @Override public void readFromNBT(NBTTagCompound n){sites.merge(n.getCompoundTag("Sites"));}
      @Override public NBTTagCompound writeToNBT(NBTTagCompound n){n.setTag("Sites",sites);return n;}
      void set(String key,int state){sites.setInteger(key,state);markDirty();}
    }
    private static Survey survey(WorldServer w){
      Survey s=(Survey)w.getPerWorldStorage().getOrLoadData(Survey.class,KEY);
      if(s==null){s=new Survey(KEY);w.getPerWorldStorage().setData(KEY,s);}
      return s;
    }
    private static Random region(World w,int rx,int rz){
      return new Random(w.getSeed() ^ rx*341873128712L ^ rz*132897987541L ^ 0xA71E4B29D8L);
    }
    @SubscribeEvent public static void populated(PopulateChunkEvent.Post e){
      if(!(e.getWorld() instanceof WorldServer)||e.getWorld().provider.getDimension()!=0)return;
      WorldServer w=(WorldServer)e.getWorld();
      int x=e.getChunkX(),z=e.getChunkZ(),rx=Math.floorDiv(x,GRID),rz=Math.floorDiv(z,GRID);
      Random r=region(w,rx,rz);
      if(x!=rx*GRID+5+r.nextInt(6)||z!=rz*GRID+5+r.nextInt(6))return;
      String id=x+","+z;
      Survey s=survey(w);
      if(!s.sites.hasKey(id))s.set(id,1);
    }
    @SubscribeEvent public static void place(TickEvent.WorldTickEvent e){
      if(e.phase!=TickEvent.Phase.END||!(e.world instanceof WorldServer)||e.world.provider.getDimension()!=0||e.world.getTotalWorldTime()%20!=0||e.world.playerEntities.isEmpty())return;
      WorldServer w=(WorldServer)e.world;
      Survey s=survey(w);
      for(String id:new ArrayList<>(s.sites.getKeySet())){
        if(s.sites.getInteger(id)!=1)continue;
        String[] parts=id.split(",");
        int x=Integer.parseInt(parts[0])*16+8,z=Integer.parseInt(parts[1])*16+8;
        boolean nearby=w.playerEntities.stream().anyMatch(p->Math.abs(p.posX-x)<92&&Math.abs(p.posZ-z)<92);
        if(!nearby||!allLoaded(w,x,z))continue;
        // A 45-block hall needs flatter ground than a village house.
        // Look for a shelf nearby without forcing generation or mixing with builds.
        int[][] offsets={{0,0},{16,0},{-16,0},{0,16},{0,-16},{16,16},{16,-16},{-16,16},{-16,-16},
         {32,0},{-32,0},{0,32},{0,-32},{32,16},{-32,16},{32,-16},{-32,-16},{16,32},{-16,32},{16,-32},{-16,-32}};
        int y=-1, sx=x,sz=z;boolean pending=false;
        for(int[] d:offsets){
          int a=x+d[0],b=z+d[1];
          if(!allLoaded(w,a,b)){pending=true;continue;}
          int height=site(w,a,b);
          if(height>0&&!protectedWorks(w,a,height,b)){sx=a;sz=b;y=height;break;}
        }
        if(y<0){if(!pending)s.set(id,2);continue;}
        Hall h=new Hall(w,sx,y,sz);
        h.build();
        h.residents(id);
        s.set(id,3);
        LogManager.getLogger("NecroCraft").info("COPPER_MUG_NATURAL seed={} x={} y={} z={} region={}",w.getSeed(),sx,y,sz,id);
        return; // at most one structure per tick
      }
    }
    private static boolean allLoaded(WorldServer w,int x,int z){
      for(int a=(x-SPAN_X)>>4;a<=(x+SPAN_X)>>4;a++)for(int b=(z-SPAN_Z)>>4;b<=(z+SPAN_Z)>>4;b++)
        if(w.getChunkProvider().getLoadedChunk(a,b)==null)return false;
      return true;
    }
    private static int ground(WorldServer w,int x,int z){
      BlockPos p=new BlockPos(x,Math.min(254,w.getHeight(x,z)),z);
      for(int i=0;i<34;i++,p=p.down()){
        IBlockState s=w.getBlockState(p);Material m=s.getMaterial();
        if(m.isLiquid())return -1;
        if(m.blocksMovement()&&m!=Material.LEAVES&&m!=Material.WOOD)return p.getY();
      }
      return -1;
    }
    private static int site(WorldServer w,int x,int z){
      BlockPos p=new BlockPos(x,64,z);
      if(BiomeDictionary.hasType(w.getBiome(p),BiomeDictionary.Type.OCEAN)
       ||BiomeDictionary.hasType(w.getBiome(p),BiomeDictionary.Type.RIVER)
       ||BiomeDictionary.hasType(w.getBiome(p),BiomeDictionary.Type.SWAMP))return -1;
      int low=256,high=0;
      for(int a=-22;a<=22;a+=4)for(int b=-14;b<=14;b+=4){
        int y=ground(w,x+a,z+b);
        if(y<57||y>210)return -1;
        low=Math.min(low,y);high=Math.max(high,y);
      }
      return high-low<=13?high+1:-1;
    }
    private static boolean protectedWorks(WorldServer w,int x,int y,int z){
      BlockPos.MutableBlockPos p=new BlockPos.MutableBlockPos();
      for(int a=-23;a<=23;a++)for(int b=-15;b<=15;b++)for(int h=-2;h<=27;h++){
        p.setPos(x+a,y+h,z+b);
        IBlockState state=w.getBlockState(p);Block block=state.getBlock();
        if(block==Blocks.PLANKS||block==Blocks.COBBLESTONE||block==Blocks.STONEBRICK||
           block==Blocks.BRICK_BLOCK||block.hasTileEntity(state))return true;
      }
      return false;
    }
    private static IBlockState log(net.minecraft.block.BlockLog.EnumAxis axis){return LOG.withProperty(net.minecraft.block.BlockLog.LOG_AXIS,axis);}
    private static IBlockState stair(Block b,EnumFacing f){return b.getDefaultState().withProperty(BlockStairs.FACING,f);}
    private static IBlockState slab(net.minecraft.block.BlockPlanks.EnumType wood){return Blocks.WOODEN_SLAB.getDefaultState().withProperty(net.minecraft.block.BlockWoodSlab.VARIANT,wood);}
    private static final class Hall {
      final WorldServer w;final int ox,oy,oz;
      Hall(WorldServer w,int x,int y,int z){this.w=w;ox=x;oy=y;oz=z;}
      BlockPos p(int x,int y,int z){return new BlockPos(ox+x,oy+y,oz+z);}
      void set(int x,int y,int z,IBlockState s){BlockPos p=p(x,y,z);if(w.getBlockState(p)!=s)w.setBlockState(p,s,2);}
      void fill(int x,int y,int z,int X,int Y,int Z,IBlockState s){
        for(int i=x;i<=X;i++)for(int k=z;k<=Z;k++)for(int j=y;j<=Y;j++)set(i,j,k,s);
      }
      void air(int x,int y,int z,int X,int Y,int Z){
        for(int i=x;i<=X;i++)for(int k=z;k<=Z;k++)for(int j=y;j<=Y;j++){BlockPos p=p(i,j,k);if(!w.isAirBlock(p))w.setBlockState(p,Blocks.AIR.getDefaultState(),2);}
      }
      void timber(int x,int z,int y,int Y){for(int j=y;j<=Y;j++)set(x,j,z,LOG);}
      void lamp(int x,int y,int z){
        set(x,y,z,GOLD);set(x,y+1,z,slab(BlockPlanks.EnumType.DARK_OAK));set(x,y-1,z,slab(BlockPlanks.EnumType.DARK_OAK));
        set(x-1,y,z,IRON);set(x+1,y,z,IRON);set(x,y,z-1,IRON);set(x,y,z+1,IRON);
      }
      void banner(int x,int y,int z,EnumFacing facing){
        BlockPos at=p(x,y,z);
        set(x,y,z,Blocks.WALL_BANNER.getDefaultState().withProperty(BlockHorizontal.FACING,facing));
        TileEntity te=w.getTileEntity(at);
        if(te instanceof TileEntityBanner){
          NBTTagCompound n=te.writeToNBT(new NBTTagCompound());n.setInteger("Base",EnumDyeColor.RED.getDyeDamage());
          NBTTagList list=new NBTTagList();
          for(String pat:new String[]{"bo","mc","cs"}){NBTTagCompound item=new NBTTagCompound();item.setString("Pattern",pat);item.setInteger("Color",EnumDyeColor.ORANGE.getDyeDamage());list.appendTag(item);}
          n.setTag("Patterns",list);te.readFromNBT(n);te.markDirty();w.notifyBlockUpdate(at,w.getBlockState(at),w.getBlockState(at),2);
        }
      }
      void signs(int x,int y,int z){
        set(x,y,z,Blocks.WALL_SIGN.getDefaultState().withProperty(BlockHorizontal.FACING,EnumFacing.NORTH));
        TileEntity te=w.getTileEntity(p(x,y,z));if(te instanceof TileEntitySign){
          TileEntitySign t=(TileEntitySign)te;
          t.signText[0]=new TextComponentString("МЕДНАЯ КРУЖКА");t.signText[1]=new TextComponentString("Таверна охотников");
          t.signText[2]=new TextComponentString("The Copper Mug");t.markDirty();
        }
      }
      void wallZ(int z,EnumFacing out){
        for(int x=-19;x<=19;x++){
          boolean post=(x+19)%5==0||Math.abs(x)==19;
          for(int y=1;y<=10;y++){
            IBlockState s=post?LOG:y==5||y==9?log(net.minecraft.block.BlockLog.EnumAxis.X):((x+y)%5==0?SPRUCE:DARK);
            if(!post&&(y==2||y==3||y==7||y==8)&&(x+19)%5>=2&&(x+19)%5<=3)s=GLASS;
            set(x,y,z,s);
            if(post&&y==4)set(x,y,z+out.getFrontOffsetZ(),stair(Blocks.DARK_OAK_STAIRS,out));
          }
        }
      }
      void wallX(int x,EnumFacing out){
        for(int z=-9;z<=10;z++){
          boolean post=(z+10)%5==0;
          for(int y=1;y<=10;y++){
            IBlockState s=post?LOG:y==5||y==9?log(net.minecraft.block.BlockLog.EnumAxis.Z):((z+y)%5==0?SPRUCE:DARK);
            if(!post&&(y==2||y==3||y==7||y==8)&&(z+10)%5>=2&&(z+10)%5<=3)s=GLASS;
            set(x,y,z,s);
          }
        }
      }
      void mainRoof(){
        for(int z=-12;z<=12;z++){
          int y=11+(12-Math.abs(z))*4/5;
          for(int x=-21;x<=21;x++){
            set(x,y,z,(x%6==0||z==0)?BLACK:RED);
            if(z%3==0)set(x,y-1,z,BLACK);
            if(x==-21||x==21)set(x,y-1,z,log(net.minecraft.block.BlockLog.EnumAxis.Z));
          }
          if(z!=0){
            EnumFacing slope=z<0?EnumFacing.SOUTH:EnumFacing.NORTH;
            for(int x=-21;x<=21;x++)if((12-Math.abs(z))%5!=0)set(x,y+1,z,stair(Blocks.NETHER_BRICK_STAIRS,slope));
          }
        }
        for(int x:new int[]{-19,19})for(int z=-10;z<=11;z++)
          for(int y=11;y<11+(12-Math.abs(z))*4/5;y++)set(x,y,z,(z%4==0||y==11)?LOG:DARK);
        for(int x=-19;x<=19;x+=6){set(x,21,0,LOG);set(x,22,0,RAIL);}
      }
      void gable(int center,int half,int front,int back,int eave){
        for(int xx=-half-1;xx<=half+1;xx++){
          int y=eave+half+1-Math.abs(xx);
          for(int z=front;z<=back;z++){
            set(center+xx,y,z,z==front||z==back||xx==0?BLACK:RED);
            if(xx!=0)set(center+xx,y+1,z,stair(Blocks.NETHER_BRICK_STAIRS,xx<0?EnumFacing.EAST:EnumFacing.WEST));
          }
          set(center+xx,y-1,front,LOG);
          for(int a=eave-3;a<y-1;a++){
            boolean beam=Math.abs(xx)==half||xx==0||a==eave-2||a==y-2;
            boolean window=Math.abs(xx)<=2&&Math.abs(xx)>0&&a>=eave-1&&a<=eave+2&&!beam;
            set(center+xx,a,front+1,window?GLASS:beam?LOG:(a+xx)%3==0?SPRUCE:DARK);
          }
          if(xx==0){set(center,y+1,front,IRON);set(center,y+2,front,IRON);}
        }
      }
      void table(int x,int z, int y){
        for(int i=0;i<3;i++){set(x+i,y,z,TABLE);set(x+i,y+1,z,slab(BlockPlanks.EnumType.DARK_OAK));
          set(x+i,y,z-1,stair(Blocks.SPRUCE_STAIRS,EnumFacing.SOUTH));
          set(x+i,y,z+1,stair(Blocks.SPRUCE_STAIRS,EnumFacing.NORTH));}
        set(x+1,y+2,z,Blocks.FLOWER_POT.getDefaultState());
      }
      void ring(int z){
        for(int y=10;y<=17;y++)set(0,y,z,IRON);
        for(int x=-3;x<=3;x++)for(int v=-3;v<=3;v++){
          int a=Math.abs(x),b=Math.abs(v);
          if(a+b==4||a+b==3&&(a==3||b==3)){
            set(x,9,z+v,LOG);
            if((x+v)%2==0){set(x,10,z+v,GOLD);set(x,11,z+v,slab(BlockPlanks.EnumType.DARK_OAK));}
          }
          if(a+b<=2&&(x==0||v==0))set(x,9,z+v,IRON);
        }
        for(int s:new int[]{-1,1})for(int a=1;a<=3;a++){set(s*a,12-a,z,IRON);set(0,12-a,z+s*a,IRON);}
      }
      void chimney(){
        for(int y=1;y<=25;y++)for(int x=5;x<=10;x++)for(int z=9;z<=12;z++)
          if(y<=7||x>=6&&x<=9)set(x,y,z,((x+y+z)%4==0?COBBLE:STONE));
        fill(6,1,8,9,1,9,Blocks.MAGMA.getDefaultState());
        fill(6,2,9,9,3,9,GOLD);
        fill(6,2,8,9,3,8,Blocks.STAINED_GLASS.getDefaultState().withProperty(net.minecraft.block.BlockStainedGlass.COLOR,EnumDyeColor.ORANGE));
        for(int x=4;x<=11;x++)set(x,4,8,stair(Blocks.STONE_BRICK_STAIRS,EnumFacing.NORTH));
        for(int x=5;x<=10;x++)for(int z=8;z<=13;z++){set(x,25,z,COBBLE);if(x==5||x==10||z==8||z==13)set(x,26,z,STONE);}
      }
      void build(){
        air(-23,0,-15,23,27,15);
        for(int x=-22;x<=22;x++)for(int z=-14;z<=14;z++){
          int solid=ground(w,ox+x,oz+z)-oy;
          for(int y=Math.max(-12,solid+1);y<=-1;y++)set(x,y,z,(x+z+y)%5==0?COBBLE:STONE);
          set(x,0,z,Math.abs(x)<=19&&z>=-10&&z<=11?((x+z)%7==0?SPRUCE:DARK):((x-z)%4==0?COBBLE:STONE));
        }
        for(int x=-3;x<=3;x++)set(x,0,-15,stair(Blocks.STONE_BRICK_STAIRS,EnumFacing.SOUTH));
        wallZ(-10,EnumFacing.NORTH);wallZ(11,EnumFacing.SOUTH);wallX(-19,EnumFacing.WEST);wallX(19,EnumFacing.EAST);
        air(-2,1,-10,2,3,-10);for(int x=-3;x<=3;x++)set(x,4,-10,log(net.minecraft.block.BlockLog.EnumAxis.X));
        for(int x:new int[]{-22,22})for(int z=-12;z<=12;z+=4)timber(x,z,1,10);
        for(int x=-21;x<=21;x++){
          for(int z=-13;z<=-10;z++)set(x,5,z,DARK);
          if(Math.abs(x)>2)set(x,6,-13,RAIL);
          if(Math.abs(x)>2&&x%2==0)set(x,4,-13,stair(Blocks.DARK_OAK_STAIRS,EnumFacing.NORTH));
          for(int z=-16;z<=-14;z++)if(Math.abs(x)>4)set(x,4+(z+16),z,stair(Blocks.NETHER_BRICK_STAIRS,EnumFacing.SOUTH));
        }
        for(int x=-21;x<=21;x+=5){timber(x,-13,1,5);if(Math.abs(x)>2)lamp(x,3,-13);}
        for(int x:new int[]{-22,22})for(int z=-13;z<=13;z++){
          for(int dx=0;dx<3;dx++)set(x+(x<0?dx:-dx),5,z,DARK);
          set(x,6,z,RAIL);
        }
        for(int x=-18;x<=18;x++)for(int z=-9;z<=10;z++)
          if(Math.abs(x)>=12||z>=8){set(x,5,z,SPRUCE);if(Math.abs(x)==12||z==8)set(x,6,z,RAIL);}
        for(int x:new int[]{-14,-10,10,14})for(int z:new int[]{-4,5})timber(x,z,1,11);
        for(int x=-16;x<=16;x++)for(int z:new int[]{-4,5})set(x,10,z,log(net.minecraft.block.BlockLog.EnumAxis.X));
        for(int x:new int[]{-15,15})for(int i=0;i<5;i++){
          for(int v=0;v<2;v++)set(x+v,i+1,-6+i,stair(Blocks.DARK_OAK_STAIRS,EnumFacing.SOUTH));
          set(x-1,i+1,-6+i,RAIL);
        }
        for(int i=-2;i<=4;i++)set(0,1,i,CARPET);
        for(int x:new int[]{-8,5})for(int z:new int[]{-4,1,6})table(x,z,1);
        for(int x:new int[]{-16,13})for(int z:new int[]{1,6})table(x,z,6);
        for(int x=-12;x<=1;x++){set(x,1,8,LOG);set(x,2,8,slab(BlockPlanks.EnumType.DARK_OAK));
          set(x,1,10,x%2==0?LOG:SPRUCE);if(x%2==0){set(x,3,10,slab(BlockPlanks.EnumType.SPRUCE));set(x,4,10,Blocks.FLOWER_POT.getDefaultState());}}
        for(int x:new int[]{-14,-10,10,14})for(int z:new int[]{-3,6})lamp(x,4,z);
        for(int x:new int[]{-14,14})for(int z:new int[]{-3,6})lamp(x,8,z);
        mainRoof();gable(-13,5,-12,-5,13);gable(0,6,-13,-5,13);gable(13,5,-12,-5,13);
        gable(-12,4,7,13,13);gable(12,4,7,13,13);
        chimney();ring(-3);ring(5);
        for(int x:new int[]{-14,0,14})banner(x,8,-11,EnumFacing.NORTH);
        for(int x:new int[]{-11,11}){banner(x,8,4,EnumFacing.NORTH);banner(x,8,-5,EnumFacing.SOUTH);}
        timber(-22,-15,1,7);for(int x=-22;x<=-17;x++)set(x,7,-15,log(net.minecraft.block.BlockLog.EnumAxis.X));
        for(int x=-20;x<=-17;x++)for(int y=3;y<=6;y++)set(x,y,-15,DARK);
        for(int x=-19;x<=-18;x++)for(int y=4;y<=5;y++)set(x,y,-16,GOLD);
        set(-17,5,-16,GOLD);set(-18,6,-16,slab(BlockPlanks.EnumType.SPRUCE));set(-19,6,-16,slab(BlockPlanks.EnumType.SPRUCE));
        signs(0,4,-11);lamp(-4,3,-11);lamp(4,3,-11);
      }
      void residents(String key){
        int[][] pos={{-6,1,6},{-9,1,-1},{9,1,3},{-10,1,4},{11,1,-1},{-13,6,3},{13,6,5},{8,1,5}};
        String[] names={"Хозяин Медной Кружки","Мира","Кайд","Рея","Орин","Петра","Лорн","Вера"};
        for(int i=0;i<pos.length;i++){
          UUID id=UUID.nameUUIDFromBytes((w.getSeed()+":"+key+":inn:"+i).getBytes(StandardCharsets.UTF_8));
          if(w.getEntityFromUuid(id)!=null)continue;
          int[] a=pos[i];BlockPos at=p(a[0],a[1],a[2]);EntityMercenary m=EntityMercenary.create(w,i==0?0:(i-1)%7);
          m.setUniqueId(id);m.setLocationAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,(i%4)*90,0);
          m.renderYawOffset=m.rotationYawHead=m.rotationYaw;m.enablePersistence();m.setHomePosAndDistance(at,10);
          m.waitAt(null,null,-1);m.setCustomNameTag(names[i]);
          m.getEntityData().setBoolean("TavernResident",true);m.getEntityData().setBoolean("TavernHost",i==0);
          m.getEntityData().setLong("TavernHome",at.toLong());
          if(i==0)m.setNoAI(true);
          w.spawnEntity(m);
        }
      }
    }
    @SubscribeEvent public static void host(PlayerInteractEvent.EntityInteract e){
      if(e.getHand()!=EnumHand.MAIN_HAND||!(e.getEntityPlayer() instanceof EntityPlayerMP)||!(e.getTarget() instanceof EntityMercenary))return;
      EntityMercenary h=(EntityMercenary)e.getTarget();if(!h.getEntityData().getBoolean("TavernHost"))return;
      e.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);e.setCanceled(true);
      MercenaryCompany.tavernOffer((EntityPlayerMP)e.getEntityPlayer(),h.getPosition().north(4));
    }
    @SubscribeEvent public static void patron(LivingEvent.LivingUpdateEvent e){
      if(!(e.getEntityLiving() instanceof EntityMercenary)||e.getEntityLiving().world.isRemote)return;
      EntityMercenary m=(EntityMercenary)e.getEntityLiving();
      if(!m.getEntityData().getBoolean("TavernResident")||m.getEntityData().getBoolean("TavernHost")||m.ticksExisted%74!=0)return;
      BlockPos p=BlockPos.fromLong(m.getEntityData().getLong("TavernHome"));
      if(m.getDistanceSq(p)>45)m.getNavigator().tryMoveToXYZ(p.getX()+.5,p.getY(),p.getZ()+.5,.65);
      else if(m.getRNG().nextBoolean()){
        int x=p.getX()+m.getRNG().nextInt(5)-2,z=p.getZ()+m.getRNG().nextInt(5)-2;
        BlockPos to=new BlockPos(x,p.getY(),z);
        if(m.world.isAirBlock(to)&&m.world.getBlockState(to.down()).isTopSolid())m.getNavigator().tryMoveToXYZ(x+.5,p.getY(),z+.5,.53);
      }
    }
}

