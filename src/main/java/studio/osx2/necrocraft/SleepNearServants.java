package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Servants are monsters to the game, and a monster near the bed keeps the player awake. When servants stand near the bed,
 * the bed is asked again with their hit boxes lifted out of its sight, and they are put back as soon as it has answered,
 * in the same call. Wild monsters still keep the player awake as before.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SleepNearServants {
    private static boolean asking;

    private SleepNearServants() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void bed(PlayerSleepInBedEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (asking || player.world.isRemote || event.getResultStatus() != null) return;
        BlockPos bed = event.getPos();
        // The same box the bed looks in, a little larger.
        AxisAlignedBB around = new AxisAlignedBB(bed).grow(9, 6, 9);
        List<EntityMob> servants = player.world.getEntitiesWithinAABB(EntityMob.class, around, mob -> Servants.ownerOf(mob) != null);
        if (servants.isEmpty()) return;
        List<AxisAlignedBB> boxes = new ArrayList<>(servants.size());
        EntityPlayer.SleepResult answer;
        asking = true;
        try {
            for (EntityMob mob : servants) {
                boxes.add(mob.getEntityBoundingBox());
                mob.setEntityBoundingBox(mob.getEntityBoundingBox().offset(0, 4096, 0));
            }
            answer = player.trySleep(bed);
        } finally {
            for (int i = 0; i < boxes.size(); i++) servants.get(i).setEntityBoundingBox(boxes.get(i));
            asking = false;
        }
        if (answer == EntityPlayer.SleepResult.OK) {
            net.minecraft.block.state.IBlockState state = player.world.getBlockState(bed);
            state.getBlock().setBedOccupied(player.world, bed, player, true);
        }
        // The inner call has already laid the player down and told the client; the outer one must not do it twice.
        event.setResult(answer == EntityPlayer.SleepResult.OK ? EntityPlayer.SleepResult.OTHER_PROBLEM : answer);
    }
}
