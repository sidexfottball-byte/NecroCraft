package studio.osx2.necrocraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinHamletNoise {
    private static final Map<EntityPlayer, double[]> LAST = new WeakHashMap<>();

    private GoblinHamletNoise() {}

    @SubscribeEvent public static void footsteps(TickEvent.PlayerTickEvent event) {
        EntityPlayer player=event.player;
        if(event.phase!=TickEvent.Phase.END||!eligible(player)||player.ticksExisted%6!=0)return;
        double[] past=LAST.get(player);
        double x=player.posX,z=player.posZ;
        if(past==null||past[2]!=player.dimension){LAST.put(player,new double[]{x,z,player.dimension});return;}
        double dx=x-past[0],dz=z-past[1];
        past[0]=x;past[1]=z;
        double dist=dx*dx+dz*dz;
        if(player.onGround&&!player.isSneaking()&&!player.isRiding()&&!GoblinBrews.softWalk(player)&&dist>.17&&dist<12)
            sound(player,player.getPosition(),player.isSprinting()?6:4,player.isSprinting()?2:1,false);
    }

    @SubscribeEvent public static void jumping(LivingJumpEvent event) {
        if(event.getEntityLiving() instanceof EntityPlayer){
            EntityPlayer player=(EntityPlayer)event.getEntityLiving();
            sound(player,player.getPosition(),7,2,false);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void placed(BlockEvent.PlaceEvent event) {
        sound(event.getPlayer(),event.getPos(),7,2,false);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void broken(BlockEvent.BreakEvent event) {
        sound(event.getPlayer(),event.getPos(),9,2,true);
    }

    private static boolean eligible(EntityPlayer p){
        return p!=null&&!p.world.isRemote&&p.dimension==0&&!p.isSpectator()&&!p.isCreative()
                &&EntityGoblin.hamletRestHours(p.world.getWorldTime());
    }

    private static void sound(EntityPlayer p,BlockPos at,int radius,int noise,boolean hard){
        if(!eligible(p))return;
        double x=at.getX()+.5,y=at.getY()+.5,z=at.getZ()+.5;
        for(EntityGoblin g:p.world.getEntitiesWithinAABB(EntityGoblin.class,new AxisAlignedBB(at).grow(radius,1.35,radius),
                EntityGoblin::hamletSleeping)){
            double dist=g.getDistanceSq(x,y,z);
            if(dist>radius*radius)continue;
            if(dist>radius*radius*.49&&!g.getEntitySenses().canSee(p))continue;
            g.hearHamletNoise(p,at,hard&&dist<9?3:noise);
        }
    }
}
