package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

final class AbyssRoomPuzzles {
    static final int MIRROR_HALL=0, RUNE_HALL=AbyssBoulderRoom.STAGE, LAMP_HALL=AbyssHammerAlcove.STAGE;

    /** Mirror hall layout: beam sources, receivers and every rotating mirror, in hall-local coordinates. */
    static final class Optics {
        final BlockPos[] sources, receivers, mirrors;
        final EnumFacing[] sourceFacing, receiverFacing, initial, solution;
        final int[] turns;

        Optics(BlockPos[] sources,EnumFacing[] sourceFacing,BlockPos[] receivers,EnumFacing[] receiverFacing,
               BlockPos[] mirrors,EnumFacing[] initial,EnumFacing[] solution,int[] turns) {
            this.sources=sources; this.sourceFacing=sourceFacing;
            this.receivers=receivers; this.receiverFacing=receiverFacing;
            this.mirrors=mirrors; this.initial=initial; this.solution=solution; this.turns=turns;
        }
    }

    /** The first generation: one beam, three mirrors. Lairs saved before the expansion keep it. */
    static final Optics LEGACY=new Optics(
            new BlockPos[]{new BlockPos(-12,1,-29)},new EnumFacing[]{EnumFacing.EAST},
            new BlockPos[]{new BlockPos(10,1,-5)},new EnumFacing[]{EnumFacing.NORTH},
            new BlockPos[]{new BlockPos(-4,1,-29),new BlockPos(-4,1,-17),new BlockPos(10,1,-17)},
            new EnumFacing[]{EnumFacing.NORTH,EnumFacing.EAST,EnumFacing.NORTH},null,new int[]{3});

    private static final EnumFacing[] FACINGS={EnumFacing.NORTH,EnumFacing.EAST,EnumFacing.SOUTH,EnumFacing.WEST};
    private static final int[][] ROUTE_A={{-7,-29,2},{-7,-24,1},{1,-24,2},{1,-19,3},{-9,-19,2},{-9,-12,1},{9,-12,2}};
    private static final int[][] ROUTE_B={{5,-33,2},{5,-28,3},{-4,-28,2},{-4,-15,1}};
    private static final int[][] DECOYS={{-7,-33},{-11,-24},{1,-30}};

    /** Two beams, eleven working mirrors and three decoys that tempt wrong turns. */
    static final Optics EXPANDED=buildExpanded();

    private static Optics buildExpanded() {
        int count=ROUTE_A.length+ROUTE_B.length+DECOYS.length;
        BlockPos[] mirrors=new BlockPos[count];
        EnumFacing[] solution=new EnumFacing[count];
        EnumFacing[] initial=new EnumFacing[count];
        int n=0;
        EnumFacing[] starts={EnumFacing.EAST,EnumFacing.WEST};
        int[][][] routes={ROUTE_A,ROUTE_B};
        for (int beam=0;beam<routes.length;beam++) {
            EnumFacing travel=starts[beam];
            for (int[] step:routes[beam]) {
                EnumFacing out=FACINGS[step[2]];
                mirrors[n]=new BlockPos(step[0],1,step[1]);
                solution[n]=required(travel,out);
                initial[n]=turned(solution[n],1+(n*5+2)%3);
                travel=out;
                n++;
            }
        }
        for (int[] decoy:DECOYS) {
            mirrors[n]=new BlockPos(decoy[0],1,decoy[1]);
            solution[n]=null;
            initial[n]=FACINGS[(n*3+1)%4];
            n++;
        }
        return new Optics(
                new BlockPos[]{new BlockPos(-12,1,-29),new BlockPos(12,1,-33)},starts,
                new BlockPos[]{new BlockPos(9,1,-5),new BlockPos(6,1,-15)},
                new EnumFacing[]{EnumFacing.NORTH,EnumFacing.WEST},
                mirrors,initial,solution,new int[]{ROUTE_A.length,ROUTE_B.length});
    }

    private static EnumFacing turned(EnumFacing facing,int steps) {
        for (int i=0;i<steps;i++) facing=facing.rotateY();
        return facing;
    }

