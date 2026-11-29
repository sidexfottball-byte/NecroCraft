package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class PetSafety {
    private static final String DISABLED="NecroPetProtectionOff";
    private PetSafety() {}

    static boolean enabled(EntityPlayer player) {
        return !player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getBoolean(DISABLED);
    }

    static void set(EntityPlayerMP player,boolean enabled) {
        if (!player.isEntityAlive() || player.isSpectator() || enabled(player)==enabled) return;
        NBTTagCompound data=player.getEntityData();
        NBTTagCompound saved=data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        saved.setBoolean(DISABLED,!enabled);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG,saved);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.squad.protection_"+(enabled?"on":"off")),true);
        SquadStatus.send(player);
    }

    private static boolean blocks(Entity attacker,Entity target) {
        return attacker instanceof EntityPlayerMP && attacker.getUniqueID().equals(Servants.ownerOf(target))
                && enabled((EntityPlayer)attacker);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void melee(AttackEntityEvent event) {
        if (blocks(event.getEntityPlayer(),event.getTarget())) event.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void damage(LivingAttackEvent event) {
        if (blocks(event.getSource().getTrueSource(),event.getEntityLiving())) event.setCanceled(true);
    }
}
