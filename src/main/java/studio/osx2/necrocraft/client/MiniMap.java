package studio.osx2.necrocraft.client;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityGate;
import studio.osx2.necrocraft.EntityLairPortal;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.CocoonVisibility;

/**
 * A round map in the top left corner that turns with the player. The ground is read from the world around the player a
 * few columns at a time and kept in a texture; under a roof (caves, the Nether) it shows the floor the player walks on.
 * Dots mark servants, foes, other players and portals. M opens the big map ({@link BigMapScreen}), Shift+M hides or shows
 * the small one. Whatever was once seen is remembered for the big map until the player leaves the world.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class MiniMap {
    static final KeyBinding KEY = new KeyBinding("key.necrocraft.minimap", Keyboard.KEY_M, "key.categories.necrocraft");
    /** Blocks across the texture; the map shows a circle of it. */
    private static final int SIZE = 128, HALF = SIZE / 2, BUDGET = 1400;
    private static final int RADIUS = 30, MARGIN = 6;
    private static boolean hidden;
    /** Remembered ground: 256 colours a chunk, per dimension. The oldest looked at is forgotten first. */
    private static final int MEMORY = 6000, CHUNKS_A_TICK = 5;
    private static final java.util.Map<Integer, java.util.Map<Long, int[]>> SEEN = new java.util.HashMap<>();
    private static Object session;
    private static int ring, ringStep;

    private static DynamicTexture texture;
    private static int[] pixels;
    /** The block at the middle of the texture, and the row the next refresh starts at. */
    private static int anchorX = Integer.MIN_VALUE, anchorZ, cursor, dimension, layerY;
    private static boolean underground;
    private static long openedAt = System.nanoTime();

    private MiniMap() {}

    @SubscribeEvent
    public static void key(InputEvent.KeyInputEvent event) {
        if (!KEY.isPressed()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        if (GuiScreen.isShiftKeyDown()) {
            hidden = !hidden;
            openedAt = System.nanoTime();
            mc.player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.minimap.mode." + (hidden ? 1 : 0)), true);
        } else mc.displayGuiScreen(new BigMapScreen());
    }

    static java.util.Map<Long, int[]> seen(int dimension) {
        return SEEN.computeIfAbsent(dimension, d -> new java.util.LinkedHashMap<Long, int[]>(256, .75F, true) {
            @Override protected boolean removeEldestEntry(java.util.Map.Entry<Long, int[]> eldest) { return size() > MEMORY; }
        });
    }

    /** Walks the loaded chunks outward from the player, a few every tick, and writes them down. */
    private static void remember(Minecraft mc) {
        int reach = Math.max(2, mc.gameSettings.renderDistanceChunks);
        java.util.Map<Long, int[]> map = seen(mc.world.provider.getDimension());
        for (int done = 0; done < CHUNKS_A_TICK; done++) {
            int side = ring * 2 + 1, around = ring == 0 ? 1 : ring * 8;
            if (ringStep >= around) {
                ringStep = 0;
                ring = ring >= reach ? 0 : ring + 1;
                continue;
            }
            int i = ringStep++, cx = (MathHelper.floor(mc.player.posX) >> 4), cz = (MathHelper.floor(mc.player.posZ) >> 4);
            if (ring > 0) {
                int edge = i / (side - 1), along = i % (side - 1) - ring;
                cx += edge == 0 ? along : edge == 1 ? ring : edge == 2 ? -along : -ring;
                cz += edge == 0 ? -ring : edge == 1 ? along : edge == 2 ? ring : -along;
            }
            if (!mc.world.isBlockLoaded(new BlockPos(cx << 4, 0, cz << 4))
                    || mc.world.getChunkFromChunkCoords(cx, cz).isEmpty()) continue;
            int[] colours = map.computeIfAbsent(net.minecraft.util.math.ChunkPos.asLong(cx, cz), key -> new int[256]);
            for (int n = 0; n < 256; n++) colours[n] = colour(mc.world, (cx << 4) + n % 16, (cz << 4) + n / 16);
        }
    }

    // ------------------------------------------------------------------------------------------------ reading the ground

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getConnection() != session) {
            session = mc.getConnection();
            SEEN.clear();
            anchorX = Integer.MIN_VALUE;
        }
        if (event.phase != TickEvent.Phase.END || mc.world == null || mc.player == null) return;
        if (texture == null) {
            texture = new DynamicTexture(SIZE, SIZE);
            pixels = texture.getTextureData();
        }
        EntityPlayer player = mc.player;
        int px = MathHelper.floor(player.posX), pz = MathHelper.floor(player.posZ), py = MathHelper.floor(player.posY);
        boolean below = mc.world.provider.isNether() || !mc.world.canSeeSky(new BlockPos(px, py + 1, pz)) && py < mc.world.getHeight(px, pz) - 4;
        // A new middle when the player strays, or when he goes under a roof or out from under it.
        if (anchorX == Integer.MIN_VALUE || Math.abs(px - anchorX) > 24 || Math.abs(pz - anchorZ) > 24
                || dimension != mc.world.provider.getDimension() || below != underground || below && Math.abs(py - layerY) > 3) {
            anchorX = px;
            anchorZ = pz;
            dimension = mc.world.provider.getDimension();
            // Another floor of the caves: what was remembered of them no longer fits.
            if (below || underground) seen(dimension).clear();
            underground = below;
            layerY = py;
            cursor = 0;
            java.util.Arrays.fill(pixels, 0);
        }
        // A share of the columns every tick: the whole texture in about a second, and then again for things that change.
        for (int done = 0; done < BUDGET; done++) {
            int i = cursor;
            cursor = (cursor + 1) % (SIZE * SIZE);
            int x = anchorX - HALF + i % SIZE, z = anchorZ - HALF + i / SIZE;
            pixels[i] = colour(mc.world, x, z);
        }
        texture.updateDynamicTexture();
        remember(mc);
    }

    private static int colour(World world, int x, int z) {
        if (!world.isBlockLoaded(new BlockPos(x, 0, z))) return 0;
        Chunk chunk = world.getChunkFromBlockCoords(new BlockPos(x, 0, z));
        int y = top(world, chunk, x, z);
        if (y < 0) return 0xff101418;
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = chunk.getBlockState(pos);
        MapColor map = state.getMapColor(world, pos);
        int rgb = map == MapColor.AIR ? 0x303030 : map.colorValue;
        // Water: deeper is darker.
        if (state.getMaterial() == Material.WATER) {
            int depth = 0;
            while (depth < 12 && chunk.getBlockState(pos.down(depth + 1)).getMaterial() == Material.WATER) depth++;
            // A calmer blue than the vanilla map colour, darker with depth.
            return 0xff000000 | shade(0x3c78d0, 1.05F - depth * .05F);
        }
        // Relief: lighter where the ground rises toward the north, darker where it falls.
        int north = top(world, world.getChunkFromBlockCoords(new BlockPos(x, 0, z - 1)), x, z - 1);
        float light = north < 0 ? 1 : y > north ? 1.14F : y < north ? .8F : 1;
        return 0xff000000 | shade(rgb, light);
    }

    /** The surface, or under a roof the floor near the player's own height. */
    private static int top(World world, Chunk chunk, int x, int z) {
        if (!chunk.isLoaded()) return -1;
        int start = underground ? Math.min(255, layerY + 2) : chunk.getHeightValue(x & 15, z & 15);
        int lowest = underground ? Math.max(0, layerY - 24) : 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, start, z);
        // Under a roof: skip the rock the player is inside of first.
        if (underground) while (at.getY() > lowest && chunk.getBlockState(at).getMaterial().blocksMovement()) at.setY(at.getY() - 1);
        for (int y = at.getY(); y >= lowest; y--) {
            at.setY(y);
            IBlockState state = chunk.getBlockState(at);
            if (state.getMaterial() != Material.AIR && state.getMapColor(world, at) != MapColor.AIR) return y;
        }
        return -1;
    }

    private static int shade(int rgb, float k) {
        int r = Math.min(255, (int) (((rgb >> 16) & 255) * k)), g = Math.min(255, (int) (((rgb >> 8) & 255) * k)), b = Math.min(255, (int) ((rgb & 255) * k));
        return r << 16 | g << 8 | b;
    }

    // ------------------------------------------------------------------------------------------------ drawing

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || hidden || texture == null || mc.player == null
                || mc.currentScreen instanceof BigMapScreen
                || CocoonVisibility.inside(mc.player)
                || mc.gameSettings.showDebugInfo || mc.gameSettings.hideGUI) return;
        ScaledResolution screen = event.getResolution();
        float open = SystemScreen.ease(SystemScreen.since(openedAt) / .3F);
        float radius = RADIUS * (.6F + .4F * open);
        float cx = MARGIN + RADIUS + 4, cy = MARGIN + RADIUS + 4;
        // Blocks from the middle to the rim.
        float reach = 30;
        float scale = radius / reach;
        EntityPlayer player = mc.player;
        float partial = event.getPartialTicks();
        double px = player.prevPosX + (player.posX - player.prevPosX) * partial, pz = player.prevPosZ + (player.posZ - player.prevPosZ) * partial;
        float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partial;
        // The map turns so that what is ahead of the player is up.
        double turn = Math.toRadians(-yaw + 180);

        GlStateManager.pushMatrix();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        // A soft glow behind the disc, breathing like the System window.
        float breath = .5F + .5F * (float) Math.sin(SystemScreen.since(openedAt) * 2);
        disc(cx, cy, radius + 4, 0, (int) ((70 + 40 * breath) * open) << 24 | 0x4fc3ff);
        disc(cx, cy, radius + 1.5F, 0, 0xff0d1d36);

        // The ground: a fan of triangles cut from the texture, turned around the player.
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(texture.getGlTextureId());
        GlStateManager.color(1, 1, 1, open);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_TEX);
        double u0 = (px - (anchorX - HALF)) / SIZE, v0 = (pz - (anchorZ - HALF)) / SIZE;
        buffer.pos(cx, cy, 0).tex(u0, v0).endVertex();
        for (int i = 0; i <= 48; i++) {
            double a = -i * Math.PI * 2 / 48;
            double sx = Math.cos(a), sy = Math.sin(a);
            // A point on the screen rim maps back into the world by turning it the other way.
            double wx = (sx * Math.cos(-turn) - sy * Math.sin(-turn)) * reach, wz = (sx * Math.sin(-turn) + sy * Math.cos(-turn)) * reach;
            buffer.pos(cx + sx * radius, cy + sy * radius, 0).tex(u0 + wx / SIZE, v0 + wz / SIZE).endVertex();
        }
        tess.draw();
        GlStateManager.disableTexture2D();

        // The rim: a thin ring with ticks, and the north marker riding on it.
        ring(cx, cy, radius + .5F, radius + 1.6F, 0xff4fc3ff);
        for (int i = 0; i < 16; i++) {
            double a = turn + i * Math.PI / 8 - Math.PI / 2;
            float in = radius - (i % 4 == 0 ? 3 : 1.5F);
            line(cx + Math.cos(a) * in, cy + Math.sin(a) * in, cx + Math.cos(a) * radius, cy + Math.sin(a) * radius, i % 4 == 0 ? 0xcc8fe0ff : 0x664fc3ff);
        }

        // Marks: servants cyan, foes red, other players white, portals violet.
        java.util.Set<java.util.UUID> mine = new java.util.HashSet<>();
        for (SquadClient.Row row : SquadClient.rows()) mine.add(row.data.id);
        for (Entity entity : mc.world.loadedEntityList) {
            if (entity == player) continue;
            int colour = markColour(entity, mine);
            if (colour == 0) continue;
            double dx = entity.posX - px, dz = entity.posZ - pz;
            double sx = (dx * Math.cos(turn) - dz * Math.sin(turn)) * scale, sy = (dx * Math.sin(turn) + dz * Math.cos(turn)) * scale;
            double far = Math.sqrt(sx * sx + sy * sy);
            boolean portal = entity instanceof EntityGate || entity instanceof EntityLairPortal;
            if (far > radius - 2) {
                // Portals beyond the rim stay on it, pointing the way.
                if (!portal) continue;
                sx *= (radius - 2) / far;
                sy *= (radius - 2) / far;
            }
            float size = portal ? 1.9F : entity instanceof EntityPlayer ? 1.6F : 1.1F;
            float alpha = Math.abs(entity.posY - player.posY) > 12 ? .45F : 1;
            dot(cx + (float) sx, cy + (float) sy, size, (int) (alpha * 255) << 24 | colour);
        }

        // The player: an arrow, always pointing up.
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0);
        GlStateManager.scale(.75F, .75F, 1);
        arrow(0, 0, 0xffffffff);
        GlStateManager.popMatrix();

        GlStateManager.enableTexture2D();
        FontRenderer font = SmoothFont.get();
        // North on the rim.
        double na = turn - Math.PI / 2;
        String north = I18n.format("necrocraft.minimap.north");
        float nx = cx + (float) Math.cos(na) * (radius + 1), ny = cy + (float) Math.sin(na) * (radius + 1);
        disc(nx, ny, 4, 0, 0xff0d1d36);
        GlStateManager.enableTexture2D();
        small(font, north, nx, ny - 3, 0xffff7a7a);
        // Coordinates under the disc.
        String where = MathHelper.floor(player.posX) + "  " + MathHelper.floor(player.posY) + "  " + MathHelper.floor(player.posZ);
        small(font, where, cx, cy + radius + 5, 0xffe4f3ff);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }

    private static void small(FontRenderer font, String text, float x, float y, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(.75F, .75F, 1);
        font.drawStringWithShadow(text, -font.getStringWidth(text) / 2F, 0, color);
        GlStateManager.popMatrix();
    }

    static int markColour(Entity entity, java.util.Set<java.util.UUID> mine) {
        if (entity instanceof EntityGate || entity instanceof EntityLairPortal) return 0xb56bff;
        if (entity instanceof EntityPlayer) return 0xffffff;
        if (!(entity instanceof EntityLivingBase) || !entity.isEntityAlive()) return 0;
        if (mine.contains(entity.getUniqueID())) return 0x5fe0ff;
        if (entity instanceof IMob) return 0xff5c6c;
        return 0;
    }

    // ------------------------------------------------------------------------------------------------ shapes

    private static void colour(int argb) {
        GlStateManager.color((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
    }

    private static void disc(float x, float y, float r, float inner, int argb) {
        GlStateManager.disableTexture2D();
        colour(argb);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION);
        b.pos(x, y, 0).endVertex();
        for (int i = 0; i <= 40; i++) {
            double a = -i * Math.PI * 2 / 40;
            b.pos(x + Math.cos(a) * r, y + Math.sin(a) * r, 0).endVertex();
        }
        Tessellator.getInstance().draw();
    }

    private static void ring(float x, float y, float inner, float outer, int argb) {
        GlStateManager.disableTexture2D();
        colour(argb);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION);
        for (int i = 0; i <= 64; i++) {
            double a = -i * Math.PI * 2 / 64;
            b.pos(x + Math.cos(a) * outer, y + Math.sin(a) * outer, 0).endVertex();
            b.pos(x + Math.cos(a) * inner, y + Math.sin(a) * inner, 0).endVertex();
        }
        Tessellator.getInstance().draw();
    }

    private static void line(double x0, double y0, double x1, double y1, int argb) {
        colour(argb);
        GL11.glLineWidth(1.5F);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
        b.pos(x0, y0, 0).endVertex();
        b.pos(x1, y1, 0).endVertex();
        Tessellator.getInstance().draw();
    }

    static void dot(float x, float y, float r, int argb) {
        disc(x, y, r + .7F, 0, (argb & 0xff000000) | 0x000000);
        disc(x, y, r, 0, argb);
    }

    static void arrow(float x, float y, int argb) {
        colour(0xcc000000);
        tri(x, y - 5.2F, x - 3.8F, y + 4, x + 3.8F, y + 4);
        colour(argb);
        tri(x, y - 4, x - 3, y + 3, x, y + 1.4F);
        colour(0xff8fe0ff);
        tri(x, y - 4, x, y + 1.4F, x + 3, y + 3);
    }

    private static void tri(float x0, float y0, float x1, float y1, float x2, float y2) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION);
        b.pos(x0, y0, 0).endVertex();
        b.pos(x1, y1, 0).endVertex();
        b.pos(x2, y2, 0).endVertex();
        Tessellator.getInstance().draw();
    }
}
