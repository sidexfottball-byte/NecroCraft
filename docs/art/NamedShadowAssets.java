import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import javax.imageio.ImageIO;
import studio.osx2.necrocraft.client.NamedShadowDesign;
import studio.osx2.necrocraft.client.NamedShadowDesign.Box;

/**
 * Paints the textures of the named shadows and writes their Blockbench files. Run from the project root after a build:
 * javac -cp build/sourceSets/main -d build/art docs/art/NamedShadowAssets.java
 * java -cp "build/art;build/sourceSets/main" NamedShadowAssets
 */
public final class NamedShadowAssets {
    private static final String TEXTURES = "src/main/resources/assets/necrocraft/textures/entity/";

    public static void main(String[] args) throws Exception {
        // PLATE, DARK, TRIM, CLOTH, PLUME, BLADE, GRIP, GLOW
        knight("shadow_igris", NamedShadowDesign.igris(),
                new int[]{0x8e1a22, 0x241a20, 0xb9aeb4, 0x6c0e16, 0xe0222c, 0xc7c2cf, 0x3a2420, 0xff5a3c});
        knight("shadow_bellion", NamedShadowDesign.bellion(),
                new int[]{0x3d2670, 0x17121f, 0xd8ad48, 0x241440, 0x8a52d8, 0x9a86c8, 0x2a1e30, 0xc79bff});
        fang();
    }

    private static void knight(String name, List<Box> boxes, int[] colors) throws Exception {
        int size = NamedShadowDesign.SIZE;
        BufferedImage skin = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        BufferedImage glow = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(name.hashCode());
        for (Box box : boxes) {
            for (int[] face : faces(box)) {
                for (int y = 0; y < face[3]; y++)
                    for (int x = 0; x < face[2]; x++) {
                        int color = pixel(box, colors[box.skin.ordinal()], colors, x, y, face[2], face[3], face[4], random);
                        skin.setRGB(face[0] + x, face[1] + y, 0xff000000 | color);
                        boolean edge = box.skin == NamedShadowDesign.Skin.BLADE && face[3] > 1 && y == face[3] / 2;
                        if (box.skin == NamedShadowDesign.Skin.GLOW) glow.setRGB(face[0] + x, face[1] + y, 0xff000000 | color);
                        else if (edge) glow.setRGB(face[0] + x, face[1] + y, 0xff000000 | colors[7]);
                    }
            }
        }
        ImageIO.write(skin, "png", new File(TEXTURES + name + ".png"));
        ImageIO.write(glow, "png", new File(TEXTURES + name + "_glow.png"));
        blockbench(name, boxes, skin);
    }

    /** u, v, width, height and the side: 0 top, 1 bottom, 2 west, 3 front, 4 east, 5 back. */
    private static int[][] faces(Box b) {
        return new int[][]{{b.u + b.d, b.v, b.w, b.d, 0}, {b.u + b.d + b.w, b.v, b.w, b.d, 1}, {b.u, b.v + b.d, b.d, b.h, 2},
                {b.u + b.d, b.v + b.d, b.w, b.h, 3}, {b.u + b.d + b.w, b.v + b.d, b.d, b.h, 4},
                {b.u + 2 * b.d + b.w, b.v + b.d, b.w, b.h, 5}};
    }

    private static int pixel(Box box, int base, int[] colors, int x, int y, int w, int h, int side, Random random) {
        double light = 1 + (random.nextDouble() - .5) * .12;
        if (side == 0) light *= 1.18;
        if (side == 1) light *= .62;
        if (side == 2 || side == 4) light *= .86;
        switch (box.skin) {
            case PLATE:
                if (y == 0 || x == 0) light *= 1.22;
                if (y == h - 1 || x == w - 1) light *= .68;
                // A riveted seam across the larger plates.
                if (h >= 5 && y == h - 2 && x % 3 == 1) return shade(colors[2], light * .85);
                break;
            case DARK:
                if (y % 3 == 2) light *= .78;
                break;
            case TRIM:
                if (y == 0) light *= 1.2;
                if ((x + y) % 4 == 3) light *= .82;
                break;
            case CLOTH:
                light *= x % 3 == 0 ? .78 : x % 3 == 1 ? 1 : 1.12;
                light *= 1.05 - y / (double) Math.max(1, h) * .3;
                if (h > 6 && y == h - 2) return shade(colors[2], light * .8);
                // The torn hem.
                if (h > 12 && y == h - 1 && (x * 7 + 3) % 5 < 2) light *= .45;
                break;
            case PLUME:
                light *= (x + y * 2) % 3 == 0 ? .75 : 1.1;
                break;
            case BLADE:
                if (y == 0 || y == h - 1) light *= 1.25;
                if (h > 1 && y == h / 2) return colors[7];
                break;
            case GRIP:
                if ((x + y) % 2 == 0) light *= .7;
                break;
            default:
                light = 1 + (random.nextDouble() - .5) * .2;
        }
        return shade(base, light);
    }

