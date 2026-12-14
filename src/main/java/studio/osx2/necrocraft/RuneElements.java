package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

final class RuneElements {
    private static BlockPos at(BlockPos c,int x,int z){return c.add(x,1,z);}
    private static boolean near(EntityPlayerMP p,BlockPos b,double r){
        double x=p.posX-b.getX()-.5,z=p.posZ-b.getZ()-.5;
        return x*x+z*z<r*r&&p.posY>=b.getY()-.1&&p.posY<=b.getY()+1.65;
    }
    private static void vfx(WorldServer w,PersonalSkill s,BlockPos b,float radius) {
        BestiaryProgressNetwork.rune(w,s,new Vec3d(b.getX()+.5,b.getY()+.1,b.getZ()+.5),-1,18,radius,.16f);
    }
    static void build(WorldServer w,BlockPos c,int meta,NBTTagCompound n) {
        switch(meta){
            case 5: flow(w,c,n,false);break;
            case 6: RunePuzzleRooms.panel(w,at(c,0,2),meta,false);break;
            case 7:
                for(int[] a:ICE)RunePuzzleRooms.panel(w,at(c,a[0],a[1]),meta,false);
                break;
            case 9:
                for(int x=-4;x<=4;x++)RunePuzzleRooms.panel(w,at(c,x,0),meta,false);
                break;
        }
    }
    private static final int[][] FLOW={{0,4},{0,2},{-2,0},{2,0},{-3,-3},{0,-3},{3,-3}};
    private static boolean flow(WorldServer w,BlockPos c,NBTTagCompound n,boolean paint){
        int mid=n.getBoolean("FlowSplit")?3:2;
        boolean inside=n.getBoolean("Flow"+mid);
        int end=inside?5:mid==2?4:6;
        for(int i=0;i<FLOW.length;i++){
            int[] a=FLOW[i];BlockPos b=at(c,a[0],a[1]);boolean wet=i==0||i==1||i==mid||i==end;
            if(!paint)RunePuzzleRooms.panel(w,b,5,wet);
            if(wet)vfx(w,end==5?PersonalSkill.EXCHANGE:PersonalSkill.CLEANSE,b,.38f);
        }
        return end==5;
    }
    static boolean press(WorldServer w,BlockPos c,int meta,NBTTagCompound n,EntityPlayerMP p,BlockPos hit){
        long t=w.getTotalWorldTime();
        switch(meta){
            case 5:
                for(int i=1;i<=3;i++)if(hit.equals(at(c,FLOW[i][0],FLOW[i][1]))){
                    String k=i==1?"FlowSplit":"Flow"+i;n.setBoolean(k,!n.getBoolean(k));
                    flow(w,c,n,false);
                    n.setLong("FlowSince",t);
                    return false;
                }
                break;
            case 6:
                if(!hit.equals(at(c,0,2)))return false;
                int phase=(int)Math.floorMod(t,32L);
                if(n.hasKey("PulseBeat")&&n.getLong("PulseBeat")==t/32)return false;
                n.setLong("PulseBeat",t/32);
                int hits=n.getInteger("PulseHits");
                // Press during the rising edge, not during the dark charge.
                if(phase<8){
                    n.setInteger("PulseHits",hits+1);
                    vfx(w,PersonalSkill.SLASH,hit,.83f);
                    return hits+1>=4;
                }
                n.setInteger("PulseHits",0);
                vfx(w,PersonalSkill.DOMAIN,hit,.88f);
                p.motionZ+=.30;p.velocityChanged=true;
                return false;
            case 7:
                if(!hit.equals(at(c,ICE[0][0],ICE[0][1]))||!near(p,hit,2))return false;
                iceMove(p,c,1);p.getEntityData().removeTag("IceLeave");
                return false;
            default:break;
        }
        return false;
    }
    private static final int[][] ICE={{-4,4},{-4,-3},{3,-3},{3,2},{0,2}};
    private static void iceMove(EntityPlayerMP p,BlockPos c,int i){
        NBTTagCompound d=p.getEntityData();
        d.setLong("IceRoom",c.toLong());d.setInteger("IceTo",i);
        d.setLong("IceUntil",p.world.getTotalWorldTime()+42);
    }
    private static int opening(long t){return ((int)(t/54%3)-1)*3;}
    static boolean tick(WorldServer w,BlockPos c,int meta,NBTTagCompound n,EntityPlayerMP p){
        long t=w.getTotalWorldTime();
        switch(meta){
            case 5: {
                boolean pulse=!n.hasKey("FlowPulse")||n.getLong("FlowPulse")!=t/12;
                if(pulse){n.setLong("FlowPulse",t/12);flow(w,c,n,true);}
                int branch=n.getBoolean("FlowSplit")?3:2;
                return n.getBoolean("Flow"+branch)&&t-n.getLong("FlowSince")>=36;
            }
            case 6:
                if(!n.hasKey("PulseFrame")||n.getLong("PulseFrame")!=t){
                    n.setLong("PulseFrame",t);
                    if(t%32<=2)vfx(w,PersonalSkill.SLASH,at(c,0,2),.62f);
                    RunePuzzleRooms.panel(w,at(c,0,2),6,t%32<8);
                    if(n.hasKey("PulseBeat")&&t/32-n.getLong("PulseBeat")>1)n.setInteger("PulseHits",0);
                }
                break;
            case 7: {
                NBTTagCompound d=p.getEntityData();
                if(!d.hasKey("IceUntil")||d.getLong("IceRoom")!=c.toLong()||t>d.getLong("IceUntil"))return false;
                int i=d.getInteger("IceTo");
                if(i<=0||i>=ICE.length)return false;
                BlockPos end=at(c,ICE[i][0],ICE[i][1]);
                if(near(p,end,1.3)){
                    p.motionX=0;p.motionZ=0;p.velocityChanged=true;
                    vfx(w,PersonalSkill.STEP,end,.53f);
                    RunePuzzleRooms.panel(w,end,7,true);
                    d.removeTag("IceUntil");
                    if(i==ICE.length-1)return true;
                    // Dwell by the support to launch the next ice lane.
                    iceMove(p,c,i+1);
                    d.setLong("IceLeave",t+6);
                    return false;
                }
                if(t<d.getLong("IceLeave"))return false;
                double x=end.getX()+.5-p.posX,z=end.getZ()+.5-p.posZ;
                double len=Math.sqrt(x*x+z*z);
                if(len>.01){p.motionX=x*.46/len;p.motionZ=z*.46/len;p.velocityChanged=true;}
                if(t%8==0)vfx(w,PersonalSkill.STEP,p.getPosition(),.25f);
                break;
            }
            case 9: {
                int gap=opening(t);
                if(!n.hasKey("RowsPhase")||n.getLong("RowsPhase")!=t/54){
                    n.setLong("RowsPhase",t/54);
                    for(int x=-4;x<=4;x++){
                        RunePuzzleRooms.panel(w,at(c,x,0),9,x!=gap);
                        if(x!=gap)vfx(w,PersonalSkill.BLOOD,at(c,x,0),.35f);
                    }
                }
                NBTTagCompound d=p.getEntityData();
                double z=p.posZ-c.getZ()-.5,x=p.posX-c.getX()-.5;
                if(z>1.3){d.setLong("ThornRoom",c.toLong());d.setBoolean("ThornCrossed",false);}
                if(d.hasKey("ThornRoom")&&d.getLong("ThornRoom")==c.toLong()&&Math.abs(z)<.79){
                    if(Math.abs(x-gap)>.49){
                        vfx(w,PersonalSkill.BLOOD,p.getPosition(),.62f);
                        p.motionZ=.48;p.motionY=Math.min(Math.max(0,p.motionY)+.13,.3);p.velocityChanged=true;
                        d.setBoolean("ThornCrossed",false);
                    }else if(p.posY<c.getY()+2.85)d.setBoolean("ThornCrossed",true);
                }
                if(z<-1.35&&d.getLong("ThornRoom")==c.toLong()&&d.getBoolean("ThornCrossed"))return true;
                break;
            }
            default:break;
        }
        return false;
    }
}
