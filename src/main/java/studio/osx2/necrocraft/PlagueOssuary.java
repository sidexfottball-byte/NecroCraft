package studio.osx2.necrocraft;

import java.util.Random;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

/** The covered wall panels are stable within one room, but their contents vary between rooms. */
final class PlagueOssuary {
    static final int COUNT = 12, TARGETS = 3;
    static final int[][] STARTS={{0,19},{-4,17},{4,17},{0,12}};
    enum Result { REVEALED, WRONG, ALREADY, MATCH }
    final BlockPos origin;
    final EnumFacing forward;
    private final int[] glyphs = {0,1,2,3,4,5,3,4,5,3,4,5};
    private int uncovered, step;
    private boolean combat=true, won;
    private UUID guardian;

    PlagueOssuary(BlockPos origin, EnumFacing forward) {
        this.origin = origin;
        this.forward = forward;
        Random random = new Random(origin.toLong() ^ 0x51D3C72BL);
        for (int i=COUNT-1; i>0; i--) {
            int j=random.nextInt(i+1), temp=glyphs[i];
            glyphs[i]=glyphs[j]; glyphs[j]=temp;
        }
    }

    static int x(int i) { return i < 4 ? -18 : i < 8 ? 18 : (i-8)*4+(i<10 ? -8 : -4); }
    static int z(int i) { return i<8 ? 4+5*(i%4) : 24; }
    EnumFacing facing(int i) { return i<4 ? forward.rotateY() : i<8 ? forward.rotateYCCW() : forward.getOpposite(); }
    BlockPos panel(int i) { return SpiderLairLayout.at(origin,forward,x(i),2,z(i)); }
    int index(BlockPos pos) {
        for (int i=0; i<COUNT; i++) if (panel(i).equals(pos)) return i;
        return -1;
    }
    int glyph(int i) { return glyphs[i]; }
    boolean revealed(int i) { return (uncovered & 1<<i) != 0; }
    boolean accepted(int i) { return glyph(i)<step; }
    int progress() { return step; }
    boolean complete() { return step==TARGETS; }
    boolean cleared() { return complete() && (!combat || won); }
    boolean owns(UUID id) { return combat && !won && id.equals(guardian); }
    boolean defeat(UUID id) {
        if(!complete() || !owns(id)) return false;
        won=true;guardian=null;return true;
    }
    BlockPos at(int x,int y,int z) { return SpiderLairLayout.at(origin,forward,x,y,z); }
    AxisAlignedBB fightArea() { return new AxisAlignedBB(at(-18,1,1),at(18,13,24)).grow(.75,0,.75); }
    boolean inside(Entity e) { return fightArea().contains(e.getPositionVector().addVector(0,.1,0)); }
    boolean tickFight(WorldServer world) {
        if(!complete() || !combat || won) return false;
        if(world.getDifficulty()==EnumDifficulty.PEACEFUL) { won=true;guardian=null;return true; }
        AxisAlignedBB box=fightArea();
        if(!world.isAreaLoaded(new BlockPos(box.minX,box.minY,box.minZ),new BlockPos(box.maxX,box.maxY,box.maxZ),false)
                || world.getEntitiesWithinAABB(EntityPlayer.class,box,p->EntityCrystalSpider.fighter(p) && inside(p)).isEmpty()) return false;
        if(guardian!=null && world.getEntityFromUuid(guardian)!=null) return false;
        for(int[] start:STARTS) {
            BlockPos pos=at(start[0],1,start[1]);
            if(!ServantAi.safeGround(world,pos)) continue;
            EntityCrystalSpider mob=new EntityCrystalSpider(world);
            mob.attach(this,pos);
            mob.setLocationAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,forward.getOpposite().getHorizontalAngle(),0);
            if(Servants.hasRoom(mob,world,mob.getEntityBoundingBox()) && world.spawnEntity(mob)) {
                guardian=mob.getUniqueID();return true;
            }
        }
        return false;
    }

    Result touch(int i) {
        if (!revealed(i)) { uncovered |= 1<<i; return Result.REVEALED; }
        if (accepted(i) || complete()) return Result.ALREADY;
        if (glyph(i)!=step) return Result.WRONG;
        step++;
        return Result.MATCH;
    }

    IBlockState state(int i) {
        return LairDecor.onWall(LairDecor.glyph(glyph(i)),facing(i)).withProperty(LairDecor.MURAL_STATE,
                !revealed(i) ? 1 : accepted(i) ? 2 : 0);
    }

    void apply(WorldServer world) {
        for (int i=0;i<COUNT;i++) {
            BlockPos pos=panel(i);
            if (!world.isBlockLoaded(pos,false)) continue;
            IBlockState expected=state(i), current=world.getBlockState(pos);
            Block glyph=expected.getBlock();
            if (current!=expected && current.getBlock()==glyph) world.setBlockState(pos,expected,2);
        }
    }

    NBTTagCompound write() {
        NBTTagCompound tag=new NBTTagCompound();
        tag.setLong("Origin",origin.toLong());
        tag.setInteger("Facing",forward.getHorizontalIndex());
        tag.setInteger("Uncovered",uncovered);
        tag.setInteger("Step",step);
        tag.setBoolean("CrystalFight",combat);
        tag.setBoolean("CrystalWon",won);
        if(guardian!=null) tag.setUniqueId("CrystalGuardian",guardian);
        return tag;
    }
    static PlagueOssuary read(NBTTagCompound tag) {
        PlagueOssuary room=new PlagueOssuary(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Facing")));
        room.uncovered=tag.getInteger("Uncovered") & ((1<<COUNT)-1);
        room.step=Math.max(0,Math.min(TARGETS,tag.getInteger("Step")));
        // Already solved old rooms stay open; unsolved ones get the new encounter.
        room.combat=tag.hasKey("CrystalFight")?tag.getBoolean("CrystalFight"):!room.complete();
        room.won=tag.getBoolean("CrystalWon");
        if(tag.hasUniqueId("CrystalGuardian")) room.guardian=tag.getUniqueId("CrystalGuardian");
        return room;
    }
}
