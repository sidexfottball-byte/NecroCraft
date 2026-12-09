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
    private static final String DISABLED="NecroPetProtectionOff", FOREIGN="NecroForeignPetHits";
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

    /** Whether this player has chosen that their blows may hurt the servants of others. Off until chosen. */
    static boolean hitsForeign(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getBoolean(FOREIGN);
    }

    static void setForeign(EntityPlayerMP player,boolean hits) {
        if (!player.isEntityAlive() || player.isSpectator() || hitsForeign(player)==hits) return;
        NBTTagCompound data=player.getEntityData();
        NBTTagCompound saved=data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        saved.setBoolean(FOREIGN,hits);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG,saved);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.squad.foreign_"+(hits?"on":"off")),true);
        SquadStatus.send(player);
    }

    private static boolean blocks(Entity attacker,Entity target) {
        if (!(attacker instanceof EntityPlayerMP)) return false;
        java.util.UUID owner=Servants.ownerOf(target);
        if (owner==null) return false;
        EntityPlayer player=(EntityPlayer)attacker;
        return owner.equals(player.getUniqueID()) ? enabled(player) : !hitsForeign(player);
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
