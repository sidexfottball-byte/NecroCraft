package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** One cast per queen, never one per player. Effects use exactly the same world frame as damage. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class VoidQueenArena {
    private static final int FRACTURE=1, GAZE=2, RING=3;
    private static final Map<EntitySpiderQueen,State> fights=new WeakHashMap<>();
    private static final class State {
        final BlockPos home;
        final double x,y,z;
        final List<BlockPos> seals=new ArrayList<>(), ribs=new ArrayList<>(), blocks=new ArrayList<>();
        final Map<UUID,Long> launch=new HashMap<>();
        long start, expiry;
        int move, next, hits, radius;
        boolean reflected, locked, struck, raised;
        UUID target;
        double angle, ox, oz, dx, dz, range;
        State(EntitySpiderQueen q,WorldServer w){
            QueenDungeons.Site selected=null;
            for(QueenDungeons.Site s:QueenDungeons.sites(w)){
                if(s.variant!=QueenVariant.VOID)continue;
                if(q.getUniqueID().equals(s.queen)){selected=s;break;}
                if(s.arena!=null&&s.arena.contains(q.getPositionVector()))selected=s;
            }
            home=selected==null?q.getPosition():selected.home;
            EnumFacing facing=selected==null?EnumFacing.SOUTH:selected.facing();
            x=home.getX()+.5;y=home.getY();z=home.getZ()+.5;
            for(int i:new int[]{-16,16})for(int j:new int[]{-12,12})
                seals.add(home.offset(facing.rotateY(),i).offset(facing,j));
        }
        void cleanup(WorldServer w){
            for(BlockPos b:blocks)VoidQueenFixture.clear(w,b);
            blocks.clear(); ribs.clear(); launch.clear();expiry=0;
        }
    }

    static boolean busy(EntitySpiderQueen q){State s=fights.get(q);return s!=null&&s.move!=0;}
    static void clear(EntitySpiderQueen q){
        State s=fights.remove(q);
        if(s!=null&&q.world instanceof WorldServer)s.cleanup((WorldServer)q.world);
    }
    static int metrics(EntitySpiderQueen q,String key){
        State s=fights.get(q);
        if(s==null)return 0;
        switch(key){
            case "busy":return s.move==0?0:1;
            case "ribs":return s.ribs.size();
            case "blocks":return s.blocks.size();
            case "locked":return s.locked?1:0;
            case "reflected":return s.reflected?1:0;
            case "hits":return s.hits;
            case "radius":return s.radius;
            default:return 0;
        }
    }
    static BlockPos firstRib(EntitySpiderQueen q){
        State s=fights.get(q);return s==null||s.ribs.isEmpty()?null:s.ribs.get(0);
    }
    static BlockPos firstStep(EntitySpiderQueen q){
        State s=fights.get(q);return s==null||s.move!=RING||s.blocks.isEmpty()?null:s.blocks.get(0);
    }
    static boolean choose(EntitySpiderQueen q,WorldServer w,EntityPlayerMP target,List<EntityPlayerMP> players,int phase,long now){
        if(target==null||!q.combatant(target)||q.variant()!=QueenVariant.VOID)return false;
        State s=fights.computeIfAbsent(q,key->new State(key,w));
        if(s.move!=0)return true;
        // Never interleave another attack between the fracture and its answering beam.
        if(s.next==2&&phase<3)s.next=3;
        if(s.next==3){s.next=0;return false;}
        int move=++s.next;
        start(q,w,s,target,move,now);
        return true;
    }
    static boolean force(EntitySpiderQueen q,WorldServer w,String action,EntityPlayerMP target,int phase,long now){
        if(target==null||q.variant()!=QueenVariant.VOID)return false;
        int move="crown_fracture".equals(action)?FRACTURE:"void_gaze".equals(action)?GAZE:
            "ring_break".equals(action)?RING:0;
        if(move==0)return false;
        State s=fights.computeIfAbsent(q,key->new State(key,w));
        start(q,w,s,target,move,now);
        return true;
    }
    private static void start(EntitySpiderQueen q,WorldServer w,State s,EntityPlayerMP p,int move,long now){
        if(move!=GAZE||s.move==RING)s.cleanup(w);
        s.start=now;s.move=move;s.target=p.getUniqueID();
        s.struck=s.raised=s.reflected=s.locked=false;
        s.hits=0;
        s.angle=Math.atan2(p.posZ-s.z,p.posX-s.x);
        double radius=Math.hypot(p.posX-s.x,p.posZ-s.z);
        s.radius=radius<8?6:radius<15?10:20;
        aim(q,s,p);
        q.getNavigator().clearPath();
        q.turnToward(p);
        q.setPose(move==GAZE?QueenPose.ACID_CHARGE:QueenPose.RUIN_WINDUP,
                  move==GAZE?52:move==FRACTURE?40:32);
    }
    private static void aim(EntitySpiderQueen q,State s,EntityPlayerMP p){
        s.ox=q.posX;s.oz=q.posZ;
        double a=Math.atan2(p.posZ-s.oz,p.posX-s.ox);
        s.dx=Math.cos(a);s.dz=Math.sin(a);
    }
    static boolean tick(EntitySpiderQueen q,WorldServer w,long now){
        State s=fights.get(q);
        if(s==null)return false;
        if(!q.isEntityAlive()){clear(q);return false;}
        if(s.expiry!=0&&now>=s.expiry)s.cleanup(w);
        if(s.move==0)return false;
        q.getNavigator().clearPath();q.motionX*=.2;q.motionZ*=.2;
        int t=(int)Math.max(0,now-s.start);
        if(s.move==FRACTURE)fracture(q,w,s,t);
        else if(s.move==GAZE)gaze(q,w,s,t);
        else ring(q,w,s,t,now);
        return true;
    }
    private static void end(EntitySpiderQueen q,State s){
        s.move=0;
        q.setPose(QueenPose.RECOVER,10);
    }
    private static void fx(WorldServer w,int id,double x,double y,double z){
        VoidGuardianFx.emit(w,id,x,y,z,1,0);
    }
    private static void hit(EntitySpiderQueen q,State s,EntityPlayerMP p,float amount){
        if(q.combatant(p)&&p.attackEntityFrom(DamageSource.causeMobDamage(q),amount))s.hits++;
    }
    private static boolean put(WorldServer w,State s,BlockPos b,boolean rib){
        if(!VoidQueenFixture.place(w,b,rib))return false;
        s.blocks.add(b);return true;
    }
    private static void fracture(EntitySpiderQueen q,WorldServer w,State s,int t){
        if(t<40&&t%4==0){
            for(int i=0;i<4;i++){
                double a=s.angle+i*Math.PI/2,dx=Math.cos(a),dz=Math.sin(a);
                double limit=Math.min(21,4+t*1.1);
                for(double d=2;d<=limit;d+=.67){
                    double jag=.19*Math.sin(d*3.1);
                    fx(w,12,s.x+dx*d-dz*jag,s.y+.11,s.z+dz*d+dx*jag);
                }
            }
        }
        if(t>=40&&!s.struck){
            s.struck=true;
            q.setPose(QueenPose.RUIN_STRIKE,14);
            double dx=Math.cos(s.angle),dz=Math.sin(s.angle);
            for(EntityPlayerMP p:q.nearbyPlayers()){
                double u=p.posX-s.x,v=p.posZ-s.z;
                double a=Math.abs(dx*u+dz*v),b=Math.abs(dx*v-dz*u);
                if(Math.max(a,b)>=2&&Math.max(a,b)<=21&&Math.min(a,b)<.96
                        &&Math.abs(p.posY-s.y)<.9)hit(q,s,p,5);
            }
            for(int i=0;i<4;i++){
                double a=s.angle+i*Math.PI/2;
                double vx=Math.cos(a),vz=Math.sin(a);
                for(int d:new int[]{6,10,14}){
                    BlockPos center=new BlockPos(s.x+vx*d,s.y,s.z+vz*d);
                    if(!put(w,s,center,true))continue;
                    s.ribs.add(center);
                    put(w,s,center.up(),true);
                    EnumFacing side=Math.abs(vx)>Math.abs(vz)?EnumFacing.SOUTH:EnumFacing.EAST;
                    for(int k:new int[]{-1,1}){
                        BlockPos wing=center.offset(side,k);
                        if(put(w,s,wing,true))put(w,s,wing.up(),true);
                    }
                    break;
                }
            }
            s.expiry=s.start+235;
        }
        if(t>=40&&t%3==1)ribs(w,s);
        if(t>=54)end(q,s);
    }
    private static void ribs(WorldServer w,State s){
        for(BlockPos b:s.ribs)
            for(int j=0;j<3;j++)fx(w,13,b.getX()+.5,s.y+.5+j*.75,b.getZ()+.5);
    }
    private static double stop(WorldServer w,State s,boolean firing){
        double y=s.y+1.33;
        Vec3d from=new Vec3d(s.ox,y,s.oz);
        RayTraceResult ray=w.rayTraceBlocks(from,from.addVector(64*s.dx,0,64*s.dz),false,true,false);
        double length=ray==null?64:from.distanceTo(ray.hitVec);
        boolean reflected=ray!=null&&s.blocks.contains(ray.getBlockPos());
        // Ground seals intercept a beam, but only a real rib can reflect it.
        for(BlockPos b:s.seals){
            double x=b.getX()+.5-s.ox,z=b.getZ()+.5-s.oz;
            double f=s.dx*x+s.dz*z,l=s.dx*z-s.dz*x;
            if(f>0&&f<length&&Math.abs(l)<=1.85){length=f;reflected=false;}
        }
        if(firing)s.reflected=reflected;
        return length;
    }
    private static void gaze(EntitySpiderQueen q,WorldServer w,State s,int t){
        if(t<32){
            for(EntityPlayerMP p:q.nearbyPlayers())if(p.getUniqueID().equals(s.target)){
                aim(q,s,p);break;
            }
        }else s.locked=true;
        q.turnToward(s.ox+s.dx*10,s.oz+s.dz*10);
        if(t<52&&t%4==0){
            ribs(w,s);
            for(BlockPos b:s.seals)for(int i=0;i<8;i++){
                double a=i*Math.PI/4;
                fx(w,16,b.getX()+.5+1.85*Math.cos(a),s.y+.20,b.getZ()+.5+1.85*Math.sin(a));
            }
            double length=stop(w,s,false);
            for(double d=1.6;d<length;d+=s.locked?.53:1.28)
                fx(w,15,s.ox+s.dx*d,s.y+1.33,s.oz+s.dz*d);
        }
        if(t<56&&t%3==0)
            fx(w,14,s.ox+s.dx*1.6,q.posY+q.height+.35,s.oz+s.dz*1.6);
        if(t>=52&&!s.struck){
            s.struck=true;
            s.range=stop(w,s,true);
            q.setPose(QueenPose.ACID_RELEASE,8);
            for(EntityPlayerMP p:q.nearbyPlayers()){
                double x=p.posX-s.ox,z=p.posZ-s.oz;
                double f=x*s.dx+z*s.dz,l=z*s.dx-x*s.dz;
                if(f>=0&&f<s.range&&Math.abs(l)<.8&&p.posY<s.y+1.58&&p.posY+p.height>s.y+1.08)
                    hit(q,s,p,6);
            }
            if(s.reflected){
                // The old decoy phase taught this skill; keep it obtainable in the new fight.
                for(EntityPlayerMP p:q.nearbyPlayers())
                    if(p.getUniqueID().equals(s.target))
                        PersonalSkills.unlock(p,PersonalSkill.VOID_SENSE);
                s.cleanup(w);
            }
        }
        if(t>=52&&t<59){
            if(t%2==0)for(double d=.9;d<s.range;d+=.34)
                fx(w,15,s.ox+s.dx*d,s.y+1.33,s.oz+s.dz*d);
            if(s.reflected)for(int i=0;i<6;i++){
                double d=s.range*(1-(t-52)/6.0),jag=.30*Math.sin(i*1.9+t);
                fx(w,16,s.ox+s.dx*d-s.dz*jag,s.y+1.33+.27*Math.cos(i),s.oz+s.dz*d+s.dx*jag);
            }
        }
        if(s.reflected&&t>=58){
            if(!s.raised){s.raised=true;q.setPose(QueenPose.EXPOSED,42);}
            if(t%4==0)for(int i=0;i<4;i++){
                double a=t*.14+i*Math.PI/2;
                fx(w,18,q.posX+.9*Math.cos(a),q.posY+q.height+.1,q.posZ+.9*Math.sin(a));
            }
        }
        if(t>=(s.reflected?100:64)){s.cleanup(w);end(q,s);}
    }
    private static void ring(EntitySpiderQueen q,WorldServer w,State s,int t,long now){
        // A single arc spanning 110 degrees. Leave the other 250 degrees and the inner lane open.
        if(t<52&&t%4==0){
            double h=t<32?.13:Math.min(1.3,.13+(t-32)*.11);
            int steps=2*s.radius;
            for(int i=-steps;i<=steps;i++){
                double angle=s.angle+i*.96/steps;
                for(int d:new int[]{-1,1})
                    fx(w,17,s.x+(s.radius+d)*Math.cos(angle),s.y+h,s.z+(s.radius+d)*Math.sin(angle));
            }
        }
        if(t>=32&&!s.raised){
            s.raised=true;q.setPose(QueenPose.RUIN_STRIKE,19);
            for(int i=-2;i<=2;i++){
                double angle=s.angle+.38*i;
                for(int j=-1;j<=1;j++){
                    double a=angle+j*.86/s.radius;
                    put(w,s,new BlockPos(s.x+s.radius*Math.cos(a),s.y,s.z+s.radius*Math.sin(a)),false);
                }
            }
            s.expiry=s.start+110;
        }
        if(t>=32){
            if(t%4==0)fx(w,18,q.posX,q.posY+q.height+.2,q.posZ);
            for(EntityPlayerMP p:q.nearbyPlayers()){
                BlockPos foot=new BlockPos(p.posX,p.posY-.18,p.posZ);
                if(p.onGround&&s.blocks.contains(foot))s.launch.put(p.getUniqueID(),now);
            }
        }
        if(t>=50&&!s.struck){
            s.struck=true;q.setPose(QueenPose.EXPOSED,58);
            for(EntityPlayerMP p:q.nearbyPlayers()){
                double u=p.posX-s.x,v=p.posZ-s.z;
                double a=Math.atan2(v,u)-s.angle;
                if(Math.cos(a)>=Math.cos(.96)&&Math.abs(Math.hypot(u,v)-s.radius)<=1.1
                        &&Math.abs(p.posY-s.y)<.82)hit(q,s,p,5);
            }
        }
        if(t>=108){s.cleanup(w);end(q,s);}
    }
    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void seam(net.minecraftforge.event.entity.living.LivingHurtEvent event){
        if(!(event.getEntityLiving() instanceof EntitySpiderQueen)
                ||!(event.getSource().getImmediateSource() instanceof EntityPlayerMP))return;
        EntitySpiderQueen q=(EntitySpiderQueen)event.getEntityLiving();
        State s=fights.get(q);
        if(s==null||s.move!=RING||!s.raised)return;
        EntityPlayerMP p=(EntityPlayerMP)event.getSource().getImmediateSource();
        Long launch=s.launch.get(p.getUniqueID());
        if(launch==null||q.world.getTotalWorldTime()-launch>17||p.onGround||p.posY<s.y+1.12
                ||p.getDistanceSq(q)>36||!q.combatant(p))return;
        s.launch.remove(p.getUniqueID());
        event.setAmount(event.getAmount()*1.5F);
        VoidGuardianFx.emit((WorldServer)q.world,18,q.posX,q.posY+q.height,q.posZ,8,.35);
    }
}

