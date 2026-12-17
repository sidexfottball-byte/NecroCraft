package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

/** Encounter local to a single V6 floor. Namespaced keys coexist in the floor compound. */
final class SpireSealWaves {
    private static final String P = "Sentinel";
    private static final String TAG = "necrocraft.spire_sentinel_floor";
    private static final int NOTICE = 32, REARRANGE = 235, QUIET = 33, EMPTY_GRACE = 240;
    private static final int RULES=2, TOTAL=3;
    private static final int[][] SPAWN = {{0,-12},{-10,-9},{10,-9},{-11,4},{11,4},{-5,-11},{5,-11}};
    private static final int[][][] COVER = {
            {{-8,-2},{0,-6},{8,-2}},
            {{-8,3},{0,-10},{8,3}}
    };
    private static final IBlockState SLATE = Blocks.NETHER_BRICK.getDefaultState();
    private static final IBlockState LIT = Blocks.RED_NETHER_BRICK.getDefaultState();
    private SpireSealWaves() {}

    static boolean interact(WorldServer w, BlockPos center, NBTTagCompound s,
                            EntityPlayer player, BlockPos pos, EnumHand hand) {
        if (!pos.equals(center.add(0,0,9))) return false;
        if (hand != EnumHand.MAIN_HAND || player.isSpectator()) return true;
        if (w.getDifficulty()==EnumDifficulty.PEACEFUL) {
            say(player,"peaceful");
            return true;
        }
        if (s.getBoolean(P+"Active")) {
            say(player,"progress",s.getInteger(P+"Completed")+1,s.getInteger(P+"Total"));
            return true;
        }
        if (s.getInteger(P+"Total")>0 && s.getInteger(P+"Completed")>=s.getInteger(P+"Total")) return true;
        s.setBoolean(P+"Start",true);
        say(player,"guide");
        if (s.getInteger(P+"Wipes")>=2) say(player,"hint_wardens");
        return true;
    }

