package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.INetHandler;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.NecroCraft;

/**
 * Shadow extraction effect: the corpse lies where it fell and a dark silhouette rises over it on a spinning rune circle
 * (models/entity/shadow_circle.bbmodel, source in models/blockbench/). Several can wait at once; the one looked at is
 * lit brighter and takes the boost key. On success it flies into the player, at the last failure it sinks away.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class ShadowGhosts {
    private static final ResourceLocation CIRCLE_MODEL = new ResourceLocation(NecroCraft.ID, "models/entity/shadow_circle.bbmodel");
    private static final ResourceLocation CIRCLE_TEXTURE = new ResourceLocation(NecroCraft.ID, "textures/entity/shadow_circle.png");
    private static final long WAIT_MS = studio.osx2.necrocraft.ShadowExtraction.WINDOW * 50L, SUCCESS_MS = 1200, FAIL_MS = 1000;
    private static BlockbenchModel circle;
    private static boolean circleFailed;
    private static final java.util.Map<Integer, Ghost> GHOSTS = new java.util.LinkedHashMap<>();
    /** The shadow the player is looking at. */
    private static Ghost aimed;

    private static final class Ghost {
        World world;
        Entity body;
        String mob;
        boolean corpse;
        double x, y, z;
        float yaw;
        int phase, tries;
        long born, phaseStart, flinch;
    }

    private ShadowGhosts() {}

    public static void receive(INetHandler connection, int phase, int id, int tries, boolean corpse, String mob,
                               double x, double y, double z, float yaw) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() != connection || client.world == null) return;
            long now = Minecraft.getSystemTime();
            Ghost g = GHOSTS.get(id);
            if (phase == 0) {
                g = new Ghost();
                g.world = client.world;
                g.x = x; g.y = y; g.z = z; g.yaw = yaw;
                g.mob = mob;
                g.corpse = corpse;
                g.born = g.phaseStart = now;
                try {
                    studio.osx2.necrocraft.ServantType named = studio.osx2.necrocraft.ServantType.byId(new ResourceLocation(mob));
                    g.body = named != null && named.isNamed() ? named.create(client.world)
                            : EntityList.createEntityByIDFromName(new ResourceLocation(mob), client.world);
                } catch (RuntimeException unknown) {
                    g.body = null;
                }
                GHOSTS.put(id, g);
            }
            if (g == null) return;
            g.tries = tries;
            if (phase == 3) {
                g.flinch = now;
                return;
            }
            g.phase = Math.min(2, phase);
            g.phaseStart = now;
        });
    }

    @SubscribeEvent
    public static void draw(RenderWorldLastEvent event) {
        if (GHOSTS.isEmpty()) return;
        Minecraft client = Minecraft.getMinecraft();
        long now = Minecraft.getSystemTime();
        GHOSTS.values().removeIf(g -> client.world != g.world
                || now > (g.phase == 0 ? g.born + WAIT_MS : g.phaseStart + (g.phase == 1 ? SUCCESS_MS : FAIL_MS)));
        Entity camera = client.getRenderViewEntity();
        if (camera == null) return;
        float partial = event.getPartialTicks();
        Vec3d eye = new Vec3d(camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partial,
                camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partial,
                camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partial);
        boolean sparking = now - lastSpark >= 50;
        if (sparking) lastSpark = now;

        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        try {
            for (Ghost g : GHOSTS.values()) {
                double age = (now - g.born) / 1000.0;
                double phaseAge = (now - g.phaseStart) / 1000.0;
                if (sparking) sparks(client, g, eye, age, phaseAge);
                if (g.corpse && g.phase != 1) drawCorpse(client, g, eye, phaseAge, partial);
                drawCircle(client, g, eye, age, phaseAge);
                drawBody(client, g, eye, age, phaseAge, partial);
            }
        } catch (RuntimeException broken) {
            GHOSTS.clear();
        } finally {
            // Put back through GlStateManager, so that what it remembers and what the card holds stay the same.
            GlStateManager.color(1, 1, 1, 1);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.depthMask(true);
            GlStateManager.enableCull();
            GlStateManager.disableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
        }
    }

    private static final int HOLD_TICKS = 40;
    private static int held;
    private static boolean spent;

    /** True while the player looks at a shadow that waits: then the boost key belongs to the extraction. */
    static boolean any() {
        for (Ghost ghost : GHOSTS.values()) if (ghost.phase == 0) return true;
        return false;
    }

    static boolean waiting() { return aimed != null && aimed.phase == 0 && GHOSTS.containsValue(aimed); }

    private static void look(Minecraft client) {
        Ghost best = null;
        double most = 0;
        if (client.player != null)
            for (Ghost g : GHOSTS.values()) {
                if (g.phase != 0 || g.world != client.world) continue;
                double score = studio.osx2.necrocraft.ShadowExtraction.aim(client.player.getPositionEyes(1F), client.player.getLookVec(), g.x, g.y, g.z);
                if (score > most) {
                    most = score;
                    best = g;
                }
            }
        if (best != aimed) held = 0;
        aimed = best;
    }

    /** Holding the boost key for two seconds makes one try; letting go early starts the count again. */
    @SubscribeEvent
    public static void tick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        // A paused game must not use up the minute.
        if (client.isGamePaused())
            for (Ghost g : GHOSTS.values()) {
                g.born += 50;
                g.phaseStart += 50;
            }
        look(client);
        boolean free = waiting() && client.currentScreen == null && client.player != null;
        if (free && !BestiaryClient.BOOST.isKeyDown()) {
            SmoothLines.show("necrocraft.shadow.aim", net.minecraft.client.resources.I18n.format("necrocraft.shadow.aim",
                    net.minecraft.client.resources.I18n.format(name(aimed)), aimed.tries,
                    BestiaryClient.BOOST.getDisplayName()));
        }
        if (!free || !BestiaryClient.BOOST.isKeyDown()) {
            held = 0;
            if (!BestiaryClient.BOOST.isKeyDown()) spent = false;
            return;
        }
        if (spent) return;
        if (++held >= HOLD_TICKS) {
            spent = true;
            held = 0;
            studio.osx2.necrocraft.BestiaryProgressNetwork.requestBoost();
        } else {
            SmoothLines.show("necrocraft.shadow.hold", net.minecraft.client.resources.I18n.format("necrocraft.shadow.hold", held * 100 / HOLD_TICKS,
                    BestiaryClient.BOOST.getDisplayName()));
        }
    }

    private static String name(Ghost g) {
        // A named shadow is called by its own name, not by the creature whose body it borrows.
        if (g.mob.contains("shadow_")) return "necrocraft.bestiary.mob." + g.mob.substring(g.mob.indexOf("shadow_"));
        return g.body == null ? "necrocraft.shadow.queen_name" : "entity." + EntityList.getEntityString(g.body) + ".name";
    }

    /** The dead creature itself, lying on its side where it fell. */
    private static void drawCorpse(Minecraft client, Ghost g, Vec3d eye, double phaseAge, float partial) {
        Entity body = g.body;
        if (body == null) return;
        Render<Entity> renderer = client.getRenderManager().getEntityRenderObject(body);
        if (renderer == null) return;
        pose(body, g, g.yaw, 0);
        int light = client.world.getCombinedLight(new net.minecraft.util.math.BlockPos(g.x, g.y + .5, g.z), 0);
        GlStateManager.enableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >> 16);
        float alpha = g.phase == 2 ? (float) Math.max(0, 1 - phaseAge) : 1;
        GlStateManager.color(.75F, .75F, .8F, alpha);
        GlStateManager.pushMatrix();
        GlStateManager.translate(g.x - eye.x, g.y - eye.y + body.width * .3, g.z - eye.z);
        GlStateManager.rotate(-g.yaw, 0, 1, 0);
        GlStateManager.rotate(90, 0, 0, 1);
        GlStateManager.rotate(g.yaw, 0, 1, 0);
        renderer.doRender(body, 0, 0, 0, g.yaw, partial);
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
    }

    private static void pose(Entity body, Ghost g, float yaw, int ticks) {
        body.setLocationAndAngles(g.x, g.y, g.z, yaw, 0);
        body.ticksExisted = ticks;
        if (body instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) body;
            living.renderYawOffset = living.prevRenderYawOffset = living.rotationYawHead = living.prevRotationYawHead = yaw;
        }
    }

    private static long lastSpark;

    /** Wisps: a spiral of motes drawn up into the silhouette, a stream into the player on success, soot on failure. */
    private static void sparks(Minecraft client, Ghost g, Vec3d eye, double age, double phaseAge) {
        World world = client.world;
        java.util.Random random = world.rand;
        double lift = .7 * Math.min(1, age / 1.5);
        if (g.phase == 0) {
            // Only a few motes, more for the shadow looked at; several corpses may lie at once.
            int count = g == aimed ? 4 : 1;
            for (int i = 0; i < count; i++) {
                double a = age * 4 + i * 6.283 / count, r = 1.3 - .5 * Math.min(1, age / 4) + random.nextDouble() * .2;
                world.spawnParticle(net.minecraft.util.EnumParticleTypes.PORTAL, g.x + Math.cos(a) * r, g.y + .1, g.z + Math.sin(a) * r,
                        -Math.cos(a) * .6, .9 + lift, -Math.sin(a) * .6);
            }
            if (age > WAIT_MS / 1000.0 - 5 && random.nextInt(2) == 0)
                world.spawnParticle(net.minecraft.util.EnumParticleTypes.SMOKE_NORMAL, g.x + random.nextGaussian() * .3, g.y + 1 + random.nextDouble(),
                        g.z + random.nextGaussian() * .3, 0, .02, 0);
        } else if (g.phase == 1) {
            double f = Math.min(1, phaseAge / (SUCCESS_MS / 1000.0));
            for (int i = 0; i < 6; i++) {
                double px = g.x + (eye.x - g.x) * f, py = g.y + .8 + (eye.y - .6 - g.y - .8) * f, pz = g.z + (eye.z - g.z) * f;
                world.spawnParticle(net.minecraft.util.EnumParticleTypes.SPELL_WITCH, px + random.nextGaussian() * .25, py + random.nextGaussian() * .25,
                        pz + random.nextGaussian() * .25, 0, .02, 0);
            }
            if (phaseAge < .15)
                for (int i = 0; i < 18; i++)
                    world.spawnParticle(net.minecraft.util.EnumParticleTypes.END_ROD, g.x, g.y + .2, g.z,
                            Math.cos(i * .35) * .25, .08 + random.nextDouble() * .1, Math.sin(i * .35) * .25);
        } else if (phaseAge < .6) {
            for (int i = 0; i < 4; i++)
                world.spawnParticle(net.minecraft.util.EnumParticleTypes.SMOKE_LARGE, g.x + random.nextGaussian() * .4, g.y + .5 + random.nextDouble() * .5,
                        g.z + random.nextGaussian() * .4, 0, -.02, 0);
        }
    }

    private static void drawCircle(Minecraft client, Ghost g, Vec3d eye, double age, double phaseAge) {
        if (circle == null && !circleFailed) {
            circle = BlockbenchModel.load(CIRCLE_MODEL);
            circleFailed = circle == null;
        }
        if (circle == null) return;
        String name = g.phase == 1 ? "success" : g.phase == 2 ? "fail" : "spin";
        BlockbenchModel.Animation animation = circle.animation(name);
        double time = g.phase == 0 ? age : phaseAge;
        // The circle grows in over the first half second.
        float grow = g.phase == 0 ? (float) Math.min(1, age * 2) * (g == aimed ? 1 + .3F * held / HOLD_TICKS : .6F) : 1;
        client.getTextureManager().bindTexture(CIRCLE_TEXTURE);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        float pulse = .75F + .25F * (float) Math.sin(age * 5);
        GlStateManager.color(1, 1, 1, g == aimed || g.phase != 0 ? pulse : pulse * .5F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(g.x - eye.x, g.y - eye.y + .04, g.z - eye.z);
        GlStateManager.scale(1.5F * grow, 1.5F * grow, 1.5F * grow);
        circle.draw(animation, time);
        GlStateManager.popMatrix();
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
    }

    private static void drawBody(Minecraft client, Ghost g, Vec3d eye, double age, double phaseAge, float partial) {
        Entity body = g.body;
        if (body == null) return;
        Render<Entity> renderer = client.getRenderManager().getEntityRenderObject(body);
        if (renderer == null) return;
        double rise = Math.min(1, age / 1.5);
        rise = rise * rise * (3 - 2 * rise);
        // Trembles more and more as the window closes; slow sway and a breathing size.
        double flinch = Math.max(0, 1 - (Minecraft.getSystemTime() - g.flinch) / 700.0);
        double shake = g.phase == 0 ? Math.max(0, age - WAIT_MS / 1000.0 + 6) * .012 + flinch * .12 : 0;
        double px = g.x + Math.sin(age * 47) * shake, py = g.y + .7 * rise + .08 * Math.sin(age * 2.2), pz = g.z + Math.cos(age * 41) * shake;
        float scale = (float) ((.4 + .6 * rise) * (1 + .04 * Math.sin(age * 3.1)));
        float alpha = (float) (.35 + .3 * rise + (g.phase == 0 && age > WAIT_MS / 1000.0 - 5 ? .15 * Math.sin(age * 25) : 0));
        if (g.phase == 0 && g != aimed) alpha *= .6F;
        // The shadow stands over the corpse, a little higher, so that both are seen.
        if (g.corpse && g.phase == 0) py += .35 * rise;
        if (g.phase == 1) {
            double f = MathHelper.clamp(phaseAge / (SUCCESS_MS / 1000.0), 0, 1);
            f = f * f;
            px += (eye.x - px) * f;
            py += (eye.y - .6 - py) * f;
            pz += (eye.z - pz) * f;
            scale *= 1 - .85F * (float) f;
            alpha *= 1 - .6F * (float) f;
        } else if (g.phase == 2) {
            double f = MathHelper.clamp(phaseAge / (FAIL_MS / 1000.0), 0, 1);
            py -= .8 * f;
            scale *= 1 - (float) f;
            alpha *= 1 - (float) f;
        }
        pose(body, g, g.yaw, (int) (age * 20));
        GlStateManager.enableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 28, 28);
        GlStateManager.color(.32F, .18F, .55F, alpha);
        GlStateManager.pushMatrix();
        GlStateManager.translate(px - eye.x, py - eye.y, pz - eye.z);
        GlStateManager.scale(scale, scale, scale);
        // The silhouette slowly turns on the spot; on success it spins up as it is drawn in.
        float turn = g.yaw + (float) (age * 40 + (g.phase == 1 ? phaseAge * phaseAge * 900 : 0));
        if (body instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) body;
            living.renderYawOffset = living.prevRenderYawOffset = living.rotationYawHead = living.prevRotationYawHead = turn;
        }
        renderer.doRender(body, 0, 0, 0, turn, partial);
        GlStateManager.popMatrix();
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        GHOSTS.values().removeIf(g -> event.getWorld() == g.world);
    }
}
