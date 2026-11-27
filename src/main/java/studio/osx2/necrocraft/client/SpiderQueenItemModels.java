package studio.osx2.necrocraft.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.ModelLoader;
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
    private static final ModelResourceLocation BLADE_HELD = location("queen_blade_held");
    private static final ModelResourceLocation CHEST_HELD = location("queen_chestplate_held");
    private static final VertexFormat GLOW_FORMAT = new VertexFormat(DefaultVertexFormats.ITEM).addElement(
            new VertexFormatElement(1, VertexFormatElement.EnumType.USHORT, VertexFormatElement.EnumUsage.UV, 2));
    private static final float GLOW_LIGHT = 15F * 32 / 65535;

    private SpiderQueenItemModels() {}

    private static ModelResourceLocation location(String path) {
        return new ModelResourceLocation(NecroCraft.ID + ":" + path, "inventory");
    }

    @SubscribeEvent
    public static void register(ModelRegistryEvent event) {
        for (Item item : SpiderQueenLoot.Items.all()) {
            ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
        }
        ModelLoader.registerItemVariants(SpiderQueenLoot.Items.BLADE, BLADE_HELD);
        ModelLoader.registerItemVariants(SpiderQueenLoot.Items.CHEST, CHEST_HELD);
    }

    @SubscribeEvent
    public static void bake(ModelBakeEvent event) {
        for (ModelResourceLocation heldKey : new ModelResourceLocation[]{BLADE_HELD, CHEST_HELD}) {
            String item = heldKey.getResourcePath().replace("_held", "");
            ModelResourceLocation iconKey = location(item);
            IBakedModel icon = event.getModelRegistry().getObject(iconKey);
            IBakedModel held = event.getModelRegistry().getObject(heldKey);
            IBakedModel missing = event.getModelManager().getMissingModel();
            if (icon != null && held != null && icon != missing && held != missing) {
                event.getModelRegistry().putObject(iconKey, new GearModel(held, icon));
            }
        }
    }

    private static final class GearModel extends BakedModelWrapper<IBakedModel> {
        private final IBakedModel icon;
        private final List<List<BakedQuad>> faces = new ArrayList<>(7);

        GearModel(IBakedModel held, IBakedModel icon) {
            super(held);
            this.icon = icon;
            for (EnumFacing side : EnumFacing.values()) faces.add(prepare(held.getQuads(null, side, 0)));
            faces.add(prepare(held.getQuads(null, null, 0)));
        }

        @Override
        public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType camera) {
            if (camera == TransformType.GUI) return icon.handlePerspective(camera);
            return Pair.of(this, originalModel.handlePerspective(camera).getRight());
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