    static boolean tick(WorldServer w, BlockPos c, NBTTagCompound s, List<EntityPlayer> members) {
        int completed=s.getInteger(P+"Completed"), total=s.getInteger(P+"Total");
        if (total>0 && completed>=total) return true;
        if(s.getInteger(P+"Rules")<RULES){
            // Preserve a completed legacy room, and leave the saved UUIDs of an in-progress legacy
            // wave alone. After those mobs finish, continue with the corresponding new wave index.
            s.setInteger(P+"Rules",RULES);
            s.setInteger(P+"Total",TOTAL);
            total=TOTAL;
        }
        List<EntityPlayer> live=new ArrayList<>();
        for (EntityPlayer p:members)
            if (p.isEntityAlive() && !p.isSpectator() && inside(c,p)) live.add(p);
        long now=w.getTotalWorldTime();
        if (w.getDifficulty()==EnumDifficulty.PEACEFUL) {
            if (s.getBoolean(P+"Active")) reset(w,c,s);
            return false;
        }
        if (live.isEmpty()) {
            if (!s.getBoolean(P+"Active")) return false;
            if (!s.hasKey(P+"Empty")) s.setLong(P+"Empty",now);
            if (now-s.getLong(P+"Empty")>=EMPTY_GRACE) {
                reset(w,c,s);
                s.setInteger(P+"Wipes",s.getInteger(P+"Wipes")+1);
            }
            return false;
        }
        if (s.hasKey(P+"Empty")) {
            s.removeTag(P+"Empty");
            if (s.getBoolean(P+"Warning")) {
                s.setLong(P+"Shift",now+NOTICE);
                warn(w,c,s,live,NOTICE);
            } else s.setLong(P+"Shift",now+REARRANGE);
        }
        // This dimension also has unloaded void chunks beyond the arena. Only the
        // chunks where a sentinel or a wall can actually appear are needed here.
        ensureSpatialChunks(w,c);

        if (!s.hasKey(P+"Cover")) {
            if (installCover(w,c,0)) s.setInteger(P+"Cover",0);
        }
        if (s.getBoolean(P+"Start") && !s.getBoolean(P+"Active")) {
            s.removeTag(P+"Start");
            if (total==0) {total=TOTAL;s.setInteger(P+"Total",TOTAL);}
            s.setBoolean(P+"Active",true);
            s.setLong(P+"Next",now);
        }
        if (!s.getBoolean(P+"Active")) return false;

        boolean activeWave=s.getTagList(P+"Mobs",8).tagCount()!=0;
        if ((activeWave||s.getBoolean(P+"Warning")) && s.hasKey(P+"Cover") && now>=s.getLong(P+"Shift")) {
            if (!s.getBoolean(P+"Warning")) {
                s.setBoolean(P+"Warning",true);
                s.setLong(P+"Shift",now+NOTICE);
                warn(w,c,s,live,NOTICE);
            } else {
                int old=s.getInteger(P+"Cover"), next=1-old;
                restoreMaterial(w,c,old);
                if (installCover(w,c,next)) {
                    removeCover(w,c,old);
                    s.setInteger(P+"Cover",next);
                    cue(w,c,1.9f,NecromancerFx.WARD,20);
                } else for (EntityPlayer p:live) say(p,"blocked");
                s.removeTag(P+"Warning");
                s.setLong(P+"Shift",now+REARRANGE);
                s.setLong(P+"Quiet",now+QUIET);
            }
        }
        if(!activeWave){
            if(!s.getBoolean(P+"Warning")&&now>=s.getLong(P+"Next")&&now>=s.getLong(P+"Quiet"))
                spawn(w,c,s,live,completed,total,now);
            return false;
        }

        if (now%10!=0 || now<s.getLong(P+"TrackAfter")) return false;
        boolean any=false;
        for (Entity e:tracked(w,c,s)) {
            if (!e.isEntityAlive()) continue;
            any=true;
            if (!inside(c,e)) {
                if (!recover(w,c,e)) {
                    e.setDead(); // A departed stray cannot remain an invisible lock.
                }
            }
        }
        if (any) return false;
        if (s.getBoolean(P+"Warning")) {
            restoreMaterial(w,c,s.getInteger(P+"Cover"));
            s.removeTag(P+"Warning");
        }
        s.removeTag(P+"Mobs");
        s.setInteger(P+"Completed",++completed);
        if (completed>=total) {
            s.removeTag(P+"Active");
            for (EntityPlayer p:live) say(p,"clear");
            return true;
        }
        s.setLong(P+"Next",now+NOTICE+QUIET+12);
        if(s.hasKey(P+"Cover")){
            s.setBoolean(P+"Warning",true);
            s.setLong(P+"Shift",now+NOTICE);
            warn(w,c,s,live,NOTICE);
            for(EntityPlayer p:live)say(p,"between_cover",completed,total);
        } else for(EntityPlayer p:live)say(p,"between",completed,total);
        return false;
    }

    private static void ensureSpatialChunks(WorldServer w,BlockPos c) {
        // A saved warden may be at any wall, not just at a spawn point.
        int span=SpireLayout.WIDTH[SpireLayout.WAVES]+2;
        for(int x=(c.getX()-span)>>4;x<=((c.getX()+span)>>4);x++)
            for(int z=(c.getZ()-span)>>4;z<=((c.getZ()+span)>>4);z++){
                BlockPos p=new BlockPos(x<<4,c.getY(),z<<4);
                if(!w.isBlockLoaded(p,false))w.getChunkFromBlockCoords(p);
            }
    }

    /** Do not begin a telegraph if any of its frames would straddle a cover swap. */
    static boolean mayStartCast(EntitySealWarden e){
        if(!e.getEntityData().hasKey(TAG,4)||Servants.ownerOf(e)!=null)return true;
        if(!(e.world instanceof WorldServer))return false;
        WorldServer w=(WorldServer)e.world;
        BlockPos c=BlockPos.fromLong(e.getEntityData().getLong(TAG));
        NecromancerTower.Tower tower=NecromancerTower.get(w).around(c);
        if(tower==null||!tower.spire()||!inside(c,e))return false;
        NBTTagCompound s=NecromancerSpire.page(tower,SpireLayout.WAVES);
        long now=w.getTotalWorldTime(),shift=s.getLong(P+"Shift");
        if(!s.getBoolean(P+"Active")||s.getBoolean(P+"Warning")||now<s.getLong(P+"Quiet")
                ||shift>0&&now+e.castLength()+4>=shift)return false;
        for(EntitySealWarden other:w.getEntitiesWithinAABB(EntitySealWarden.class,room(c)))
            if(other!=e&&other.isEntityAlive()&&belongs(c,other)&&other.actionTick()>0)return false;
        return true;
    }

