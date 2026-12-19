package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntityLairPortal;
import studio.osx2.necrocraft.GateRules;

import javax.annotation.Nullable;

/** A Queen's portal is drawn like any other gate of the System: the oval of its rank, and the way back in the pale one. */
@SideOnly(Side.CLIENT)
final class LairPortalRenderer extends Render<EntityLairPortal> {
    LairPortalRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(EntityLairPortal portal, double x, double y, double z, float yaw, float partialTicks) {
        int rank = portal.kind().rank();
        double age = portal.ticksExisted + partialTicks;
        if (portal.templeMode() == 1) GateRenderer.paint(renderManager, x, y, z, age, 0xb67cff, 1.15F, null);
        else if (portal.templeMode() == 2 || portal.back()) GateRenderer.paint(renderManager, x, y, z, age, 0xd8f4ff, .8F, null);
        else GateRenderer.paint(renderManager, x, y, z, age, GateRules.COLORS[rank], 1 + rank * .09F,
                GateRules.LETTERS[rank], RunePortalRitualFx.openingScale(portal, partialTicks));
    }

    @Override
    @Nullable
    protected ResourceLocation getEntityTexture(EntityLairPortal portal) { return null; }
}