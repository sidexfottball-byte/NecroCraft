package studio.osx2.necrocraft;

/** Converts only the block-light channel to a localized masonry tint. */
final class PlagueLightTint {
    private PlagueLightTint() {}

    static int color(int packedLight) {
        int level = (packedLight >> 4) & 15;
        int strength = Math.max(0, level - 2);
        // Retain some red/blue so mortar and surface detail stay visible.
        return ((255 - 10 * strength) << 16) | 0xFF00 | (255 - 8 * strength);
    }
}
