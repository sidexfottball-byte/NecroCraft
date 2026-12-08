package studio.osx2.necrocraft.client;

import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraftforge.client.model.BakedModelWrapper;
import org.apache.commons.lang3.tuple.Pair;

/** A flat icon in the inventory; in the hand the item draws itself, placed as the held JSON model would be. */
final class RigItemModel extends BakedModelWrapper<IBakedModel> {
    private final IBakedModel icon;

    RigItemModel(IBakedModel held, IBakedModel icon) {
        super(held);
        this.icon = icon;
    }

    private boolean flat;

    @Override public boolean isBuiltInRenderer() { return !flat; }

    @Override public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType camera) {
        if (camera == TransformType.GUI) return icon.handlePerspective(camera);
        return Pair.of(this, originalModel.handlePerspective(camera).getRight());
    }
}
