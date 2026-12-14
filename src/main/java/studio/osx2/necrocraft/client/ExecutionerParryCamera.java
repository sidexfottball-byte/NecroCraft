package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntityCrimsonExecutioner;
import studio.osx2.necrocraft.ExecutionerParry;
import studio.osx2.necrocraft.NecroCraft;

/** Only the local player's view is bumped; aiming and actor rotation stay untouched. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class ExecutionerParryCamera {
    private ExecutionerParryCamera(){}

    @SubscribeEvent
    public static void onCamera(EntityViewRenderEvent.CameraSetup event){
        Minecraft mc=Minecraft.getMinecraft();
        Entity viewer=event.getEntity();
        if(mc.world==null||viewer==null||viewer!=mc.player||!viewer.isEntityAlive()||mc.isGamePaused())return;
        double kick=0;
        int direction=1;
        for(EntityCrimsonExecutioner mob:mc.world.getEntitiesWithinAABB(EntityCrimsonExecutioner.class,viewer.getEntityBoundingBox().grow(7))){
            if(mob.lockPlayer()!=viewer.getEntityId()||!mob.isEntityAlive())continue;
            double pulse=ExecutionerParry.cameraKick(mob.phase(),mob.phaseAge()+event.getRenderPartialTicks());
            if(pulse>kick){kick=pulse;direction=mob.mirrored()?-1:1;}
        }
        if(kick<=0)return;
        event.setPitch(event.getPitch()-(float)(1.04*kick));
        event.setRoll(event.getRoll()+(float)(.61*kick*direction));
        // No real yaw, pitch, positional or input changes and no shake
        // while the player is still reading the timing bar.
    }
}
