package studio.osx2.necrocraft;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;

final class PlagueSpiderWave {
    static final String SITE="NecroPlagueWaveSite", INDEX="NecroPlagueWaveIndex";
    static final int ROUNDS=3;
    private static final int ARRIVAL_INTERVAL=20;
    static final int[][] PADS={{-6,13},{6,13},{-6,18},{6,18},{0,16},{-3,10},{3,10},{0,20},{-9,15},{9,15},
            {-4,8},{4,8},{-8,6},{8,6},{0,9},{0,6},
            {-12,3},{-6,3},{0,3},{6,3},{12,3},{-12,9},{12,9},{-12,15},{12,15},{-12,21},{12,21}};
    static final int[][] OVERFLOW_PADS={{-12,21},{-6,21},{0,21},{6,21},{12,21},{-12,15},{12,15},
            {-12,9},{12,9},{-12,3},{12,3}};
    enum Kind {
        FOYER(4,false,EntityIncubator::new),
        PUMP(4,true,EntityAcidSpider::new),
        GALLERY(0,true,EntityParasiteSpider::new),
        OSSUARY(4,true,EntityCrystalSpider::new),
        OVERFLOW(5,true,EntityScorpionSpider::new);

        final int oldCount;
        final boolean afterPuzzle;
        final Function<World,EntityLiving> create;
        Kind(int oldCount,boolean afterPuzzle,Function<World,EntityLiving> create) {
            this.oldCount=oldCount;this.afterPuzzle=afterPuzzle;this.create=create;
        }
    }

    private static final Kind[] OVERFLOW_ORDER={Kind.FOYER,Kind.GALLERY,Kind.PUMP,Kind.OSSUARY,
            Kind.OVERFLOW,Kind.OVERFLOW,Kind.OVERFLOW};
    private static final Kind[] LEGACY_OVERFLOW_ORDER={Kind.OVERFLOW,Kind.FOYER,Kind.GALLERY,
            Kind.PUMP,Kind.OSSUARY,Kind.OVERFLOW};

    final Kind kind;
    final AxisAlignedBB bounds;
    private final BlockPos origin,min,max;
    private final EnumFacing forward;
    private final Map<UUID,Member> living=new LinkedHashMap<>();
    private int issued, round=1;
    private long nextArrival;
    private boolean legacyOverflow;

    private static final class Member {
        BlockPos pos;
        int missing;
        final boolean trap;
        Member(BlockPos pos,boolean trap) {this.pos=pos;this.trap=trap;}
    }

    PlagueSpiderWave(Kind kind,BlockPos origin,EnumFacing forward,AxisAlignedBB bounds) {
        this.kind=kind;this.origin=origin;this.forward=forward;this.bounds=bounds;
        min=new BlockPos(bounds.minX,bounds.minY-1,bounds.minZ);
        max=new BlockPos(bounds.maxX-1,bounds.maxY-1,bounds.maxZ-1);
    }

    boolean done() {return kind==Kind.GALLERY || issued>=roundLimit(ROUNDS) && living.isEmpty();}
    boolean tracks(UUID id) {return living.containsKey(id);}
    boolean defeat(UUID id) {return living.remove(id)!=null;}
    void completed() {issued=roundLimit(ROUNDS);round=ROUNDS;living.clear();}

    int roundLimit(int round) {
        if(kind==Kind.GALLERY) return 0;
        return kind==Kind.OVERFLOW && !legacyOverflow ? (round==1?2:round==2?4:7) : round*(round+1)/2;
    }

    int nextSpawnRound(int round,int issued,boolean hasWaveSurvivors) {
        if(kind==Kind.GALLERY) return 0;
        if(issued<roundLimit(round)) return round;
        return round<ROUNDS && !hasWaveSurvivors ? round+1 : 0;
    }

