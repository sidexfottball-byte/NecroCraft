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
            box(abdomen,64,16,0,0,0,-7,-6.3f,.04f,14,2,11,0);
            box(abdomen,64,33,0,0,0,-5,-7.35f,3.54f,10,2,5,0);
            // Tiered rump, with a central pair of silk glands. No flat decals.
            box(abdomen,0,80,0,0,0,-5.5f,-3.95f,12.76f,11,7,2,0);
            box(abdomen,32,80,0,0,0,-5.5f,4.7f,.5f,11,1,10,0);
            for (int sign : new int[]{-1,1}) {
                box(abdomen,76,80,0,0,0,sign*1.43f-1,-1.47f,14.61f,2,2,1,0);
                for (int i=0;i<3;i++) {
                    ModelRenderer scute=box(abdomen,90,80,sign*7.51f,-3.2f,1.31f+4.18f*i,-1,-1.5f,-2,2,3,4,0);
                    scute.rotateAngleZ=sign*.29f;
                }
            }
            head=box(root,64,0,0,-.2f,-5,-5,-3,-6,10,6,7,0);
            for(int i=0;i<4;i++){
                float sx=i<2?-1:1;
                box(head,100,0,0,0,0,sx*(i%2==0?1.44f:3.35f)-.5f,-1.58f+(i%2)*.72f,-6.36f,1,1,1,.125f);
            }
            for(int sign:new int[]{-1,1}){
                ModelRenderer brow=box(head,0,96,sign*2.35f,-2.61f,-5.19f,-2,-.5f,-1.5f,4,1,3,0);
                brow.rotateAngleZ=sign*.19f;
                box(head,16,96,0,0,0,sign*4.74f-1,-1.85f,-4.75f,2,4,5,0);
            }
            for(int i=0;i<8;i++){
                int side=i<4?-1:1,k=i%4;
                legs[i]=box(root,0,48,side*5,0,-3+k*3,side<0?-6:0,-1,-1,6,2,2,0);
                // The tibia starts under the knee cap. Different radii keep adjacent faces distinct.
                shins[i]=box(legs[i],24,48,side*5.7f,.1f,0,side<0?-6:0,-1,-1,6,2,2,-.105f);
                box(shins[i],47,48,0,0,0,side*6.28f-1,-.48f,-.5f,2,1,1,0);
                box(shins[i],34,96,0,0,0,-1,-1,-1,2,2,2,k==0?.32f:.22f);
                box(shins[i],46,96,0,0,0,side*4.83f-.5f,-1,-1,1,2,2,-.048f);
                if(k==0)box(legs[i],58,96,0,0,0,side*3.23f-1.5f,-1,-1,3,2,2,.128f);
            }
            for(int i=0;i<2;i++){
                int side=i==0?-1:1;
                tusks[i]=box(head,0,64,side*3.1f,1.1f,-4.7f,-1.5f,-1,-2,3,5,3,0);
                box(tusks[i],22,64,0,0,0,-1-side*.19f,3.8f,-2.3f,2,3,2,0);
                box(tusks[i],40,64,0,0,0,-.5f-side*.56f,6.6f,-2.6f,1,2,1,0);
                box(tusks[i],72,96,0,0,0,-1.5f,.54f,-2,3,1,3,.105f);
            }
        }
        private ModelRenderer box(ModelRenderer parent,int u,int v,float x,float y,float z,float a,float b,float c,int w,int h,int d,float expand){
            ModelRenderer q=new ModelRenderer(this,u,v);q.setRotationPoint(x,y,z);q.addBox(a,b,c,w,h,d,expand);parent.addChild(q);return q;
        }
        private static double ease(double phase,double a,double b){
            return EntityCeilingSpider.smooth01((phase-a)/(b-a));
        }
        // All displacements are local to the rig. The entity, hit and red silk use server motion.
        @Override public void render(Entity entity,float step,float move,float tick,float yaw,float pitch,float scale){
            EntityCeilingSpider e=(EntityCeilingSpider)entity;
            int mode=e.phase();
            double age=e.phaseAge()+Math.max(0,Math.min(1,tick-e.ticksExisted));
            boolean track=mode==EntityCeilingSpider.CRAWL,warn=mode==EntityCeilingSpider.WARN;
            boolean rise=mode==EntityCeilingSpider.CLIMB,fall=mode==EntityCeilingSpider.FALL;
            boolean pinned=mode==EntityCeilingSpider.PINNED,ground=pinned||mode==EntityCeilingSpider.RESET;
            double f=age/EntityCeilingSpider.FALL_TICKS,c=age/EntityCeilingSpider.CLIMB_TICKS;
            double g=age/(pinned?EntityCeilingSpider.PIN_TICKS:EntityCeilingSpider.HIT_RECOVERY_TICKS);
            double telegraph=warn?ease(age/EntityCeilingSpider.WARNING_TICKS,0,.91):fall?1-ease(f,0,.39):0;
            double roll=fall?1-ease(f,0,.78):rise?ease(c,.13,.78):(track||warn)?1:0;
            double seat=ground?ease(age,0,2.4):rise?1-ease(c,0,.24):0;
            double dive=fall?ease(f,.12,.76):ground?1-ease(age,0,2.4):0;
            double anticipation=ground?ease(g,.81,1):rise?1-ease(c,0,.21):0;
            double spring=rise?ease(c,0,.21)*(1-ease(c,.21,.53)):0;
            double tuck=rise?ease(c,.11,.34)*(1-ease(c,.54,.79)):0;
            double catchRoof=rise?ease(c,.63,.87)*(1-ease(c,.87,1)):0;
            double squash=ground?ease(age,0,1.58)*(1-ease(age,1.58,4.52)):0;
            double roof=track||warn?1:fall?1-ease(f,0,.38):rise?ease(c,.67,.95):0;
            double breathe=.18*Math.sin(tick*.29)+.046*Math.sin(tick*.53);
            double py=16+breathe*(1-seat)-1.44*seat+.85*roof+.57*squash-.63*spring-.37*catchRoof;
            root.rotationPointY=(float)(py/VISUAL_SCALE);
            root.rotateAngleZ=(float)(Math.PI*roll);
            root.rotateAngleX=(float)(.168*seat-.117*dive+.16*spring-.042*catchRoof);
            // On the roof the fangs fold backwards, clear of the stone. They open during the roll.
            double fang=.11-.41*seat-.49*dive-.98*roof-.19*tuck;
            double spread=.055+.123*telegraph+.102*spring+.064*dive;
            for(int i=0;i<2;i++){
                tusks[i].rotateAngleX=(float)fang;
                tusks[i].rotateAngleZ=(i==0?-1:1)*(float)spread;
            }
            double brace=pinned?ease(g,.065,.15)*(1-ease(g,.73,.85)):0;
            double shake=brace*(.154*Math.sin((age-7)*.49)+.038*Math.sin((age-7)*.99));
            double neutral=.43*seat-.22*roof-.114*telegraph-.11*catchRoof+.072*squash;
            head.rotateAngleX=(float)(neutral+.046*brace*Math.sin(age*.65)-.22*anticipation-.11*spring);
            head.rotateAngleY=(float)(.84*shake);
            head.rotateAngleZ=(float)(-.62*shake);
            // Correct for the actual paired tips, so struggling does not skid them across the floor.
            double tipY=1.1+(8.6*Math.cos(fang)+2.1*Math.sin(fang))*Math.cos(spread)-.56*Math.sin(spread);
            double tipZ=-4.7+8.6*Math.sin(fang)-2.1*Math.cos(fang);
            double sy=tipY*Math.cos(head.rotateAngleX)-tipZ*Math.sin(head.rotateAngleX);
            double sz=tipY*Math.sin(head.rotateAngleX)+tipZ*Math.cos(head.rotateAngleX);
            double sx=sz*Math.sin(head.rotateAngleY);
            double cosRoll=Math.cos(head.rotateAngleZ),sinRoll=Math.sin(head.rotateAngleZ);
            double neutralY=tipY*Math.cos(neutral)-tipZ*Math.sin(neutral);
            double neutralZ=tipY*Math.sin(neutral)+tipZ*Math.cos(neutral);
            head.rotationPointX=(float)(-(sx*cosRoll-sy*sinRoll));
            head.rotationPointY=-.2f+(float)((neutralY-sx*sinRoll-sy*cosRoll)*brace-.85*anticipation);
            head.rotationPointZ=-5f+(float)((neutralZ-sz*Math.cos(head.rotateAngleY))*brace+.65*anticipation);
            abdomen.rotateAngleX=(float)(.046*Math.sin(tick*.28)-.12*seat+.123*tuck+.06*squash+.067*telegraph);
            double speed=track?Math.min(1,Math.hypot(e.posX-e.prevPosX,e.posZ-e.prevPosZ)*3.1)
                                   *ease(age,0,2.3):0;
            for(int i=0;i<8;i++){
                int side=i<4?-1:1,k=i%4;
                double cycle=tick*.824+k*1.67+(side<0?0:Math.PI);
                double sweep=Math.sin(cycle)*speed,lift=Math.max(0,Math.cos(cycle))*speed;
                double grab=rise?ease(c,.57+k*.047,.78+k*.047)*(1-ease(c,.91,1)):0;
                double rake=(3-k)/3.;
                double upper=-.168+.33*dive+.33*tuck+.21*grab-.078*lift+.085*squash-.065*telegraph;
                double radial=.75-k*.471+.107*tuck+.103*rake*grab+.073*rake*telegraph;
                legs[i].rotateAngleY=(float)(side*radial+sweep*.14);
                legs[i].rotateAngleZ=(float)(side*upper);
                // Solve for a planted foot height under the inverted chassis rather than vibrating
                // through the ceiling. At most one wave of feet leaves the roof at a time.
                double foot=(py-11.2)/VISUAL_SCALE+.13-1.09*lift;
                double dist=(foot-5.7*Math.sin(upper)-.1*Math.cos(upper))/7.28;
                double planted=Math.asin(Math.max(-.93,Math.min(.93,dist)))-upper;
                double folded=.84+.26*tuck-.16*seat-.41*grab+.14*spring;
                shins[i].rotateAngleZ=(float)(side*(folded+(planted-folded)*roof));
            }
            root.render(scale*VISUAL_SCALE);
        }
    }
}
