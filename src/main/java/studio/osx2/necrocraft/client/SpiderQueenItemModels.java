package studio.osx2.necrocraft.client;

import com.google.common.collect.ImmutableMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.client.model.obj.OBJLoader;
import net.minecraftforge.client.model.obj.OBJModel;
import net.minecraftforge.client.model.pipeline.LightUtil;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.common.ForgeModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.commons.lang3.tuple.Pair;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SpiderQueenLoot;

import javax.annotation.Nullable;
import javax.vecmath.Matrix4f;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SpiderQueenItemModels {
    private static final ResourceLocation BLADE_MESH = new ResourceLocation(NecroCraft.ID, "item/queen_blade.obj");
    private static final VertexFormat GLOW_FORMAT = new VertexFormat(DefaultVertexFormats.ITEM).addElement(
            new VertexFormatElement(1, VertexFormatElement.EnumType.USHORT, VertexFormatElement.EnumUsage.UV, 2));
    private static final float GLOW_LIGHT = 15F * 32 / 65535;

    private SpiderQueenItemModels() {}

    private static ModelResourceLocation heldLocation(Item item) {
        ResourceLocation id = item.getRegistryName();
        return new ModelResourceLocation(new ResourceLocation(id.getResourceDomain(), id.getResourcePath() + "_held"), "inventory");
    }

    @SubscribeEvent
    public static void register(ModelRegistryEvent event) {
        OBJLoader.INSTANCE.addDomain(NecroCraft.ID);
        Item connector=studio.osx2.necrocraft.AbyssControls.CONNECTOR;
        ModelLoader.setCustomModelResourceLocation(connector,0,new ModelResourceLocation(connector.getRegistryName(),"inventory"));
        for (Item item : SpiderQueenLoot.Items.all()) {
            ModelResourceLocation icon = new ModelResourceLocation(item.getRegistryName(), "inventory");
            ModelLoader.setCustomModelResourceLocation(item, 0, icon);
            if (item instanceof ItemSword || item instanceof ItemArmor) {
                ModelLoader.registerItemVariants(item, heldLocation(item));
            }
        }
    }

    @SubscribeEvent
    public static void bake(ModelBakeEvent event) {
        IModel bladeMesh = ModelLoaderRegistry.getModelOrLogError(BLADE_MESH, "Could not load the Queen blade mesh");
        IBakedModel missing = event.getModelManager().getMissingModel();
        for (Item item : SpiderQueenLoot.Items.all()) {
            if (!(item instanceof ItemSword || item instanceof ItemArmor)) continue;
            ModelResourceLocation iconKey = new ModelResourceLocation(item.getRegistryName(), "inventory");
            ModelResourceLocation heldKey = heldLocation(item);
            IBakedModel icon = event.getModelRegistry().getObject(iconKey);
            IBakedModel held = event.getModelRegistry().getObject(heldKey);
            if (icon == null || held == null || icon == missing || held == missing) continue;
            // The swords are drawn from their Blockbench models; the held JSON still says how they sit in the hand.
            if (item instanceof ItemSword) {
                event.getModelRegistry().putObject(iconKey, new RigItemModel(held, icon));
                WeaponItemRenderer.bind(item);
                continue;
            }
            IBakedModel geometry = held;
            if (item instanceof ItemSword) {
                // The held JSON keeps its vanilla perspectives and stitches the variant's two atlases.
                ModelBlock materials = ModelLoaderRegistry.getModelOrMissing(heldKey).asVanillaModel().orElse(null);
                if (!(bladeMesh instanceof OBJModel) || materials == null) continue;
                IModel mesh = bladeMesh.retexture(ImmutableMap.of(
                        "#shell", materials.resolveTextureName("shell"),
                        "#emissive", materials.resolveTextureName("emissive")));
                geometry = mesh.bake(mesh.getDefaultState(), DefaultVertexFormats.ITEM, ModelLoader.defaultTextureGetter());
            }
            event.getModelRegistry().putObject(iconKey, new GearModel(held, icon, geometry, item instanceof ItemSword));
        }
    }

    private static final class GearModel extends BakedModelWrapper<IBakedModel> {
        private final IBakedModel icon;
        private final boolean blade;
        private final List<List<BakedQuad>> faces = new ArrayList<>(7);

        GearModel(IBakedModel held, IBakedModel icon, IBakedModel geometry, boolean blade) {
            super(held);
            this.icon = icon;
            this.blade = blade;
            for (EnumFacing side : EnumFacing.values()) faces.add(prepare(geometry.getQuads(null, side, 0)));
            faces.add(prepare(geometry.getQuads(null, null, 0)));
        }

        @Override
        public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType camera) {
            if (camera == TransformType.GUI) return icon.handlePerspective(camera);
            Matrix4f base = originalModel.handlePerspective(camera).getRight();
            if (!blade || (camera != TransformType.FIRST_PERSON_LEFT_HAND && camera != TransformType.FIRST_PERSON_RIGHT_HAND)) return Pair.of(this, base);
            Minecraft mc = Minecraft.getMinecraft();
            EntityPlayerSP player = mc.player;
            if (player == null) return Pair.of(this, base);
            boolean left = camera == TransformType.FIRST_PERSON_LEFT_HAND;
            EnumHand hand = left == (player.getPrimaryHand() == EnumHandSide.LEFT) ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
            if (player.swingingHand != hand) return Pair.of(this, base);
            float roll = QueenGearMotion.bladeRoll(player.getSwingProgress(mc.getRenderPartialTicks()));
            if (roll == 0) return Pair.of(this, base);
            Matrix4f motion = new Matrix4f();
            // Forge mirrors the resulting transform for the left hand.
            motion.rotZ(roll);
            if (base != null) motion.mul(base);
            return Pair.of(this, motion);
        }

        @Override public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long random) {
            return faces.get(side == null ? 6 : side.ordinal());
        }
    }

    private static List<BakedQuad> prepare(List<BakedQuad> source) {
        if (!ForgeModContainer.allowEmissiveItems || source.isEmpty()) return source;
        List<BakedQuad> quads = new ArrayList<>(source.size());
        for (BakedQuad quad : source) {
            quads.add(quad.getSprite().getIconName().endsWith("_emissive") ? lit(quad) : quad);
        }
        return Collections.unmodifiableList(quads);
    }

    private static BakedQuad lit(BakedQuad quad) {
        UnpackedBakedQuad.Builder builder = new UnpackedBakedQuad.Builder(GLOW_FORMAT);
        builder.setTexture(quad.getSprite());
        builder.setQuadOrientation(quad.getFace());
        builder.setQuadTint(quad.getTintIndex());
        builder.setApplyDiffuseLighting(false);

        VertexFormat source = quad.getFormat();
        int[] indices = LightUtil.mapFormats(GLOW_FORMAT, source);
        float[] values = new float[4];
        for (int vertex = 0; vertex < 4; vertex++) {
            for (int element = 0; element < GLOW_FORMAT.getElementCount(); element++) {
                if (element == GLOW_FORMAT.getElementCount() - 1) {
                    builder.put(element, GLOW_LIGHT, GLOW_LIGHT, 0, 0);
                } else if (indices[element] < source.getElementCount()) {
                    LightUtil.unpack(quad.getVertexData(), values, source, vertex, indices[element]);
                    builder.put(element, values);
                } else {
                    builder.put(element);
                }
            }
        }
        return builder.build();
    }
}
