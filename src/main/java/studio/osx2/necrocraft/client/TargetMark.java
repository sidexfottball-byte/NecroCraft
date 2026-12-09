package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SquadCombat;

/** The key that points the army at an enemy, and the red sign over the one it points at. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class TargetMark {
    static final KeyBinding KEY = new KeyBinding("key.necrocraft.mark", Keyboard.KEY_Y, "key.categories.necrocraft");

    private TargetMark() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !KEY.isPressed()) return;
        while (KEY.isPressed()) { /* One press is one order. */ }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.player == null || mc.world == null || !mc.player.isEntityAlive()) return;
        Entity aimed = aimed(mc);
        SquadCombat.request(aimed == null ? -1 : aimed.getEntityId());
    }

    /** The creature under the crosshair, much further than the arm reaches. */
    private static Entity aimed(Minecraft mc) {
        Vec3d eyes = mc.player.getPositionEyes(1F);
        Vec3d end = eyes.add(mc.player.getLookVec().scale(SquadCombat.MARK_RANGE));
        RayTraceResult wall = mc.world.rayTraceBlocks(eyes, end, false, true, false);
        if (wall != null) end = wall.hitVec;
        Entity best = null;
        double nearest = Double.MAX_VALUE;
        for (Entity entity : mc.world.getEntitiesWithinAABBExcludingEntity(mc.player,
                mc.player.getEntityBoundingBox().grow(SquadCombat.MARK_RANGE))) {
            if (!(entity instanceof EntityLivingBase) || !entity.isEntityAlive()) continue;
            RayTraceResult hit = entity.getEntityBoundingBox().grow(.35).calculateIntercept(eyes, end);
            if (hit == null) continue;
            double far = eyes.squareDistanceTo(hit.hitVec);
            if (far < nearest) {
                nearest = far;
                best = entity;
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void left(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        SquadCombat.shownMark = -1;
    }

    @SubscribeEvent
    public static void draw(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (SquadCombat.shownMark < 0 || mc.world == null || mc.gameSettings.hideGUI) return;
        Entity enemy = mc.world.getEntityByID(SquadCombat.shownMark);
        RenderManager manager = mc.getRenderManager();
        if (enemy == null || !enemy.isEntityAlive() || manager.options == null) return;
        float partial = event.getPartialTicks();
        double x = enemy.lastTickPosX + (enemy.posX - enemy.lastTickPosX) * partial - manager.viewerPosX;
        double y = enemy.lastTickPosY + (enemy.posY - enemy.lastTickPosY) * partial - manager.viewerPosY;
        double z = enemy.lastTickPosZ + (enemy.posZ - enemy.lastTickPosZ) * partial - manager.viewerPosZ;
        double bob = Math.sin((enemy.ticksExisted + partial) * .18) * .08;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + enemy.height + .75 + bob, z);
        GlStateManager.rotate(-manager.playerViewY, 0, 1, 0);
        GlStateManager.rotate((mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * manager.playerViewX, 1, 0, 0);
        // Grows with distance, so that it can still be found across a hall.
        float size = .085F * Math.max(1F, Math.min(2.5F, enemy.getDistance(mc.player) / 8F));
        GlStateManager.scale(-size, -size, size);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        mc.fontRenderer.drawStringWithShadow("\u25bc", -mc.fontRenderer.getStringWidth("\u25bc") / 2F, -4, 0xffff3b3b);
        GlStateManager.disableBlend();
        GlStateManager.enableDepth();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
        GlStateManager.disableLighting();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }
}
