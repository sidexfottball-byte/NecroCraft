package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import studio.osx2.necrocraft.EntityTavernSeat;

/** The seat is invisible; the renderer only has to exist. */
public final class TavernSeatRender extends Render<EntityTavernSeat> {
    public static void register() { RenderingRegistry.registerEntityRenderingHandler(EntityTavernSeat.class, TavernSeatRender::new); }

    public TavernSeatRender(RenderManager manager) { super(manager); }

    @Override public void doRender(EntityTavernSeat entity, double x, double y, double z, float yaw, float partial) {}

    @Override protected ResourceLocation getEntityTexture(EntityTavernSeat entity) { return null; }

    @Override public boolean shouldRender(EntityTavernSeat entity, net.minecraft.client.renderer.culling.ICamera camera, double x, double y, double z) { return false; }
}
