package studio.osx2.necrocraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Local, temporary geometry for public B only. No blocks, helper entities, or save records are written. */
final class WatcherTrials {
    static final int CUE=8, FLOOR_HIT=52, FLOOR_CLEAR=61, LEVER_END=48;
    private static final double MARK_R=1.67, MERGE_DISTANCE=2.85, STEP=.45;
    private static final int MARK_CAP=4;
    private static final double USE_RANGE=3.3;
    private static final int[][] DIR={{0,1},{0,-1},{1,0},{-1,0}};

    private WatcherTrials() {}

    static NBTTagCompound count(EntityStoneWatcher boss,List<EntityPlayerMP> people,BlockPos plinth,int at,int rotation) {
        NBTTagCompound data=new NBTTagCompound();
        if(people.isEmpty())return data;
        data.setInteger("Mode",1);
        data.setInteger("MarkAt",at+CUE);
        data.setInteger("HitAt",at+FLOOR_HIT);
        List<Mark> selected=new ArrayList<>();
        Vec3d lever=selectLever(boss,people,plinth);
        int start=Math.floorMod(rotation,people.size());
        for(int i=0;i<people.size() && selected.size()<MARK_CAP;i++) {
            EntityPlayerMP p=people.get((start+i)%people.size());
            double y=surface(boss,p.posX,p.posZ,p.posY);
            if(!Double.isFinite(y) || Math.abs(y-p.posY)>.64)continue;
            Mark candidate=new Mark(new Vec3d(p.posX,y,p.posZ));
            if(lever!=null && candidate.at.squareDistanceTo(lever)<2.06*2.06)continue;
            boolean merged=false;
            for(Mark prior:selected)
                if(prior.at.squareDistanceTo(candidate.at)<MERGE_DISTANCE*MERGE_DISTANCE) {merged=true;break;}
            if(merged)continue; // a nearby party member shares the patch; it never becomes one larger trap
            selected.add(candidate);
            if(!escapes(boss,people,(x,h,z,margin)->covered(selected,x,h,z,margin),6))
                selected.remove(selected.size()-1);
        }
        NBTTagList list=new NBTTagList();
        for(Mark m:selected) {
            NBTTagCompound n=new NBTTagCompound();
            put(n,"",m.at);
            n.setFloat("R",(float)MARK_R);
            list.appendTag(n);
        }
        data.setTag("Marks",list);
        if(lever!=null) {
            data.setBoolean("Lever",true);
            data.setInteger("LeverAt",at+CUE);
            put(data,"Lever",lever);
        }
        return data;
    }

    private static final class Mark {
        final Vec3d at;
        Mark(Vec3d at){this.at=at;}
    }

    private static boolean covered(List<Mark> marks,double x,double y,double z,double margin) {
        for(Mark m:marks) if(disk(x,y,z,m.at,MARK_R+margin))return true;
        return false;
    }

    static boolean steppedOnTrace(NBTTagCompound data,EntityPlayer p) {
        for(int i=0;i<data.getTagList("Marks",10).tagCount();i++) {
            NBTTagCompound n=data.getTagList("Marks",10).getCompoundTagAt(i);
            if(disk(p.posX,p.posY,p.posZ,point(n,""),n.getFloat("R")))return true;
        }
        return false;
    }

    private static boolean disk(double x,double y,double z,Vec3d at,double r) {
        double dx=x-at.x,dz=z-at.z;
        return Math.abs(y-at.y)<.64 && dx*dx+dz*dz<=r*r;
    }

