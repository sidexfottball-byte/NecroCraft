package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

final class AbyssArenaLights {
    private static final int CYCLE_TICKS=360;
    private static final int[][] STATIONS={{-17,-15},{17,-15},{17,15},{-17,15}};
    private final BlockPos[] generators=new BlockPos[STATIONS.length];
    private final List<BlockPos> lights=new ArrayList<>();
    private final List<BlockPos> passageLights, upperLights, generatorLights;
    private final EnumFacing forward;
    private int interrupted=-1,nextStation,cursor;
    private long nextFailure;
    private boolean desired;
    private boolean quakeRequested;
    private boolean rematchBlackout;
    private long blockedRetry;
    private int passageCursor, upperCursor, generatorCursor, boulderCursor;
    private List<BlockPos> boulderLights;

    AbyssArenaLights(QueenDungeons.Site site) {
        forward=site.facing();
        passageLights = site.wideAbyss() ? QueenDungeonBuilder.abyssPoweredFloor(site.home,forward,false,site.abyssPuzzles!=null)
                : java.util.Collections.emptyList();
        upperLights = site.wideAbyss() ? QueenDungeonBuilder.abyssPoweredFloor(site.home,forward,true,site.abyssPuzzles!=null)
                : java.util.Collections.emptyList();
        generatorLights = site.wideAbyss() ? QueenDungeonBuilder.abyssGeneratorRoomFloor(site.home,forward,site.abyssPuzzles!=null)
                : java.util.Collections.emptyList();
        upperLights.removeAll(generatorLights);
        int half=(int)Math.min(site.arena.maxX-site.arena.minX,site.arena.maxZ-site.arena.minZ)/2;
        int inset=Math.min(24,Math.max(8,half-5));
        for (int i=0;i<STATIONS.length;i++) {
            int x=Integer.signum(STATIONS[i][0])*Math.min(Math.abs(STATIONS[i][0]),inset);
            int z=Integer.signum(STATIONS[i][1])*Math.min(Math.abs(STATIONS[i][1]),inset);
            generators[i]=at(site.home,x,0,z);
        }
        for (int z=-inset;z<=inset;z+=7) for (int x=-inset;x<=inset;x+=7) {
            BlockPos floor=at(site.home,x,-1,z);
            if (site.arena.grow(0,1,0).contains(new net.minecraft.util.math.Vec3d(floor).addVector(.5,.5,.5))) lights.add(floor);
        }
    }

    private BlockPos at(BlockPos home,int x,int y,int z) {
        return home.offset(forward,z).offset(forward.rotateY(),x).up(y);
    }

    boolean lit() {return desired;}

    /** True while one of the arena generators is knocked out in a fight. */
    boolean outage() {return interrupted>=0;}

    void restart() {
        interrupted = nextStation;
        nextStation = (nextStation + 1) % generators.length;
        rematchBlackout = true;
        quakeRequested = false;
        updatePower(false);
    }

    private void updatePower(boolean lit) {
        if (desired==lit) return;
        desired=lit;
        cursor=0;
    }

    /** The floor lights of the boulder hall belong to its switch, not to the always-lit halls. */
    private void splitBoulderHall(QueenDungeons.Site site) {
        if (boulderLights!=null || site.boulders==null) return;
        net.minecraft.util.math.AxisAlignedBB hall=site.boulderHall();
        boulderLights=new ArrayList<>();
        for (BlockPos pos:upperLights)
            if (pos.getX()>=hall.minX-1 && pos.getX()<hall.maxX+1 && pos.getZ()>=hall.minZ-1 && pos.getZ()<hall.maxZ+1)
                boulderLights.add(pos);
        upperLights.removeAll(boulderLights);
        upperCursor=0;
    }

    /** The switch of the boulder hall puts its floor out or on at once. */
    void boulderSwitch(WorldServer world,QueenDungeons.Site site) {
        splitBoulderHall(site);
        if (boulderLights==null) return;
        IBlockState light=LairDecor.ABYSS_LIGHT.getDefaultState().withProperty(LairDecor.LIT,!site.boulders.dark());
        for (BlockPos pos:boulderLights) {
            if (!world.isBlockLoaded(pos,false) || world.getBlockState(pos).getBlock()!=LairDecor.ABYSS_LIGHT) continue;
            world.setBlockState(pos,light,2);
            world.checkLightFor(net.minecraft.world.EnumSkyBlock.BLOCK,pos);
        }
    }

