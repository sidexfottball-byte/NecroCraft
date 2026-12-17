package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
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
    private static boolean sounded;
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
                sounded=false;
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
        GlassMotion.Pose pose=GlassMotion.popup(age,DURATION-age,0,8,0,8);
        float alpha=pose.alpha;
        if (!pose.visible()) return;
        FontRenderer font=SmoothFont.get();
        ScaledResolution screen=event.getResolution();
        int w=screen.getScaledWidth();
        int width=MathHelper.ceil(Math.min(Math.min(224,w-20),Math.max(148,
                Math.max(GlassNotice.width(font,title,1.30F)+39,GlassNotice.width(font,hint,1.10F)+22))));
        if (width<98) return;
        java.util.List<String> heads=font.listFormattedStringToWidth("§l"+title,(int)((width-38)/1.30F));
        java.util.List<String> lines=font.listFormattedStringToWidth(hint,(int)((width-22)/1.10F));
        int h=34+Math.max(0,heads.size()-1)*14+lines.size()*12;
        int left=(w-width)/2;
        int top=SystemNotice.reserveTop(mc,screen,left,width), limit=screen.getScaledHeight()-h-43;
        top+=Math.min(pose.dy,Math.max(0,limit-top));
        top=SystemNotice.avoidGlass(left,width,top,h,limit);
        if(!sounded&&mc.currentScreen==null&&!mc.gameSettings.hideGUI) {sounded=true; NoticeAudioClient.popup();}
        GlassNotice.popup(left,top,width,h,accent,pose);
        GlassNotice.glyph("stage",left+20,top+19,accent,alpha);
        int row=top+10;
        for(String line:heads){
            GlassNotice.label(font,line,left+34,row,1.30F,0xfff7eb,alpha);
            row+=14;
        }
        row+=3;
        for(String line:lines){
            GlassNotice.label(font,line,left+11,row,1.10F,0xf5eddf,alpha);
            row+=12;
        }
        Gui.drawRect(left+12,top+h-5,left+12+Math.round((width-24)*(1-age/DURATION)),top+h-4,
                GlassNotice.ink(accent,alpha*.50F));
    }

}