    @Nullable private static Vec3d selectLever(EntityStoneWatcher boss,List<EntityPlayerMP> people,BlockPos plinth) {
        double best=Double.POSITIVE_INFINITY;
        Vec3d chosen=null;
        for(double depth:new double[]{2.05,2.52}) for(int side:new int[]{-1,1}) {
            double x=plinth.getX()+.5+side*2.06,z=plinth.getZ()+.5-depth;
            double sy=surface(boss,x,z,GateRules.FLOOR+1);
            if(!Double.isFinite(sy))continue;
            // Keep the handle in front of the plinth, with a walk-up and time to turn back toward the boss.
            double walkway=surface(boss,x,z-1.10,sy);
            if(!Double.isFinite(walkway) || Math.abs(sy-walkway)>.55 || boss.getDistanceSq(x,sy,z)>13)continue;
            Vec3d point=new Vec3d(x,sy,z);
            double distance=Double.POSITIVE_INFINITY;
            for(EntityPlayerMP p:people)distance=Math.min(distance,p.getDistanceSq(x,sy,z));
            if(distance<best) {best=distance;chosen=point;}
        }
        return chosen;
    }

    static boolean aimedAtLever(EntityStoneWatcher boss,EntityPlayer player,NBTTagCompound data) {
        if(data.getInteger("Mode")!=1 || !data.getBoolean("Lever") || data.getBoolean("LeverUsed"))return false;
        Vec3d lever=point(data,"Lever");
        Vec3d eyes=player.getPositionEyes(1);
        if(eyes.squareDistanceTo(lever.addVector(0,.52,0))>USE_RANGE*USE_RANGE
                || boss.getDistanceSq(player)>4.4*4.4)return false;
        Vec3d end=eyes.add(player.getLook(1).scale(USE_RANGE));
        // A little forgiving around the visible handle, but not through the plinth or a railing.
        AxisAlignedBB box=new AxisAlignedBB(lever.x-.32,lever.y+.14,lever.z-.29,lever.x+.32,lever.y+1.00,lever.z+.29);
        RayTraceResult hit=box.calculateIntercept(eyes,end);
        if(hit==null)return false;
        RayTraceResult wall=player.world.rayTraceBlocks(eyes,hit.hitVec,false,true,false);
        return wall==null || wall.typeOfHit==RayTraceResult.Type.MISS;
    }

    @Nullable static NBTTagCompound selectJaws(EntityStoneWatcher boss,EntityLivingBase t,
                                                 List<? extends EntityLivingBase> people) {
        double y=surface(boss,t.posX,t.posZ,t.posY);
        if(!Double.isFinite(y) || Math.abs(y-t.posY)>.65)return null;
        final Vec3d at=new Vec3d(t.posX,y,t.posZ);
        float forward=(float)Math.toDegrees(Math.atan2(boss.posX-t.posX,t.posZ-boss.posZ));
        for(float angle:new float[]{0,28,-28,55,-55,90}) {
            float yaw=MathHelper.wrapDegrees(forward+angle);
            if(!escapes(boss,people,(x,h,z,margin)->insideLane(x,h,z,at,yaw,margin),5))continue;
            NBTTagCompound n=new NBTTagCompound();
            n.setInteger("Mode",2);
            n.setInteger("JawAt",(int)boss.world.getTotalWorldTime());
            n.setFloat("JawYaw",yaw);
            put(n,"Jaw",at);
            return n;
        }
        return null; // use the ordinary attack instead of placing a no-exit trap at a wall
    }

    static boolean hitByJaws(NBTTagCompound data,EntityPlayer p) {
        return insideLane(p.posX,p.posY,p.posZ,point(data,"Jaw"),data.getFloat("JawYaw"),0);
    }

    private static boolean insideLane(double x,double y,double z,Vec3d center,float yaw,double extra) {
        if(y<center.y-.70 || y>center.y+2.35)return false;
        double a=Math.toRadians(yaw),dx=x-center.x,dz=z-center.z;
        double length=-Math.sin(a)*dx+Math.cos(a)*dz, side=Math.cos(a)*dx+Math.sin(a)*dz;
        return Math.abs(side)<=EntityStoneWatcher.JAWS_HALF_WIDTH+extra
                && Math.abs(length)<=EntityStoneWatcher.JAWS_HALF_LENGTH+extra;
    }

