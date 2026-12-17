package studio.osx2.necrocraft;

import java.util.List;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

final class SpireRecordedEcho {
    private static final int TICKS=120;
    private static final String KEY="necrocraft.spire.echo.";
    private static final String MODE="EchoMode", ROUTE="EchoRoute", CURSOR="EchoCursor";
    static boolean interact(WorldServer w, BlockPos center, NBTTagCompound s, EntityPlayer p, BlockPos pos, EnumHand hand) {
        if (!pos.equals(center.add(0,0,9))) return false;
        if(hand!=EnumHand.MAIN_HAND) return true;
        if(s.getBoolean("EchoDone")) return true;
        if(s.getTagList(ROUTE,11).tagCount()==TICKS && !p.isSneaking()) {
            say(p,"ready");
            return true;
        }
        clearGhost(w,center);
        s.setUniqueId("EchoOwner",p.getUniqueID());
        s.setTag(ROUTE,new NBTTagList());
        s.setInteger(MODE,1);
        s.setInteger(CURSOR,0);
        say(p,"record");
        return true;
    }

    static boolean tick(WorldServer w, BlockPos center, NBTTagCompound s, List<EntityPlayer> members) {
        if(s.getBoolean("EchoDone") && s.getInteger(MODE)!=4) return false;
        BlockPos first=center.add(-8,0,-6), second=center.add(8,0,-6);
        EntityPlayer owner=null;
        UUID id=s.hasUniqueId("EchoOwner") ? s.getUniqueId("EchoOwner") : null;
        boolean liveFirst=false, liveSecond=false;
        for(EntityPlayer p:members) {
            if(p.isSpectator() || !p.isEntityAlive() || !inside(p,center)) continue;
            if(p.getUniqueID().equals(id)) owner=p;
            liveFirst |= on(p,first);
            liveSecond |= on(p,second);
        }
        int mode=s.getInteger(MODE);
        NBTTagList route=s.getTagList(ROUTE,11);
        if(mode==1 || mode==2) {
            if(owner==null) {
                if(mode==2) {s.setTag(ROUTE,new NBTTagList());s.setInteger(MODE,1);}
            } else if(mode==2 || on(owner,first.south(4))) {
                if(mode==1) say(owner,"start");
                s.setInteger(MODE,2);
                route.appendTag(new NBTTagIntArray(new int[] {
                    q(owner.posX-center.getX()),q(owner.posY-center.getY()),q(owner.posZ-center.getZ()),
                    q(owner.rotationYaw),q(owner.rotationPitch), owner.isSneaking()?1:0
                }));
                s.setTag(ROUTE,route);
                if(route.tagCount()==TICKS) {s.setInteger(MODE,3); say(owner,"ready");}
            }
        }
        boolean echoFirst=false, solved=false;
        mode=s.getInteger(MODE);
        if(mode==3 && liveSecond && !s.getBoolean("EchoLatch")) {
            s.setInteger(MODE,4);
            s.setInteger(CURSOR,0);
            s.setBoolean("EchoLatch",true);
            mode=4;
        }
        if(!liveSecond && s.getBoolean("EchoLatch")) s.setBoolean("EchoLatch",false);
        if(mode==4) {
            if(members.isEmpty()) { clearGhost(w,center); return false; }
            int i=s.getInteger(CURSOR);
            if(i>=0 && i<route.tagCount()) {
                int[] a=((NBTTagIntArray)route.get(i)).getIntArray();
                if(a.length>=6) {
                    double x=center.getX()+a[0]/1024d,y=center.getY()+a[1]/1024d,z=center.getZ()+a[2]/1024d;
                    SpireProjection g=ghost(w,center);
                    if(g==null) {
                        g=new SpireProjection(w);g.home(center);
                        g.frame(x,y,z,a[3]/1024f,a[4]/1024f,a[5]!=0);
                        w.spawnEntity(g);
                    } else g.frame(x,y,z,a[3]/1024f,a[4]/1024f,a[5]!=0);
                    echoFirst=on(x,y,z,first);
                    solved=echoFirst && liveSecond && !s.getBoolean("EchoDone");
                }
            }
            s.setInteger(CURSOR,i+1);
            if(solved) {s.setBoolean("EchoDone",true); for(EntityPlayer p:members) say(p,"done");}
            if(i+1>=TICKS) {
                clearGhost(w,center);s.setInteger(MODE,3);s.setInteger(CURSOR,0);
                if(!s.getBoolean("EchoDone")) {
                    int n=s.getInteger("EchoFails")+1;
                    s.setInteger("EchoFails",n);
                    for(EntityPlayer p:members) say(p,n>=2?"hint":"failed");
                }
            }
        }
        plate(w,first,liveFirst||echoFirst||s.getBoolean("EchoDone"));
        plate(w,second,liveSecond||s.getBoolean("EchoDone"));
        return solved;
    }
    private static int q(double v) {return (int)Math.round(v*1024);}
    private static boolean inside(EntityPlayer p,BlockPos c) {
        return Math.abs(p.posX-c.getX()-.5)<14 && Math.abs(p.posZ-c.getZ()-.5)<14 && p.posY>=c.getY()-.35 && p.posY<c.getY()+7;
    }
    private static boolean on(EntityPlayer p,BlockPos b) {return on(p.posX,p.posY,p.posZ,b);}
    private static boolean on(double x,double y,double z,BlockPos b) {
        return Math.abs(x-b.getX()-.5)<.46 && Math.abs(z-b.getZ()-.5)<.46 && y>=b.getY()-.1 && y<b.getY()+.45;
    }
    private static SpireProjection ghost(WorldServer w,BlockPos c) {
        List<SpireProjection> list=w.getEntitiesWithinAABB(SpireProjection.class,new AxisAlignedBB(c).grow(16,8,16), g->!g.isDead&&g.belongs(c));
        return list.isEmpty()?null:list.get(0);
    }
    private static void clearGhost(WorldServer w,BlockPos c) {
        SpireProjection g=ghost(w,c); if(g!=null) g.setDead();
    }
    private static void say(EntityPlayer p,String s) {p.sendStatusMessage(new TextComponentTranslation(KEY+s),true);}
    private static void plate(WorldServer w,BlockPos p,boolean on) {
        if(w.getBlockState(p).getBlock()!=ModBlocks.SPIRE_PROP) return;
        net.minecraft.block.state.IBlockState target=ModBlocks.SPIRE_PROP.state(on?11:10);
        if(w.getBlockState(p)!=target) w.setBlockState(p,target,2);
    }
}