    /** Hall-local facing a mirror needs to bend a beam travelling {@code travel} into {@code out}. */
    static EnumFacing required(EnumFacing travel,EnumFacing out) {
        EnumFacing reference=EnumFacing.NORTH;
        EnumFacing entry=direction(reference,travel).getOpposite(), target=direction(reference,out), world;
        if (target==entry.rotateY()) world=entry;
        else if (target==entry.rotateYCCW()) world=target;
        else throw new IllegalArgumentException("A mirror cannot send the beam that way");
        for (EnumFacing local:FACINGS) if (direction(reference,local)==world) return local;
        throw new IllegalStateException();
    }

    static final BlockPos SOURCE=LEGACY.sources[0], RECEIVER=LEGACY.receivers[0];
    static final BlockPos[] MIRRORS=LEGACY.mirrors;
    static final EnumFacing[] INITIAL=LEGACY.initial;
    private static final BlockPos[] OLD_CLUES={new BlockPos(-15,1,-30),new BlockPos(14,1,-19),new BlockPos(-12,1,-10)};
    static final BlockPos[] CLUES={new BlockPos(-21,1,-10),new BlockPos(21,1,-25),new BlockPos(21,1,-10)};
    static final BlockPos[] KEYS={new BlockPos(-3,1,-4),new BlockPos(-1,1,-4),new BlockPos(1,1,-4)};
    static final BlockPos TABLET=new BlockPos(-5,1,-4);
    static final BlockPos FOYER_TABLET=new BlockPos(-1,1,-29);
    static final BlockPos[] SEALS={new BlockPos(-11,1,-23),new BlockPos(11,1,-10),new BlockPos(11,1,-23)};
    static final int ALL_MARKS=7;
    /** The posts of the arches before the side niches, out from the middle of the hall; their lintels are at height 5. */
    static final int FOYER_POST=9, RUNE_POST=13+3*AbyssBoulderRoom.STAGE;

    /** Where a niche plate hangs: under the lintel of the arch in front of the niche, in sight of the whole hall. */
    static BlockPos hung(BlockPos niche,int post) {
        return new BlockPos(Integer.signum(niche.getX())*post,4,niche.getZ());
    }
    /** Expanded foyer: four seals in the four niches and a six-step light sequence to repeat. */
    static final BlockPos[] SEAL_SPOTS={SEALS[0],SEALS[1],SEALS[2],new BlockPos(-11,1,-10)};
    static final int SEQUENCE=6;
    /** Runes of the boulder hall: three forward, then the same three in reverse. */
    static final int RUNE_STEPS=6;
    private static final int[][] ORDERS={{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}};

    static final int LAMP_SIDE=3, LAMP_ALL=0x1FF;
    /** The sixteen lamps of the first lamp hall; the ones left in a saved world are taken down. */
    private static final int OLD_SIDE=4;
    static final BlockPos[] LAMPS=lamps();
    static final BlockPos LAMP_TABLET=new BlockPos(0,1,-30);
    /** Hammer slams further than this from a lamp leave it alone. */
    static final double SHOCK_RANGE=2.9;
    private static final long SHOCK_COOLDOWN=600;

    private static BlockPos[] lamps() {
        BlockPos[] result=new BlockPos[LAMP_SIDE*LAMP_SIDE];
        for (int row=0;row<LAMP_SIDE;row++)
            for (int column=0;column<LAMP_SIDE;column++)
                result[row*LAMP_SIDE+column]=new BlockPos(-4+column*4,1,-22+row*4);
        return result;
    }

    /** A move lights or darkens the lamp and its four neighbours, like the classic lights-out puzzle. */
    static int flip(int mask,int index) {
        int row=index/LAMP_SIDE, column=index%LAMP_SIDE;
        mask^=1<<index;
        if (row>0) mask^=1<<(index-LAMP_SIDE);
        if (row<LAMP_SIDE-1) mask^=1<<(index+LAMP_SIDE);
        if (column>0) mask^=1<<(index-1);
        if (column<LAMP_SIDE-1) mask^=1<<(index+1);
        return mask;
    }

