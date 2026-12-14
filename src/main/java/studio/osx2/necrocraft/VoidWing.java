package studio.osx2.necrocraft;

import java.util.*;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.*;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** All coordinates are in the dungeon frame. The floor is y=0, increasing z leads to the queen. */
final class VoidWing {
    private static final int[] MID={0,26,63,105,148,194,226,259};
    private static final int[] SIDE={7,20,29,31,27,32,9,33};
    private static final int[] DEPTH={0,16,20,21,21,24,7,25};
    private static final int[] HEIGHT={7,14,18,22,16,20,12,26};
    private static final String[] NAME={"","Порог эха","Разорванный акведук","Погребённый лик","Ткацкая бездна","Зал второго шага","Передышка"};
    private static IBlockState art(String id){return VoidRelics.state("v5_"+id);}
    private IBlockState localArt(String id){return VoidRelics.state("v5_"+id,facing);}
    static final IBlockState DARK=art("vault"), FLOOR=art("ground"), TRIM=art("arch"),
        IVORY=art("trim"), LIT=art("lamp"), GOLD=art("gold"), STONE=art("track"),
        GLASS=art("gate"), INK=art("rune");
    final int visualVersion;
    final EnumFacing facing;
    private final BlockPos base;
    int stage;
    NBTTagCompound state;
    // Purely per-viewer feedback. Nothing here is written to the dungeon save.
    private final Map<UUID,Visit> visits=new HashMap<>();
    private static final class Visit {
        int room, best;
        long seen, idle;
        boolean helped;
    }
    private int progress(){
        int aligned=0;
        switch(stage){
        case 1:return state.getInteger("Round")*2+(state.hasKey("Answer")?1:0);
        case 2:
            for(int i=0;i<3;i++)if(state.getInteger("S"+i)==CORRECT[i])aligned++;
            return aligned;
        case 3:
            for(int i=0;i<3;i++)if(state.hasKey("FaceSlide"+i)&&state.getInteger("FaceSlide"+i)==0)aligned++;
            return aligned;
        case 4:return state.getInteger("shelter")*2+(state.hasKey("carrier")?1:0);
        case 5:return state.hasKey("length")?4+(state.hasKey("play")?1:0):state.getInteger("next");
        default:return 0;
        }
    }
    private void guide(EntityPlayerMP p,int room,int step,long now){
        UUID id=p.getUniqueID();
        Visit v=visits.get(id);
        String key="necrocraft.puzzle.void"+room;
        if(v==null || v.room!=room || now-v.seen>600){
            v=new Visit();
            v.room=room;v.best=step;v.seen=now;
            visits.put(id,v);
            BestiaryProgressNetwork.sendTale(p,key+".title",new TextComponentTranslation(key+".short"));
            return;
        }
        // Never count time away, ambient animations, wrong attempts or repeated playback as progress.
        if(step>v.best){v.best=step;v.idle=0;}
        else if(now-v.seen==2)v.idle+=2;
        v.seen=now;
        if(room<=5 && !v.helped && v.idle>=500){
            v.helped=true;
            BestiaryProgressNetwork.sendTale(p,"necrocraft.puzzle.void_help.title",
                new TextComponentTranslation(key+(room==5&&state.hasKey("length")?".replay":".hint")));
        }
    }
    private boolean opened;
    VoidWing(BlockPos entry,EnumFacing facing,NBTTagCompound saved) {
        this.facing=facing;
        visualVersion=saved==null?2:saved.getInteger("VisualVersion");
        base=entry.down().offset(facing,-2);
        stage=saved==null?1:Math.max(1,Math.min(6,saved.getInteger("Stage")));
        state=saved==null?new NBTTagCompound():saved.getCompoundTag("State");
    }
    NBTTagCompound save(){
        NBTTagCompound tag=new NBTTagCompound();
        if(visualVersion>0)tag.setInteger("VisualVersion",visualVersion);
        tag.setInteger("Stage",stage); tag.setTag("State",state.copy()); return tag;
    }
    int mid(){return MID[stage];}
    boolean done(){return stage==6;}
    BlockPos at(int x,int y,int z){return SpiderLairLayout.at(base,facing,x,y,mid()+z);}
    double x(Entity e){return local(e.posX,e.posZ,facing.rotateY());}
    double z(Entity e){return local(e.posX,e.posZ,facing)-mid();}
    private double local(double x,double z,EnumFacing d){
        return (x-base.getX()-.5)*d.getFrontOffsetX()+(z-base.getZ()-.5)*d.getFrontOffsetZ();
    }
    private boolean active(EntityPlayer p){
        return !done() && DungeonParty.online(p) && !p.isSpectator() && Math.abs(x(p))<SIDE[stage]
                && Math.abs(z(p))<DEPTH[stage]+.5 && p.posY>=base.getY()-2 && p.posY<=base.getY()+HEIGHT[stage];
    }
    static void message(EntityPlayerMP p,String text){p.sendStatusMessage(new TextComponentString(text),true);}
    static void set(WorldServer w,BlockPos pos,IBlockState block){
        if(w.isBlockLoaded(pos) && w.getBlockState(pos)!=block) w.setBlockState(pos,block,2);
    }
    boolean use(WorldServer w,EntityPlayerMP p,BlockPos pos){
        if(!active(p))return false;
        if(VoidGuardianEncounter.ready(this))return VoidGuardianEncounter.interact(w,this,p,pos);
        int x=(int)local(pos.getX()+.5,pos.getZ()+.5,facing.rotateY());
        int z=(int)local(pos.getX()+.5,pos.getZ()+.5,facing)-mid();
        int y=pos.getY()-base.getY();
        if(Math.abs(x)>=SIDE[stage] || Math.abs(z)>=DEPTH[stage])return false;
        boolean solved=false;
        if(stage==1) {
            if(!echoUse(w,p,x,y,z))return false;
            solved=state.getInteger("Round")>=3;
        }else if(stage==2) {
            if(x!=6 || y<5 || y>6 || Math.abs(z)>8 || z%8!=0)return false;
            shift(w,p,z/8+1);
        }else if(stage==3)solved=VoidFacePuzzle.use(w,this,p,pos);
        else solved=VoidFinalPuzzles.use(w,this,p,pos);
        if(solved)VoidGuardianEncounter.arm(this);
        return true;
    }
    private void open(WorldServer w,int n){
        int dz=MID[n]+DEPTH[n]-mid();
        for(int i=-2;i<=2;i++)for(int y=1;y<=5;y++){
            BlockPos pos=at(i,y,dz);
            if(w.isBlockLoaded(pos) && (w.getBlockState(pos)==GLASS || (visualVersion<2 && w.getBlockState(pos).getBlock()==Blocks.STAINED_GLASS)))set(w,pos,Blocks.AIR.getDefaultState());
        }
    }
    private void finish(WorldServer w){
        open(w,stage);
        w.playSound(null,at(0,2,DEPTH[stage]),SoundEvents.BLOCK_END_PORTAL_SPAWN,SoundCategory.BLOCKS,.24f,1.35f);
        for(EntityPlayer p:w.playerEntities) if(active(p))message((EntityPlayerMP)p,"§d"+NAME[stage]+" §f• Проход открыт");
        stage++; state=new NBTTagCompound();visits.clear();opened=false;
    }
    boolean tick(WorldServer w,AxisAlignedBB siteBounds){
        if(!opened || w.getTotalWorldTime()%40==0){
            for(int i=1;i<stage;i++)if(w.isBlockLoaded(at(0,1,MID[i]+DEPTH[i]-mid())))open(w,i);
            opened=true;
        }
        long now=w.getTotalWorldTime();
        if(!visits.isEmpty() && now%40==0)visits.values().removeIf(v->now-v.seen>600);
        if(done()){
            for(EntityPlayer p:w.playerEntities){
                double depth=z(p)+mid();
                if(depth<219 || depth>=284 || !DungeonParty.online(p) || p.isSpectator() || !p.isEntityAlive())continue;
                int room=depth<234?6:7;
                if(Math.abs(x(p))<SIDE[room] && p.posY>=base.getY() && p.posY<=base.getY()+HEIGHT[room])
                    guide((EntityPlayerMP)p,room,0,now);
            }
            return false;
        }
        List<EntityPlayerMP> group=new ArrayList<>();
        for(EntityPlayer p:w.playerEntities)if(active(p)){
            EntityPlayerMP mp=(EntityPlayerMP)p;
            group.add(mp);
        }
        NBTTagCompound before=state.copy();
        if(VoidGuardianEncounter.ready(this)){
            if(VoidGuardianEncounter.clearOrTick(w,this,group,siteBounds)){
                finish(w);return true;
            }
            return !before.equals(state);
        }
        if(group.isEmpty())return false;
        boolean solved=false;
        switch(stage){
        case 1: echoTick(w);break;
        case 2: solved=flow(w);break;
        case 3: solved=VoidFacePuzzle.tick(w,this,group);break;
        default: solved=VoidFinalPuzzles.tick(w,this,group);
        }
        if(solved){VoidGuardianEncounter.arm(this);return true;}
        int step=progress();
        for(EntityPlayerMP mp:group)if(mp.isEntityAlive())guide(mp,stage,step,now);
        return !before.equals(state);
    }