    void tick(WorldServer world,QueenDungeons.Site site,boolean supplied) {
        long now=world.getTotalWorldTime();
        if (now % 4 == 0) {
            splitBoulderHall(site);
            if (boulderLights!=null) boulderCursor = applyPassage(world, boulderLights, boulderCursor, !site.boulders.dark(), true);
            passageCursor = applyPassage(world, passageLights, passageCursor, true, true);
            // Every hall is lit; only the generator hall waits for its generator.
            upperCursor = applyPassage(world, upperLights, upperCursor, true, true);
            generatorCursor = applyPassage(world, generatorLights, generatorCursor, supplied || site.defeated, true);
        }
        Entity boss=site.queen==null?null:world.getEntityFromUuid(site.queen);
        boolean fighting=boss instanceof EntitySpiderQueen && boss.isEntityAlive() && ((EntitySpiderQueen)boss).fighting();
        boolean playerInside=world.playerEntities.stream().anyMatch(p->site.arena.contains(p.getPositionVector()));
        if (!playerInside && !site.defeated) return;
        if (site.defeated || !supplied || !fighting && !rematchBlackout) {
            interrupted=-1;
            quakeRequested=false;
            nextFailure=now+CYCLE_TICKS;
        } else if (interrupted<0 && now>=nextFailure && world.isBlockLoaded(generators[nextStation],false)
                && world.getBlockState(generators[nextStation]).getBlock()==AbyssControls.GENERATOR) {
            interrupted=nextStation;
            nextStation=(nextStation+1)%generators.length;
            world.playSound(null,generators[interrupted],SoundEvents.BLOCK_REDSTONE_TORCH_BURNOUT,SoundCategory.BLOCKS,1,.65F);
            notifyPlayers(world,site);
        } else if (interrupted<0 && now>=nextFailure && now>=blockedRetry) {
            nextStation=(nextStation+1)%generators.length;
            blockedRetry=now+10;
        }
        updatePower(supplied && interrupted<0);
        if (boss instanceof EntitySpiderQueen) {
            EntitySpiderQueen queen = (EntitySpiderQueen)boss;
            if (fighting && supplied && interrupted>=0 && !quakeRequested) {
                queen.requestBlackoutQuake();
                quakeRequested=true;
            }
            queen.setBlackoutHidden(fighting && !desired && !queen.blackoutSlamVisible());
        }
        if (interrupted>=0 && now%30==0) notifyPlayers(world,site);
        if (now%10==0) {
            for (int i=0;i<generators.length;i++) {
                BlockPos pos=generators[i];
                if (!world.isBlockLoaded(pos,false)) continue;
                IBlockState state=world.getBlockState(pos);
                if (state.getBlock()!=AbyssControls.GENERATOR && state.getBlock()!=Blocks.AIR) continue;
                EnumFacing face=STATIONS[i][0]<0?forward.rotateY():forward.rotateYCCW();
                IBlockState target=AbyssControls.state(AbyssControls.GENERATOR,face,supplied);
                if (state!=target) world.setBlockState(pos,target,2|16);
            }
        }
        int changes=0, scanned=0;
        // The combat blackout uses client fog. Stable emitters avoid rebuilding lit chunks on every outage.
        if (now%3!=0) return;
        while (!lights.isEmpty() && changes<1 && scanned++<Math.min(12,lights.size())) {
            BlockPos floor=lights.get(cursor++%lights.size());
            if (!world.isBlockLoaded(floor,false) || !world.isBlockLoaded(floor.up(),false)) continue;
            IBlockState current=world.getBlockState(floor);
            if (current.getBlock()!=LairDecor.ABYSS_LIGHT
                    && (!current.isFullCube() || !world.isAirBlock(floor.up()) || QueenDungeons.isPlayerBlock(world,floor))) continue;
            IBlockState state=LairDecor.ABYSS_LIGHT.getDefaultState().withProperty(LairDecor.LIT,supplied);
            if (current!=state && world.setBlockState(floor,state,2|16)) changes++;
        }
        if (cursor>=lights.size()) cursor=0;
    }

    private static int applyPassage(WorldServer world, List<BlockPos> positions, int cursor, boolean lit, boolean addFixtures) {
        if (positions.isEmpty()) return 0;
        IBlockState light = LairDecor.ABYSS_LIGHT.getDefaultState().withProperty(LairDecor.LIT, lit);
        int changes = 0;
        for (int i = 0; i < Math.min(12, positions.size()) && changes < 3; i++) {
            BlockPos pos = positions.get(cursor);
            cursor = (cursor + 1) % positions.size();
            if (!world.isBlockLoaded(pos, false)) continue;
            IBlockState state = world.getBlockState(pos);
            if (state == light || QueenDungeons.isPlayerBlock(world, pos)) continue;
            if (state.getBlock() == LairDecor.ABYSS_LIGHT || lit && addFixtures && state.isFullCube() && world.isAirBlock(pos.up())) {
                if (world.setBlockState(pos, light, 2 | 16)) changes++;
            }
        }
        return cursor;
    }

    boolean use(WorldServer world,QueenDungeons.Site site,BlockPos pos,EntityPlayerMP player) {
        for (BlockPos generator:generators) if (generator.equals(pos)) {
            if (!player.isSpectator() && interrupted>=0 && generators[interrupted].equals(pos)) {
                interrupted=-1;
                quakeRequested=false;
                rematchBlackout=false;
                nextFailure=world.getTotalWorldTime()+CYCLE_TICKS;
                updatePower(true);
                world.playSound(null,pos,SoundEvents.BLOCK_LEVER_CLICK,SoundCategory.BLOCKS,1,.8F);
                notifyPlayers(world,site);
            }
            return true;
        }
        return false;
    }

    private void notifyPlayers(WorldServer world,QueenDungeons.Site site) {
        BlockPos warning=interrupted<0?null:generators[interrupted];
        for (net.minecraft.entity.player.EntityPlayer player:world.playerEntities) {
            if (player instanceof EntityPlayerMP && site.arena.contains(player.getPositionVector()))
                BestiaryProgressNetwork.arenaPower((EntityPlayerMP)player,warning);
        }
    }
}
