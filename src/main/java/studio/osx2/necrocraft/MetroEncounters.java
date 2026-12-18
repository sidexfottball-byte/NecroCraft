package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** The two N18 station halls. The established E boss and both older station plans use the old path. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class MetroEncounters {
    private static final String SLOT="MetroWorksSlot", STAGE="MetroWorksStage", WAVE="MetroWorksWave";
    private static final int[][] CLICKER_PADS={{-3,66,11},{2,66,11},{-4,65,13},{4,65,13},{0,65,14}};
    private MetroEncounters(){}

    /** Players and the hired company together set the size of the wave: the more hands, the more of them. */
    static int headCount(int stage,int wave,int party){
        int p=Math.max(1,Math.min(6,party));
        if(stage==0)return 1+Math.min(5,p);
        if(wave==0)return (p>=2?2:1)+Math.min(3,Math.max(0,p-2));
        return p>=5?3:p>=3?2:1; // idols: alone for one or two, then a thrower, then a guardian
    }
    /** The part a body plays in the wave: 1 the quick small one (for a coupler the hook), 2 the big one who drives the rest. */
    static int roleOf(int stage,int wave,int i,int size){
        if(stage==0)return size>=4&&i==size-1?2:i%3==2?1:0;
        if(wave==0)return i==1?1:i==0&&size>=4?2:i>=2?(i==size-1&&size>=6?2:1):0;
        return i==1?2:i==2?1:0;
    }
    static void resetWave(GateData.Gate gate){
        gate.metroWave=0;gate.metroRoster=0;gate.metroDone=0;
        gate.metroBraceBreaks=0;gate.metroAfter=0;
    }
    static int chainZ(int slot){return 34+2*slot;}
    static int braces(GateData.Gate gate,int slot){return (gate.metroBraceBreaks >>> (slot*2))&3;}
    private static int base(int id){return id*GateRules.SPACING;}
    static int slot(EntityLiving e){return e.getEntityData().getInteger(SLOT)-1;}

    private static GateData data(World world){return GateData.get(world.getMinecraftServer().getWorld(0));}
    @Nullable private static GateData.Gate at(World world,int id){
        if(!(world instanceof WorldServer)||world.provider.getDimension()!=GateSystem.ID||world.getMinecraftServer()==null)return null;
        GateData.Gate gate=data(world).gates.get(id);
        return gate!=null&&gate.metroWorks&&gate.built&&!gate.cleared&&!gate.broken&&gate.stage<2?gate:null;
    }
    static GateData.Gate actorGate(EntityLiving mob){
        int id=mob.getEntityData().getInteger(GateDungeon.TAG);
        GateData.Gate g=at(mob.world,id);
        return g!=null&&sameWave(mob,g)&&g.spawned?g:null;
    }
    private static boolean sameWave(EntityLiving e,GateData.Gate g){
        NBTTagCompound n=e.getEntityData();
        return n.getInteger(GateDungeon.TAG)==g.id&&n.getInteger(SLOT)>0
                &&n.getInteger(STAGE)==g.stage&&n.getInteger(WAVE)==g.metroWave;
    }
    private static boolean playerOkay(EntityPlayer p,GateData.Gate gate){
        return p instanceof EntityPlayerMP && !(p instanceof FakePlayer) && p.isEntityAlive()
                && !p.isCreative() && !p.isSpectator() && !p.capabilities.disableDamage
                && !p.getEntityData().getBoolean("NecroCraftGateFailed")
                && GateRules.insideRoom(gate.id,gate.rooms()[gate.stage],p.posX,p.posY,p.posZ);
    }
    static boolean targetOkay(EntityLiving mob,@Nullable EntityLivingBase e){
        return e!=null && DungeonRetaliation.legal(mob,e);
    }
    static EntityLivingBase pick(EntityLiving mob,GateData.Gate gate,int offset){
        EntityLivingBase prior=DungeonRetaliation.recent(mob,e->true);
        if(prior!=null){mob.setAttackTarget(prior);return prior;}
        List<EntityPlayer> nearby=new ArrayList<>();
        for(EntityPlayer p:mob.world.playerEntities) if(playerOkay(p,gate))nearby.add(p);
        if(nearby.isEmpty()){mob.setAttackTarget(null);return null;}
        nearby.sort(Comparator.comparing(Entity::getUniqueID));
        int ix=Math.floorMod(mob.ticksExisted/85+offset+Math.max(0,slot(mob)),nearby.size());
        EntityPlayer player=nearby.get(ix);
        if(mob.getAttackTarget()!=player)mob.setAttackTarget(player);
        return player;
    }

    /** Caller loads all chunks of the active room first. Missing-but-unresolved actors can then be safely recovered. */
    static boolean tick(WorldServer w,GateData data,GateData.Gate g,List<EntityPlayerMP> inside,int party){
        if(!g.spawned){
            boolean approaching=false;
            for(EntityPlayerMP p:inside)if(playerOkay(p,g)&&p.posZ>=(g.stage==0?6:20)){approaching=true;break;}
            if(!approaching){props(w,g,new EntityLiving[0]);return false;}
            g.spawned=true;
            data.markDirty();
            notifyRoom(w,g,g.stage==0?"vestibule":"platform");
            int first=headCount(g.stage,g.metroWave,party);
            if(first>=3||g.stage==1&&g.metroWave==0&&first>=2)
                for(EntityPlayer p:w.playerEntities)if(playerOkay(p,g))p.sendMessage(new TextComponentTranslation("necrocraft.metro.works.roles"));
        }
        int size=headCount(g.stage,g.metroWave,party);
        if(g.metroRoster<size){
            g.metroRoster=size;
            g.metroAfter=0;
            data.markDirty();
        }
        EntityLiving[] live=new EntityLiving[g.metroRoster];
        for(Entity e:new ArrayList<>(w.loadedEntityList)){
            if(!(e instanceof EntityLiving)||!e.isEntityAlive())continue;
            EntityLiving actor=(EntityLiving)e;
            NBTTagCompound n=actor.getEntityData();
            if(n.getInteger(GateDungeon.TAG)!=g.id||!n.hasKey(SLOT,99))continue;
            int i=slot(actor);
            if(!sameWave(actor,g)||i<0||i>=live.length){actor.setDead();continue;}
            if((g.metroDone&(1<<i))!=0){
                if(actor instanceof EntityMetroClicker&&((EntityMetroClicker)actor).mode()==3)live[i]=actor;
                else actor.setDead(); // a saved actor from before a completed slot never respawns
                continue;
            }
            if(live[i]!=null){actor.setDead();continue;}
            int[] room=g.rooms()[g.stage];
            if(!GateRules.insideRoom(g.id,room,actor.posX,actor.posY,actor.posZ))place(actor,g,i);
            live[i]=actor;
        }
        for(int i=0;i<live.length;i++){
            if(live[i]!=null||(g.metroDone&(1<<i))!=0)continue;
            live[i]=spawn(w,g,i,party);
        }
        props(w,g,live);
        int all=(1<<g.metroRoster)-1;
        if((g.metroDone&all)!=all)return false;
        long now=w.getTotalWorldTime();
        if(g.metroAfter==0){
            g.metroAfter=now+36;data.markDirty();return false;
        }
        if(now<g.metroAfter)return false;
        if(g.stage==1 && g.metroWave==0){
            resetWave(g);
            g.metroWave=1; // one unescorted idol, regardless of party size
            data.markDirty();
            notifyRoom(w,g,"idol");
            if(headCount(1,1,party)>=2)
                for(EntityPlayer p:w.playerEntities)if(playerOkay(p,g))p.sendMessage(new TextComponentTranslation("necrocraft.metro.works.idols"));
            props(w,g,new EntityLiving[0]);
            return false;
        }
        return true;
    }

    private static EntityLiving spawn(WorldServer w,GateData.Gate g,int i,int party){
        EntityLiving mob=g.stage==0?new EntityMetroClicker(w):g.metroWave==0?(i<2?new EntityMetroCoupler(w):new EntityMetroClicker(w)):new EntityStoneIdol(w);
        int role=roleOf(g.stage,g.metroWave,i,g.metroRoster);
        if(mob instanceof EntityMetroClicker)((EntityMetroClicker)mob).setRole(role,true);
        else if(mob instanceof EntityMetroCoupler)((EntityMetroCoupler)mob).setRole(role,true);
        else{
            ((EntityStoneIdol)mob).setRole(role,true);
            // the idol is tougher for every extra pair of hands in the hall
            mob.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MAX_HEALTH).setBaseValue(mob.getMaxHealth()*(1+.25F*Math.min(3,Math.max(0,party-1))));
            mob.setHealth(mob.getMaxHealth());
        }
        mob.getEntityData().setInteger(GateDungeon.TAG,g.id);
        mob.getEntityData().setInteger(SLOT,i+1);
        mob.getEntityData().setInteger(STAGE,g.stage);
        mob.getEntityData().setInteger(WAVE,g.metroWave);
        mob.enablePersistence();
        place(mob,g,i);
        if(mob instanceof EntityMetroCoupler){
            EntityMetroCoupler c=(EntityMetroCoupler)mob;
            c.line(base(g.id),chainZ(i));
            c.setHealth(Math.max(1,c.getMaxHealth()-EntityMetroCoupler.BRACE_DAMAGE*Integer.bitCount(braces(g,i))));
        }
        return w.spawnEntity(mob)?mob:null;
    }
    private static void place(EntityLiving mob,GateData.Gate g,int i){
        if(g.stage==0){
            int[] p=CLICKER_PADS[i%CLICKER_PADS.length];
            mob.setLocationAndAngles(base(g.id)+p[0]+.5,p[1],p[2]+.5,180,0);
        }else if(g.metroWave==0){
            if(i<2)mob.setLocationAndAngles(base(g.id)+15.5,66,chainZ(i)+1.55,180,0);
            else mob.setLocationAndAngles(base(g.id)+.5+((i-2)%3-1)*3.0,65,40.5,180,0);
        }
        else mob.setLocationAndAngles(base(g.id)+.5+(i%2==1?-3.5:3.5)*((i+1)/2),65,46.5,180,0);
    }

    private static void done(EntityLiving actor,GateData.Gate gate){
        int index=slot(actor);
        if(index<0||index>=gate.metroRoster)return;
        gate.metroDone|=1<<index;
        data(actor.world).markDirty();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event){
        EntityLivingBase dead=event.getEntityLiving();
        if(event.isCanceled()||!(dead instanceof EntityLiving))return;
        EntityLiving e=(EntityLiving)dead;
        GateData.Gate g=actorGate(e);
        if(g!=null)done(e,g);
    }

    private static void notifyRoom(World w,GateData.Gate g,String key){
        for(EntityPlayer p:w.playerEntities)if(playerOkay(p,g))
            p.sendStatusMessage(new TextComponentTranslation("necrocraft.metro.works."+key),true);
    }
    private static BlockPos bell(int id){return GateDungeon.at(id,-5,65,5);}
    private static BlockPos latch(int id){return GateDungeon.at(id,-5,65,6);}
    static BlockPos cage(int id){return GateDungeon.at(id,-8,65,4);}
    static boolean inCage(Entity e,int id){
        double x=e.posX-base(id);
        return x>=-8 && x<=-6.1 && e.posZ>=3.06&&e.posZ<=4.88 && e.posY>=64.85&&e.posY<66;
    }

    static void control(World world,BlockPos pos,EntityPlayer player,boolean bellPressed){
        int id=GateRules.instanceAt(pos.getX());
        GateData.Gate g=at(world,id);
        if(g==null||g.stage!=0||!g.spawned||!playerOkay(player,g)
                ||!pos.equals(bellPressed?bell(id):latch(id))||player.getDistanceSqToCenter(pos)>29)return;
        List<EntityMetroClicker> clickers=world.getEntitiesWithinAABB(EntityMetroClicker.class,
                new AxisAlignedBB(base(id)-10,64,1,base(id)+11,70,17), e->e.isEntityAlive()&&sameWave(e,g));
        if(bellPressed){
            if(clickers.stream().anyMatch(e->e.mode()==2||e.mode()==3)){
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.metro.works.wait"),true);
                return;
            }
            EntityMetroClicker prey=clickers.stream().min(Comparator.comparingDouble(e->e.getDistanceSqToCenter(cage(id)))).orElse(null);
            if(prey==null)return;
            prey.lure(world.getTotalWorldTime()+225);
            MetroProps.lit(world,bell(id),MetroProps.BELL,true);
            MetroProps.audioAt(world,pos,MetroProps.RING,1.0F,1.0F);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.metro.works.ring"),true);
            return;
        }
        EntityMetroClicker caught=clickers.stream().filter(e->e.mode()==2&&inCage(e,id)).findFirst().orElse(null);
        AxisAlignedBB all=new AxisAlignedBB(base(id)-8.03,65,2.95,base(id)-5.98,67.18,5.68);
        if(caught==null || !world.getEntitiesWithinAABB(EntityLivingBase.class,all,e->e!=caught&&e.isEntityAlive()).isEmpty()){
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.metro.works.latch_early"),true);
            return;
        }
        caught.capture();
        done(caught,g);
        cageGrille(world,id,true);
        MetroProps.lit(world,latch(id),MetroProps.LATCH,true);
        MetroProps.audioAt(world,pos,MetroProps.GATE,.93F,.98F);
        notifyRoom(world,g,"caught");
    }

    // Visual shift, chain collision and props are re-derived after a reload; progression is never inferred from blocks.
    private static void props(World w,GateData.Gate g,EntityLiving[] live){
        if(g.stage==0){
            boolean lure=false,caught=false;
            int warned=0;
            boolean shutter=false;
            for(EntityLiving e:live)if(e instanceof EntityMetroClicker){
                EntityMetroClicker c=(EntityMetroClicker)e;
                if(c.mode()==2)lure=true;
                if(c.mode()==3)caught=true;
                if(c.mode()==1&&c.lane()!=0){
                    warned=c.lane();shutter=c.meter()>=EntityMetroClicker.WINDUP;
                }
            }
            MetroProps.lit(w,bell(g.id),MetroProps.BELL,lure);
            MetroProps.lit(w,latch(g.id),MetroProps.LATCH,caught);
            cageGrille(w,g.id,caught);
            for(int lane:new int[]{-1,1}){
                MetroProps.lit(w,GateDungeon.at(g.id,lane*3,68,9),MetroProps.SIGNAL,warned==lane);
                laneGrille(w,g.id,lane,warned==lane&&shutter);
            }
        }else{
            for(int i=0;i<2;i++){
                EntityLiving e=i<live.length?live[i]:null;
                EntityMetroCoupler c=e instanceof EntityMetroCoupler?(EntityMetroCoupler)e:null;
                paintLine(w,g,i,c!=null&&c.isEntityAlive(),c!=null&&c.reaching(),c!=null&&c.armed());
            }
        }
    }

    private static void cageGrille(World w,int id,boolean closed){
        for(int x=-8;x<=-7;x++)for(int y=65;y<=66;y++)placeProp(w,GateDungeon.at(id,x,y,5),MetroProps.GRILLE,closed);
    }
    private static void laneGrille(World w,int id,int lane,boolean closed){
        int from=lane<0?-3:2;
        AxisAlignedBB cast=new AxisAlignedBB(base(id)+from,65.96,10.36,base(id)+from+2,68.01,10.64);
        boolean safe=closed&&w.getEntitiesWithinAABB(EntityLivingBase.class,cast,EntityLivingBase::isEntityAlive).isEmpty();
        for(int x=from;x<from+2;x++)for(int y=66;y<=67;y++)
            placeProp(w,GateDungeon.at(id,x,y,10),MetroProps.GRILLE,safe);
    }
    private static void placeProp(World w,BlockPos p,Block block,boolean present){
        Block now=w.getBlockState(p).getBlock();
        if(present && now!=block && w.isAirBlock(p))w.setBlockState(p,block.getDefaultState(),3);
        if(!present && now==block)w.setBlockToAir(p);
    }

    static int laneNear(EntityLivingBase target,int id){
        double local=target.posX-base(id);
        return target.posY>65.3 && (local>-4.1&&local<-1.02||local>=1.9&&local<4.2)
                && Math.abs(target.posZ-10.5)<2.95 ? (local<0?-1:1):0;
    }
    static boolean canClick(EntityMetroClicker self,GateData.Gate g,EntityLivingBase target){
        for(EntityMetroClicker c:self.world.getEntitiesWithinAABB(EntityMetroClicker.class,self.getEntityBoundingBox().grow(26,9,25)))
            if(c!=self&&sameWave(c,g)&&c.isEntityAlive()&&c.mode()==1)return false;
        return targetOkay(self,target);
    }
    static void snapLane(EntityMetroClicker c,int id,int lane){
        int from=lane<0?-3:2;
        AxisAlignedBB area=new AxisAlignedBB(base(id)+from,65.8,9.85,base(id)+from+2,68.64,11.15);
        for(EntityLivingBase e:c.world.getEntitiesWithinAABB(EntityLivingBase.class,area))
            if(targetOkay(c,e))e.attackEntityFrom(DamageSource.causeMobDamage(c),2);
            else if(e!=c&&e.isEntityAlive()&&(e instanceof EntityMetroClicker||e instanceof EntityMetroCoupler))
                e.attackEntityFrom(DamageSource.causeMobDamage(c),5); // the rails do not tell their own from strangers
    }
    static boolean canCouple(EntityMetroCoupler self,GateData.Gate g,EntityLivingBase target){
        for(EntityMetroCoupler c:self.world.getEntitiesWithinAABB(EntityMetroCoupler.class,self.getEntityBoundingBox().grow(22,9,24)))
            if(c!=self&&sameWave(c,g)&&c.isEntityAlive()&&c.swiping(target))return false;
        return true;
    }

    private static void paintLine(World w,GateData.Gate g,int slot,boolean alive,boolean lit,boolean armed){
        int z=chainZ(slot),mask=braces(g,slot);
        for(int side=0;side<2;side++){
            BlockPos p=GateDungeon.at(g.id,side==0?13:17,66,z);
            boolean visible=alive&&(mask&(1<<side))==0;
            placeProp(w,p,MetroProps.BRACE,visible);
            if(visible)MetroProps.lit(w,p,MetroProps.BRACE,lit||mask!=0);
        }
        boolean chain=alive&&armed&&mask==0;
        if(chain){
            // Block placement never encloses a player, even if they stood in the cue when it tightened.
            AxisAlignedBB area=new AxisAlignedBB(base(g.id)+14,66.59,z+.34,base(g.id)+17,67,z+.66);
            if(!w.getEntitiesWithinAABB(EntityLivingBase.class,area,EntityLivingBase::isEntityAlive).isEmpty()){
                // Keep an already placed chain solid; a newcomer cannot walk into its volume.
                chain=w.getBlockState(GateDungeon.at(g.id,15,66,z)).getBlock()==MetroProps.CHAIN;
            }
        }
        for(int x=14;x<=16;x++)placeProp(w,GateDungeon.at(g.id,x,66,z),MetroProps.CHAIN,chain);
    }

    @SubscribeEvent
    public static void leftClick(PlayerInteractEvent.LeftClickBlock e){
        World w=e.getWorld();
        BlockPos p=e.getPos();
        if(w.isRemote||e.getHand()!=net.minecraft.util.EnumHand.MAIN_HAND||w.getBlockState(p).getBlock()!=MetroProps.BRACE)return;
        if(hitBrace(w,p,e.getEntityPlayer()))e.setCanceled(true);
    }
    static boolean hitBrace(World w,BlockPos p,EntityPlayer player){
        int id=GateRules.instanceAt(p.getX());
        GateData.Gate g=at(w,id);
        if(g==null||g.stage!=1||g.metroWave!=0||!playerOkay(player,g)||player.getDistanceSqToCenter(p)>29
                ||p.getY()!=66 || w.getBlockState(p).getBlock()!=MetroProps.BRACE
                || !w.getBlockState(p).getValue(MetroProps.LIT))return false;
        int local=p.getX()-base(id),side=local==13?0:local==17?1:-1,z=p.getZ();
        int slot=z==34?0:z==36?1:-1;
        if(side<0||slot<0||slot>=g.metroRoster||(braces(g,slot)&(1<<side))!=0)return false;
        List<EntityMetroCoupler> hits=w.getEntitiesWithinAABB(EntityMetroCoupler.class,
                new AxisAlignedBB(base(id)-17,64,18,base(id)+18,76,57),c->c.isEntityAlive()&&sameWave(c,g)&&slot(c)==slot);
        if(hits.isEmpty())return false;
        EntityMetroCoupler c=hits.get(0);
        boolean falling=w.getBlockState(GateDungeon.at(id,15,66,z)).getBlock()==MetroProps.CHAIN;
        g.metroBraceBreaks|=1<<(slot*2+side);
        data(w).markDirty();
        c.release(player,falling);
        MetroProps.audioAt(w,p,MetroProps.SNAP,.91F,side==0?1F:.86F);
        paintLine(w,g,slot,c.isEntityAlive(),true,false);
        player.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        notifyRoom(w,g,falling?"chain_down":"brace_down");
        return true;
    }
}