    boolean tick(WorldServer world,boolean unlocked,boolean puzzle) {
        if(done() && living.isEmpty() || !unlocked || kind.afterPuzzle && !puzzle && living.isEmpty()) return false;
        if(world.getDifficulty()==EnumDifficulty.PEACEFUL) {
            if(!puzzle && kind!=Kind.FOYER) return false;
            for(UUID id:living.keySet()) {
                Entity mob=world.getEntityFromUuid(id);
                if(mob!=null) mob.setDead();
            }
            completed();return true;
        }
        if(living.isEmpty() || !world.isAreaLoaded(min,max,false)) return false;
        boolean changed=false;
        for(Iterator<Map.Entry<UUID,Member>> it=living.entrySet().iterator();it.hasNext();) {
            Map.Entry<UUID,Member> entry=it.next();
            Member member=entry.getValue();
            Entity mob=world.getEntityFromUuid(entry.getKey());
            if(mob==null || !mob.isEntityAlive()) {
                if(world.isBlockLoaded(member.pos,false) && ++member.missing>=6) {
                    it.remove();if(!member.trap && kind!=Kind.OVERFLOW) issued--;changed=true;
                }
                continue;
            }
            member.missing=0;
            if(!bounds.contains(mob.getPositionVector().addVector(0,.1,0)) && mob instanceof EntityLiving) {
                BlockPos safe=landing(world,(EntityLiving)mob,issued);
                if(safe!=null) mob.setPositionAndUpdate(safe.getX()+.5,safe.getY(),safe.getZ()+.5);
            }
            if(!member.pos.equals(mob.getPosition())) {member.pos=mob.getPosition();changed=true;}
        }
        return changed;
    }

    boolean spawnNext(WorldServer world,BlockPos home,boolean unlocked,boolean puzzle) {
        long now=world.getTotalWorldTime();
        if(issued>=roundLimit(ROUNDS) || now<nextArrival || !unlocked || kind.afterPuzzle && !puzzle
                || world.getDifficulty()==EnumDifficulty.PEACEFUL) return false;
        int nextRound=nextSpawnRound(round,issued,living.values().stream().anyMatch(member->!member.trap));
        if(nextRound==0) return false;
        EntityPlayer player=world.playerEntities.stream().filter(p->p.isEntityAlive() && !p.isCreative() && !p.isSpectator()
                && bounds.contains(p.getPositionVector().addVector(0,.1,0))).findFirst().orElse(null);
        if(player==null || !world.isAreaLoaded(min,max,false)) return false;

        EntityLiving mob=memberKind(issued).create.apply(world);
        BlockPos pos=landing(world,mob,issued);
        if(pos==null || !spawn(world,home,mob,pos,false)) return false;
        if(issued==0 || nextRound!=round) {
            int waveSize=roundLimit(nextRound)-(nextRound==1?0:roundLimit(nextRound-1));
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.plague.wave",nextRound,ROUNDS,waveSize),true);
        }
        issued++;
        round=nextRound;
        nextArrival=now+ARRIVAL_INTERVAL;
        return true;
    }

    Kind memberKind(int slot) {
        if(kind!=Kind.OVERFLOW) return kind;
        return (legacyOverflow?LEGACY_OVERFLOW_ORDER:OVERFLOW_ORDER)[slot];
    }

    boolean hatch(WorldServer world,BlockPos home,BlockPos socket) {
        if(kind!=Kind.GALLERY || world.getDifficulty()==EnumDifficulty.PEACEFUL) return false;
        EntityLiving mob=kind.create.apply(world);
        for(BlockPos pos:new BlockPos[]{socket.down(),socket.down().offset(forward),
                socket.down().offset(forward.getOpposite()),socket.down(2)}) {
            if(fits(world,mob,pos)) return spawn(world,home,mob,pos,true);
        }
        BlockPos fallback=landing(world,mob,living.size());
        return fallback!=null && spawn(world,home,mob,fallback,true);
    }

