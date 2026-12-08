import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Generates the necromancer's decorative blocks: block models in the Minecraft/Blockbench "Java Block" format, their
 * blockstates, item models and the textures (two of them animated).
 *
 * Run from the project root:  javac -d build/art docs/art/NecroBlocks.java && java -cp build/art NecroBlocks
 *
 * The models are written twice: into the game's assets and into models/blockbench/necro_blocks, where Blockbench opens
 * them directly (File > Open Model). Edit them there and copy them back over the assets.
 */
public final class NecroBlocks {
    static final File ASSETS = new File("src/main/resources/assets/necrocraft");
    static final File EDIT = new File("models/blockbench/necro_blocks");
    static final Random RANDOM = new Random(11);

    static int rgb(int r, int g, int b) { return 0xFF000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b); }
    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    static void write(File file, String text) throws Exception {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    static void png(String name, BufferedImage image) throws Exception {
        File file = new File(ASSETS, "textures/blocks/" + name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }

    // ----------------------------------------------------------------------------------------------- textures

    static BufferedImage iron() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int n = RANDOM.nextInt(11) - 5;
            boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
            int base = edge ? 38 : 58 + (y < 8 ? 6 : 0);
            img.setRGB(x, y, rgb(base + n, base + 4 + n, base + 12 + n));
        }
        for (int[] rivet : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) img.setRGB(rivet[0], rivet[1], rgb(120, 126, 138));
        for (int x = 3; x < 13; x++) img.setRGB(x, 8, rgb(30, 33, 40));
        return img;
    }

    static BufferedImage bone() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int n = RANDOM.nextInt(15) - 7;
            boolean vein = (x * 3 + y * 5) % 11 == 0;
            img.setRGB(x, y, rgb(216 + n - (vein ? 38 : 0), 208 + n - (vein ? 40 : 0), 180 + n - (vein ? 42 : 0)));
        }
        return img;
    }

    static BufferedImage runeStone() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int n = RANDOM.nextInt(13) - 6;
            boolean edge = x == 0 || x == 15;
            int base = edge ? 62 : 92;
            img.setRGB(x, y, rgb(base + n, base + 2 + n, base + 4 + n));
        }
        int glow = rgb(116, 255, 140), dim = rgb(48, 150, 84);
        for (int y = 2; y <= 13; y++) { img.setRGB(7, y, glow); img.setRGB(8, y, dim); }
        for (int x = 4; x <= 11; x++) img.setRGB(x, 4, x == 7 || x == 8 ? glow : dim);
        int[][] diamond = {{7, 7}, {6, 8}, {8, 8}, {5, 9}, {9, 9}, {6, 10}, {8, 10}, {7, 11}};
        for (int[] p : diamond) img.setRGB(p[0], p[1] - 1, glow);
        for (int[] p : new int[][]{{3, 2}, {12, 2}, {3, 13}, {12, 13}}) img.setRGB(p[0], p[1], dim);
        return img;
    }

    /** Eight frames of green soul fire on a transparent background. */
    static BufferedImage soulFire() {
        int frames = 8;
        BufferedImage img = new BufferedImage(16, 16 * frames, BufferedImage.TYPE_INT_ARGB);
        for (int f = 0; f < frames; f++) {
            double phase = f * 2 * Math.PI / frames;
            for (int x = 0; x < 16; x++) {
                double centre = 1 - Math.abs(x - 7.5) / 8.5;
                double flicker = .75 + .25 * Math.sin(phase + x * .9) + .12 * Math.sin(phase * 2 + x * 1.7);
                double height = 14 * centre * flicker;
                for (int y = 0; y < 16; y++) {
                    double t = (15 - y) / Math.max(1, height);
                    if (15 - y >= height) continue;
                    int alpha = t > .85 ? 150 : 235;
                    int r, g, b;
                    if (t < .28) { r = 205; g = 255; b = 220; }
                    else if (t < .6) { r = 116; g = 255; b = 150; }
                    else { r = 24; g = 190; b = 100; }
                    img.setRGB(x, f * 16 + y, (alpha << 24) | (r << 16) | (g << 8) | b);
                }
            }
        }
        return img;
    }

    /** A purple crystal whose highlight moves over eight frames. */
    static BufferedImage crystal() {
        int frames = 8;
        BufferedImage img = new BufferedImage(16, 16 * frames, BufferedImage.TYPE_INT_ARGB);
        for (int f = 0; f < frames; f++) {
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
                int facet = (x + y * 2 + (x > 7 ? 3 : 0)) % 6;
                int shade = 118 + facet * 14;
                double pulse = .5 + .5 * Math.sin((f / (double) frames) * 2 * Math.PI + (x + y) * .35);
                int glow = (int) (pulse * 60);
                int r = shade - 18 + glow / 2, g = 40 + glow / 2, b = shade + 70 + glow;
                if ((x + y + f * 2) % 16 == 0) { r += 60; g += 60; b += 40; }
                img.setRGB(x, f * 16 + y, rgb(r, g, b));
            }
        }
        return img;
    }

    static void mcmeta(String texture, int frametime) throws Exception {
        write(new File(ASSETS, "textures/blocks/" + texture + ".png.mcmeta"),
                "{\"animation\":{\"frametime\":" + frametime + ",\"interpolate\":true}}\n");
    }

    // ------------------------------------------------------------------------------------------------ models

    static String el(double x1, double y1, double z1, double x2, double y2, double z2, String tex) {
        StringBuilder faces = new StringBuilder();
        String[] names = {"down", "up", "north", "south", "west", "east"};
        for (int i = 0; i < names.length; i++)
            faces.append("\"").append(names[i]).append("\":{\"texture\":\"#").append(tex).append("\"}").append(i < 5 ? "," : "");
        return "{\"from\":[" + x1 + "," + y1 + "," + z1 + "],\"to\":[" + x2 + "," + y2 + "," + z2 + "],\"faces\":{" + faces + "}}";
    }

    /** A thin flat sheet (a flame), visible from both sides and not shaded, so that soul fire stays bright. */
    static String sheet(double x1, double y1, double z1, double x2, double y2, double z2, String tex, String... faces) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < faces.length; i++)
            out.append("\"").append(faces[i]).append("\":{\"uv\":[0,0,16,16],\"texture\":\"#").append(tex).append("\"}").append(i + 1 < faces.length ? "," : "");
        return "{\"from\":[" + x1 + "," + y1 + "," + z1 + "],\"to\":[" + x2 + "," + y2 + "," + z2 + "],\"shade\":false,\"faces\":{" + out + "}}";
    }

    static void block(String name, String textures, String... elements) throws Exception {
        String json = "{\"parent\":\"block/block\",\"ambientocclusion\":false,\"textures\":{" + textures + "},\"elements\":["
                + String.join(",", elements) + "]}\n";
        write(new File(ASSETS, "models/block/" + name + ".json"), json);
        write(new File(EDIT, name + ".json"), json);
        write(new File(ASSETS, "blockstates/" + name + ".json"), "{\"variants\":{\"normal\":{\"model\":\"necrocraft:" + name + "\"}}}\n");
        write(new File(ASSETS, "models/item/" + name + ".json"), "{\"parent\":\"necrocraft:block/" + name + "\"}\n");
    }

    public static void main(String[] args) throws Exception {
        png("necro_iron", iron());
        png("necro_bone", bone());
        png("necro_stonerune", runeStone());
        png("necro_soulfire", soulFire());
        png("necro_crystal", crystal());
        mcmeta("necro_soulfire", 2);
        mcmeta("necro_crystal", 3);

        String metal = "\"iron\":\"necrocraft:blocks/necro_iron\",\"fire\":\"necrocraft:blocks/necro_soulfire\",\"particle\":\"#iron\"";
        block("necro_brazier", metal,
                el(4, 0, 4, 12, 1, 12, "iron"), el(5, 1, 5, 11, 2, 11, "iron"), el(6.5, 2, 6.5, 9.5, 6, 9.5, "iron"),
                el(4, 6, 4, 12, 8, 12, "iron"),
                el(3, 8, 3, 13, 10, 4, "iron"), el(3, 8, 12, 13, 10, 13, "iron"), el(3, 8, 4, 4, 10, 12, "iron"), el(12, 8, 4, 13, 10, 12, "iron"),
                el(4, 8, 4, 12, 8.6, 12, "fire"),
                sheet(3.5, 8.6, 7.99, 12.5, 15.4, 8.01, "fire", "north", "south"),
                sheet(7.99, 8.6, 3.5, 8.01, 15.4, 12.5, "fire", "east", "west"));
        String stone = "\"stone\":\"necrocraft:blocks/necro_stonerune\",\"cap\":\"necrocraft:blocks/necro_iron\",\"particle\":\"#stone\"";
        block("necro_pillar", stone,
                el(2, 0, 2, 14, 2, 14, "cap"), el(3, 2, 3, 13, 14, 13, "stone"), el(2, 14, 2, 14, 16, 14, "cap"),
                el(1, 14.5, 7, 2, 15.5, 9, "cap"), el(14, 14.5, 7, 15, 15.5, 9, "cap"));

        String chandelier = "\"iron\":\"necrocraft:blocks/necro_iron\",\"bone\":\"necrocraft:blocks/necro_bone\",\"fire\":\"necrocraft:blocks/necro_soulfire\",\"particle\":\"#iron\"";
        block("necro_chandelier", chandelier,
                el(7.5, 8, 7.5, 8.5, 16, 8.5, "iron"), el(6, 6, 6, 10, 8, 10, "bone"),
                el(2, 5.5, 7.5, 14, 6.5, 8.5, "iron"), el(7.5, 5.5, 2, 8.5, 6.5, 14, "iron"),
                el(1.5, 6.5, 7, 3.5, 8.5, 9, "bone"), el(12.5, 6.5, 7, 14.5, 8.5, 9, "bone"),
                el(7, 6.5, 1.5, 9, 8.5, 3.5, "bone"), el(7, 6.5, 12.5, 9, 8.5, 14.5, "bone"),
                el(1.8, 8.5, 7.8, 3.2, 12, 8.2, "fire"), el(12.8, 8.5, 7.8, 14.2, 12, 8.2, "fire"),
                el(7.8, 8.5, 1.8, 8.2, 12, 3.2, "fire"), el(7.8, 8.5, 12.8, 8.2, 12, 14.2, "fire"),
                el(7.8, 8.5, 7.8, 8.2, 13, 8.2, "fire"));

        String gem = "\"gem\":\"necrocraft:blocks/necro_crystal\",\"rock\":\"necrocraft:blocks/necro_stonerune\",\"particle\":\"#gem\"";
        block("necro_crystal", gem,
                el(3, 0, 3, 13, 2, 13, "rock"), el(6, 2, 6, 10, 12, 10, "gem"), el(3.5, 2, 5, 6, 8, 8, "gem"),
                el(10, 2, 8, 12.5, 9, 11, "gem"), el(7, 2, 3.5, 9.5, 7, 6, "gem"), el(7.5, 12, 7.5, 8.5, 14, 8.5, "gem"));
        System.out.println("Wrote necro block models, blockstates, item models and textures.");
    }
}
