package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelManager;
import net.minecraft.client.renderer.texture.TextureMap;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.ItemStack;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityGoblinProp;
import studio.osx2.necrocraft.GoblinDecor;
import studio.osx2.necrocraft.GoblinDomesticProps;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** The furnishings of the lair; the hung skeletons sway, each in its own time. */
final class GoblinPropRenderer extends Render<EntityGoblinProp> {
    private final RigMesh[] meshes = new RigMesh[EntityGoblinProp.KINDS.length];

    private final RigMesh[] goldStages = new RigMesh[4];

    private static int goldStage(int count) {
        return count == 0 ? 0 : count <= 3 ? 1 : count <= 9 ? 2 : count <= 19 ? 3 : 4;
    }

    GoblinPropRenderer(RenderManager manager) { super(manager); }

    @Override protected ResourceLocation getEntityTexture(EntityGoblinProp prop) {
        if (prop.kind() == EntityGoblinProp.BANNER_POLE && (prop.bannerPattern() != 0 || prop.bannerDye() != 0))
            return new ResourceLocation(NecroCraft.ID, "textures/entity/banner/" + prop.bannerPattern() + "_" + prop.bannerDye() + ".png");
        return new ResourceLocation(NecroCraft.ID, "textures/entity/goblin_prop_" + EntityGoblinProp.KINDS[prop.kind()] + ".png");
    }

    @Override public void doRender(EntityGoblinProp prop, double x, double y, double z, float yaw, float partial) {
        int kind = prop.kind();
        int goldStage = kind == EntityGoblinProp.GOLD_PILE ? goldStage(prop.storedGold()) : goldStages.length;
        boolean partialPile = goldStage < goldStages.length;
        SandWormRig rig = SandWormRig.of("goblin_prop_" + EntityGoblinProp.KINDS[kind] + (partialPile ? "_stage_" + goldStage : ""));
        RigMesh[] cache = partialPile ? goldStages : meshes;
        int slot = partialPile ? goldStage : kind;
        if (cache[slot] == null) cache[slot] = new RigMesh(rig);
        RigMesh mesh = cache[slot];
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180 - prop.rotationYaw, 0, 1, 0);
        float size = prop.kind() == EntityGoblinProp.GREAT_THRONE ? studio.osx2.necrocraft.EntityGoblinKing.THRONE_SIZE : 1;
        GlStateManager.scale(size / 16F, size / 16F, size / 16F);
        GlStateManager.enableNormalize();
        bindEntityTexture(prop);
        float length = rig.length("sway");
        float[][] pose = rig.pose(length > 0 ? "sway" : "", length > 0 ? ((prop.ticksExisted + partial) / 20 + prop.getEntityId() * .37F) % length : 0);
        if (kind == EntityGoblinProp.DRUM) {
            int membrane = rig.bone("membrane");
            if (membrane >= 0) pose[membrane][1] = prop.drumDeflection(partial);
        }
        if (kind==EntityGoblinProp.HANGING || kind==EntityGoblinProp.SKULLS) {
            int body=rig.bone(kind==EntityGoblinProp.HANGING?"hanging_body":"skulls_body");
            if(body>=0) pose[body][5]+=prop.trophySwing(partial);
        }
        for (int i = 0; i < rig.bones.length; i++) if (rig.bones[i].parent < 0) mesh.draw(i, pose, prop.isFurnishingLit());
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
        ItemStack display=kind==EntityGoblinProp.CAGE?prop.cageTorchVisual():prop.domesticDisplay();
        if (display.isEmpty()) return;
        if(kind==EntityGoblinProp.RACK) {
            renderRackFood(prop,display,x,y,z,partial);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,y+(kind==EntityGoblinProp.CAGE?-2.12D:.78D),z);
        GlStateManager.rotate(180-prop.rotationYaw,0,1,0);
        if(kind==EntityGoblinProp.CAGE) {
            GlStateManager.translate(.23D,0,.24D);
            GlStateManager.scale(.64F,.64F,.64F);
        } else {
            GlStateManager.translate(.035D,0,-.12D);
            GlStateManager.rotate(18F,1,0,0);
            GlStateManager.scale(.34F,.34F,.34F);
        }
        Minecraft.getMinecraft().getRenderItem().renderItem(display,ItemCameraTransforms.TransformType.NONE);
        GlStateManager.popMatrix();
    }

    /** The prop already syncs the occupied slot and the ready ration; this is only its display. */
    private void renderRackFood(EntityGoblinProp prop,ItemStack display,double x,double y,double z,float partial) {
        RenderItem renderer=Minecraft.getMinecraft().getRenderItem();
        ModelManager models=renderer.getItemModelMesher().getModelManager();
        boolean dry=display.getItem()==GoblinDomesticProps.RATION;
        IBakedModel hook=models.getModel(GoblinDecor.Models.RACK_HOOK);
        IBakedModel meat=dry?renderer.getItemModelMesher().getItemModel(display):models.getModel(GoblinDecor.Models.RACK_STEAK);
        if(meat==models.getMissingModel())return;
        int previousTexture=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x,y,z);
            GlStateManager.rotate(180-prop.rotationYaw,0,1,0);
            GlStateManager.translate(.14D,1.46D,.11D);
            GlStateManager.color(1,1,1,1);
            if(hook!=models.getMissingModel())renderer.renderItem(display,hook);
            // Put the pivot at the tip of the hook, not at the middle of the meat.
            GlStateManager.translate(0,-.205D,.136D);
            GlStateManager.rotate((float)Math.sin((prop.ticksExisted+partial)*.14F)*2.5F,0,0,1);
            GlStateManager.translate(0,-.215D,0);
            GlStateManager.scale(.72F,.72F,.72F);
            renderer.renderItem(display,meat);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.bindTexture(previousTexture);
        }
    }
}