    static Vec3d point(NBTTagCompound data,String name) {
        return new Vec3d(data.getDouble(name+"X"),data.getDouble(name+"Y"),data.getDouble(name+"Z"));
    }
    private static void put(NBTTagCompound data,String name,Vec3d v) {
        data.setDouble(name+"X",v.x);
        data.setDouble(name+"Y",v.y);
        data.setDouble(name+"Z",v.z);
    }

    private interface Area { boolean includes(double x,double y,double z,double margin); }

    /**
     * Seed only patterns with an actual short standing-height exit around every initially threatened
     * player, including players on the lowered soul-sand edge. Check the midpoint as well as end of
     * each walk step to reject railings, walls and thin collisions. New entry/movement is the player's choice.
     */
    private static boolean escapes(EntityStoneWatcher boss,List<? extends EntityLivingBase> people,Area area,int limit) {
        for(EntityLivingBase e:people)
            if(e instanceof EntityPlayer && boss.containsPlayer((EntityPlayer)e)
                    && area.includes(e.posX,e.posY,e.posZ,.14) && !escape(boss,e,area,limit))return false;
        return true;
    }

    private static boolean escape(EntityStoneWatcher boss,EntityLivingBase e,Area area,int limit) {
        int side=2*limit+1;
        double top=surface(boss,e.posX,e.posZ,e.posY);
        if(!Double.isFinite(top))return false;
        boolean[][] seen=new boolean[side][side];
        double[][] height=new double[side][side];
        ArrayDeque<int[]> queue=new ArrayDeque<>();
        queue.add(new int[]{0,0,0});
        seen[limit][limit]=true;
        height[limit][limit]=top;
        while(!queue.isEmpty()) {
            int[] p=queue.remove();
            double x=e.posX+p[0]*STEP,z=e.posZ+p[1]*STEP,y=height[p[0]+limit][p[1]+limit];
            if(!area.includes(x,y,z,.20))return true;
            if(p[2]>=limit)continue;
            for(int[] d:DIR) {
                int i=p[0]+d[0],j=p[1]+d[1],u=i+limit,v=j+limit;
                if(u<0 || v<0 || u>=side || v>=side || seen[u][v])continue;
                double nextX=e.posX+i*STEP,nextZ=e.posZ+j*STEP;
                double nextY=surface(boss,nextX,nextZ,y);
                double between=surface(boss,(x+nextX)*.5,(z+nextZ)*.5,y);
                if(!Double.isFinite(nextY) || !Double.isFinite(between)
                        || Math.abs(nextY-y)>.58 || Math.abs(between-y)>.58)continue;
                seen[u][v]=true;
                height[u][v]=nextY;
                queue.add(new int[]{i,j,p[2]+1});
            }
        }
        return false;
    }

    private static double surface(EntityStoneWatcher boss,double x,double z,double near) {
        World w=boss.world;
        for(int h=MathHelper.floor(near+.52); h>=MathHelper.floor(near-1.55); --h) {
            BlockPos p=new BlockPos(x,h,z);
            if(!w.isBlockLoaded(p))continue;
            IBlockState state=w.getBlockState(p);
            AxisAlignedBB raw=state.getCollisionBoundingBox(w,p);
            if(raw==null || state.getMaterial().isLiquid() || x-p.getX()<raw.minX || x-p.getX()>raw.maxX
                    || z-p.getZ()<raw.minZ || z-p.getZ()>raw.maxZ)continue;
            double y=h+raw.maxY;
            if(y>near+.60 || y<near-1.55 || !EntityStoneWatcher.arenaFloor(boss.arenaId(),x,y,z))continue;
            AxisAlignedBB body=new AxisAlignedBB(x-.285,y+.012,z-.285,x+.285,y+1.805,z+.285);
            if(w.getCollisionBoxes(null,body).isEmpty())return y;
        }
        return Double.NaN;
    }
}
