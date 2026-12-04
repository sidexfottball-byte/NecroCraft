package studio.osx2.necrocraft.client;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.InfectedSwamp;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class SwampFog {
    private SwampFog() {}

    @SubscribeEvent public static void color(EntityViewRenderEvent.FogColors event) {
        Entity viewer=event.getEntity();
        if(viewer==null || event.getState().getMaterial()!=Material.AIR || viewer.world.provider.getDimension()!=0
                || viewer instanceof EntityLivingBase && ((EntityLivingBase)viewer).isPotionActive(MobEffects.BLINDNESS)) return;
        double eye=viewer.posY+viewer.getEyeHeight(), sea=viewer.world.getSeaLevel();
        float vertical=(float)Math.max(0,1-Math.abs(eye-sea-3)/18);
        if(vertical==0) return;
        BlockPos pos=new BlockPos(viewer.posX,eye,viewer.posZ);
        float weight=0;
        for(int x=-4;x<=4;x+=4) for(int z=-4;z<=4;z+=4)
            if(viewer.world.getBiome(pos.add(x,0,z)) instanceof InfectedSwamp) weight+=1F/9;
        float tint=weight*vertical;
        event.setRed(event.getRed()*(1-.46F*tint));
        event.setGreen(event.getGreen()*(1-.18F*tint));
        event.setBlue(event.getBlue()*(1-.44F*tint));
    }
}
