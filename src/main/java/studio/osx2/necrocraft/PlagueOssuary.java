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
    static final int FADE_TICKS = 240;
    private int uncovered, step, mistakes;
    private boolean combat=true, won;
    /** Revealed panels cover themselves again after a while, so positions have to be remembered. */
    private boolean fading=true;
    private final long[] shownAt = new long[COUNT];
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
    private static final int[][] ORDERS = {{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}};
    /** The three target glyphs in the order they must be chosen. Older rooms always use fang, paw, skull. */
    int[] order() {
        return fading ? ORDERS[Math.floorMod((int)(origin.toLong()*31+(origin.toLong()>>>32)),ORDERS.length)] : ORDERS[0];
    }
    /** Position of a glyph in the required order, or a large number for decoys. */
    int rank(int glyph) {
        int[] order=order();
        for (int i=0;i<order.length;i++) if (order[i]==glyph) return i;
        return 99;
    }
    net.minecraft.util.text.ITextComponent riddle() {
        if (!fading) return new net.minecraft.util.text.TextComponentTranslation("necrocraft.ossuary.riddle");
        int[] order=order();
        return new net.minecraft.util.text.TextComponentTranslation("necrocraft.ossuary.riddle_ordered",
                new net.minecraft.util.text.TextComponentTranslation("necrocraft.ossuary.clue."+order[0]),
                new net.minecraft.util.text.TextComponentTranslation("necrocraft.ossuary.clue."+order[1]),
                new net.minecraft.util.text.TextComponentTranslation("necrocraft.ossuary.clue."+order[2]));
    }
    boolean revealed(int i) { return (uncovered & 1<<i) != 0; }
    boolean accepted(int i) { return rank(glyph(i))<step; }
    int progress() { return step; }
    boolean complete() { return step==TARGETS; }
    boolean cleared() { return complete() && (!QueenDungeons.PLACE_NEW_SPIDERS || !combat || won); }
    boolean owns(UUID id) { return QueenDungeons.PLACE_NEW_SPIDERS && combat && !won && id.equals(guardian); }
    boolean defeat(UUID id) {
        if(!complete() || !owns(id)) return false;
        won=true;guardian=null;return true;
    }
    BlockPos at(int x,int y,int z) { return SpiderLairLayout.at(origin,forward,x,y,z); }
    AxisAlignedBB fightArea() { return new AxisAlignedBB(at(-18,1,1),at(18,13,24)).grow(.75,0,.75); }
    boolean inside(Entity e) { return fightArea().contains(e.getPositionVector().addVector(0,.1,0)); }
    boolean tickFight(WorldServer world) {
        if(!QueenDungeons.PLACE_NEW_SPIDERS || !complete() || !combat || won) return false;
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
        if (rank(glyph(i))!=step) return Result.WRONG;
        step++;
        return Result.MATCH;
    }

    boolean fading() { return fading; }

    /** Covers panels that have been open too long. Returns true when anything changed. */
    boolean fade(long now) {
        if (!fading) return false;
        boolean changed=false;
        for (int i=0;i<COUNT;i++) {
            if (!revealed(i) || accepted(i)) { shownAt[i]=0; continue; }
            if (shownAt[i]==0) shownAt[i]=now;
            else if (now-shownAt[i]>=FADE_TICKS) {
                uncovered&=~(1<<i);
                shownAt[i]=0;
                changed=true;
            }
        }
        return changed;
    }

    boolean penalizeMistake() {
        if (step==0 || ++mistakes<2) return false;
        step=0;
        mistakes=0;
        return true;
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
        if (fading) tag.setBoolean("Fading",true);
        tag.setInteger("Step",step);
        tag.setBoolean("CrystalFight",combat);
        tag.setBoolean("CrystalWon",won);
        if(guardian!=null) tag.setUniqueId("CrystalGuardian",guardian);
        return tag;
    }
    static PlagueOssuary read(NBTTagCompound tag) {
        PlagueOssuary room=new PlagueOssuary(BlockPos.fromLong(tag.getLong("Origin")),EnumFacing.getHorizontal(tag.getInteger("Facing")));
        room.fading=tag.getBoolean("Fading");
        room.uncovered=tag.getInteger("Uncovered") & ((1<<COUNT)-1);
        room.step=Math.max(0,Math.min(TARGETS,tag.getInteger("Step")));
        // Already solved old rooms stay open; unsolved ones get the new encounter.
        room.combat=tag.hasKey("CrystalFight")?tag.getBoolean("CrystalFight"):!room.complete();
        room.won=tag.getBoolean("CrystalWon");
        if(tag.hasUniqueId("CrystalGuardian")) room.guardian=tag.getUniqueId("CrystalGuardian");
        return room;
    }
}
