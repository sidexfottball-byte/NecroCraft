package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelRenderer;

/** Mirrored carapace in ModelBiped space, with independently articulated pauldrons. */
final class QueenChestGeometry {
    private QueenChestGeometry() {}

    private static final int EDGE = 0, SHELL = 1, IVORY = 2, IVORY_ROOT = 3, LINER = 4;
    private static final int CHANNEL = 5, RIDGE = 6, GLINT = 7, CORE = 8, CREST = 9;

    static void addTo(QueenChestModel model, boolean emissive) {
        ModelRenderer body = model.bipedBody;
        if (emissive) {
            model.plate(body, "Heart light", 0, 3.8F, -3.8F, .95F, .95F, .12F, 1, 45, CORE);
            for (int side : new int[]{-1, 1}) {
                ModelRenderer arm = side < 0 ? model.bipedRightArm : model.bipedLeftArm;
                half(model, body, side, "Pectoral pulse", 2.25F, 3.08F, -3.34F, .28F, 1.18F, .08F, .72F, 45, GLINT);
                half(model, body, side, "Dorsal pulse", .83F, 4.35F, 3.27F, .24F, .96F, .08F, .8F, 22.5F, GLINT);
                half(model, arm, side, "Pauldron eye", 1.67F, -.7F, -3.48F, .43F, .56F, .10F, .46F, 22.5F, CORE);
            }
            return;
        }

        model.plate(body, "Segment liner", 0, 5.93F, 0, 8.36F, 12.22F, 4.37F, .97F, 0, LINER);
        model.plate(body, "Ventral keel", 0, 7.86F, -2.49F, 2.25F, 7.1F, 1.01F, .60F, 0, EDGE);
        model.plate(body, "Sternal bevel", 0, 5.25F, -3.09F, 1.9F, 4.05F, .44F, .36F, 0, CREST);
        model.plate(body, "Recessed heart setting", 0, 3.8F, -3.53F, 1.58F, 1.58F, .44F, 1, 45, CHANNEL);
        model.plate(body, "Dorsal keel", 0, 5.76F, 2.52F, 1.81F, 10.24F, 1.04F, .54F, 0, SHELL);
        model.plate(body, "Dorsal keel ridge", 0, 5.25F, 3.04F, .64F, 7.2F, .55F, .42F, 0, CREST);

        for (int side : new int[]{-1, 1}) {
            torso(model, body, side);
            shoulder(model, side < 0 ? model.bipedRightArm : model.bipedLeftArm, side);
        }
    }

    private static void torso(QueenChestModel model, ModelRenderer body, int side) {
        half(model, body, side, "Collar flange", 2.76F, .69F, -2.12F, 2.86F, 1.63F, 1.72F, .82F, -22.5F, CREST);
        half(model, body, side, "Collar ridge", 2.28F, .36F, -2.94F, .44F, 2.46F, .37F, .42F, 45, RIDGE);
        half(model, body, side, "Outer breastplate", 2.52F, 2.6F, -2.34F, 3.22F, 3.9F, 1.36F, .62F, 22.5F, SHELL);
        half(model, body, side, "Pectoral bevel", 2.36F, 2.46F, -3.02F, 2.43F, 1.7F, .49F, .55F, 22.5F, EDGE);
        half(model, body, side, "Pectoral channel", 2.25F, 3.08F, -3.23F, .57F, 1.55F, .24F, .65F, 45, CHANNEL);
        half(model, body, side, "Upper sloping lame", 2.48F, 5.13F, -2.39F, 2.77F, 2.81F, 1.15F, .58F, 22.5F, SHELL);
        half(model, body, side, "Median sloping lame", 2.51F, 7.17F, -2.27F, 2.73F, 2.58F, 1.18F, .59F, 22.5F, CREST);
        half(model, body, side, "Lower sloping lame", 2.59F, 9.32F, -2.22F, 2.54F, 2.62F, 1.16F, .61F, 22.5F, SHELL);
        half(model, body, side, "Waist flange", 3.51F, 10.61F, -.18F, 1.60F, 2.72F, 5.36F, .51F, 0, EDGE);
        half(model, body, side, "Upper fang root", 3.13F, 4.06F, -3.03F, .79F, 1.47F, .55F, .75F, 22.5F, IVORY_ROOT);
        half(model, body, side, "Upper swept fang", 2.65F, 5.09F, -3.10F, .62F, 1.55F, .54F, .15F, 45, IVORY);
        half(model, body, side, "Lower swept fang", 3.04F, 7.92F, -2.91F, .58F, 1.59F, .49F, .18F, 45, IVORY);
        half(model, body, side, "Hem barb", 3.17F, 10.29F, -2.69F, .36F, 1.29F, .44F, .2F, 22.5F, IVORY_ROOT);
        half(model, body, side, "Scapular shingle", 2.42F, 2.2F, 2.37F, 3.1F, 3.5F, 1.19F, .71F, 22.5F, CREST);
        half(model, body, side, "Dorsal lamella", 2.46F, 4.77F, 2.38F, 2.9F, 3.12F, 1.12F, .58F, 22.5F, SHELL);
        half(model, body, side, "Lower dorsal lamella", 2.33F, 7.42F, 2.36F, 2.69F, 3.01F, 1.05F, .55F, 22.5F, EDGE);
        half(model, body, side, "Lumbar shingle", 2.51F, 9.73F, 2.23F, 2.24F, 2.35F, .94F, .54F, 22.5F, SHELL);
        half(model, body, side, "Scapular ridge", 2.33F, 2.76F, 3.02F, .51F, 2.40F, .42F, .23F, 45, RIDGE);
        half(model, body, side, "Dorsal channel", .83F, 4.35F, 3.14F, .47F, 1.32F, .24F, .8F, 22.5F, CHANNEL);
    }

