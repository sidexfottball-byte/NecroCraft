package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import studio.osx2.necrocraft.StitchSweep;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityCrimsonStitcher;

final class CrimsonStitcherRenderer extends RenderLiving<EntityCrimsonStitcher> {
    private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/crimson_stitcher.png");
    CrimsonStitcherRenderer(RenderManager m){super(m,new StitchModel(),.72F);}
    @Override protected ResourceLocation getEntityTexture(EntityCrimsonStitcher e){return SKIN;}
    @Override protected float getDeathMaxRotation(EntityCrimsonStitcher e){return 71;}

    @Override protected void applyRotations(EntityCrimsonStitcher e,float time,float yaw,float partial) {
        super.applyRotations(e,time,e.role()<0?yaw:0,partial);
    }

    private static final class StitchModel extends ModelBase {
        private final ModelRenderer root,thorax,head,tail;
        private final ModelRenderer[] legs=new ModelRenderer[6], knees=new ModelRenderer[6];
        private final ModelRenderer[] arms=new ModelRenderer[2], needles=new ModelRenderer[2];
        StitchModel(){
            textureWidth=128;textureHeight=128;
            root=new ModelRenderer(this);
            thorax=piece(root,0,0,0,0,0,-6,-3,-5,12,6,11);
            head=piece(thorax,0,20,0,-.8F,-6,-5,-3,-5,10,6,6);
            piece(head,44,21,0,0,0,-4,-1,-5.7F,2,2,1);
            piece(head,44,21,0,0,0,2,-1,-5.7F,2,2,1);
            piece(head,52,21,0,0,0,-1,-2,-5.7F,2,1,1);
            piece(head,62,20,0,0,0,-4,1,-6,2,3,2);
            piece(head,62,20,0,0,0,2,1,-6,2,3,2);
            tail=piece(root,0,36,0,-.4F,4,-8,-4,0,16,8,13);
            piece(tail,62,34,0,0,0,-6,-5,1,12,2,5);
            piece(tail,62,34,0,0,0,-6,-5,7,12,2,4);
            piece(tail,52,48,0,0,0,-5,-2,12,10,4,4);
            piece(tail,44,21,0,0,0,-2,-1,15,4,2,2);
            for(int i=0;i<6;i++){
                int side=i<3?-1:1, k=i%3, x=side<0?-1:0;
                legs[i]=piece(root,0,64,side*5,0,-2+k*3,side<0?-8:0,-1,-1,8,2,2);
                knees[i]=piece(legs[i],23,64,side*7.7F,.1F,0,side<0?-9:0,-1,-1,9,2,2);
                piece(knees[i],52,64,side*8.6F,.2F,0,x,-1,-1,1,2,3);
            }
            for(int i=0;i<2;i++){
                int side=i==0?-1:1;
                arms[i]=piece(root,0,77,side*5.45F,-1.2F,-4,-1,-1,-8,2,3,9);
                // The sleeve, shaft, and ivory tip use distinct surfaces, not overlapping planes.
                needles[i]=piece(arms[i],27,78,0,-.35F,-8.65F,-1,-1,-7.6F,2,2,7);
                piece(needles[i],56,78,0,0,-7.1F,-.5F,-.61F,-5.7F,1,1,6);
                ModelRenderer cuff=new ModelRenderer(this,72,75);
                cuff.setRotationPoint(0,0,0);
                cuff.addBox(-1,-1,-1.5F,2,2,2,.19F);
                needles[i].addChild(cuff);
            }
        }
        private ModelRenderer piece(ModelRenderer p,int u,int v,float x,float y,float z,float ox,float oy,float oz,int w,int h,int d){
            ModelRenderer r=new ModelRenderer(this,u,v);r.setRotationPoint(x,y,z);r.addBox(ox,oy,oz,w,h,d);p.addChild(r);return r;
        }
        @Override public void render(Entity e,float step,float move,float tick,float yaw,float pitch,float scale){
            EntityCrimsonStitcher spider=(EntityCrimsonStitcher)e;
            if(spider.role()>=0){
                relay(spider,tick,scale);
                return;
            }
            root.rotateAngleY=0;head.rotationPointZ=-6;tail.rotationPointZ=4;
            root.rotationPointY=17.1F+.23F*MathHelper.sin(tick*.11F);
            head.rotateAngleX=pitch*.008F;
            tail.rotateAngleX=.08F+MathHelper.sin(tick*.16F)*.06F;
            for(int i=0;i<6;i++){
                int l=i%3, sig=i<3?-1:1;
                float wave=MathHelper.cos(step*.79F+l*1.72F+(i<3?0:(float)Math.PI))*move;
                legs[i].rotateAngleY=sig*(.53F-l*.46F)+wave*.32F;
                legs[i].rotateAngleZ=sig*(-.27F+Math.abs(wave)*.13F);
                knees[i].rotateAngleZ=sig*(.95F+Math.abs(wave)*.20F);
            }
            for(int i=0;i<2;i++){
                int sig=i==0?-1:1;
                arms[i].rotateAngleY=-sig*.32F;
                arms[i].rotateAngleX=.27F+MathHelper.sin(tick*.19F+i)*.04F;
                needles[i].rotateAngleX=.22F;
                needles[i].rotateAngleY=sig*.17F;
            }
            root.render(scale);
        }
        private void relay(EntityCrimsonStitcher spider,float tick,float scale){
            double age=spider.renderAge(tick-spider.ticksExisted);
            StitchSweep frame=new StitchSweep(spider.role(),spider.axis(),max(0,age));
            double t=frame.t,spin=frame.spin,f=frame.progress,angle=frame.angle;
            double breath=age<0?sin(tick*.14):sin(t*4*PI/8.6);
            double load=StitchSweep.pulse(t,.73,.36),shoot=StitchSweep.pulse(t,1.045,.16);
            double brake=StitchSweep.pulse(t,6.20,.33),pull=StitchSweep.pulse(t,7.36,.38);
            double height=frame.height+(age<0?.29*breath:0)-(age==-2?1.2:0);
            root.rotationPointY=(float)(24-height);
            root.rotateAngleY=(float)angle;
            head.rotationPointZ=(float)frame.headZ;
            tail.rotationPointZ=(float)frame.tailZ;
            head.rotateAngleX=(float)(frame.head+(age==-2?.3:0));
            tail.rotateAngleX=(float)frame.tail;
            for(int i=0;i<6;i++){
                int l=i%3,s=i<3?-1:1;
                double phase=2*PI*(3*f+.04*l)+PI*(l+(s==1?1:0));
                double run=StitchSweep.smooth(spin*3.4),high=max(0,sin(phase));
                double lift=high*high*run;
                double arc=.26*cos(phase)*run;
                legs[i].rotateAngleY=(float)(s*(.59-l*.55+.07*(1-l)*(load+brake)) +arc);
                double up=.218+.188*lift+.06*load-.046*shoot+.03*brake;
                legs[i].rotateAngleZ=(float)(-s*up);
                double ankle=height+7.7*sin(up)-1.21-2.82*lift;
                knees[i].rotateAngleZ=(float)(s*(asin(min(.996,max(.1,ankle/9)))+up));
            }
            for(int i=0;i<2;i++){
                int s=i==0?-1:1;
                double raise=StitchSweep.pulse(t,.84+i*.065,.36),sweep=StitchSweep.pulse(t,1.19+i*.045,.19);
                double reachBack=StitchSweep.pulse(t,7.49+i*.035,.27);
                double wave=sin(12*PI*f+s*.88)*spin;
                arms[i].rotateAngleY=(float)(-s*(.35+.245*raise+.11*sweep+.15*spin+.12*brake+.1*wave));
                arms[i].rotateAngleX=(float)(.22+.045*breath+.47*raise-.385*sweep+.09*wave-.15*spin+.33*reachBack);
                needles[i].rotateAngleY=(float)(s*(.16+.15*raise-.085*sweep+.12*spin));
                needles[i].rotateAngleX=(float)(.18+.055*breath-.28*raise-.12*sweep-.10*wave+.19*brake-.26*reachBack);
            }

            root.render(scale);
            if(age<0)return;
            glPushAttrib(GL_ALL_ATTRIB_BITS);
            glPushMatrix();
            try{
                glDisable(GL_LIGHTING);glDisable(GL_TEXTURE_2D);glDisable(GL_CULL_FACE);
                glScalef(scale,scale,scale);
                glTranslatef(0,root.rotationPointY,0);
                glRotatef((float)toDegrees(angle),0,1,0);
                for(int side=0;side<2;side++){
                    if(frame.reach(side)>.004)CrimsonSilk.draw(frame,side,frame.wall(spider.room(),spider.posX,spider.posZ,side));
                }
            }finally{
                glPopMatrix();glPopAttrib();
            }
        }
    }
}
