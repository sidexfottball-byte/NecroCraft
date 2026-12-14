package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** Post-puzzle encounters only. No edits to the puzzle, its recording, inventory or geometry. */
final class VoidGuardianLate {
    private static final String KEY="necrocraft.void.guardian.";
    static final class Path {
        // Sixty-four ticks, scoped to one quarry and one guardian. No retained player references.
        final double[] x=new double[64],z=new double[64];
        UUID player;
        int n, cooldown, feedback;
        double distance;
        boolean engaged;
        void sample(EntityPlayerMP p,double u,double v){
            if(!p.getUniqueID().equals(player)){
                player=p.getUniqueID(); n=0;distance=0;engaged=false;
            }
            if(n!=0){
                double d=Math.hypot(u-x[(n-1)&63],v-z[(n-1)&63]);
                if(d<1.6)distance+=d;
            }
            x[n&63]=u;z[n&63]=v;n++;
        }
    }
    private static Path path(EntityVoidGuardian g){
        if(g.path==null)g.path=new Path();
        return g.path;
    }
    private static double axis(EntityVoidGuardian g,double x,double z,EnumFacing d){
        BlockPos c=g.getArenaCenter();
        return (x-c.getX()-.5)*d.getFrontOffsetX()+(z-c.getZ()-.5)*d.getFrontOffsetZ();
    }
    private static double x(EntityVoidGuardian g,double x,double z){return axis(g,x,z,g.getArenaFacing().rotateY());}
    private static double z(EntityVoidGuardian g,double x,double z){return axis(g,x,z,g.getArenaFacing());}
    private static double clamp(double a,double min,double max){return Math.max(min,Math.min(max,a));}
    private static void look(EntityVoidGuardian g,double dx,double dz){
        EnumFacing f=g.getArenaFacing(),r=f.rotateY();
        float angle=(float)Math.toDegrees(Math.atan2(-(r.getFrontOffsetX()*dx+f.getFrontOffsetX()*dz),
            r.getFrontOffsetZ()*dx+f.getFrontOffsetZ()*dz));
        g.rotationYaw=g.rotationYawHead=g.renderYawOffset=angle;
    }
    private static double move(EntityVoidGuardian g,double x,double y,double z,double speed){
        double u=x(g,g.posX,g.posZ),v=z(g,g.posX,g.posZ),dx=x-u,dz=z-v;
        double d=Math.hypot(dx,dz),k=d<.0001?1:Math.min(1,speed/d);
        if(d>.05)look(g,dx,dz);
        g.moveToLocal(u+dx*k,y,v+dz*k);
        return d*(1-k);
    }
    private static void point(EntityVoidGuardian g,double x,double y,double z,int style){
        EnumFacing f=g.getArenaFacing(),r=f.rotateY();
        BlockPos c=g.getArenaCenter();
        VoidGuardianFx.emit((WorldServer)g.world,style,
            c.getX()+.5+f.getFrontOffsetX()*z+r.getFrontOffsetX()*x,c.getY()+y,
            c.getZ()+.5+f.getFrontOffsetZ()*z+r.getFrontOffsetZ()*x,1,0);
    }
    private static void say(EntityPlayerMP p,String key){
        p.sendStatusMessage(new TextComponentTranslation(KEY+key),true);
    }
    private static void all(EntityVoidGuardian g,String key){
        for(EntityPlayerMP p:g.players())say(p,key);
    }
    private static void touch(EntityVoidGuardian g,Path path){
        if(path.cooldown>0)return;
        for(EntityPlayerMP p:g.players())if(!p.isCreative() && !p.isSpectator() && p.getDistanceSq(g)<3.24
            && g.canEntityBeSeen(p) && p.attackEntityFrom(DamageSource.causeMobDamage(g),5F)){
            path.cooldown=27;break;
        }
    }
    static void tick(EntityVoidGuardian g,EntityPlayerMP target){
        Path path=path(g);
        if(path.cooldown>0)path.cooldown--;
        if(path.feedback>0)path.feedback--;
        if(g.getVariant()==3)lamp(g,target,path);
        else if(g.getVariant()==4)cast(g,target,path);
    }
    static boolean interact(EntityVoidGuardian g,EntityPlayerMP p,BlockPos pos){
        if(g.getVariant()!=3 || !g.local(0,1,16).equals(pos) || p.isSpectator()
            || p.getDistanceSqToCenter(pos)>36 || !g.players().contains(p))return false;
        if(g.getPose()==0 || g.getPose()==2){
            g.setPose(1);
            all(g,"lure");
            return true;
        }
        return false;
    }
    static boolean canHit(EntityVoidGuardian g,EntityPlayerMP p){
        if(g.getVariant()!=3)return true;
        double dz=z(g,p.posX,p.posZ)-z(g,g.posX,g.posZ);
        double dx=x(g,p.posX,p.posZ)-x(g,g.posX,g.posZ);
        if(dz<-.35 && -dz>=Math.abs(dx)*.45)return true;
        if(path(g).feedback==0){say(p,"shade");g.path.feedback=30;}
        return false;
    }
    private static void lamp(EntityVoidGuardian g,EntityPlayerMP p,Path path){
        int pose=g.getPose(),t=g.phaseTicks;
        if(pose==3){
            look(g,0,1);
            if(t%5==0)for(int i=-1;i<=1;i++)point(g,.6*i,1.2,11.8+.35*Math.abs(i),8);
            if(t>=100){g.cycle++;g.setPose(0);}
        }else if(pose==1){
            // Only the final cup holds the spark after the puzzle. Draw a visible tether toward it.
            double dist=move(g,1.9*g.lane(),1,13,.35);
            look(g,0,1);
            if(t%3==0)for(int i=1;i<=4;i++){
                double a=(i+(t%12)/12D)/5D;
                point(g,x(g,g.posX,g.posZ)*a,1.7+.25*Math.sin(a*Math.PI),
                    16+(z(g,g.posX,g.posZ)-16)*a,7);
            }
            if(dist<.08 && t>=14){g.setPose(3);all(g,"shade");}
        }else{
            if(t==1 || t%180==0)all(g,"lamp");
            double u=clamp(x(g,p.posX,p.posZ),-2,2),v=clamp(z(g,p.posX,p.posZ),5,14);
            move(g,clamp(u+1.9*g.lane(),-4,4),1,v,.18);
            touch(g,path);
        }
    }
    private static boolean onSpan(EntityVoidGuardian g,EntityPlayerMP p){
        double y=p.posY-g.getArenaCenter().getY();
        return Math.abs(x(g,p.posX,p.posZ)-6)<=2.65 && Math.abs(z(g,p.posX,p.posZ))<=17.6
                && y>=3.55 && y<=6.5;
    }
    private static void ghost(EntityVoidGuardian g,double u,double v,int tick){
        if(tick%3!=0)return;
        double walk=Math.sin(tick*.45)*.16;
        point(g,u,5.67,v,9);
        point(g,u,5.3,v,9);
        point(g,u,4.85,v,9);
        for(int s:new int[]{-1,1}){
            point(g,u+s*.35,5.2,v+s*walk,9);
            point(g,u+s*.15,4.27,v-s*walk,11);
        }
    }
    private static void cast(EntityVoidGuardian g,EntityPlayerMP target,Path path){
        int t=g.phaseTicks;
        if(g.getPose()==3){
            if(t>=86){g.cycle++;g.path=new Path();g.setPose(0);}
            return;
        }
        EntityPlayerMP p=onSpan(g,target)?target:null;
        for(EntityPlayerMP q:g.players())if(onSpan(g,q)){
            if(q.getUniqueID().equals(path.player)){p=q;break;}
            if(p==null)p=q;
        }
        if(p==null){
            if(path.n>0){g.path=new Path();g.setPose(0);}
            if(t==1 || t%180==0)all(g,"bridge");
            return;
        }
        double u=clamp(x(g,p.posX,p.posZ),4.4,7.6),v=clamp(z(g,p.posX,p.posZ),-15,15);
        path.sample(p,u,v);
        if(path.n==1)all(g,"mirror");
        if(path.n<=20){g.setPose(1);return;}
        g.setPose(2);
        // Follow a real footprint 0.9 seconds late, even if the nearest teammate changes.
        int lag=(path.n-1-18)&63;
        move(g,clamp(path.x[lag]+.56*g.lane(),4.4,7.6),4,path.z[lag],.33);
        double ex=6,ez;
        byte[] record=g.recording;
        if(record!=null && record.length>0){
            // The puzzle captures 10 Hz samples on the left. Reflect them to the right,
            // keeping pauses and interpolating half-steps. Fade out between loops.
            int k=(path.n-21)%(record.length*2+30);
            if(k>=record.length*2){touch(g,path);return;}
            int i=k/2;
            ez=((record[i]&31)+(record[Math.min(i+1,record.length-1)]&31)*(k%2))/(1.0+k%2)-14;
        }else{
            // A live co-op crossing can finish without a recording. Reuse the runner's
            // older footprints instead; doubling back brings hunter and echo together.
            int old=Math.max(0,path.n-1-48)&63;
            ex=path.x[old];ez=path.z[old];
        }
        ghost(g,ex,ez,path.n);
        double d=Math.hypot(ex-x(g,g.posX,g.posZ),ez-z(g,g.posX,g.posZ));
        if(d>2.1)path.engaged=true;
        if(path.engaged && path.distance>=2 && d<=1.55){
            g.setPose(3);all(g,"crack");
            for(int i=0;i<16;i++){
                double a=i*Math.PI/8;
                point(g,ex+Math.cos(a),4.65,ez+Math.sin(a),10);
            }
        }else touch(g,path);
    }
}

