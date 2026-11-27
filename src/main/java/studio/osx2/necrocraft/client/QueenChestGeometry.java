package studio.osx2.necrocraft.client;

/** Cuboids in ModelBiped space. Each pivot is relative to the named bone. */
final class QueenChestGeometry {
    private QueenChestGeometry() {}

    static void addTo(QueenChestModel model, boolean emissive) {
        if (emissive) {
            model.plate(model.bipedBody, "R Glowing fault", -2.39F, 2.78F, -3.685F, -0.2F, -0.22F, -0.035F, 0.2F, 0.22F, 0.035F, -45F, 7);
            model.plate(model.bipedBody, "R Dorsal light", -1.515F, 4.235F, 3.555F, -0.235F, -0.235F, -0.045F, 0.235F, 0.235F, 0.045F, -45F, 8);
            model.plate(model.bipedRightArm, "R Hot pauldron joint", -2.05F, -0.725F, -3.665F, -0.22F, -0.235F, -0.035F, 0.22F, 0.235F, 0.035F, -45F, 7);
            model.plate(model.bipedBody, "L Glowing fault", 2.39F, 2.78F, -3.685F, -0.2F, -0.22F, -0.035F, 0.2F, 0.22F, 0.035F, 45F, 7);
            model.plate(model.bipedBody, "L Dorsal light", 1.515F, 4.235F, 3.555F, -0.235F, -0.235F, -0.045F, 0.235F, 0.235F, 0.045F, 45F, 8);
            model.plate(model.bipedLeftArm, "L Hot pauldron joint", 2.05F, -0.725F, -3.665F, -0.22F, -0.235F, -0.035F, 0.22F, 0.235F, 0.035F, 45F, 7);
            model.plate(model.bipedBody, "Front crystal", 0F, 3.42F, -4.04F, -0.84F, -0.84F, -0.11F, 0.84F, 0.84F, 0.11F, 45F, 8);
            model.plate(model.bipedBody, "Back crystal", 0F, 6.31F, 3.49F, -0.57F, -0.57F, -0.09F, 0.57F, 0.57F, 0.09F, 45F, 8);
            return;
        }
        model.plate(model.bipedBody, "Underlayer", 0F, 5.59F, 0F, -4.18F, -5.81F, -2.18F, 4.18F, 5.81F, 2.18F, 0F, 4);
        model.plate(model.bipedBody, "Pectoral carapace", 0F, 2.625F, -2.525F, -4.62F, -2.775F, -0.425F, 4.62F, 2.775F, 0.425F, 0F, 1);
        model.plate(model.bipedBody, "Back carapace", 0F, 2.89F, 2.53F, -4.5F, -3.01F, -0.45F, 4.5F, 3.01F, 0.45F, 0F, 0);
        model.plate(model.bipedBody, "R Raised collar", -2.8F, 0.54F, -2.635F, -1.95F, -0.76F, -0.715F, 1.95F, 0.76F, 0.715F, 22.5F, 9);
        model.plate(model.bipedBody, "R Pectoral shard", -2.775F, 2.335F, -2.95F, -1.625F, -1.085F, -0.5F, 1.625F, 1.085F, 0.5F, 22.5F, 1);
        model.plate(model.bipedBody, "R Lower carapace", -2.525F, 6.58F, -2.62F, -1.525F, -1.8F, -0.49F, 1.525F, 1.8F, 0.49F, -22.5F, 0);
        model.plate(model.bipedBody, "R Ivory rib crown", -2.875F, 6.385F, -3.23F, -0.675F, -1.995F, -0.32F, 0.675F, 1.995F, 0.32F, 22.5F, 3);
        model.plate(model.bipedBody, "R Ivory rib point", -1.775F, 8.285F, -3.37F, -0.445F, -1.635F, -0.29F, 0.445F, 1.635F, 0.29F, 22.5F, 3);
        model.plate(model.bipedBody, "R Lower ivory shard", -2.84F, 9.36F, -2.85F, -0.39F, -1.49F, -0.3F, 0.39F, 1.49F, 0.3F, 22.5F, 2);
        model.plate(model.bipedBody, "R Side lames", -3.785F, 8.425F, -0.11F, -0.585F, -2.225F, -2.79F, 0.585F, 2.225F, 2.79F, 0F, 9);
        model.plate(model.bipedBody, "R Dorsal bevel", -2.41F, 4.18F, 3.065F, -1.61F, -1.56F, -0.225F, 1.61F, 1.56F, 0.225F, -22.5F, 1);
        model.plate(model.bipedBody, "R Back rib", -1.815F, 8.2F, 2.595F, -0.525F, -1.95F, -0.375F, 0.525F, 1.95F, 0.375F, -22.5F, 0);
        model.plate(model.bipedBody, "R Cracked socket", -2.425F, 2.815F, -3.51F, -0.435F, -0.435F, -0.14F, 0.435F, 0.435F, 0.14F, -45F, 5);
        model.plate(model.bipedBody, "R Dorsal red socket", -1.515F, 4.235F, 3.36F, -0.415F, -0.415F, -0.16F, 0.415F, 0.415F, 0.16F, -45F, 5);
        model.plate(model.bipedRightArm, "R Shoulder foundation", -0.93F, -0.725F, 0F, -2.51F, -1.875F, -2.91F, 2.51F, 1.875F, 2.91F, 0F, 0);
        model.plate(model.bipedRightArm, "R Rounded pauldron cap", -1.255F, -1.85F, -0.03F, -2.395F, -1.08F, -3.26F, 2.395F, 1.08F, 3.26F, -22.5F, 1);
        model.plate(model.bipedRightArm, "R Outer edge", -2.36F, -0.545F, -0.03F, -1.52F, -0.945F, -3.51F, 1.52F, 0.945F, 3.51F, -22.5F, 9);
        model.plate(model.bipedRightArm, "R Inner lap", -0.285F, 1.125F, -0.035F, -1.145F, -0.965F, -3.165F, 1.145F, 0.965F, 3.165F, 0F, 4);
        model.plate(model.bipedRightArm, "R Outer lap", -2.56F, 1.44F, -0.05F, -1F, -1.26F, -3.23F, 1F, 1.26F, 3.23F, -22.5F, 5);
        model.plate(model.bipedRightArm, "R Rear plate", -0.89F, 0.08F, 2.985F, -1.55F, -1.5F, -0.545F, 1.55F, 1.5F, 0.545F, 0F, 1);
        model.plate(model.bipedRightArm, "R Ivory horn root", -2.36F, -3.505F, 0.015F, -0.8F, -1.045F, -0.915F, 0.8F, 1.045F, 0.915F, -22.5F, 3);
        model.plate(model.bipedRightArm, "R Ivory horn tip", -3.065F, -4.985F, 0.035F, -0.505F, -1.035F, -0.555F, 0.505F, 1.035F, 0.555F, -22.5F, 3);
        model.plate(model.bipedRightArm, "R Inner bone spur", 0.08F, -3.445F, -1.2F, -0.6F, -1.055F, -0.55F, 0.6F, 1.055F, 0.55F, 22.5F, 3);
        model.plate(model.bipedRightArm, "R Dorsal spur", -1.405F, -2.855F, 2.23F, -0.505F, -0.945F, -0.56F, 0.505F, 0.945F, 0.56F, -22.5F, 2);
        model.plate(model.bipedRightArm, "R Raised red socket", -2.06F, -0.71F, -3.44F, -0.46F, -0.47F, -0.19F, 0.46F, 0.47F, 0.19F, -45F, 5);
        model.plate(model.bipedBody, "L Raised collar", 2.8F, 0.54F, -2.635F, -1.95F, -0.76F, -0.715F, 1.95F, 0.76F, 0.715F, -22.5F, 9);
        model.plate(model.bipedBody, "L Pectoral shard", 2.775F, 2.335F, -2.95F, -1.625F, -1.085F, -0.5F, 1.625F, 1.085F, 0.5F, -22.5F, 1);
        model.plate(model.bipedBody, "L Lower carapace", 2.525F, 6.58F, -2.62F, -1.525F, -1.8F, -0.49F, 1.525F, 1.8F, 0.49F, 22.5F, 0);
        model.plate(model.bipedBody, "L Ivory rib crown", 2.875F, 6.385F, -3.23F, -0.675F, -1.995F, -0.32F, 0.675F, 1.995F, 0.32F, -22.5F, 3);
        model.plate(model.bipedBody, "L Ivory rib point", 1.775F, 8.285F, -3.37F, -0.445F, -1.635F, -0.29F, 0.445F, 1.635F, 0.29F, -22.5F, 3);
        model.plate(model.bipedBody, "L Lower ivory shard", 2.84F, 9.36F, -2.85F, -0.39F, -1.49F, -0.3F, 0.39F, 1.49F, 0.3F, -22.5F, 2);
        model.plate(model.bipedBody, "L Side lames", 3.785F, 8.425F, -0.11F, -0.585F, -2.225F, -2.79F, 0.585F, 2.225F, 2.79F, 0F, 9);
        model.plate(model.bipedBody, "L Dorsal bevel", 2.41F, 4.18F, 3.065F, -1.61F, -1.56F, -0.225F, 1.61F, 1.56F, 0.225F, 22.5F, 1);
        model.plate(model.bipedBody, "L Back rib", 1.815F, 8.2F, 2.595F, -0.525F, -1.95F, -0.375F, 0.525F, 1.95F, 0.375F, 22.5F, 0);
        model.plate(model.bipedBody, "L Cracked socket", 2.425F, 2.815F, -3.51F, -0.435F, -0.435F, -0.14F, 0.435F, 0.435F, 0.14F, 45F, 5);
        model.plate(model.bipedBody, "L Dorsal red socket", 1.515F, 4.235F, 3.36F, -0.415F, -0.415F, -0.16F, 0.415F, 0.415F, 0.16F, 45F, 5);
        model.plate(model.bipedLeftArm, "L Shoulder foundation", 0.93F, -0.725F, 0F, -2.51F, -1.875F, -2.91F, 2.51F, 1.875F, 2.91F, 0F, 0);
        model.plate(model.bipedLeftArm, "L Rounded pauldron cap", 1.255F, -1.85F, -0.03F, -2.395F, -1.08F, -3.26F, 2.395F, 1.08F, 3.26F, 22.5F, 1);
        model.plate(model.bipedLeftArm, "L Outer edge", 2.36F, -0.545F, -0.03F, -1.52F, -0.945F, -3.51F, 1.52F, 0.945F, 3.51F, 22.5F, 9);
        model.plate(model.bipedLeftArm, "L Inner lap", 0.285F, 1.125F, -0.035F, -1.145F, -0.965F, -3.165F, 1.145F, 0.965F, 3.165F, 0F, 4);
        model.plate(model.bipedLeftArm, "L Outer lap", 2.56F, 1.44F, -0.05F, -1F, -1.26F, -3.23F, 1F, 1.26F, 3.23F, 22.5F, 5);
        model.plate(model.bipedLeftArm, "L Rear plate", 0.89F, 0.08F, 2.985F, -1.55F, -1.5F, -0.545F, 1.55F, 1.5F, 0.545F, 0F, 1);
        model.plate(model.bipedLeftArm, "L Ivory horn root", 2.36F, -3.505F, 0.015F, -0.8F, -1.045F, -0.915F, 0.8F, 1.045F, 0.915F, 22.5F, 3);
        model.plate(model.bipedLeftArm, "L Ivory horn tip", 3.065F, -4.985F, 0.035F, -0.505F, -1.035F, -0.555F, 0.505F, 1.035F, 0.555F, 22.5F, 3);
        model.plate(model.bipedLeftArm, "L Inner bone spur", -0.08F, -3.445F, -1.2F, -0.6F, -1.055F, -0.55F, 0.6F, 1.055F, 0.55F, -22.5F, 3);
        model.plate(model.bipedLeftArm, "L Dorsal spur", 1.405F, -2.855F, 2.23F, -0.505F, -0.945F, -0.56F, 0.505F, 0.945F, 0.56F, 22.5F, 2);
        model.plate(model.bipedLeftArm, "L Raised red socket", 2.06F, -0.71F, -3.44F, -0.46F, -0.47F, -0.19F, 0.46F, 0.47F, 0.19F, 45F, 5);
        model.plate(model.bipedBody, "Lower breastplate", 0F, 8.95F, -2.705F, -1.46F, -2.85F, -0.485F, 1.46F, 2.85F, 0.485F, 0F, 4);
        model.plate(model.bipedBody, "Front crystal surround", 0F, 3.42F, -3.255F, -1.8F, -1.8F, -0.465F, 1.8F, 1.8F, 0.465F, 45F, 9);
        model.plate(model.bipedBody, "Front ruby setting", 0F, 3.42F, -3.81F, -1.18F, -1.18F, -0.13F, 1.18F, 1.18F, 0.13F, 45F, 5);
        model.plate(model.bipedBody, "Back crystal surround", 0F, 6.31F, 3.19F, -0.99F, -0.99F, -0.24F, 0.99F, 0.99F, 0.24F, 45F, 5);
    }
}