    private static int weight(WorldServer w, BlockPos c, List<EntityPlayer> members) {
        Set<UUID> owners=new HashSet<>();
        for (EntityPlayer p:members) owners.add(p.getUniqueID());
        int count=owners.size();
        for (EntityLiving e:w.getEntitiesWithinAABB(EntityLiving.class, room(c))) {
            if (!e.isEntityAlive()) continue;
            UUID id=Servants.ownerOf(e);
            if (id!=null && owners.contains(id) && e instanceof net.minecraft.entity.monster.IMob
                    && (PetOrders.takesCombatOrders(e)||e.getAttackTarget()!=null)) count++;
            else if (e instanceof EntityMercenary) {
                EntityMercenary m=(EntityMercenary)e;
                if (m.state()==EntityMercenary.HIRED && owners.contains(m.leader())) count++;
            }
        }
        return count;
    }

    private static void spawn(WorldServer w, BlockPos c, NBTTagCompound s, List<EntityPlayer> members,
                              int done, int total, long now) {
        NBTTagList ids=new NBTTagList();
        for (Entity e:tracked(w,c,s)) if (e.isEntityAlive()) ids.appendTag(new NBTTagString(e.getUniqueID().toString()));
        int company=weight(w,c,members);
        int support=done>=2?(company>=5?1:0):Math.min(2,Math.max(0,(company-1)/2));
        int count=Math.min(4,1+support);
        for (int i=0; i<SPAWN.length && ids.tagCount()<count; ++i) {
            // The first successful spawn is the named Warden; supports never duplicate the heavy third one.
            EntityLiving e=ids.tagCount()>0||done==0?new EntitySealLamp(w)
                    :done==1?new EntitySealPress(w):new EntitySealTriptych(w);
            BlockPos p=c.add(SPAWN[i][0],0,SPAWN[i][1]);
            e.setLocationAndAngles(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            if (!w.getCollisionBoxes(e,e.getEntityBoundingBox()).isEmpty()
                    || !w.getEntitiesWithinAABB(EntityLivingBase.class,e.getEntityBoundingBox()).isEmpty()) continue;
            e.enablePersistence();
            e.getEntityData().setLong(TAG,c.toLong());
            if (!w.spawnEntity(e)) continue;
            ids.appendTag(new NBTTagString(e.getUniqueID().toString()));
            e.setAttackTarget(members.get(i%members.size()));
            cue(w,p,1.2f,NecromancerFx.SUMMON,24);
        }
        if (ids.tagCount()==0) {
            s.setLong(P+"Next",now+30);
            for (EntityPlayer p:members) say(p,"space");
            return;
        }
        s.setTag(P+"Mobs",ids);
        s.setLong(P+"TrackAfter",now+40);
        s.setLong(P+"Shift",now+REARRANGE);
        String id=done==0?"seal_lamp":done==1?"seal_press":"seal_triptych";
        for (EntityPlayer p:members) say(p,"progress_named",done+1,total,new TextComponentTranslation("entity."+id+".name"));
    }

    private static List<Entity> tracked(WorldServer w, BlockPos c, NBTTagCompound s) {
        List<Entity> found=new ArrayList<>();
        NBTTagList old=s.getTagList(P+"Mobs",8);
        for (int i=0;i<old.tagCount();i++) {
            try {
                Entity e=w.getEntityFromUuid(UUID.fromString(old.getStringTagAt(i)));
                if (belongs(c,e)) found.add(e);
            } catch (IllegalArgumentException ignored) {}
        }
        for (Entity e:w.getEntitiesWithinAABB(EntityLiving.class,room(c).grow(2),e -> belongs(c,e)))
            if (!found.contains(e)) found.add(e);
        return found;
    }

    static boolean tagged(Entity e) { return e.getEntityData().hasKey(TAG,4); }

    static java.util.function.Predicate<EntityLivingBase> retaliationRoom(EntitySealWarden sentry) {
        if (!tagged(sentry)) return null;
        BlockPos c=BlockPos.fromLong(sentry.getEntityData().getLong(TAG));
        return actor -> {
            if (!(sentry.world instanceof WorldServer) || actor.world!=sentry.world || !inside(c,sentry)
                    || !inside(c,actor) || (actor!=sentry && !NecromancerTower.outsideTowerRoster(actor))) return false;
            NecromancerTower.Tower t=NecromancerTower.get(sentry.world).around(c);
            return t!=null && t.spire() && c.equals(SpireLayout.center(t,SpireLayout.WAVES))
                    && NecromancerSpire.page(t,SpireLayout.WAVES).getBoolean(P+"Active");
        };
    }

    private static boolean belongs(BlockPos c, Entity e) {
        return e!=null && e.getEntityData().hasKey(TAG,4) && e.getEntityData().getLong(TAG)==c.toLong();
    }

    private static boolean recover(WorldServer w, BlockPos c, Entity e) {
        for (int[] option:SPAWN) {
            BlockPos p=c.add(option[0],0,option[1]);
            double dx=p.getX()+.5-e.posX, dy=p.getY()-e.posY, dz=p.getZ()+.5-e.posZ;
            AxisAlignedBB box=e.getEntityBoundingBox().offset(dx,dy,dz);
            if (!w.getCollisionBoxes(e,box).isEmpty()
                    || !w.getEntitiesWithinAABB(EntityLivingBase.class,box,x -> x!=e).isEmpty()) continue;
            e.setPositionAndUpdate(p.getX()+.5,p.getY(),p.getZ()+.5);
            return true;
        }
        return false;
    }

    private static AxisAlignedBB room(BlockPos c) {
        int span=SpireLayout.WIDTH[SpireLayout.WAVES];
        return new AxisAlignedBB(c.add(-span,0,-span),c.add(span+1,6,span+1));
    }
    private static boolean inside(BlockPos c, Entity e) {
        // Vanilla AABB.contains is exclusive at minY; feet on the floor have exactly minY.
        return room(c).grow(0,.35,0).contains(e.getPositionVector());
    }

    private static void reset(WorldServer w,BlockPos c,NBTTagCompound s) {
        for (Entity e:tracked(w,c,s)) e.setDead();
        if (s.hasKey(P+"Cover")) restoreMaterial(w,c,s.getInteger(P+"Cover"));
        for (String x:new String[]{"Active","Start","Mobs","TrackAfter","Next","Warning","Shift","Empty","Quiet"}) s.removeTag(P+x);
    }

    private static List<BlockPos> cover(BlockPos c,int variant) {
        List<BlockPos> result=new ArrayList<>();
        for (int[] xy:COVER[variant]) for (int x=-1;x<=1;x++) for (int y=0;y<2;y++)
            result.add(c.add(xy[0]+x,y,xy[1]));
        return result;
    }

    private static boolean installCover(WorldServer w,BlockPos c,int layout) {
        List<BlockPos> cells=cover(c,layout);
        for (BlockPos p:cells) if (!w.isAirBlock(p)
                || !w.getEntitiesWithinAABB(EntityLivingBase.class,new AxisAlignedBB(p).grow(.12)).isEmpty()) return false;
        for (BlockPos p:cells) w.setBlockState(p,SLATE,3);
        return true;
    }

    private static void wear(WorldServer w,BlockPos c,int layout,IBlockState from,IBlockState to) {
        for (BlockPos p:cover(c,layout)) if (w.getBlockState(p)==from) w.setBlockState(p,to,3);
    }
    private static void restoreMaterial(WorldServer w,BlockPos c,int layout) { wear(w,c,layout,LIT,SLATE); }
    private static void removeCover(WorldServer w,BlockPos c,int layout) {
        for (BlockPos p:cover(c,layout))
            if (w.getBlockState(p)==SLATE || w.getBlockState(p)==LIT) w.setBlockToAir(p);
    }

    private static void warn(WorldServer w,BlockPos c,NBTTagCompound s,List<EntityPlayer> members,int duration) {
        int old=s.getInteger(P+"Cover");
        wear(w,c,old,SLATE,LIT);
        for (int[] xy:COVER[1-old]) cue(w,c.add(xy[0],0,xy[1]),1.75f,NecromancerFx.WARD,duration);
        NecromancerSounds.play(w,c,"cast_charge",.9f);
        for (EntityPlayer p:members) say(p,"warning");
    }
    private static void cue(WorldServer w,BlockPos p,float scale,int kind,int duration) {
        NecromancerFx.emit(w,kind,p.getX()+.5,p.getY()+.10,p.getZ()+.5,0,scale,duration);
    }
    private static void say(EntityPlayer p,String key,Object... values) {
        p.sendStatusMessage(new TextComponentTranslation("necrocraft.spire.sentinels."+key,values),true);
    }
}