    /** Scrambles the lamps with three real moves, so the board can always be solved in a few presses. */
    static int initialLamps(BlockPos home) {
        int mask=LAMP_ALL;
        for (int attempt=0;attempt<64;attempt++) {
            long state=(home.toLong()+attempt*0x9E3779B97F4A7C15L)*6364136223846793005L+1442695040888963407L;
            int moves=0;
            mask=LAMP_ALL;
            for (int guard=0;guard<400;guard++) {
                // Two real moves and the moves do not cancel: the board is always solved in exactly two presses.
                if (Integer.bitCount(moves)>=2 && minimumMoves(mask)==2) return mask;
                if (Integer.bitCount(moves)>=2) break;
                state=state*6364136223846793005L+1442695040888963407L;
                int move=(int)((state>>>33)%(LAMP_SIDE*LAMP_SIDE));
                if ((moves&1<<move)!=0) continue;
                moves|=1<<move;
                mask=flip(mask,move);
            }
        }
        return mask;
    }

    /** Six flashes over the four seals, every seal at least once, never the same seal three times in a row. */
    static int[] sealSequence(BlockPos home) {
        for (int attempt=0;attempt<256;attempt++) {
            long state=(home.toLong()+attempt*0x9E3779B97F4A7C15L)*6364136223846793005L+1442695040888963407L;
            int[] result=new int[SEQUENCE];
            int used=0;
            boolean fine=true;
            for (int i=0;i<SEQUENCE;i++) {
                state=state*6364136223846793005L+1442695040888963407L;
                result[i]=(int)((state>>>33)%SEAL_SPOTS.length);
                used|=1<<result[i];
                if (i>=2 && result[i]==result[i-1] && result[i]==result[i-2]) fine=false;
                if (i>=1 && result[i]==result[i-1] && attempt<128) fine=false;
            }
            if (fine && used==(1<<SEAL_SPOTS.length)-1) return result;
        }
        return new int[]{0,2,1,3,0,2};
    }

    /** Fewest presses that light every lamp, or 99 when the board cannot be solved. */
    static int minimumMoves(int mask) {
        int best=99;
        for (int moves=0;moves<(1<<(LAMP_SIDE*LAMP_SIDE));moves++) {
            if (Integer.bitCount(moves)>=best) continue;
            int state=mask;
            for (int i=0;i<LAMP_SIDE*LAMP_SIDE;i++) if ((moves>>i&1)!=0) state=flip(state,i);
            if (state==LAMP_ALL) best=Integer.bitCount(moves);
        }
        return best;
    }

    /** The first lamp of a shortest solution of the board, or -1 when every lamp already burns. */
    static int nextPress(int mask) {
        if (mask==LAMP_ALL) return -1;
        int best=99, bestMoves=0;
        for (int moves=0;moves<(1<<(LAMP_SIDE*LAMP_SIDE));moves++) {
            if (Integer.bitCount(moves)>=best) continue;
            int state=mask;
            for (int i=0;i<LAMP_SIDE*LAMP_SIDE;i++) if ((moves>>i&1)!=0) state=flip(state,i);
            if (state==LAMP_ALL) { best=Integer.bitCount(moves); bestMoves=moves; }
        }
        return best==99 ? -1 : Integer.numberOfTrailingZeros(bestMoves);
    }

    private final BlockPos opticsOrigin,runeOrigin,foyerOrigin,hammerOrigin;
    private final EnumFacing forward;
    private final int[] order;
    private Optics optics=EXPANDED;
    private boolean expanded=true, lampsSolved;
    private int lampMask;
    private long lastShock=Long.MIN_VALUE;
    boolean beamSolved;
    int runesEntered;
    private int foundRunes, seals, sealProgress, flash=-1;
    private final int[] sequence;

    AbyssRoomPuzzles(BlockPos home,EnumFacing forward,BlockPos opticsGate,BlockPos hammerGate,BlockPos runeGate,BlockPos foyerGate) {
        this.forward=forward;
        this.opticsOrigin=origin(opticsGate,forward);
        this.hammerOrigin=origin(hammerGate,forward);
        this.runeOrigin=origin(runeGate,forward);
        this.foyerOrigin=origin(foyerGate,forward);
        this.order=ORDERS[Math.floorMod(Long.hashCode(home.toLong()),ORDERS.length)];
        this.lampMask=initialLamps(home);
        this.home=home;
        this.sequence=sealSequence(home);
    }

    private final BlockPos home;

    private static BlockPos origin(BlockPos gate,EnumFacing forward) {
        return gate.down().offset(forward.rotateY(),-SpiderLairLayout.gateX(false));
    }

