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
        TextComponentTranslation name=(TextComponentTranslation)title;
        String key=name.getKey();
        Object[] args=name.getFormatArgs();
        String stage=args.length==1?String.valueOf(args[0]):"";
        int phase="3".equals(stage)?3:"2".equals(stage)?2:"1".equals(stage)?1:0;
        int row=0;
        while(row<VARIANTS.length && !VARIANTS[row].nameKey().equals(key)) row++;
        int width=Math.min(260,event.getResolution().getScaledWidth()-12);
        if(row==VARIANTS.length || width<104) return;
        event.setCanceled(true);
        event.setIncrement(Math.max(36,event.getIncrement()));
        float health=MathHelper.clamp(event.getBossInfo().getPercent(),0,1);
        OVERLAY.drawBar(event.getBossInfo().getUniqueId(),row,phase,title.getUnformattedText(),
                (event.getResolution().getScaledWidth()-width)/2,event.getY()-6,width,health);
    }

    private void drawBar(UUID id,int row,int phase,String title,int x,int y,int width,float health) {
        Minecraft mc=Minecraft.getMinecraft();
        if (world!=mc.world) { world=mc.world; motion.clear(); }
        double now=System.nanoTime()*1e-9;
        motion.values().removeIf(m -> now-m.last()>4);
        QueenBarMotion bar=motion.computeIfAbsent(id,k -> new QueenBarMotion(health,now));
        bar.update(health,now);
        bar.phase(phase,now);
        int[] palette=COLORS[row];
        double entrance=bar.entrance(now), impact=bar.impact(now), phaseGlow=bar.phaseGlow(now), age=bar.age(now);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0,-4*(1-entrance),0);
        try {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1,1,1,1);
        mc.getTextureManager().bindTexture(ART);
        part(x,y,0,row,38,38);
        part(x+38,y,38,row,196,width-64);
        part(x+width-26,y,234,row,26,26);
        float left=x+38, span=width-64, end=left+(float)bar.fill()*span;
        GlStateManager.disableTexture2D();
        GlStateManager.shadeModel(7425); // GL_SMOOTH
        try {
            if(bar.trail()-bar.fill()>.0001) gradient(end,y+18,left+(float)bar.trail()*span,y+24,palette[2],palette[1]);
            gradient(left,y+18,end,y+24,palette[0],palette[1]);
            if (end>left) {
                float light=.085F+(float)(QueenBarMotion.smooth((.30-health)/.17)*(.06+.055*Math.sin(age*7)));
                gradient(left,y+18,end,y+20,alpha(0xfffff1db,light),alpha(palette[0],0));
                double cycle=(age*(row==0?.55:row==1?.27:row==2?.46:.34))%1;
                if(row==2) cycle=1-cycle;
                for(int i=0;i<8;i++) {
                    double t=(cycle+i*.139)%1;
                    float a=left+(float)t*span, b=Math.min(end,a+(row==3?2.8F:1.15F));
                    int sparkle=alpha(palette[3],.58*Math.sin(t*Math.PI)*(.45+.55*Math.pow(Math.sin(age*(2+i*.09)+i),2)));
                    float py=y+19+(float)(1.3+1.2*Math.sin(age*(row==1?2.2:3.5)+i));
                    gradient(a,py,b,py+1,sparkle,alpha(sparkle,.25));
                }
                gradient(Math.max(left,end-1.3F),y+18,end,y+24,alpha(0xffffefdb,.85),alpha(palette[2],.53));
                gradient(Math.max(left,end-17),y+18,end,y+24,alpha(0xffffefd3,impact*.58+phaseGlow*.28),alpha(palette[0],impact*.19));
            }
            double beacon=Math.min(.85,phaseGlow*.66+impact*.19+.11+.085*Math.sin(age*3+row));
            float gem=x+18;
            gradient(gem-5,y+13,gem+5,y+17,alpha(palette[2],0),alpha(palette[2],beacon*.55));
            if (phase>0 && width>=152) for(int i=1;i<=3;i++) {
                float ax=x+width-79+(i-1)*8;
                int rim=alpha(palette[2],i==phase?.78+phaseGlow*.22:.31);
                diamond(ax,y+10.5F,2,2.8F,rim);
                if(i==phase) diamond(ax,y+10.5F,1,1.6F,palette[3]);
            }
        } finally {
            GlStateManager.shadeModel(7424); // GL_FLAT
            GlStateManager.enableTexture2D();
        }
        FontRenderer font=SmoothFont.get();
        String percent=MathHelper.ceil(health*100)+"%";
        int px=x+width-28-font.getStringWidth(percent);
        int labelEnd=phase>0 && width>=152?x+width-84:px-4;
        int available=Math.max(0,labelEnd-x-39);
        String label=font.getStringWidth(title)>available?font.trimStringToWidth(title,Math.max(0,available-font.getStringWidth("…")))+"…":title;
        if(available>=font.getStringWidth("…")) font.drawStringWithShadow(label,x+39,y+7,palette[3]);
        font.drawStringWithShadow(percent,px,y+7,0xfff7ead9);
        } finally {
            GlStateManager.color(1,1,1,1);
            GlStateManager.popMatrix();
        }
    }
    private static void part(int x,int y,int u,int row,int sourceWidth,int width) {
        drawScaledCustomSizeModalRect(x,y,u*2,row*72,sourceWidth*2,64,width,32,528,288);
    }
    private static int alpha(int c,double a) { return ((int)(255*Math.max(0,Math.min(1,a)))<<24)|(c&0xffffff); }
    private static void diamond(float x,float y,float w,float h,int color) {
        Tessellator t=Tessellator.getInstance(); BufferBuilder b=t.getBuffer();
        b.begin(7,DefaultVertexFormats.POSITION_COLOR);
        vertex(b,x+w,y,color); vertex(b,x,y-h,color); vertex(b,x-w,y,color); vertex(b,x,y+h,color);
        t.draw();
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
