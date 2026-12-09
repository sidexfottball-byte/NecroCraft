package studio.osx2.necrocraft.client;

import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraftforge.client.model.BakedModelWrapper;
import org.apache.commons.lang3.tuple.Pair;

/** An item that draws itself: in the hand placed as the held JSON model would be, in a slot turned to fill it. */
final class RigItemModel extends BakedModelWrapper<IBakedModel> {
    /** Whether the drawing about to be made is into a slot; the item renderer is told nothing else of it. */
    static boolean slot;

    RigItemModel(IBakedModel held) { super(held); }

    @Override public boolean isBuiltInRenderer() { return true; }

    @Override public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType camera) {
        slot = camera == TransformType.GUI;
        return Pair.of(this, slot ? null : originalModel.handlePerspective(camera).getRight());
    }
}
