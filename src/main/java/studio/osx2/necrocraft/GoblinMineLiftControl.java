package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;

/** Server-authoritative two-stop hoist. Docked floors are blocks; transit is a tracked vehicle. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinMineLiftControl extends WorldSavedData {
    private static final String KEY="necrocraft_goblin_mine_lifts";
    private final Map<BlockPos,Lift> lifts=new LinkedHashMap<>();
    public GoblinMineLiftControl(String key){super(key);}

    private static GoblinMineLiftControl get(World w,boolean create){
        GoblinMineLiftControl d=(GoblinMineLiftControl)w.getPerWorldStorage().getOrLoadData(GoblinMineLiftControl.class,KEY);
        if(d==null&&create){
            d=new GoblinMineLiftControl(KEY);
            w.getPerWorldStorage().setData(KEY,d);
        }
        return d;
    }
    static void register(World w,BlockPos origin){
        GoblinMineLiftControl d=get(w,true);
        if(!d.lifts.containsKey(origin)){
            d.lifts.put(origin,new Lift(origin,GoblinMineLift.TOP,GoblinMineLift.TOP));
            d.markDirty();
            LogManager.getLogger("NecroCraft").info("Built cargo hoist at {}",GoblinMineLift.plate(origin,GoblinMineLift.TOP));
        }
    }
    private static void message(EntityPlayer player,String key){
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.goblin_hoist."+key),true);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock event){
        World world=event.getWorld();
        if(world.isRemote||world.provider.getDimension()!=0||event.getHand()!=EnumHand.MAIN_HAND)return;
        EntityPlayer p=event.getEntityPlayer();
        if(p.isSpectator())return;
        BlockPos hit=event.getPos();
        IBlockState state=world.getBlockState(hit);
        if(state.getBlock()!=Blocks.STONE_BUTTON
                &&state.getBlock()!=Blocks.PLANKS
                &&state.getBlock()!=Blocks.DARK_OAK_FENCE_GATE)return;
        GoblinMineLiftControl data=get(world,false);
        if(data==null)return;
        for(Lift lift:data.lifts.values()){
            for(int y:new int[]{GoblinMineLift.TOP,GoblinMineLift.LOW}){
                if(hit.equals(GoblinMineLift.gate(lift.a,y))&&state.getBlock()==Blocks.DARK_OAK_FENCE_GATE){
                    event.setCanceled(true);
                    return;
                }
                if(hit.equals(GoblinMineLift.console(lift.a,y))&&state.getBlock()==Blocks.STONE_BUTTON){
                    event.setCanceled(true);
                    if(lift.y==y&&!lift.busy()){message(p,"board");return;}
                    if(lift.busy()&&!lift.blocked){message(p,"moving");return;}
                    lift.depart(world,y);
                    data.markDirty();
                    message(p,"called");
                    return;
                }
            }
            if(!lift.moving&&hit.equals(GoblinMineLift.plate(lift.a,lift.y))&&state==GoblinMineLift.deck(0,0)
                    &&event.getItemStack().isEmpty()&&lift.onDeck(p)){
                event.setCanceled(true);
                if(lift.busy()&&!lift.blocked){message(p,"moving");return;}
                int to=lift.target==GoblinMineLift.TOP?GoblinMineLift.LOW:GoblinMineLift.TOP;
                lift.depart(world,to);
                data.markDirty();
                message(p,to==GoblinMineLift.TOP?"up":"down");
                return;
            }
        }
    }
    static void carInteraction(EntityGoblinHoist car,EntityPlayer player){
        if(player.getRidingEntity()!=car||car.origin==null)return;
        GoblinMineLiftControl d=get(car.world,false);
        Lift l=d==null?null:d.lifts.get(car.origin);
        if(l==null||!l.moving)return;
        if(!l.blocked){message(player,"moving");return;}
        l.depart(car.world,l.target==GoblinMineLift.TOP?GoblinMineLift.LOW:GoblinMineLift.TOP);
        d.markDirty();
    }
    @SubscribeEvent public static void preventFall(EntityMountEvent event){
        if(event.isDismounting()&&event.getEntityBeingMounted() instanceof EntityGoblinHoist
                &&event.getEntityMounting() instanceof EntityPlayer
                &&event.getEntityMounting().isEntityAlive()&&event.getEntityMounting().isSneaking()
                &&!((EntityGoblinHoist)event.getEntityBeingMounted()).unloading)event.setCanceled(true);
    }
    @SubscribeEvent public static void tick(TickEvent.WorldTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.world instanceof WorldServer)
                ||event.world.provider.getDimension()!=0)return;
        WorldServer w=(WorldServer)event.world;
        GoblinMineLiftControl d=get(w,false);
        if(d==null)return;
        for(Lift l:d.lifts.values())
            if(l.busy()&&l.loaded(w)&&l.step(w))d.markDirty();
    }

    static final class Lift {
        final BlockPos a;
        int y,target;
        boolean blocked,moving;
        double height,from;
        int settle;
        EntityGoblinHoist car;

        Lift(BlockPos a,int y,int target){this.a=a;this.y=y;this.target=target;height=from=y;}
        boolean busy(){return moving||target!=y;}
        boolean loaded(World w){
            return w.isBlockLoaded(a.add(-20, y, 4),false)&&w.isBlockLoaded(a.add(-15,y,4),false)
                    &&w.isBlockLoaded(a.add(-20,y,8),false)&&w.isBlockLoaded(a.add(-15,y,8),false);
        }
        AxisAlignedBB shaft(double bottom,double top){
            BlockPos p=GoblinMineLift.plate(a,0);
            return new AxisAlignedBB(p.getX()-1,bottom,p.getZ()-1,p.getX()+2,top,p.getZ()+2);
        }
        boolean onDeck(Entity e){
            AxisAlignedBB b=e.getEntityBoundingBox(), r=shaft(height+.85,height+1.4);
            return e.posY>=r.minY&&e.posY<=r.maxY&&b.minX>=r.minX-.005&&b.maxX<=r.maxX+.005
                    &&b.minZ>=r.minZ-.005&&b.maxZ<=r.maxZ+.005
                    &&!e.isRiding()&&e.getPassengers().isEmpty()&&solidEntity(e);
        }
        static boolean solidEntity(Entity e){
            return e!=null&&!e.isDead&&(!(e instanceof EntityPlayer)||!((EntityPlayer)e).isSpectator());
        }
        void depart(World w,int stop){
            target=stop;
            from=height;
            settle=0;
            blocked=false;
            if(!moving&&target==y){setGate(w,y,true);return;}
            sound(w,GoblinMineLift.plate(a,(int)height),.75f);
        }
        static double nextHeight(double height,double from,int target){
            double remaining=Math.abs(target-height);
            // Constant cruising speed; ease in/out at each end rather than starting with a jerk.
            double startLimit=.048+.27*Math.sqrt(Math.abs(height-from));
            double endLimit=.044+.29*Math.sqrt(remaining);
            double distance=Math.min(remaining,Math.min(.225,Math.min(startLimit,endLimit)));
            return height+Math.copySign(distance,target-height);
        }
        boolean step(WorldServer w){
            if(!moving)return launch(w);
            if(car==null||car.isDead||!car.addedToChunk){
                car=findCar(w);
                if(car==null){
                    car=new EntityGoblinHoist(w,a,height);
                    if(!w.spawnEntity(car)){car=null;return false;}
                }
            }
            if(Math.abs(height-target)<.00001){
                // Let the client finish interpolating before changing the car back into blocks.
                if(++settle<5)return false;
                return dock(w);
            }
            double next=nextHeight(height,from,target);
            if(!clear(w,next)){blocked=true;return false;}
            car.setPosition(car.posX,next+1,car.posZ);
            for(Entity e:car.getPassengers())car.updatePassenger(e);
            height=next;
            blocked=false;
            return true;
        }
        private EntityGoblinHoist findCar(World w){
            List<EntityGoblinHoist> cars=w.getEntitiesWithinAABB(EntityGoblinHoist.class,
                    shaft(GoblinMineLift.LOW-1,GoblinMineLift.TOP+3),e->e!=null&&!e.isDead&&a.equals(e.origin));
            return cars.isEmpty()?null:cars.get(0);
        }
        private boolean launch(WorldServer w){
            if(!hardware(w)){blocked=true;return false;}
            if(GoblinMineLift.dock(y)&&!w.getEntitiesWithinAABB(Entity.class,
                    new AxisAlignedBB(GoblinMineLift.gate(a,y)).grow(.25,.5,0),Lift::solidEntity).isEmpty()){
                blocked=true;return false;
            }
            List<Entity> riders=w.getEntitiesWithinAABB(Entity.class,shaft(y+.8,y+3),Lift::solidEntity);
            for(Entity e:riders)if(!onDeck(e)){blocked=true;return false;}
            if(riders.size()>9){blocked=true;return false;}
            car=new EntityGoblinHoist(w,a,height);
            if(!w.spawnEntity(car)){car=null;return false;}
            for(Entity e:riders){
                if(!e.startRiding(car,true)){
                    car.unloading=true;
                    car.removePassengers();
                    car.setDead();
                    car=null;
                    blocked=true;
                    return false;
                }
                car.updatePassenger(e);
            }
            if(GoblinMineLift.dock(y))setGate(w,y,false);
            BlockPos p=GoblinMineLift.plate(a,y);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)w.setBlockToAir(p.add(dx,0,dz));
            for(int dz:new int[]{-1,1})for(int h=y+1;h<GoblinMineLift.ROOF-1;h++)
                w.setBlockState(p.add(0,h-y,dz),Blocks.AIR.getDefaultState(),2);
            moving=true;
            blocked=false;
            from=height;
            return true;
        }
        private boolean hardware(World w){
            BlockPos p=GoblinMineLift.plate(a,y);
            for(int stop:new int[]{GoblinMineLift.TOP,GoblinMineLift.LOW})
                if(w.getBlockState(GoblinMineLift.gate(a,stop)).getBlock()!=Blocks.DARK_OAK_FENCE_GATE)return false;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                if(!GoblinMineLift.isHoistDeck(w.getBlockState(p.add(x,0,z)),x,z))return false;
            for(int z:new int[]{-1,1})for(int h=y+1;h<GoblinMineLift.ROOF-1;h++)
                if(!GoblinMineLift.isHoistLink(w.getBlockState(p.add(0,h-y,z))))return false;
            return true;
        }
        private boolean clear(WorldServer w,double next){
            BlockPos base=GoblinMineLift.plate(a,0);
            int bottom=(int)Math.floor(Math.min(height,next)+.001);
            double headroom=1.02;
            for(Entity e:car.getPassengers())headroom=Math.max(headroom,e.height+1.02);
            int top=(int)Math.floor(Math.max(height,next)+headroom);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int k=bottom;k<=top;k++)
                if(!w.isAirBlock(base.add(x,k,z)))return false;
            AxisAlignedBB hull=shaft(Math.min(height,next)+.001,Math.max(height,next)+headroom);
            for(Entity e:w.getEntitiesWithinAABB(Entity.class,hull,Lift::solidEntity))
                if(e!=car&&!car.isPassenger(e))return false;
            return true;
        }
        private boolean dock(WorldServer w){
            BlockPos p=GoblinMineLift.plate(a,target);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)if(!w.isAirBlock(p.add(x,0,z))){blocked=true;return false;}
            // Never replace a foreign block placed while the lift is in transit.
            for(int z:new int[]{-1,1})for(int h=target+1;h<GoblinMineLift.ROOF-1;h++)
                if(!w.isAirBlock(p.add(0,h-target,z))){blocked=true;return false;}
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)w.setBlockState(p.add(x,0,z),GoblinMineLift.deck(x,z),2);
            for(int z:new int[]{-1,1})for(int h=target+1;h<GoblinMineLift.ROOF-1;h++)
                w.setBlockState(p.add(0,h-target,z),GoblinMineLift.LINK,2);
            car.unloading=true;
            for(Entity e:new java.util.ArrayList<>(car.getPassengers())){
                double rx=e.posX,rz=e.posZ;
                e.dismountRidingEntity();
                e.setPositionAndUpdate(rx,target+1,rz);
                e.motionY=0;
                e.fallDistance=0;
            }
            car.setDead();
            car=null;
            y=target;
            height=from=y;
            moving=blocked=false;
            settle=0;
            setGate(w,y,true);
            sound(w,p,.68f);
            LogManager.getLogger("NecroCraft").debug("Cargo hoist docked at {}",p);
            return true;
        }
        private void setGate(World w,int stop,boolean open){
            if(!GoblinMineLift.dock(stop))return;
            BlockPos p=GoblinMineLift.gate(a,stop);
            if(w.getBlockState(p).getBlock()==Blocks.DARK_OAK_FENCE_GATE)
                w.setBlockState(p,GoblinMineLift.gateState(open),2);
        }
        private static void sound(World w,BlockPos p,float pitch){
            w.playSound(null,p,NecroSounds.GOBLIN_MINE_CHAIN,SoundCategory.BLOCKS,1.4f,pitch);
        }
        NBTTagCompound save(){
            NBTTagCompound n=new NBTTagCompound();
            n.setLong("Origin",a.toLong());
            n.setInteger("Deck",y);n.setInteger("Target",target);
            n.setBoolean("Moving",moving);
            if(moving){n.setDouble("Height",height);n.setDouble("PulledFrom",from);}
            return n;
        }
        static Lift load(NBTTagCompound n){
            int y=n.getInteger("Deck"), target=n.getInteger("Target");
            BlockPos a=BlockPos.fromLong(n.getLong("Origin"));
            if(y<GoblinMineLift.LOW||y>GoblinMineLift.TOP||!GoblinMineLift.dock(target)||a.getY()!=0)return null;
            Lift l=new Lift(a,y,target);
            if(n.getBoolean("Moving")){
                double height=n.getDouble("Height"),from=n.getDouble("PulledFrom");
                if(!(height>=GoblinMineLift.LOW&&height<=GoblinMineLift.TOP
                         &&from>=GoblinMineLift.LOW&&from<=GoblinMineLift.TOP))return null;
                l.moving=true;l.height=height;l.from=from;
            }
            return l;
        }
    }
    @Override public void readFromNBT(NBTTagCompound n){
        lifts.clear();NBTTagList list=n.getTagList("Lifts",10);
        for(int i=0;i<list.tagCount();i++){
            Lift l=Lift.load(list.getCompoundTagAt(i));
            if(l!=null)lifts.put(l.a,l);
        }
    }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound n){
        NBTTagList list=new NBTTagList();
        for(Lift l:lifts.values())list.appendTag(l.save());
        n.setTag("Lifts",list);return n;
    }
}
