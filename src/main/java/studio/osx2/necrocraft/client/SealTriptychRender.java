package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntitySealTriptych;

public final class SealTriptychRender extends RenderLiving<EntitySealTriptych> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("necrocraft","textures/entity/seal_triptych.png");
    public SealTriptychRender(RenderManager manager){super(manager,new Rig(),.62f);}
    public static void register(){net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(EntitySealTriptych.class,SealTriptychRender::new);}
    @Override protected ResourceLocation getEntityTexture(EntitySealTriptych e){return TEXTURE;}
    @Override protected void applyRotations(EntitySealTriptych e,float age,float yaw,float part){
        super.applyRotations(e,age,e.actionTick()>0?e.actionYaw():yaw,part);
    }
    private static float smooth(double t){float f=(float)Math.max(0,Math.min(1,t));return f*f*(3-2*f);}

    private static class Rig extends ModelBase {
        private final ModelRenderer spine=box(0,0,9,23,6), pillar=box(32,0,5,21,5), base=box(56,0,11,5,9),
            brow=box(0,35,13,4,8), cap=box(46,27,9,3,6), foot=box(75,26,6,5,8),
            leg=box(0,54,4,8,5), wing=box(22,51,7,25,5), rim=box(50,49,2,23,2),
            end=box(63,49,7,3,6), hinge=box(0,73,4,5,7), piston=box(24,87,7,3,3),
            lumen=box(56,64,5,8,2), core=box(75,69,7,11,4), rail=box(103,46,2,19,3),
            gold=box(96,0,1,1,1), dark=box(101,0,1,1,1), ember=box(106,0,1,1,1);
        Rig(){textureWidth=128;textureHeight=128;for(ModelRenderer part:new ModelRenderer[]{spine,pillar,base,brow,cap,foot,leg,wing,rim,end,hinge,piston,lumen,core,rail,gold,dark,ember})part.setTextureSize(128,128);}
        private ModelRenderer box(int u,int v,int x,int y,int z){
            ModelRenderer r=new ModelRenderer(this,u,v);r.setTextureSize(128,128);
            r.addBox(-x*.5f,-y*.5f,-z*.5f,x,y,z);return r;
        }
        private void draw(ModelRenderer r,double x,double y,double z){
            GlStateManager.pushMatrix();GlStateManager.translate(x,y,z);r.render(1);GlStateManager.popMatrix();
        }
        private void segment(ModelRenderer r,float x,float y,float endX,float endY,double z,float wide){
            float dx=endX-x,dy=endY-y;
            GlStateManager.pushMatrix();GlStateManager.translate((x+endX)*.5,(y+endY)*.5,z);
            GlStateManager.rotate((float)Math.toDegrees(Math.atan2(dy,dx)),0,0,1);
            GlStateManager.scale((float)Math.hypot(dx,dy)+.23f,wide,.24f);r.render(1);
            GlStateManager.popMatrix();
        }
        @Override public void render(Entity obj,float limb,float amt,float age,float yaw,float pitch,float unit){
            EntitySealTriptych e=(EntitySealTriptych)obj;
            float t=e.actionTick()==0?0:e.actionTick()+age-e.ticksExisted;
            boolean stripped=e.plateHealth(false)==0&&e.plateHealth(true)==0;
            double open=smooth((t-20)/5)-smooth((t-EntitySealTriptych.OPEN_UNTIL)/7);
            double wind=smooth((t-1)/14)-smooth((t-16)/4);
            GlStateManager.pushMatrix();GlStateManager.scale(unit,unit,unit);
            double breathe=(Math.sin(age*.11)*.27)+wind*1.25;
            for(int i:new int[]{-1,1}){
                double step=Math.sin(limb*.68+(i==1?Math.PI:0))*amt;
                draw(foot,i*4.4,21.5-Math.max(0,step)*1.62,step*2.7-.85);
                draw(leg,i*4.4,17.4-Math.max(0,step)*.76,step*1.10);
            }
            GlStateManager.translate(0,breathe+(stripped?.95:0),0);
            draw(spine,0,1,1.35);draw(base,0,12,1);draw(brow,0,-12.1,.55);draw(cap,0,-15.1,1.2);
            draw(pillar,-4.25,.25,-.6);draw(pillar,4.25,.25,-.6);
            draw(core,0,2.1,-1.7);draw(lumen,0,2.2,-4.2);
            for(int i:new int[]{1,-1}){
                boolean right=i<0;
                int hp=e.plateHealth(right), fall=e.falling(right);
                draw(rail,i*4.2,.95,3.8);draw(hinge,i*5.2,-5.7,1);draw(hinge,i*5.2,6.35,1);
                if(hp==0&&fall==0)continue;
                double travel=smooth((t-16)/4)-.74*smooth((t-20)/5)-.26*smooth((t-39)/7);
                double loaded=hp==0?0:travel*27.5-wind*.72+open*1.25;
                double drop=hp>0?0:Math.pow((18-fall)/18.0,2);
                for(double y:new double[]{-5.7,6.35})if(hp>0){
                    double length=1+Math.max(0,loaded)/7;GlStateManager.pushMatrix();
                    GlStateManager.translate(i*(5.2+Math.max(0,loaded)*.48),y,1.15);
                    GlStateManager.scale(length,1,1);piston.render(1);GlStateManager.popMatrix();
                }
                GlStateManager.pushMatrix();
                GlStateManager.translate(i*(8.55+loaded+drop*7.7),.1+drop*19.5,-.05-drop*3.1);
                GlStateManager.rotate((float)(i*(open*-25-drop*66)),0,0,1);
                GlStateManager.rotate((float)(i*(8+open*24+drop*37)),0,1,0);
                if(hp==0)GlStateManager.scale(1-drop*.75,1-drop*.75,1-drop*.75);
                draw(wing,0,0,0);draw(rim,-3.15,-.4,-2.32);draw(rim,3.15,-.4,-2.32);
                draw(end,0,-12.1,-.28);draw(end,0,11.9,-.28);
                for(int n=0;n<(right?2:1);n++){
                    float y=-7.65f+n*2.4f;
                    segment(dark,-1.9f,y,1.9f,y-.7f,-2.61,.91f);
                    segment(gold,-1.9f,y-.52f,1.9f,y-1.22f,-2.80,.34f);
                }
                if(hp<=8){segment(dark,-.5f,-5.1f,1.28f,-1.8f,-2.77,.44f);
                    segment(dark,1.28f,-1.8f,.14f,1.65f,-2.77,.44f);
                    segment(ember,.14f,1.65f,2.55f,4.1f,-2.88,.27f);}
                if(hp<=4){segment(dark,.6f,.2f,-1.9f,4.5f,-2.79,.65f);
                    segment(ember,-1.9f,4.5f,-.45f,8.3f,-2.89,.44f);
                    segment(ember,1.3f,-1.8f,2.95f,-3.1f,-2.89,.49f);}
                GlStateManager.popMatrix();
            }
            GlStateManager.popMatrix();
        }
    }

    @Override public void doRender(EntitySealTriptych e,double x,double y,double z,float yaw,float part){
        super.doRender(e,x,y,z,yaw,part);
        float t=e.actionTick()+part;
        if(t<1||t>26||e.plateHealth(false)==0&&e.plateHealth(true)==0)return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,y+.027,z);
        GlStateManager.rotate(-e.actionYaw(),0,1,0);
        GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);
        for(int i:new int[]{-1,1}){
            if(e.plateHealth(i<0)==0)continue;
            double inner=EntitySealTriptych.LANE_INNER, outer=EntitySealTriptych.LANE_OUTER,
                depth=EntitySealTriptych.HALF_DEPTH;
            if(t<EntitySealTriptych.IMPACT){
                float a=.15f+.18f*smooth((t-1)/13)+.03f*(float)Math.sin(t*.7);
                rect(i*inner,i*outer,-depth,depth,.46f,.15f,.08f,a);
                for(double zz:new double[]{-depth,depth-.037})
                    rect(i*inner,i*outer,zz,zz+.037,.99f,.54f,.24f,.78f);
                for(int m=0;m<5;m++){
                    double pos=inner+.52+m*.53;
                    slash(i*pos,0,.24,i,.98f,.57f,.30f,.65f);
                }
            }else{
                float a=1-smooth((t-20)/6);
                double q=inner+(outer-inner)*smooth((t-18)/6);
                rect(i*inner,i*outer,-depth,depth,.93f,.34f,.13f,.46f*a);
                for(int n=0;n<3;n++)wall(i*(q-n*.23), .22-n*.044, depth-n*.065,.71f*a);
            }
        }
        GlStateManager.depthMask(true);GlStateManager.disableBlend();GlStateManager.enableCull();
        GlStateManager.enableLighting();GlStateManager.enableTexture2D();GlStateManager.color(1,1,1,1);
        GlStateManager.popMatrix();
    }
    private static void v(BufferBuilder b,double x,double y,double z,float r,float g,float bl,float a){b.pos(x,y,z).color(r,g,bl,a).endVertex();}
    private static BufferBuilder buf(){BufferBuilder b=Tessellator.getInstance().getBuffer();b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);return b;}
    private static void rect(double x,double x1,double z,double z1,float r,float g,float b,float a){
        BufferBuilder q=buf();
        v(q,x,0,z,r,g,b,a);v(q,x1,0,z,r,g,b,a);v(q,x1,0,z1,r,g,b,a);v(q,x,0,z1,r,g,b,a);
        Tessellator.getInstance().draw();
    }
    private static void slash(double x,double z,double length,int dir,float r,float g,float b,float a){
        BufferBuilder q=buf();
        for(int k:new int[]{-1,1}){
            v(q,x,.001,z,r,g,b,a);v(q,x-dir*length,.001,z+k*length,r,g,b,a);
            v(q,x-dir*length-.038*dir,.001,z+k*length,r,g,b,a);v(q,x-.038*dir,.001,z,r,g,b,a);
        }Tessellator.getInstance().draw();
    }
    private static void wall(double x,double height,double depth,float a){
        BufferBuilder q=buf();
        v(q,x,0,-depth,.97f,.4f,.12f,a);v(q,x,0,depth,.97f,.4f,.12f,a);
        v(q,x,height,depth,1,.71f,.22f,0);v(q,x,height,-depth,1,.71f,.22f,0);
        Tessellator.getInstance().draw();
    }
}
