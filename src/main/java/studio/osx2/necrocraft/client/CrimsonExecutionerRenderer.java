package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityCrimsonExecutioner;
import studio.osx2.necrocraft.ExecutionerMotion;
import studio.osx2.necrocraft.ExecutionerSeam;
import studio.osx2.necrocraft.ExecutionerParry;
import studio.osx2.necrocraft.NecroCraft;

final class CrimsonExecutionerRenderer extends RenderLiving<EntityCrimsonExecutioner> {
    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/crimson_executioner.png");
    CrimsonExecutionerRenderer(RenderManager manager){super(manager,new Model(),1.15F);}
    @Override protected ResourceLocation getEntityTexture(EntityCrimsonExecutioner entity){return TEXTURE;}
    @Override protected void preRenderCallback(EntityCrimsonExecutioner entity,float partial){GlStateManager.scale(1.15F,1.15F,1.15F);}
    @Override protected void applyRotations(EntityCrimsonExecutioner entity,float time,float yaw,float partial){
        if(entity.phase()==ExecutionerMotion.SWEEP&&entity.deathTime==0)
            yaw=entity.sweepFacing()+(float)ExecutionerMotion.spin(ExecutionerMotion.SWEEP,entity.phaseAge()+partial)*(entity.mirrored()?-1:1);
        if(entity.phase()>=ExecutionerParry.HOLD&&entity.deathTime==0)
            yaw=entity.sweepFacing()+(float)ExecutionerMotion.spin(ExecutionerMotion.SWEEP,entity.lockAge())*(entity.mirrored()?-1:1);
        super.applyRotations(entity,time,yaw,partial);
    }
    @Override protected float getDeathMaxRotation(EntityCrimsonExecutioner entity){return 0;}

