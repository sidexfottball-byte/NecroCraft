package studio.osx2.necrocraft;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class SwampWater {
    private static final String EXPOSURE="NecroCraftSwampWaterTicks";

    private SwampWater() {}

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player=event.player;
        if(event.phase!=TickEvent.Phase.END || player.world.isRemote) return;
        NBTTagCompound data=player.getEntityData();
        BlockPos feet=new BlockPos(player.posX,player.posY+.1,player.posZ);
        boolean contaminated=!player.isCreative() && !player.isSpectator() && player.isEntityAlive()
                && player.world.provider.getDimension()==0 && player.isInWater()
                && player.world.getBlockState(feet).getMaterial()==Material.WATER
                && player.world.getBiome(feet)==InfectedSwamp.biome();
        if(!contaminated) {
            data.removeTag(EXPOSURE);
            return;
        }
        int exposure=Math.min(40,data.getInteger(EXPOSURE)+1);
        data.setInteger(EXPOSURE,exposure);
        if(exposure==40 && (player.ticksExisted%20==0 || !player.isPotionActive(MobEffects.POISON))) {
            PotionEffect poison=player.getActivePotionEffect(MobEffects.POISON);
            if(poison==null || poison.getAmplifier()==0 && poison.getDuration()<45)
                player.addPotionEffect(new PotionEffect(MobEffects.POISON,65,0));
        }
    }
}
