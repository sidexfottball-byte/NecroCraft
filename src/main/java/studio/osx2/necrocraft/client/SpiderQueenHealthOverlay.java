package studio.osx2.necrocraft.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.QueenVariant;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SpiderQueenHealthOverlay extends Gui {
    private static final SpiderQueenHealthOverlay OVERLAY = new SpiderQueenHealthOverlay();
    private static final ResourceLocation ART = new ResourceLocation(NecroCraft.ID,"textures/gui/queen_health.png");
    private static final int[][] COLORS = {
            {0xffea7774,0xffaa294b,0xfff1af95,0xffffd7c0}, {0xffc5e97e,0xff548e42,0xffdbe9a2,0xffe8f7c8},
            {0xffce96fb,0xff7734b4,0xffe4b7ff,0xfff0d9ff}, {0xffdaeaf9,0xff5678a0,0xffabcde5,0xffebf5ff}};
    private static final QueenVariant[] VARIANTS = QueenVariant.values();
    private final Map<UUID,QueenBarMotion> motion=new HashMap<>();
    private World world;
    private SpiderQueenHealthOverlay() {}

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.BossInfo event) {
        ITextComponent title=event.getBossInfo().getName();
        if (!(title instanceof TextComponentTranslation)) return;
        String key=((TextComponentTranslation)title).getKey();
        int row=0;
        while(row<VARIANTS.length && !VARIANTS[row].nameKey().equals(key)) row++;
        int width=Math.min(240,event.getResolution().getScaledWidth()-12);
        if(row==VARIANTS.length || width<80) return;
        event.setCanceled(true);
        event.setIncrement(Math.max(29,event.getIncrement()));
        float health=MathHelper.clamp(event.getBossInfo().getPercent(),0,1);
        OVERLAY.drawBar(event.getBossInfo().getUniqueId(),row,title.getUnformattedText(),
                (event.getResolution().getScaledWidth()-width)/2,event.getY()-6,width,health);
    }

    private void drawBar(UUID id,int row,String title,int x,int y,int width,float health) {
        Minecraft mc=Minecraft.getMinecraft();
        if (world!=mc.world) { world=mc.world; motion.clear(); }
        double now=System.nanoTime()*1e-9;
        motion.values().removeIf(m -> now-m.last()>4);
        QueenBarMotion bar=motion.computeIfAbsent(id,k -> new QueenBarMotion(health,now));
        bar.update(health,now);
        int[] palette=COLORS[row];
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1,1,1,1);
        mc.getTextureManager().bindTexture(ART);
        part(x,y,0,row,22,22);
        part(x+22,y,22,row,196,width-44);
        part(x+width-22,y,218,row,22,22);
        float left=x+22, span=width-44;
        GlStateManager.disableTexture2D();
        GlStateManager.shadeModel(7425); // GL_SMOOTH
        try {
            if(bar.trail()-bar.fill()>.0001) gradient(left,y+14,left+(float)bar.trail()*span,y+19,palette[2],palette[1]);
            gradient(left,y+14,left+(float)bar.fill()*span,y+19,palette[0],palette[1]);
        } finally {
            GlStateManager.shadeModel(7424); // GL_FLAT
            GlStateManager.enableTexture2D();
        }
        FontRenderer font=mc.fontRenderer;
        String percent=MathHelper.ceil(health*100)+"%";
        int px=x+width-23-font.getStringWidth(percent);
        int available=Math.max(0,px-x-28);
        String label=font.getStringWidth(title)>available?font.trimStringToWidth(title,Math.max(0,available-font.getStringWidth("…")))+"…":title;
        font.drawStringWithShadow(label,x+23,y+3,palette[3]);
        font.drawStringWithShadow(percent,px,y+3,0xfff7ead9);
        GlStateManager.color(1,1,1,1);
    }
    private static void part(int x,int y,int u,int row,int sourceWidth,int width) {
        drawScaledCustomSizeModalRect(x,y,u,row*32,sourceWidth,24,width,24,256,128);
    }
    private static void gradient(float x,float y,float r,float b,int top,int bottom) {
        if (r<=x) return;
        Tessellator t=Tessellator.getInstance(); BufferBuilder buf=t.getBuffer();
        buf.begin(7,DefaultVertexFormats.POSITION_COLOR);
        vertex(buf,r,y,top); vertex(buf,x,y,top); vertex(buf,x,b,bottom); vertex(buf,r,b,bottom);
        t.draw();
    }
    private static void vertex(BufferBuilder b,float x,float y,int c) {
        b.pos(x,y,0).color(c>>16&255,c>>8&255,c&255,c>>>24).endVertex();
    }
}
