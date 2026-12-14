package studio.osx2.necrocraft;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** One cast per PLAGUE queen. No blocks, debuffs, helper entities or saved-world mutations. */
public final class GreenQueenNewAttacks {
    private static final int ROOTS=1, MOLT=2, SICKLE=3, RAM=4;
    private static final int[] DECK={0,ROOTS,SICKLE,MOLT,RAM};
    private static final Map<EntitySpiderQueen,Cast> casts=new WeakHashMap<>();
    private GreenQueenNewAttacks(){}
    private static final class Cast {
        int phase,turn,move,hits,teeth,spikes,stopped,brake;
        long start,last,attempt=-1;
        UUID target;
        double x,y,z,angle,retreat,travel,limit;
        Vec3d trap;
        final Set<UUID> touched=new HashSet<>();
    }

    static boolean busy(EntitySpiderQueen q){
        Cast c=casts.get(q);
        return c!=null&&c.move!=0;
    }
    static void clear(EntitySpiderQueen q){casts.remove(q);}
    static int metrics(EntitySpiderQueen q,String key){
        Cast c=casts.get(q);
        if(c==null)return 0;
        switch(key){
            case "busy":return c.move!=0?1:0;
            case "move":return c.move;
            case "teeth":return c.teeth;
            case "spikes":return c.spikes;
            case "travel":return (int)Math.round(c.travel*100);
            case "brake":return c.brake;
            case "hits":return c.hits;
            case "retreat":return (int)Math.round(c.retreat*100);
            default:return 0;
        }
    }
    // Called by the PLAGUE-only combat hook when the original acid cast is accepted.
    static void spit(EntitySpiderQueen q,int phase,long now){
        if(q.variant()!=QueenVariant.PLAGUE)return;
        Cast c=casts.computeIfAbsent(q,key->new Cast());
        c.phase=phase;c.turn=1;c.attempt=-1;
    }
    static boolean choose(EntitySpiderQueen q,WorldServer w,EntityPlayerMP target,List<EntityPlayerMP> players,int phase,long now){
        if(q.variant()!=QueenVariant.PLAGUE||target==null||!q.combatant(target))return false;
        Cast c=casts.computeIfAbsent(q,key->new Cast());
        if(c.move!=0)return true;
        // A zero passes through to the untouched acid projectile code.
        if(c.phase!=phase){c.phase=phase;c.turn=0;c.attempt=-1;}
        if(c.turn==0){
            if(c.attempt<0)c.attempt=now;
            if(now-c.attempt<12)return false;
            // Do not wait indefinitely on a blocked line of sight.
            c.turn=1;c.attempt=-1;
        }
        int move=DECK[c.turn];
        c.turn=(c.turn+1)%DECK.length;
        start(q,c,target,move,now);
        return true;
    }
    static boolean force(EntitySpiderQueen q,WorldServer w,String action,EntityPlayerMP target,int phase,long now){
        if(q.variant()!=QueenVariant.PLAGUE||target==null)return false;
        int move="roots".equals(action)?ROOTS:"molt".equals(action)?MOLT:
            "sickle".equals(action)?SICKLE:"ram".equals(action)?RAM:0;
        if(move==0)return false;
        start(q,casts.computeIfAbsent(q,key->new Cast()),target,move,now);
        return true;
    }
    private static void start(EntitySpiderQueen q,Cast c,EntityPlayerMP p,int move,long now){
        c.start=now;c.last=now;c.move=move;c.target=p.getUniqueID();
        c.x=q.posX;c.y=q.posY;c.z=q.posZ;
        c.angle=Math.atan2(p.posZ-c.z,p.posX-c.x);
        c.brake=0;c.travel=0;
        c.limit=Math.max(7,Math.min(17,Math.hypot(p.posX-c.x,p.posZ-c.z)+3.5));
        c.retreat=0;c.stopped=c.hits=c.teeth=c.spikes=0;
        c.trap=null;c.touched.clear();
        q.getNavigator().clearPath();q.turnToward(p);
        if(move==SICKLE)q.setPose(QueenPose.SWEEP,21);
        else if(move==RAM)q.setPose(QueenPose.AIM_LEAP,26);
        else q.setPose(move==ROOTS?QueenPose.CLAW_WINDUP:QueenPose.DODGE,move==ROOTS?15:16);
    }
    static boolean tick(EntitySpiderQueen q,WorldServer w,long now){
        Cast c=casts.get(q);
        if(c==null||c.move==0)return false;
        if(!q.isEntityAlive()||q.variant()!=QueenVariant.PLAGUE){clear(q);return false;}
        if(now==c.last)return true;
        // Never replay stale hits after a world-time jump or unload.
        if(now!=c.last+1){end(q,c);return true;}
        c.last=now;
        q.getNavigator().clearPath();q.motionX=q.motionZ=0;
        int t=(int)(now-c.start);
        if(c.move==ROOTS)roots(q,w,c,t);
        else if(c.move==MOLT)molt(q,w,c,t);
        else if(c.move==SICKLE)sickle(q,w,c,t);
        else ram(q,w,c,t);
        return true;
    }
    private static void end(EntitySpiderQueen q,Cast c){
        c.move=0;c.trap=null;c.touched.clear();
        q.setPose(QueenPose.RECOVER,10);
    }
    private static void cue(WorldServer w,double x,double y,double z,SoundEvent sound,float pitch){
        w.playSound(null,x,y,z,sound,SoundCategory.HOSTILE,1f,pitch);
    }
    private static void hit(EntitySpiderQueen q,Cast c,EntityPlayerMP p,float damage){
        if(q.combatant(p)&&c.touched.add(p.getUniqueID())&&p.attackEntityFrom(DamageSource.causeMobDamage(q),damage))c.hits++;
    }
    private static Vec3d floor(WorldServer w,double x,double y,double z){
        RayTraceResult r=w.rayTraceBlocks(new Vec3d(x,y+.55,z),new Vec3d(x,y-3,z),false,true,false);
        return r!=null&&r.sideHit==EnumFacing.UP?r.hitVec:null;
    }
    private static void roots(EntitySpiderQueen q,WorldServer w,Cast c,int t){
        if(t>=67){end(q,c);return;}
        int age=(t-1)%22;
        if(age==0){
            c.trap=null;c.touched.clear();
            EntityPlayerMP target=null;
            for(EntityPlayerMP p:q.nearbyPlayers())if(q.combatant(p)){
                if(target==null)target=p;
                if(c.target.equals(p.getUniqueID())){target=p;break;}
            }
            if(target==null){end(q,c);return;}
            q.turnToward(target);
            if(t>1)q.setPose(QueenPose.CLAW_WINDUP,14);
            // Capture once, never follow the player after the leaves emerge.
            double dx=target.posX-target.prevPosX,dz=target.posZ-target.prevPosZ;
            double lead=Math.min(8,2.1/Math.max(.001,Math.hypot(dx,dz)));
            c.trap=floor(w,target.posX+dx*lead,target.posY,target.posZ+dz*lead);
            if(c.trap==null)c.trap=floor(w,target.posX,target.posY,target.posZ);
            if(c.trap!=null)cue(w,c.trap.x,c.trap.y,c.trap.z,SoundEvents.BLOCK_GRASS_BREAK,.62f);
        }
        Vec3d b=c.trap;
        if(b==null)return;
        if(age<14&&age%4==0)VoidGuardianFx.emit(w,20,b.x,b.y+.34,b.z,1,0);
        if(age==14){
            c.teeth++;
            q.setPose(QueenPose.CLAW_STRIKE,8);
            VoidGuardianFx.emit(w,21,b.x,b.y+.77,b.z,1,0);
            VoidGuardianFx.emit(w,22,b.x,b.y+.74,b.z,10,.5);
            cue(w,b.x,b.y,b.z,SoundEvents.EVOCATION_FANGS_ATTACK,1.4f);
        }
        if(age>=14&&age<20){
            for(EntityPlayerMP p:q.nearbyPlayers()){
                if(Math.hypot(p.posX-b.x,p.posZ-b.z)>1.16||p.posY>b.y+1.35||p.posY<b.y-.6)continue;
                if(w.rayTraceBlocks(b.addVector(0,.68,0),p.getPositionVector().addVector(0,.78,0),false,true,false)==null)
                    hit(q,c,p,4);
            }
        }
    }
    private static void molt(EntitySpiderQueen q,WorldServer w,Cast c,int t){
        if(t>=64){end(q,c);return;}
        if(t==1)cue(w,c.x,c.y,c.z,SoundEvents.BLOCK_WOOD_BREAK,.58f);
        if(t<=16){
            // Ease backwards, respecting the queen's full collision box and real footing.
            double stride=.34*Math.sin(Math.PI*(t-.5)/16);
            double dx=-Math.cos(c.angle)*stride,dz=-Math.sin(c.angle)*stride;
            Vec3d foot=floor(w,q.posX+dx,q.posY,q.posZ+dz);
            if(foot!=null&&Math.abs(foot.y-q.posY)<.51&&w.getCollisionBoxes(q,q.getEntityBoundingBox().offset(dx,0,dz)).isEmpty()){
                q.move(MoverType.SELF,dx,0,dz);
                c.retreat=Math.hypot(q.posX-c.x,q.posZ-c.z);
            }
        }
        if(t==16)q.setPose(QueenPose.EXPOSED,48);
        if(t<=26){
            if(t%4==1)VoidGuardianFx.emit(w,23,c.x,c.y+1.14,c.z,1,0);
            return;
        }
        if(t==27){
            VoidGuardianFx.emit(w,25,c.x,c.y+1,c.z,12,.66);
            cue(w,c.x,c.y,c.z,SoundEvents.BLOCK_GLASS_BREAK,.62f);
        }
        if(t>57)return;
        double d=(t-27)*.62;
        List<EntityPlayerMP> players=q.nearbyPlayers();
        for(int i=0;i<7;i++){
            int bit=1<<i;
            if((c.stopped&bit)!=0)continue;
            double a=c.angle+(i-3)*Math.PI/12,dx=Math.cos(a),dz=Math.sin(a);
            Vec3d from=new Vec3d(c.x+d*dx,c.y+.7,c.z+d*dz);
            Vec3d to=from.addVector(.62*dx,0,.62*dz);
            RayTraceResult wall=w.rayTraceBlocks(from,to,false,true,false);
            if(wall!=null){to=wall.hitVec;c.stopped|=bit;}
            if(t==27)c.spikes++;
            VoidGuardianFx.emit(w,24,to.x,to.y,to.z,1,0);
            for(EntityPlayerMP p:players){
                if(c.touched.contains(p.getUniqueID()))continue;
                AxisAlignedBB box=p.getEntityBoundingBox().grow(.13);
                if(box.contains(from)||box.contains(to)||box.calculateIntercept(from,to)!=null)hit(q,c,p,5);
            }
        }
    }
    // Low crescent: the angular sector is frozen at wind-up. The same moving edge
    // drives both the points and damage; a jump or the entire rear sector is safe.
    private static void sickle(EntitySpiderQueen q,WorldServer w,Cast c,int t){
        if(t>46){end(q,c);return;}
        if(t==1)cue(w,c.x,c.y,c.z,SoundEvents.BLOCK_GRASS_BREAK,.52f);
        if(t==22){
            q.setPose(QueenPose.SWEEP_STRIKE,25);
            cue(w,c.x,c.y,c.z,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,.68f);
        }
        if(t<22&&t%4!=1)return;
        final double half=1.16, radius=t<22?1.7:1.7+(t-22)*.51;
        Vec3d from=new Vec3d(c.x,c.y+.43,c.z);
        for(int i=-10;i<=10;i++){
            double a=c.angle+half*i/10;
            Vec3d to=from.addVector(radius*Math.cos(a),0,radius*Math.sin(a));
            if(w.rayTraceBlocks(from,to,false,true,false)==null)
                VoidGuardianFx.emit(w,t<22?26:27,to.x,to.y,to.z,1,0);
        }
        if(t<22)return;
        for(EntityPlayerMP p:q.nearbyPlayers()){
            double dx=p.posX-c.x,dz=p.posZ-c.z,r=Math.hypot(dx,dz);
            if(Math.abs(r-radius)>.49||p.posY>c.y+.59||p.posY+p.height<c.y+.26)continue;
            if(dx*Math.cos(c.angle)+dz*Math.sin(c.angle)<r*Math.cos(half))continue;
            if(w.rayTraceBlocks(from,new Vec3d(p.posX,from.y,p.posZ),false,true,false)==null)hit(q,c,p,5);
        }
    }

