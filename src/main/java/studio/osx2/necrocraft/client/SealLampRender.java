package studio.osx2.necrocraft.client;

import org.lwjgl.opengl.GL11;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntitySealLamp;

public final class SealLampRender extends RenderLiving<EntitySealLamp> {
    private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/seal_lamp.png");
    public SealLampRender(RenderManager manager){super(manager,new Rig(),.27F);}
    @Override protected ResourceLocation getEntityTexture(EntitySealLamp entity){return SKIN;}
    private static float smooth(float start,float end,float t){
        float v=Math.max(0,Math.min(1,(t-start)/(end-start)));
        return v*v*(3-2*v);
    }
    @Override public void doRender(EntitySealLamp e,double x,double y,double z,float yaw,float partial){
        super.doRender(e,x,y,z,yaw,partial);
        int tick=e.actionTick();
        if(tick<1||tick>=30||e.deathTime>0||renderOutlines)return;
        double end=EntitySealLamp.MUZZLE+e.beamLength(), start=EntitySealLamp.MUZZLE;
        if(end<=start+.03)return;
        float t=tick+partial;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT|GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x,y,z);
            GlStateManager.rotate(-e.actionYaw(),0,1,0);
            GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);GL11.glDepthMask(false);
            if(tick<EntitySealLamp.FIRE_TICK){
                float a=.53F+.15F*(float)Math.sin(t*.85);
                floor(-.34,.34,start,end,1F,.52F,.15F,.22F);
                floor(-.34,-.305,start,end,1F,.70F,.25F,a);
                floor(.305,.34,start,end,1F,.70F,.25F,a);
                for(double d=start+.24;d<end;d+=.80){
                    double tip=Math.min(end,d+.28);
                    GL11.glColor4f(1,.84F,.49F,a);
                    GL11.glBegin(GL11.GL_TRIANGLES);
                    GL11.glVertex3d(-.23,.035,d);GL11.glVertex3d(.23,.035,d);
                    GL11.glVertex3d(0,.035,tip);
                    GL11.glEnd();
                }
            }else{
                float a=1-smooth(24,30,t);
                prism(.33,EntitySealLamp.BEAM_HEIGHT,start,end,.35F,.91F,.68F,.28F*a);
                prism(.18,EntitySealLamp.BEAM_HEIGHT,start,end,.73F,1F,.76F,.61F*a);
                prism(.075,EntitySealLamp.BEAM_HEIGHT,start,end,1F,.99F,.69F,.86F*a);
                floor(-.34,.34,start,end,.44F,1,.65F,.34F*a);
            }
        }finally{
            GlStateManager.popMatrix();
            GL11.glPopAttrib();
        }
    }
    private static void floor(double a,double b,double z,double end,float r,float g,float color,float alpha){
        GL11.glColor4f(r,g,color,alpha);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex3d(a,.031,z);GL11.glVertex3d(b,.031,z);
        GL11.glVertex3d(b,.031,end);GL11.glVertex3d(a,.031,end);
        GL11.glEnd();
    }
    private static void prism(double radius,double y,double z,double end,float r,float g,float b,float a){
        GL11.glBegin(GL11.GL_QUADS);
        for(int i=0;i<8;i++){
            double p=i*Math.PI/4,q=(i+1)*Math.PI/4;
            double x0=Math.cos(p)*radius,x1=Math.cos(q)*radius,y0=y+Math.sin(p)*radius,y1=y+Math.sin(q)*radius;
            GL11.glColor4f(r,g,b,a*(i%2==0?1F:.75F));
            GL11.glVertex3d(x0,y0,z);GL11.glVertex3d(x1,y1,z);GL11.glVertex3d(x1,y1,end);GL11.glVertex3d(x0,y0,end);
        }
        GL11.glEnd();
    }
    private static final class Rig extends ModelBase {
        private final ModelRenderer body,light,lower,cap,left,right,ring;
        Rig(){
            textureWidth=128;textureHeight=128;
            body=part(0,0,0,13,0); cuboid(body,-5,-9,-5,10,2,10);cuboid(body,-5,5,-5,10,2,10);
            for(int x:new int[]{-5,4})for(int z:new int[]{-5,4})cuboid(body,x,-7,z,1,12,1);
            lower=part(0,28,0,13,0);cuboid(lower,-4,7,-4,8,2,8);cuboid(lower,-3,9,-3,6,1,6);cuboid(lower,-1,10,-1,2,2,2);
            cap=part(48,0,0,13,0);cuboid(cap,-4,-11,-4,8,2,8);cuboid(cap,-3,-12,-3,6,1,6);cuboid(cap,-2,-13,-2,4,1,4);
            light=part(0,52,0,12,0);cuboid(light,-2.5F,-5,-2.5F,5,10,5);cuboid(light,-3.5F,-2,-3.5F,7,4,7);
            left=part(52,29,-4.5F,12,-5.1F);cuboid(left,0,-6,0,4,11,1);cuboid(left,0,-4,-.23F,4,1,1);cuboid(left,0,2,-.23F,4,1,1);
            right=part(52,29,4.5F,12,-5.1F);cuboid(right,-4,-6,0,4,11,1);cuboid(right,-4,-3,-.23F,4,1,1);cuboid(right,-4,3,-.23F,4,1,1);
            ring=part(70,62,0,1,0);
            chain(ring,0,-3,0,false);chain(ring,0,-5,0,true);
            chain(ring,-5,3,3,false);chain(ring,-5,5,3,true);chain(ring,5,3,3,false);chain(ring,5,5,3,true);
        }
        private ModelRenderer part(int u,int v,float x,float y,float z){
            ModelRenderer r=new ModelRenderer(this,u,v);r.setRotationPoint(x,y,z);return r;
        }
        private static void cuboid(ModelRenderer r,float x,float y,float z,int w,int h,int d){r.addBox(x,y,z,w,h,d);}
        private static void chain(ModelRenderer r,float x,float y,float z,boolean turned){
            if(turned){
                cuboid(r,x-.5F,y,z-1.5F,1,1,3);cuboid(r,x-.5F,y+2,z-1.5F,1,1,3);
                cuboid(r,x-.5F,y+1,z-1.5F,1,1,1);cuboid(r,x-.5F,y+1,z+.5F,1,1,1);
            }else{
                cuboid(r,x-1.5F,y,z-.5F,3,1,1);cuboid(r,x-1.5F,y+2,z-.5F,3,1,1);
                cuboid(r,x-1.5F,y+1,z-.5F,1,1,1);cuboid(r,x+.5F,y+1,z-.5F,1,1,1);
            }
        }
        @Override public void render(Entity entity,float limb,float weight,float age,float headYaw,float pitch,float scale){
            EntitySealLamp lamp=(EntitySealLamp)entity;
            int at=lamp.actionTick();
            float t=at+(age-(int)age);
            float open1=at==0?0:smooth(4,14,t)*(1-smooth(26,35,t));
            float open2=at==0?0:smooth(9,18,t)*(1-smooth(24,34,t));
            left.rotateAngleY=1.36F*open1; right.rotateAngleY=-1.36F*open2;
            ring.rotateAngleZ=(float)Math.sin(age*.16F)*.15F*(1-.65F*open1);
            light.rotateAngleY=(float)Math.sin(age*.12F)*.19F;
            float bob=.048F*(float)Math.sin(age*.17F)*(1-.9F*Math.max(open1,open2));
            GlStateManager.pushMatrix();
            GlStateManager.translate(0,bob,0);
            body.render(scale);lower.render(scale);cap.render(scale);light.render(scale);
            left.render(scale);right.render(scale);ring.render(scale);
            GlStateManager.popMatrix();
        }
    }
}
