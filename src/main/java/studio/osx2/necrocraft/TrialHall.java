package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** Separate, non-destructive rooms for old and new lairs. Runtime attempts never persist. */
final class TrialHall {
    final BlockPos origin;
    final boolean mirror;
    final Lane[] lanes=new Lane[TrialHallLayout.LANES];
    private static final IBlockState FLOOR=Blocks.PURPUR_BLOCK.getDefaultState(), TRIM=Blocks.OBSIDIAN.getDefaultState(),
            LIGHT=Blocks.SEA_LANTERN.getDefaultState(), ROOF=Blocks.GLASS.getDefaultState();

    TrialHall(BlockPos origin,boolean mirror) {
        this.origin=origin;this.mirror=mirror;
        for(int i=0;i<lanes.length;i++) lanes[i]=new Lane(i,origin.add(TrialHallLayout.x(i),0,TrialHallLayout.z(i)));
    }

    /** Underground the two halls hang over the Queen's lair, one above the other. */
    private static final int BURIED_MIRROR=34, BURIED_SELECTION=46;

    static TrialHall build(WorldServer w,BlockPos base,boolean mirror) {
        boolean buried=QueenDungeonBuilder.buries(w);
        int y=buried?mirror?BURIED_MIRROR:BURIED_SELECTION:mirror?223:242;
        // Underground another lair may be in the way, so the places beside it are tried as well.
        int[][] shifts=buried?new int[][]{{0,0},{96,0},{-96,0},{0,96},{0,-96},{96,96},{-96,-96}}:new int[][]{{0,0}};
        for(int[] shift:shifts) {
            BlockPos c=new BlockPos(base.getX()+shift[0],y,base.getZ()+shift[1]);
            if(free(w,c,buried)) return fill(w,c,mirror,buried);
        }
        return null;
    }

    private static boolean free(WorldServer w,BlockPos c,boolean buried) {
        int r=TrialHallLayout.HALF,h=TrialHallLayout.HEIGHT,skin=buried?1:0;
        BlockPos min=c.add(-r-skin,-1-skin,-r-skin),max=c.add(r-1+skin,h+skin,r-1+skin);
        if(max.getY()>=w.getActualHeight() || !w.getWorldBorder().contains(min) || !w.getWorldBorder().contains(max)) return false;
        if(QueenDungeons.intersectsExisting(w,new AxisAlignedBB(min,max.add(1,1,1)))) return false;
        if(buried && !w.getEntitiesWithinAABB(net.minecraft.entity.player.EntityPlayer.class,new AxisAlignedBB(min,max.add(1,1,1))).isEmpty()) return false;
        for(BlockPos p:BlockPos.getAllInBoxMutable(min,max))
            if(buried?QueenDungeonBuilder.lived(w,p,w.getBlockState(p)):!w.isAirBlock(p)) return false;
        return true;
    }

    private static TrialHall fill(WorldServer w,BlockPos c,boolean mirror,boolean buried) {
        int r=TrialHallLayout.HALF,h=TrialHallLayout.HEIGHT;
        if(buried) {
            IBlockState rock=Blocks.STONE.getDefaultState(),air=Blocks.AIR.getDefaultState();
            for(int x=-r-1;x<=r;x++) for(int z=-r-1;z<=r;z++) for(int y=-2;y<=h+1;y++) {
                boolean skin=x<-r || x>=r || z<-r || z>=r || y<-1 || y>h;
                if(skin || y>=0 && y<h) w.setBlockState(c.add(x,y,z),skin?rock:air,2);
            }
        }
        for(int x=-r;x<r;x++) for(int z=-r;z<r;z++) {
            boolean wall=TrialHallLayout.divider(x,z) || buried && (x==-r || x==r-1 || z==-r || z==r-1);
            w.setBlockState(c.add(x,-1,z),wall?TRIM:x%6==2 && z%6==2 || x%6==-4 && z%6==-4?LIGHT:FLOOR,2);
            // No sky to look at underground, so the glass roof gives way to lamps set in stone.
            w.setBlockState(c.add(x,h,z),wall?TRIM:!buried?ROOF:x%8==0 && z%8==0?LIGHT:FLOOR,2);
            if(wall) for(int y=0;y<h;y++) w.setBlockState(c.add(x,y,z),y==3 && (x+z)%5==0?LIGHT:TRIM,2);
        }
        return new TrialHall(c,mirror);
    }

    boolean contains(BlockPos p) { return TrialHallLayout.contains(p.getX()-origin.getX(),p.getY()-origin.getY(),p.getZ()-origin.getZ()); }
    AxisAlignedBB bounds() {
        int r=TrialHallLayout.HALF;
        return new AxisAlignedBB(origin.add(-r,-1,-r),origin.add(r,TrialHallLayout.HEIGHT+1,r));
    }
    int laneAt(Entity e) { return TrialHallLayout.laneAt(e.posX-origin.getX(),e.posY-origin.getY(),e.posZ-origin.getZ()); }

