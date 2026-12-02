package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class AbyssDarkness {
    public static final int AMPLIFIER = 2, TORCH_AMPLIFIER = 3, PLACED_TORCH_AMPLIFIER = 4;
    private static final Map<EntityPlayerMP, Applied> EFFECTS = new WeakHashMap<>();

    private AbyssDarkness() {}

    static void blind(EntityPlayerMP player) {
        if (HeldTorchLight.holdingTorch(player)) return;
        Applied applied = EFFECTS.computeIfAbsent(player, key -> new Applied());
        applied.attackUntil = player.world.getTotalWorldTime() + 120;
        refresh(player, applied, 120, AMPLIFIER);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        Applied applied = EFFECTS.get(player);
        if (!player.isEntityAlive() || player.isSpectator() || player.isCreative()) {
            if (applied != null) clear(player, applied);
            return;
        }
        long now = player.world.getTotalWorldTime();
        boolean attack = applied != null && now < applied.attackUntil;
        if (!attack && !QueenDungeons.insideAbyss(player.getServerWorld(), player.getPosition())) {
            if (applied != null) clear(player, applied);
            return;
        }
        if (QueenDungeons.abyssLitPuzzle(player.getServerWorld(), player)) {
            if (applied != null) clear(player, applied);
            return;
        }
        applied = EFFECTS.computeIfAbsent(player, key -> new Applied());
        if (now >= applied.nextTorchCheck) {
            applied.placedTorch = QueenDungeons.nearAbyssTorch(player.getServerWorld(), player);
            applied.nextTorchCheck = now + 5;
        }
        boolean placed = applied.placedTorch;
        boolean torch=HeldTorchLight.holdingTorch(player) || placed;
        if (torch) applied.attackUntil=0;
        int range=placed ? PLACED_TORCH_AMPLIFIER : torch ? TORCH_AMPLIFIER : AMPLIFIER;
        if ((now&7)==0 || applied.effect==null || applied.effect.getAmplifier()!=range)
            refresh(player,applied,attack && !torch?120:36,range);
    }

    private static void refresh(EntityPlayerMP player, Applied applied, int duration, int range) {
        PotionEffect previous = player.getActivePotionEffect(MobEffects.BLINDNESS);
        if (previous != null && previous != applied.effect) return;
        if (previous!=null && previous.getAmplifier()!=range) player.removePotionEffect(MobEffects.BLINDNESS);
        player.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, duration, range, true, false));
        applied.effect = player.getActivePotionEffect(MobEffects.BLINDNESS);
    }

    private static void clear(EntityPlayerMP player, Applied applied) {
        if (applied.effect != null && player.getActivePotionEffect(MobEffects.BLINDNESS) == applied.effect)
            player.removePotionEffect(MobEffects.BLINDNESS);
        EFFECTS.remove(player);
    }

    private static final class Applied {
        PotionEffect effect;
        long attackUntil;
        long nextTorchCheck;
        boolean placedTorch;
    }
}
