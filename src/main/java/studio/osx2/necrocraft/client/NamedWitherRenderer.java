package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderWitherSkeleton;
import net.minecraft.entity.monster.AbstractSkeleton;
import studio.osx2.necrocraft.NamedShadows;
import studio.osx2.necrocraft.ServantType;
import net.minecraft.entity.monster.EntityWitherSkeleton;

/** Hands the named knights to their own renderers; every other wither skeleton looks as it always did. */
final class NamedWitherRenderer extends RenderWitherSkeleton {
    private final ShadowKnightRenderer igris, bellion;

    NamedWitherRenderer(RenderManager manager) {
        super(manager);
        igris = new ShadowKnightRenderer(manager, "shadow_igris", NamedShadowDesign.igris(), 1.2F);
        bellion = new ShadowKnightRenderer(manager, "shadow_bellion", NamedShadowDesign.bellion(), 1.3F);
    }

    @Override public void doRender(AbstractSkeleton entity, double x, double y, double z, float yaw, float partial) {
        ServantType named = NamedShadows.of(entity);
        if (named == ServantType.IGRIS) igris.doRender((EntityWitherSkeleton) entity, x, y, z, yaw, partial);
        else if (named == ServantType.BELLION) bellion.doRender((EntityWitherSkeleton) entity, x, y, z, yaw, partial);
        else super.doRender(entity, x, y, z, yaw, partial);
    }
}
