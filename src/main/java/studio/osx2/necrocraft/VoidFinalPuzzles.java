package studio.osx2.necrocraft;

import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

/** All transient puzzle data belongs to this wing instance, never to the world or player. */
final class VoidFinalPuzzles {
    private static final IBlockState DARK=Blocks.OBSIDIAN.getDefaultState(),
        TRIM=Blocks.PURPUR_BLOCK.getDefaultState(), RIB=Blocks.PURPUR_PILLAR.getDefaultState(),
        AIR=Blocks.AIR.getDefaultState();
    private static IBlockState relic(String id){return VoidRelics.state("weave_"+id);}
    private static final int[] SX={0,-7,7,-7,0};
    private static int depth(int i){return -16+8*i;}

    static void build(QueenDungeonBuilder b,int stage,int mid){
        if(stage==4) weave(b,mid);
        if(stage==5) echo(b,mid);
    }
    private static void weave(QueenDungeonBuilder b,int m){
        // Black mirror with a continuous zigzag of inlaid silk.
        b.box(-22,0,m-18,22,0,m+18,DARK);
        for(int i=1;i<=4;i++){
            for(int t=0;t<=32;t++){
                int x=Math.round(SX[i-1]+(SX[i]-SX[i-1])*t/32f);
                int z=m+depth(i-1)+Math.round(t*.25f);
                b.box(x-1,0,z,x+1,0,z,relic("lane"));
            }
        }
        for(int i=0;i<=4;i++){
            int x=SX[i],z=m+depth(i);
            for(int a=-3;a<=3;a++)for(int d=-3;d<=3;d++){
                int r=a*a+d*d;
                if(r<=10)b.put(x+a,0,z+d,relic(r>=8?"shield":r==0?"pad_live":"lane"));
            }
            if(i==0||i==4){
                b.put(x,1,z,relic(i==0?"spark":"socket"));
                for(int sign:new int[]{-1,1}){
                    b.column(x+sign*3,z,1,4,relic("coil"));
                    b.put(x+sign*3,5,z,relic("crown"));
                }
            }else{
                // Wave travels from the left. Three shielding walls with luminous crowns.
                b.box(x-3,1,z-2,x-3,3,z+2,VoidRelics.state("weave_aegis",b.voidFacing()));
                b.box(x-3,4,z-2,x-3,4,z+2,relic("coil"));
                for(int d=-2;d<=2;d+=2){
                    b.column(x-3,z+d,4,5-Math.abs(d)/2,relic("shield"));
                    b.put(x-3,6-Math.abs(d)/2,z+d,VoidRelics.state("weave_crown",b.voidFacing()));
                }
            }
        }
        for(int z=-16;z<=16;z+=4)for(int side:new int[]{-1,1}){
            int x=side*20;
            b.column(x,m+z,1,10,DARK);
            b.column(x,m+z,3,7,relic("coil"));
            b.put(x,9,m+z,relic("crown"));
            for(int k=1;k<=5;k++){
                b.put(side*(20-k),10+k/2,m+z,TRIM);
                b.put(side*(20-k),9+k/2,m+z,relic("coil"));
            }
            b.put(side*15,10,m+z,relic("flash"));
        }
    }