    static void build(QueenDungeonBuilder b,boolean extra) {
        b.hall(-7,7,0,9,7,FLOOR);
        b.doorway(-7,7,9,7,-2,2,1,5,TRIM);
        b.sigil(-4,0,6,INK,LIT);
        for(int s:new int[]{-1,1})for(int z:new int[]{2,7}) b.put(s*4,5,z,LIT);
        if(extra){
            b.hall(22,32,0,14,7,FLOOR);
            for(int z:new int[]{0,14})b.box(22,1,z,32,6,z,DARK);
            for(int z=2;z<14;z+=4)for(int x:new int[]{23,27,31})b.put(x,6,z,LIT);
            b.sigil(5,0,5,TRIM,LIT);
        }
        for(int n=1;n<=7;n++){
            int mid=MID[n],side=SIDE[n],front=mid-DEPTH[n],rear=mid+DEPTH[n],h=HEIGHT[n];
            IBlockState trim=n==1?GOLD:n==2?IVORY:n==3?STONE:n==4?INK:n==5?TRIM:IVORY;
            IBlockState wall=n==3?STONE:n==4?DARK:FLOOR;
            b.hall(-side,side,front,rear,h,wall);
            b.doorway(-side,side,front,h,-2,2,1,5,wall);
            if(n==7)b.box(-side,1,rear,side,h-1,rear,wall);
            else b.doorway(-side,side,rear,h,-2,2,1,5,wall);
            for(int z:new int[]{front,rear}){
                if(n==7 && z==rear)continue;
                for(int s:new int[]{-1,1}){
                    b.column(s*3,z,1,6,trim);
                    b.column(s*4,z,1,5,DARK);
                    b.column(s*4,z,2,4,LIT);
                }
                b.box(-3,6,z,3,6,z,trim);
                b.put(0,7,z,LIT);
            }
            if(n<=5)b.box(-2,1,rear,2,5,rear,GLASS);
            for(int s:new int[]{-1,1}){
                for(int z=front+3;z<=rear-3;z+=6){
                    int x=s*(side-1);
                    b.box(x-1,1,z-1,x+1,2,z+1,DARK);
                    b.column(x,z,3,h-2,trim);
                    b.column(x-s,z,4,6,LIT);
                    for(int i=0;i<Math.min(5,h/2);i++)
                        b.column(x-i*s,z,h-5+i,h-1,trim);
                    b.put(x-4*s,h-2,z,LIT);
                    b.put(x-2*s,0,z,LIT);
                }
                for(int x=7;x<side-2;x+=6)for(int z:new int[]{front,rear}){
                    b.column(x*s,z,1,h-1,trim);
                    b.column(x*s,z,3,5,LIT);
                }
            }
            for(int x=-side+4;x<side-2;x+=6)for(int z=front+3;z<=rear-3;z+=6)
                b.put(x,0,z,LIT);
            // Suspended, stepped coronas; keep the lowest working height free.
            int r=n==6?4:Math.min(12,side/2);
            for(int i=0;i<360;i+=2){
                double a=Math.toRadians(i);
                int x=(int)Math.round(r*Math.sin(a)),z=(int)Math.round(r*Math.cos(a));
                b.put(x,h-2,mid+z,i%30==0?LIT:trim);
                if(i%45==0)b.column(x,mid+z,h-2,h,IVORY);
            }
            if(n==1)buildEcho(b,mid);
            if(n==2)buildChannels(b,mid);
            if(n==3)VoidFacePuzzle.build(b,mid);
            if(n==4 || n==5)VoidFinalPuzzles.build(b,n,mid);
            if(n==6)b.sigil(0,0,mid,TRIM,LIT);
            if(n==7){
                for(int x:new int[]{-16,16})for(int z:new int[]{-12,12}){
                    b.box(x-4,0,mid+z-4,x+4,0,mid+z+4,IVORY);
                    b.box(x-3,0,mid+z-3,x+3,0,mid+z+3,DARK);
                    b.sigil(x,0,mid+z,INK,LIT);
                }
                for(int r2:new int[]{6,10,20})for(int i=0;i<360;i++){
                    int x=(int)Math.round(r2*Math.sin(Math.toRadians(i))),z=(int)Math.round(r2*Math.cos(Math.toRadians(i)));
                    b.put(x,0,mid+z,i%15==0?LIT:TRIM);
                }
                b.sigil(0,0,mid,TRIM,INK);
                for(int i=0;i<10;i++)for(int s:new int[]{-1,1}){
                    b.column(s*(10-i),rear-1,3+i,5+i,TRIM);
                    b.column(s*(10-i),rear-1,17-i,19-i,TRIM);
                }
                b.column(0,rear-1,8,14,LIT);
            }
        }
    }
    private static final int[] BX={-10,0,10}, BZ={4,9,4};
    private static void buildEcho(QueenDungeonBuilder b,int mid){
        for(int i=0;i<3;i++){
            int x=BX[i],z=mid+BZ[i];
            b.box(x-4,0,z-4,x+4,0,z+4,INK);
            for(int s:new int[]{-1,1}){
                b.column(x+s*3,z,1,7,VoidRelics.state("v5_archpost",b.voidFacing()));
                b.column(x+s*2,z,7,8,GOLD);
            }
            b.box(x-2,8,z,x+2,8,z,GOLD);
            b.column(x,z,6,7,VoidRelics.state("v5_chain",b.voidFacing()));
            for(int dx=0;dx<3;dx++)for(int dy=0;dy<3;dy++)for(int dz=0;dz<3;dz++){
                String key="v5_bell"+dx+dy+dz;
                if(VoidRelics.has(key))b.put(x+1-dx,3+dy,z+dz-1,VoidRelics.state(key,b.voidFacing()));
            }
            b.put(x,2,z,art("clapper0"));
            for(int k=0;k<8;k++)b.put(x,0,z-4-k,k%3==0?LIT:TRIM);
        }
        b.sigil(0,0,mid-5,IVORY,LIT);
        b.put(0,1,mid-5,art("forkbase"));
        b.put(0,2,mid-5,VoidRelics.state("v5_forkjoint",b.voidFacing()));
        for(int s:new int[]{-1,1}){
            b.put(s,2,mid-5,VoidRelics.state(s<0?"v5_forkelbow0":"v5_forkelbow1",b.voidFacing()));
            b.column(s,mid-5,3,4,VoidRelics.state("v5_tine",b.voidFacing()));
            b.put(s,5,mid-5,art("tip"));
        }
    }
    private void startEcho(WorldServer w){
        if(!state.hasKey("Answer"))state.setInteger("Answer",w.rand.nextInt(3));
        state.setLong("Ringing",w.getTotalWorldTime());
        state.setInteger("Radius",0);
        for(int i=0;i<3;i++)ring(w,i,-1);
        w.playSound(null,at(0,2,-5),SoundEvents.BLOCK_NOTE_HARP,SoundCategory.BLOCKS,1,.75f);
    }
    private boolean echoUse(WorldServer w,EntityPlayerMP p,int x,int y,int z){
        if(z==-5 && Math.abs(x)<=1 && y>=1 && y<=5){
            startEcho(w);
            message(p,"§dСлушай эхо §f• "+(1+state.getInteger("Round"))+"/3");
            return true;
        }
        for(int i=0;i<3;i++)if(Math.abs(x-BX[i])<=2 && Math.abs(z-BZ[i])<=1 && y>=1 && y<=5){
            if(!state.hasKey("Answer")){message(p,"§eСначала коснись камертона.");return true;}
            if(state.getInteger("Answer")==i){
                int n=state.getInteger("Round")+1;
                state.setInteger("Round",n);
                set(w,at(n-2,0,-8),art("mark"));
                message(p,"§aВерно! §f"+n+"/3");
                if(n>=3){for(int j=0;j<3;j++)ring(w,j,-1);return true;}
                state.setInteger("Answer",(i+1+w.rand.nextInt(2))%3);
            }else message(p,"§eМимо. Посмотри, какая волна возвращается.");
            startEcho(w);return true;
        }
        return false;
    }
    private void ring(WorldServer w,int i,int radius){
        for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
            int d=(int)Math.round(Math.sqrt(dx*dx+dz*dz));
            if(d<=4 && d>0)set(w,at(BX[i]+dx,0,BZ[i]+dz),d==radius?art("ring"):INK);
        }
    }
    private void echoTick(WorldServer w){
        if(!state.hasKey("Ringing"))return;
        int age=(int)Math.floorMod(w.getTotalWorldTime()-state.getLong("Ringing"),80L);
        int frame=age/4;
        if(state.getInteger("Radius")==frame+1)return;
        state.setInteger("Radius",frame+1);
        for(int i=0;i<3;i++){
            int local=frame-i*2;
            boolean right=i==state.getInteger("Answer");
            int radius=local>=0 && local<4?local+1:right && local>=6 && local<10?10-local:-1;
            ring(w,i,radius);
            set(w,at(BX[i],2,BZ[i]),radius>0?art("clapper1"):art("clapper0"));
            if(local==0 || right && local==6)
                w.playSound(null,at(BX[i],2,BZ[i]),SoundEvents.BLOCK_NOTE_BELL,SoundCategory.BLOCKS,1.3f,.6f+.25f*i);
        }
    }

    private static final int[] CORRECT={1,2,1};
    // A single, ephemeral block event per moving section. Rejoining clients
    // see the authoritative final layout, never a saved half-moved structure.
    void slide(WorldServer w,BlockPos origin,int kind,int delta) {
        w.addBlockEvent(origin,w.getBlockState(origin).getBlock(),kind,
            facing.getHorizontalIndex()*64 + 32 + delta);
    }
    private static void buildChannels(QueenDungeonBuilder b,int mid){
        b.box(-24,0,mid-14,24,0,mid+14,DARK);
        for(int i=-24;i<=24;i+=3)for(int z=-14;z<=14;z+=4)b.put(i,0,mid+z,art("jade"));
        // Floor-level spillway for the Water Strider; valves still operate the raised aqueduct.
        for(int x=-11;x<=-9;x++)for(int z=-10;z<=10;z++)
            b.put(x,0,mid+z,art((x==-10 && z%4==0)?"jade":"track"));
        for(int x:new int[]{-12,-8})for(int z=-10;z<=10;z+=2)b.put(x,0,mid+z,art("jade"));
        for(int i=0;i<5;i++){
            int z=mid-19+i;
            b.box(5,1,z,10,i+1,z,IVORY);
            b.box(5,1,mid+19-i,10,i+1,mid+19-i,IVORY);
            b.put(8,i+1,z,TRIM);b.put(8,i+1,mid+19-i,TRIM);
        }
        b.box(5,5,mid-14,10,5,mid+14,IVORY);
        for(int z=-14;z<=14;z++){
            b.put(10,6,mid+z,VoidRelics.state("v5_rail",b.voidFacing()));
            b.put(5,6,mid+z,VoidRelics.state("v5_rail",b.voidFacing()));
            if(z%3==0)b.put(8,5,mid+z,LIT);
        }
        for(int n=0;n<3;n++){
            int z=mid-8+8*n;
            b.column(6,z,5,6,GOLD);
            b.put(6,6,z,VoidRelics.state("v5_valve0",b.voidFacing().rotateYCCW()));
            b.box(-6,2,z,4,2,z,STONE);
            for(int x:new int[]{-3-CORRECT[n],1-CORRECT[n]}){
                b.box(x-1,3,z-3,x+1,3,z+3,art("bed"));
                for(int side:new int[]{-1,1})b.box(x+side,4,z-3,x+side,4,z+3,VoidRelics.state("v5_rim",b.voidFacing()));
                b.column(x,z,1,2,art("pipe"));
            }
            for(int x:new int[]{-3,1})b.put(x,3,z+4,TRIM);
        }
        b.box(-5,1,mid-15,-1,7,mid-13,DARK);
        b.box(-4,7,mid-15,-2,7,mid-13,LIT);
        b.column(-3,mid-12,1,7,art("spill"));
        b.put(-3,6,mid-13,VoidRelics.state("v5_spout",b.voidFacing().getOpposite()));
        b.box(-2,1,mid+13,4,3,mid+15,TRIM);
        b.box(-1,3,mid+13,3,3,mid+14,art("bowl"));
        for(int x:new int[]{-15,16})for(int z:new int[]{-12,0,12}){
            b.box(x-2,0,mid+z-2,x+2,2,mid+z+2,TRIM);
            b.column(x,mid+z,3,15,DARK);
            b.column(x,mid+z,5,12,LIT);
            for(int y=3;y<=15;y+=4)b.box(x-1,y,mid+z-1,x+1,y,mid+z+1,INK);
        }
    }
    private void shift(WorldServer w,EntityPlayerMP p,int i){
        int next=(state.getInteger("S"+i)+1)%3;
        int delta=next-state.getInteger("S"+i);
        state.setInteger("S"+i,next);
        state.setInteger("Flow",Math.min(state.getInteger("Flow"),8*i));
        state.removeTag("Drawn");
        flow(w);
        slide(w,at(6,5,i*8-8),191,delta);
        w.playSound(null,at(6,6,i*8-8),SoundEvents.BLOCK_PISTON_EXTEND,SoundCategory.BLOCKS,.5f,.85f);
        message(p,"§dКанал "+(i+1)+" §7• §f"+(next==0?"лево":next==1?"центр":"право"));
    }
    private boolean flow(WorldServer w){
        IBlockState WATER=localArt("stream");
        int limit=25;
        for(int n=0;n<3;n++)if(state.getInteger("S"+n)!=CORRECT[n]){limit=n*8;break;}
        int f=Math.min(state.getInteger("Flow")+1,limit);
        boolean rebuild=!state.hasKey("Drawn");
        if(state.hasKey("Drawn") && state.getInteger("Flow")==f)return f==25;
        state.setInteger("Flow",f);
        state.setBoolean("Drawn",true);
        // The channel is static between clicks. Advance just the leading edge.
        if(!rebuild){
            if(f<=24){
                int z=f-12;
                if(z==0)for(int x=-3;x<=1;x++)set(w,at(x,4,z),WATER);
                else set(w,at(z<0?-3:1,4,z),WATER);
            }else for(int x=-1;x<=3;x++)for(int z=13;z<=14;z++)set(w,at(x,4,z),WATER);
            if(f==limit && limit<25){
                int x=limit<16?-3:1;
                for(int y=1;y<=3;y++)set(w,at(x,y,limit-12),art("spill"));
                set(w,at(x,0,limit-12),LIT);
            }
            return f==25;
        }
        IBlockState air=Blocks.AIR.getDefaultState();
        for(int n=0;n<3;n++){
            int k=state.getInteger("S"+n),a=k-CORRECT[n],z0=-8+8*n;
            set(w,at(6,6,z0),VoidRelics.state(a==0?"v5_valve1":"v5_valve0",facing.rotateYCCW()));
            for(int j=-3;j<=3;j++){
                int z=z0+j;
                int left=-3+a,right=1+a;
                int lane=n==0 || n==1 && j<0?left:right;
                for(int x=-6;x<=3;x++){
                    boolean bed=Math.abs(x-left)<=1 || Math.abs(x-right)<=1 || n==1 && j==0 && x>=left && x<=right;
                    boolean path=x==lane || n==1 && j==0 && x>=left && x<=right;
                    boolean rim=bed && !path && x!=left && x!=right;
                    set(w,at(x,3,z),bed?art("bed"):air);
                    set(w,at(x,4,z),path && f>=z+12?WATER:rim?localArt("rim"):air);
                }
            }
            int feed=n<2?-3:1;
            if(n!=0)set(w,at(feed,4,z0-4),f>=n*8?WATER:air);
            for(int y=1;y<=3;y++)set(w,at(feed,y,z0-4),limit==8*n && f==limit?art("spill"):y==3?localArt("feed"):air);
            set(w,at(feed,0,z0-4),limit==8*n && f==limit?LIT:DARK);
        }
        for(int x=-1;x<=3;x++)for(int z=13;z<=14;z++)set(w,at(x,4,z),f==25?WATER:air);
        set(w,at(1,4,12),f>=24?WATER:air);
        return f==25;
    }
}

