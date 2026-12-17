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
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntitySealPress;

public final class SealPressRender extends RenderLiving<EntitySealPress> {
    private static final ResourceLocation SURFACE=new ResourceLocation("necrocraft","textures/entity/seal_press.png");

    public SealPressRender(RenderManager manager){super(manager,new PressRig(),.56f);}
    public static void register(){RenderingRegistry.registerEntityRenderingHandler(EntitySealPress.class,SealPressRender::new);}
    @Override protected ResourceLocation getEntityTexture(EntitySealPress mob){return SURFACE;}

    private static double smooth(double a,double b,double t){
        double u=Math.max(0,Math.min(1,(t-a)/(b-a)));
        return u*u*(3-2*u);
    }
    private static double bump(double t,double a,double b,double c,double d){
        return smooth(a,b,t)*(1-smooth(c,d,t));
    }

    @Override public void doRender(EntitySealPress e,double x,double y,double z,float yaw,float partial){
        super.doRender(e,x,y,z,yaw,partial);
        int tick=e.actionTick();
        if(tick<=0||!e.hasStamps()||e.deathTime>0||renderOutlines)return;
        double t=tick+partial;
        double wx=e.lastTickPosX+(e.posX-e.lastTickPosX)*partial;
        double wy=e.lastTickPosY+(e.posY-e.lastTickPosY)*partial;
        double wz=e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*partial;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x-wx,y-wy,z-wz);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            Tessellator tes=Tessellator.getInstance();
            BufferBuilder b=tes.getBuffer();
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            seal(b,e.stampAt(0),t,EntitySealPress.IMPACT_ONE,0);
            seal(b,e.stampAt(1),t,EntitySealPress.IMPACT_TWO,1);
            tes.draw();
        }finally{
            GlStateManager.popMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void v(BufferBuilder b,double x,double y,double z,int r,int g,int l,int a){
        b.pos(x,y,z).color(r,g,l,Math.max(0,Math.min(255,a))).endVertex();
    }
    private static void tile(BufferBuilder b,double x,double y,double z,double w,double h,int r,int g,int l,int a){
        v(b,x-w,y,z-h,r,g,l,a);v(b,x-w,y,z+h,r,g,l,a);v(b,x+w,y,z+h,r,g,l,a);v(b,x+w,y,z-h,r,g,l,a);
    }
    private static void seal(BufferBuilder b,BlockPos p,double t,int impact,int number){
        if(t>impact+10)return;
        boolean fired=t>=impact;
        double energy=fired?1-smooth(impact,impact+10,t):smooth(1,7,t);
        double prime=smooth(impact-10,impact,t);
        double glow=fired?.8:prime*.6+.20;
        double x=p.getX()+.5,y=p.getY()+.025,z=p.getZ()+.5;
        int r=number==0?255:105,g=number==0?173:219,l=number==0?81:232;
        double rad=EntitySealPress.STAMP_RADIUS;
        double h=.038+(fired?.64*energy:prime*.11);
        for(int i=0;i<16;i++){
            double a=i*Math.PI/8,beta=(i+1)*Math.PI/8;
            double sa=Math.sin(a),sb=Math.sin(beta),ca=Math.cos(a),cb=Math.cos(beta);
            double w=(i%4==0?.098:.047)+prime*.015;
            int edge=(int)(energy*(121+glow*108));
            // Warm die-cut perimeter and vertical machined teeth; actual footprint matches hit radius.
            v(b,x+sa*(rad-w),y,z+ca*(rad-w),r,g,l,edge);
            v(b,x+sb*(rad-w),y,z+cb*(rad-w),r,g,l,edge);
            v(b,x+sb*rad,y,z+cb*rad,r,g,l,edge);
            v(b,x+sa*rad,y,z+ca*rad,r,g,l,edge);
            v(b,x+sa*rad,y,z+ca*rad,r,g,l,edge);
            v(b,x+sb*rad,y,z+cb*rad,r,g,l,edge);
            v(b,x+sb*rad,y+h,z+cb*rad,r,g,l,(int)(edge*.28));
            v(b,x+sa*rad,y+h,z+ca*rad,r,g,l,(int)(edge*.28));
            if(!fired||energy>.3){
                int fill=(int)(energy*(17+prime*46));
                v(b,x,y-.009,z,r,g,l,fill);
                v(b,x+sa*(rad-.03),y-.009,z+ca*(rad-.03),r,g,l,fill);
                v(b,x+sb*(rad-.03),y-.009,z+cb*(rad-.03),r,g,l,fill);
                v(b,x,y-.009,z,r,g,l,fill);
            }
        }
        int ink=(int)(energy*(145+prime*99));
        if(number==0)tile(b,x,y+.015,z,.057,.36,r,g,l,ink);
        else{
            tile(b,x-.147,y+.015,z,.052,.36,r,g,l,ink);
            tile(b,x+.147,y+.015,z,.052,.36,r,g,l,ink);
        }
        tile(b,x,y+.014,z-.36,.30,.046,r,g,l,ink);
        tile(b,x,y+.014,z+.36,.30,.046,r,g,l,ink);
    }

    private static final class PressRig extends ModelBase {
        private final ModelRenderer body=new ModelRenderer(this);
        private final ModelRenderer frame=new ModelRenderer(this);
        private final ModelRenderer head=new ModelRenderer(this);
        private final ModelRenderer soleL=new ModelRenderer(this),soleR=new ModelRenderer(this);
        private final ModelRenderer pistonA=new ModelRenderer(this),pistonB=new ModelRenderer(this);
        PressRig(){
            textureWidth=128;textureHeight=128;
            body.setRotationPoint(0,24,0);
            frame.setRotationPoint(0,0,0);body.addChild(frame);
            box(frame,0,0,-12,-12,-7,24,5,14);
            box(frame,0,20,-11,-21,-7,22,4,14);
            box(frame,0,40,-9,-24,-5,18,3,10);
            box(frame,54,0,-10,-20,-6,4,11,12);
            box(frame,54,0,6,-20,-6,4,11,12);
            box(frame,64,25,-13,-15,-5,3,7,10);
            box(frame,64,25,10,-15,-5,3,7,10);
            box(frame,0,59,-7,-13,6,14,2,2);
            box(frame,0,59,-7,-13,-8,14,2,2);
            box(frame,52,49,-6,-18,-6,12,2,12);
            box(frame,93,0,-11,-11,-8,4,3,2);
            box(frame,93,0,7,-11,-8,4,3,2);
            box(frame,93,10,-10,-12,6,3,4,3);
            box(frame,93,10,7,-12,6,3,4,3);
            box(frame,90,35,-5,-25,-4,10,2,8);
            for(int s:new int[]{-1,1}){
                ModelRenderer foot=s<0?soleL:soleR;
                foot.setRotationPoint(7*s,-7,0);body.addChild(foot);
                box(foot,23,75,-3.5f,3,-7,7,4,14);
                box(foot,50,82,-3,0,-6,6,4,12);
                box(foot,74,68,-2.5f,5,-8,5,2,2);
                box(foot,74,68,-2.5f,5,6,5,2,2);
            }
            head.setRotationPoint(0,-16,0);body.addChild(head);
            box(head,0,100,-6,0,-5,12,4,10);
            box(head,44,100,-4,3,-4,8,2,8);
            box(head,70,100,-2,4.7f,-2,4,1,4);
            for(int i=0;i<2;i++){
                ModelRenderer piston=i==0?pistonA:pistonB;
                piston.setRotationPoint(i==0?-4:4,-19,0);body.addChild(piston);
                box(piston,91,62,-1.5f,-1,-1.5f,3,6,3);
                box(piston,101,64,-2.5f,1,-2.5f,5,2,5);
            }
        }
        private void box(ModelRenderer piece,int u,int v,float x,float y,float z,int w,int h,int d){
            piece.setTextureSize(128,128).setTextureOffset(u,v).addBox(x,y,z,w,h,d);
        }
        @Override public void render(Entity obj,float limb,float stride,float age,float yaw,float pitch,float scale){
            EntitySealPress p=(EntitySealPress)obj;
            int tick=p.actionTick();
            double sub=Math.max(0,Math.min(1,age-p.ticksExisted));
            double t=tick+sub;
            double strike=Math.max(bump(t,12.5,EntitySealPress.IMPACT_ONE,23,28),
                                   bump(t,30,EntitySealPress.IMPACT_TWO,40,47));
            double ready=Math.max(bump(t,1,9,13,16),bump(t,25,29,30,33));
            double exposed=tick>0?bump(t,40,46,51,56):0;
            double pace=tick>0?0:Math.min(stride,1);
            soleL.rotateAngleX=(float)(Math.sin(limb*.95)*.35*pace);
            soleR.rotateAngleX=-soleL.rotateAngleX;
            soleL.rotationPointY=-7+(float)(-Math.max(0,Math.sin(limb*.95))*1.6*pace);
            soleR.rotationPointY=-7+(float)(-Math.max(0,-Math.sin(limb*.95))*1.6*pace);
            float impact=tick>0?(float)strike:0;
            frame.rotateAngleZ=(float)(Math.sin(limb*.47)*.055*pace);
            frame.rotateAngleX=(float)(-.09*exposed+.049*impact);
            head.rotationPointY=(float)(-16+4.4*impact-1.6*ready-2.7*exposed);
            head.rotateAngleX=(float)(-.18*exposed);
            pistonA.rotationPointY=pistonB.rotationPointY=-19+2.7f*impact;
            pistonA.rotateAngleZ=(float)(-.30*exposed);
            pistonB.rotateAngleZ=(float)(.30*exposed);
            body.rotationPointY=24+(float)(Math.sin(age*.12)*.17*(1-impact));
            body.render(scale);
        }
    }
}
