package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import static studio.osx2.necrocraft.SpireLayout.*;

/** Version-six puzzle state. Nothing here runs on existing saved tower addresses. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class NecromancerSpire {
    private static final String P="necrocraft.spire.";
    private static final int ALL_SOLVED=(1<<BOSS)-1;
    private static final int[] DX={0,1,0,-1}, DZ={-1,0,1,0};
    private static final EnumFacing[] COMPASS={EnumFacing.NORTH,EnumFacing.EAST,EnumFacing.SOUTH,EnumFacing.WEST};
    private static final int TAG_LIMIT=96;
    private NecromancerSpire(){}

    static boolean within(NecromancerTower.Tower t,BlockPos p) {
        return Math.abs(t.base.getX()-p.getX())<=RANGE && Math.abs(t.base.getZ()-p.getZ())<=RANGE;
    }
    static boolean cleared(NecromancerTower.Tower t,int f){return (t.spire.getInteger("Solved")&(1<<f))!=0;}
    static boolean accessible(NecromancerTower.Tower t,int f){return f==0|| (t.spire.getInteger("Solved")&((1<<f)-1))==((1<<f)-1);}
    static NBTTagCompound page(NecromancerTower.Tower t,int f) {
        String key="Floor"+f;
        if(!t.spire.hasKey(key,10))t.spire.setTag(key,new NBTTagCompound());
        return t.spire.getCompoundTag(key);
    }
    private static void reply(EntityPlayer p,String key,Object... values){p.sendStatusMessage(new TextComponentTranslation(P+key,values),true);}

    private static int deckFloor(NecromancerTower.Tower t,EntityPlayer player){
        if(!within(t,player.getPosition())||player.posY<t.base.getY()-.5||player.posY>t.base.getY()+t.lastLayer()+1)return -1;
        return floor(player.posY-t.base.getY());
    }

    static void update(WorldServer w,NecromancerTower data,NecromancerTower.Tower t) {
        long now=w.getTotalWorldTime();
        List<EntityPlayer> nearby=new ArrayList<>();
        for(EntityPlayer player:w.playerEntities){
            if(player.isSpectator()||!player.isEntityAlive())continue;
            double dx=player.posX-t.base.getX(),dz=player.posZ-t.base.getZ();
            if(dx*dx+dz*dz<64*64)nearby.add(player);
        }
        // Construction is resumable and runs only near actual visitors. The old tower builder is untouched.
        if(t.built<t.layers() || !t.decorated){
            if(nearby.isEmpty()||now%4!=0)return;
            int k=t.reach()+1;
            if(!w.isAreaLoaded(t.base.add(-k,-4,-k),t.base.add(k,t.lastLayer(),k),false))return;
            if(t.built<t.layers()){
                for(int n=0;n<3 && t.built<t.layers();n++) {
                    int h=NecromancerTower.FIRST_LAYER+t.built++;
                    for(int x=-RANGE;x<=RANGE;x++)for(int z=-RANGE;z<=RANGE;z++){
                        IBlockState s=block(t,x,h,z);
                        if(s!=null)set(w,t.pos(x,h,z),s);
                    }
                }
            } else {
                int n=t.spire.getInteger("Furnished");
                if(n<=BOSS) finishLevel(w,t,n);
                t.spire.setInteger("Furnished",n+1);
                t.decorated=n>=BOSS;
                if(t.decorated) for(EntityPlayer member:nearby)reply(member,"ready");
            }
            data.markDirty();
            return;
        }

        @SuppressWarnings("unchecked") List<EntityPlayer>[] members=new List[BOSS+1];
        for(int i=0;i<members.length;i++)members[i]=new ArrayList<>();
        for(EntityPlayer member:nearby){
            int f=deckFloor(t,member);
            if(f>=0 && f<=BOSS)members[f].add(member);
            if(f<0||!accessible(t,f)){t.lastTile.remove(member.getUniqueID());continue;}
            if((t.lastTile.getOrDefault(member.getUniqueID(),-2))!=f){
                t.lastTile.put(member.getUniqueID(),f);
                if(f==BOSS || !cleared(t,f)) reply(member,f==LOOP&&t.vestibule()?"vestibule.guide":"guide."+f);
            }
        }
        if(now%80==0)t.lastTile.keySet().removeIf(id->nearby.stream().noneMatch(p->p.getUniqueID().equals(id)));

        for(int f=0;f<=WAVES;f++){
            NBTTagCompound state=page(t,f);
            if(!accessible(t,f)) continue;
            boolean cleared=cleared(t,f);
            List<EntityPlayer> party=members[f];
            if(!party.isEmpty()&&!state.getBoolean("Ready")){
                init(w,t,f,state,party);
                data.markDirty();
            }
            if(f==LOOP&&!cleared&&!party.isEmpty()&&now%2==0){
                if(t.vestibule()?vestibuleTick(t,state,party):loopTick(w,t,state,party))data.markDirty();
            } else if(f==BRIDGE&&!cleared&&state.getBoolean("Ready")){
                if(now%4==0&&bridgeTick(w,t,state))data.markDirty();
                if(bridgeReady(state)&&party.stream().anyMatch(pl->onFarBridge(t,pl)))
                    solved(w,t,data,f,party);
            } else if(f==ECHO&&state.getBoolean("Ready")&&(!cleared||state.getInteger("EchoMode")==4)){
                if(state.getInteger("EchoMode")!=0||!party.isEmpty()){
                    boolean done=SpireRecordedEcho.tick(w,center(t,f),state,party);
                    data.markDirty();
                    if(done&&!cleared)solved(w,t,data,f,party);
                }
            } else if(f==WAVES&&!cleared&&state.getBoolean("Ready")){
                if(SpireSealWaves.tick(w,center(t,f),state,party))solved(w,t,data,f,party);
                data.markDirty();
            }
        }

        if(now%10==0 && !members[BOSS].isEmpty() && (t.spire.getInteger("Solved")&ALL_SOLVED)==ALL_SOLVED){
            if(t.crownVictory) NecromancerCrown.ensureExit(w,t,false);
            if(!t.bossDead && NecromancerTower.boss(w,t,members[BOSS]))data.markDirty();
        }
    }

    /** Nearby recognized combat companions count, never furniture NPCs, decorative entities or bystanders. */
    private static int partySize(WorldServer w,NecromancerTower.Tower t,int f,List<EntityPlayer> players) {
        BlockPos c=center(t,f);
        int n=players.size();
        for(EntityLiving e:w.getEntitiesWithinAABB(EntityLiving.class,new AxisAlignedBB(c).grow(17,2,17).expand(0,6,0))){
            if(!e.isEntityAlive())continue;
            UUID id=e instanceof net.minecraft.entity.monster.IMob?Servants.ownerOf(e):null;
            if(e instanceof EntityMercenary&&((EntityMercenary)e).state()==EntityMercenary.HIRED) id=((EntityMercenary)e).leader();
            if(id!=null)for(EntityPlayer player:players)if(id.equals(player.getUniqueID())){n++;break;}
        }
        return Math.max(1,Math.min(8,n));
    }

    private static void init(WorldServer w,NecromancerTower.Tower t,int f,NBTTagCompound s,List<EntityPlayer> players) {
        if(s.getBoolean("Ready"))return;
        int n=partySize(w,t,f,players);
        s.setInteger("Company",n);s.setBoolean("Ready",true);
        Random r=new Random(t.base.toLong() ^ (f*2750153L + n*1103));
        if(f==ARCHIVE){
            int[] goal={r.nextInt(4),r.nextInt(4),r.nextInt(4)};
            if(goal[0]==goal[1]&&goal[1]==goal[2])goal[1]=(goal[1]+1)%4;
            int[] on={0,0,0};
            s.setIntArray("Goal",goal);s.setIntArray("Rings",on);
            for(int i=0;i<goal.length;i++)prop(w,p(t,f,RELIEFS[i],1),goal[i]);
        } else if(f==LENSES){
            int[] directions={0,2,0,3,n>=3?3:2,0};
            s.setIntArray("Directions",directions);
            light(w,t,s);
        } else if(f==BRIDGE){
            int a=1+r.nextInt(3),b=1+r.nextInt(3);
            s.setIntArray("Wanted",new int[]{a,b});
            s.setIntArray("Handles",new int[]{0,0});
            s.setIntArray("Sections",new int[]{99,99,99});
            stageBridge(w,t,s,false);
        }
    }

    private static void solved(WorldServer w,NecromancerTower.Tower t,NecromancerTower data,int f,List<EntityPlayer> party) {
        if(cleared(t,f))return;
        t.spire.setInteger("Solved",t.spire.getInteger("Solved")|1<<f);
        setStairGate(w,t,f,true);
        if(f==LOOP)loopGate(w,t,true);
        if(f==BRIDGE)rescueGate(w,t,true);
        pulse(w,p(t,f,stairX(f),0,13),NecromancerFx.CROWN_ORBS,1.3F,17,"cast_charge");
        for(EntityPlayer player:party)reply(player,f==LOOP&&t.vestibule()?"vestibule.clear":"clear."+f);
        // Keep the older tower's quest categories obtainable in the new route.
        if(f==ARCHIVE||f==WAVES)for(EntityPlayer player:party) if(player instanceof EntityPlayerMP)
            SystemQuests.event((EntityPlayerMP)player,f==ARCHIVE?SystemQuests.Kind.TOWER_PATH:SystemQuests.Kind.TOWER_WAVES,1);
        data.markDirty();
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if(!(event.getWorld() instanceof WorldServer)||event.getHand()!=EnumHand.MAIN_HAND)return;
        WorldServer w=(WorldServer)event.getWorld();
        BlockPos pos=event.getPos();
        net.minecraft.block.Block block=w.getBlockState(pos).getBlock();
        if(block!=SpirePropBlock.BLOCK&&block!=SpireVestibuleBlock.BLOCK)return;
        NecromancerTower data=NecromancerTower.get(w);
        NecromancerTower.Tower t=data.around(pos);
        if(t==null||!t.spire()||!t.decorated)return;
        EntityPlayer player=event.getEntityPlayer();
        if(!player.isEntityAlive()||player.isSpectator()||player.getDistanceSqToCenter(pos)>42)return;
        int f=floor(pos.getY()-t.base.getY());
        if(f<0||f>=BOSS||deckFloor(t,player)!=f||!accessible(t,f))return;
        List<EntityPlayer> members=new ArrayList<>();
        for(EntityPlayer member:w.playerEntities)
            if(!member.isSpectator()&&member.isEntityAlive()&&deckFloor(t,member)==f)members.add(member);
        NBTTagCompound s=page(t,f);
        init(w,t,f,s,members);
        boolean claimed=false;
        if(f==ARCHIVE)claimed=archive(w,t,data,s,player,members,pos);
        else if(f==LENSES)claimed=lenses(w,t,data,s,player,members,pos);
        else if(f==LOOP)claimed=t.vestibule()?vestibuleMark(w,t,data,s,player,members,pos):mark(w,t,data,s,player,members,pos);
        else if(f==BRIDGE)claimed=handle(w,t,s,player,pos);
        else if(f==ECHO)claimed=SpireRecordedEcho.interact(w,center(t,f),s,player,pos,event.getHand());
        else if(f==WAVES)claimed=SpireSealWaves.interact(w,center(t,f),s,player,pos,event.getHand());
        if(claimed){event.setCancellationResult(EnumActionResult.SUCCESS);event.setCanceled(true);data.markDirty();}
    }

    /** Generated puzzle surfaces do not accept placed blocks that could block a prop or bypass a sealed room.
        The real loop mark is made on the marked pedestal. Neither existing addresses nor admin editing are changed. */
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void place(BlockEvent.PlaceEvent event){
        if(!(event.getWorld() instanceof WorldServer)||event.getPlayer()==null||event.getPlayer().isCreative())return;
        NecromancerTower.Tower t=NecromancerTower.get(event.getWorld()).around(event.getPos());
        if(t!=null&&t.spire()&&t.decorated){event.setCanceled(true);reply(event.getPlayer(),"sealed");}
    }

    private static boolean archive(WorldServer w,NecromancerTower.Tower t,NecromancerTower data,NBTTagCompound s,
                                   EntityPlayer player,List<EntityPlayer> people,BlockPos at){
        int f=ARCHIVE;int[] rings=s.getIntArray("Rings"), goal=s.getIntArray("Goal");
        if(rings.length!=3||goal.length!=3)return false;
        for(int i=0;i<3;i++){
            if(at.equals(p(t,f,RELIEFS[i],1))){
                reply(player,"relief",i+1,glyph(goal[i]));
                return true;
            }
            if(!at.equals(p(t,f,RINGS[i],1)))continue;
            if(cleared(t,f))return true;
            rings[i]=(rings[i]+1)%4;s.setIntArray("Rings",rings);
            prop(w,at,rings[i]);
            pulse(w,at,NecromancerFx.CROWN_ORBS,.52F,10,"flight_step");
            reply(player,"ring",i+1,glyph(rings[i]));
            return true;
        }
        if(!at.equals(p(t,f,ARCHIVE_BUTTON,0)))return false;
        if(cleared(t,f))return true;
        if(Arrays.equals(rings,goal)){solved(w,t,data,f,people);return true;}
        int n=fail(s);
        int i=0;while(i<3&&rings[i]==goal[i])i++;
        if(n>=2)reply(player,"hint.archive",i+1,i+1);else reply(player,"incorrect");
        return true;
    }

    private static int fail(NBTTagCompound s){int n=Math.min(100,s.getInteger("Fails")+1);s.setInteger("Fails",n);return n;}
    private static TextComponentTranslation glyph(int n){return new TextComponentTranslation(P+"glyph."+Math.floorMod(n,4));}

    private static boolean lenses(WorldServer w,NecromancerTower.Tower t,NecromancerTower data,NBTTagCompound s,
                                  EntityPlayer player,List<EntityPlayer> people,BlockPos at){
        int f=LENSES;int[] dirs=s.getIntArray("Directions");if(dirs.length!=6)return false;
        for(int i=0;i<PRISMS.length;i++)if(at.equals(p(t,f,PRISMS[i],1))){
            if(cleared(t,f))return true;
            dirs[i]=(dirs[i]+1)&3;s.setIntArray("Directions",dirs);
            light(w,t,s);
            pulse(w,at,NecromancerFx.CROWN_ORBS,.55F,12,"flight_step");
            if(s.getInteger("Lit")==3)solved(w,t,data,f,people);
            return true;
        }
        for(int i=0;i<RECEIVERS.length;i++)if(at.equals(p(t,f,RECEIVERS[i],1))){
            if(cleared(t,f))return true;
            if((s.getInteger("Lit")&(1<<i))!=0)reply(player,"lit",glyph(i));
            else if(fail(s)>=2)reply(player,i==0?"hint.lens0":"hint.lens1");
            else reply(player,"miss_lens",glyph(i));
            return true;
        }
        return false;
    }

    private static int worldPrism(NecromancerTower.Tower t,int local){
        EnumFacing dir=new EnumFacing[]{t.facing.getOpposite(),t.right(),t.facing,t.right().getOpposite()}[local&3];
        for(int i=0;i<4;i++)if(COMPASS[i]==dir)return i+4;
        return 4;
    }

    /** The floor is a tiny ray tracer in block space. Wrong turns draw real dead ends, not decorative hints. */
    private static void light(WorldServer w,NecromancerTower.Tower t,NBTTagCompound s){
        int f=LENSES;int[] ds=s.getIntArray("Directions");
        for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){
            BlockPos pos=p(t,f,x,1,z);IBlockState b=w.getBlockState(pos);
            if(b.getBlock()==SpirePropBlock.BLOCK&&SpirePropBlock.BLOCK.getMetaFromState(b)>=14)set(w,pos,AIR);
        }
        for(int i=0;i<PRISMS.length;i++)prop(w,p(t,f,PRISMS[i],1),worldPrism(t,ds[i]));
        int lit=0;
        for(int ray=0;ray<2;ray++){
            Set<Integer> seen=new HashSet<>();
            int x=SOURCES[ray][0],z=SOURCES[ray][1],d=ray==0?1:2;
            for(int i=0;i<60;i++){
                x+=DX[d];z+=DZ[d];
                if(Math.abs(x)>14||Math.abs(z)>14||!seen.add((x+15)*124+(z+15)*4+d))break;
                int rx=index(RECEIVERS,x,z);
                if(rx>=0){
                    if(rx==ray)lit|=1<<ray;
                    break;
                }
                int j=index(PRISMS,x,z);
                if(j>=0){
                    d=ds[j];
                    continue;
                }
                BlockPos pos=p(t,f,x,1,z);
                IBlockState cur=w.getBlockState(pos);
                if(!w.isAirBlock(pos)&&cur.getBlock()!=SpirePropBlock.BLOCK)break;
                if(cur.getBlock()==SpirePropBlock.BLOCK&&SpirePropBlock.BLOCK.getMetaFromState(cur)<14)break;
                prop(w,pos,(d&1)==0?14:15);
            }
        }
        for(int i=0;i<2;i++){
            // The relief keeps its pedestal; a glowing floor indicator alongside it signals arrival.
            int[] receiver=RECEIVERS[i];
            prop(w,p(t,f,receiver[0],0,receiver[1]+1),(lit&(1<<i))==0?10:11);
        }
        s.setInteger("Lit",lit);
    }

    private static int index(int[][] loc,int x,int z){
        for(int i=0;i<loc.length;i++)if(loc[i][0]==x&&loc[i][1]==z)return i;
        return -1;
    }

    private static NBTTagCompound witness(NBTTagCompound s,EntityPlayer p){
        if(!s.hasKey("Witnesses",10))s.setTag("Witnesses",new NBTTagCompound());
        NBTTagCompound row=s.getCompoundTag("Witnesses");String key=p.getUniqueID().toString();
        if(!row.hasKey(key,10)){
            if(row.getKeySet().size()>=TAG_LIMIT)row.removeTag(row.getKeySet().iterator().next());
            row.setTag(key,new NBTTagCompound());
        }
        return row.getCompoundTag(key);
    }

    private static boolean loopTick(WorldServer w,NecromancerTower.Tower t,NBTTagCompound s,List<EntityPlayer> people){
        boolean changed=false;
        for(EntityPlayer player:people){
            if(player.posY>t.base.getY()+HEIGHT[LOOP]+3 || !player.onGround)continue;
            Vec3d spot=player.getPositionVector();double x=t.localX(spot),z=t.localZ(spot);
            if(Math.abs(x)>11.8||z>5||z<-11.8)continue;
            NBTTagCompound row=witness(s,player);int stage=row.getInteger("Circuit"),next=stage;
            if(stage==0 && Math.abs(x)<6 && z>-5.5 && z<4)next=1;
            else if(stage==1&&x>7.5&&z>=0&&z<=4)next=2;
            else if(stage==2&&x>7.5&&z<-7)next=3;
            else if(stage==3&&x<-7.5&&z<-7)next=4;
            else if(stage==4&&x<-7.5&&z>=-4&&z<-.5)next=5;
            else if(stage==5&& x>-6.7&&x<-4&&z>=-4&&z<0){
                next=1;
                int laps=Math.min(20,row.getInteger("Laps")+1);row.setInteger("Laps",laps);
                if(s.getBoolean("Marked")) {
                    row.setBoolean("SawMark",true);
                    reply(player,laps>=2?"hint.loop_marked":"same_mark",glyph(s.getInteger("Mark")));
                } else reply(player,laps>=2?"hint.loop":"same_room",laps);
            }
            if(next!=stage){row.setInteger("Circuit",next);changed=true;}
        }
        return changed;
    }

    private static boolean mark(WorldServer w,NecromancerTower.Tower t,NecromancerTower data,NBTTagCompound s,
                                EntityPlayer player,List<EntityPlayer> people,BlockPos at){
        if(!(at.equals(p(t,LOOP,LOOP_MARK,0))||at.equals(p(t,LOOP,LOOP_MARK,1))))return false;
        if(cleared(t,LOOP))return true;
        NBTTagCompound row=witness(s,player);
        if(!s.getBoolean("Marked")){
            int glyph=(int)Math.floorMod(player.getUniqueID().getLeastSignificantBits()^t.base.toLong(),4);
            s.setInteger("Mark",glyph);s.setBoolean("Marked",true);
            s.setUniqueId("MarkBy",player.getUniqueID());
            prop(w,p(t,LOOP,LOOP_MARK,1),glyph);
            pulse(w,at,NecromancerFx.CROWN_ORBS,.92F,18,"blink_out");
            reply(player,"placed_mark",glyph(glyph));
        } else if(row.getBoolean("SawMark")){
            solved(w,t,data,LOOP,people);
        } else {
            reply(player,row.getInteger("Laps")>=2?"hint.loop_marked":"mark_again",glyph(s.getInteger("Mark")));
        }
        return true;
    }

    private static boolean vestibuleTick(NecromancerTower.Tower t,NBTTagCompound s,List<EntityPlayer> people){
        boolean changed=false;
        for(EntityPlayer player:people){
            if(!player.onGround)continue;
            Vec3d spot=player.getPositionVector();
            double x=t.localX(spot),z=t.localZ(spot),y=spot.y-t.base.getY()-HEIGHT[LOOP];
            if(Math.abs(x)>14||z<-15||z>6||y>4.5)continue;
            boolean room=Math.abs(x)<6.4&&z>-3.45&&z<5.55&&y>=2.8;
            boolean door=Math.abs(x)<1.65&&z>=-4.7&&z<=-3.45&&y>=2.8;
            NBTTagCompound row=witness(s,player);
            int stage=row.getInteger("Walk"),next=stage;
            switch(stage){
                case 0: if(room)next=1;break;
                case 1: if(door)next=2;break;
                case 2: if(x>=9.3&&z>=-7.5&&z<=-4.5&&y<=.51)next=3;break;
                case 3: if(x>=9.6&&z<-11.6&&y<=.51)next=4;break;
                case 4: if(x<=-9.6&&z<-11.6&&y>=2.45)next=5;break;
                case 5: if(x>=-8.8&&x<=-3.8&&z>=-7.5&&z<=-5.5&&y>=2.8)next=6;break;
                case 6: if(door)next=7;break;
                case 7:
                    if(room){
                        next=1;
                        int laps=Math.min(20,row.getInteger("ReturnLaps")+1);
                        row.setInteger("ReturnLaps",laps);
                        s.setBoolean("PartyReturned",true);
                        if(laps>=2)reply(player,"vestibule.hint");
                        else if(s.getBoolean("Marked"))reply(player,"vestibule.return_mark",glyph(s.getInteger("Mark")));
                        else reply(player,"vestibule.return");
                    }
                    break;
                default: next=room?1:0;
            }
            // Turning around or retreating doesn't consume anything or trap a later attempt.
            if(room&&stage>=2&&stage<7)next=1;
            if(next!=stage){row.setInteger("Walk",next);changed=true;}
        }
        return changed;
    }

    private static boolean vestibuleMark(WorldServer w,NecromancerTower.Tower t,NecromancerTower data,NBTTagCompound s,
                                         EntityPlayer player,List<EntityPlayer> people,BlockPos at){
        int y=SpireVestibule.MARK_Y;
        if(at.equals(p(t,LOOP,SpireVestibule.MARK,y))||at.equals(p(t,LOOP,SpireVestibule.MARK,y+1))){
            if(!s.getBoolean("Marked")){
                int sign=(int)Math.floorMod(player.getUniqueID().getLeastSignificantBits()^t.base.toLong(),4);
                s.setInteger("Mark",sign);s.setBoolean("Marked",true);
                s.setUniqueId("MarkBy",player.getUniqueID());
                prop(w,p(t,LOOP,SpireVestibule.MARK,y+1),sign);
                pulse(w,at,NecromancerFx.CROWN_ORBS,.8F,16,"flight_step");
                reply(player,"placed_mark",glyph(sign));
            } else reply(player,"vestibule.stays",glyph(s.getInteger("Mark")));
            return true;
        }
        int[] loc=SpireVestibule.SIGN_AT;
        if(at.equals(p(t,LOOP,loc,1))){
            if(t.localX(player.getPositionVector())>loc[0]+.24)reply(player,"vestibule.engraving");
            return true;
        }
        for(int i=0;i<SpireVestibule.LATCHES.length;i++){
            int z=SpireVestibule.LATCHES[i];
            if(!at.equals(p(t,LOOP,6,y+1,z))&&!at.equals(p(t,LOOP,6,y+2,z)))continue;
            if(cleared(t,LOOP))return true;
            Vec3d where=player.getPositionVector();
            if(t.localX(where)>6.48||t.localZ(where)<=-3.5||t.localZ(where)>=5.5)return true;
            if(!s.getBoolean("PartyReturned"))reply(player,"vestibule.untried");
            else if(i!=1){
                pulse(w,at,NecromancerFx.CROWN_ORBS,.42F,9,"blink_out");
                reply(player,"vestibule.wrong");
            } else {
                pulse(w,at,NecromancerFx.CROWN_ORBS,1.05F,18,"cast_charge");
                solved(w,t,data,LOOP,people);
            }
            return true;
        }
        return false;
    }

    private static int[] offsets(NBTTagCompound s){
        int[] h=s.getIntArray("Handles"),g=s.getIntArray("Wanted");
        if(h.length!=2||g.length!=2)return new int[]{99,99,99};
        int a=h[0]-g[0], b=h[1]-g[1];
        return new int[]{a*2,b*2,Math.max(-6,Math.min(6,(a+b)*2))};
    }

    private static boolean bridgeReady(NBTTagCompound s){
        return Arrays.equals(offsets(s),new int[]{0,0,0})&&Arrays.equals(s.getIntArray("Sections"),new int[]{0,0,0});
    }
    private static boolean bridgeTick(WorldServer w,NecromancerTower.Tower t,NBTTagCompound s) {
        return stageBridge(w,t,s,true);
    }
    private static boolean stageBridge(WorldServer w,NecromancerTower.Tower t,NBTTagCompound s,boolean animate) {
        int[] want=offsets(s),prev=s.getIntArray("Sections");if(prev.length!=3)return false;
        boolean changes=false;
        for(int i=0;i<3;i++){
            if(prev[i]==want[i])continue;
            int a=prev[i],b=(a==99||!animate)?want[i]:a+Integer.signum(want[i]-a);
            int min=1-i*3,max=min+2;
            if(a!=99){
                for(int x=a-2;x<=a+2;x++)for(int z=min;z<=max;z++)
                    if(x<b-2||x>b+2)put(w,t,BRIDGE,x,-1,z,AIR);
            }
            for(int x=b-2;x<=b+2;x++)for(int z=min;z<=max;z++)
                put(w,t,BRIDGE,x,-1,z,x==b ? SOUL:((x&1)==0?BRONZE:DARK));
            prev[i]=b;changes=true;
        }
        if(changes){
            s.setIntArray("Sections",prev);
            rescueGate(w,t,bridgeReady(s));
            if(bridgeReady(s))pulse(w,p(t,BRIDGE,0,0,0),NecromancerFx.CROWN_ORBS,1.5F,16,"flight_step");
        }
        return changes;
    }

    private static boolean onFarBridge(NecromancerTower.Tower t,EntityPlayer p){
        Vec3d v=p.getPositionVector();
        return p.onGround && Math.abs(t.localX(v))<2.1&&t.localZ(v)<-6.5&&t.localZ(v)>-8.5
                && p.posY>=t.base.getY()+HEIGHT[BRIDGE]-.3;
    }

    private static boolean handle(WorldServer w,NecromancerTower.Tower t,NBTTagCompound s,EntityPlayer player,BlockPos at){
        int[] h=s.getIntArray("Handles"),g=s.getIntArray("Wanted");if(h.length!=2||g.length!=2)return false;
        for(int i=0;i<WINCHES.length;i++)if(at.equals(p(t,BRIDGE,WINCHES[i],0))){
            if(cleared(t,BRIDGE))return true;
            h[i]=(h[i]+1)%4;s.setIntArray("Handles",h);
            // Physically lift the glowing counterweight by its current notch, including previously visible mass.
            int[] q=WINCHES[i];
            for(int j=1;j<=4;j++)put(w,t,BRIDGE,q[0],j,q[1]+1,j==h[i]+1?SOUL:SLATE);
            pulse(w,at,NecromancerFx.CROWN_ORBS,.63F,11,"flight_step");
            if(h[i]!=g[i]&&fail(s)>=2)reply(player,"hint.bridge",i+1,h[i]<g[i]?new TextComponentTranslation(P+"lift"):new TextComponentTranslation(P+"wrap"));
            else reply(player,"winch",i+1,h[i],h[i]==g[i]?"✓":"");
            return true;
        }
        if(at.equals(p(t,BRIDGE,BRIDGE_CONFIRM,0))){reply(player,bridgeReady(s)?"bridge_aligned":"weights_wrong");return true;}
        return false;
    }

    private static void pulse(WorldServer w,BlockPos at,int kind,float size,int duration,String id){
        NecromancerFx.emit(w,kind,at.getX()+.5,at.getY()+.72,at.getZ()+.5,0,size,duration);
        NecromancerSounds.play(w,at,id,.78F,1.1F);
    }
}