    private static boolean supported(WorldServer w,double x,double y,double z){
        Vec3d foot=floor(w,x,y,z);
        return foot!=null&&Math.abs(foot.y-y)<.26;
    }
    private static boolean free(EntitySpiderQueen q,WorldServer w,double dx,double dz,double distance){
        double x=q.posX+dx*distance,z=q.posZ+dz*distance;
        double span=q.width*.42;
        AxisAlignedBB box=q.getEntityBoundingBox().offset(dx*distance,0,dz*distance);
        if(!w.isAreaLoaded(new BlockPos(x,q.posY,z), (int)Math.ceil(q.width))||!w.getCollisionBoxes(q,box).isEmpty())return false;
        if(!supported(w,x,q.posY,z))return false;
        for(int k=-1;k<=1;k++){
            double a=x+dx*span-dz*k*span,b=z+dz*span+dx*k*span;
            if(!supported(w,a,q.posY,b))return false;
        }
        return true;
    }
    // A real straight-line body rush, not a teleport or a player pull.
    // Re-check the whole body and floor every sub-step, even after the preview.
    private static void ram(EntitySpiderQueen q,WorldServer w,Cast c,int t){
        double dx=Math.cos(c.angle),dz=Math.sin(c.angle);
        if(c.brake!=0){
            if(t-c.brake>=20)end(q,c);
            return;
        }
        if(t<=26){
            if(t==1){
                cue(w,c.x,c.y,c.z,SoundEvents.ENTITY_SPIDER_AMBIENT,.5f);
                double clear=0;
                for(double d=.25;d<=c.limit;d+=.25){
                    if(!free(q,w,dx,dz,d))break;
                    clear=d;
                }
                c.limit=clear;
            }
            if(t%4==1){
                double half=q.width*.5+.3;
                for(double d=1;d<=c.limit+q.width*.5;d+=1.2)for(int side=-1;side<=1;side+=2)
                    VoidGuardianFx.emit(w,28,c.x+dx*d-dz*side*half,c.y+.21,c.z+dz*d+dx*side*half,1,0);
            }
            return;
        }
        if(t==27){
            q.setPose(QueenPose.LEAP,24);
            cue(w,q.posX,q.posY,q.posZ,SoundEvents.ENTITY_POLAR_BEAR_WARNING,.72f);
        }
        double speed=Math.min(.91,.42+.14*(t-27));
        for(int i=0;i<4;i++){
            double step=Math.min(speed*.25,c.limit-c.travel);
            if(step<.001||!free(q,w,dx,dz,step))break;
            double x=q.posX,z=q.posZ;
            q.move(MoverType.SELF,dx*step,0,dz*step);
            double actual=(q.posX-x)*dx+(q.posZ-z)*dz;
            if(actual<.001)break;
            c.travel+=actual;
        }
        if(c.travel>.001){
            AxisAlignedBB body=q.getEntityBoundingBox();
            for(EntityPlayerMP p:q.nearbyPlayers())
                if(body.intersects(p.getEntityBoundingBox())&&q.canEntityBeSeen(p))hit(q,c,p,6);
        }
        if(c.travel+.001>=c.limit||t>=50||!free(q,w,dx,dz,.01)){
            c.brake=t;
            q.setPose(QueenPose.EXPOSED,20);
            VoidGuardianFx.emit(w,29,q.posX,q.posY+.7,q.posZ,12,.65);
            cue(w,q.posX,q.posY,q.posZ,SoundEvents.BLOCK_STONE_BREAK,.63f);
        }
    }
}
