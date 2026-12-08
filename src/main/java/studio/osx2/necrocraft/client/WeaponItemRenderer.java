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
        for (Relic relic : Relic.values()) {
            ModelResourceLocation key = new ModelResourceLocation(relic.item().getRegistryName(), "inventory");
            IBakedModel icon = event.getModelRegistry().getObject(key);
            if (icon == null) continue;
            event.getModelRegistry().putObject(key, new RigItemModel(held, icon));
            bind(relic.item());
        }
    }
}
