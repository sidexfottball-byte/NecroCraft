package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.EntityMetroClicker;
import studio.osx2.necrocraft.EntityMetroCoupler;

/** Baked cuboids and distinct looping / scripted motion for the station's two inhabitants. */
@SideOnly(Side.CLIENT)
public final class MetroMobRender {
    private static final ResourceLocation CLICKER=new ResourceLocation("necrocraft","textures/entity/metro_clicker.png");
    private static final ResourceLocation COUPLER=new ResourceLocation("necrocraft","textures/entity/metro_coupler.png");
    private MetroMobRender(){}
    public static void register(){
        RenderingRegistry.registerEntityRenderingHandler(EntityMetroClicker.class,m -> new RenderLiving<EntityMetroClicker>(m,new Clicker(),.38F){
            @Override protected ResourceLocation getEntityTexture(EntityMetroClicker e){return CLICKER;}
        });
        RenderingRegistry.registerEntityRenderingHandler(EntityMetroCoupler.class,m -> new RenderLiving<EntityMetroCoupler>(m,new Coupler(),.44F){
            @Override protected ResourceLocation getEntityTexture(EntityMetroCoupler e){return COUPLER;}
            @Override public void doRender(EntityMetroCoupler e,double x,double y,double z,float yaw,float partial){
                super.doRender(e,x,y,z,yaw,partial);
                if(e.chainFall()<=0)return;
                double fromX=x-(e.lastTickPosX+(e.posX-e.lastTickPosX)*partial);
                double fromY=y-(e.lastTickPosY+(e.posY-e.lastTickPosY)*partial);
                double fromZ=z-(e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*partial);
                chainFall(fromX+e.stationBase()+13.35,fromY+66.77,fromZ+e.chainZ()+.5,e.chainFall(),partial);
            }
        });
    }
    /** The loose links separate, drop onto the platform and settle before the effect expires. */
    private static void chainFall(double x,double y,double z,int remaining,float partial){
        float age=20F-remaining+partial;
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        try{
            Tessellator t=Tessellator.getInstance();
            BufferBuilder b=t.getBuffer();
            b.begin(7,DefaultVertexFormats.POSITION_COLOR);
            for(int i=0;i<9;i++){
                double dx=x+i*.49 + MathHelper.sin(i*3.1F)*Math.min(.10,age*.012);
                float elapsed=Math.max(0,age-i*.42F);
                double dy=y-Math.min(.67,elapsed*elapsed*.035);
                double dz=z+MathHelper.cos(i*2.7F)*Math.min(.26,elapsed*.021);
                if(age>15)dy-=Math.min(.055,(age-15)*.01);
                double a=(i%2==0?.14:.067),h=(i%2==0?.05:.10);
                box(b,dx-.21,dy-h,dz-a,dx+.21,dy-h+.045,dz+a,132,90,58);
                box(b,dx-.21,dy+h-.04,dz-a,dx+.21,dy+h,dz+a,164,108,66);
                box(b,dx-.21,dy-h,dz-a,dx-.15,dy+h,dz+a,100,73,55);
                box(b,dx+.15,dy-h,dz-a,dx+.21,dy+h,dz+a,110,78,56);
            }
            t.draw();
        }finally{
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
        }
    }
    private static void box(BufferBuilder b,double x,double y,double z,double X,double Y,double Z,int r,int g,int c){
        double[][] corners={{x,y,z},{x,y,Z},{X,y,Z},{X,y,z},{x,Y,z},{x,Y,Z},{X,Y,Z},{X,Y,z}};
        int[][] faces={{0,1,2,3},{4,7,6,5},{0,4,5,1},{1,5,6,2},{2,6,7,3},{3,7,4,0}};
        for(int i=0;i<faces.length;i++){
            int d=i==0?-28:i==1?16:0;
            for(int corner:faces[i]){
                double[] p=corners[corner];
                b.pos(p[0],p[1],p[2]).color(r+d,g+d,c+d,255).endVertex();
            }
        }
    }
    private abstract static class Geometry extends ModelBase {
        Geometry(){textureWidth=128;textureHeight=128;}
        ModelRenderer part(int x,int y,int z){ModelRenderer p=new ModelRenderer(this);p.setRotationPoint(x,y,z);return p;}
        static float clamp(float x){return MathHelper.clamp(x,0F,1F);}
        static float ease(float x){x=clamp(x);return x*x*(3F-2F*x);}
        static float time(int tick,float age){return tick+age-(float)Math.floor(age);}
    }
    private static final class Clicker extends Geometry {
        private final ModelRenderer body,head,top,jaw,leg0,leg1,leg2,leg3,leg4,leg5;
        private final ModelRenderer[] legs;
        Clicker(){
            body=part(0,18,0);
            body.setTextureOffset(0,0).addBox(-5,-4,-6,10,5,12);
            body.setTextureOffset(45,0).addBox(-5,-5,-5,10,2,10);
            body.setTextureOffset(86,0).addBox(-6,-3,-5,1,4,10);
            body.setTextureOffset(0,18).addBox(5,-3,-5,1,4,10);
            body.setTextureOffset(23,18).addBox(-3,-6,0,6,2,5);
            body.setTextureOffset(46,18).addBox(-2,-7,2,4,1,2);
            head=part(0,-2,-5);
            body.addChild(head);
            head.setTextureOffset(59,18).addBox(-4,-2,-5,8,4,6);
            head.setTextureOffset(88,18).addBox(-3,-1,-5,6,2,1);
            head.setTextureOffset(103,18).addBox(-3,-1,-6,2,1,1);
            head.setTextureOffset(110,18).addBox(1,-1,-6,2,1,1);
            top=part(0,-1,-2);
            head.addChild(top);
            top.setTextureOffset(0,33).addBox(-4,-1,-4,8,2,4);
            top.setTextureOffset(25,33).addBox(-4,1,-4,2,2,1);
            top.setTextureOffset(32,33).addBox(2,1,-4,2,2,1);
            jaw=part(0,1,-2);
            head.addChild(jaw);
            jaw.setTextureOffset(39,33).addBox(-4,0,-4,8,2,4);
            jaw.setTextureOffset(64,33).addBox(-3,-1,-4,1,2,1);
            jaw.setTextureOffset(69,33).addBox(2,-1,-4,1,2,1);
            leg0=part(-5,0,-4);
            body.addChild(leg0);
            leg0.setTextureOffset(74,33).addBox(-2,0,-1,2,2,2);
            leg0.setTextureOffset(83,33).addBox(-3,0,-1,1,4,2);
            leg0.setTextureOffset(90,33).addBox(-4,4,-2,2,2,3);
            leg1=part(5,0,-4);
            body.addChild(leg1);
            leg1.setTextureOffset(101,33).addBox(0,0,-1,2,2,2);
            leg1.setTextureOffset(110,33).addBox(2,0,-1,1,4,2);
            leg1.setTextureOffset(117,33).addBox(2,4,-2,2,2,3);
            leg2=part(-5,0,0);
            body.addChild(leg2);
            leg2.setTextureOffset(0,40).addBox(-2,0,-1,2,2,2);
            leg2.setTextureOffset(9,40).addBox(-3,0,-1,1,4,2);
            leg2.setTextureOffset(16,40).addBox(-4,4,-2,2,2,3);
            leg3=part(5,0,0);
            body.addChild(leg3);
            leg3.setTextureOffset(27,40).addBox(0,0,-1,2,2,2);
            leg3.setTextureOffset(36,40).addBox(2,0,-1,1,4,2);
            leg3.setTextureOffset(43,40).addBox(2,4,-2,2,2,3);
            leg4=part(-5,0,4);
            body.addChild(leg4);
            leg4.setTextureOffset(54,40).addBox(-2,0,-1,2,2,2);
            leg4.setTextureOffset(63,40).addBox(-3,0,-1,1,4,2);
            leg4.setTextureOffset(70,40).addBox(-4,4,-2,2,2,3);
            leg5=part(5,0,4);
            body.addChild(leg5);
            leg5.setTextureOffset(81,40).addBox(0,0,-1,2,2,2);
            leg5.setTextureOffset(90,40).addBox(2,0,-1,1,4,2);
            leg5.setTextureOffset(97,40).addBox(2,4,-2,2,2,3);
            legs=new ModelRenderer[]{leg0,leg1,leg2,leg3,leg4,leg5};
        }
        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale){
            EntityMetroClicker e=(EntityMetroClicker)entity;
            int mode=e.mode();float t=time(e.meter(),age), stride=Math.min(1F,speed*1.6F);
            float open=mode==1?(t<24?ease(t/17F):1F-ease((t-24F)/5F)):mode==2?.20F:0F;
            float folded=mode==3?ease(t/8F):0F;
            body.rotationPointY=18F+.55F*MathHelper.cos(step*1.54F)*stride+1.8F*folded;
            body.rotateAngleX=-.15F*open+.10F*folded;
            body.rotateAngleZ=.10F*MathHelper.sin(step*.78F)*stride;
            head.rotateAngleY=yaw*.010F*(1F-open);
            head.rotateAngleX=pitch*.008F-.10F*open;
            top.rotateAngleX=-.70F*open;
            jaw.rotateAngleX=.83F*open;
            for(int i=0;i<legs.length;i++){
                float s=(i%2==0?-1F:1F), phase=(i%2+i/2)%2==0?0F:(float)Math.PI;
                legs[i].rotateAngleY=s*MathHelper.cos(step*1.04F+phase)*stride*.43F;
                legs[i].rotateAngleZ=s*(.11F+.28F*folded+.23F*Math.max(0F,MathHelper.sin(step*1.04F+phase))*stride);
            }
            body.render(scale);
        }
    }
    private static final class Coupler extends Geometry {
        private final ModelRenderer hip,torso,spool,head,arm0,arm1,leg0,leg1;
        Coupler(){
            hip=part(0,10,0);
            hip.setTextureOffset(0,0).addBox(-5,-3,-3,10,5,6);
            hip.setTextureOffset(33,0).addBox(-5,-1,-4,10,2,8);
            hip.setTextureOffset(70,0).addBox(-2,-1,-5,4,2,1);
            torso=part(0,-2,0);
            hip.addChild(torso);
            torso.setTextureOffset(81,0).addBox(-5,-10,-3,10,11,6);
            torso.setTextureOffset(0,18).addBox(-6,-10,-3,12,4,7);
            torso.setTextureOffset(39,18).addBox(-4,-9,-4,8,7,2);
            torso.setTextureOffset(60,18).addBox(-3,-6,-5,6,2,1);
            torso.setTextureOffset(75,18).addBox(-1,-6,-6,2,2,1);
            torso.setTextureOffset(82,18).addBox(-4,-3,-4,8,2,1);
            spool=part(0,-6,4);
            torso.addChild(spool);
            spool.setTextureOffset(101,18).addBox(-4,-5,-2,2,10,6);
            spool.setTextureOffset(0,35).addBox(2,-5,-2,2,10,6);
            spool.setTextureOffset(17,35).addBox(-2,-3,-1,4,6,5);
            spool.setTextureOffset(36,35).addBox(-2,-3,3,4,1,2);
            spool.setTextureOffset(49,35).addBox(-2,-1,4,4,1,1);
            spool.setTextureOffset(60,35).addBox(-2,1,4,4,1,1);
            spool.setTextureOffset(71,35).addBox(-2,3,3,4,1,2);
            head=part(0,-9,-1);
            torso.addChild(head);
            head.setTextureOffset(84,35).addBox(-4,-6,-4,8,6,7);
            head.setTextureOffset(0,52).addBox(-4,-6,-5,8,2,8);
            head.setTextureOffset(33,52).addBox(-4,-2,-5,8,3,2);
            head.setTextureOffset(54,52).addBox(-3,-3,-6,2,1,1);
            head.setTextureOffset(61,52).addBox(1,-3,-6,2,1,1);
            head.setTextureOffset(68,52).addBox(-2,-1,-6,4,2,1);
            arm0=part(-5,-8,0);
            torso.addChild(arm0);
            arm0.setTextureOffset(79,52).addBox(-4,-2,-2,4,6,4);
            arm0.setTextureOffset(96,52).addBox(-4,2,-2,4,6,4);
            arm0.setTextureOffset(0,63).addBox(-5,6,-3,5,5,6);
            arm0.setTextureOffset(23,63).addBox(-5,7,-4,5,2,1);
            arm1=part(5,-8,0);
            torso.addChild(arm1);
            arm1.setTextureOffset(36,63).addBox(0,-2,-2,4,6,4);
            arm1.setTextureOffset(53,63).addBox(0,2,-2,4,6,4);
            arm1.setTextureOffset(70,63).addBox(0,6,-3,5,5,6);
            arm1.setTextureOffset(93,63).addBox(0,7,-4,5,2,1);
            leg0=part(-3,1,0);
            hip.addChild(leg0);
            leg0.setTextureOffset(106,63).addBox(-2,0,-2,4,7,4);
            leg0.setTextureOffset(0,75).addBox(-2,5,-3,4,3,5);
            leg0.setTextureOffset(19,75).addBox(-2,8,-2,4,4,4);
            leg0.setTextureOffset(36,75).addBox(-2,11,-4,4,2,6);
            leg1=part(3,1,0);
            hip.addChild(leg1);
            leg1.setTextureOffset(57,75).addBox(-2,0,-2,4,7,4);
            leg1.setTextureOffset(74,75).addBox(-2,5,-3,4,3,5);
            leg1.setTextureOffset(93,75).addBox(-2,8,-2,4,4,4);
            leg1.setTextureOffset(0,87).addBox(-2,11,-4,4,2,6);
        }
        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale){
            EntityMetroCoupler e=(EntityMetroCoupler)entity;
            int mode=e.mode();float t=time(e.meter(),age), stride=Math.min(1F,speed*1.3F);
            float stance=mode==1?ease(t/18F):0F;
            float wind=(mode==1&&t<24)?MathHelper.sin(t*.41F)*stance:0F;
            float swipe=mode==2?(t<13F?ease(t/13F)*-.8F:-.8F+2F*ease((t-13F)/6F)-1.2F*ease((t-19F)/14F)):0F;
            float gait=MathHelper.cos(step*.71F)*stride;
            hip.rotationPointY=10F+stance*.83F+MathHelper.cos(step*1.42F)*stride*.52F;
            hip.rotateAngleY=.08F*gait;
            torso.rotateAngleX=.20F+stance*.19F;
            torso.rotateAngleY=swipe*.46F+wind*.11F;
            spool.rotateAngleX=wind*.60F;
            head.rotateAngleY=yaw*.011F;
            head.rotateAngleX=pitch*.009F-.10F;
            arm0.rotateAngleX=.48F*gait-.91F*stance+.32F*wind;
            arm1.rotateAngleX=-.48F*gait-.72F*stance-.45F*wind;
            arm0.rotateAngleZ=.13F+.42F*stance;
            arm1.rotateAngleZ=-.13F-.35F*stance;
            arm1.rotateAngleY=-swipe;
            leg0.rotateAngleX=-.70F*gait-.13F*stance;
            leg1.rotateAngleX=.70F*gait+.12F*stance;
            hip.render(scale);
        }
    }
}