    private static final double PIXEL=1.15/16;
    private static double lerp(double previous,double current,double partial){return previous+(current-previous)*partial;}
    private static double[] seam(EntityCrimsonExecutioner entity){
        BlockPos at=entity.jamSeamEdge();
        return ExecutionerSeam.point(at.getX(),at.getY(),at.getZ(),entity.jamSeamCode());
    }
    @Override public void doRender(EntityCrimsonExecutioner entity,double x,double y,double z,float yaw,float partial){
        super.doRender(entity,x,y,z,yaw,partial);
        ExecutionerSwordPose.render(entity,x,y,z,partial);
        if(entity.phase()!=ExecutionerMotion.JAMMED||entity.isInvisible()||!entity.hasJamFloor())return;
        double age=entity.phaseAge()+partial;
        float visible=(float)(ExecutionerMotion.smooth(age/2)*(1-ExecutionerMotion.smooth((age-36)/8)));
        if(visible<=0)return;
        double[] p=seam(entity);
        double px=x+p[0]-lerp(entity.lastTickPosX,entity.posX,partial);
        double py=y+p[1]-lerp(entity.lastTickPosY,entity.posY,partial);
        double pz=z+p[2]-lerp(entity.lastTickPosZ,entity.posZ,partial);
        boolean xEdge=(entity.jamSeamCode()&1)==0;
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA,GL11.GL_ONE,GL11.GL_ZERO);
        GlStateManager.depthMask(false);
        try{
            groove(px,py+.005,pz,xEdge,.115,.39,42,38,38,(int)(145*visible));
            groove(px,py+.008,pz,xEdge,.071,.32,17,14,17,(int)(214*visible));
        }finally{
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
        }
    }
    private static void groove(double x,double y,double z,boolean xEdge,double w,double length,int r,int g,int b,int a){
        Tessellator t=Tessellator.getInstance();
        BufferBuilder buf=t.getBuffer();
        buf.begin(GL11.GL_TRIANGLE_FAN,DefaultVertexFormats.POSITION_COLOR);
        groovePoint(buf,x,y,z,xEdge,0,0,r,g,b,a);
        groovePoint(buf,x,y,z,xEdge,0,-length,r,g,b,0);
        groovePoint(buf,x,y,z,xEdge,w*.75,-length*.53,r,g,b,a);
        groovePoint(buf,x,y,z,xEdge,w,-length*.05,r,g,b,a);
        groovePoint(buf,x,y,z,xEdge,w*.40,length*.56,r,g,b,a);
        groovePoint(buf,x,y,z,xEdge,0,length,r,g,b,0);
        groovePoint(buf,x,y,z,xEdge,-w*.82,length*.54,r,g,b,a);
        groovePoint(buf,x,y,z,xEdge,-w,length*.02,r,g,b,a);
        groovePoint(buf,x,y,z,xEdge,-w*.34,-length*.58,r,g,b,a);
        groovePoint(buf,x,y,z,xEdge,0,-length,r,g,b,0);
        t.draw();
    }
    private static void groovePoint(BufferBuilder buf,double x,double y,double z,boolean xEdge,
                                    double across,double along,int r,int g,int b,int a){
        buf.pos(x+(xEdge?across:along),y,z+(xEdge?along:across)).color(r,g,b,a).endVertex();
    }

    private static final class Model extends ModelBase {
        private static final int DARK=0, RED=1, PLATE=2, BONE=3, EDGE=4, EYE=5, SCAR=6;
        private final ModelRenderer root, head, abdomen, thorax, core;
        private final ModelRenderer[] legs=new ModelRenderer[6], shins=new ModelRenderer[6];
        private final ModelRenderer[] shoulders=new ModelRenderer[2], wrists=new ModelRenderer[2], blades=new ModelRenderer[2];
        private final ModelRenderer[] plates=new ModelRenderer[2], cracks=new ModelRenderer[2];
        private final ModelRenderer[] eyes=new ModelRenderer[4];
        private final ModelRenderer[] shell=new ModelRenderer[2];
        private final ModelRenderer[][] edgeJoints=new ModelRenderer[2][3];

        Model(){
            textureWidth=256;textureHeight=512;
            root=group(null,0,24,0);
            // Separate shell, thorax and mouth; use individual non-coplanar
            // segments instead of several boxes on the same surface.
            thorax=group(root,0,-14,-7);
            box(thorax,DARK,-11,-6,-10,22,12,20);
            box(thorax,RED,-12,-10,-9,24,4,18);
            box(thorax,EDGE,-9,-12,-6,18,2,12);
            abdomen=group(root,0,-16,11);
            box(abdomen,DARK,-13,-5,-7,26,14,26);
            box(abdomen,RED,-11,-2,19,22,9,3);
            core=group(abdomen,0,-6,4);
            box(core,SCAR,-5,-5,-6,10,5,16);
            box(core,EYE,-3,-6,-4,6,2,12);
            box(core,BONE,-1,-7,-2,2,1,8);
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                ModelRenderer half=shell[sideIndex]=group(abdomen,side*12,-7,0);
                float inside=side<0?0:-12;
                // One solid shell half; separated top ridges have real seams.
                box(half,RED,inside,-4,-7,12,6,26);
                for(int row=0;row<4;row++){
                    int z=-6+row*6;
                    box(half,PLATE,inside+1,-6,z,10,2,5);
                    float ridge=side<0?6-row:3+row;
                    box(half,EDGE,ridge,-6.8F,z+0.5F,3,1,4);
                    box(half,RED,ridge+0.5F,-7.55F,z+1,2,1,3);
                    if(row<3){
                        box(half,DARK,side<0?-1:9,-6.2F,z+.4F,4,3,4);
                        box(half,BONE,side<0?-1:11,-7.8F,z+1.4F,2,2,2);
                    }
                    box(half,BONE,side<0?-2:0,-3.5F,z,2,3,4);
                }
            }
            head=group(root,0,-12,-18);
            box(head,DARK,-8,-6,-7,16,12,13);
            box(head,RED,-9,-8,-6,18,2,12);
            box(head,PLATE,-4,-10,-4,8,2,9);
            box(head,PLATE,-2,-8.6F,-9.6F,4,6,6);
            box(head,EDGE,-1,-8.9F,-9.95F,2,5,3);
            box(head,EYE,-.5F,-4.1F,-10,1,2,1);
            box(head,SCAR,-7,-2,-8,14,6,1);
            for(int side:new int[]{-1,1}){
                box(head,RED,side<0?-10:8,-5,-5,2,8,7);
                // The hood splits around four eyes, leaving the pupils unobscured.
                box(head,PLATE,side<0?-9:5,-7,-9,4,3,4);
                box(head,PLATE,side<0?-5:2,-6.6F,-9.3F,3,3,4);
                box(head,EDGE,side<0?-8:6,-7.7F,-8.6F,2,1,3);
                box(head,PLATE,side<0?-9:6,-1.7F,-8.5F,3,5,3);
                box(head,RED,side<0?-8:5,2.4F,-9.2F,3,3,4);
                box(head,BONE,side<0?-7.7F:4.7F,5.25F,-9,3,3,3);
                box(head,BONE,side<0?-6.65F:4.65F,8.25F,-9.4F,2,2,2);
                box(head,BONE,side<0?-5.25F:4.25F,10.25F,-9.1F,1,1,2);
                box(head,BONE,side<0?-3:1,5,-8.1F,2,3,2);
                int j=side<0?0:2;
                eyes[j]=group(null,side*5,-3,-8.45F);box(eyes[j],EYE,-2,-1,-.3F,4,2,1);
                eyes[j+1]=group(null,side*4,1,-8.65F);box(eyes[j+1],EYE,-1.5F,-1,-.3F,3,2,1);
            }
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                for(int row=0;row<3;row++){
                    int i=sideIndex*3+row;
                    ModelRenderer leg=legs[i]=group(root,side*11,-12,-8+row*9);
                    along(leg,DARK,side,0,4,5,5,0,0);
                    along(leg,RED,side,4,10,6,5,0,0);
                    along(leg,PLATE,side,14,3,5,5,0,0);
                    ModelRenderer shin=shins[i]=group(leg,side*17,0,0);
                    box(shin,PLATE,-3,-3.3F,-3.5F,6,7,7);
                    along(shin,EDGE,side,0,2,8,6,-.5F,.1F);
                    along(shin,PLATE,side,4,7,6,6,0,0);
                    along(shin,RED,side,3,12,5,5,0,0);
                    along(shin,DARK,side,15,2,4,4,0,0);
                    along(shin,BONE,side,17,4,5,4,0,0);
                }
                ModelRenderer shoulder=shoulders[sideIndex]=group(root,side*9,-13,-15);
                along(shoulder,DARK,side,0,4,6,6,0,0);
                along(shoulder,RED,side,4,8,8,8,0,0);
                along(shoulder,PLATE,side,12,2,7,7,0,0);
                ModelRenderer wrist=wrists[sideIndex]=group(shoulder,side*14,0,0);
                // Reinforced split shoulder and fluted gauntlets.
                along(shoulder,PLATE,side,3,8,10,10,-1.15F,0);
                along(shoulder,EDGE,side,5,3,11,11,-1.25F,0);
                along(shoulder,DARK,side,4,6,3,6,-6.4F,0);
                along(shoulder,BONE,side,6,3,3,3,-8.5F,0);
                box(wrist,PLATE,-4,-4.5F,-4.5F,8,9,9);
                along(wrist,EDGE,side,0,2,10,10,0,0);
                // Keep the approved vambrace exactly where it was. It is the detachable
                // plate; its original red core becomes visible when it breaks.
                ModelRenderer plate=plates[sideIndex]=group(wrist,0,0,0);
                along(plate,PLATE,side,5,7,8,8,0,0);
                along(plate,EDGE,side,6,5,2,2,-3.8F,-3.65F);
                along(plate,BONE,side,8,2,3,3,-4.8F,.5F);
                along(wrist,RED,side,4,10,7,7,0,0);
                // Reveal a hairline fault only in the counter-window at the server plate point.
                ModelRenderer split=cracks[sideIndex]=group(plate,0,0,0);
                box(split,EYE,side*8.46F-.5F,-5.84F,-1.62F,1,2,1);
                box(split,EYE,side*7.64F-.5F,-5.14F,-2.53F,1,2,1);
                box(split,EYE,side*7.22F-.5F,-5.01F,-3.44F,1,2,1);
                ModelRenderer blade=blades[sideIndex]=group(wrist,side*14,0,0);
                // Ivory edge and steel-red spine share an edge, not a face.
                // Independent segments curve at their own pivots; the cutting
                // edge is continuously visible on the inward side of the claw.
                bladeSection(blade,side,9,7,7,3);
                ModelRenderer mid=edgeJoints[sideIndex][0]=group(blade,side*9,0,0);
                bladeSection(mid,side,8,6,6,3);
                ModelRenderer tip=edgeJoints[sideIndex][1]=group(mid,side*8,0,0);
                bladeSection(tip,side,6,4,4,3);
                ModelRenderer point=edgeJoints[sideIndex][2]=group(tip,side*6,0,0);
                bladeSection(point,side,4,2,2,2);
            }
        }
        private void bladeSection(ModelRenderer segment,int side,int length,int height,int spine,int edge){
            float x=side>0?0:-length;
            if(height>3){
                along(segment,PLATE,side,1,length-2, height+1,spine-1,0,1.3F);
                along(segment,EDGE,side,2,length-4,2,2,0,spine/2F+1);
            }
            box(segment,RED,x,-height/2F,-spine/2F,length,height,spine);
            box(segment,BONE,x,-(height-1)/2F,-spine/2F-edge,length,height-1,edge);
        }
        private ModelRenderer group(ModelRenderer parent,float x,float y,float z){
            ModelRenderer m=new ModelRenderer(this);m.setRotationPoint(x,y,z);if(parent!=null)parent.addChild(m);return m;
        }
        private static int tile(int material,int w,int h,int d){
            switch(material*1000000+w*10000+h*100+d){
                case 261426: return 257;
                case 221220: return 363;
                case 1120626: return 11009;
                case 161213: return 11087;
                case 1240418: return 11147;
                case 4031111: return 11233;
                case 6100516: return 19713;
                case 2081010: return 19767;
                case 4021010: return 19805;
                case 2080909: return 19831;
                case 1080808: return 19867;
                case 2070808: return 19901;
                case 1020807: return 19933;
                case 1180212: return 25601;
                case 4180212: return 25663;
                case 5060212: return 25725;
                case 1100707: return 25763;
                case 1090707: return 25799;
                case 2060707: return 29697;
                case 2070806: return 29725;
                case 2020707: return 29753;
                case 4020806: return 29773;
                case 1220903: return 29791;
                case 1080606: return 29843;
                case 2070606: return 29873;
                case 2060705: return 29901;
                case 40606: return 29925;
                case 2040606: return 33793;
                case 2080209: return 33815;
                case 1100605: return 33851;
                case 1120505: return 33883;
                case 40505: return 33919;
                case 2030505: return 33939;
                case 60306: return 33957;
                case 3090603: return 33983;
                case 3020108: return 34009;
                case 3040504: return 34031;
                case 3080503: return 37377;
                case 1060404: return 37401;
                case 2040503: return 37423;
                case 20404: return 37439;
                case 2030503: return 37453;
                case 4020503: return 37467;
                case 2100205: return 37479;
                case 6140601: return 37511;
                case 40304: return 37543;
                case 2040304: return 37561;
                case 1030304: return 37579;
                case 2030304: return 37595;
                case 3020304: return 37611;
                case 3060303: return 39937;
                case 3030303: return 39957;
                case 3020303: return 39971;
                case 4030104: return 39983;
                case 3020302: return 39999;
                case 4050202: return 40009;
                case 1040202: return 40025;
                case 4040202: return 40039;
                case 1020103: return 40053;
                case 4020103: return 40065;
                case 3020202: return 40077;
                case 4020202: return 40087;
                case 3040102: return 40097;
                case 5040201: return 40111;
                case 5030201: return 40123;
                case 3010102: return 40133;
                case 5010201: return 40141;
                default: throw new IllegalArgumentException("Unmapped carapace tile");
            }
        }
        private void box(ModelRenderer parent,int material,float x,float y,float z,int w,int h,int d){
            int tile=tile(material,w,h,d);
            ModelRenderer m=new ModelRenderer(this,tile%256,tile/256);
            m.addBox(x,y,z,w,h,d);parent.addChild(m);
        }
        private void along(ModelRenderer p,int material,int side,int start,int length,int h,int d,float y,float z){
            box(p,material,side>0?start:-start-length,y-h/2F,z-d/2F,length,h,d);
        }
        // RenderLiving shares a single model across the room. Keep per-spider snapshots
        // of secondary bones only: never drag an active edge off its collision/QTE spline.
        private final java.util.WeakHashMap<EntityCrimsonExecutioner,float[]> transitions=new java.util.WeakHashMap<>();
        private final ModelRenderer[] soft=new ModelRenderer[15];
        private void blendSupports(EntityCrimsonExecutioner spider,int clip,float now){
            if(soft[0]==null){
                soft[0]=head;soft[1]=thorax;soft[2]=abdomen;
                System.arraycopy(legs,0,soft,3,6);System.arraycopy(shins,0,soft,9,6);
            }
            final int size=6*soft.length;
            float[] h=transitions.get(spider);
            if(h==null||now<h[1]||now-h[1]>4){
                h=new float[3+2*size];h[0]=clip;h[2]=now-10;transitions.put(spider,h);
            }else if(h[0]!=clip){
                System.arraycopy(h,3,h,3+size,size);
                h[2]=now;h[0]=clip;
            }
            h[1]=now;
            for(int i=0;i<soft.length;i++){
                ModelRenderer b=soft[i];int p=3+i*6;
                h[p]=b.rotateAngleX;h[p+1]=b.rotateAngleY;h[p+2]=b.rotateAngleZ;
                h[p+3]=b.rotationPointX;h[p+4]=b.rotationPointY;h[p+5]=b.rotationPointZ;
                double duration=clip==ExecutionerParry.HOLD?2.45:clip==ExecutionerMotion.JAMMED?1.64:
                        clip==ExecutionerParry.RECOIL||clip==ExecutionerParry.BREAK?1.24:1.04;
                double mix=ExecutionerParry.flow((now-h[2])/(duration+(i==2?.4:i>2?.15:0)));
                if(mix>=1)continue;
                for(int d=0;d<6;d++){
                    double delta=h[p+d]-h[p+size+d];
                    if(d<3)delta=Math.atan2(Math.sin(delta),Math.cos(delta));
                    h[p+d]=(float)(h[p+size+d]+mix*delta);
                }
                b.rotateAngleX=h[p];b.rotateAngleY=h[p+1];b.rotateAngleZ=h[p+2];
                b.rotationPointX=h[p+3];b.rotationPointY=h[p+4];b.rotationPointZ=h[p+5];
            }
        }
        // Symmetric samples round off the stopped tangents in the free arm's
        // recovery. Active and near-active intervals, seam pin and sword IK bypass this.
        private static double[] freeArm(int clip,double age,int side,boolean mirror,boolean planted){
            double[] pose=ExecutionerMotion.arm(clip,ExecutionerBodyMotion.armAge(clip,age,planted),side,mirror);
            if(clip<=0||clip>=ExecutionerParry.HOLD||clip==ExecutionerMotion.SWEEP||planted)return pose;
            double radius=Math.min(.87,Math.min(age,ExecutionerMotion.DURATION[clip]-age));
            if(radius<=0)return pose;
            if(ExecutionerMotion.active(clip,age,side,mirror))return pose;
            for(int i=1;i<=4;i++){
                double probe=radius*i/4;
                if(ExecutionerMotion.active(clip,age-probe,side,mirror)||ExecutionerMotion.active(clip,age+probe,side,mirror)){
                    radius=Math.max(0,probe-radius/4);break;
                }
            }
            if(radius<=0)return pose;
            double[] earlier=ExecutionerMotion.arm(clip,age-radius,side,mirror);
            double[] later=ExecutionerMotion.arm(clip,age+radius,side,mirror);
            for(int j=0;j<pose.length;j++)pose[j]+=.225*(earlier[j]+later[j]-2*pose[j]);
            return pose;
        }
        @Override public void render(Entity entity,float step,float speed,float total,float yaw,float pitch,float scale){
            EntityCrimsonExecutioner spider=(EntityCrimsonExecutioner)entity;
            float partial=MathHelper.clamp(total-spider.ticksExisted,0,1);
            int clip=spider.phase();
            double elapsed=spider.phaseAge()+partial;
            boolean locking=clip>=ExecutionerParry.HOLD;
            float gait=locking?0:(float)(Math.min(1,speed*1.3F)*ExecutionerMotion.walkingWeight(clip,elapsed));
            double brace=locking ? (clip==ExecutionerParry.HOLD?.85:.85*(1-ExecutionerParry.flow((elapsed-(clip==ExecutionerParry.RECOIL?13:4))/(clip==ExecutionerParry.RECOIL?16:8))))
                    :ExecutionerMotion.brace(clip,elapsed);
            boolean jammed=clip==ExecutionerMotion.JAMMED;
            double push=clip==ExecutionerParry.RECOIL?ExecutionerParry.releaseCarry(elapsed,1.05):0;
            double rearCarry=clip==ExecutionerParry.RECOIL?ExecutionerParry.releaseCarry(elapsed,2.4):0;
            double hold=locking?spider.lockPressure(elapsed):0;
            double beat=clip==ExecutionerParry.HOLD?spider.lockBeatRebound(elapsed):0;
            double buckle=clip==ExecutionerParry.RECOIL?ExecutionerParry.recoilWeight(elapsed):0;
            boolean sweeping=clip==ExecutionerMotion.SWEEP&&spider.deathTime==0;
            double exitAge=sweeping?elapsed-ExecutionerMotion.DURATION[ExecutionerMotion.SWEEP]
                    :spider.leavingSweep()&&spider.deathTime==0?elapsed:99;
            double returnWeight=ExecutionerWeight.blendIntoWalk(exitAge);
            double carry=sweeping?ExecutionerWeight.carry(elapsed):0;
            double armor=sweeping?ExecutionerWeight.armor(elapsed):0;
            double slip=jammed?ExecutionerWeight.slip(elapsed):0;
            int plantedSide=spider.mirrored()?1:0;
            int pullSign=plantedSide==0?-1:1;
            double strain=jammed?ExecutionerBodyMotion.strain(elapsed):0;
            double release=jammed?ExecutionerBodyMotion.release(elapsed):0;
            double retreat=jammed?ExecutionerBodyMotion.retreat(elapsed):0;
            double windup=ExecutionerBodyMotion.windup(clip,elapsed);
            double whip=ExecutionerBodyMotion.whip(clip,elapsed);
            // This root translation only runs while no blade can hit. The
            // planted shoulder cancels it until the blade begins to release.
            root.rotationPointY=24;
            root.rotationPointZ=(float)retreat;
            root.rotateAngleX=0;root.rotateAngleZ=0;
            thorax.rotateAngleX=(float)(brace*.075*Math.sin(elapsed*.55)-.18*windup+.23*whip-.12*strain-.23*release+.14*slip+.09*carry+.065*returnWeight+.32*hold-.16*beat-.26*push-.20*buckle);
            thorax.rotateAngleY=(float)(pullSign*(-.20*windup+.16*whip+.065*strain+.31*carry+.27*hold-.21*beat-.32*push-.29*buckle));
            abdomen.rotateAngleX=(float)(Math.sin(total*.13)*.018+brace*.06-.08*windup+.12*whip-.075*strain-.12*release+.12*slip+.14*armor+.16*hold-.14*rearCarry-.13*buckle);
            abdomen.rotateAngleY=(float)(pullSign*(-.11*windup+.09*whip+.06*strain+.40*armor+.17*hold-.29*rearCarry-.21*buckle));
            head.rotateAngleX=(float)(clip==ExecutionerMotion.FEINT?.32*Math.sin(Math.PI*ExecutionerMotion.smooth(elapsed/10))
                    :brace*.04+.15*strain-.26*release+.10*whip+.22*slip+.22*hold-.36*buckle);
            head.rotateAngleY=(float)(pullSign*(.08*windup+.11*strain-.10*release));
            head.rotationPointX=0;head.rotationPointZ=-18;
            double gaze=spider.deathTime==0?ExecutionerGaze.weight(clip,elapsed):0;
            if(gaze>0){
                Entity player=spider.world.getEntityByID(spider.lockPlayer());
                if(player instanceof net.minecraft.entity.player.EntityPlayer&&player.isEntityAlive()){
                    // Use the identical captured facing as applyRotations. The
                    // head joint can turn without moving either weapon anchor.
                    double facing=spider.sweepFacing()+ExecutionerMotion.spin(ExecutionerMotion.SWEEP,spider.lockAge())*(spider.mirrored()?-1:1);
                    double dx=lerp(player.lastTickPosX-spider.lastTickPosX,player.posX-spider.posX,partial);
                    double dy=lerp(player.lastTickPosY-spider.lastTickPosY,player.posY-spider.posY,partial)+player.getEyeHeight();
                    double dz=lerp(player.lastTickPosZ-spider.lastTickPosZ,player.posZ-spider.posZ,partial);
                    double[] at=ExecutionerGaze.aim(facing,dx,dy,dz,gaze);
                    head.rotationPointX=(float)(at[2]/ExecutionerGaze.PIXEL);
                    head.rotationPointZ=(float)(-18-at[3]/ExecutionerGaze.PIXEL);
                    head.rotateAngleY+=(float)(MathHelper.wrapDegrees(Math.toDegrees(at[0]-head.rotateAngleY))*Math.PI/180*gaze);
                    head.rotateAngleX+=(float)((at[1]-head.rotateAngleX)*gaze);
                }
            }
            // Secondary mass lags the shoulder. An anchored claw is not moved by any of these offsets.
            double lag=jammed?ExecutionerBodyMotion.strain(elapsed-.88):0;
            double rebound=jammed?ExecutionerBodyMotion.release(elapsed-.72):0;
            double follow=clip==ExecutionerParry.RECOIL?ExecutionerParry.recoilWeight(elapsed-.9):0;
            double collapse=clip==ExecutionerParry.BREAK?ExecutionerParry.swordRebound(elapsed):0;
            double breath=Math.sin(total*.178)*.23*(1-.80*brace);
            thorax.rotationPointY=(float)(-14+breath+.66*hold-.54*beat-.95*strain+1.12*slip-1.42*buckle+.83*collapse);
            thorax.rotationPointZ=(float)(-7-.65*hold+.78*beat+.54*strain-.72*collapse);
            abdomen.rotationPointY=(float)(-16+.62*breath-.98*lag+.71*rebound-.92*follow);
            abdomen.rotationPointZ=(float)(11+.78*lag+1.23*follow-.55*rebound);
            abdomen.rotateAngleZ=(float)(pullSign*(.09*lag-.095*rebound-.068*follow+.075*collapse));
            head.rotationPointY=(float)(-12+(1-gaze)*(.38*breath+.71*strain-1.16*release+.88*collapse));
            double crack=Math.max(push,ExecutionerMotion.exposure(clip,elapsed));
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                shell[sideIndex].rotateAngleZ=(float)(side*crack*.92);
                shell[sideIndex].rotateAngleY=(float)(pullSign*.11*armor);
                shell[sideIndex].rotationPointX=(float)(side*(12+crack*1.1));
            }
            if(spider.deathTime>0){float fall=(float)ExecutionerMotion.smooth(spider.deathTime/20.0);root.rotationPointY+=fall*7;root.rotateAngleZ=fall*.22F;}
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                for(int row=0;row<3;row++){
                    int i=sideIndex*3+row;
                    double wave=step*.85+row*Math.PI*.67+sideIndex*Math.PI;
                    double support=(.08+.05*row)*strain*(sideIndex==plantedSide?.75:1);
                    legs[i].rotationPointZ=(float)(-8+row*9-(jammed?ExecutionerBodyMotion.footCompensation(elapsed,row):0));
                    legs[i].rotateAngleY=(float)(side*(.32-row*.49+(row-1)*(brace*.13+support*.55))+Math.sin(wave)*.27*gait);
                    legs[i].rotateAngleZ=(float)(side*(-.59+brace*.17-(Math.max(0,Math.cos(wave))*Math.max(0,Math.cos(wave)))*.19*gait+support));
                    shins[i].rotateAngleZ=(float)(side*(1.34-brace*.17+(Math.max(0,Math.cos(wave))*Math.max(0,Math.cos(wave)))*.21*gait-support*1.10));
                    if(locking){
                        // Compression loads the far feet. On release the rear
                        // pair step first, then the middle and front catch up.
                        double stepOut=clip==ExecutionerParry.RECOIL?ExecutionerParry.catchStep(row,sideIndex==plantedSide,elapsed):0;
                        double footSet=clip==ExecutionerParry.RECOIL?ExecutionerParry.footSet(row,sideIndex==plantedSide,elapsed):0;
                        double[] foot=ExecutionerWeight.foot(side,legs[i].rotateAngleY,legs[i].rotateAngleZ,shins[i].rotateAngleZ);
                        foot[0]+=side*(1.9*hold+1.2*buckle+2.2*footSet);
                        foot[1]-=4.5*stepOut;
                        foot[2]+=((row-1)*2.1)*hold+4.4*footSet;
                        double[] pose=ExecutionerWeight.solve(side,foot);
                        legs[i].rotateAngleY=(float)pose[0];
                        legs[i].rotateAngleZ=(float)pose[1];
                        shins[i].rotateAngleZ=(float)pose[2];
                    }
                    if(sweeping){
                        final boolean anchor=sideIndex!=plantedSide&&row==2;
                        double[] pose=ExecutionerWeight.sweepLeg(side,row,elapsed,spider.mirrored(),anchor,
                                legs[i].rotateAngleY,legs[i].rotateAngleZ,shins[i].rotateAngleZ);
                        legs[i].rotateAngleY=(float)pose[0];
                        legs[i].rotateAngleZ=(float)pose[1];
                        shins[i].rotateAngleZ=(float)pose[2];
                    }
                    if(returnWeight>0){
                        double[] pose=ExecutionerWeight.exitLeg(side,row,sideIndex==plantedSide,exitAge,
                                legs[i].rotateAngleY,legs[i].rotateAngleZ,shins[i].rotateAngleZ);
                        legs[i].rotateAngleY=(float)pose[0];
                        legs[i].rotateAngleZ=(float)pose[1];
                        shins[i].rotateAngleZ=(float)pose[2];
                    }
                    if(jammed&&sideIndex!=plantedSide&&row==2&&slip>0){
                        double[] foot=ExecutionerWeight.foot(side,legs[i].rotateAngleY,legs[i].rotateAngleZ,shins[i].rotateAngleZ);
                        foot[1]-=2.15*slip;
                        foot[2]+=6.2*slip;
                        double[] pose=ExecutionerWeight.solve(side,foot);
                        legs[i].rotateAngleY=(float)pose[0];
                        legs[i].rotateAngleZ=(float)pose[1];
                        shins[i].rotateAngleZ=(float)pose[2];
                    }
                }
                boolean planted=jammed&&sideIndex==plantedSide;
                shoulders[sideIndex].rotationPointZ=(float)(-15-(planted?ExecutionerBodyMotion.shoulderCompensation(elapsed):0));
                double[] arm=freeArm(clip,elapsed,sideIndex,spider.mirrored(),planted);
                if(sweeping)arm=spider.sweepingArm(clip,elapsed,sideIndex);
                plates[sideIndex].showModel=!spider.plateBroken(sideIndex);
                cracks[sideIndex].showModel=spider.plateExposed(sideIndex);
                if(locking)arm=ExecutionerParry.arm(clip,elapsed,sideIndex,spider.mirrored(),spider.lockAge(),spider.lockEdge(),spider.lockTarget(elapsed),spider.shortSweep());
                if(planted&&spider.hasJamFloor()){
                    double influence=ExecutionerSeam.influence(elapsed);
                    if(influence>0){
                        double[] p=seam(spider);
                        double dx=p[0]-lerp(spider.lastTickPosX,spider.posX,partial);
                        double dz=p[2]-lerp(spider.lastTickPosZ,spider.posZ,partial);
                        double facing=Math.toRadians(spider.prevRenderYawOffset+
                                partial*MathHelper.wrapDegrees(spider.renderYawOffset-spider.prevRenderYawOffset));
                        double c=Math.cos(facing),s=Math.sin(facing);
                        double[] target={dx*c+dz*s,p[1]-lerp(spider.lastTickPosY,spider.posY,partial)-ExecutionerSeam.DEPTH,
                                -dx*s+dz*c+(retreat-ExecutionerBodyMotion.shoulderCompensation(elapsed))*PIXEL};
                        arm=ExecutionerSeam.pin(arm,sideIndex,target,influence);
                    }
                }
                shoulders[sideIndex].rotateAngleY=(float)(side*arm[0]);
                shoulders[sideIndex].rotateAngleZ=(float)(side*arm[1]);
                wrists[sideIndex].rotateAngleY=(float)(side*arm[2]);
                wrists[sideIndex].rotateAngleZ=(float)(side*arm[3]);
                blades[sideIndex].rotateAngleY=(float)(side*arm[4]);
                blades[sideIndex].rotateAngleZ=(float)(side*arm[5]);
                for(int j=0;j<3;j++){
                    edgeJoints[sideIndex][j].rotateAngleY=(float)(side*arm[6]);
                    edgeJoints[sideIndex][j].rotateAngleZ=(float)(side*arm[7]);
                }
            }
            blendSupports(spider,clip,total);
            root.render(scale);
            // Eyes are local to the same head joint and remain emissive under dungeon lighting.
            GlStateManager.pushMatrix();
            float lightX=OpenGlHelper.lastBrightnessX,lightY=OpenGlHelper.lastBrightnessY;
            GL11.glPushAttrib(GL11.GL_LIGHTING_BIT);
            try{
                root.postRender(scale);head.postRender(scale);
                if(!spider.isInvisible()){GL11.glDisable(GL11.GL_LIGHTING);OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);}
                for(ModelRenderer eye:eyes)eye.render(scale);
            }finally{
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lightX,lightY);
                GL11.glPopAttrib();GlStateManager.popMatrix();
            }
        }
    }
}