    private static void shoulder(QueenChestModel model, ModelRenderer arm, int side) {
        half(model, arm, side, "Pauldron socket", .88F, -.19F, 0, 4.89F, 3.87F, 5.62F, .89F, 0, LINER);
        half(model, arm, side, "Pauldron crown", 1.08F, -1.85F, 0, 4.59F, 2.51F, 6.1F, .88F, 22.5F, CREST);
        half(model, arm, side, "Outer lip", 2.44F, -.96F, .04F, 2.48F, 1.46F, 6.63F, .70F, 22.5F, EDGE);
        half(model, arm, side, "Sliding upper guard", 2.28F, .63F, .04F, 2.81F, 2.03F, 6.31F, .80F, 22.5F, SHELL);
        half(model, arm, side, "Sliding lower guard", 2.07F, 2.17F, .04F, 2.72F, 2.11F, 5.68F, .74F, 22.5F, CREST);
        half(model, arm, side, "Upper-arm scales", 1.54F, 3.44F, 0, 2.45F, 2.18F, 4.9F, .82F, 0, EDGE);
        half(model, arm, side, "Anterior scute", .91F, -.95F, -2.94F, 3.66F, 1.5F, .82F, .67F, 22.5F, SHELL);
        half(model, arm, side, "Posterior scute", 1.21F, -.62F, 2.91F, 3.05F, 2.41F, .71F, .53F, 22.5F, SHELL);
        half(model, arm, side, "Pauldron eye socket", 1.67F, -.7F, -3.31F, .79F, .91F, .32F, .63F, 22.5F, CHANNEL);
        half(model, arm, side, "Carapace crown ridge", 1.43F, -3.00F, .38F, 1.54F, .68F, 3.86F, .68F, 22.5F, RIDGE);
        half(model, arm, side, "Horn ferrule", 2.29F, -2.96F, .63F, 1.40F, 1.21F, 1.53F, .87F, 22.5F, EDGE);
        half(model, arm, side, "Ivory horn base", 2.46F, -3.70F, .63F, .76F, 1.6F, .94F, 1.6F, 22.5F, IVORY_ROOT);
        half(model, arm, side, "Ivory horn tip", 2.98F, -4.68F, .63F, .19F, 1.28F, .59F, 4.1F, 45, IVORY);
        half(model, arm, side, "Secondary crown barb", 1.36F, -3.64F, -1.56F, .22F, 1.32F, .64F, 3.0F, 22.5F, IVORY);
        half(model, arm, side, "Rear crown barb", 2.15F, -3.25F, 2.03F, .23F, 1.16F, .72F, 3.2F, 22.5F, IVORY_ROOT);
    }

    private static void half(QueenChestModel model, ModelRenderer bone, int side, String name,
                             float x, float y, float z, float width, float height, float depth,
                             float foot, float angle, int pigment) {
        model.plate(bone, name, side * x, y, z, width, height, depth, foot, side * angle, pigment);
    }
}
