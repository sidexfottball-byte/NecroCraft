package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntitySpiderQueen;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class QueenCameraShake {
    private QueenCameraShake() {}

    @SubscribeEvent
    public static void onCamera(EntityViewRenderEvent.CameraSetup event) {
        Entity viewer = event.getEntity();
        if (viewer == null || Minecraft.getMinecraft().world == null) return;
        float pitch = 0, roll = 0;
        for (EntitySpiderQueen queen : viewer.world.getEntitiesWithinAABB(EntitySpiderQueen.class,
                viewer.getEntityBoundingBox().grow(18))) {
            float age = queen.landingShake((float) event.getRenderPartialTicks());
            if (age >= 11 || age < 0) continue;
            float force = (1 - age / 11) * Math.max(0, 1 - viewer.getDistance(queen) / 18);
            pitch += (float) Math.sin(age * 2.1F) * 1.8F * force;
            roll += (float) Math.sin(age * 1.43F) * .95F * force;
        }
        event.setPitch(event.getPitch() + Math.max(-1.8F, Math.min(1.8F, pitch)));
        event.setRoll(event.getRoll() + Math.max(-.95F, Math.min(.95F, roll)));
    }
}
