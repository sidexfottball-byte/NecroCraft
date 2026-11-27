package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ParachuteSkill implements ServantSkill {
    private static final ParachuteSkill SKILL = new ParachuteSkill();
    private static final Map<EntityPlayerMP, Glide> GLIDES = new WeakHashMap<>();

    private ParachuteSkill() {}

    @Override
    public ServantType servantType() {
        return ServantType.CHICKEN;
    }

    @Override
    public int slot() {
        return 3;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        Glide glide = GLIDES.get(player);
        if (glide != null) {
            if (glide.isActive(player) && canGlide(player)) {
                slowFall(player, glide.speed);
                return;
            }
            GLIDES.remove(player);
            BestiaryProgressNetwork.sendParachute(player, 0, 0);
        }

        NecroCraftConfig.Parachute config = NecroCraftConfig.PARACHUTE;
        if (player.fallDistance < config.triggerFallBlocks || !canGlide(player)) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) {
            return;
        }
        int rank = SKILL.unlockedRank(progress);
        long now = Servants.worldTime(player);
        if (rank == 0 || now < progress.skillReadyAt(SKILL.servantType(), SKILL.slot())) {
            return;
        }
        EntityCreature hen = ServantSkills.nearest(player, SKILL.servantType(), config.supportRadius);
        if (hen == null) {
            return;
        }
        int duration = (int) ServantSkills.durationTicks(config.rankOneDurationSeconds, config.rankSixDurationSeconds, rank);
        WorldServer world = player.getServerWorld();
        GLIDES.put(player, new Glide(world, world.getTotalWorldTime() + duration, config.descentSpeed));
        progress.setSkillReadyAt(SKILL.servantType(), SKILL.slot(), now + 20L * config.cooldownSeconds);
        slowFall(player, config.descentSpeed);
        BestiaryProgressNetwork.sendParachute(player, duration, config.descentSpeed);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.parachute.started"), true);
        world.spawnParticle(EnumParticleTypes.CLOUD, player.posX, player.posY + 0.4, player.posZ,
                12, 0.45, 0.2, 0.45, 0.04);
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
            Glide glide = GLIDES.get(player);
            if (glide != null && glide.isActive(player)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        GLIDES.remove(event.player);
    }

    public static boolean canGlide(EntityPlayer player) {
        return player.isEntityAlive() && !player.isSpectator() && !player.onGround && !player.capabilities.isFlying
                && !player.isElytraFlying() && !player.isRiding() && !player.isInWater() && !player.isInLava()
                && !player.isOnLadder();
    }

    public static void slowFall(EntityPlayer player, double speed) {
        player.motionY = Math.max(player.motionY, -speed);
        player.fallDistance = 0;
    }

    static void clearSession() {
        GLIDES.clear();
    }

    private static final class Glide {
        private final WorldServer world;
        private final long until;
        private final double speed;

        Glide(WorldServer world, long until, double speed) {
            this.world = world;
            this.until = until;
            this.speed = speed;
        }

        boolean isActive(EntityPlayerMP player) {
            return player.world == world && world.getTotalWorldTime() < until;
        }
    }
}