    static EnumFacing direction(EnumFacing forward,EnumFacing local) {
        switch(local) {
            case NORTH: return forward.getOpposite();
            case EAST: return forward.rotateY();
            case SOUTH: return forward;
            case WEST: return forward.rotateYCCW();
            default: throw new IllegalArgumentException("Expected a horizontal facing");
        }
    }

    private BlockPos at(BlockPos center,BlockPos p) {
        return SpiderLairLayout.at(center,forward,p.getX(),p.getY(),p.getZ());
    }

    Optics optics() {return optics;}
    boolean expanded() {return expanded;}
    int runeSteps() {return expanded?RUNE_STEPS:KEYS.length;}
    boolean runeSolved() {return runesEntered>=runeSteps();}
    boolean sealsReady() {return expanded?sealProgress>=SEQUENCE:seals==ALL_MARKS;}
    void preserveOldFoyer() {seals=expanded?(1<<SEAL_SPOTS.length)-1:ALL_MARKS; sealProgress=SEQUENCE;}
    int[] sequence() {return sequence;}
    int sealProgress() {return sealProgress;}
    BlockPos[] sealSpots() {return expanded?SEAL_SPOTS:SEALS;}

    int mirrorAt(BlockPos pos) {return index(pos,opticsOrigin,optics.mirrors);}
    int keyAt(BlockPos pos) {return index(pos,runeOrigin,KEYS);}
    int clueAt(BlockPos pos) {
        int clue=index(pos,runeOrigin,CLUES);
        if (clue<0) clue=index(pos.offset(forward.getOpposite()),runeOrigin,CLUES);
        for (int i=0;i<CLUES.length && clue<0;i++) {
            BlockPos hung=at(runeOrigin,hung(CLUES[i],RUNE_POST));
            if (pos.equals(hung) || pos.offset(forward.getOpposite()).equals(hung)) clue=i;
        }
        return clue;
    }
    int sealAt(BlockPos pos) {
        int seal=index(pos,foyerOrigin,sealSpots());
        for (int i=0;i<sealSpots().length && seal<0;i++)
            if (pos.equals(at(foyerOrigin,hung(sealSpots()[i],FOYER_POST)))) seal=i;
        return seal;
    }

    /**
     * The place of a niche plate: under its arch where the arch stands, taking the old floor plate away; on the floor of
     * a lair built without one.
     */
    private BlockPos place(WorldServer world,BlockPos origin,BlockPos niche,int post) {
        BlockPos floor=at(origin,niche), up=at(origin,hung(niche,post));
        if (!world.isBlockLoaded(up,false) || !world.getBlockState(up.up()).getMaterial().blocksMovement()) return floor;
        if (world.isBlockLoaded(floor,false) && world.getBlockState(floor).getBlock()==AbyssPuzzleFixtures.RUNE)
            world.setBlockToAir(floor);
        return up;
    }
    boolean tabletAt(BlockPos pos) {return pos.equals(at(runeOrigin,TABLET));}
    boolean foyerTabletAt(BlockPos pos) {return pos.equals(at(foyerOrigin,FOYER_TABLET));}

    boolean hasLamps() {return expanded;}
    boolean lampsDone() {return !expanded || lampsSolved;}
    int lampMask() {return lampMask;}
    int lampAt(BlockPos pos) {return expanded?index(pos,hammerOrigin,LAMPS):-1;}
    boolean lampTabletAt(BlockPos pos) {return expanded && pos.equals(at(hammerOrigin,LAMP_TABLET));}
    BlockPos lampPos(int index) {return at(hammerOrigin,LAMPS[index]);}
    int litLamps() {return Integer.bitCount(lampMask);}
    int nextLamp() {return nextPress(lampMask);}

    /** Player move. */
    void pressLamp(int index) {
        lampMask=flip(lampMask,index);
        if (lampMask==LAMP_ALL) lampsSolved=true;
    }