    void enter(WorldServer w,QueenDungeons.Site site,EntityPlayerMP p) {
        if(!eligible(p)) return;
        for(Lane lane:lanes) {
            if(lane.occupied(w,this)) continue;
            BlockPos landing=lane.center.offset(site.facing().getOpposite(),mirror?5:12);
            Vec3d target=landing(w,p,landing);
            if(target==null) continue;
            lane.ensure(w,site,this);
            if(!loaded(w,lane.exit) || mirror && !loaded(w,lane.reflection) || !mirror && !lane.selectionReady(w)) continue;
            lane.reset();
            lane.visitor=p;
            move(p,target);
            if(mirror) lane.reflection.start(p);
            else lane.selection.start(w,p);
            return;
        }
        EntityEchoVault.tell(p,"trial_hall_busy");
    }

    void tick(WorldServer w,QueenDungeons.Site site) {
        boolean[] needed=new boolean[lanes.length];
        for(net.minecraft.entity.player.EntityPlayer p:w.playerEntities) {
            int n=laneAt(p);
            if(n>=0) needed[n]=true;
        }
        for(Lane lane:lanes) {
            if(!lane.occupied(w,this)) lane.reset();
            if(needed[lane.index]) lane.ensure(w,site,this);
        }
    }

    void exit(WorldServer w,QueenDungeons.Site site,EntityPlayerMP p,Lane lane) {
        if(laneAt(p)!=lane.index) return;
        BlockPos home=mirror?(site.mirror==null?site.home:site.mirror.getPosition()).offset(site.facing().getOpposite(),3):site.echoCenter;
        Vec3d dest=landing(w,p,home);
        if(dest==null && mirror) dest=landing(w,p,site.entry);
        if(dest==null) {EntityEchoVault.tell(p,"blocked");return;}
        if(lane.visitor==p) lane.reset();
        move(p,dest);
    }

    static boolean eligible(EntityPlayerMP p) {
        return p!=null && p.isEntityAlive() && !p.isSpectator() && !p.isCreative() && !p.isRiding()
                && p.getServer().getPlayerList().getPlayerByUUID(p.getUniqueID())==p;
    }
    private static boolean loaded(WorldServer w,Entity e) { return e!=null && !e.isDead && w.getEntityByID(e.getEntityId())==e; }
    private static Vec3d landing(WorldServer w,EntityPlayerMP p,BlockPos target) {
        for(int radius=0;radius<=3;radius++) for(int x=-radius;x<=radius;x++) for(int z=-radius;z<=radius;z++) {
            if(Math.max(Math.abs(x),Math.abs(z))!=radius) continue;
            BlockPos b=target.add(x,0,z);
            if(!w.getWorldBorder().contains(b) || !w.getBlockState(b.down()).isSideSolid(w,b.down(),EnumFacing.UP)
                    || w.getBlockState(b.down()).getBlock()==Blocks.MAGMA || !w.isAirBlock(b) || !w.isAirBlock(b.up())) continue;
            Vec3d v=new Vec3d(b).addVector(.5,0,.5);
            AxisAlignedBB body=p.getEntityBoundingBox().offset(v.x-p.posX,v.y-p.posY,v.z-p.posZ);
            if(!w.collidesWithAnyBlock(body) && !w.containsAnyLiquid(body)
                    && w.getEntitiesWithinAABBExcludingEntity(p,body).stream().noneMatch(e -> e instanceof net.minecraft.entity.EntityLivingBase)) return v;
        }
        return null;
    }
    private static void move(EntityPlayerMP p,Vec3d dst) {
        p.connection.setPlayerLocation(dst.x,dst.y,dst.z,p.rotationYaw,p.rotationPitch);
        p.motionX=p.motionY=p.motionZ=0;p.fallDistance=0;
    }

    static final class Lane {
        final int index;
        final BlockPos center;
        final EntityEchoVault[] fixtures=new EntityEchoVault[4];
        final FinalSelectionRun selection=new FinalSelectionRun();
        EntityPlayerMP visitor;
        EntityEchoVault exit;
        EntityMirrorTrial reflection;
        Lane(int index,BlockPos center) {this.index=index;this.center=center;}
        boolean occupied(WorldServer w,TrialHall hall) {
            if(eligible(visitor) && visitor.world==w && hall.laneAt(visitor)==index) return true;
            for(net.minecraft.entity.player.EntityPlayer p:w.playerEntities)
                if(p.isEntityAlive() && !p.isSpectator() && hall.laneAt(p)==index) return true;
            return false;
        }
        void reset() {
            visitor=null;selection.clear();
            if(reflection!=null && !reflection.isDead) reflection.reset();
        }
        boolean selectionReady(WorldServer w) {
            for(EntityEchoVault fixture:fixtures) if(!loaded(w,fixture)) return false;
            return true;
        }
        void ensure(WorldServer w,QueenDungeons.Site s,TrialHall hall) {
            EnumFacing f=s.facing();
            if(!loaded(w,exit)) exit=EntityEchoVault.roomFixture(w,s,hall,this,EntityEchoVault.TRIAL_EXIT,center.offset(f,-15));
            if(hall.mirror) {
                if(!loaded(w,reflection)) reflection=EntityMirrorTrial.roomFixture(w,s,hall,this,center);
            } else for(int i=0;i<fixtures.length;i++) if(!loaded(w,fixtures[i])) {
                int role=FinalSelection.START+i;
                BlockPos pos=center.offset(f,FinalSelection.hallDepth(role)).offset(f.rotateY(),FinalSelection.hallSide(role));
                fixtures[i]=EntityEchoVault.roomFixture(w,s,hall,this,role,pos);
            }
        }
    }
}
