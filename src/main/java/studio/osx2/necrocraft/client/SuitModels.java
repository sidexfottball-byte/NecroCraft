package studio.osx2.necrocraft.client;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Rotations;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.ItemSuit;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** Draws the suits from their Blockbench bones: each bone follows its limb of the body, and a slot shows the piece itself. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SuitModels {
    private static final Map<String, Body> BODIES = new HashMap<>();

    static {
        ItemSuit.models = (suit, slot) -> BODIES.computeIfAbsent(suit.id + slot, key -> new Body(suit.id, slot));
    }

    private SuitModels() {}

    /** The bones of the model that make up what is worn in a slot. */
    private static String[] bones(EntityEquipmentSlot slot) {
        switch (slot) {
            case HEAD: return new String[]{"head"};
            case CHEST: return new String[]{"body", "armR", "armL"};
            case LEGS: return new String[]{"legR", "legL"};
            default: return new String[]{"bootR", "bootL"};
        }
    }

    /** The idle movement, with the limbs themselves left still: the body of the wearer moves them. */
    private static float[][] pose(SandWormRig rig) {
        float[][] pose = rig.pose("show", System.currentTimeMillis() % 4000L / 1000F);
        for (int i = 0; i < rig.bones.length; i++)
            if (rig.bones[i].parent < 0) pose[i] = new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1};
        return pose;
    }

    private static final class Body extends ModelBiped {
        private final String name;
        private final EntityEquipmentSlot slot;

        Body(String suit, EntityEquipmentSlot slot) {
            super(0F);
            name = "armor_" + suit;
            this.slot = slot;
        }

        @Override public void render(Entity entity, float step, float speed, float age, float yaw, float pitch, float scale) {
            setRotationAngles(step, speed, age, yaw, pitch, scale, entity);
            if (entity instanceof EntityArmorStand) stand(this, (EntityArmorStand) entity);
            SandWormRig rig = SandWormRig.of(name);
            RigMesh mesh = WeaponItemRenderer.mesh(name);
            float[][] pose = pose(rig);
            GlStateManager.pushMatrix();
            if (isChild) {
                GlStateManager.scale(.75F, .75F, .75F);
                GlStateManager.translate(0, 16 * scale, 0);
            }
            if (entity.isSneaking()) GlStateManager.translate(0, .2F, 0);
            GlStateManager.enableNormalize();
            for (String bone : bones(slot)) {
                int index = rig.bone(bone);
                if (index < 0) continue;
                ModelRenderer limb;
                float x = 0, y = 0;
                if (bone.equals("head")) limb = bipedHead;
                else if (bone.equals("body")) limb = bipedBody;
                else if (bone.startsWith("arm")) {
                    boolean right = bone.endsWith("R");
                    limb = right ? bipedRightArm : bipedLeftArm;
                    x = right ? -5 : 5;
                    y = 2;
                } else {
                    boolean right = bone.endsWith("R");
                    limb = right ? bipedRightLeg : bipedLeftLeg;
                    x = right ? -1.9F : 1.9F;
                    y = 12;
                }
                GlStateManager.pushMatrix();
                limb.postRender(scale);
                // from the limb's joint back to the neck, then from the drawing's way up to the body's
                GlStateManager.translate(-x * scale, (24 - y) * scale, 0);
                GlStateManager.rotate(180, 0, 0, 1);
                GlStateManager.scale(scale, scale, scale);
                mesh.draw(index, pose);
                GlStateManager.popMatrix();
            }
            GlStateManager.disableNormalize();
            GlStateManager.popMatrix();
        }
    }

    /** An armour stand holds its own pose; the look of a living wearer does not apply to it. */
    private static void stand(ModelBiped model, EntityArmorStand stand) {
        turn(model.bipedHead, stand.getHeadRotation());
        turn(model.bipedBody, stand.getBodyRotation());
        turn(model.bipedRightArm, stand.getRightArmRotation());
        turn(model.bipedLeftArm, stand.getLeftArmRotation());
        turn(model.bipedRightLeg, stand.getRightLegRotation());
        turn(model.bipedLeftLeg, stand.getLeftLegRotation());
    }

    private static void turn(ModelRenderer limb, Rotations by) {
        limb.rotateAngleX = (float) Math.toRadians(by.getX());
        limb.rotateAngleY = (float) Math.toRadians(by.getY());
        limb.rotateAngleZ = (float) Math.toRadians(by.getZ());
    }

    // ------------------------------------------------------------------------------------------------ the pieces as items

    private static final float TURN = 218, TILT = 18;

    /** Standing still, with the two legs and boots a little apart so a slot shows them as two. */
    private static float[][] shown(SandWormRig rig) {
        float[][] pose = rig.pose("", 0);
        for (String side : new String[]{"legR", "bootR", "legL", "bootL"}) {
            int index = rig.bone(side);
            if (index >= 0) pose[index][0] += side.endsWith("R") ? 1.2F : -1.2F;
        }
        return pose;
    }

    private static final Map<String, float[]> FITS = new HashMap<>();

    /** {scale, middle x, middle y, middle z} of the piece as turned to the viewer, with all that hangs from its bones. */
    private static float[] fit(SandWormRig rig, EntityEquipmentSlot slot) {
        double[] low = {1e9, 1e9, 1e9}, high = {-1e9, -1e9, -1e9};
        float[][] still = shown(rig);
        double turn = Math.toRadians(TURN), tilt = Math.toRadians(TILT);
        List<String> roots = Arrays.asList(bones(slot));
        for (int index = 0; index < rig.bones.length; index++) {
            int up = index;
            while (up >= 0 && !roots.contains(rig.bones[up].name)) up = rig.bones[up].parent;
            if (up < 0) continue;
            for (float[] list : new float[][]{rig.bones[index].quads, rig.bones[index].glow})
                for (int v = 0; v + 4 < list.length; v += 5) {
                    Vec3d at = rig.point(still, index, list[v], list[v + 1], list[v + 2]);
                    double x = at.x * Math.cos(turn) + at.z * Math.sin(turn), z = at.z * Math.cos(turn) - at.x * Math.sin(turn);
                    double[] seen = {x, at.y * Math.cos(tilt) - z * Math.sin(tilt), z * Math.cos(tilt) + at.y * Math.sin(tilt)};
                    for (int k = 0; k < 3; k++) {
                        low[k] = Math.min(low[k], seen[k]);
                        high[k] = Math.max(high[k], seen[k]);
                    }
                }
        }
        double size = Math.max(high[0] - low[0], high[1] - low[1]);
        return new float[]{(float) (.95 / size), (float) (low[0] + high[0]) / 2, (float) (low[1] + high[1]) / 2, (float) (low[2] + high[2]) / 2};
    }

    private static final class Item extends TileEntityItemStackRenderer {
        @Override public void renderByItem(ItemStack stack, float partial) {
            ItemSuit piece = (ItemSuit) stack.getItem();
            String name = "armor_" + piece.suit.id;
            SandWormRig rig = SandWormRig.of(name);
            RigMesh mesh = WeaponItemRenderer.mesh(name);
            float[] fit = FITS.computeIfAbsent(name + piece.armorType, key -> fit(rig, piece.armorType));
            float[][] still = shown(rig);
            Minecraft.getMinecraft().getTextureManager().bindTexture(WeaponItemRenderer.texture(name));
            GlStateManager.pushMatrix();
            GlStateManager.translate(.5F, .5F, .5F);
            GlStateManager.scale(fit[0], fit[0], fit[0]);
            GlStateManager.translate(-fit[1], -fit[2], -fit[3]);
            GlStateManager.rotate(TILT, 1, 0, 0);
            GlStateManager.rotate(TURN, 0, 1, 0);
            GlStateManager.enableNormalize();
            for (String bone : bones(piece.armorType)) {
                int index = rig.bone(bone);
                if (index >= 0) mesh.draw(index, still);
            }
            GlStateManager.disableNormalize();
            GlStateManager.popMatrix();
        }
    }

    @SubscribeEvent
    public static void register(ModelRegistryEvent event) {
        for (ItemSuit.Suit suit : ItemSuit.Suit.values())
            for (int i = 0; i < 4; i++)
                ModelLoader.setCustomModelResourceLocation(suit.piece(i), 0, new ModelResourceLocation(suit.piece(i).getRegistryName(), "inventory"));
    }

    @SubscribeEvent
    public static void bake(ModelBakeEvent event) {
        TileEntityItemStackRenderer renderer = new Item();
        for (ItemSuit.Suit suit : ItemSuit.Suit.values())
            for (int i = 0; i < 4; i++) {
                ModelResourceLocation key = new ModelResourceLocation(suit.piece(i).getRegistryName(), "inventory");
                IBakedModel usual = event.getModelRegistry().getObject(key);
                if (usual == null) continue;
                event.getModelRegistry().putObject(key, new PieceModel(usual));
                suit.piece(i).setTileEntityItemStackRenderer(renderer);
            }
    }

    private static final class PieceModel extends net.minecraftforge.client.model.BakedModelWrapper<IBakedModel> {
        PieceModel(IBakedModel usual) { super(usual); }

        @Override public boolean isBuiltInRenderer() { return true; }

        @Override public boolean isGui3d() { return true; }

        @Override public org.apache.commons.lang3.tuple.Pair<? extends IBakedModel, javax.vecmath.Matrix4f> handlePerspective(
                net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType camera) {
            return org.apache.commons.lang3.tuple.Pair.of(this, originalModel.handlePerspective(camera).getRight());
        }
    }
}