    /**
     * A hammer slam flips the lamp closest to the impact with one real move, at most once every few seconds.
     * Returns the lamp index or -1.
     */
    int shock(Vec3d impact,long now) {
        // Hammer slams no longer scramble the lamps: the board only changes when the player presses.
        if (true || !expanded || lampsSolved || now<lastShock+SHOCK_COOLDOWN) return -1;
        int best=-1;
        double distance=SHOCK_RANGE*SHOCK_RANGE;
        for (int i=0;i<LAMPS.length;i++) {
            BlockPos lamp=lampPos(i);
            double dx=lamp.getX()+.5-impact.x, dz=lamp.getZ()+.5-impact.z, dy=lamp.getY()-impact.y;
            double d=dx*dx+dz*dz;
            if (Math.abs(dy)<=2.5 && d<=distance) {
                distance=d;
                best=i;
            }
        }
        if (best<0) return -1;
        lastShock=now;
        lampMask=flip(lampMask,best);
        return best;
    }

    private int sealKind(int seal,boolean lit) {return (lit?4:1)+seal%3;}

    /** Tablet of the foyer: replays the light sequence in the expanded foyer. */
    void useFoyerTablet(EntityPlayer player) {
        if (!expanded) {say(player,"foyer_hint"); return;}
        if (sealsReady()) {say(player,"seals_ready"); return;}
        flash=0;
        say(player,"seals_watch",SEQUENCE);
    }

    private void showFoyer(WorldServer world) {
        for (int i=0;i<SEAL_SPOTS.length;i++) {
            boolean lit=(seals>>i&1)!=0;
            if (flash>=0 && flash%2==0 && flash/2<SEQUENCE) lit=sequence[flash/2]==i;
            else if (flash>=0) lit=false;
            BlockPos plate=place(world,foyerOrigin,SEAL_SPOTS[i],FOYER_POST);
            setRune(world,plate,sealKind(i,lit));
            if (flash>=0 && flash%2==0 && flash/2<SEQUENCE && sequence[flash/2]==i)
                world.playSound(null,plate,SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,.9F,.7F+i*.22F);
        }
        if (flash>=0) flash=flash+1>=SEQUENCE*2+1?-1:flash+1;
    }

    private boolean pressExpandedSeal(WorldServer world,EntityPlayer player,BlockPos pos,int seal) {
        if (sealsReady()) {say(player,"seals_ready");return false;}
        if (flash>=0) {say(player,"seals_watch_wait");return false;}
        boolean correct=sequence[sealProgress]==seal;
        world.playSound(null,pos,correct?SoundEvents.BLOCK_NOTE_CHIME:SoundEvents.BLOCK_FIRE_EXTINGUISH,
                SoundCategory.BLOCKS,.8F,correct?.7F+seal*.22F:.66F);
        if (!correct) {
            sealProgress=0;
            seals=0;
            showFoyer(world);
            say(player,"seals_wrong");
            return true;
        }
        sealProgress++;
        seals|=1<<seal;
        showFoyer(world);
        say(player,sealsReady()?"seals_ready":"seals_sequence",sealProgress,SEQUENCE);
        return true;
    }

    boolean pressSeal(WorldServer world,EntityPlayer player,BlockPos pos,int seal) {
        if (expanded) return pressExpandedSeal(world,player,pos,seal);
        int bit=1<<seal;
        if ((seals&bit)!=0) {say(player,sealsReady()?"seals_ready":"seals_progress",Integer.bitCount(seals),SEALS.length);return false;}
        seals|=bit;
        setRune(world,pos,4+seal);
        world.playSound(null,pos,SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,.8F,1F+seal*.11F);
        say(player,sealsReady()?"seals_ready":"seals_progress",Integer.bitCount(seals),SEALS.length);
        return true;
    }

    boolean discoverRune(EntityPlayer player,int clue,boolean dark) {
        if (!dark) {say(player,"rune_dark");return false;}
        int bit=1<<clue;
        boolean first=(foundRunes&bit)==0;
        foundRunes|=bit;
        say(player,"rune_found",new TextComponentTranslation("necrocraft.abyss_puzzles.sun."+clue),
                new TextComponentTranslation("necrocraft.abyss_puzzles.mark."+order[clue]),Integer.bitCount(foundRunes),CLUES.length);
        return first;
    }

    void readCipher(EntityPlayer player) {
        net.minecraft.util.text.ITextComponent cipher = new TextComponentTranslation("necrocraft.abyss_puzzles.cipher");
        if (expanded) cipher.appendText(" ").appendSibling(new TextComponentTranslation("necrocraft.abyss_puzzles.cipher_reverse"));
        BestiaryProgressNetwork.sendTale(player,"necrocraft.notice.cipher",cipher);
    }

