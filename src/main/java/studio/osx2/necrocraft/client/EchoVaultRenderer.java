package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityEchoVault;
import studio.osx2.necrocraft.FinalSelection;
import studio.osx2.necrocraft.EquivalentExchange;
import net.minecraft.client.Minecraft;
import static studio.osx2.necrocraft.EchoVaultSequence.*;

final class EchoVaultRenderer extends Render<EntityEchoVault> {
    private static final double TAU=Math.PI*2;
    private static final int GOLD=0xffd891, SILVER=0xcde7ff, VIOLET=0xbb87fe, TEAL=0xa6f5ec;
    EchoVaultRenderer(RenderManager manager) { super(manager); }
    @Override protected ResourceLocation getEntityTexture(EntityEchoVault entity) { return null; }
    @Override public void doRender(EntityEchoVault e,double x,double y,double z,float yaw,float partial) {
        int role=e.role(); double age=e.ticksExisted+partial, fade=ease(age/22), pulse=e.pulse(partial);
        boolean altar=role==EquivalentExchange.ALTAR;
        boolean trial=role>=FinalSelection.START && role!=EntityEchoVault.TRIAL_EXIT,
                portal=role==ENTRY || role==EXIT || role==EntityEchoVault.TRIAL_EXIT, lit=portal || lit(e.step(),role);
        double emphasis=trial?e.emphasis(partial):0;
        int color=role==SUN?GOLD:role==MOON?SILVER:role==STAR?VIOLET:role==EXIT || role==EntityEchoVault.TRIAL_EXIT?TEAL:VIOLET;
        if (trial) color=GOLD;
        double strength=portal?1:.49+.51*e.illumination(partial);
        GlStateManager.pushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
        try {
            GlStateManager.translate(x,y,z);
            GL11.glDisable(GL11.GL_TEXTURE_2D); GL11.glDisable(GL11.GL_LIGHTING); GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE); GL11.glEnable(GL11.GL_BLEND); GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA); GL11.glDepthMask(false);
            Tessellator tess=Tessellator.getInstance(); BufferBuilder b=tess.getBuffer();
            GlStateManager.pushMatrix();
            GlStateManager.translate(0,.026,0); GlStateManager.rotate(90,1,0,0);
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            ring(b,0,0,.62,.62,0,TAU,.026,color,fade*.66);
            ring(b,0,0,.53,.53,age*.02,TAU*.65,.012,color,fade*.45);
            if(altar && e.exchangeUsed() && pulse>0) {
                double r=.62+1.35*(1-pulse);
                ring(b,0,0,r,r,0,TAU,.035,GOLD,fade*pulse*ease((1-pulse)*9));
            }
            if(trial) ring(b,0,0,.70+.11*Math.sin(age*.07),.70+.11*Math.sin(age*.07),-age*.023,TAU*.85,.025,GOLD,fade*emphasis*.72);
            tess.draw(); GlStateManager.popMatrix();
            if(role==FinalSelection.START) shadows(e,tess,b,partial);
            GlStateManager.rotate(180-EnumFacing.getHorizontal(e.facing()).getHorizontalAngle(),0,1,0);
            GlStateManager.translate(0,portal?1.23:1.37+.08*Math.sin(age*.09),0);
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            if(portal) {
                double unfold=.72+.28*fade;
                ring(b,0,0,.59*unfold,1.10*unfold,0,TAU,.028,color,fade*.90);
                ring(b,0,0,.51*unfold,.98*unfold,age*.025,TAU*.78,.021,SILVER,fade*.74);
                ring(b,0,0,.44*unfold,.91*unfold,-age*.034,TAU*.69,.017,color,fade*.70);
                for(int i=0;i<17;i++) {
                    double a=age*(.024+i%3*.006)+i*2.399963, f=.12+(i%6)*.052;
                    spark(b,f*Math.cos(a),f*1.9*Math.sin(a),.024+(i%3)*.01,i%3==0?SILVER:color,fade*(.44+.32*Math.cos(a)));
                }
            } else if(altar) {
                double p=fade*(.23+.77*emphasis), swing=.045*Math.sin(age*.086);
                ring(b,0,.02,.59,.64,age*.018,TAU*.83,.023,GOLD,p*.63);
                ring(b,0,.02,.49,.54,-age*.029,TAU*.70,.016,SILVER,p*.55);
                line(b,-.38,swing,.38,-swing,.023,GOLD,p);
                line(b,0,-.40,0,.33,.025,GOLD,p);
                line(b,-.15,-.38,.15,-.38,.025,GOLD,p);
                spark(b,0,.32,.091,SILVER,p);
                for(int side:new int[]{-1,1}) {
                    double ax=side*.29,ay=-side*swing;
                    line(b,ax,ay,ax-.10,ay-.21,.012,GOLD,p);
                    line(b,ax,ay,ax+.10,ay-.21,.012,GOLD,p);
                    ring(b,ax,ay-.19,.12,.055,Math.PI,Math.PI,.022,GOLD,p);
                }
                for(int k=0;k<10;k++) {
                    double turn=age*.022+k*2.399963, lift=(age*.016+k*.1)%1;
                    spark(b,.50*Math.cos(turn),-.49+lift,.025,GOLD,p*Math.sin(Math.PI*lift));
                }
            } else if(trial) {
                double power=fade*(.22+.78*emphasis), breath=1+.065*Math.sin(age*.12);
                ring(b,0,0,.43*breath,.51*breath,age*.019,TAU*.88,.025,color,power);
                int marks=role==FinalSelection.START?1:role-FinalSelection.FIRST+1;
                for(int k=0;k<marks;k++) spark(b,(k-(marks-1)*.5)*.17,.36+.04*Math.sin(age*.13+k),.068,color,power);
                double[] shape={0,-.27,-.16,-.15,-.19,.01,-.11,.18,-.06,.07,.04,.24,.08,.06,.17,.12,.20,-.08,.13,-.20,0,-.27};
                for(int i=0;i<shape.length-2;i+=2) line(b,shape[i]*breath,shape[i+1]*breath,shape[i+2]*breath,shape[i+3]*breath,.024,color,power);
                for(int i=0;i<8;i++) {
                    double t=(age*.014+i*.125)%1;
                    spark(b,.29*Math.sin(t*TAU+i*2.4),-.25+.79*t,.018+(i%3)*.005,GOLD,power*Math.sin(t*Math.PI));
                }
            } else {
                ring(b,0,0,.46,.51,0,TAU,.016,color,fade*strength);
                ring(b,0,0,.51,.56,-age*.024,TAU*.76,.010,color,fade*.48);
                if(role==SUN) {
                    ring(b,0,0,.16,.16,0,TAU,.025,color,fade*strength);
                    for(int i=0;i<8;i++) { double a=i*TAU/8; line(b,.23*Math.cos(a),.23*Math.sin(a),.34*Math.cos(a),.34*Math.sin(a),.018,color,fade); }
                } else if(role==MOON) {
                    ring(b,0,0,.25,.25,Math.PI*.34,Math.PI*1.32,.025,color,fade);
                    ring(b,.099,0,.207,.22,Math.PI*.57,Math.PI*.86,.024,color,fade);
                } else {
                    double[] coords={0,.34,.078,.095,.29,0,.078,-.095,0,-.34,-.078,-.095,-.29,0,-.078,.095,0,.34};
                    for(int i=0;i<coords.length-2;i+=2) line(b,coords[i],coords[i+1],coords[i+2],coords[i+3],.021,color,fade);
                }
                if(lit && pulse>0) ring(b,0,0,.43+.28*(1-pulse),.48+.28*(1-pulse),0,TAU,.023,GOLD,fade*pulse*ease((1-pulse)*8));
            }
            tess.draw();
        } finally { GL11.glPopAttrib(); GlStateManager.popMatrix(); }
        net.minecraft.entity.Entity camera=Minecraft.getMinecraft().getRenderViewEntity();
        if(camera!=null && e.world.rayTraceBlocks(camera.getPositionEyes(partial),e.getPositionVector().addVector(0,1.45,0),false,true,false)==null)
            renderLivingLabel(e,e.getName(),x,y+.18,z,portal?10:7);
    }
    private static void shadows(EntityEchoVault e,Tessellator tess,BufferBuilder b,float partial) {
        double visible=e.shadow(partial);
        if(visible<.008) return;
        double age=e.trialAge(partial);
        EnumFacing f=EnumFacing.getHorizontal(e.facing()), r=f.rotateY();
        int red=0xff766e;
        for(int i=0;i<FinalSelection.HAZARDS;i++) {
            double side=FinalSelection.hallShadowSide(i,age), d=FinalSelection.hallShadowDepth(i)-FinalSelection.hallDepth(FinalSelection.START);
            GlStateManager.pushMatrix();
            GlStateManager.translate(side*r.getFrontOffsetX()+d*f.getFrontOffsetX(),.036,side*r.getFrontOffsetZ()+d*f.getFrontOffsetZ());
            GlStateManager.rotate(90,1,0,0);
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            double radius=FinalSelection.SHADOW_RADIUS;
            ring(b,0,0,radius,radius,0,TAU,.033,red,visible*.88);
            ring(b,0,0,radius*.78,radius*.78,age*.075,TAU*.72,.018,red,visible*.54);
            line(b,-.25,-.25,.25,.25,.038,red,visible*.86);
            line(b,-.25,.25,.25,-.25,.038,red,visible*.86);
            tess.draw(); GlStateManager.popMatrix();
        }
    }
    private static void ring(BufferBuilder b,double x,double y,double rx,double ry,double from,double extent,double w,int c,double a) {
        for(int i=0;i<42;i++) {
            double p=from+extent*i/42,q=from+extent*(i+1)/42;
            line(b,x+rx*Math.cos(p),y+ry*Math.sin(p),x+rx*Math.cos(q),y+ry*Math.sin(q),w,c,a);
        }
    }
    private static void line(BufferBuilder b,double x,double y,double u,double v,double w,int c,double a) {
        double length=Math.hypot(u-x,v-y); if(length<.00001)return;
        double dx=(v-y)/length*w,dy=(x-u)/length*w;
        vertex(b,x+dx,y+dy,c,a);vertex(b,u+dx,v+dy,c,a);vertex(b,u-dx,v-dy,c,a);vertex(b,x-dx,y-dy,c,a);
    }
    private static void spark(BufferBuilder b,double x,double y,double size,int c,double a) {
        vertex(b,x,y+size,c,a);vertex(b,x+size*.62,y,c,a);vertex(b,x,y-size,c,a);vertex(b,x-size*.62,y,c,a);
    }
    private static void vertex(BufferBuilder b,double x,double y,int rgb,double alpha) {
        b.pos(x,y,0).color(rgb>>16&255,rgb>>8&255,rgb&255,(int)(255*Math.max(0,Math.min(1,alpha)))).endVertex();
    }
}
