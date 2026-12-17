package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RunePuzzleRooms extends WorldSavedData {
    private static final String KEY="necro_rune_rooms";
    private static final PropertyInteger STYLE=PropertyInteger.create("style",0,9);
    private static final Block PAD=make("rune_trial_pad"), LIT=make("rune_trial_lit"), ALTAR=make("rune_trial_altar");
    private static final int[] TYPES={4,5,6,7,8,9,12,13,14,15};
    private final NBTTagCompound rooms=new NBTTagCompound();
    public RunePuzzleRooms(){super(KEY);}
    public RunePuzzleRooms(String name){super(name);}
    private static Block make(String id){
        return new Block(Material.ROCK){
            @Override public boolean isOpaqueCube(IBlockState s){return false;}
            @Override public boolean isFullCube(IBlockState s){return false;}
            @Override public net.minecraft.block.material.EnumPushReaction getMobilityFlag(IBlockState s){return net.minecraft.block.material.EnumPushReaction.BLOCK;}
            @Override public net.minecraft.util.math.AxisAlignedBB getCollisionBoundingBox(IBlockState s,net.minecraft.world.IBlockAccess w,BlockPos pos){return this==ALTAR?FULL_BLOCK_AABB:NULL_AABB;}
            @Override public net.minecraft.util.math.AxisAlignedBB getBoundingBox(IBlockState s,net.minecraft.world.IBlockAccess w,BlockPos pos){return this==ALTAR?FULL_BLOCK_AABB:new net.minecraft.util.math.AxisAlignedBB(0,0,0,1,.375,1);}
            @Override protected BlockStateContainer createBlockState(){return new BlockStateContainer(this,STYLE);}
            @Override public int getMetaFromState(IBlockState s){return s.getValue(STYLE);}
            @Override public IBlockState getStateFromMeta(int meta){return getDefaultState().withProperty(STYLE,Math.max(0,Math.min(9,meta)));}
        }.setBlockUnbreakable().setResistance(6000000F)
            .setRegistryName(NecroCraft.ID,id).setUnlocalizedName(NecroCraft.ID+"."+id);
    }
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e){e.getRegistry().registerAll(PAD,LIT,ALTAR);}
    static RunePuzzleRooms get(WorldServer w){
        RunePuzzleRooms data=(RunePuzzleRooms)w.getPerWorldStorage().getOrLoadData(RunePuzzleRooms.class,KEY);
        if(data==null){data=new RunePuzzleRooms();w.getPerWorldStorage().setData(KEY,data);}
        return data;
    }
    @Override public void readFromNBT(NBTTagCompound tag){
        NBTTagCompound stored=tag.getCompoundTag("Rooms");
        for(String k:stored.getKeySet())rooms.setTag(k,stored.getTag(k).copy());
        for(String k:stored.getKeySet())index(BlockPos.fromLong(Long.parseLong(k)));
    }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag){tag.setTag("Rooms",rooms.copy());return tag;}
    private static String key(BlockPos center){return Long.toString(center.toLong());}
    private static int type(int meta){for(int i=0;i<TYPES.length;i++)if(TYPES[i]==meta)return i;return -1;}
    public static BlockPos altar(BlockPos center){return center.add(0,1,-5);}
    private static BlockPos pad(BlockPos c,int i){return c.add((i%3-1)*3,1,(i/3-1)*3);}
    static int atAltar(WorldServer w, BlockPos pos) {
        IBlockState state = w.getBlockState(pos);
        if (state.getBlock() != ALTAR) return -1;
        BlockPos c = pos.subtract(altar(BlockPos.ORIGIN));
        int meta = get(w).rooms.getCompoundTag(key(c)).getInteger("Meta");
        return type(meta) == state.getValue(STYLE) ? meta : -1;
    }
    public static boolean solved(WorldServer w,BlockPos c,int meta){NBTTagCompound n=get(w).rooms.getCompoundTag(key(c));return n.hasKey("Meta")&&n.getInteger("Meta")==meta&&n.getBoolean("Solved");}
    private final java.util.Map<Long,java.util.Set<BlockPos>> nearby=new java.util.HashMap<>();
    private void index(BlockPos c){
        for(int x=(c.getX()-6)>>4;x<=(c.getX()+6)>>4;x++)
            for(int z=(c.getZ()-6)>>4;z<=(c.getZ()+6)>>4;z++)
                nearby.computeIfAbsent(net.minecraft.util.math.ChunkPos.asLong(x,z),k->new java.util.HashSet<>()).add(c);
    }
    /** Reuse the existing registered rune block and its model without making a legacy room. */
    static void templeAltar(WorldServer w,BlockPos p,int meta){
        int style=type(meta);
        if(style>=0)w.setBlockState(p,ALTAR.getStateFromMeta(style),2);
    }

    /** Known old shrines only, using their existing chunk index and never probing world chunks. */
    static boolean nearLegacyTemple(WorldServer w,BlockPos at,int radius){
        RunePuzzleRooms data=get(w);
        int square=radius*radius;
        for(int x=(at.getX()-radius)>>4;x<=(at.getX()+radius)>>4;x++)
            for(int z=(at.getZ()-radius)>>4;z<=(at.getZ()+radius)>>4;z++){
                long key=net.minecraft.util.math.ChunkPos.asLong(x,z);
                java.util.Set<BlockPos> centers=data.nearby.get(key);
                if(centers==null)continue;
                for(BlockPos c:centers){
                    int dx=c.getX()-at.getX(),dz=c.getZ()-at.getZ();
                    if(dx*dx+dz*dz<square)return true;
                }
            }
        return false;
    }
    BlockPos find(BlockPos b){
        long chunk=net.minecraft.util.math.ChunkPos.asLong(b.getX()>>4,b.getZ()>>4);
        for(BlockPos c:nearby.getOrDefault(chunk,java.util.Collections.emptySet()))
            if(Math.abs(c.getX()-b.getX())<=6 && Math.abs(c.getZ()-b.getZ())<=6
                   && b.getY()>c.getY()&&b.getY()<=c.getY()+5)return c;
        return null;
    }
    NBTTagCompound room(BlockPos c){return rooms.getCompoundTag(key(c));}
    static boolean earned(WorldServer w,BlockPos c,EntityPlayerMP p){
        return get(w).rooms.getCompoundTag(key(c)).getBoolean("Won"+p.getUniqueID());
    }
    static void panel(WorldServer w,BlockPos b,int meta,boolean lit){
        IBlockState s=(lit?LIT:PAD).getStateFromMeta(type(meta));
        if(w.getBlockState(b)!=s)w.setBlockState(b,s,2);
    }
    private static BlockPos well(BlockPos c,int i){
        return c.add((i-1)*3,1,i==1?3:-2);
    }
    private static boolean elemental(int m){return m==5||m==6||m==7||m==9;}
    public static void build(WorldServer w,BlockPos c,int m){
        if(type(m)<0||RuneItem.decommissioned(m))return;
        RunePuzzleRooms d=get(w);
        NBTTagCompound n=new NBTTagCompound();
        n.setInteger("Meta",m);
        d.rooms.setTag(key(c),n);
        d.index(c);
        w.setBlockState(altar(c),ALTAR.getStateFromMeta(type(m)),2);
        if(m==13)for(int i=0;i<9;i++)panel(w,pad(c,i),m,false);
        else if(m==14)for(int i=0;i<3;i++)panel(w,well(c,i),m,false);
        else if(elemental(m))RuneElements.build(w,c,m,n);
        else RuneGauntlet.build(w,c,m,n);
        d.markDirty();
    }
    private void finish(WorldServer w,BlockPos c,NBTTagCompound n,EntityPlayerMP winner){
        n.setBoolean("Solved",true);
        RuneSentinel.arm(w,c,n,winner);
        n.setBoolean("Won"+winner.getUniqueID(),true);
        for(net.minecraft.entity.player.EntityPlayer p:w.playerEntities){
            if(!p.isEntityAlive()||p.isSpectator()||!c.equals(find(p.getPosition())))continue;
            n.setBoolean("Won"+p.getUniqueID(),true);
            p.sendMessage(new TextComponentTranslation(RuneSentinel.locked(n)?"necrocraft.rune.sentinel":"necrocraft.rune_trial.solved"));
        }
        markDirty();
    }
    @SubscribeEvent public static void breakTrial(BlockEvent.BreakEvent e){
        Block b=e.getState().getBlock();
        if(b==PAD||b==LIT||b==ALTAR)e.setCanceled(true);
    }
    @SubscribeEvent public static void press(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=EnumHand.MAIN_HAND||!(e.getEntityPlayer() instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)e.getEntityPlayer();
        BlockPos b=e.getPos();
        WorldServer w=p.getServerWorld();
        Block block=w.getBlockState(b).getBlock();
        if(block!=PAD&&block!=LIT)return;
        e.setCanceled(true);
        RunePuzzleRooms d=get(w);
        BlockPos c=d.find(b);
        if(c==null||!c.equals(d.find(p.getPosition()))||p.isSpectator()||!p.isEntityAlive())return;
        NBTTagCompound n=d.rooms.getCompoundTag(key(c));
        int m=n.getInteger("Meta");
        if(RuneItem.decommissioned(m)){RuneSites.retiredSource(p);return;}
        if(n.getBoolean("Solved"))return;
        boolean done=false;
        if(m==13){
            int state=p.isSneaking()?0:n.getInteger("Mask");
            if(!p.isSneaking())for(int i=0;i<9;i++)if(b.equals(pad(c,i))){
                int twin=i%3*3+i/3;
                state^=(1<<i)|(1<<twin);
                if(i!=twin){p.motionZ+=.38;p.velocityChanged=true;}
            }
            n.setInteger("Mask",state);
            for(int i=0;i<9;i++)panel(w,pad(c,i),m,(state&(1<<i))!=0);
            done=state==0b100010001;
        }else if(m!=14)done=elemental(m)?RuneElements.press(w,c,m,n,p,b):RuneGauntlet.press(w,c,m,n,p,b);
        if(done)d.finish(w,c,n,p);
        d.markDirty();
    }
    private static boolean charge(WorldServer w,BlockPos c,NBTTagCompound n,EntityPlayerMP p){
        int mask=n.getInteger("Mask");
        NBTTagCompound player=p.getEntityData();
        for(int i=0;i<3;i++){
            BlockPos b=well(c,i);
            if((mask&(1<<i))!=0||p.getDistanceSqToCenter(b)>1.1||!p.onGround)continue;
            long time=w.getTotalWorldTime();
            if(player.getLong("Well")!=b.toLong()||time-player.getLong("WellTick")!=2)player.setLong("WellStart",time);
            player.setLong("Well",b.toLong());
            player.setLong("WellTick",time);
            if(time-player.getLong("WellStart")>=40){
                mask|=1<<i;
                panel(w,b,14,true);
                n.setInteger("Mask",mask);
            }
        }
        return mask==7;
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof EntityPlayerMP)||e.player.ticksExisted%2!=0
                 ||e.player.isSpectator()||!e.player.isEntityAlive())return;
        EntityPlayerMP p=(EntityPlayerMP)e.player;
        WorldServer w=p.getServerWorld();
        RunePuzzleRooms d=get(w);
        BlockPos c=d.find(p.getPosition());
        NBTTagCompound session=p.getEntityData();
        if(c==null){session.removeTag("RuneRoomHere");return;}
        NBTTagCompound n=d.rooms.getCompoundTag(key(c));
        int m=n.getInteger("Meta");
        if(RuneItem.decommissioned(m)){session.removeTag("RuneRoomHere");return;}
        if(n.getBoolean("Solved")){
            if(RuneSentinel.locked(n)){
                if(p.ticksExisted%20==0){RuneSentinel.maintain(w,c,n,p);d.markDirty();}
                return;
            }
            if(earned(w,c,p)||m==13||m==14)return;
            // Another party: reset the puzzle, retaining previous players' entitlement.
            build(w,c,m);
            NBTTagCompound fresh=d.rooms.getCompoundTag(key(c));
            for(String k:n.getKeySet())if(k.startsWith("Won"))fresh.setBoolean(k,true);
            n=fresh;
        }
        boolean fresh=!session.hasKey("RuneRoomHere")||session.getLong("RuneRoomHere")!=c.toLong();
        int age=fresh?0:session.getInteger("RuneRoomAge")+1;
        session.setLong("RuneRoomHere",c.toLong());
        session.setInteger("RuneRoomAge",age);
        if(fresh||age==450)p.sendMessage(new TextComponentTranslation("necrocraft.rune_trial."+m+(fresh?".intro":".hint")));
        if(m==13)return;
        if(m==14?charge(w,c,n,p):elemental(m)?RuneElements.tick(w,c,m,n,p):RuneGauntlet.tick(w,c,m,n,p))
            d.finish(w,c,n,p);
        d.markDirty();
    }
}