    private int index(BlockPos pos,BlockPos origin,BlockPos[] spots) {
        for (int i=0;i<spots.length;i++) if (pos.equals(at(origin,spots[i]))) return i;
        return -1;
    }

    /** True when the beam from source {@code beam} reaches its own receiver with the right number of bends. */
    boolean beamReaches(WorldServer world,int beam) {
        BlockPos source=at(opticsOrigin,optics.sources[beam]), receiver=at(opticsOrigin,optics.receivers[beam]);
        AbyssPuzzleFixtures.Trace trace=AbyssPuzzleFixtures.trace(world,source,direction(forward,optics.sourceFacing[beam]));
        return receiver.equals(trace.receiver) && trace.turns==optics.turns[beam];
    }

    boolean turn(WorldServer world,EntityPlayer player,BlockPos pos) {
        if (beamSolved) {say(player,"beam_ready"); return false;}
        IBlockState mirror=world.getBlockState(pos);
        world.setBlockState(pos,mirror.withProperty(BlockHorizontal.FACING,
                mirror.getValue(BlockHorizontal.FACING).rotateY()),2);
        world.playSound(null,pos,SoundEvents.BLOCK_STONE_HIT,SoundCategory.BLOCKS,.7F,.91F);
        int done=0;
        for (int beam=0;beam<optics.sources.length;beam++) {
            BlockPos receiver=at(opticsOrigin,optics.receivers[beam]);
            boolean reaches=beamReaches(world,beam);
            IBlockState state=world.getBlockState(receiver);
            if (state.getBlock()==AbyssPuzzleFixtures.RECEIVER && state.getValue(LairDecor.LIT)!=reaches) {
                world.setBlockState(receiver,state.withProperty(LairDecor.LIT,reaches),2);
                if (reaches) world.playSound(null,receiver,SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,1,.91F+beam*.2F);
            }
            if (reaches) done++;
        }
        if (done==optics.sources.length) {
            beamSolved=true;
            say(player,"beam_ready");
        } else if (optics.sources.length>1) {
            say(player,"beam_partial",done,optics.sources.length);
        }
        return true;
    }

    boolean enterRune(WorldServer world,EntityPlayer player,BlockPos pos,int key,boolean dark) {
        if (runeSolved()) {say(player,"rune_done"); return false;}
        if (dark) {say(player,"rune_light"); return false;}
        if (foundRunes!=ALL_MARKS) {say(player,"rune_search",Integer.bitCount(foundRunes),CLUES.length);return false;}
        boolean correct=acceptRune(key);
        world.playSound(null,pos,correct?SoundEvents.BLOCK_NOTE_CHIME:SoundEvents.BLOCK_FIRE_EXTINGUISH,
                SoundCategory.BLOCKS,.8F,correct?.87F+runesEntered*.12F:.66F);
        say(player,correct?(runeSolved()?"rune_done":expanded&&runesEntered==KEYS.length?"rune_reverse":"rune_progress"):"rune_wrong",
                runesEntered,runeSteps());
        return true;
    }

    boolean acceptRune(int key) {
        if (runeSolved()) return false;
        int wanted=runesEntered<KEYS.length?order[runesEntered]:order[runeSteps()-1-runesEntered];
        boolean correct=wanted==key;
        runesEntered=correct?runesEntered+1:0;
        return correct;
    }

    void applyRunes(WorldServer world,boolean fought,boolean dark) {
        for (int i=0;i<CLUES.length;i++) {
            BlockPos old=at(runeOrigin,OLD_CLUES[i]);
            if (world.isBlockLoaded(old,false) && world.getBlockState(old).getBlock()==AbyssPuzzleFixtures.RUNE)
                world.setBlockToAir(old);
            setRune(world,place(world,runeOrigin,CLUES[i],RUNE_POST),fought && dark && !runeSolved()?4+order[i]:0);
            setRune(world,place(world,runeOrigin,CLUES[i].add(0,0,1),RUNE_POST),7+i);
            int entry=i;
            boolean accepted=false;
            for (int n=runesEntered>=KEYS.length?KEYS.length:0;n<runesEntered;n++) {
                int shown=n<KEYS.length?order[n]:order[runeSteps()-1-n];
                if (shown==entry) accepted=true;
            }
            setRune(world,at(runeOrigin,KEYS[i]),accepted?4+i:1+i);
        }
        setRune(world,at(runeOrigin,TABLET),10);
    }

