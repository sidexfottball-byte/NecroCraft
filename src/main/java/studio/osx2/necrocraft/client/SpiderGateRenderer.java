package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SpiderGate;
import studio.osx2.necrocraft.SpiderGateTile;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SpiderGateRenderer extends TileEntitySpecialRenderer<SpiderGateTile> {
    private static final ResourceLocation MATERIALS = new ResourceLocation(NecroCraft.ID, "textures/entity/spider_gate.png");
    private static final int STONE = 0, STONE_EDGE = 1, PANEL = 2, METAL = 3;
    private static final int RUST = 4, BONE = 5, LIGHT = 7;
    // Classic room colors, then Crimson, Plague, Void, Abyss.
    private static final int[] MASONRY = {0xe3dbc4, 0xb7ded8, 0xe2daf4, 0xe7c0b0, 0xc8b4e4,
            0xb38181, 0xa9bd89, 0xa99acb, 0xa7adba};
    private static final int[] INLAY = {0xc6bc68, 0x5dceba, 0xc9bce6, 0xda6845, 0xba70dc,
            0xd73b43, 0x91c843, 0x9b59de, 0xa6b2ce};
    private static final int[] GLOW = {0xdbe77c, 0x6fffe3, 0xeee0ff, 0xff7548, 0xf07bff,
            0xff6b5d, 0xc7ff68, 0xd390ff, 0xe3f0ff};
    private static final int WHITE = 0xffffff;
    private static final int GOLD = 0xffd896;
    private static final double LEAF_CENTER_Z = .625;
    private static final double WOOD_DEPTH = .084;
    private static final double FRAME_FRONT = .26, FRAME_BACK = SpiderGate.HINGE_DEPTH;
    private static final int SKIN = 1, BOTTOM = 2, TOP = 4, SIDES = 8;
    private static final int BOX = SKIN | BOTTOM | TOP | SIDES;

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(SpiderGate.ITEM, 0, new ModelResourceLocation(SpiderGate.ID, "inventory"));
    }

    @Override
    public void render(SpiderGateTile gate, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        if (!gate.isMaster()) return;
        int width = gate.width(), height = gate.height(), design = gate.design();
        double top = height - SpiderGate.TOP;
        boolean grand = gate.grand();
        float angle = gate.swingAngle(partialTicks);
        Tessellator tessellator = Tessellator.getInstance();
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;

        bindTexture(MATERIALS);
        GlStateManager.pushMatrix();
        // Scoped fixed-function changes: don't change GlStateManager's cached lighting/cull state.
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_BLEND);
            GlStateManager.translate(x + .5, y, z + .5);
            switch (gate.forward()) {
                case EAST: GlStateManager.rotate(-90, 0, 1, 0); break;
                case SOUTH: GlStateManager.rotate(180, 0, 1, 0); break;
                case WEST: GlStateManager.rotate(90, 0, 1, 0); break;
                default: break;
            }
            GlStateManager.translate(-.5, 0, -.5);

            BufferBuilder mesh = tessellator.getBuffer();
            mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
            frame(mesh, width, top, height, grand, design);
            tessellator.draw();
            drawLeaf(tessellator, width, top, grand, design, false, angle, false);
            drawLeaf(tessellator, width, top, grand, design, true, angle, false);

            GL11.glDisable(GL11.GL_LIGHTING);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
            frameRunes(mesh, width, top, grand, design);
            tessellator.draw();
            drawLeaf(tessellator, width, top, grand, design, false, angle, true);
            drawLeaf(tessellator, width, top, grand, design, true, angle, true);
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GL11.glPopAttrib();
            GlStateManager.popMatrix();
            GlStateManager.bindTexture(texture);
        }
    }

    private static void drawLeaf(Tessellator tessellator, int width, double top, boolean grand, int design,
                                 boolean right, float angle, boolean emissive) {
        double pivot = right ? width - SpiderGate.POST : SpiderGate.POST;
        double hinge = SpiderGate.HINGE_DEPTH;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(pivot, 0, hinge);
            // Local -Z is forward; both inner edges sweep forward and away from the center.
            GlStateManager.rotate(right ? -angle : angle, 0, 1, 0);
            GlStateManager.translate(-pivot, 0, -hinge);

            double mirror = right ? width : 0;
            double half = width / 2.0;
            BufferBuilder mesh = tessellator.getBuffer();
            mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
            if (emissive) leafRunes(mesh, mirror, half, grand, design);
            else leaf(mesh, mirror, half, top, grand, design);
            tessellator.draw();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static void frame(BufferBuilder mesh, int width, double top, double height, boolean grand, int design) {
        double post = SpiderGate.POST;
        double half = width / 2.0;
        int stone = MASONRY[design], trim = trimColor(design);
        for (int side = 0; side < 2; side++) {
            double mirror = side * width;
            double x1 = reflected(mirror, 0), x2 = reflected(mirror, post);
            // Posts and lintel share edges, not interior caps or segmented stone courses.
            box(mesh, STONE, stone, Math.min(x1, x2), Math.max(x1, x2), 0, top,
                    FRAME_FRONT, FRAME_BACK, BOX & ~TOP);
            mirroredBox(mesh, mirror, STONE_EDGE, stone, .018, post - .018, .018, .23, .205, .855);
            mirroredBox(mesh, mirror, STONE_EDGE, stone, .018, post - .018, top - .22, top - .014, .205, .855);
            mirroredBox(mesh, mirror, METAL, INLAY[design], .075, post - .075, .25, top - .24, .236, .824);
            mirroredBox(mesh, mirror, BONE, trim, .044, .070, .27, top - .26, .223, .837);
            mirroredBox(mesh, mirror, BONE, trim, post - .070, post - .044, .27, top - .26, .223, .837);
            for (int mark = 0; mark < (grand ? 5 : 3); mark++) {
                double y = jambMark(grand, mark);
                diamond(mesh, METAL, trim, reflected(mirror, post / 2), y, .085, .126, .19, .87);
            }
        }
        box(mesh, STONE, stone, 0, width, top, height, FRAME_FRONT, FRAME_BACK, BOX & ~BOTTOM);
        horizontalFace(mesh, STONE, stone, false, post, width - post, top, FRAME_FRONT, FRAME_BACK);
        mirroredBox(mesh, 0, STONE_EDGE, stone, .028, width - .028, top + .016, height - .016, .225, .835);
        mirroredBox(mesh, 0, METAL, INLAY[design], .075, width - .075, top + .044, top + .091, .188, .872);
        mirroredBox(mesh, 0, BONE, trim, .075, width - .075, height - .066, height - .032, .198, .862);

        // The small lintel spider stays with the stonework when the large leaf carving parts.
        diamond(mesh, METAL, trim, half, top + .145, grand ? .30 : .205, .115, .138, .922);
        for (int side = 0; side < 2; side++) {
            double mirror = side * width;
            for (int leg = 0; leg < 4; leg++) {
                double y = top + .102 + leg * .031;
                double reach = (grand ? .69 : .37) - Math.abs(1.5 - leg) * .031;
                beam(mesh, mirror, BONE, trim, half - .12, y, half - reach, y - .024,
                        .018, .159, .901);
            }
            if (grand) {
                for (int i = 0; i < 3; i++) {
                    double x = .78 + i * .86;
                    diamond(mesh, METAL, INLAY[design], reflected(mirror, x), top + .141,
                            .22, .089, .178, .882);
                    diamond(mesh, BONE, trim, reflected(mirror, x), top + .141,
                            .121, .064, .157, .903);
                }
            }
        }
    }

    private static void frameRunes(BufferBuilder mesh, int width, double top, boolean grand, int design) {
        int color = GLOW[design];
        rune(mesh, color, width / 2.0, top + .145, grand ? .143 : .087, .067, .130, .930);
        for (int side = 0; side < 2; side++) {
            double mirror = side * width;
            for (int mark = 0; mark < (grand ? 5 : 3); mark++) {
                rune(mesh, color, reflected(mirror, SpiderGate.POST / 2), jambMark(grand, mark),
                        .039, .076, .182, .878);
            }
            if (grand) {
                for (int i = 0; i < 3; i++) {
                    rune(mesh, color, reflected(mirror, .78 + i * .86), top + .141,
                            .057, .035, .149, .911);
                }
            }
        }
    }

    private static double jambMark(boolean grand, int mark) {
        return grand ? .78 + mark * 1.32 : .67 + mark * 1.18;
    }

    private static int trimColor(int design) {
        return design == 4 ? GOLD : INLAY[design];
    }

    private static void leaf(BufferBuilder mesh, double mirror, double half, double top, boolean grand, int design) {
        double post = SpiderGate.POST, span = half - post;
        double outer = post + .043, inner = half - .043;
        int trim = trimColor(design);
        double front = LEAF_CENTER_Z - WOOD_DEPTH, back = LEAF_CENTER_Z + WOOD_DEPTH;
        double x1 = reflected(mirror, post), x2 = reflected(mirror, half);
        // Split only the wood UVs. A single solid panel has no plank gaps or doubled side faces.
        box(mesh, PANEL, WHITE, Math.min(x1, x2), Math.max(x1, x2), 0, top, front, back, BOX & ~SKIN);
        int planks = grand ? 10 : 5;
        for (int i = 0; i < planks; i++) {
            double lo = i == 0 ? x1 : reflected(mirror, post + span * i / planks);
            double hi = i == planks - 1 ? x2 : reflected(mirror, post + span * (i + 1) / planks);
            xyFaces(mesh, PANEL, (i & 1) == 0 ? WHITE : 0xede6de, Math.min(lo, hi), Math.max(lo, hi), 0, top, front, back);
        }
        leafBox(mesh, mirror, METAL, WHITE, outer, outer + .106, .055, top - .055, .107);
        leafBox(mesh, mirror, METAL, WHITE, inner - .106, inner, .055, top - .055, .107);
        leafBox(mesh, mirror, RUST, INLAY[design], outer + .032, outer + .061, .099, top - .099, .113);
        leafBox(mesh, mirror, RUST, INLAY[design], inner - .061, inner - .032, .099, top - .099, .113);

        for (int band = 0; band < 4; band++) {
            double y = bandHeight(grand, band), h = grand ? .192 : .147;
            leafBox(mesh, mirror, METAL, WHITE, outer + .01, inner - .01, y, y + h, .128);
            leafBox(mesh, mirror, grand ? BONE : STONE_EDGE, trim, outer + .022, inner - .022,
                    y + h - .041, y + h - .016, .140);
            for (int rivet = 0; rivet < (grand ? 7 : 4); rivet++) {
                double x = post + span * (.115 + rivet * (grand ? .128 : .255));
                leafDiamond(mesh, mirror, RUST, WHITE, x, y + h * .38, .048, h * .26, .145);
                leafDiamond(mesh, mirror, BONE, trim, x, y + h * .38, .022, h * .14, .151);
            }
        }
        carveSpider(mesh, mirror, half, grand, design);
        int seals = grand ? 4 : 2;
        for (int i = 0; i < seals; i++) {
            double y = leafMark(grand, i), x = post + (grand ? .32 : .25);
            leafDiamond(mesh, mirror, METAL, trim, x, y, .108, .165, .137);
            leafDiamond(mesh, mirror, grand ? BONE : METAL, trim, x, y, .075, .125, .147);
        }
        if (grand) queenArch(mesh, mirror, half, design);
    }

    private static double bandHeight(boolean grand, int band) {
        switch (band) {
            case 0: return grand ? .24 : .19;
            case 1: return grand ? 1.14 : .99;
            case 2: return grand ? 4.43 : 2.55;
            default: return grand ? 6.44 : 3.44;
        }
    }

    private static double leafMark(boolean grand, int mark) {
        if (grand) {
            switch (mark) {
                case 0: return .76;
                case 1: return 1.83;
                case 2: return 3.93;
                default: return 5.79;
            }
        }
        return mark == 0 ? .65 : 3.01;
    }

    private static void carveSpider(BufferBuilder mesh, double mirror, double half, boolean grand, int design) {
        double axis = half - .018;
        double center = grand ? 2.79 : 1.81;
        int trim = trimColor(design);
        for (int leg = 0; leg < 4; leg++) {
            double rise = 1.5 - leg;
            double spread = Math.abs(rise);
            double shoulder = axis - (grand ? .58 : .27);
            double knee = axis - ((grand ? 1.70 : .87) - spread * (grand ? .23 : .11));
            double toe = SpiderGate.POST + (grand ? .72 : .23) + spread * (grand ? .21 : .065);
            double sy = center + rise * (grand ? .35 : .18);
            double ky = center + rise * (grand ? .64 : .29);
            double ty = center + rise * (grand ? .85 : .37);
            leafBeam(mesh, mirror, METAL, WHITE, shoulder, sy, knee, ky, grand ? .19 : .078, .135);
            leafBeam(mesh, mirror, grand ? BONE : METAL, trim, knee, ky, toe, ty, grand ? .131 : .064, .121);
            if (grand) {
                leafBeam(mesh, mirror, BONE, trim, shoulder - .03, sy, knee + .025, ky, .065, .143);
                leafDiamond(mesh, mirror, METAL, INLAY[design], knee, ky, .115, .103, .151);
                leafBeam(mesh, mirror, METAL, WHITE, toe, ty, toe - .12, ty - .14, .071, .108);
            }
        }

        // Layered, angular abdomen and head, in two separate halves. Only wood meets at the seam.
        halfShield(mesh, mirror, METAL, WHITE, axis, grand ? .94 : .55,
                center - (grand ? 1.13 : .48), center + (grand ? .52 : .235), .148);
        halfShield(mesh, mirror, grand ? BONE : RUST, trim, axis - .013, grand ? .79 : .45,
                center - (grand ? 1.00 : .39), center + (grand ? .43 : .163), .156);
        halfShield(mesh, mirror, METAL, INLAY[design], axis - .024, grand ? .64 : .35,
                center - (grand ? .85 : .31), center + (grand ? .33 : .104), .163);
        halfShield(mesh, mirror, METAL, WHITE, axis - .004, grand ? .58 : .30,
                center + (grand ? .31 : .13), center + (grand ? 1.10 : .53), .150);
        halfShield(mesh, mirror, grand ? BONE : STONE_EDGE, trim, axis - .018, grand ? .43 : .23,
                center + (grand ? .40 : .20), center + (grand ? 1.00 : .47), .159);
        if (grand) {
            leafBeam(mesh, mirror, BONE, trim, axis - .42, center + .38, axis - .27, center + .11, .13, .168);
            leafDiamond(mesh, mirror, METAL, INLAY[design], axis - .24, center + .73, .135, .127, .166);
        }
    }

    private static void queenArch(BufferBuilder mesh, double mirror, double half, int design) {
        double x = SpiderGate.POST + .23;
        double end = half - .038;
        leafBeam(mesh, mirror, STONE_EDGE, MASONRY[design], x, 4.73, x + .42, 5.62, .285, .140);
        leafBeam(mesh, mirror, STONE_EDGE, MASONRY[design], x + .42, 5.62, x + 1.42, 6.13, .255, .134);
        leafBeam(mesh, mirror, METAL, INLAY[design], x + 1.42, 6.13, end - .15, 6.35, .224, .122);
        // Shorter inlays avoid sharing the backing beams' end planes.
        leafBeam(mesh, mirror, BONE, GOLD, x + .019, 4.77, x + .403, 5.585, .086, .155);
        leafBeam(mesh, mirror, BONE, GOLD, x + .45, 5.635, x + 1.39, 6.115, .086, .150);
        leafBeam(mesh, mirror, BONE, GOLD, x + 1.46, 6.134, end - .187, 6.346, .086, .145);
        leafDiamond(mesh, mirror, METAL, INLAY[design], x + .42, 5.62, .151, .168, .160);
        leafDiamond(mesh, mirror, METAL, INLAY[design], x + 1.42, 6.13, .146, .151, .160);
        leafDiamond(mesh, mirror, BONE, GOLD, end - .18, 6.26, .162, .15, .155);
        leafDiamond(mesh, mirror, METAL, INLAY[design], end - .18, 6.26, .105, .098, .164);
    }

    private static void leafRunes(BufferBuilder mesh, double mirror, double half, boolean grand, int design) {
        int color = GLOW[design];
        for (int i = 0; i < (grand ? 4 : 2); i++) {
            leafRune(mesh, mirror, color, SpiderGate.POST + (grand ? .32 : .25), leafMark(grand, i),
                    .049, .087, .154);
        }
        leafRune(mesh, mirror, color, half - (grand ? .30 : .168), grand ? 2.64 : 1.715,
                grand ? .181 : .082, grand ? .327 : .133, .171);
        if (grand) {
            leafRune(mesh, mirror, color, half - .258, 3.52, .067, .060, .174);
            leafRune(mesh, mirror, color, SpiderGate.POST + .65, 5.62, .073, .084, .168);
            leafRune(mesh, mirror, color, SpiderGate.POST + 1.65, 6.13, .069, .075, .168);
            leafRune(mesh, mirror, color, half - .218, 6.26, .054, .055, .172);
        }
    }

    private static double reflected(double mirror, double x) {
        return mirror == 0 ? x : mirror - x;
    }

    private static void leafBox(BufferBuilder mesh, double mirror, int material, int color,
                                double x1, double x2, double y1, double y2, double depth) {
        mirroredBox(mesh, mirror, material, color, x1, x2, y1, y2, LEAF_CENTER_Z - depth, LEAF_CENTER_Z + depth);
    }

    private static void mirroredBox(BufferBuilder mesh, double mirror, int material, int color,
                                    double x1, double x2, double y1, double y2, double z1, double z2) {
        double x = reflected(mirror, x1), end = reflected(mirror, x2);
        box(mesh, material, color, Math.min(x, end), Math.max(x, end), y1, y2, z1, z2, BOX);
    }

    private static void leafDiamond(BufferBuilder mesh, double mirror, int material, int color,
                                    double x, double y, double rx, double ry, double depth) {
        diamond(mesh, material, color, reflected(mirror, x), y, rx, ry, LEAF_CENTER_Z - depth, LEAF_CENTER_Z + depth);
    }

    private static void leafRune(BufferBuilder mesh, double mirror, int color,
                                 double x, double y, double rx, double ry, double depth) {
        rune(mesh, color, reflected(mirror, x), y, rx, ry, LEAF_CENTER_Z - depth, LEAF_CENTER_Z + depth);
    }

    private static void leafBeam(BufferBuilder mesh, double mirror, int material, int color,
                                 double ax, double ay, double bx, double by, double width, double depth) {
        beam(mesh, mirror, material, color, ax, ay, bx, by, width, LEAF_CENTER_Z - depth, LEAF_CENTER_Z + depth);
    }

    private static void beam(BufferBuilder mesh, double mirror, int material, int color,
                             double ax, double ay, double bx, double by, double width, double z1, double z2) {
        ax = reflected(mirror, ax);
        bx = reflected(mirror, bx);
        double dx = bx - ax, dy = by - ay;
        double scale = width * .5 / Math.sqrt(dx * dx + dy * dy);
        double px = -dy * scale, py = dx * scale;
        prism(mesh, material, color, z1, z2, ax - px, ay - py, bx - px, by - py,
                bx + px, by + py, ax + px, ay + py);
    }

    private static void halfShield(BufferBuilder mesh, double mirror, int material, int color,
                                   double x, double reach, double y1, double y2, double depth) {
        double rim = reflected(mirror, x), shoulder = reflected(mirror, x - reach * .76);
        double outside = reflected(mirror, x - reach);
        double middleY = y1 + (y2 - y1) * .42, shoulderY = y1 + (y2 - y1) * .81;
        double front = LEAF_CENTER_Z - depth, back = LEAF_CENTER_Z + depth;
        if (mirror == 0) {
            prism(mesh, material, color, front, back, rim, y1, rim, y2, shoulder, shoulderY, outside, middleY);
        } else {
            prism(mesh, material, color, front, back, outside, middleY, shoulder, shoulderY, rim, y2, rim, y1);
        }
    }

    private static void diamond(BufferBuilder mesh, int material, int color,
                                double x, double y, double rx, double ry, double z1, double z2) {
        prism(mesh, material, color, z1, z2, x - rx, y, x, y - ry, x + rx, y, x, y + ry);
    }

    private static void rune(BufferBuilder mesh, int color,
                             double x, double y, double rx, double ry, double z1, double z2) {
        face(mesh, LIGHT, color, 0, 0, -1, 1F, x, y - ry, z1, x - rx, y, z1, x, y + ry, z1, x + rx, y, z1);
        face(mesh, LIGHT, color, 0, 0, 1, 1F, x - rx, y, z2, x, y - ry, z2, x + rx, y, z2, x, y + ry, z2);
    }

    /** A convex outline wound counterclockwise as seen from +Z. */
    private static void prism(BufferBuilder mesh, int material, int color, double z1, double z2,
                              double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy) {
        face(mesh, material, color, 0, 0, -1, 1F, bx, by, z1, ax, ay, z1, dx, dy, z1, cx, cy, z1);
        face(mesh, material, color, 0, 0, 1, .90F, ax, ay, z2, bx, by, z2, cx, cy, z2, dx, dy, z2);
        prismEdge(mesh, material, color, ax, ay, bx, by, z1, z2);
        prismEdge(mesh, material, color, bx, by, cx, cy, z1, z2);
        prismEdge(mesh, material, color, cx, cy, dx, dy, z1, z2);
        prismEdge(mesh, material, color, dx, dy, ax, ay, z1, z2);
    }

    private static void prismEdge(BufferBuilder mesh, int material, int color,
                                  double ax, double ay, double bx, double by, double z1, double z2) {
        double dx = bx - ax, dy = by - ay;
        double scale = 1 / Math.sqrt(dx * dx + dy * dy);
        face(mesh, material, color, (float) (dy * scale), (float) (-dx * scale), 0, .78F,
                ax, ay, z1, bx, by, z1, bx, by, z2, ax, ay, z2);
    }

    private static void box(BufferBuilder mesh, int material, int color, double x1, double x2,
                            double y1, double y2, double z1, double z2, int faces) {
        if ((faces & SKIN) != 0) xyFaces(mesh, material, color, x1, x2, y1, y2, z1, z2);
        if ((faces & SIDES) != 0) {
            face(mesh, material, color, -1, 0, 0, .72F, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1);
            face(mesh, material, color, 1, 0, 0, .76F, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2);
        }
        if ((faces & BOTTOM) != 0) horizontalFace(mesh, material, color, false, x1, x2, y1, z1, z2);
        if ((faces & TOP) != 0) horizontalFace(mesh, material, color, true, x1, x2, y2, z1, z2);
    }

    private static void xyFaces(BufferBuilder mesh, int material, int color,
                                double x1, double x2, double y1, double y2, double z1, double z2) {
        face(mesh, material, color, 0, 0, -1, 1F, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1);
        face(mesh, material, color, 0, 0, 1, .90F, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2);
    }

    private static void horizontalFace(BufferBuilder mesh, int material, int color,
                                       boolean top, double x1, double x2, double y, double z1, double z2) {
        if (top) {
            face(mesh, material, color, 0, 1, 0, 1F, x1, y, z1, x1, y, z2, x2, y, z2, x2, y, z1);
        } else {
            face(mesh, material, color, 0, -1, 0, .61F, x1, y, z2, x1, y, z1, x2, y, z1, x2, y, z2);
        }
    }

    private static void face(BufferBuilder mesh, int material, int color, float nx, float ny, float nz, float shade,
                             double ax, double ay, double az, double bx, double by, double bz,
                             double cx, double cy, double cz, double dx, double dy, double dz) {
        double u0 = ((material % 4) * 32 + .5) / 128;
        double u1 = u0 + 31.0 / 128;
        double v0 = ((material / 4) * 32 + .5) / 64;
        double v1 = v0 + 31.0 / 64;
        int red = (int) ((color >> 16 & 255) * shade);
        int green = (int) ((color >> 8 & 255) * shade);
        int blue = (int) ((color & 255) * shade);
        mesh.pos(ax, ay, az).tex(u1, v1).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
        mesh.pos(bx, by, bz).tex(u0, v1).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
        mesh.pos(cx, cy, cz).tex(u0, v0).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
        mesh.pos(dx, dy, dz).tex(u1, v0).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
    }
}
