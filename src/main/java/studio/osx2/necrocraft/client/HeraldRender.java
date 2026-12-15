package studio.osx2.necrocraft.client;
import studio.osx2.necrocraft.EntityRoyalHerald;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import static net.minecraft.client.renderer.GlStateManager.*;
import org.lwjgl.opengl.GL11;

public final class HeraldRender extends RenderLiving<EntityRoyalHerald>{
 private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/royal_herald.png");
 public static void register(){RenderingRegistry.registerEntityRenderingHandler(EntityRoyalHerald.class,HeraldRender::new);}
 public HeraldRender(RenderManager rm){super(rm,new Rig(),.0f);}
 protected ResourceLocation getEntityTexture(EntityRoyalHerald m){return SKIN;}
 private static void vertex(BufferBuilder b,double a,double r,double h,int alpha){
  b.pos(Math.sin(a)*r,h,Math.cos(a)*r).color(255,172,51,alpha).endVertex();
 }
 private static void seal(BufferBuilder b,double phase,double r,double h,int n,int alpha){
  for(int i=0;i<n;i++){
   double a=phase+i*2*Math.PI/n,c=a+1.52*Math.PI/n;
   vertex(b,a,r,h,alpha);vertex(b,c,r,h,alpha);vertex(b,c,r-.034,h,alpha);vertex(b,a,r-.034,h,alpha);
  }
 }
 private static void fx(BufferBuilder b,double x,double y,double z,int color,double alpha){
  b.pos(x,y,z).color((color>>16)&255,(color>>8)&255,color&255,(int)Math.min(255,Math.max(0,alpha))).endVertex();
 }
 private static double RigSmooth(double a,double b,double x){
  double q=Math.max(0,Math.min(1,(x-a)/(b-a)));return q*q*(3-2*q);
 }
 @Override protected void applyRotations(EntityRoyalHerald m,float age,float yaw,float pt){
  super.applyRotations(m,age,m.bodyYaw(pt),pt);
 }
 public void doRender(EntityRoyalHerald m,double x,double y,double z,float yaw,float pt){
  if(!m.hidden())super.doRender(m,x,y,z,yaw,pt);
  if(((net.minecraft.entity.EntityLivingBase)m).deathTime>0||renderOutlines)return;
  float t=m.castTime(pt);double clock=((Entity)m).ticksExisted+pt;
  double cast=Math.sin(t*Math.PI/45),pulse=.5+.5*Math.sin(clock*.13);
  GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
  pushMatrix();
  try{
  translate(x,y+.025,z);
  GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_CULL_FACE);
  GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(770,771);GL11.glDepthMask(false);
  Tessellator tes=Tessellator.getInstance(); BufferBuilder b=tes.getBuffer();
  b.begin(7,DefaultVertexFormats.POSITION_COLOR);
  if(m.hidden()){
   double phase=clock%40;
   double trace=Math.max(Math.sin(Math.PI*Math.min(1,phase/15)),cast*.8);
   seal(b,.04*clock,.42+.14*pulse,.025,7,(int)(24+80*trace));
   for(int i=0;i<3;i++){
    double a=clock*.042+i*2.0944,h=.48+.34*i+.09*Math.sin(clock*.1+i);
    int alpha=(int)(155*trace);
    vertex(b,a,.34,h+.13,alpha);vertex(b,a-.19,.34,h,alpha);
    vertex(b,a,.34,h-.13,alpha);vertex(b,a+.19,.34,h,alpha);
   }
  }else{
   seal(b,.03*clock,.54+cast*.88,.04,24,148);
   seal(b,-.03*clock,.41+cast*.74,.055,6,209);
   if(t>0){
    for(int i=0;i<9;i++){
     double a=i*.69813+clock*.064,r=.5+cast*.9;
     vertex(b,a,r,0,180);vertex(b,a+.11,r,0,180);
     vertex(b,a+.17,r*.81,cast*2,0);vertex(b,a+.12,r*.81,cast*2,0);
    }
   }
  }
  if(m.shot()>0){
   double a=Math.atan2(m.dx(),m.dz()),r=Math.hypot(m.dx(),m.dz()),t0=m.boltTime(pt);
   for(int i=1;i<=16;i++){
    double d=r*i/16,da=(t0<18?.095:.32)/d,h=t0<18?.08:1.04;
    vertex(b,a-da,d,h,238);vertex(b,a+da,d,h,238);
    vertex(b,a+da,d-r*.044,h,185);vertex(b,a-da,d-r*.044,h,185);
    if(t0>=18){
     vertex(b,a,d,1.52,20);vertex(b,a,d,.61,20);
     vertex(b,a,d-r/16,.61,235);vertex(b,a,d-r/16,1.52,235);
    }
   }

  }

  // Seven floating amber quills form a crown and open at the call.
  if(t>0&&!m.hidden()){
   double q=RigSmooth(1,13,t)*(1-RigSmooth(29,44,t)),out=RigSmooth(20,27,t);
   for(int i=0;i<7;i++){
    double a=clock*.042+i*2*Math.PI/7,r=.73+.38*out,top=1.67+.55*q+.16*Math.cos(clock*.15+i);
    for(int side=-1;side<=1;side+=2){
     double c=a+side*.124;
     fx(b,r*Math.sin(a),top+.26*q,r*Math.cos(a),0xfffbd7,255*q);
     fx(b,r*Math.sin(c),top,r*Math.cos(c),0xffbc2b,220*q);
     fx(b,r*Math.sin(c),top-.15,r*Math.cos(c),0xce690a,193*q);
     fx(b,r*Math.sin(a),top-.38*q,r*Math.cos(a),0xffe691,235*q);
    }
   }
  }
  if(m.shot()>0){
   double a=Math.atan2(m.dx(),m.dz()),r=Math.hypot(m.dx(),m.dz()),s=m.boltTime(pt);
   double q=RigSmooth(1,9,s)*(1-RigSmooth(18,25,s));
   for(int i=0;i<3;i++){
    double d=.9+i*.42+(r-1.82)*RigSmooth(17,21,s);
    double rad=.23+i*.12+.22*RigSmooth(15,21,s);
    for(int j=0;j<4;j++)for(int k=0;k<4;k++){
     double angle=(j+(k==1||k==2?.91:0))*Math.PI*.5+(i-1)*s*.074;
     double f=(k<2?rad:rad-.061)*q,u=Math.sin(angle)*f;
     fx(b,Math.sin(a)*d+Math.cos(a)*u,1.19+Math.cos(angle)*f,Math.cos(a)*d-Math.sin(a)*u,k<2?0xffae19:0xffffcf,232*q);
    }
   }
  }

  tes.draw();
  }finally{popMatrix();GL11.glPopAttrib();}
 }
 static final class Rig extends ModelBase {
  ModelRenderer torso,head,halo,heart,book;
  ModelRenderer[] arm=new ModelRenderer[2],wing=new ModelRenderer[2],tail=new ModelRenderer[2];
  ModelRenderer bone(ModelRenderer p,float x,float y,float z){
   ModelRenderer b=new ModelRenderer(this); b.setRotationPoint(x,y,z); if(p!=null)p.addChild(b);return b;
  }
  private int boxes;
  // Different tiny inflation per box: overlapping faces no longer flicker.
  void box(ModelRenderer b,int u,int v,float x,float y,float z,int w,int h,int d){b.setTextureOffset(u,v).addBox(x,y,z,w,h,d,((boxes++%9)-4)*.012f);}
  Rig(){
   textureWidth=256;textureHeight=256;
   torso=bone(null,0,8,0);
   head=bone(torso,0,-10,0);
   halo=bone(torso,0,-12,5);
   heart=bone(torso,0,-5,-3.6f);
   book=bone(torso,0,0,-10);
   // generated
   box(torso,0,0,-4f,-10f,-3f,8,13,6);
   box(torso,29,0,-4.5f,-1f,-3.5f,9,10,7);
   box(torso,62,0,-5f,8f,-4f,10,4,8);
   box(torso,99,0,-5f,10f,-4.1f,10,1,8);
   box(torso,136,0,-2f,-4f,-4.22f,4,16,1);
   box(torso,147,0,-0.5f,-3f,-4.35f,1,13,1);
   box(torso,152,0,-5f,-10f,-3.3f,10,4,7);
   box(torso,187,0,-4f,-9f,-3.65f,8,1,1);
   box(heart,206,0,-2f,-2f,-1f,4,4,2);
   box(heart,219,0,-1.5f,-1.5f,-1.2f,3,3,1);
   box(heart,228,0,-0.5f,-0.5f,-1.4f,1,1,1);
   box(head,0,20,-4f,-8f,-3.4f,8,9,7);
   box(head,31,20,-5f,-9f,-4f,10,3,9);
   box(head,70,20,-4f,-10f,-3f,8,2,7);
   box(head,101,20,-0.5f,-10.25f,-4.3f,1,5,8);
   box(head,120,20,-1.5f,-6.5f,-4.2f,3,1,1);
   box(head,129,20,-0.5f,-5.7f,-4.25f,1,1,1);
   box(book,134,20,-0.5f,-0.5f,-3.5f,1,2,7);
   box(head,151,20,-5.0f,-7f,-4f,2,8,8);
   box(head,172,20,-4.15f,-6f,-4.1f,1,6,1);
   box(head,177,20,-2.8f,-4.1f,-3.55f,2,1,1);
   box(head,184,20,-2.05f,-4.13f,-3.63f,1,1,1);
   box(head,189,20,-5.1f,-4f,-1f,1,5,2);
   box(halo,196,20,-9.5f,-5f,0f,1,10,1);
   box(halo,201,20,-9.5f,-1f,-0.15f,1,2,1);
   box(halo,206,20,-8.5f,-8f,0f,1,3,1);
   box(halo,211,20,-7.5f,-9f,0f,3,1,1);
   box(halo,220,20,-4.5f,-10f,0f,2,1,1);
   box(halo,227,20,-2.5f,-10.5f,0f,2,1,1);
   box(halo,234,20,-8.5f,5f,0f,1,2,1);
   box(halo,239,20,-7.5f,7f,0f,3,1,1);
   box(torso,248,20,-3.7f,-6f,-3.45f,1,6,1);
   box(torso,0,37,-4.2f,0f,-3.61f,2,8,1);
   box(torso,7,37,-3.75f,6f,-3.8f,1,2,1);
   box(book,12,37,-5.4f,0.3f,-3f,5,1,6);
   box(book,35,37,-5.3f,-0.52f,-2.5f,5,1,5);
   box(book,56,37,-4.3f,-0.61f,-1f,3,1,1);
   box(book,65,37,-4.3f,-0.61f,0.6f,3,1,1);
   wing[0]=bone(torso,-4f,-9f,1f);
   box(wing[0],74,37,-3.5f,-2f,-3f,5,3,6);
   box(wing[0],97,37,-4.5f,-2.7f,-3.15f,6,1,6);
   box(wing[0],122,37,-4.0f,-4f,-1f,2,2,3);
   box(wing[0],133,37,-3.5f,-5f,-1f,1,2,2);
   arm[0]=bone(torso,-5f,-8f,0f);
   box(arm[0],140,37,-1.5f,0f,-1.5f,3,6,3);
   box(arm[0],153,37,-2.0f,3f,-2f,4,4,4);
   box(arm[0],170,37,-2.5f,6f,-2.1f,5,1,5);
   box(arm[0],191,37,-1.5f,7f,-1.5f,3,2,3);
   box(arm[0],204,37,-0.5f,8f,-1.6f,1,1,1);
   tail[0]=bone(torso,-4f,-4f,2.4f);
   box(tail[0],209,37,-1.5f,0f,0f,3,15,2);
   box(tail[0],220,37,-1.5f,13f,0.1f,3,4,2);
   box(tail[0],231,37,-1.5f,15f,-0.08f,3,1,1);
   box(tail[0],240,37,-0.5f,16f,0f,1,2,1);
   box(head,0,55,3.0f,-7f,-4f,2,8,8);
   box(head,21,55,3.15f,-6f,-4.1f,1,6,1);
   box(head,26,55,0.8f,-4.1f,-3.55f,2,1,1);
   box(head,33,55,1.05f,-4.13f,-3.63f,1,1,1);
   box(head,38,55,4.1f,-4f,-1f,1,5,2);
   box(halo,45,55,8.5f,-5f,0f,1,10,1);
   box(halo,50,55,8.5f,-1f,-0.15f,1,2,1);
   box(halo,55,55,7.5f,-8f,0f,1,3,1);
   box(halo,60,55,4.5f,-9f,0f,3,1,1);
   box(halo,69,55,2.5f,-10f,0f,2,1,1);
   box(halo,76,55,0.5f,-10.5f,0f,2,1,1);
   box(halo,83,55,7.5f,5f,0f,1,2,1);
   box(halo,88,55,4.5f,7f,0f,3,1,1);
   box(torso,97,55,2.7f,-6f,-3.45f,1,6,1);
   box(torso,102,55,2.2f,0f,-3.61f,2,8,1);
   box(torso,109,55,2.75f,6f,-3.8f,1,2,1);
   box(book,114,55,0.3999999999999999f,0.3f,-3f,5,1,6);
   box(book,137,55,0.2999999999999998f,-0.52f,-2.5f,5,1,5);
   box(book,158,55,1.2999999999999998f,-0.61f,-1f,3,1,1);
   box(book,167,55,1.2999999999999998f,-0.61f,0.6f,3,1,1);
   wing[1]=bone(torso,4f,-9f,1f);
   box(wing[1],176,55,-1.5f,-2f,-3f,5,3,6);
   box(wing[1],199,55,-1.5f,-2.7f,-3.15f,6,1,6);
   box(wing[1],224,55,2.0f,-4f,-1f,2,2,3);
   box(wing[1],235,55,2.5f,-5f,-1f,1,2,2);
   arm[1]=bone(torso,5f,-8f,0f);
   box(arm[1],242,55,-1.5f,0f,-1.5f,3,6,3);
   box(arm[1],0,72,-2.0f,3f,-2f,4,4,4);
   box(arm[1],17,72,-2.5f,6f,-2.1f,5,1,5);
   box(arm[1],38,72,-1.5f,7f,-1.5f,3,2,3);
   box(arm[1],51,72,-0.5f,8f,-1.6f,1,1,1);
   tail[1]=bone(torso,4f,-4f,2.4f);
   box(tail[1],56,72,-1.5f,0f,0f,3,15,2);
   box(tail[1],67,72,-1.5f,13f,0.1f,3,4,2);
   box(tail[1],78,72,-1.5f,15f,-0.08f,3,1,1);
   box(tail[1],87,72,-0.5f,16f,0f,1,2,1);
  }
  static float ease(float a,float b,float x){float u=Math.max(0,Math.min(1,(x-a)/(b-a)));return u*u*(3-2*u);}
  public void render(Entity e,float stride,float speed,float age,float yaw,float pitch,float scale){
   EntityRoyalHerald m=(EntityRoyalHerald)e;
   float step=stride*.59f;
   float pace=Math.min(1,Math.max(0,speed));
   float toe=(float)Math.sin(step)*pace, sway=(float)Math.cos(step)*pace;
   float bounce=(float)Math.cos(2*step)*pace;
   float t=m.castTime(age-e.ticksExisted);
   float wind=ease(0,19,t)-ease(26,42,t);
   // The thrust begins before the wind-up has stopped, so the arms never freeze between them.
   float thrust=ease(18,27,t)-ease(27,39,t);
   if(m.shot()>0){
    float age2=m.boltTime(age-e.ticksExisted);
    wind=ease(0,13,age2)-ease(17,24,age2);
    thrust=ease(11.5f,18,age2)-ease(18,24,age2);
   }
   float idle=(float)Math.sin(age*.112);
   torso.rotationPointY=8+.72f*idle-1.6f*wind;
   torso.rotateAngleX=.04f-.13f*wind+.23f*thrust+.012f*idle;
   head.rotateAngleX=-torso.rotateAngleX*.86f+.012f*pitch+.1f*idle-.2f*wind;
   head.rotateAngleY=.012f*m.gaze(age-e.ticksExisted);
   halo.rotateAngleZ=.045f*idle+.6f*wind-.25f*thrust;
   heart.rotateAngleZ=.785f+.07f*idle+wind*1.57f;
   book.rotateAngleX=.42f+.04f*idle-.33f*wind;
   book.rotateAngleY=.1f*idle;
   book.rotationPointY=-.8f+.62f*idle-2*wind;
   for(int i=0;i<2;i++){
    int s=i==0?-1:1;
    arm[i].rotateAngleX=-.91f+.1f*idle-1.28f*wind+.73f*thrust;
    arm[i].rotateAngleZ=-s*(.22f+.56f*wind-.21f*thrust);
    wing[i].rotateAngleZ=s*(.22f+.12f*idle+.24f*wind);
    tail[i].rotateAngleZ=-s*(.12f+.015f*idle+.22f*wind);
    tail[i].rotateAngleX=.17f+.07f*(float)Math.sin(age*.085+i)+.24f*speed;
   }
   float drift=(float)Math.sin(age*.087);
   torso.rotationPointX=.48f*toe+.22f*drift;
   torso.rotationPointZ=1.04f*pace-.84f*thrust;
   torso.rotationPointY+=.42f*bounce;
   torso.rotateAngleZ=.055f*toe-.056f*wind;
   torso.rotateAngleX-=.125f*pace;
   book.rotateAngleZ=.075f*drift+.08f*toe-.2f*wind+.22f*thrust;
   book.rotationPointZ=-10-.72f*wind-1.37f*thrust+.34f*pace;
   book.rotationPointY+=.35f*(float)Math.sin(age*.112-.84);
   halo.rotateAngleY=.12f*drift+.32f*thrust;
   for(int i=0;i<2;i++){
    int side=i==0?-1:1;
    arm[i].rotateAngleX+=side*(.21f*sway+.14f*wind-.22f*thrust);
    arm[i].rotateAngleY=side*(.1f*idle+.18f*wind-.26f*thrust);
    tail[i].rotateAngleX+=.24f*side*toe+.14f*wind-.22f*thrust;
    tail[i].rotateAngleY=.09f*drift+side*.11f*pace;
    wing[i].rotateAngleX=.08f*idle+.13f*pace-.24f*thrust;
   }
   torso.render(scale);
  }
 }
}
