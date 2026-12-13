package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityCrimsonExecutioner;
import studio.osx2.necrocraft.ExecutionerMotion;
import studio.osx2.necrocraft.NecroCraft;

final class CrimsonExecutionerRenderer extends RenderLiving<EntityCrimsonExecutioner> {
    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/crimson_executioner.png");
    CrimsonExecutionerRenderer(RenderManager manager){super(manager,new Model(),1.15F);}
    @Override protected ResourceLocation getEntityTexture(EntityCrimsonExecutioner entity){return TEXTURE;}
    @Override protected void preRenderCallback(EntityCrimsonExecutioner entity,float partial){GlStateManager.scale(1.15F,1.15F,1.15F);}
    @Override protected float getDeathMaxRotation(EntityCrimsonExecutioner entity){return 0;}

    private static final class Model extends ModelBase {
        private static final int DARK=0, RED=1, PLATE=2, BONE=3, EDGE=4, EYE=5, SCAR=6;
        private final ModelRenderer root, head, abdomen, thorax, core;
        private final ModelRenderer[] legs=new ModelRenderer[6], shins=new ModelRenderer[6];
        private final ModelRenderer[] shoulders=new ModelRenderer[2], wrists=new ModelRenderer[2], blades=new ModelRenderer[2];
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
                    box(half,row%2==0?PLATE:EDGE,inside+1,-6,z,10,2,5);
                    box(half,BONE,side<0?-2:0,-3.5F,z,2,3,4);
                }
            }
            head=group(root,0,-12,-18);
            box(head,DARK,-8,-6,-7,16,12,13);
            box(head,RED,-9,-8,-6,18,2,12);
            box(head,PLATE,-4,-10,-4,8,2,9);
            box(head,SCAR,-7,-2,-8,14,6,1);
            for(int side:new int[]{-1,1}){
                box(head,RED,side<0?-10:8,-5,-5,2,8,7);
                box(head,BONE,side<0?-7:4,4,-8,3,5,3);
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
                    box(shin,BONE,-2.7F,-3,-3,6,6,6);
                    along(shin,RED,side,3,12,5,5,0,0);
                    along(shin,DARK,side,15,2,4,4,0,0);
                    along(shin,BONE,side,17,4,5,4,0,0);
                }
                ModelRenderer shoulder=shoulders[sideIndex]=group(root,side*9,-13,-15);
                along(shoulder,DARK,side,0,4,6,6,0,0);
                along(shoulder,RED,side,4,8,8,8,0,0);
                along(shoulder,PLATE,side,12,2,7,7,0,0);
                ModelRenderer wrist=wrists[sideIndex]=group(shoulder,side*14,0,0);
                box(wrist,BONE,-3.6F,-4,-4,8,8,8);
                along(wrist,RED,side,4,10,7,7,0,0);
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
            box(segment,RED,x,-height/2F,-spine/2F,length,height,spine);
            box(segment,BONE,x,-(height-1)/2F,-spine/2F-edge,length,height-1,edge);
        }
        private ModelRenderer group(ModelRenderer parent,float x,float y,float z){
            ModelRenderer m=new ModelRenderer(this);m.setRotationPoint(x,y,z);if(parent!=null)parent.addChild(m);return m;
        }
        private void box(ModelRenderer parent,int material,float x,float y,float z,int w,int h,int d){
            ModelRenderer m=new ModelRenderer(this,0,material*64);
            m.addBox(x,y,z,w,h,d);parent.addChild(m);
        }
        private void along(ModelRenderer p,int material,int side,int start,int length,int h,int d,float y,float z){
            box(p,material,side>0?start:-start-length,y-h/2F,z-d/2F,length,h,d);
        }
        @Override public void render(Entity entity,float step,float speed,float total,float yaw,float pitch,float scale){
            EntityCrimsonExecutioner spider=(EntityCrimsonExecutioner)entity;
            float partial=MathHelper.clamp(total-spider.ticksExisted,0,1);
            int clip=spider.phase();
            double elapsed=spider.phaseAge()+partial;
            double[] p=ExecutionerMotion.pose(clip,elapsed);
            if(spider.mirrored())ExecutionerMotion.mirror(p);
            float gait=(float)(Math.min(1,speed*1.3F)*ExecutionerMotion.walkingWeight(clip,elapsed));
            double brace=p[ExecutionerMotion.BRACE];
            float breath=(float)Math.sin(total*.13)*.20F;
            root.rotationPointY=24+breath+(float)p[ExecutionerMotion.DIP]*2.5F+(float)Math.sin(step*1.2)*gait*.38F;
            root.rotateAngleX=(float)(p[ExecutionerMotion.BODY_PITCH]*.32);
            root.rotateAngleZ=(float)((p[0]-p[1])*.075);
            abdomen.rotateAngleX=(float)(Math.sin(total*.13)*.018-p[4]*.065);
            head.rotateAngleX=(float)(p[ExecutionerMotion.HEAD_PITCH]*.65);
            double crack=ExecutionerMotion.exposure(clip,elapsed);
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                shell[sideIndex].rotateAngleZ=(float)(side*crack*.92);
                shell[sideIndex].rotationPointX=(float)(side*(12+crack*1.1));
            }
            if(spider.deathTime>0){float fall=(float)ExecutionerMotion.smooth(spider.deathTime/20.0);root.rotationPointY+=fall*7;root.rotateAngleZ=fall*.22F;}
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                for(int row=0;row<3;row++){
                    int i=sideIndex*3+row;
                    double wave=step*.85+row*Math.PI*.67+sideIndex*Math.PI;
                    legs[i].rotateAngleY=(float)(side*(.32-row*.49+(row-1)*brace*.13)+Math.sin(wave)*.27*gait);
                    legs[i].rotateAngleZ=(float)(side*(-.59+brace*.17-Math.max(0,Math.cos(wave))*.19*gait));
                    shins[i].rotateAngleZ=(float)(side*(1.34-brace*.17+Math.max(0,Math.cos(wave))*.21*gait));
                }
                double lift=p[sideIndex],spread=p[sideIndex+2],elbow=p[sideIndex+5],curl=p[sideIndex+7];
                shoulders[sideIndex].rotateAngleY=(float)(side*(.76-.57*spread)+Math.sin(step*.65+sideIndex*Math.PI)*.075*gait);
                shoulders[sideIndex].rotateAngleZ=(float)(side*(-.39-.90*lift));
                wrists[sideIndex].rotateAngleY=(float)(side*(.49-.22*spread+.26*elbow));
                wrists[sideIndex].rotateAngleZ=(float)(side*(.57+.52*elbow+.15*lift));
                blades[sideIndex].rotateAngleY=(float)(side*(.31-.27*spread+.44*curl));
                blades[sideIndex].rotateAngleZ=(float)(side*(.10-.24*lift+.25*elbow));
                edgeJoints[sideIndex][0].rotateAngleY=(float)(side*(.23+.20*curl));
                edgeJoints[sideIndex][1].rotateAngleY=(float)(side*(.29+.14*curl));
                edgeJoints[sideIndex][2].rotateAngleY=(float)(side*(.36+.10*curl));
                for(int j=0;j<3;j++)edgeJoints[sideIndex][j].rotateAngleZ=(float)(side*(.13+.035*j-.04*lift));
            }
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