    private static void echo(QueenDungeonBuilder b,int m){
        b.box(-24,0,m-19,24,0,m+19,DARK);
        for(int side:new int[]{-1,1}){
            for(int k=1;k<=3;k++)
                b.box(-9,1,m+side*(21-k),9,k,m+side*(21-k),TRIM);
            b.box(-10,1,m+side*17,10,3,m+side*17,RIB);
            b.box(-10,3,m+(side<0?-18:15),10,3,m+(side<0?-15:18),TRIM);
            b.box(-10,3,m+side*15,10,3,m+side*15,relic("shield"));
        }
        b.box(-8,3,m-14,-4,3,m+12,relic("lane"));
        b.box(-9,4,m-14,-9,4,m+12,RIB);
        b.box(-8,4,m+13,-4,6,m+13,relic("shield"));
        b.box(-3,3,m-14,-3,3,m+12,relic("shield"));
        for(int i=0;i<3;i++){
            int z=m-10+10*i;
            b.box(-7,3,z-1,-5,3,z+1,relic("shield"));
            b.put(-6,3,z,relic("plate"));
            b.box(4,0,z-3,8,0,z+3,relic("lane"));
            for(int s:new int[]{-1,1}){
                b.column(s*13,z,1,13,RIB);
                for(int k=0;k<8;k++){
                    b.put(s*(13-k),13+k/2,z,relic("shield"));
                    b.put(s*(13-k),14+k/2,z,relic("lane"));
                }
                b.column(s*6,z,13-i,16,relic("coil"));
                b.put(s*6,12-i,z,relic("flash"));
                for(int n=-i;n<=i;n+=2){
                    b.put(s*12,6,z+n,relic("flash"));
                    b.put(s*12,7,z+n,relic("coil"));
                }
            }
        }
        for(int gap:new int[]{-5,5}){
            b.box(4,3,m+gap-1,8,3,m+gap+1,relic("shield"));
            b.put(6,3,m+gap,relic("pad_live"));
            b.column(6,m+gap,1,2,RIB);
        }
        b.put(9,4,m-16,relic("prism"));
        b.put(9,3,m-16,relic("pad_live"));
        b.put(-9,4,m-16,relic("socket"));
    }

