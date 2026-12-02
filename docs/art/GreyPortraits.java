import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Pixel-art portraits of the five grey lair spiders for the bestiary field guide:
 * src/main/resources/assets/necrocraft/textures/gui/spider_guide/portraits/&lt;id&gt;.png (128x128).
 *
 * Run from the project root:  javac -d build/art docs/art/GreyPortraits.java && java -cp build/art GreyPortraits
 */
public final class GreyPortraits {
    static final int SIZE = 32, SCALE = 4;

    interface Accessory { void draw(Graphics2D g); }

    static Color c(int rgb) { return new Color(rgb); }

    static void leg(Graphics2D g, int x1, int y1, int kx, int ky, int x2, int y2, Color leg) {
        g.setColor(leg);
        g.drawLine(x1, y1, kx, ky);
        g.drawLine(kx, ky, x2, y2);
    }

    static void spider(Graphics2D g, int base, int eye, Accessory before, Accessory after) {
        Color body = c(base), dark = c(shade(base, .62)), light = c(shade(base, 1.25));
        g.setColor(new Color(0, 0, 0, 90));
        g.fillOval(6, 25, 20, 4);
        if (before != null) before.draw(g);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 4; i++) {
                int ox = 16 + side * (3 + i);
                int oy = 15 + i * 2;
                leg(g, ox, oy, 16 + side * (9 + i), 11 + i * 2, 16 + side * (12 + i / 2), 25 - (i == 3 ? 0 : 1), dark);
            }
        }
        g.setColor(body);
        g.fillOval(10, 15, 12, 10);
        g.setColor(light);
        g.drawLine(12, 16, 19, 16);
        g.setColor(dark);
        g.drawArc(10, 15, 11, 9, 200, 140);
        g.setColor(body);
        g.fillOval(13, 10, 7, 7);
        g.setColor(c(eye));
        g.fillRect(14, 12, 2, 1);
        g.fillRect(17, 12, 2, 1);
        if (after != null) after.draw(g);
    }

    static int shade(int rgb, double factor) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * factor), gr = (int) Math.min(255, ((rgb >> 8) & 255) * factor),
                b = (int) Math.min(255, (rgb & 255) * factor);
        return r << 16 | gr << 8 | b;
    }

    static void portrait(String id, int base, int eye, Accessory before, Accessory after) throws Exception {
        BufferedImage small = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setStroke(new BasicStroke(1));
        for (int y = 0; y < SIZE; y++) {
            g.setColor(new Color(shade(0x211B2A, .8 + y / 70.0)));
            g.drawLine(0, y, SIZE, y);
        }
        // web in the corner
        g.setColor(new Color(255, 255, 255, 30));
        for (int i = 1; i < 10; i += 3) g.drawArc(-i, -i, i * 2, i * 2, -90, 90);
        g.drawLine(0, 0, 9, 9);
        g.drawLine(0, 3, 9, 6);
        spider(g, base, eye, before, after);
        g.setColor(c(0xB5902F));
        g.drawRect(0, 0, SIZE - 1, SIZE - 1);
        g.setColor(c(0x5E4A18));
        g.drawRect(1, 1, SIZE - 3, SIZE - 3);
        g.dispose();
        BufferedImage large = new BufferedImage(SIZE * SCALE, SIZE * SCALE, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < large.getWidth(); x++) for (int y = 0; y < large.getHeight(); y++) large.setRGB(x, y, small.getRGB(x / SCALE, y / SCALE));
        File out = new File("src/main/resources/assets/necrocraft/textures/gui/spider_guide/portraits");
        out.mkdirs();
        ImageIO.write(large, "png", new File(out, id + ".png"));
    }

    public static void main(String[] args) throws Exception {
        portrait("shieldbearer_spider", 0x59606B, 0xFFB040, null, g -> {
            g.setColor(c(0x8D97A6));
            g.fillRoundRect(9, 15, 14, 12, 4, 4);
            g.setColor(c(0xB5902F));
            g.drawRoundRect(9, 15, 14, 12, 4, 4);
            g.fillRect(15, 18, 2, 6);
            g.fillRect(13, 20, 6, 2);
        });
        portrait("hook_spider", 0x4F5A4A, 0xFF5040, null, g -> {
            g.setColor(c(0x9AA0A8));
            for (int i = 0; i < 6; i++) g.fillRect(21 + i, 15 - i, 2, 1);
            g.setColor(c(0xC8CCD2));
            g.drawArc(23, 4, 7, 8, 90, 230);
            g.fillRect(29, 8, 1, 3);
            g.fillRect(28, 11, 1, 1);
        });
        portrait("drill_spider", 0x6A5B48, 0xFFD040, null, g -> {
            Polygon cone = new Polygon(new int[]{12, 20, 16}, new int[]{19, 19, 29}, 3);
            g.setColor(c(0xA0A8B2));
            g.fillPolygon(cone);
            g.setColor(c(0x5A606A));
            g.drawLine(13, 21, 18, 22);
            g.drawLine(14, 24, 17, 25);
            g.setColor(c(0x8C7A5A));
            g.fillRect(8, 27, 2, 1);
            g.fillRect(22, 28, 3, 1);
            g.fillRect(11, 29, 1, 1);
        });
        portrait("hammer_spider", 0x5A4F60, 0xFF6040, null, g -> {
            g.setColor(c(0x6B4A2A));
            g.setStroke(new BasicStroke(2));
            g.drawLine(22, 24, 27, 7);
            g.setStroke(new BasicStroke(1));
            g.setColor(c(0x8D97A6));
            g.fillRect(23, 3, 9, 6);
            g.setColor(c(0x4A5058));
            g.drawRect(23, 3, 8, 5);
            g.setColor(c(0xB5902F));
            g.drawLine(24, 4, 30, 4);
        });
        portrait("boulder_spider", 0x7A7A80, 0xE0E0FF, null, g -> {
            Polygon rock = new Polygon(new int[]{6, 9, 15, 23, 27, 25, 7}, new int[]{26, 15, 8, 9, 17, 27, 27}, 7);
            g.setColor(c(0x8C8C93));
            g.fillPolygon(rock);
            g.setColor(c(0x5B5B62));
            g.drawPolygon(rock);
            g.drawLine(12, 12, 15, 19);
            g.drawLine(15, 19, 13, 25);
            g.drawLine(20, 11, 21, 18);
            g.setColor(c(0xA6A6AD));
            g.drawLine(10, 16, 14, 11);
            g.drawLine(19, 10, 24, 12);
            g.setColor(c(0xE0E0FF));
            g.fillRect(14, 22, 2, 1);
            g.fillRect(18, 22, 2, 1);
        });
        System.out.println("Wrote 5 portraits");
    }
}
