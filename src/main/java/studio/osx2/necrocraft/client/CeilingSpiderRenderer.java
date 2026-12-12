package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import studio.osx2.necrocraft.EntityCeilingSpider;
import org.lwjgl.opengl.GL11;

final class CeilingSpiderRenderer extends RenderLiving<EntityCeilingSpider> {
    private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/ceiling_spider.png");
    CeilingSpiderRenderer(RenderManager m){super(m,new SpiderModel(),.63f);setRenderOutlines(false);}
    @Override protected ResourceLocation getEntityTexture(EntityCeilingSpider s){return SKIN;}
    @Override protected float getDeathMaxRotation(EntityCeilingSpider s){return 36;}
    private static boolean warning(EntityCeilingSpider e){return e.isEntityAlive()&&(e.phase()==1||e.phase()==2);}
    @Override public boolean shouldRender(EntityCeilingSpider e,ICamera c,double x,double y,double z){
        if(super.shouldRender(e,c,x,y,z))return true;
        if(!e.isInRangeToRender3d(x,y,z))return false;
        if(warning(e)&&c.isBoundingBoxInFrustum(new AxisAlignedBB(e.markedTile()).grow(1)))return true;
        return e.phase()==EntityCeilingSpider.CLIMB&&c.isBoundingBoxInFrustum(new AxisAlignedBB(
                e.posX-1,e.posY,e.posZ-1,e.posX+1,e.posY+Math.max(.2,e.silkHeight(1)),e.posZ+1));
    }
    @Override public void doRender(EntityCeilingSpider e,double x,double y,double z,float yaw,float partial){
        super.doRender(e,x,y,z,yaw,partial);
        if(e.isEntityAlive()&&e.phase()==EntityCeilingSpider.CLIMB)drawSilk(e,x,y,z,partial);
        if(!warning(e))return;
        BlockPos p=e.markedTile();
        double cx=p.getX()+.5+x-(e.lastTickPosX+(e.posX-e.lastTickPosX)*partial);
        double cy=p.getY()+.019+y-(e.lastTickPosY+(e.posY-e.lastTickPosY)*partial);
        double cz=p.getZ()+.5+z-(e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*partial);
        double r=EntityCeilingSpider.MARK_RADIUS;
        int alpha=104+(int)(44*Math.sin((e.phaseAge()+partial)*.60));
        GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
        GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);GlStateManager.depthMask(false);
        Tessellator m=Tessellator.getInstance();
        BufferBuilder b=m.getBuffer();
        b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
        quad(b,cx-r,cz-r,cx+r,cz+r,cy,30+alpha/4);
        quad(b,cx-r,cz-r,cx+r,cz-r+.065,cy+.002,alpha+52);
        quad(b,cx-r,cz+r-.065,cx+r,cz+r,cy+.002,alpha+52);
        quad(b,cx-r,cz-r+.065,cx-r+.065,cz+r-.065,cy+.002,alpha+52);
        quad(b,cx+r-.065,cz-r+.065,cx+r,cz+r-.065,cy+.002,alpha+52);
        m.draw();
        GlStateManager.depthMask(true);GlStateManager.disableBlend();GlStateManager.enableCull();
        GlStateManager.enableLighting();GlStateManager.enableTexture2D();GlStateManager.color(1,1,1,1);
    }
    // Preserve the key poses and thread tension through the shorter lift.
    private static double climbPoseAge(double ticks){
        return ticks*27/EntityCeilingSpider.CLIMB_TICKS;
    }
    private static void drawSilk(EntityCeilingSpider e,double x,double y,double z,float partial){
        double age=climbPoseAge(e.phaseAge()+partial);
        double fade=EntityCeilingSpider.smooth01(age/3)
                *(1-EntityCeilingSpider.smooth01((age-22)/5));
        if(fade<=0)return;
        double top=y+e.silkHeight(partial);
        float facing=e.prevRenderYawOffset+net.minecraft.util.math.MathHelper.wrapDegrees(e.renderYawOffset-e.prevRenderYawOffset)*partial;
        double angle=Math.toRadians(facing);
        // Tail moves with the body; the upper end stays attached to the same roof block.
        double roll=EntityCeilingSpider.smooth01((age-4)/18);
        double sx=x+.88*Math.sin(angle),sz=z-.88*Math.cos(angle),sy=y+.40+.06*Math.cos(Math.PI*roll);
        if(top-sy<.11)return;
        double slack=Math.min(.20,(top-sy)*.065)*(1-EntityCeilingSpider.smooth01((age-3)/12));
        CrimsonSilk.drawLift(sx,sy,sz,x,top,z,age,fade,slack);
    }
    private static void quad(BufferBuilder b,double x1,double z1,double x2,double z2,double y,int a){
        b.pos(x1,y,z1).color(255,157,31,a).endVertex();
        b.pos(x1,y,z2).color(255,157,31,a).endVertex();
        b.pos(x2,y,z2).color(255,157,31,a).endVertex();
        b.pos(x2,y,z1).color(255,157,31,a).endVertex();
    }
    private static final class SpiderModel extends ModelBase {
        private static final float VISUAL_SCALE=1.15f;
        private final ModelRenderer root, head, abdomen;
        private final ModelRenderer[] legs=new ModelRenderer[8], shins=new ModelRenderer[8], tusks=new ModelRenderer[2];
        SpiderModel(){
            textureWidth=128;textureHeight=128;
            root=new ModelRenderer(this);
            box(root,0,0,0,0,0,-6,-3,-5,12,6,9,0);
            abdomen=box(root,0,20,0,-1,5,-8,-5,-1,16,10,14,0);
            box(abdomen,64,16,0,0,0,-7,-6,0,14,2,11,0);
            box(abdomen,64,33,0,0,0,-5,-7,4,10,2,5,0);
            head=box(root,64,0,0,-.2f,-5,-5,-3,-6,10,6,7,0);
            for(int i=0;i<4;i++){
                float sx=i<2?-1:1;
                box(head,100,0,0,0,0,sx*(i%2==0?1.5f:3.3f)-.5f,-1.7f+(i%2)*.7f,-6.11f,1,1,1,0);
            }
            for(int i=0;i<8;i++){
                int side=i<4?-1:1,k=i%4;
                legs[i]=box(root,0,48,side*5,0,-3+k*3,side<0?-6:0,-1,-1,6,2,2,0);
                shins[i]=box(legs[i],24,48,side*5.7f,.1f,0,side<0?-6:0,-1,-1,6,2,2,0);
                box(shins[i],47,48,0,0,0,side<0?-6.65f:5.1f,-.5f,-.7f,2,1,1,0);
            }
            for(int i=0;i<2;i++){
                int side=i==0?-1:1;
                tusks[i]=box(head,0,64,side*3.1f,1.1f,-4.7f,-1,-1,-2,3,5,3,0);
                box(tusks[i],22,64,0,0,0,-.65f,3.8f,-2.3f,2,3,2,0);
                box(tusks[i],40,64,0,0,0,-.15f,6.6f,-2.6f,1,2,1,0);
            }
        }
        private ModelRenderer box(ModelRenderer parent,int u,int v,float x,float y,float z,float a,float b,float c,int w,int h,int d,float expand){
            ModelRenderer q=new ModelRenderer(this,u,v);q.setRotationPoint(x,y,z);q.addBox(a,b,c,w,h,d,expand);parent.addChild(q);return q;
        }
        @Override public void render(Entity entity,float step,float move,float tick,float yaw,float pitch,float scale){
            EntityCeilingSpider e=(EntityCeilingSpider)entity;
            int mode=e.phase();
            double age=e.phaseAge()+tick-e.ticksExisted;
            boolean still=mode==EntityCeilingSpider.PINNED||mode==EntityCeilingSpider.RESET;
            boolean climb=mode==EntityCeilingSpider.CLIMB,fall=mode==EntityCeilingSpider.FALL;
            if(climb)age=climbPoseAge(age);
            if(fall)age*=9./EntityCeilingSpider.FALL_TICKS;
            double roll=fall?1-EntityCeilingSpider.smooth01(age/7)
                    :climb?EntityCeilingSpider.smooth01((age-4)/18)
                    :(mode==EntityCeilingSpider.CRAWL||mode==EntityCeilingSpider.WARN)?1:0;
            double unhook=climb?1-EntityCeilingSpider.smooth01(age/5):0;
            double settle=still?EntityCeilingSpider.smooth01(age/3):unhook;
            double reach=climb?EntityCeilingSpider.smooth01((age-16)/5)
                    *(1-EntityCeilingSpider.smooth01((age-24)/3)):0;
            double furl=climb?EntityCeilingSpider.smooth01((age-3)/5)
                    *(1-EntityCeilingSpider.smooth01((age-17)/6)):0;
            double dive=fall?EntityCeilingSpider.smooth01(age/4)
                    :still?1-EntityCeilingSpider.smooth01(age/3):0;
            float breathe=.23f*(float)Math.sin(tick*.25);
            root.rotationPointY=(16+breathe*(float)(1-settle)-1.35f*(float)settle+.85f*(float)roll)/VISUAL_SCALE;
            root.rotateAngleZ=(float)(Math.PI*roll);
            root.rotateAngleX=(float)(.20*settle-.12*dive*(1-settle)+.08*reach);
            head.rotateAngleX=(float)(.49*settle-(mode==EntityCeilingSpider.WARN?.10*EntityCeilingSpider.smooth01(age/5):0)-.18*reach);
            // While the fangs are planted, rotate the head around their midpoint,
            // not around its neck. It should tug against the floor, not sweep across it.
            double shake=0, pull=0, brace=0;
            if(mode==EntityCeilingSpider.PINNED){
                brace=EntityCeilingSpider.smooth01((age-4)/5)
                        *(1-EntityCeilingSpider.smooth01((age-37)/6));
                shake=brace*(.185*Math.sin((age-7)*.49)+.03*Math.sin((age-7)*.95));
                pull=EntityCeilingSpider.smooth01((age-(EntityCeilingSpider.PIN_TICKS-9))/9);
            }else if(climb){
                pull=1-EntityCeilingSpider.smooth01(age/6);
            }
            float neutralPitch=head.rotateAngleX;
            head.rotateAngleY=(float)(.86*shake);
            head.rotateAngleZ=(float)(-.60*shake);
            head.rotateAngleX+=(float)(.028*brace*Math.sin(age*.65)-.24*pull);
            // Approximate the midpoint between the two fang tips in head-local pixels.
            // Compensate X/Z only during the wiggle; the final pull can lift the tips.
            double tipY=8.5, tipZ=-10.3;
            double sy=tipY*Math.cos(head.rotateAngleX)-tipZ*Math.sin(head.rotateAngleX);
            double sz=tipY*Math.sin(head.rotateAngleX)+tipZ*Math.cos(head.rotateAngleX);
            double sx=sz*Math.sin(head.rotateAngleY);
            double cosRoll=Math.cos(head.rotateAngleZ), sinRoll=Math.sin(head.rotateAngleZ);
            double neutralY=tipY*Math.cos(neutralPitch)-tipZ*Math.sin(neutralPitch);
            double neutralZ=tipY*Math.sin(neutralPitch)+tipZ*Math.cos(neutralPitch);
            head.rotationPointX=(float)(-(sx*cosRoll-sy*sinRoll));
            head.rotationPointY=-.2f+(float)((neutralY-sx*sinRoll-sy*cosRoll)*brace-.85*pull);
            head.rotationPointZ=-5f+(float)((neutralZ-sz*Math.cos(head.rotateAngleY))*brace+.65*pull);
            abdomen.rotateAngleX=.08f*(float)Math.sin(tick*.23)+(float)(-.16*settle+.11*furl);
            float speed=(mode==EntityCeilingSpider.CRAWL)?(float)Math.min(1,Math.hypot(e.posX-e.prevPosX,e.posZ-e.prevPosZ)*4):0;
            for(int i=0;i<8;i++){
                int side=i<4?-1:1,k=i%4;
                float gait=(float)Math.cos(tick*.72+k*1.3+(side<0?0:Math.PI));
                double front=k<2?reach*(k==0?1:.65):0;
                legs[i].rotateAngleY=(float)(side*(.66-k*.40+.22*furl+.18*front)+gait*.20*speed);
                legs[i].rotateAngleZ=(float)(side*(-.22+.40*dive+.30*furl+.48*front+gait*.20*speed));
                shins[i].rotateAngleZ=(float)(side*(.86-.21*settle+.28*furl-.67*front));
            }
            for(int i=0;i<2;i++){
                tusks[i].rotateAngleX=(float)(.11-.42*settle-.49*dive);
                tusks[i].rotateAngleZ=(i==0?-1:1)*(float)(.055+(mode==EntityCeilingSpider.WARN?.125*EntityCeilingSpider.smooth01(age/6):0));
            }
            root.render(scale*VISUAL_SCALE);
        }
    }
}
