package studio.osx2.necrocraft;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.monster.IMob;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.ZombieEvent;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event.Result;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class DungeonSpawnRules {
    private DungeonSpawnRules() {}

    static boolean blocksSpawns(World world, BlockPos pos) {
        if (!(world instanceof WorldServer)) return false;
        WorldServer server = (WorldServer) world;
        return QueenDungeons.contains(server, pos)
                || SpiderLairCommand.contains(LairEntranceData.get(server), pos);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void filterSpawnList(WorldEvent.PotentialSpawns event) {
        if (blocksSpawns(event.getWorld(), event.getPos())) event.getList().clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void denyAmbientSpawn(LivingSpawnEvent.CheckSpawn event) {
        // Room waves, queen summons, cocoons and player servants call spawnEntity directly.
        // Don't filter EntityJoinWorldEvent: it also sees those scripted and saved entities.
        if (blocksSpawns(event.getWorld(), new BlockPos(event.getX(), event.getY(), event.getZ()))) {
            event.setResult(Result.DENY);
        }
    }

    @SubscribeEvent
    public static void removeVanillaMobsFromAbyss(LivingEvent.LivingUpdateEvent event) {
        net.minecraft.entity.EntityLivingBase mob=event.getEntityLiving();
        if (!(mob.world instanceof WorldServer) || !(mob instanceof IMob) || mob.ticksExisted%20!=0
                || Servants.ownerOf(mob)!=null) return;
        ResourceLocation id=EntityList.getKey(mob);
        if (id!=null && "minecraft".equals(id.getResourceDomain())
                && QueenDungeons.insideAbyss((WorldServer)mob.world,mob.getPosition())) mob.setDead();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void denyZombieReinforcements(ZombieEvent.SummonAidEvent event) {
        if (blocksSpawns(event.getWorld(), event.getEntity().getPosition())) event.setResult(Result.DENY);
    }
}
