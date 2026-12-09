package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import org.lwjgl.opengl.GL11;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class PuzzleNotice {
    private static final float DURATION=10.0F;
    private static String title, hint;
    private static int accent;
    private static long started;
    private static WorldClient scene,markerWorld;
    private static BlockPos marker;
    private static long markerUntil;
    private static long quakeStarted;
    private static WorldClient quakeWorld;

    private PuzzleNotice() {}

    public static void arenaQuake(INetHandler connection) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if (mc.getConnection() != connection || mc.world == null) return;
            quakeWorld = mc.world;
            quakeStarted = System.nanoTime();
        });
    }

    @SubscribeEvent public static void quakeCamera(EntityViewRenderEvent.CameraSetup event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.world != quakeWorld) return;
        double age = (System.nanoTime() - quakeStarted) * 1e-9;
        if (age >= 1.25) return;
        double fade = 1 - age / 1.25;
        event.setRoll(event.getRoll() + (float)(8 * fade * fade * Math.cos(age * 45)));
        event.setPitch(event.getPitch() + (float)(5 * fade * Math.sin(age * 63)));
        event.setYaw(event.getYaw() + (float)(3 * fade * Math.sin(age * 39)));
    }

    public static void receive(INetHandler connection,String puzzle,boolean plague) {
        Minecraft mc=Minecraft.getMinecraft();
        String key="necrocraft.puzzle."+puzzle;
        // The rules of a room are told once, in the System's own window.
        SystemNotice.receive(connection,plague?2:0,new TextComponentTranslation(key+".title"),
                new TextComponentTranslation(key+(I18n.hasKey(key+".hint")?".hint":".short")),true);
    }

    public static void arenaPower(INetHandler connection,BlockPos target) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()-> {
            if (mc.getConnection()!=connection || mc.world==null) return;
            boolean first=target!=null && (markerWorld!=mc.world || !target.equals(marker)
                    || System.nanoTime()>=markerUntil);
            marker=target;
            markerWorld=mc.world;
            markerUntil=System.nanoTime()+2_500_000_000L;
            if (first) {
                title=I18n.format("necrocraft.puzzle.arena_power.title");
                hint=I18n.format("necrocraft.puzzle.arena_power.short");
                accent=0xFFB756;
                scene=mc.world;
                started=System.nanoTime();
            }
        });
    }

    @SubscribeEvent public static void renderMarker(RenderWorldLastEvent event) {
        Minecraft mc=Minecraft.getMinecraft();
        if (marker==null || mc.world!=markerWorld || mc.player==null || System.nanoTime()>=markerUntil) return;
        RenderManager camera=mc.getRenderManager();
        double pulse=Math.sin((mc.world.getTotalWorldTime()+event.getPartialTicks())*.15);
        GlStateManager.pushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GlStateManager.translate(marker.getX()+.5-camera.viewerPosX,
                    marker.getY()+2.1+.19*pulse-camera.viewerPosY,marker.getZ()+.5-camera.viewerPosZ);
            GlStateManager.rotate(-camera.playerViewY,0,1,0);
            GlStateManager.rotate(camera.playerViewX,1,0,0);
            GlStateManager.scale(-.075F,-.075F,.075F);
            SmoothFont.get().drawString("!",-2,0,0xFFFFB756,true);
        } finally {
            GL11.glPopAttrib();
            GlStateManager.popMatrix();
        }
    }

    @SubscribeEvent public static void render(RenderGameOverlayEvent.Post event) {
        if (event.getType()!=RenderGameOverlayEvent.ElementType.ALL || title==null) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (mc.world!=scene) {title=null;scene=null;return;}
        float age=(System.nanoTime()-started)/1_000_000_000F;
        if (age>=DURATION) {title=null;scene=null;return;}
        float slide=ease(age/.42F);
        float alpha=slide*ease((DURATION-age)/.72F);
        if (alpha<.025F) return;
        FontRenderer font=SmoothFont.get();
        int width=Math.max(font.getStringWidth(title),font.getStringWidth(hint))+38;
        int left=(event.getResolution().getScaledWidth()-width)/2;
        int top=26-Math.round(18*(1-slide));
        float pulse=.80F+.20F*MathHelper.sin(age*5.7F);
        Gui.drawRect(left+3,top+3,left+width+3,top+42,color(.54F*alpha,0x080D0C));
        Gui.drawRect(left,top,left+width,top+39,color(.90F*alpha,0x121B1A));
        Gui.drawRect(left,top,left+width,top+1,color(.72F*alpha*pulse,accent));
        Gui.drawRect(left,top+1,left+2,top+39,color(alpha*pulse,accent));
        Gui.drawRect(left+12,top+35,left+12+Math.round((width-24)*(1-age/DURATION)),top+36,color(alpha*pulse,accent));
        font.drawString(title,left+16,top+7,color(alpha,accent),true);
        font.drawString(hint,left+16,top+21,color(alpha,0xE2E9DE),false);
    }

    private static float ease(float n) {
        float t=MathHelper.clamp(n,0,1);
        return t*t*(3-2*t);
    }

    private static int color(float alpha,int rgb) { return Math.round(alpha*255)<<24 | rgb; }
}
