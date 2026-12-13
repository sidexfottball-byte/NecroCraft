package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Server-owned simultaneous sweeps for room index one. Only the wave and surviving UUIDs persist.
 * Re-entering starts with a fresh warning rather than a mid-swing hit. */
final class StitchRoom {
    private int clock, missing;
    private final List<Set<UUID>> crossed = java.util.Arrays.asList(
            new HashSet<>(), new HashSet<>(), new HashSet<>());
    private int lastPass = -1;
    private final EntityCrimsonStitcher[] actors = new EntityCrimsonStitcher[3];

    void reset() {
        clock = -24;
        missing = 0;
        crossed.forEach(Set::clear);
        lastPass = -1;
        java.util.Arrays.fill(actors,null);
    }

    void cleared(LairEntranceData data) {
        data.stitchWave++;
        reset();
        clock = -54;
        data.markDirty();
    }

    private boolean spawn(WorldServer world,LairEntranceData data,AxisAlignedBB area) {
        SpiderLairLayout.Section s = data.layout.rooms[1];
        int mid = (s.start+s.end)/2;
        int offset = data.layout.expanded()?4:3;
        float axis = (float)Math.atan2(data.forward.rotateY().getFrontOffsetX(),-data.forward.rotateY().getFrontOffsetZ());
        List<EntityCrimsonStitcher> wave = new ArrayList<>();
        for(int i=0;i<data.stitchWave;i++){
            int x = data.stitchWave==1 || i==2 ? 0 : i==0 ? -offset : offset;
            BlockPos foot=SpiderLairLayout.at(data,x,0,i==2?mid+offset+1:mid);
            if(i==2){
                for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++){
                    BlockPos p=foot.add(u,0,v);
                    if(world.isAirBlock(p))world.setBlockState(p,Blocks.RED_NETHER_BRICK.getDefaultState(),2);
                }
                foot=foot.up();
            }
            EntityCrimsonStitcher mob=new EntityCrimsonStitcher(world);
            mob.setPositionAndRotation(foot.getX()+.5,foot.getY(),foot.getZ()+.5,0,0);
            mob.stage(i,axis,area);
            mob.getEntityData().setInteger(LairRoomEncounters.ROOM,2);
            wave.add(mob);
        }
        Set<UUID> ids=data.occupants.get(1);
        for(EntityCrimsonStitcher mob:wave){
            ids.add(mob.getUniqueID());
            if(!world.spawnEntity(mob)){
                for(EntityCrimsonStitcher other:wave)other.setDead();
                ids.clear();
                return false;
            }
        }
        data.wavesStarted|=2;
        data.markDirty();
        return true;
    }

    private void say(List<EntityPlayer> players,String key,int wave){
        for(EntityPlayer p:players)p.sendStatusMessage(new TextComponentTranslation("necrocraft.stitch."+key,wave),true);
    }

    void tick(WorldServer world,LairEntranceData d){
        AxisAlignedBB box=d.layout.rooms[1].bounds(d);
        List<EntityPlayer> players=world.getEntitiesWithinAABB(EntityPlayer.class,box,
                p->p.isEntityAlive()&&!p.isSpectator()&&!p.isCreative());
        Set<UUID> ids=d.occupants.get(1);
        // A live rotation doesn't reset just because players step outside the room.
        if(players.isEmpty() && (ids.isEmpty() || clock<0))return;
        if(!world.isAreaLoaded(new BlockPos(box.minX,box.minY,box.minZ),new BlockPos(box.maxX-1,box.maxY-1,box.maxZ-1)))return;
        if(d.stitchWave==0){
            // Migrate only the former room-two wave. A cleared save remains cleared.
            if((d.wavesStarted&2)!=0 && ids.isEmpty()){d.stitchWave=4;d.markDirty();return;}
            for(UUID id:ids){Entity old=world.getEntityFromUuid(id);if(old!=null)old.setDead();}
            ids.clear();
            d.stitchWave=1;
            reset();
            d.markDirty();
        }
        if(ids.isEmpty()){
            if(clock < -24){clock++;return;}
            if(!spawn(world,d,box))return;
            say(players,"wave",d.stitchWave);
        }
        java.util.Arrays.fill(actors,null);
        int count=0;
        for(UUID id:ids){
            Entity e=world.getEntityFromUuid(id);
            if(e instanceof EntityCrimsonStitcher && e.isEntityAlive() && ((EntityCrimsonStitcher)e).role()>=0 && ((EntityCrimsonStitcher)e).role()<3){
                EntityCrimsonStitcher st=(EntityCrimsonStitcher)e;
                actors[st.role()]=st;
                count++;
            }
        }
        if(count!=ids.size()){
            if(++missing>60){
                ids.removeIf(id -> {
                    Entity found=world.getEntityFromUuid(id);
                    return found==null || !java.util.Arrays.asList(actors).contains(found);
                });
                reset(); d.markDirty();
            }
            return;
        }
        missing=0;
        if(clock<0){clock++;return;}
        int age=clock++;
        int firstOpen=d.stitchWave*StitchSweep.SLOT;
        int combatTick=age%(firstOpen+StitchSweep.OPEN);
        boolean open=combatTick>=firstOpen;
        int pass=StitchSweep.pass(age);
        if(pass!=lastPass){
            crossed.forEach(Set::clear);
            lastPass=pass;
        }
        if(age==0)say(players,actors[2]==null?"jump":"both",d.stitchWave);
        for(EntityCrimsonStitcher e:actors)if(e!=null){
            e.phase(age,open);
            if(combatTick==firstOpen)e.playSound(SoundEvents.BLOCK_TRIPWIRE_DETACH,.8f,.78f);
            if(age==0)e.playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,1f,e.role()==2?1.5f:.8f);
            if(age==15||age==19)e.playSound(SoundEvents.ENTITY_SNOWBALL_THROW,.95f,age==15?1f:1.28f);
            if(age==StitchSweep.WIND)e.playSound(SoundEvents.BLOCK_TRIPWIRE_ATTACH,1f,1.3f);
            if(age>=StitchSweep.WIND&&!players.isEmpty())strike(e,age,players);
        }
        if(combatTick==firstOpen)say(players,"open",d.stitchWave);
    }

    private void strike(EntityCrimsonStitcher e,int age,List<EntityPlayer> players){
        Set<UUID> alreadyHit = crossed.get(e.role());
        // Substeps prevent a fast thread at the far wall from skipping a player.
        for(int step=0;step<=8;step++){
            StitchSweep sweep=new StitchSweep(e.role(),e.axis(),age+step/8.);
            for(EntityPlayer p:players){
                if(alreadyHit.contains(p.getUniqueID())||!sweep.touches(e,p.getEntityBoundingBox()))continue;
                alreadyHit.add(p.getUniqueID());
                if(e.role()==2 && p.isSneaking() && p.onGround)continue;
                p.attackEntityFrom(DamageSource.causeMobDamage(e),4f);
            }
        }
    }
}
