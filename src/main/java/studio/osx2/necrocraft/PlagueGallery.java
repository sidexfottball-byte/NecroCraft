package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

/** One gate tether per lane. Existing three-lane galleries keep their saved layout. */
final class PlagueGallery {
    static final int END = 23, NEW_LANES=5;
    private static final int ROOF=14;
    static final int[][] STARTS={{-4,19},{4,19},{0,21},{5,15},{-5,15}};
    final BlockPos origin;
    final EnumFacing forward;
    enum Touch { IGNORED, OPEN, WRONG_ORDER }
    final int active;
    final int lanes;
    /** Tethers must be released from the longest to the shortest; older galleries accept any order. */
    final boolean ordered;
    /** After the first release the rest must follow within this many ticks, or every tether pulls tight again. */
    static final int WINDOW = 800;
    private long releasedAt = -1;
    private int used, applied = -1;
    private boolean supported;
    private boolean combat=true, won;
    private UUID incubator;

    private PlagueGallery(BlockPos origin, EnumFacing forward, int active,int lanes,boolean ordered) {
        this.origin = origin;
        this.forward = forward;
        this.active = active;
        this.lanes=lanes;
        this.ordered=ordered;
    }

    static PlagueGallery create(BlockPos origin, EnumFacing forward) {
        return create(origin,forward,NEW_LANES,true);
    }

    private static PlagueGallery create(BlockPos origin,EnumFacing forward,int lanes,boolean ordered) {
        int shift = Math.floorMod((origin.getX() >> 4) + 2 * (origin.getZ() >> 4), 3);
        int mask = 0;
        for (int lane=0;lane<lanes;lane++) mask |= 1 << (3*lane + (lane+shift)%3);
        return new PlagueGallery(origin,forward,mask,lanes,ordered && lanes==NEW_LANES);
    }

    int count() {return lanes*3;}
    int socketY() {return lanes==NEW_LANES?3:2;}
    int x(int i) { return (i/3-lanes/2)*(lanes==NEW_LANES?6:7); }
    static int z(int i) { return 6+6*(i%3); }
    BlockPos at(int x,int y,int z) { return SpiderLairLayout.at(origin,forward,x,y,z); }
    BlockPos socket(int i) { return at(x(i),socketY(),z(i)); }
    int index(BlockPos pos) {
        for (int i=0;i<count();i++) if (socket(i).equals(pos)) return i;
        return -1;
    }
    boolean active(int i) { return (active & 1 << i) != 0; }
    boolean used(int i) { return (used & 1 << i) != 0; }
    /** The real cocoon to release next: longest tether first, left to right on ties. -1 when none is left. */
    int expected() {
        int best=-1;
        for (int i=0;i<count();i++) {
            if (!active(i) || used(i)) continue;
            if (best<0 || z(i)<z(best)) best=i;
        }
        return best;
    }
    Touch touch(int i) {
        if (i < 0 || i >= count() || used(i)) return Touch.IGNORED;
        if (ordered && active(i) && i!=expected()) return Touch.WRONG_ORDER;
        used |= 1 << i;
        return Touch.OPEN;
    }
    void released(long now) { releasedAt = now; }

    /** Pulls the tethers tight when the player takes too long. Returns true when progress was lost. */
    boolean expire(long now) {
        if (!ordered || complete() || progress() == 0) { releasedAt = -1; return false; }
        if (releasedAt < 0) { releasedAt = now; return false; }
        if (now - releasedAt < WINDOW) return false;
        resetProgress();
        releasedAt = -1;
        return true;
    }

