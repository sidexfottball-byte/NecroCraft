package studio.osx2.necrocraft;

import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.util.BlockSnapshot;

import java.util.Collections;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpiderLairProtection {
    private SpiderLairProtection() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getState().getBlock() == QueenWeb.BLOCK) return;
        if (protectedAt((WorldServer) event.getWorld(), event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void protectReplacedBlocks(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getWorld();
        Entity placer=event.getEntity();
        if (placer instanceof EntityPlayer && QueenDungeons.plaguePit(world,placer.getPosition())) {
            event.setCanceled(true);
            return;
        }
        for (BlockSnapshot snapshot : snapshots(event)) {
            BlockPos pos = snapshot.getPos();
            IBlockState replaced = snapshot.getReplacedBlock();
            if (QueenDungeons.plagueOverflow(world,pos) || QueenDungeons.plaguePit(world,pos) || QueenDungeons.reservedEchoAir(world,pos)
                    || (replaced.getBlock() != QueenWeb.BLOCK && !replaced.getBlock().isAir(replaced, world, pos)
                    && protectedAt(world, pos))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void rememberPlayerPlacement(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || !(event.getEntity() instanceof EntityPlayer)) return;
        WorldServer world = (WorldServer) event.getWorld();
        LairEntranceData data = LairEntranceData.get(world);
        for (BlockSnapshot snapshot : snapshots(event)) {
            BlockPos pos = snapshot.getPos();
            if (snapshot.getCurrentBlock().getBlock() == Blocks.AIR) continue;
            if (SpiderLairCommand.contains(data, pos) && data.playerBlocks.add(pos.toLong())) data.markDirty();
            QueenDungeons.trackPlacement(world, pos);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHarvest(BlockEvent.HarvestDropsEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHarvester() == null) return;
        forgetPlacement((WorldServer) event.getWorld(), event.getPos());
    }

    static void forgetPlacement(WorldServer world, BlockPos pos) {
        LairEntranceData data = LairEntranceData.get(world);
        if (data.playerBlocks.remove(pos.toLong())) data.markDirty();
        QueenDungeons.forgetPlacement(world, pos);
    }

    private static List<BlockSnapshot> snapshots(BlockEvent.EntityPlaceEvent event) {
        if (event instanceof BlockEvent.MultiPlaceEvent) return ((BlockEvent.MultiPlaceEvent) event).getReplacedBlockSnapshots();
        if (event instanceof BlockEvent.EntityMultiPlaceEvent) {
            return ((BlockEvent.EntityMultiPlaceEvent) event).getReplacedBlockSnapshots();
        }
        return Collections.singletonList(event.getBlockSnapshot());
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getWorld();
        event.getAffectedBlocks().removeIf(pos -> world.getBlockState(pos).getBlock() != QueenWeb.BLOCK
                && protectedAt(world, pos));
        for (BlockPos pos : event.getAffectedBlocks()) forgetPlacement(world, pos);
    }

    @SubscribeEvent
    public static void onMobDestroy(LivingDestroyBlockEvent event) {
        if (!(event.getEntity().world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getEntity().world;
        if (event.getEntity() instanceof EntitySpiderQueen
                ? !mayShatter(world, event.getPos()) : contains(world, event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onMobGrief(EntityMobGriefingEvent event) {
        Entity mob = event.getEntity();
        if (mob != null && !(mob instanceof EntitySpiderQueen) && mob.world instanceof WorldServer
                && contains((WorldServer) mob.world, mob.getPosition())) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void onFluidTransform(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getWorld() instanceof WorldServer && (QueenDungeons.plaguePit((WorldServer)event.getWorld(),event.getPos())
                || protectedAt((WorldServer) event.getWorld(), event.getPos())
                && event.getWorld().getBlockState(event.getPos()).getBlock() != Blocks.AIR)) {
            event.setNewState(event.getWorld().getBlockState(event.getPos()));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBucket(net.minecraftforge.event.entity.player.FillBucketEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getTarget()==null || event.getTarget().getBlockPos()==null) return;
        WorldServer world=(WorldServer)event.getWorld();
        BlockPos pos=event.getTarget().getBlockPos();
        if (QueenDungeons.plaguePit(world,event.getEntityPlayer().getPosition()) || QueenDungeons.plaguePit(world,pos)
                || QueenDungeons.plagueOverflow(world,pos)
                || event.getTarget().sideHit!=null && (QueenDungeons.plaguePit(world,pos.offset(event.getTarget().sideHit))
                || QueenDungeons.plagueOverflow(world,pos.offset(event.getTarget().sideHit)))) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPistonPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        IBlockState state = event.getPlacedBlock();
        if (!(state.getBlock() instanceof BlockPistonBase)) return;
        WorldServer world = (WorldServer) event.getWorld();
        EnumFacing facing = state.getValue(BlockPistonBase.FACING);
        for (int distance = 0; distance <= 13; distance++) {
            if (contains(world, event.getPos().offset(facing, distance))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    static boolean mayShatter(WorldServer world, BlockPos pos) { return !protectedAt(world, pos); }

    private static boolean protectedAt(WorldServer world, BlockPos pos) {
        LairEntranceData data = LairEntranceData.get(world);
        return (SpiderLairCommand.contains(data, pos) && !data.playerBlocks.contains(pos.toLong()))
                || QueenDungeons.protectedAt(world, pos);
    }

    private static boolean contains(WorldServer world, BlockPos pos) {
        return SpiderLairCommand.contains(LairEntranceData.get(world), pos) || QueenDungeons.contains(world, pos);
    }
}