    private static int shade(int color, double light) {
        int r = (int) Math.min(255, (color >> 16 & 255) * light), g = (int) Math.min(255, (color >> 8 & 255) * light);
        int b = (int) Math.min(255, (color & 255) * light);
        return r << 16 | g << 8 | b;
    }

    /** Fang keeps the body of a hammer spider: its hide is turned to shadow, and what was bright now burns violet. */
    private static void fang() throws Exception {
        BufferedImage source = ImageIO.read(new File(TEXTURES + "hammer_spider.png"));
        BufferedImage shadow = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++)
            for (int x = 0; x < source.getWidth(); x++) {
                int argb = source.getRGB(x, y);
                int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
                double grey = (r * .3 + g * .59 + b * .11) / 255;
                int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
                boolean bright = max > 150 && max - min > 70;
                int nr = (int) (bright ? 150 + grey * 105 : 8 + grey * 70);
                int ng = (int) (bright ? 90 + grey * 110 : 4 + grey * 44);
                int nb = (int) (bright ? 255 : 18 + grey * 128);
                shadow.setRGB(x, y, argb & 0xff000000 | Math.min(255, nr) << 16 | Math.min(255, ng) << 8 | Math.min(255, nb));
            }
        ImageIO.write(shadow, "png", new File(TEXTURES + "shadow_fang.png"));
    }

    /** A box-UV Blockbench model with one group for each limb, so the author can keep working on it by hand. */
    private static void blockbench(String name, List<Box> boxes, BufferedImage skin) throws Exception {
        String[] limbs = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg", "cape"};
        java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
        ImageIO.write(skin, "png", png);
        StringBuilder elements = new StringBuilder(), outline = new StringBuilder();
        for (int limb = 0; limb < limbs.length; limb++) {
            float[] pivot = NamedShadowDesign.PIVOTS[limb];
            StringBuilder children = new StringBuilder();
            for (int i = 0; i < boxes.size(); i++) {
                Box b = boxes.get(i);
                if (b.limb != limb) continue;
                String id = uuid(i + 1);
                // Blockbench stands the model on the ground with y up and mirrors x.
                double x = -(pivot[0] + b.x + b.w), y = 24 - (pivot[1] + b.y + b.h), z = pivot[2] + b.z;
                if (elements.length() > 0) elements.append(',');
                elements.append(String.format(Locale.ROOT, "{\"name\":\"%s\",\"box_uv\":true,\"from\":[%.2f,%.2f,%.2f],"
                        + "\"to\":[%.2f,%.2f,%.2f],\"uv_offset\":[%d,%d],\"type\":\"cube\",\"uuid\":\"%s\",\"faces\":{%s}}",
                        b.skin.name().toLowerCase(Locale.ROOT), x, y, z, x + b.w, y + b.h, z + b.d, b.u, b.v, id, uvs(b)));
                if (children.length() > 0) children.append(',');
                children.append('"').append(id).append('"');
            }
            if (outline.length() > 0) outline.append(',');
            outline.append(String.format(Locale.ROOT, "{\"name\":\"%s\",\"origin\":[%.2f,%.2f,%.2f],\"uuid\":\"%s\",\"children\":[%s]}",
                    limbs[limb], -pivot[0], 24 - pivot[1], pivot[2], uuid(1000 + limb), children));
        }
        String json = "{\"meta\":{\"format_version\":\"4.5\",\"model_format\":\"modded_entity\",\"box_uv\":true},\"name\":\"" + name
                + "\",\"resolution\":{\"width\":" + NamedShadowDesign.SIZE + ",\"height\":" + NamedShadowDesign.SIZE + "},\"elements\":["
                + elements + "],\"outliner\":[" + outline + "],\"textures\":[{\"name\":\"" + name + ".png\",\"id\":\"0\",\"uuid\":\""
                + uuid(2000) + "\",\"source\":\"data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray()) + "\"}]}";
        Files.write(new File("models/blockbench/" + name + ".bbmodel").toPath(), json.getBytes(StandardCharsets.UTF_8));
    }

    private static String uvs(Box b) {
        String[] names = {"up", "down", "east", "north", "west", "south"};
        int[][] faces = faces(b);
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            int[] f = faces[i];
            if (i > 0) text.append(',');
            text.append(String.format(Locale.ROOT, "\"%s\":{\"uv\":[%d,%d,%d,%d],\"texture\":0}", names[i], f[0], f[1], f[0] + f[2], f[1] + f[3]));
        }
        return text.toString();
    }

    private static String uuid(int number) { return String.format(Locale.ROOT, "00000000-0000-4000-8000-%012d", number); }
}
