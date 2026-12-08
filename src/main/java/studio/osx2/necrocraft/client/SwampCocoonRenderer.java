package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import studio.osx2.necrocraft.SwampCocoons;

final class SwampCocoonRenderer extends TileEntitySpecialRenderer<SwampCocoons.Visual> {
    @Override public void render(SwampCocoons.Visual tile, double x, double y, double z, float partial,
                                 int destroyStage, float alpha) {
        boolean loot = tile.loot();
        float height = loot ? QueenMarkerRenderer.LOOT_HEIGHT : QueenMarkerRenderer.BROOD_HEIGHT;
        float width = loot ? QueenMarkerRenderer.LOOT_WIDTH : QueenMarkerRenderer.BROOD_WIDTH;
        float bodyHeight = loot ? .94F : .77F;
        float base = .96F - bodyHeight;
        float scale = bodyHeight / height;
        int seed = tile.getPos().hashCode() & 3;
        float brightness = tile.getWorld().getLightBrightness(tile.getPos());
        // Share resting display lists across blocks in the same light band.
        float light = .28F + .46F * (Math.round(brightness * 4) / 4F);
        GlStateManager.pushMatrix();
        try {
            float shake = tile.shake(partial);
            GlStateManager.translate(x + .5, y + 1, z + .5);
            if (shake > 0) {
                float phase = tile.shakePhase(partial);
                GlStateManager.rotate((float) Math.sin(phase) * 11F * shake, 1, 0, 0);
                GlStateManager.rotate((float) Math.sin(phase * 1.3 + 1) * 11F * shake, 0, 0, 1);
            }
            GlStateManager.translate(0, base - 1, 0);
            GlStateManager.rotate(seed * 90F, 0, 1, 0);
            GlStateManager.scale(scale, scale, scale);
            if (loot) {
                GlStateManager.color(light, light, light, 1);
                QueenMarkerRenderer.drawBones();
            }
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.scale(width, height, width);
            HealingCocoonMesh.render(false, 0, 0, (1.005F - base) / bodyHeight, light, seed);
        } finally {
            GlStateManager.popMatrix();
        }
    }
}
