package studio.osx2.necrocraft.client;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.Relic;
import studio.osx2.necrocraft.SandWormRig;
import studio.osx2.necrocraft.SpiderQueenLoot;

/** Draws a weapon in the hand from its Blockbench model, with its idle movement going. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class WeaponItemRenderer extends TileEntityItemStackRenderer {
    /** What belongs to the weapon itself; every other root of its model is part of the skill. */
    static final List<String> OWN = Arrays.asList("sword", "orbit", "smoke", "flakes", "crackle", "souls", "blade");
    private static final float UNIT = .0455F;
    private static final Map<String, RigMesh> MESHES = new HashMap<>();
    private static final WeaponItemRenderer INSTANCE = new WeaponItemRenderer();

    private WeaponItemRenderer() {}

    static void bind(Item item) { item.setTileEntityItemStackRenderer(INSTANCE); }

    static RigMesh mesh(String name) { return MESHES.computeIfAbsent(name, n -> new RigMesh(SandWormRig.of(n))); }

    static ResourceLocation texture(String name) { return new ResourceLocation(NecroCraft.ID, "textures/entity/" + name + ".png"); }

    private static String model(Item item) {
        String id = item.getRegistryName().getResourcePath();
        if (!id.startsWith("queen_")) return "weapon_" + id;
        return "weapon_queen_" + (id.equals("queen_blade") ? "crimson" : id.substring(6, id.length() - 6));
    }

    @Override public void renderByItem(ItemStack stack, float partial) {
        String name = model(stack.getItem());
        SandWormRig rig = SandWormRig.of(name);
        RigMesh mesh = mesh(name);
        Minecraft mc = Minecraft.getMinecraft();
        float seconds = (System.currentTimeMillis() % 400000L) / 1000F;
        float[][] pose = rig.pose("show", seconds % 4);
        mc.getTextureManager().bindTexture(texture(name));
        if (RigItemModel.slot) {
            icon(name, rig, mesh);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(.5F, -.44F, .5F);
        GlStateManager.scale(UNIT, UNIT, UNIT);
        // Just after the power is loosed the blade is thrown up and brought down.
        if (mc.player != null && stack == mc.player.getHeldItemMainhand() && stack.getItem() instanceof studio.osx2.necrocraft.ItemRelic) {
            Relic relic = ((studio.osx2.necrocraft.ItemRelic) stack.getItem()).relic;
            float left = mc.player.getCooldownTracker().getCooldown(stack.getItem(), partial);
            float since = (1 - left) * relic.cooldown;
            if (left > 0 && since < .9F) {
                float angle = since < .25F ? 40 * since / .25F : since < .45F ? 40 - 130 * (since - .25F) / .2F : -90 * (1 - (since - .45F) / .45F);
                GlStateManager.translate(0, 13, 0);
                GlStateManager.rotate(angle, 0, 0, 1);
                GlStateManager.translate(0, -13, 0);
            }
        }
        GlStateManager.enableBlend();
        GlStateManager.enableNormalize();
        for (int i = 0; i < rig.bones.length; i++) {
            if (rig.bones[i].parent >= 0 || !OWN.contains(rig.bones[i].name)) continue;
            // The blade stays in the fist: only what floats about it moves.
            if (rig.bones[i].name.equals("sword")) pose[i] = new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1};
            else pose[i][1] = 0;
            mesh.draw(i, pose);
        }
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }

    /** The turn of a weapon in a slot: tipped to point up and to the right, then a little round to show its depth. */
    private static final float TIP = -45, ROUND = 32;
    private static final Map<String, float[]> FITS = new HashMap<>();

    private static boolean solid(SandWormRig.Bone bone) { return bone.name.equals("sword") || bone.name.equals("blade"); }

    /** {scale, middle x, middle y, middle z} that make the turned weapon just fill a slot. */
    private static float[] fit(SandWormRig rig) {
        double[] low = {1e9, 1e9, 1e9}, high = {-1e9, -1e9, -1e9};
        float[][] still = rig.pose("", 0);
        double round = Math.toRadians(ROUND), tip = Math.toRadians(TIP);
        for (int i = 0; i < rig.bones.length; i++) {
            int root = i;
            while (rig.bones[root].parent >= 0) root = rig.bones[root].parent;
            if (!solid(rig.bones[root])) continue;
            for (float[] list : new float[][]{rig.bones[i].quads, rig.bones[i].glow})
                for (int v = 0; v + 4 < list.length; v += 5) {
                    net.minecraft.util.math.Vec3d at = rig.point(still, i, list[v], list[v + 1], list[v + 2]);
                    double x = at.x * Math.cos(round) + at.z * Math.sin(round), z = at.z * Math.cos(round) - at.x * Math.sin(round);
                    double[] seen = {x * Math.cos(tip) - at.y * Math.sin(tip), x * Math.sin(tip) + at.y * Math.cos(tip), z};
                    for (int k = 0; k < 3; k++) {
                        low[k] = Math.min(low[k], seen[k]);
                        high[k] = Math.max(high[k], seen[k]);
                    }
                }
        }
        double size = Math.max(high[0] - low[0], high[1] - low[1]);
        return new float[]{(float) (1.08 / size), (float) (low[0] + high[0]) / 2, (float) (low[1] + high[1]) / 2, (float) (low[2] + high[2]) / 2};
    }

    /** The very model of the hand, laid across a slot. */
    private static void icon(String name, SandWormRig rig, RigMesh mesh) {
        float[] fit = FITS.computeIfAbsent(name, n -> fit(rig));
        float[][] still = rig.pose("", 0);
        GlStateManager.pushMatrix();
        GlStateManager.translate(.5F, .5F, .5F);
        GlStateManager.scale(fit[0], fit[0], fit[0]);
        GlStateManager.translate(-fit[1], -fit[2], -fit[3]);
        GlStateManager.rotate(TIP, 0, 0, 1);
        GlStateManager.rotate(ROUND, 0, 1, 0);
        GlStateManager.enableNormalize();
        for (int i = 0; i < rig.bones.length; i++) if (rig.bones[i].parent < 0 && solid(rig.bones[i])) mesh.draw(i, still);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }

    @SubscribeEvent
    public static void register(ModelRegistryEvent event) {
        for (Relic relic : Relic.values())
            ModelLoader.setCustomModelResourceLocation(relic.item(), 0, new ModelResourceLocation(relic.item().getRegistryName(), "inventory"));
    }

    /** Runs after the queens' blades are set up: the new swords borrow the way the crimson blade is held. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void bake(ModelBakeEvent event) {
        ResourceLocation queen = SpiderQueenLoot.Items.BLADE.getRegistryName();
        IBakedModel held = event.getModelRegistry().getObject(new ModelResourceLocation(
                new ResourceLocation(queen.getResourceDomain(), queen.getResourcePath() + "_held"), "inventory"));
        if (held == null) return;
        for (Relic relic : Relic.values()) draw(event, relic.item(), held);
        draw(event, studio.osx2.necrocraft.ItemVenomDagger.ITEM, held);
    }

    private static void draw(ModelBakeEvent event, Item item, IBakedModel held) {
        event.getModelRegistry().putObject(new ModelResourceLocation(item.getRegistryName(), "inventory"), new RigItemModel(held));
        bind(item);
    }
}
