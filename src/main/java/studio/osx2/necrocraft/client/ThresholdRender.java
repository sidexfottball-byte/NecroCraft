package studio.osx2.necrocraft.client;
import studio.osx2.necrocraft.EntityThreshold;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import static net.minecraft.client.renderer.GlStateManager.*;

public final class ThresholdRender extends RenderLiving<EntityThreshold>{
 private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/threshold.png");
 public static void register(){RenderingRegistry.registerEntityRenderingHandler(EntityThreshold.class,ThresholdRender::new);}
 public ThresholdRender(RenderManager rm){super(rm,new Rig(),.68f);}
 protected ResourceLocation getEntityTexture(EntityThreshold m){return SKIN;}
 protected void applyRotations(EntityThreshold m,float a,float yaw,float pt){
  super.applyRotations(m,a,m.age()>0?m.facing():yaw,pt);
 }
 private static void quad(BufferBuilder b,double x,double z,double w,double d,int r,int g,int bl,int a){
  b.pos(x,0,z).color(r,g,bl,a).endVertex();b.pos(x+w,0,z).color(r,g,bl,a).endVertex();
  b.pos(x+w,0,z+d).color(r,g,bl,a).endVertex();b.pos(x,0,z+d).color(r,g,bl,a).endVertex();
 }
 public void doRender(EntityThreshold m,double x,double y,double z,float yaw,float pt){
  super.doRender(m,x,y,z,yaw,pt);
  if(m.age()<1||m.age()>27||m.deathTime>0||renderOutlines)return;
  pushMatrix();translate(x,y+.033,z);rotate(-m.facing(),0,1,0);
  disableLighting();disableTexture2D();disableCull();enableBlend();blendFunc(770,771);depthMask(false);
  Tessellator t=Tessellator.getInstance(); BufferBuilder b=t.getBuffer();
  b.begin(7,DefaultVertexFormats.POSITION_COLOR);
  double w=EntityThreshold.WIDTH,l=EntityThreshold.LENGTH;
  float k=m.age()+pt;int f=k<21?1+(int)(k*6):(int)Math.max(0,240-(k-21)*35);
  quad(b,-w,0,w*2,l,233,111,18,f/3);
  for(int s:new int[]{-1,1}){
   quad(b,s*w-.036,0,.072,l,255,164,45,Math.min(255,f+70));
   for(int i=0;i<8;i++){
    double zz=i*.8;
    quad(b,s*w-.09,zz,.18,.16,255,230,141,200);
    for(int q=0;q<5;q++)quad(b,s*(.42-q*.09)-.05,zz+.23+q*.079,.103,.08,255,189,49,i<k*.4?218:54);
   }
  }
  if(k>=21)quad(b,-w,Math.min(l-.36,(k-21)*1.13),2*w,.36,255,240,133,f);
  t.draw();depthMask(true);disableBlend();enableCull();enableTexture2D();enableLighting();color(1,1,1,1);popMatrix();
 }
 static final class Rig extends ModelBase {
  ModelRenderer torso,head,heart;
  ModelRenderer[] leg=new ModelRenderer[2],arm=new ModelRenderer[2],fist=new ModelRenderer[2],shutter=new ModelRenderer[2];
  ModelRenderer bone(ModelRenderer p,float x,float y,float z){
   ModelRenderer b=new ModelRenderer(this); b.setRotationPoint(x,y,z); if(p!=null)p.addChild(b);return b;
  }
  void box(ModelRenderer b,int u,int v,float x,float y,float z,int w,int h,int d){b.setTextureOffset(u,v).addBox(x,y,z,w,h,d);}
  Rig(){
   textureWidth=256;textureHeight=256;
   torso=bone(null,0,10,0);
   head=bone(torso,0,-13,-2);
   heart=bone(torso,0,-7,-6);
   // generated
   box(torso,0,0,-7f,-14f,-5f,14,13,10);
   box(torso,49,0,-8f,-14f,-4f,16,3,9);
   box(torso,100,0,-6f,-3f,-5.5f,12,2,11);
   box(torso,147,0,-3f,-1f,-5f,6,6,1);
   box(torso,162,0,-2f,2f,-5.2f,4,1,1);
   box(torso,173,0,-5f,-1f,-3f,10,3,6);
   box(heart,206,0,-2.5f,-2.5f,-0.4f,5,5,2);
   box(heart,221,0,-2f,-2f,-0.6f,4,4,1);
   box(heart,232,0,-1f,-1f,-0.8f,2,2,1);
   box(head,0,24,-4f,-6f,-5f,8,7,7);
   box(head,31,24,-5f,-7f,-5.5f,10,3,8);
   box(head,68,24,-4.5f,-4.4f,-5.8f,9,1,1);
   box(head,89,24,-3f,-3f,-5.2f,6,1,1);
   box(head,104,24,-1f,-3f,-5.3f,2,1,1);
   box(head,111,24,-2f,-2f,-5.4f,4,3,2);
   box(head,124,24,-0.5f,-8f,-5.7f,1,4,8);
   box(head,143,24,-5.0f,-4f,-5.1f,2,5,5);
   box(torso,158,24,-7.0f,-20f,1f,2,8,3);
   box(torso,169,24,-7.0f,-21f,1f,2,2,3);
   shutter[0]=bone(torso,-3.25f,-7f,-7f);
   box(shutter[0],180,24,-3.0f,-4f,-0.2f,6,8,3);
   box(shutter[0],199,24,-3.0f,-5f,-0.5f,6,2,3);
   box(shutter[0],218,24,0.4f,-3f,-0.4f,1,6,1);
   box(shutter[0],223,24,-2.2f,-2f,-0.3f,2,2,1);
   leg[0]=bone(null,-3.6f,10f,0f);
   box(leg[0],230,24,-2.5f,0f,-2.5f,5,13,5);
   box(leg[0],0,43,-3.0f,5f,-4f,6,6,7);
   box(leg[0],27,43,-3.5f,10f,-5f,7,4,9);
   box(leg[0],60,43,-3.0f,10f,-5.2f,6,1,1);
   arm[0]=bone(torso,-9.5f,-11f,0f);
   box(arm[0],75,43,-3.5f,-3f,-4f,7,7,8);
   box(arm[0],106,43,-4.0f,-3.6f,-4.5f,8,2,9);
   box(arm[0],141,43,-1.5f,-1f,-4.2f,3,3,1);
   box(arm[0],150,43,-2.0f,4f,-2f,4,5,4);
   fist[0]=bone(arm[0],0f,8f,0f);
   box(fist[0],167,43,-3.0f,-1f,-3f,6,4,6);
   box(fist[0],192,43,-3.5f,3f,-4f,7,8,8);
   box(fist[0],0,60,-4.0f,2f,-4.5f,8,2,9);
   box(fist[0],35,60,-4.0f,10f,-4.5f,8,3,9);
   box(fist[0],70,60,-1.5f,4f,-4.1f,3,5,1);
   box(fist[0],79,60,-0.5f,5f,-4.2f,1,3,1);
   box(fist[0],84,60,1.5f,11f,-5.2f,1,3,3);
   box(fist[0],93,60,-0.5f,11f,-5.2f,1,3,3);
   box(fist[0],102,60,-2.5f,11f,-5.2f,1,3,3);
   box(head,111,60,3.0f,-4f,-5.1f,2,5,5);
   box(torso,126,60,5.0f,-20f,1f,2,8,3);
   box(torso,137,60,5.0f,-21f,1f,2,2,3);
   shutter[1]=bone(torso,3.25f,-7f,-7f);
   box(shutter[1],148,60,-3.0f,-4f,-0.2f,6,8,3);
   box(shutter[1],167,60,-3.0f,-5f,-0.5f,6,2,3);
   box(shutter[1],186,60,-1.4f,-3f,-0.4f,1,6,1);
   box(shutter[1],191,60,0.19999999999999996f,-2f,-0.3f,2,2,1);
   leg[1]=bone(null,3.6f,10f,0f);
   box(leg[1],198,60,-2.5f,0f,-2.5f,5,13,5);
   box(leg[1],219,60,-3.0f,5f,-4f,6,6,7);
   box(leg[1],0,79,-3.5f,10f,-5f,7,4,9);
   box(leg[1],33,79,-3.0f,10f,-5.2f,6,1,1);
   arm[1]=bone(torso,9.5f,-11f,0f);
   box(arm[1],48,79,-3.5f,-3f,-4f,7,7,8);
   box(arm[1],79,79,-4.0f,-3.6f,-4.5f,8,2,9);
   box(arm[1],114,79,-1.5f,-1f,-4.2f,3,3,1);
   box(arm[1],123,79,-2.0f,4f,-2f,4,5,4);
   fist[1]=bone(arm[1],0f,8f,0f);
   box(fist[1],140,79,-3.0f,-1f,-3f,6,4,6);
   box(fist[1],165,79,-3.5f,3f,-4f,7,8,8);
   box(fist[1],196,79,-4.0f,2f,-4.5f,8,2,9);
   box(fist[1],0,96,-4.0f,10f,-4.5f,8,3,9);
   box(fist[1],35,96,-1.5f,4f,-4.1f,3,5,1);
   box(fist[1],44,96,-0.5f,5f,-4.2f,1,3,1);
   box(fist[1],49,96,-2.5f,11f,-5.2f,1,3,3);
   box(fist[1],58,96,-0.5f,11f,-5.2f,1,3,3);
   box(fist[1],67,96,1.5f,11f,-5.2f,1,3,3);
  }
  float ease(float a,float b,float x){float u=Math.max(0,Math.min(1,(x-a)/(b-a)));return u*u*(3-2*u);}
  public void render(Entity e,float stride,float speed,float age,float yaw,float pitch,float scale){
   EntityThreshold m=(EntityThreshold)e;float t=m.age()>0?m.age()+age-m.ticksExisted:0;
   float lift=ease(0,16,t)-ease(16,21,t);
   float pound=ease(16,21,t)-ease(42,57,t);
   float expose=ease(21,26,t)-ease(49,56,t);
   float idle=(float)Math.sin(age*.126),walk=(float)Math.cos(stride*.59)*speed*(1-ease(0,7,t));
   torso.rotationPointY=10+.25f*idle-1f*lift+2.6f*pound;
   torso.rotateAngleX=.08f-.26f*lift+.37f*pound+.017f*idle;
   torso.rotateAngleY=.12f*walk;
   head.rotateAngleX=-torso.rotateAngleX*.83f+.01f*pitch;
   head.rotateAngleY=(1-ease(0,5,t))*.012f*yaw;
   heart.rotateAngleZ=.7854f+expose*(float)Math.sin(age*.23)*.16f;
   heart.rotationPointZ=-6-2.4f*expose;
   for(int i=0;i<2;i++){
    int s=i==0?-1:1;
    arm[i].rotateAngleX=-.15f-.45f*s*walk-2.59f*lift-1.08f*pound+.03f*idle;
    arm[i].rotateAngleZ=-s*(.12f+.25f*lift+.02f*idle);
    fist[i].rotateAngleX=-.26f-.32f*lift+.34f*pound;
    shutter[i].rotationPointX=s*(3.25f+expose*3.4f);
    shutter[i].rotateAngleZ=s*.28f*expose;
    leg[i].rotateAngleX=.67f*walk*s-.09f*pound;
    leg[i].render(scale);
   }
   torso.render(scale);
  }
 }
}