    void applyFoyer(WorldServer world) {
        if (expanded) {
            showFoyer(world);
            setRune(world,at(foyerOrigin,FOYER_TABLET),10);
            return;
        }
        for (int i=0;i<SEALS.length;i++) setRune(world,place(world,foyerOrigin,SEALS[i],FOYER_POST),(seals&(1<<i))!=0?4+i:1+i);
        setRune(world,at(foyerOrigin,FOYER_TABLET),10);
    }

    /** Keeps the lamp field in step with the saved board. */
    void applyLamps(WorldServer world) {
        if (!expanded) return;
        for (int row=0;row<OLD_SIDE;row++) for (int column=0;column<OLD_SIDE;column++) {
            BlockPos old=at(hammerOrigin,new BlockPos(-6+column*4,1,-24+row*4));
            if (world.isBlockLoaded(old,false) && world.getBlockState(old).getBlock()==LairDecor.GREY_CAGE) world.setBlockToAir(old);
        }
        for (int i=0;i<LAMPS.length;i++) {
            BlockPos pos=lampPos(i);
            if (!world.isBlockLoaded(pos,false)) continue;
            IBlockState current=world.getBlockState(pos);
            IBlockState next=LairDecor.GREY_CAGE.getDefaultState().withProperty(LairDecor.LIT,(lampMask>>i&1)!=0);
            if (!current.equals(next) && (current.getBlock()==LairDecor.GREY_CAGE || world.isAirBlock(pos)))
                world.setBlockState(pos,next,2);
        }
        setRune(world,at(hammerOrigin,LAMP_TABLET),10);
    }

    private void setRune(WorldServer world,BlockPos pos,int kind) {
        if (!world.isBlockLoaded(pos,false)) return;
        IBlockState current=world.getBlockState(pos), next=AbyssPuzzleFixtures.rune(kind);
        if (current!=next && (current.getBlock()==AbyssPuzzleFixtures.RUNE || world.isAirBlock(pos))) world.setBlockState(pos,next,2);
    }

    static void say(EntityPlayer player,String key,Object... values) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.abyss_puzzles."+key,values),true);
    }

    NBTTagCompound save() {
        NBTTagCompound state=new NBTTagCompound();
        state.setBoolean("BeamSolved",beamSolved);
        state.setInteger("RunesEntered",runesEntered);
        state.setInteger("FoundRunes",foundRunes);
        state.setInteger("FoyerSeals",seals);
        if (expanded) {
            state.setInteger("Optics",2);
            state.setInteger("SealProgress",sealProgress);
            state.setInteger("LampMask",lampMask);
            state.setInteger("LampSide",LAMP_SIDE);
            state.setBoolean("LampsSolved",lampsSolved);
        }
        return state;
    }

    void load(NBTTagCompound tag) {
        beamSolved=tag.getBoolean("BeamSolved");
        expanded=tag.getInteger("Optics")>=2;
        runesEntered=MathHelper.clamp(tag.getInteger("RunesEntered"),0,runeSteps());
        foundRunes=tag.getInteger("FoundRunes")&ALL_MARKS;
        seals=tag.getInteger("FoyerSeals")&(expanded?(1<<SEAL_SPOTS.length)-1:ALL_MARKS);
        sealProgress=expanded?MathHelper.clamp(tag.getInteger("SealProgress"),0,SEQUENCE):0;
        flash=-1;
        if (!tag.hasKey("FoundRunes") && !runeSolved()) runesEntered=0;
        optics=expanded?EXPANDED:LEGACY;
        lampsSolved=expanded && tag.getBoolean("LampsSolved");
        lampMask=expanded && tag.getInteger("LampSide")==LAMP_SIDE?tag.getInteger("LampMask")&LAMP_ALL:initialLamps(home);
        if (lampsSolved) lampMask=LAMP_ALL;
        if (lampMask==LAMP_ALL) lampsSolved=true;
    }
}