    private static void set(WorldServer w,BlockPos pos,IBlockState state){
        if(w.getBlockState(pos)!=state)w.setBlockState(pos,state,2);
    }
    private static String id(EntityPlayerMP p){return p.getUniqueID().toString();}
    private static void hint(EntityPlayerMP p,String msg){p.sendStatusMessage(new TextComponentString(msg),true);}
    private static void warp(EntityPlayerMP p,BlockPos pos){
        p.fallDistance=0;
        p.setPositionAndUpdate(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
    }
    private static boolean near(VoidWing v,EntityPlayerMP p,int i){
        double x=v.x(p)-SX[i],z=v.z(p)-depth(i);
        return x*x+z*z<=10.5 && p.posY<v.at(0,4,0).getY();
    }

    static boolean use(WorldServer w,VoidWing v,EntityPlayerMP p,BlockPos pos){
        NBTTagCompound n=v.state;
        if(v.stage==4){
            int i=n.getInteger("shelter");
            if(i<0||i>3)return false;
            BlockPos source=v.at(SX[i],i==0?1:0,depth(i));
            if(pos.equals(source)&&near(v,p,i)){
                String old=n.getString("carrier");
                EntityPlayerMP owner=null;
                for(EntityPlayerMP other:w.getMinecraftServer().getPlayerList().getPlayers())
                    if(id(other).equals(old)&&other.world==w&&other.isEntityAlive())owner=other;
                if(owner!=null&&!near(v,owner,i))return false;
                n.setString("carrier",id(p));
                set(w,source,relic(i==0?"socket":"pad"));
                hint(p,"§f✦ Искра у тебя. Укрытия: "+i+"/3");
            }
        }else if(v.stage==5){
            if(pos.equals(v.at(9,4,-16))){
                if(n.getInteger("length")==0)hint(p,"Сначала пройди по трём белым плитам слева");
                else if(!n.hasKey("play")){
                    n.setInteger("play",-10);
                    hint(p,"§bЭхо через секунду. Иди по правому мосту");
                }
            }else if(pos.equals(v.at(-9,4,-16))&&!n.hasKey("play")){
                n.removeTag("rec"); n.removeTag("length");
                hint(p,"§fНовая запись начнётся на первой плите");
            }
        }
        return false;
    }

    static boolean tick(WorldServer w,VoidWing v,List<EntityPlayerMP> players){
        return v.stage==4?carry(w,v,players):v.stage==5&&replay(w,v,players);
    }
    private static void crest(WorldServer w,VoidWing v,int x,boolean on){
        // Mirror the overhead thread in the floor without erasing any of the route.
        for(int z=-18;z<=18;z+=2){
            set(w,v.at(x,7,z),on?VoidRelics.state("weave_crest",v.facing):AIR);
            BlockPos tile=v.at(x,0,z);
            if(w.getBlockState(tile)==(on?DARK:relic("spine")))set(w,tile,on?relic("spine"):DARK);
        }
    }
    private static void flash(WorldServer w,VoidWing v,boolean on){
        for(int z=-16;z<=16;z+=4)for(int side:new int[]{-1,1})
            set(w,v.at(side*20,5,z),relic(on?"flash":"coil"));
    }
    private static boolean carry(WorldServer w,VoidWing v,List<EntityPlayerMP> players){
        NBTTagCompound n=v.state;
        int i=n.getInteger("shelter"), t=n.getInteger("pulse");
        if(i<0||i>3)return false;
        EntityPlayerMP owner=null;
        for(EntityPlayerMP p:players)if(id(p).equals(n.getString("carrier")))owner=p;
        if(owner==null){
            n.removeTag("carrier");
            set(w,v.at(SX[i],i==0?1:0,depth(i)),relic(i==0?"spark":"pad_live"));
        }else if(near(v,owner,i+1)){
            i++;
            n.setInteger("shelter",i);
            if(i==4){
                if(t>58)crest(w,v,-19+(t-59)*2,false);
                if(t>=48&&t<=56)flash(w,v,false);
                set(w,v.at(0,1,16),relic("spark"));
                return true;
            }
            set(w,v.at(SX[i],0,depth(i)),relic("pad"));
            hint(owner,"§f✦ Укрытие "+i+"/3. ПКМ по центру для передачи");
        }
        // 4.8 s of calm, two half-second flashes, 2 s travelling crest.
        n.setInteger("pulse",(t+1)%78);
        if(t==48||t==53||t==51||t==56){
            boolean flash=t==48||t==53;
            flash(w,v,flash);
            if(flash)for(EntityPlayerMP p:players)hint(p,"§d⚠ Волна! За белую стену");
        }
        if(t>=58){
            int x=-19+(t-58)*2;
            if(t>58)crest(w,v,x-2,false);
            if(t<77)crest(w,v,x,true);
            if(owner!=null&&t<77&&Math.abs(v.x(owner)-x)<=1.65){
                boolean safe=false;
                for(int s=0;s<4;s++)if(near(v,owner,s))safe=true;
                if(!safe){
                    n.removeTag("carrier");
                    set(w,v.at(SX[i],i==0?1:0,depth(i)),relic(i==0?"spark":"pad_live"));
                    warp(owner,v.at(SX[i],1,depth(i)-1));
                    hint(owner,"§dИскра погасла. Забери её снова: ПКМ по свету");
                }
            }
        }else if(owner!=null&&t%15==0)hint(owner,"§f✦ Искра • "+i+"/3");
        return false;
    }

    private static int plate(VoidWing v, EntityPlayerMP p){
        if(Math.abs(v.x(p)+6)>1.5||Math.abs(p.posY-v.at(0,4,0).getY())>.2)return -1;
        for(int i=0;i<3;i++)if(Math.abs(v.z(p)+10-10*i)<1.5)return i;
        return -1;
    }
    private static void ghost(WorldServer w,VoidWing v,int z){
        int old=v.state.hasKey("ghost")?v.state.getInteger("ghost"):99;
        if(old==z)return;
        if(Math.abs(old)<=14){
            set(w,v.at(-3,4,old),AIR); set(w,v.at(-3,5,old),AIR);
        }
        if(Math.abs(z)<=14){
            set(w,v.at(-3,4,z),VoidRelics.state("weave_spirit",v.facing));set(w,v.at(-3,5,z),VoidRelics.state("weave_veil",v.facing));
        }
        if(Math.abs(old)<=14 && Math.abs(z)<=14)v.slide(w,v.at(-3,4,z),195,z-old);
        v.state.setInteger("ghost",z);
    }
    private static void bridge(WorldServer w,VoidWing v,int mask){
        int diff=v.state.getInteger("bridge")^mask;
        for(int i=0;i<3;i++){
            int bit=1<<i;
            if((diff&bit)==0)continue;
            boolean up=(mask&bit)!=0;
            int center=-10+10*i;
            for(int z=center-4;z<=center+4;z++){
                if(Math.abs(Math.abs(z)-5)<=1)continue;
                for(int x=4;x<=8;x++)set(w,v.at(x,3,z),!up?AIR:x==6?VoidRelics.state("weave_spine",v.facing):relic("bridge"));
            }
            set(w,v.at(-6,3,center),relic(up?"plate_live":"plate"));
        }
        v.state.setInteger("bridge",mask);
    }
    // One byte per 100 ms: high bits = pressed plate, low bits = depth. Max 30 s.
    private static boolean replay(WorldServer w,VoidWing v,List<EntityPlayerMP> players){
        NBTTagCompound n=v.state;
        int mask=0;
        EntityPlayerMP recorder=null;
        for(EntityPlayerMP p:players){
            int a=plate(v,p);
            if(a>=0)mask|=1<<a;
            if(a==0&&!n.hasKey("rec")&&!n.hasKey("length")){
                n.setString("rec",id(p));n.setInteger("index",0);n.setInteger("next",0);
                n.setByteArray("track",new byte[300]);
                hint(p,"§fЗапись: стой на каждой плите 2–3 секунды");
            }
            if(id(p).equals(n.getString("rec")))recorder=p;
        }
        if(recorder==null)n.removeTag("rec");
        else{
            int a=plate(v,recorder),k=n.getInteger("index"),next=n.getInteger("next");
            byte[] track=n.getByteArray("track");
            if(k>=track.length||k<0||Math.abs(v.x(recorder)+6)>4){
                n.removeTag("rec");hint(recorder,"Запись прервана. Вернись на первую плиту");
            }else{
                int z=Math.min(14,Math.max(-14,(int)Math.round(v.z(recorder))));
                track[k]=(byte)((a+1)*32+z+14);
                n.setByteArray("track",track);
                n.setInteger("index",k+1);
                if(a==next)n.setInteger("next",++next);
                if(next==3&&(a!=2||k==track.length-1)){
                    n.setInteger("length",k+1);n.removeTag("rec");
                    hint(recorder,"§bЭхо записано. ПКМ по фиолетовому кристаллу у начала моста");
                }
            }
        }
        if(n.hasKey("play")){
            int k=n.getInteger("play");
            byte[] track=n.getByteArray("track");
            if(k>=n.getInteger("length")||k>=track.length){
                n.removeTag("play");ghost(w,v,99);
            }else{
                if(k>=0){
                    int sample=track[k]&127,a=(sample>>5)-1;
                    ghost(w,v,(sample&31)-14);
                    if(a>=0)mask|=1<<a;
                }
                n.setInteger("play",k+1);
            }
        }
        int active=0;
        for(int i=0;i<3;i++){
            // Grace lets the runner step onto the fixed landing while the echo walks.
            String key="hold"+i;
            int hold=(mask&(1<<i))!=0?12:Math.max(0,n.getInteger(key)-1);
            n.setInteger(key,hold);
            if(hold>0)active|=1<<i;
        }
        bridge(w,v,active);
        int y=v.at(0,4,0).getY();
        for(EntityPlayerMP p:players){
            double x=v.x(p),z=v.z(p);
            if(z>-14.5&&p.posY<y-.5){
                warp(p,v.at(6,4,-16));hint(p,"§bПКМ по кристаллу: повторить эхо");continue;
            }
            if(Math.abs(x-6)<=2.65&&z>=14.5&&p.posY>=y-.1&&(active&4)!=0){
                ghost(w,v,99);bridge(w,v,7);return true;
            }
        }
        return false;
    }
}


