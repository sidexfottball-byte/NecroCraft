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
        private final ModelRenderer root, head, abdomen, thorax;
        private final ModelRenderer[] legs=new ModelRenderer[6], shins=new ModelRenderer[6];
        private final ModelRenderer[] shoulders=new ModelRenderer[2], wrists=new ModelRenderer[2], blades=new ModelRenderer[2];
        private final ModelRenderer[] eyes=new ModelRenderer[4];
        private final ModelRenderer[][] shell=new ModelRenderer[2][4];

        Model(){
            textureWidth=256;textureHeight=512;
            root=group(null,0,24,0);
            thorax=group(root,0,-13,-4);
            box(thorax,DARK,-12,-6,-11,24,12,22);
            box(thorax,RED,-13,-8,-10,26,5,19);
            box(thorax,PLATE,-9,-10,-7,18,3,15);
            box(thorax,EDGE,-3,-11,-9,6,2,18);
            abdomen=group(root,0,-15,10);
            box(abdomen,DARK,-13,-7,-5,26,14,25);
            box(abdomen,RED,-14,-9,-4,28,7,24);
            box(abdomen,PLATE,-11,-12,-1,22,5,20);
            // Stepped overlapping carapace plates, not a smooth or round shell.
            for(int row=0;row<4;row++){
                int z=-5+row*6;
                for(int side:new int[]{-1,1}){
                    ModelRenderer panel=group(abdomen,side*(5+row%2),-10+row%2,z);
                    shell[side<0?0:1][row]=panel;
                    panel.rotateAngleZ=side*.24F;
                    box(panel,row%2==0?RED:PLATE,-5,-2,-2,11,3,7);
                    box(panel,EDGE,-5,-3,-2,11,1,2);
                }
            }
            for(int z=-4;z<17;z+=5){
                box(abdomen,BONE,-1,-13,z,3,2,4);
                box(abdomen,SCAR,2,-12,z+1,2,2,3);
            }
            box(abdomen,RED,-10,-7,19,20,9,4);
            head=group(root,0,-12,-17);
            box(head,DARK,-9,-6,-7,18,12,13);
            box(head,RED,-9,-7,-7,18,3,12);
            box(head,PLATE,-3,-9,-8,6,4,11);
            box(head,EDGE,-1,-9,-9,2,3,9);
            box(head,SCAR,-8,-3,-8,16,7,2);
            for(int side:new int[]{-1,1}){
                box(head,RED,side<0?-10:6,-5,-6,4,9,7);
                box(head,BONE,side<0?-8:5,3,-8,3,6,3);
                box(head,BONE,side<0?-4:2,5,-8,2,4,2);
                int j=side<0?0:2;
                eyes[j]=group(null,side*5,-3,-8.4F);box(eyes[j],EYE,-2,-1,-.3F,4,2,1);
                eyes[j+1]=group(null,side*4,1,-8.6F);box(eyes[j+1],EYE,-1.5F,-1,-.3F,3,2,1);
            }
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                for(int row=0;row<3;row++){
                    int i=sideIndex*3+row;
                    ModelRenderer leg=legs[i]=group(root,side*10,-11,-8+row*9);
                    along(leg,DARK,side,0,17,5,5,0,0);
                    along(leg,RED,side,3,14,6,6,-1,0);
                    along(leg,PLATE,side,10,6,7,7,-1.5F,0);
                    ModelRenderer shin=shins[i]=group(leg,side*17,0,0);
                    box(shin,BONE,-3,-3,-3,6,6,6);
                    along(shin,DARK,side,0,19,4,4,0,0);
                    along(shin,RED,side,1,14,5,5,-.4F,0);
                    along(shin,BONE,side,16,5,5,5,.3F,0);
                }
                ModelRenderer shoulder=shoulders[sideIndex]=group(root,side*9,-13,-15);
                along(shoulder,DARK,side,0,13,6,7,0,0);
                along(shoulder,RED,side,2,12,8,8,-1,0);
                along(shoulder,PLATE,side,5,7,9,9,-2,0);
                ModelRenderer wrist=wrists[sideIndex]=group(shoulder,side*13,0,0);
                box(wrist,BONE,-4,-4,-4,8,8,8);
                box(wrist,SCAR,-3,-3,-4.2F,6,6,1);
                along(wrist,DARK,side,0,13,7,6,0,0);
                along(wrist,RED,side,3,12,9,8,-1,0);
                ModelRenderer blade=blades[sideIndex]=group(wrist,side*12,0,0);
                // Broad claw blade made from connected, tapered cuboids; every
                // blade pivots with its wrist, never floats independently.
                along(blade,RED,side,0,9,8,8,0,0);
                along(blade,PLATE,side,1,8,6,9,-2.2F,.3F);
                along(blade,BONE,side,0,9,6,3,1,-5.4F);
                ModelRenderer mid=group(blade,side*9,.4F,0);
                mid.rotateAngleZ=side*.16F;mid.rotateAngleY=side*.25F;
                along(mid,RED,side,0,8,6,6,0,0);
                along(mid,PLATE,side,0,7,4,6,-2F,.5F);
                along(mid,BONE,side,0,8,5,3,.4F,-4.4F);
                ModelRenderer tip=group(mid,side*8,.4F,0);
                tip.rotateAngleZ=side*.16F;tip.rotateAngleY=side*.28F;
                along(tip,RED,side,0,5,4,4,0,0);
                along(tip,BONE,side,0,7,3,3,.5F,-2.8F);
                along(tip,BONE,side,6,3,2,2,.5F,-2.8F);
                along(tip,BONE,side,9,2,1,1,.7F,-2.8F);
            }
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
            if(spider.mirrored()&&clip==ExecutionerMotion.FEINT){double t=p[0];p[0]=p[1];p[1]=t;t=p[2];p[2]=p[3];p[3]=t;}
            float gait=(float)(Math.min(1,speed*1.3F)*ExecutionerMotion.walkingWeight(clip,elapsed));
            float breath=(float)Math.sin(total*.13)*.22F;
            root.rotationPointY=24+breath+(float)p[4]*2.2F+(float)Math.sin(step*1.2)*gait*.35F;
            root.rotateAngleX=(float)(p[4]*.08);
            root.rotateAngleZ=0;
            abdomen.rotateAngleX=(float)(Math.sin(total*.13)*.017-p[4]*.05);
            head.rotateAngleX=(float)(p[4]*-.06);
            double crack=spider.finisher()?ExecutionerMotion.exposure(clip,elapsed):0;
            for(int sideIndex=0;sideIndex<2;sideIndex++)for(int row=0;row<4;row++){
                int side=sideIndex==0?-1:1;
                ModelRenderer plate=shell[sideIndex][row];
                plate.rotationPointX=(float)(side*(5+row%2+crack*2.0));
                plate.rotateAngleZ=(float)(side*(.24+crack*.42));
            }
            if(spider.deathTime>0){float fall=(float)ExecutionerMotion.smooth(spider.deathTime/20.0);root.rotationPointY+=fall*7;root.rotateAngleZ=fall*.22F;}
            for(int sideIndex=0;sideIndex<2;sideIndex++){
                int side=sideIndex==0?-1:1;
                for(int row=0;row<3;row++){
                    int i=sideIndex*3+row;
                    double wave=step*.82+row*Math.PI*.67+sideIndex*Math.PI;
                    legs[i].rotateAngleY=(float)(side*(.31-row*.46)+Math.sin(wave)*.24*gait);
                    legs[i].rotateAngleZ=(float)(side*(-.55-Math.max(0,Math.cos(wave))*.18*gait));
                    shins[i].rotateAngleZ=(float)(side*(1.31+Math.max(0,Math.cos(wave))*.19*gait));
                }
                double lift=p[sideIndex],spread=p[sideIndex+2];
                shoulders[sideIndex].rotateAngleY=(float)(side*(.78-.50*spread)+Math.sin(step*.65+sideIndex*Math.PI)*.08*gait);
                shoulders[sideIndex].rotateAngleZ=(float)(side*(-.36-.92*lift));
                wrists[sideIndex].rotateAngleY=(float)(side*(.54-.16*spread));
                wrists[sideIndex].rotateAngleZ=(float)(side*(.60+.31*lift));
                blades[sideIndex].rotateAngleY=(float)(side*(.29-.31*spread));
                blades[sideIndex].rotateAngleZ=(float)(side*(.10-.20*lift));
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
