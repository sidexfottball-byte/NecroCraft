package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * When the boss of a dungeon in the world of the lairs falls (a Queen or the Necromancer), a portal opens beside the place
 * at once and takes everyone straight back to the overworld. The gates have had their own way out after the last room.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class BossExitPortals {
    private static final long LIFETIME = 20L * 60 * 10;

    private BossExitPortals() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void bossDied(LivingDeathEvent event) {
        EntityLivingBase boss = event.getEntityLiving();
        if (event.isCanceled() || boss.world.isRemote || !LairWorld.is(boss.world) || Servants.ownerOf(boss) != null
                || boss instanceof EntityNecromancer && ((EntityNecromancer) boss).isPreview() || !isBoss(boss)) return;
        WorldServer world = (WorldServer) boss.world;
        // A crown victory has a reserved exit and the exact portal ticket for this tower.
        if (boss instanceof EntityNecromancer && NecromancerCrown.handlesVictory(world, (EntityNecromancer)boss)) return;
        BlockPos fell = new BlockPos(boss.posX, Math.floor(boss.posY + .01), boss.posZ);
        if (!world.getEntitiesWithinAABB(EntityLairPortal.class, new AxisAlignedBB(fell).grow(24),
                portal -> portal.isHomeward() && portal.available()).isEmpty()) return;
        EntityLairPortal portal = new EntityLairPortal(world);
        if (!place(world, portal, fell)) return;
        portal.setKind(kindOf(boss));
        portal.homeward();
        portal.expireAt(world.getTotalWorldTime() + LIFETIME);
        if (!world.spawnEntity(portal)) return;
        world.playSound(null, portal.getPosition(), SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, .8F, 1.2F);
        for (EntityPlayerMP player : world.getEntitiesWithinAABB(EntityPlayerMP.class, new AxisAlignedBB(fell).grow(64)))
            player.sendMessage(new TextComponentTranslation("necrocraft.lair_portal.homeward"));
    }

    private static boolean isBoss(EntityLivingBase entity) {
        if (entity instanceof EntitySpiderQueen) return !((EntitySpiderQueen) entity).isNonBoss();
        return entity instanceof EntityNecromancer || !entity.isNonBoss();
    }

    private static LairPortalKind kindOf(EntityLivingBase boss) {
        if (boss instanceof EntityNecromancer) return LairPortalKind.NECROMANCER;
        if (boss instanceof EntitySpiderQueen) {
            QueenVariant variant = ((EntitySpiderQueen) boss).variant();
            for (LairPortalKind kind : LairPortalKind.values()) if (kind.variant == variant) return kind;
        }
        return LairPortalKind.STANDARD;
    }

    /** Beside the place, on the first side and distance with room for the frame; right on it when nothing else fits. */
    private static boolean place(WorldServer world, EntityLairPortal portal, BlockPos fell) {
        for (int distance = 3; distance <= 7; distance++)
            for (EnumFacing side : EnumFacing.HORIZONTALS)
                for (int dy = 0; dy >= -2; dy--) {
                    BlockPos base = fell.offset(side, distance).up(dy);
                    portal.prepare(base, side, null, side);
                    if (LairPortals.space(world, portal)) return true;
                }
        portal.prepare(fell, EnumFacing.NORTH, null, EnumFacing.NORTH);
        return LairPortals.space(world, portal);
    }
}