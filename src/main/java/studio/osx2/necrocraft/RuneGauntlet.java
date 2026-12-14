package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** Four independent trials. World time owns hazards and only one trial runner can hold state. */
final class RuneGauntlet {
    private static final int[][] BLOOD = {{-4,2},{4,-2}};
    private static final int[][] FIRE = {{-4,1},{-2,1},{-2,-3},{4,-3}};
    private static final int[][] PHOENIX = {{-3,3},{3,0},{-3,-3}};
    private static final int[][] SHADOW = {{0,4},{0,-4}};
    private static final int[] VX={1,0,-1,0}, VZ={0,1,0,-1};

    private RuneGauntlet() {}

    private static int[][] layout(int meta) {
        switch(meta) {
            case 4: return BLOOD;
            case 8: return FIRE;
            case 12:return PHOENIX;
            case 15:return SHADOW;
            default: throw new IllegalArgumentException("Invalid gauntlet rune "+meta);
        }
    }

    private static BlockPos pad(BlockPos c,int[] p){return c.add(p[0],1,p[1]);}

    static void build(WorldServer w,BlockPos c,int meta,NBTTagCompound n) {
        int[][] ps=layout(meta);
        for(int i=0;i<ps.length;i++) RunePuzzleRooms.panel(w,pad(c,ps[i]),meta,i==0);
        if(meta==4)for(int z=-4;z<=4;z++)RunePuzzleRooms.panel(w,c.add(0,1,z),meta,false);
    }

    private static void glow(WorldServer w,PersonalSkill skill,BlockPos b,int ticks,float radius){
        BestiaryProgressNetwork.rune(w,skill,new Vec3d(b.getX()+.5,b.getY()+.18,b.getZ()+.5),-1,ticks,radius,0);
    }

    private static boolean runner(NBTTagCompound n,EntityPlayerMP p){
        return n.hasUniqueId("Runner")&&p.getUniqueID().equals(n.getUniqueId("Runner"));
    }

    private static boolean begin(NBTTagCompound n,EntityPlayerMP p,long now,int span){
        if(now<n.getLong("Until")&&!runner(n,p))return false;
        n.setUniqueId("Runner",p.getUniqueID());
        n.setLong("Since",now);
        n.setLong("Until",now+span);
        n.setInteger("Step",0);
        return true;
    }

    private static boolean near(EntityPlayerMP p,BlockPos b,double limit){
        double x=p.posX-b.getX()-.5,z=p.posZ-b.getZ()-.5;
        return x*x+z*z<=limit*limit&&p.posY>=b.getY()-.2&&p.posY<=b.getY()+2.1;
    }

    static boolean press(WorldServer w,BlockPos c,int meta,NBTTagCompound n,EntityPlayerMP p,BlockPos hit){
        long now=w.getTotalWorldTime();
        switch(meta){
            case 4:
                if(hit.equals(pad(c,BLOOD[0]))&&begin(n,p,now,240)){
                    n.setBoolean("Crossed",false);
                    n.removeTag("Hazard");
                    RunePuzzleRooms.panel(w,pad(c,BLOOD[0]),meta,true);
                    glow(w,PersonalSkill.BLOOD,pad(c,BLOOD[0]),20,1);
                }
                return hit.equals(pad(c,BLOOD[1]))&&now<n.getLong("Until")&&runner(n,p)&&n.getBoolean("Crossed");
            case 8:
                for(int i=1;i<=2;i++)if(hit.equals(pad(c,FIRE[i]))){
                    n.setBoolean("Mirror"+i,!n.getBoolean("Mirror"+i));
                    RunePuzzleRooms.panel(w,hit,meta,n.getBoolean("Mirror"+i));
                    return trace(w,c,n);
                }
                if(hit.equals(pad(c,FIRE[0])))return trace(w,c,n);
                return false;
            case 12:
                if(hit.equals(pad(c,PHOENIX[0]))&&now>=n.getLong("Until")&&begin(n,p,now,130)){
                    for(int i=0;i<PHOENIX.length;i++)RunePuzzleRooms.panel(w,pad(c,PHOENIX[i]),meta,i==0);
                    glow(w,PersonalSkill.CIRCLE,pad(c,PHOENIX[0]),35,1.4F);
                }
                return false;
            case 15:
                if(hit.equals(pad(c,SHADOW[0]))&&begin(n,p,now,400)){
                    n.setIntArray("Trace",new int[0]);
                    n.setBoolean("Replay",false);
                    n.setLong("MarkAt",now);
                    glow(w,PersonalSkill.DECOY,hit,20,1);
                }
                if(hit.equals(pad(c,SHADOW[1]))&&runner(n,p)&&now<n.getLong("Until")&&!n.getBoolean("Replay")&&n.getIntArray("Trace").length>=4){
                    n.setBoolean("Replay",true);
                    n.setLong("Until",now+400);
                    n.setLong("MarkAt",now);
                }
                return false;
            default:return false;
        }
    }

