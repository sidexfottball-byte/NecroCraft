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
    private static final int RUST = 4, BONE = 5, RUBY = 6, LIGHT = 7;
    private static final int[] SIGIL = {0xb34036, 0xdd5241, 0xce5870, 0xe75b57, 0xff352c};
    private static final int WHITE = 0xffffff;
    private static final double HALF = SpiderGate.WIDTH / 2.0;
    private static final double RIM = SpiderGate.WIDTH - SpiderGate.POST;

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(SpiderGate.ITEM, 0, new ModelResourceLocation(SpiderGate.ID, "inventory"));
    }

    @Override
    public void render(SpiderGateTile gate, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        if (!gate.isMaster()) return;
        int design = gate.design();
        double slide = gate.progress(partialTicks) * HALF;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder mesh = tessellator.getBuffer();
        bindTexture(MATERIALS);
        GlStateManager.pushMatrix();
        GlStateManager.enableNormalize();
        try {
            GlStateManager.translate(x + .5, y, z + .5);
            switch (gate.forward()) {
                case EAST: GlStateManager.rotate(-90, 0, 1, 0); break;
                case SOUTH: GlStateManager.rotate(180, 0, 1, 0); break;
                case WEST: GlStateManager.rotate(90, 0, 1, 0); break;
                default: break;
            }
            GlStateManager.translate(-.5, 0, -.5);

            mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
            frame(mesh, design);
            leaf(mesh, false, slide, design);
            leaf(mesh, true, slide, design);
            tessellator.draw();

            float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
            GlStateManager.disableLighting();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            try {
                mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
                runes(mesh, slide, design);
                tessellator.draw();
            } finally {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
                GlStateManager.enableLighting();
            }
        } finally {
            GlStateManager.disableNormalize();
            GlStateManager.popMatrix();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    private static void frame(BufferBuilder mesh, int design) {
        for (boolean right : new boolean[]{false, true}) {
            double start = right ? RIM : 0;
            for (int course = 0; course < 8; course++) {
                double bottom = course * .46;
                wallBox(mesh, STONE, WHITE, start, start + SpiderGate.POST, bottom, bottom + .451, .275, .725);
                double trim = right ? start + .101 : start + .119;
                wallBox(mesh, STONE_EDGE, WHITE, trim, trim + .055, bottom + .021, bottom + .433, .248, .752);
            }
            wallBox(mesh, STONE_EDGE, WHITE, start, start + SpiderGate.POST + .10, 0, .23, .204, .796);
            wallBox(mesh, STONE_EDGE, WHITE, start, start + SpiderGate.POST + .08, 3.39, 3.70, .25, .75);
            double shoulder = right ? 3.42 : .24;
            wallBox(mesh, STONE, WHITE, shoulder, shoulder + .34, 3.55, 3.90, .273, .727);
        }
        for (int i = 0; i < 8; i++) {
            double left = i * .5;
            wallBox(mesh, STONE, WHITE, left, left + .496, 3.72, 3.985, .252, .748);
            wallBox(mesh, METAL, WHITE, left + .02, left + .48, 3.73, 3.779, .213, .787);
        }

        double spread = design == 4 ? .48 : .34;
        wallBox(mesh, STONE_EDGE, WHITE, 2 - spread, 2 + spread, 3.63, 3.985, .18, .82);
        wallBox(mesh, METAL, WHITE, 1.77, 2.23, 3.66, 3.945, .136, .864);
        wallBox(mesh, RUST, WHITE, 1.81, 2.19, 3.70, 3.918, .118, .882);
        for (int side : new int[]{-1, 1}) {
            for (int leg = 0; leg < 4; leg++) {
                double base = 2 + side * (.079 + leg * .023);
                double y = 3.735 + leg * .045;
                double end = 2 + side * (spread - .04 - Math.abs(1.5 - leg) * .045);
                wallBox(mesh, design == 4 ? BONE : METAL, WHITE, Math.min(base, end), Math.max(base, end), y, y + .022, .097, .903);
                double outer = side < 0 ? end - .015 : end;
                wallBox(mesh, METAL, WHITE, outer, outer + .024, y - .035, y + .014, .096, .904);
            }
        }
    }

    private static void leaf(BufferBuilder mesh, boolean right, double slide, int design) {
        // Both leaves share the same carving. The right leaf mirrors it at the central seam.
        for (int slat = 0; slat < 6; slat++) {
            double x = .15 + slat * .3075;
            leafBox(mesh, right, slide, PANEL, WHITE, x, x + .302, .034, 3.718, .383, .617);
        }
        for (double x : new double[]{.25, 1.86}) {
            leafBox(mesh, right, slide, METAL, WHITE, x, x + .105, .061, 3.69, .330, .670);
            leafBox(mesh, right, slide, RUST, WHITE, x + .037, x + .061, .15, 3.60, .317, .683);
        }
        for (double y : new double[]{.17, 1.07, 2.66, 3.43}) {
            leafBox(mesh, right, slide, METAL, WHITE, .16, 1.985, y, y + .145, .309, .691);
            leafBox(mesh, right, slide, STONE_EDGE, WHITE, .17, 1.97, y + .115, y + .143, .295, .705);
            for (double x : new double[]{.34, .83, 1.32, 1.80}) {
                leafBox(mesh, right, slide, RUST, WHITE, x, x + .079, y + .033, y + .104, .285, .715);
                leafBox(mesh, right, slide, STONE_EDGE, WHITE, x + .019, x + .060, y + .058, y + .099, .276, .724);
            }
        }

        // Stepped relief on both faces. Each spoke is attached to its own leaf.
        for (int i = 0; i < 7; i++) {
            double y = 1.39 + i * .131;
            double left = 1.30 + Math.abs(3 - i) * .134;
            leafBox(mesh, right, slide, METAL, WHITE, left, 1.987, y, y + .134, .294, .706);
            if (i > 0 && i < 6) {
                leafBox(mesh, right, slide, RUST, WHITE, left + .081, 1.987, y + .012, y + .123, .276, .724);
            }
        }
        for (int leg = 0; leg < 4; leg++) {
            boolean top = leg < 2;
            double y = top ? 2.02 + leg * .135 : 1.65 - (leg - 2) * .135;
            double end = .54 + (leg % 2) * .15;
            for (int j = 0; j < 4; j++) {
                double stepY = y + (top ? .046 : -.046) * j;
                double x = 1.55 - (1.55 - end) * j / 4;
                double next = 1.55 - (1.55 - end) * (j + 1) / 4;
                leafBox(mesh, right, slide, j == 3 && design >= 2 ? BONE : METAL, WHITE,
                        next, x + .044, stepY, stepY + .046, .352, .648);
            }
        }
        if (design == 4) {
            for (int i = 0; i < 4; i++) {
                double trim = i * .043;
                leafBox(mesh, right, slide, BONE, WHITE, 1.73 + trim, 1.85 + trim, 1.36 - i * .061,
                        1.429 - i * .061, .281, .719);
            }
        }
    }

    private static void runes(BufferBuilder mesh, double slide, int design) {
        int color = SIGIL[design];
        for (int step = 0; step < 5; step++) {
            double halfWidth = .025 + (2 - Math.abs(2 - step)) * .034;
            double y = 3.732 + step * .03;
            wallBox(mesh, LIGHT, color, 2 - halfWidth, 2 + halfWidth, y, y + .03, .087, .913);
        }
        for (boolean right : new boolean[]{false, true}) {
            for (int row = 0; row < 7; row++) {
                double halfWidth = .048 + (3 - Math.abs(3 - row)) * .067;
                double y = 1.53 + row * .074;
                leafBox(mesh, right, slide, RUBY, color, 1.99 - halfWidth, 1.989, y, y + .073, .262, .738);
            }
            double x = design >= 2 ? .34 : .41;
            for (double y : design == 4 ? new double[]{.56, .83, 2.97, 3.20} : new double[]{.69, 3.03}) {
                leafBox(mesh, right, slide, LIGHT, color, x, x + .053, y, y + .14, .341, .659);
                leafBox(mesh, right, slide, LIGHT, color, x - .031, x + .084, y + .049, y + .085, .340, .660);
            }
        }
    }

    private static void leafBox(BufferBuilder mesh, boolean right, double slide, int material, int color,
                                double x1, double x2, double y1, double y2, double z1, double z2) {
        double left = right ? SpiderGate.WIDTH - x2 + slide : x1 - slide;
        double end = right ? SpiderGate.WIDTH - x1 + slide : x2 - slide;
        double start = Math.max(SpiderGate.POST, left);
        double finish = Math.min(RIM, end);
        if (finish <= start) return;
        wallBox(mesh, material, color, start, finish, y1, y2, z1, z2);
    }

    private static void wallBox(BufferBuilder mesh, int material, int color,
                                double x1, double x2, double y1, double y2, double z1, double z2) {
        if (x2 <= x1 || y2 <= y1 || z2 <= z1) return;
        double u0 = (material % 4 * 32 + .5) / 128;
        double u1 = u0 + 31.0 / 128;
        double v0 = (material / 4 * 32 + .5) / 64;
        double v1 = v0 + 31.0 / 64;
        face(mesh, color, u0, u1, v0, v1, 0, 0, -1, 1F, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1);
        face(mesh, color, u0, u1, v0, v1, 0, 0, 1, .90F, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2);
        face(mesh, color, u0, u1, v0, v1, -1, 0, 0, .72F, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1);
        face(mesh, color, u0, u1, v0, v1, 1, 0, 0, .76F, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2);
        face(mesh, color, u0, u1, v0, v1, 0, -1, 0, .61F, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2);
        face(mesh, color, u0, u1, v0, v1, 0, 1, 0, 1F, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1);
    }

    private static void face(BufferBuilder mesh, int color, double u0, double u1, double v0, double v1,
                             float nx, float ny, float nz, float shade,
                             double ax, double ay, double az, double bx, double by, double bz,
                             double cx, double cy, double cz, double dx, double dy, double dz) {
        int red = (int) ((color >> 16 & 255) * shade);
        int green = (int) ((color >> 8 & 255) * shade);
        int blue = (int) ((color & 255) * shade);
        mesh.pos(ax, ay, az).tex(u1, v1).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
        mesh.pos(bx, by, bz).tex(u0, v1).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
        mesh.pos(cx, cy, cz).tex(u0, v0).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
        mesh.pos(dx, dy, dz).tex(u1, v0).color(red, green, blue, 255).normal(nx, ny, nz).endVertex();
    }
}