    private boolean spawn(WorldServer world,BlockPos home,EntityLiving mob,BlockPos pos,boolean trap) {
        EnumFacing heading=kind==Kind.OVERFLOW?forward:forward.getOpposite();
        mob.setLocationAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,heading.getHorizontalAngle(),0);
        mob.enablePersistence();
        mob.getEntityData().setLong(SITE,home.toLong());
        mob.getEntityData().setInteger(INDEX,kind.ordinal());
        UUID id=mob.getUniqueID();
        living.put(id,new Member(pos,trap));
        if(world.spawnEntity(mob)) return true;
        living.remove(id);
        return false;
    }

    private BlockPos landing(WorldServer world,EntityLiving mob,int slot) {
        int[][] pads=kind==Kind.OVERFLOW?OVERFLOW_PADS:PADS;
        for(int i=0;i<pads.length;i++) {
            int[] p=pads[(slot+i)%pads.length];
            BlockPos feet=SpiderLairLayout.at(origin,forward,p[0],1,p[1]);
            if(ServantAi.safeGround(world,feet) && fits(world,mob,feet)) return feet;
        }
        return null;
    }

    private boolean fits(WorldServer world,EntityLiving mob,BlockPos feet) {
        if(!bounds.contains(new Vec3d(feet).addVector(.5,.2,.5))) return false;
        AxisAlignedBB moved=mob.getEntityBoundingBox().offset(feet.getX()+.5-mob.posX,feet.getY()-mob.posY,feet.getZ()+.5-mob.posZ);
        return Servants.hasRoom(mob,world,moved) && world.getEntitiesWithinAABB(EntityLiving.class,moved).isEmpty();
    }

    void read(NBTTagCompound tag) {
        NBTTagList list=tag.getTagList("Living",Constants.NBT.TAG_COMPOUND);
        issued=0;round=1;nextArrival=0;legacyOverflow=false;living.clear();
        if(kind==Kind.OVERFLOW && !tag.getBoolean("MixedOverflow")) {
            if(tag.getInteger("Issued")>=kind.oldCount && list.tagCount()==0) completed();
            return;
        }
        if(!tag.getBoolean("CurrentKinds") && kind==Kind.FOYER) {
            if(tag.getInteger("Issued")>=5 && list.tagCount()==0) completed();
            return;
        }
        boolean layered=tag.hasKey("Round",Constants.NBT.TAG_INT);
        int savedIssued=tag.getInteger("Issued");
        // Keep the original lineup for encounters already underway, without reopening cleared rooms.
        if(kind==Kind.OVERFLOW) {
            if(!tag.getBoolean("ScorpionFinale") && savedIssued>0) {
                if(list.tagCount()==0 && savedIssued>=(layered?LEGACY_OVERFLOW_ORDER.length:kind.oldCount)) {
                    completed();return;
                }
                legacyOverflow=true;
            } else legacyOverflow=tag.getBoolean("LegacyOverflow");
        }
        issued=Math.max(0,Math.min(layered?roundLimit(ROUNDS):kind.oldCount,savedIssued));
        for(int i=0;i<list.tagCount();i++) {
            NBTTagCompound row=list.getCompoundTagAt(i);
            boolean trap=row.getBoolean("Trap");
            // Stale wave mobs are rejected when their chunks load; trap hatchlings stay tracked.
            if(row.hasUniqueId("Id") && (kind!=Kind.GALLERY || trap))
                living.put(row.getUniqueId("Id"),new Member(BlockPos.fromLong(row.getLong("Pos")),trap));
        }
        if(layered) {
            round=Math.max(1,Math.min(ROUNDS,tag.getInteger("Round")));
            nextArrival=tag.getLong("NextArrival");
        } else if(issued>=kind.oldCount && living.isEmpty()) completed();
        else while(round<ROUNDS && issued>roundLimit(round)) round++;
    }

    NBTTagCompound write() {
        NBTTagCompound tag=new NBTTagCompound();NBTTagList list=new NBTTagList();
        tag.setInteger("Issued",issued);
        tag.setInteger("Round",round);
        tag.setLong("NextArrival",nextArrival);
        tag.setBoolean("CurrentKinds",true);
        if(kind==Kind.OVERFLOW) {
            tag.setBoolean("MixedOverflow",true);
            tag.setBoolean("ScorpionFinale",true);
            tag.setBoolean("LegacyOverflow",legacyOverflow);
        }
        for(Map.Entry<UUID,Member> entry:living.entrySet()) {
            NBTTagCompound row=new NBTTagCompound();
            row.setUniqueId("Id",entry.getKey());row.setLong("Pos",entry.getValue().pos.toLong());list.appendTag(row);
            row.setBoolean("Trap",entry.getValue().trap);
        }
        tag.setTag("Living",list);return tag;
    }
}
