package studio.osx2.necrocraft.weather.client;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.weather.RegionalWeather;
import studio.osx2.necrocraft.weather.WeatherKind;

/**
 * The vanilla rain and snow renderer (EntityRenderer.renderRainSnow) with one change: whether a column shows rain or
 * snow comes from {@link RegionalWeather}, not from the biome's temperature, and deserts get weather too.
 * Downpours draw denser, faster rain; snow with thunder draws a thicker, wind-driven blizzard.
 */
@SideOnly(Side.CLIENT)
public class RegionalWeatherRenderer extends IRenderHandler {
    private static final ResourceLocation RAIN = new ResourceLocation("textures/environment/rain.png");
    private static final ResourceLocation SNOW = new ResourceLocation("textures/environment/snow.png");
    private final float[] rainX = new float[1024], rainY = new float[1024];
    private final Random random = new Random();

    public RegionalWeatherRenderer() {
        for (int i = 0; i < 32; ++i) for (int j = 0; j < 32; ++j) {
            float f = j - 16, f1 = i - 16, f2 = MathHelper.sqrt(f * f + f1 * f1);
            rainX[i << 5 | j] = -f1 / f2;
            rainY[i << 5 | j] = f / f2;
        }
    }

    @Override
    public void render(float partialTicks, WorldClient world, Minecraft mc) {
        float strength = world.getRainStrength(partialTicks);
        if (strength <= 0) return;
        float thunder = world.getThunderStrength(partialTicks);
        int ticks = WeatherClient.ticks;
        mc.entityRenderer.enableLightmap();
        Entity entity = mc.getRenderViewEntity();
        int ex = MathHelper.floor(entity.posX), ey = MathHelper.floor(entity.posY), ez = MathHelper.floor(entity.posZ);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buf = tessellator.getBuffer();
        GlStateManager.disableCull();
        GlStateManager.glNormal3f(0, 1, 0);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.alphaFunc(516, 0.1F);
        double dx = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks;
        double dy = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks;
        double dz = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks;
        int floorY = MathHelper.floor(dy);
        int range = mc.gameSettings.fancyGraphics ? 10 : 5;
        int mode = -1;
        float time = ticks + partialTicks;
        buf.setTranslation(-dx, -dy, -dz);
        GlStateManager.color(1, 1, 1, 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int z = ez - range; z <= ez + range; ++z) {
            for (int x = ex - range; x <= ex + range; ++x) {
                int idx = (z - ez + 16) * 32 + x - ex + 16;
                double ox = rainX[idx] * 0.5, oz = rainY[idx] * 0.5;
                pos.setPos(x, 0, z);
                int ground = world.getPrecipitationHeight(pos).getY();
                int y0 = Math.max(ey - range, ground), y1 = Math.max(ey + range, ground);
                int lightY = Math.max(ground, floorY);
                if (y0 == y1) continue;
                random.setSeed((long) (x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761));
                pos.setPos(x, ground, z);
                WeatherKind kind = RegionalWeather.kindAt(world, pos);
                if (kind != WeatherKind.SNOW) {
                    if (mode != 0) {
                        if (mode >= 0) tessellator.draw();
                        mode = 0;
                        mc.getTextureManager().bindTexture(RAIN);
                        buf.begin(7, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
                    }
                    boolean heavy = kind == WeatherKind.DOWNPOUR;
                    double speed = (heavy ? 4.5 : 3.0) + random.nextDouble();
                    double v = -((double) (ticks + x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761 & 31) + partialTicks) / 32.0 * speed;
                    double ddx = x + 0.5 - entity.posX, ddz = z + 0.5 - entity.posZ;
                    float dist = MathHelper.sqrt(ddx * ddx + ddz * ddz) / range;
                    float alpha = ((1 - dist * dist) * 0.5F + 0.5F) * strength * (heavy ? 1.25F : 1);
                    pos.setPos(x, lightY, z);
                    int light = world.getCombinedLight(pos, 0), sky = light >> 16 & 65535, block = light & 65535;
                    quad(buf, x, z, ox, oz, y0, y1, 0, v, alpha, sky, block);
                    if (heavy) quad(buf, x, z, -oz * 0.9, ox * 0.9, y0, y1, 0.5, v * 1.3, alpha * 0.7F, sky, block);
                } else {
                    if (mode != 1) {
                        if (mode >= 0) tessellator.draw();
                        mode = 1;
                        mc.getTextureManager().bindTexture(SNOW);
                        buf.begin(7, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
                    }
                    double blizzard = thunder;
                    double v = -((ticks & 511) + partialTicks) / 512.0F * (1 + blizzard * 2.5);
                    double u = random.nextDouble() + time * 0.01 * random.nextGaussian() + blizzard * time * 0.03;
                    double vv = random.nextDouble() + time * random.nextGaussian() * 0.001;
                    double ddx = x + 0.5 - entity.posX, ddz = z + 0.5 - entity.posZ;
                    float dist = MathHelper.sqrt(ddx * ddx + ddz * ddz) / range;
                    float alpha = (float) (((1 - dist * dist) * 0.3F + 0.5F) * strength * (1 + 0.5 * blizzard));
                    pos.setPos(x, lightY, z);
                    int light = (world.getCombinedLight(pos, 0) * 3 + 15728880) / 4, sky = light >> 16 & 65535, block = light & 65535;
                    quad(buf, x, z, ox, oz, y0, y1, u, v + vv, alpha, sky, block);
                    if (blizzard > 0.2) quad(buf, x, z, -oz, ox, y0, y1, u + 0.37, v * 1.4 + vv, alpha * (float) blizzard * 0.8F, sky, block);
                }
            }
        }
        if (mode >= 0) tessellator.draw();
        buf.setTranslation(0, 0, 0);
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(516, 0.1F);
        mc.entityRenderer.disableLightmap();
    }

    private static void quad(BufferBuilder buf, int x, int z, double ox, double oz, int y0, int y1, double u, double v,
                             float alpha, int sky, int block) {
        alpha = Math.min(1, alpha);
        buf.pos(x - ox + 0.5, y1, z - oz + 0.5).tex(u, y0 * 0.25 + v).color(1F, 1F, 1F, alpha).lightmap(sky, block).endVertex();
        buf.pos(x + ox + 0.5, y1, z + oz + 0.5).tex(u + 1, y0 * 0.25 + v).color(1F, 1F, 1F, alpha).lightmap(sky, block).endVertex();
        buf.pos(x + ox + 0.5, y0, z + oz + 0.5).tex(u + 1, y1 * 0.25 + v).color(1F, 1F, 1F, alpha).lightmap(sky, block).endVertex();
        buf.pos(x - ox + 0.5, y0, z - oz + 0.5).tex(u, y1 * 0.25 + v).color(1F, 1F, 1F, alpha).lightmap(sky, block).endVertex();
    }
}
