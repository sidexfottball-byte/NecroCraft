package studio.osx2.necrocraft.client;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityMirrorTrial;
import static studio.osx2.necrocraft.MirrorSequence.*;

final class MirrorTrialRenderer extends Render<EntityMirrorTrial> {
    private static final ResourceLocation STEVE=new ResourceLocation("textures/entity/steve.png");
    private static final int VIOLET=0xbb82f2, SILVER=0xc7e3ff, GOLD=0xffd795, RED=0xff666c;
    private final ModelPlayer model=new ModelPlayer(0,false);
    MirrorTrialRenderer(RenderManager manager) { super(manager); }
    @Override protected ResourceLocation getEntityTexture(EntityMirrorTrial e) {
        Entity p=e.participant(); return p instanceof AbstractClientPlayer ? ((AbstractClientPlayer)p).getLocationSkin() : STEVE;
    }
    @Override public void doRender(EntityMirrorTrial e,double x,double y,double z,float yaw,float partial) {
        int stage=e.stage(); double t=e.age(partial), total=e.ticksExisted+partial;
        double opacity=stage==FINISH ? 1-ease(t/OUTRO) : ease(total/16);
        double warn=stage==WARN ? ease(t/WINDUP) : stage==IMPACT ? 1-ease(t/AFTER) : 0;
        double cue=signal(stage,t);
        double body=stage==IDLE ? .36 : .36+.64*ease(e.awake(partial)/INTRO);
        GlStateManager.pushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_CURRENT_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_COLOR_BUFFER_BIT);
        try {
            GlStateManager.translate(x,y,z);
            GL11.glDisable(GL11.GL_LIGHTING); GL11.glDisable(GL11.GL_CULL_FACE); GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND); GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA); GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            Tessellator tess=Tessellator.getInstance(); BufferBuilder b=tess.getBuffer();
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            double sx=e.front().getFrontOffsetZ(), sz=-e.front().getFrontOffsetX();
            for (int i=0;i<48;i++) {
                double a=i*Math.PI/24, next=a+Math.PI/24;
                double spin=.67+.22*Math.cos(a*3-total*.078);
                frame(b,sx,sz,a,next,.89,1.33,.028,SILVER,opacity*spin);
                frame(b,sx,sz,a,next,.98,1.45,.013,VIOLET,opacity*.76);
            }
            ring(b,0,.031,0,.97,.032,VIOLET,.78*opacity,1,total*.012);
            ring(b,0,.035,0,1.18,.015,SILVER,.37*opacity,1,-total*.008);
            if (stage!=IDLE && stage!=FINISH) {
                Vec3d bait=e.mark(0).subtract(e.getPositionVector());
                double show=ease(e.awake(partial)/10);
                ring(b,bait.x,.046,bait.z,.77,.07,SILVER,opacity*.87*show*(1-cue),1,0);
                ring(b,bait.x,.049,bait.z,.77,.07,RED,opacity*cue*(.60+.38*warn),1,0);
                ring(b,bait.x,.056,bait.z,.59,.022,RED,opacity*cue,stage==WARN ? t/WINDUP : 1,-Math.PI/2);
                if (stage==WARN || stage==IMPACT) {
                    Vec3d pad=e.mark(e.activePad()).subtract(e.getPositionVector());
                    ring(b,pad.x,.056,pad.z,.77,.078,GOLD,opacity*cue*(.74+.23*Math.sin(total*.28)),1,0);
                    ring(b,pad.x,.058,pad.z,.64,.029,GOLD,opacity*cue,1,total*.028);
                    double dx=(pad.x-bait.x)/1.9, dz=(pad.z-bait.z)/1.9;
                    for(int i=0;i<3;i++) {
                        double f=.40+.30*i, ax=bait.x+dx*f, az=bait.z+dz*f;
                        stroke(b,ax-dx*.11-dz*.12,az-dz*.11+dx*.12,ax+dx*.11,az+dz*.11,.061,.018,GOLD,opacity*cue);
                        stroke(b,ax-dx*.11+dz*.12,az-dz*.11-dx*.12,ax+dx*.11,az+dz*.11,.061,.018,GOLD,opacity*cue);
                    }
                }
            }
            for(int i=0;i<3;i++) {
                double angle=total*.027+i*Math.PI*2/3;
                double gx=Math.cos(angle)*.94,gz=Math.sin(angle)*.94;
                double py=2.23+.12*Math.sin(total*.095+i);
                shard(b,gx,py,gz,.12,.26,i<e.facets()?GOLD:VIOLET,.8*opacity);
            }
            if (e.successVisual() && (stage==IMPACT || stage==FINISH)) {
                double q=fragmentAge(stage,t,e.facets()==FACETS);
                double flash=ease((stage==FINISH ? AFTER+t : t)/3);
                for(int i=0;i<16;i++) {
                    double a=i*2.399963, d=.43+q*(.5+i%4*.24);
                    shard(b,Math.cos(a)*d,.75+i%5*.26+q*.42,Math.sin(a)*d,.05,.13,i%2==0?GOLD:SILVER,opacity*flash*(1-q));
                }
            }
            tess.draw();
            GL11.glEnable(GL11.GL_TEXTURE_2D); bindEntityTexture(e);
            GlStateManager.translate(0,1.51+.09*Math.sin(total*.13),0);
            GlStateManager.rotate(180-e.front().getHorizontalAngle(),0,1,0);
            GlStateManager.scale(-(.78+.22*body),-body,.78+.22*body);
            GL11.glDepthMask(true);
            GL11.glColor4d(.47+.38*warn,.43-.16*warn,.94,opacity*(stage==IDLE?.50:.79));
            double swing=stage==WARN ? sweep(t-WINDUP) : stage==IMPACT ? sweep(t) : 0;
            model.setRotationAngles(0,0,(float)total,0,0,.0625F,e);
            model.bipedRightArm.rotateAngleX=(float)(-.24-swing*1.47);
            model.bipedRightArm.rotateAngleZ=(float)(.10+swing*.50);
            model.bipedRightArmwear.rotateAngleX=model.bipedRightArm.rotateAngleX;
            model.bipedRightArmwear.rotateAngleZ=model.bipedRightArm.rotateAngleZ;
            model.bipedHead.render(.0625F); model.bipedBody.render(.0625F);
            model.bipedLeftArm.render(.0625F); model.bipedRightArm.render(.0625F);
            model.bipedLeftLeg.render(.0625F); model.bipedRightLeg.render(.0625F);
        } finally { GL11.glPopAttrib(); GlStateManager.popMatrix(); }
    }
    private static void stroke(BufferBuilder b,double x,double z,double u,double v,double y,double w,int c,double a) {
        double l=Math.hypot(u-x,v-z); if(l<.0001)return;
        double dx=(v-z)/l*w,dz=(x-u)/l*w;
        vertex(b,x+dx,y,z+dz,c,a);vertex(b,u+dx,y,v+dz,c,a);vertex(b,u-dx,y,v-dz,c,a);vertex(b,x-dx,y,z-dz,c,a);
    }
    private static void frame(BufferBuilder b,double sx,double sz,double a,double q,double r,double h,double w,int c,double alpha) {
        for (int i=0;i<4;i++) {
            double f=(i==0||i==3)?a:q, d=i<2?1+w:1-w;
            double horizontal=Math.cos(f)*r*d;
            vertex(b,sx*horizontal,1.48+Math.sin(f)*h*d,sz*horizontal,c,alpha);
        }
    }
    private static void ring(BufferBuilder b,double x,double y,double z,double r,double w,int c,double a,double length,double shift) {
        for(int i=0;i<48;i++) {
            double f=shift+i*Math.PI/24, q=shift+Math.min(i+1,48*length)*Math.PI/24;
            if(q<=f) break;
            stroke(b,x+Math.cos(f)*r,z+Math.sin(f)*r,x+Math.cos(q)*r,z+Math.sin(q)*r,y,w,c,a);
        }
    }
    private static void shard(BufferBuilder b,double x,double y,double z,double w,double h,int c,double a) {
        for(int i=0;i<4;i++) {
            double p=i*Math.PI/2,q=(i+1)*Math.PI/2;
            vertex(b,x,y+h,z,c,a); vertex(b,x+w*Math.cos(p),y,z+w*Math.sin(p),c,a*.75);
            vertex(b,x,y-h,z,c,a*.50); vertex(b,x+w*Math.cos(q),y,z+w*Math.sin(q),c,a*.90);
        }
    }
    private static void vertex(BufferBuilder b,double x,double y,double z,int c,double alpha) {
        b.pos(x,y,z).color(c>>16&255,c>>8&255,c&255,(int)(255*Math.max(0,Math.min(1,alpha)))).endVertex();
    }
}
