package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class WoolCocoonSkill implements SheepSkill.Command {
    private static final Map<EntityPlayerMP, Float> PROTECTED = new WeakHashMap<>();

    @Override
    public int slot() { return 1; }

    @Override
    public int cooldownSeconds() { return SheepSkills.CONFIG.cocoonCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySheep sheep, BestiaryProgress progress, int rank) {
        if (PROTECTED.containsKey(owner)) {
            SheepSkills.status(owner, "cocoon_active");
            return false;
        }
        NecroCraftConfig.SheepSkills config = SheepSkills.CONFIG;
        PROTECTED.put(owner, (float) atRank(config.cocoonFirstAbsorption, config.cocoonLastAbsorption, rank));
        particles(owner, 28);
        sheep.playSound(SoundEvents.BLOCK_CLOTH_PLACE, 1, 1);
        SheepSkills.status(owner, "cocoon_ready");
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void absorb(LivingDamageEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP) || event.getAmount() <= 0
                || event.getSource().getImmediateSource() == null) return;
        EntityPlayerMP owner = (EntityPlayerMP) event.getEntityLiving();
        Float shield = PROTECTED.remove(owner);
        if (shield == null) return;
        event.setAmount(Math.max(0, event.getAmount() - shield));
        particles(owner, 44);
        owner.playSound(SoundEvents.BLOCK_CLOTH_BREAK, 1, .9F);
    }

    @SubscribeEvent
    public static void die(LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP) PROTECTED.remove(event.getEntityLiving());
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) { PROTECTED.remove(event.player); }

    @SubscribeEvent
    public static void changeWorld(PlayerEvent.PlayerChangedDimensionEvent event) { PROTECTED.remove(event.player); }

    private static void particles(EntityPlayerMP owner, int count) {
        owner.getServerWorld().spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                owner.posX, owner.posY + owner.height * .5, owner.posZ,
                count, .32, .48, .32, .14, Block.getStateId(Blocks.WOOL.getDefaultState()));
    }

    static void clearSession() { PROTECTED.clear(); }
}
