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
import studio.osx2.necrocraft.GoblinWilds;
import studio.osx2.necrocraft.NecroCraft;

/** Cool slate mist around the walls, fading over the rims. Doesn't touch fog density or outside biomes. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class GoblinRavineAtmosphere {
    private GoblinRavineAtmosphere(){}
    @SubscribeEvent public static void color(EntityViewRenderEvent.FogColors event){
        Entity e=event.getEntity();
        if(e==null||e.world.provider.getDimension()!=0||event.getState().getMaterial()!=Material.AIR
                ||e instanceof EntityLivingBase&&((EntityLivingBase)e).isPotionActive(MobEffects.BLINDNESS))return;
        BlockPos at=new BlockPos(e);
        if(!(e.world.getBiome(at) instanceof GoblinWilds))return;
        int n=0;
        for(int x=-8;x<=8;x+=8)for(int z=-8;z<=8;z+=8){
            BlockPos p=at.add(x,0,z);
            if(e.world.isBlockLoaded(p,false)&&e.world.getBiome(p) instanceof GoblinWilds)n++;
        }
        float weight=n/9F*(float)Math.max(.16,.67-Math.max(0,e.posY-76)*.013);
        float r=event.getRed(),g=event.getGreen(),b=event.getBlue(),l=.27F*r+.56F*g+.17F*b;
        float cool=e.posY>73?.62F:.79F;
        event.setRed(r+(.86F*l-r)*weight*cool);
        event.setGreen(g+(.96F*l-g)*weight*cool);
        event.setBlue(b+(1.08F*l-b)*weight*cool);
    }
}