    /** A wrong release pulls every tether tight again. */
    void resetProgress() { used=0; applied=-1; releasedAt=-1; }
    boolean trap(int i) { return !active(i); }
    int progress() { return Integer.bitCount(used & active); }
    boolean complete() { return (used & active) == active; }
    boolean cleared() { return complete() && (!QueenDungeons.PLACE_NEW_SPIDERS || !combat || won); }
    boolean owns(UUID id) { return QueenDungeons.PLACE_NEW_SPIDERS && !won && id.equals(incubator); }
    boolean defeat(UUID id) {
        if(!owns(id)) return false;
        won=true;incubator=null;return true;
    }
    AxisAlignedBB fightArea() { return new AxisAlignedBB(at(-15,1,1),at(16,13,END+1)).grow(.75,0,.75); }
    boolean inside(Entity e) { return fightArea().contains(e.getPositionVector().addVector(0,.1,0)); }
    BlockPos nest(EntityPlayer player) {
        BlockPos a=at(-13,1,12),b=at(13,1,12);
        return player.getDistanceSqToCenter(a)>player.getDistanceSqToCenter(b)?a:b;
    }
    boolean tickFight(WorldServer world) {
        if(!QueenDungeons.PLACE_NEW_SPIDERS || !combat || won || !complete()) return false;
        if(world.getDifficulty()==EnumDifficulty.PEACEFUL) { won=true;incubator=null;return true; }
        AxisAlignedBB box=fightArea();
        if(!world.isAreaLoaded(new BlockPos(box.minX,box.minY,box.minZ),new BlockPos(box.maxX,box.maxY,box.maxZ),false)
                || world.getEntitiesWithinAABB(EntityPlayer.class,box,p->p.isEntityAlive() && !p.isCreative() && !p.isSpectator() && inside(p)).isEmpty()) return false;
        if(incubator!=null && world.getEntityFromUuid(incubator)!=null) return false;
        for(int[] start:STARTS) {
            BlockPos pos=at(start[0],1,start[1]);
            if(!ServantAi.safeGround(world,pos)) continue;
            EntityIncubator mob=new EntityIncubator(world);
            mob.attach(this,pos);
            mob.setLocationAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,forward.getOpposite().getHorizontalAngle(),0);
            if(Servants.hasRoom(mob,world,mob.getEntityBoundingBox()) && world.spawnEntity(mob)) {
                incubator=mob.getUniqueID();return true;
            }
        }
        return false;
    }

    void apply(WorldServer world) {
        BlockPos center = at(0,0,13);
        if (applied == used && supported || !world.isAreaLoaded(center.add(-13,0,-13),center.add(13,ROOF,13),false)) return;
        if (!supported) {
            connectToCeiling(world);
            supported = true;
        }
        for (int i=0;i<count();i++) if (used(i)) {
            slack(world,socket(i),LairDecor.GALLERY_COCOON);
            if (active(i)) {
                slack(world,at(x(i),socketY()+1,z(i)),LairDecor.GALLERY_THREAD);
                for (int z=z(i);z<=END;z++) slack(world,at(x(i),socketY()+2,z),LairDecor.GALLERY_THREAD);
            }
        }
        applied = used;
    }

    private void connectToCeiling(WorldServer world) {
        int y = socketY();
        for (int i=0;i<count();i++) {
            int x=x(i), z=z(i);
            if (active(i)) {
                hang(world,x,y+4,END);
            } else {
                BlockPos neck=at(x,y+1,z), upper=neck.up();
                if (world.getBlockState(neck).getBlock()==LairDecor.CHAIN) {
                    if (world.getBlockState(upper).getBlock()==LairDecor.CHAIN) world.setBlockState(upper,Blocks.AIR.getDefaultState(),2);
                    world.setBlockState(neck,LairDecor.GALLERY_HANGER.getDefaultState(),2);
                }
                if (world.getBlockState(neck).getBlock()==LairDecor.GALLERY_HANGER) hang(world,x,y+3,z);
            }
        }
    }

    private void hang(WorldServer world,int x,int y,int z) {
        for (;y<ROOF;y++) {
            BlockPos pos=at(x,y,z);
            IBlockState state=world.getBlockState(pos);
            if (state.getBlock()==LairDecor.CHAIN) continue;
            if (state.getBlock()!=Blocks.AIR && state.getBlock()!=Blocks.WEB) return;
            world.setBlockState(pos,LairDecor.CHAIN.getDefaultState(),2);
        }
    }

    /** Tightens every cocoon and tether again after a reset. */
    void retighten(WorldServer world) {
        for (int i=0;i<count();i++) {
            tighten(world,socket(i),LairDecor.GALLERY_COCOON);
            if (active(i)) {
                tighten(world,at(x(i),socketY()+1,z(i)),LairDecor.GALLERY_THREAD);
                for (int z=z(i);z<=END;z++) tighten(world,at(x(i),socketY()+2,z),LairDecor.GALLERY_THREAD);
            }
        }
    }

    private void tighten(WorldServer world, BlockPos pos, net.minecraft.block.Block block) {
        net.minecraft.block.state.IBlockState s=world.getBlockState(pos);
        if (s.getBlock()==block && s.getValue(LairDecor.GALLERY_LOOSE)) world.setBlockState(pos,s.withProperty(LairDecor.GALLERY_LOOSE,false),2);
    }

    private void slack(WorldServer world, BlockPos pos, net.minecraft.block.Block block) {
        net.minecraft.block.state.IBlockState s=world.getBlockState(pos);
        if (s.getBlock()==block && !s.getValue(LairDecor.GALLERY_LOOSE)) world.setBlockState(pos,s.withProperty(LairDecor.GALLERY_LOOSE,true),2);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Facing",forward.getHorizontalIndex());
        tag.setInteger("Active",active);
        tag.setInteger("Lanes",lanes);
        if (ordered) tag.setBoolean("Ordered",true);
        tag.setInteger("Used",used);
        tag.setBoolean("IncubatorFight",combat);
        tag.setBoolean("IncubatorWon",won);
        if(incubator!=null) tag.setUniqueId("Incubator",incubator);
        return tag;
    }

    static PlagueGallery read(NBTTagCompound tag) {
        int lanes=tag.getInteger("Lanes")==NEW_LANES?NEW_LANES:3;
        int bits=(1<<(lanes*3))-1;
        int mask=tag.getInteger("Active") & bits;
        BlockPos pos = BlockPos.fromLong(tag.getLong("Origin"));
        EnumFacing face = EnumFacing.getHorizontal(tag.getInteger("Facing"));
        boolean ordered=tag.getBoolean("Ordered");
        PlagueGallery room=create(pos,face,lanes,ordered);
        boolean valid=true;
        for(int lane=0;lane<lanes;lane++) valid &= Integer.bitCount((mask>>(lane*3))&7)==1;
        if(valid) room=new PlagueGallery(pos,face,mask,lanes,ordered && lanes==NEW_LANES);
        room.used=tag.getInteger("Used") & bits;
        room.combat=tag.getBoolean("IncubatorFight");room.won=tag.getBoolean("IncubatorWon");
        if(tag.hasUniqueId("Incubator")) room.incubator=tag.getUniqueId("Incubator");
        return room;
    }
}