    /** Grid ray strikes a mirror and changes direction; both mirrors have two diagonal tilts. */
    private static boolean trace(WorldServer w,BlockPos c,NBTTagCompound n){
        int x=-4,z=1,d=0;
        for(int j=0;j<20;j++){
            x+=VX[d]; z+=VZ[d];
            if(Math.abs(x)>4||Math.abs(z)>4)return false;
            BlockPos b=c.add(x,1,z);
            glow(w,PersonalSkill.SLASH,b,14,.45F);
            if(x==4&&z==-3){RunePuzzleRooms.panel(w,b,8,true);return true;}
            for(int i=1;i<=2;i++)if(x==FIRE[i][0]&&z==FIRE[i][1])
                d=(n.getBoolean("Mirror"+i)?new int[]{3,2,1,0}:new int[]{1,0,3,2})[d];
        }
        return false;
    }

    static boolean tick(WorldServer w,BlockPos c,int meta,NBTTagCompound n,EntityPlayerMP p){
        long now=w.getTotalWorldTime();
        if(meta==8||!runner(n,p)||now>=n.getLong("Until"))return false;
        long age=now-n.getLong("Since");
        switch(meta){
            case 4:
                // The live row permits passage only during the announced dark interval.
                boolean live=age%48<30;
                if(n.getLong("Hazard")==0||n.getBoolean("Live")!=live){
                    n.setLong("Hazard",now+1);
                    n.setBoolean("Live",live);
                    for(int z=-4;z<=4;z++){
                        BlockPos b=c.add(0,1,z);
                        RunePuzzleRooms.panel(w,b,meta,live);
                        if(live)glow(w,PersonalSkill.BLOOD,b,30,.43F);
                    }
                }
                double x=p.posX-c.getX()-.5,z=p.posZ-c.getZ()-.5;
                if(live&&Math.abs(z)<5.9&&x>-.65&&x<.65){
                    n.setLong("Until",now);
                    n.setBoolean("Crossed",false);
                    glow(w,PersonalSkill.BLOOD,p.getPosition(),20,.8F);
                } else if(!live&&Math.abs(z)<4.5&&Math.abs(x)<.65)n.setBoolean("Crossed",true);
                return false;
            case 12:
                int step=n.getInteger("Step");
                int flash=36+step*40;
                if(age>=flash){
                    glow(w,PersonalSkill.DOMAIN,c.up(),16,4.7F);
                    if(!near(p,pad(c,PHOENIX[step]),1.35)){
                        n.setLong("Until",now);
                        return false;
                    }
                    if(step==2)return true;
                    RunePuzzleRooms.panel(w,pad(c,PHOENIX[step]),meta,false);
                    BlockPos next=pad(c,PHOENIX[step+1]);
                    RunePuzzleRooms.panel(w,next,meta,true);
                    glow(w,PersonalSkill.CIRCLE,next,39,1.35F);
                    n.setInteger("Step",step+1);
                }
                return false;
            case 15:
                int[] trail=n.getIntArray("Trace");
                if(!n.getBoolean("Replay")){
                    if(now<n.getLong("MarkAt"))return false;
                    n.setLong("MarkAt",now+8);
                    int tx=p.getPosition().getX()-c.getX(),tz=p.getPosition().getZ()-c.getZ();
                    if(Math.abs(tx)>4||Math.abs(tz)>4||trail.length>=24)return false;
                    int packed=(tx+4)*9+tz+4;
                    if(trail.length>0&&trail[trail.length-1]==packed)return false;
                    trail=java.util.Arrays.copyOf(trail,trail.length+1);
                    trail[trail.length-1]=packed;
                    n.setIntArray("Trace",trail);
                    glow(w,PersonalSkill.DECOY,c.add(tx,1,tz),36,.52F);
                    return false;
                }
                int at=trail.length-1-n.getInteger("Step");
                if(at<0)return true;
                BlockPos ghost=c.add(trail[at]/9-4,1,trail[at]%9-4);
                if(now>=n.getLong("MarkAt")){
                    glow(w,PersonalSkill.DECOY,ghost,25,.66F);
                    n.setLong("MarkAt",now+24);
                }
                if(near(p,ghost,.65))n.setInteger("Step",n.getInteger("Step")+1);
                return false;
            default:return false;
        }
    }
}
