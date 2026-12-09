package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** What a whole suit does for the one inside it. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SuitPowers {
    private static final String SANDS = "NecroCraftSuitSand";

    private SuitPowers() {}

    private static void give(EntityPlayer player, net.minecraft.potion.Potion potion, int ticks, int level) {
        player.addPotionEffect(new PotionEffect(potion, ticks, level, true, false));
    }

    private static void dust(EntityPlayer player, EnumParticleTypes what, int count, double up, double spread, int... data) {
        ((WorldServer) player.world).spawnParticle(what, player.posX, player.posY + up, player.posZ, count, spread, spread * .6, spread, .02D, data);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 10 != 0) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (ItemSuit.Suit.WORM.worn(player)) {
            give(player, MobEffects.HASTE, 30, 1);
            if (player.isSprinting()) dust(player, EnumParticleTypes.BLOCK_CRACK, 8, .1, .4,
                    net.minecraft.block.Block.getStateId(Blocks.SAND.getDefaultState()));
        }
        if (ItemSuit.Suit.SHADOW.worn(player)) {
            give(player, MobEffects.SPEED, 30, 0);
            dust(player, EnumParticleTypes.SPELL_WITCH, 3, .4, .35);
            // in the dark the monarch is stronger
            if (player.world.getLightFromNeighbors(player.getPosition()) < 8 || !player.world.isDaytime()) give(player, MobEffects.STRENGTH, 30, 0);
        }
        if (ItemSuit.Suit.BLOODKNIGHT.worn(player)) {
            // the lower the health, the harder the blow
            give(player, MobEffects.STRENGTH, 30, player.getHealth() < player.getMaxHealth() * .4F ? 1 : 0);
            if (player.getHealth() < player.getMaxHealth() * .4F) dust(player, EnumParticleTypes.DAMAGE_INDICATOR, 3, 1, .35);
        }
        if (ItemSuit.Suit.STARWARDEN.worn(player)) {
            give(player, MobEffects.JUMP_BOOST, 30, 1);
            dust(player, EnumParticleTypes.END_ROD, 1, 1.6, .5);
            // two golden hearts of starlight come back every half minute
            if (player.ticksExisted % 600 == 0 && player.getAbsorptionAmount() < 4) player.setAbsorptionAmount(4);
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        EntityLivingBase one = event.getEntityLiving();
        if (one instanceof EntityPlayer && (ItemSuit.Suit.STARWARDEN.worn(one) || ItemSuit.Suit.WORM.worn(one))) event.setCanceled(true);
    }

    /** The carapace answers a blow with a burst of sand, at most once in six seconds. */
    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP) || !(event.getSource().getTrueSource() instanceof EntityLivingBase)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
        if (!ItemSuit.Suit.WORM.worn(player)) return;
        long now = player.world.getTotalWorldTime();
        if (now - player.getEntityData().getLong(SANDS) < 120) return;
        player.getEntityData().setLong(SANDS, now);
        dust(player, EnumParticleTypes.BLOCK_CRACK, 160, .6, 1.8, net.minecraft.block.Block.getStateId(Blocks.SAND.getDefaultState()));
        player.world.playSound(null, player.getPosition(), SoundEvents.BLOCK_SAND_BREAK, SoundCategory.PLAYERS, 2F, .5F);
        for (EntityMob mob : player.world.getEntitiesWithinAABB(EntityMob.class, player.getEntityBoundingBox().grow(4, 2, 4))) {
            mob.knockBack(player, 1.1F, player.posX - mob.posX, player.posZ - mob.posZ);
            mob.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 60, 2));
            mob.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 60, 0));
        }
    }

    /** The blood knight drinks from the fallen. */
    @SubscribeEvent
    public static void slain(LivingDeathEvent event) {
        Entity from = event.getSource().getTrueSource();
        if (!(from instanceof EntityPlayerMP) || from == event.getEntity() || !ItemSuit.Suit.BLOODKNIGHT.worn((EntityPlayerMP) from)) return;
        ((EntityPlayerMP) from).heal(4);
        dust((EntityPlayerMP) from, EnumParticleTypes.HEART, 3, 1.8, .3);
    }
}
