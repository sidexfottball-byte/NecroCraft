package studio.osx2.necrocraft.client;
import studio.osx2.necrocraft.EntityRoyalVanguard;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import static net.minecraft.client.renderer.GlStateManager.*;
import org.lwjgl.opengl.GL11;

public final class VanguardRender extends RenderLiving<EntityRoyalVanguard>{
 private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/royal_vanguard.png");
 public static void register(){RenderingRegistry.registerEntityRenderingHandler(EntityRoyalVanguard.class,VanguardRender::new);}
 public VanguardRender(RenderManager rm){super(rm,new Rig(),.36f);}
 protected ResourceLocation getEntityTexture(EntityRoyalVanguard m){return SKIN;}
 // Feet to the top of the intact plume: 29.3 model pixels at rest.
 private static final float SCALE=32f/29.3f;
 protected void preRenderCallback(EntityRoyalVanguard m,float pt){
  scale(SCALE,SCALE,SCALE);
 }
 private static void point(BufferBuilder b,double a,double r,double h,int col,int alpha){
  b.pos(Math.sin(a)*r,h,Math.cos(a)*r).color(255,col,Math.max(32,col-36),alpha).endVertex();
 }
 private static void fx(BufferBuilder b,double x,double y,double z,int color,double alpha){
  b.pos(x,y,z).color((color>>16)&255,(color>>8)&255,color&255,(int)Math.min(255,Math.max(0,alpha))).endVertex();
 }
 private static double RigSmooth(double a,double b,double x){
  double q=Math.max(0,Math.min(1,(x-a)/(b-a)));return q*q*(3-2*q);
 }
 public void doRender(EntityRoyalVanguard m,double x,double y,double z,float yaw,float pt){
  super.doRender(m,x,y,z,yaw,pt);
  if(((net.minecraft.entity.EntityLivingBase)m).deathTime>0||renderOutlines)return;
  float t=m.clipTime(pt);boolean incoming=((Entity)m).ticksExisted<13;
  if(!incoming&&(t<1||t>29))return;
  GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
  pushMatrix();
  try{
  translate(x,y+.01,z);
  float heading=m.prevRenderYawOffset+pt*net.minecraft.util.math.MathHelper.wrapDegrees(m.renderYawOffset-m.prevRenderYawOffset);
  rotate(-heading,0,1,0);scale(SCALE,SCALE,SCALE);
  GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_CULL_FACE);
  GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(770,771);GL11.glDepthMask(false);
  Tessellator tes=Tessellator.getInstance(); BufferBuilder b=tes.getBuffer();
  b.begin(7,DefaultVertexFormats.POSITION_COLOR);
  if(incoming){
   float k=(((Entity)m).ticksExisted+pt)/13f;
   for(int i=0;i<8;i++){
    double a=i*Math.PI/4+k*.55;
    int alpha=(int)(220*(1-k));
    point(b,a,.52,0,81,alpha);point(b,a+.32,.52,0,133,alpha);
    point(b,a+.27,.46,k*1.95,61,0);point(b,a,.46,k*1.95,61,0);
   }
  }
  if(m.style()==1){
   float pulse=(float)(RigSmooth(18,20,t)*(1-RigSmooth(21,27,t)));
   double out=RigSmooth(19,25,t),fz=1.47+.65*out;
   for(int side:new int[]{-1,1}){
    fx(b,side*.11,.91,fz,0xffd073,175*pulse);fx(b,side*.24,.80,fz,0xffad4d,165*pulse);
    fx(b,side*(.43+.32*out),.85,fz-.19,0xf48233,0);fx(b,side*(.33+.32*out),1.11,fz-.19,0xf48233,0);
   }
  }else if(m.style()==2){
   double tell=RigSmooth(4,9,t)*(1-RigSmooth(15,18,t));
   // Low rising chevrons cue a jump before the sword starts moving.
   for(int i=-1;i<=1;i++){
    double x0=i*.46,fz=1.57-Math.abs(i)*.12,y0=.065+.16*RigSmooth(6,15,t);
    fx(b,x0-.18,y0,fz,0xe39c42,100*tell);fx(b,x0,y0+.17,fz,0xffda73,205*tell);
    fx(b,x0+.18,y0,fz,0xe39c42,100*tell);fx(b,x0,y0+.079,fz,0xe39c42,55*tell);
   }
   double pulse=RigSmooth(15,19,t)*(1-RigSmooth(21,26,t));
   double end=-1.24+2.55*RigSmooth(14.6,22,t),start=end-.82;
   for(int i=0;i<18;i++){
    double f=i/18.0,a=start+(end-start)*f,c=a+.046,alpha=pulse*(45+135*f);
    point(b,a,1.92,.31,208,(int)alpha);point(b,c,1.92,.31,208,(int)alpha);
    point(b,c,1.38,.36,141,0);point(b,a,1.38,.36,141,0);
   }
  }else{
  if(m.riposte()&&t>=15&&t<20){
   float f=(t-15)/5;
   for(int i=0;i<9;i++){
    double a=i*2*Math.PI/9,r=.05+f*.42;
    for(int q=0;q<4;q++){
     double rad=q==0?r*.55:q==2?r:r*.73,theta=q==1?a+.13:q==3?a-.13:a;
     b.pos(-.14+rad*Math.sin(theta),.99+rad*Math.cos(theta),.62+f*.19).color(255,215,96,(int)(255*(1-f))).endVertex();
    }
   }
  }
  if(t>18&&t<26){
   double head=Math.min(1,(t-18)/5),tail=Math.max(0,(t-21)/5);
   for(int i=0;i<20;i++){
    double u=tail+(head-tail)*i/20,v=tail+(head-tail)*(i+1)/20;
    double a=1.12-u*2.15,c=1.12-v*2.15;
    int alpha=(int)(184*(i+1)/20f*Math.min(1,(26-t)*.33));
    point(b,a,1.58,1.42-.77*u,103,alpha);point(b,c,1.58,1.42-.77*v,103,alpha);
    point(b,c,1.32,.0001+1.42-.77*v,32,0);point(b,a,1.32,.0001+1.42-.77*u,32,0);
   }
  }

  // Projected shield: the raised guard is a six-pane copper buckler.
  if(t>1&&t<19){
   double q=RigSmooth(1,5,t)*(1-RigSmooth(14,19,t));
   double w=.25+.3*q,h=.32+.38*q;
   for(int i=0;i<6;i++){
    double a=i*Math.PI/3+.21*(1-q),c=a+.998;
    for(int k=0;k<4;k++){
     double phi=(k==0||k==3)?a:c,r=k<2?1:.86;
     fx(b,-.12+Math.sin(phi)*w*r,.95+Math.cos(phi)*h*r,.91+.08*(1-r),k<2?0xff5322:0xffe6aa,220*q);
    }
    for(int k=0;k<4;k++){
     double phi=(k==0||k==3)?a:c,r=k<2?.86:.22;
     fx(b,-.12+Math.sin(phi)*w*r,.95+Math.cos(phi)*h*r,.91+.08*(1-r),0xff6327,(k<2?95:7)*q);
    }
   }
   for(int i=-1;i<=1;i+=2){
    double high=.88+.16*q;
    fx(b,-.12,.69,.977,0xffcb71,240*q);fx(b,-.12+i*w*.62,high,.948,0xffbc53,200*q);
    fx(b,-.12+i*w*.62,high+.11,.948,0xfff0b3,200*q);fx(b,-.12,.82,.977,0xfff0b3,240*q);
   }
  }
  if(t>=21&&t<29){
   double u=(t-21)/8;
   for(int i=0;i<11;i++){
    double a=i*2.39996,r=.14+u*(.65+.14*(i%3)),cx=Math.sin(a)*r,cy=.97+Math.cos(a)*r-.34*u*u;
    double z0=1.53+u*.44,k=.051*(1-u);
    fx(b,cx-k,cy,z0,0xff682f,225*(1-u));fx(b,cx,cy+k,z0,0xfff7ce,245*(1-u));
    fx(b,cx+k,cy,z0,0xffb523,212*(1-u));fx(b,cx-.21*Math.sin(a),cy-.21*Math.cos(a)-k,z0-.12,0xff4031,0);
   }
  }

  }
  tes.draw();
  }finally{popMatrix();GL11.glPopAttrib();}
 }
 static final class Rig extends ModelBase {
  ModelRenderer torso,head,plume,blade,shield,cape;
  ModelRenderer[] leg=new ModelRenderer[2],arm=new ModelRenderer[2],elbow=new ModelRenderer[2];
  ModelRenderer bone(ModelRenderer p,float x,float y,float z){
   ModelRenderer b=new ModelRenderer(this); b.setRotationPoint(x,y,z); if(p!=null)p.addChild(b);return b;
  }
  private int boxes;
  // Armour plates share faces with the boxes under them and flickered. A tiny
  // different inflation for every box keeps overlapping faces apart.
  void box(ModelRenderer b,int u,int v,float x,float y,float z,int w,int h,int d){b.setTextureOffset(u,v).addBox(x,y,z,w,h,d,((boxes++%9)-4)*.012f);}
  Rig(){
   textureWidth=256;textureHeight=256;
   torso=bone(null,0,14,0);
   head=bone(torso,0,-9,0);
   plume=bone(head,0,-7,0);
   cape=bone(torso,0,-8,2.65f);
   // generated
   box(torso,0,0,-3f,-8f,-2f,6,9,4);
   box(torso,21,0,-4f,-9f,-2.5f,8,5,5);
   box(torso,48,0,-3f,-8f,-3f,6,3,1);
   box(torso,63,0,-0.5f,-8f,-3.3f,1,4,1);
   box(torso,68,0,-3.5f,-4f,-2.5f,7,2,5);
   box(torso,93,0,-3.5f,-2f,-2.45f,7,1,5);
   box(torso,118,0,-1.5f,-1f,-2.6f,3,4,1);
   box(torso,127,0,-0.5f,1.5f,-2.7f,1,1,1);
   box(head,132,0,-3.5f,-6.6f,-3.5f,7,7,7);
   box(head,161,0,-3f,-7.2f,-3f,6,2,6);
   box(head,186,0,-3.5f,-4.5f,-3.8f,7,2,1);
   box(head,203,0,-3f,-4.1f,-3.92f,6,1,1);
   box(head,218,0,-3.5f,-6.3f,-4f,7,2,1);
   box(head,235,0,-0.5f,-7.5f,-4.2f,1,6,8);
   box(head,0,15,-2f,-2.7f,-4f,4,3,1);
   box(head,11,15,-0.5f,-2.6f,-4.1f,1,2,1);
   box(plume,16,15,-1f,-1f,-1f,2,2,2);
   box(plume,25,15,-1f,-3f,-1f,2,2,4);
   box(plume,38,15,-0.5f,-3.3f,0f,1,1,4);
   box(plume,49,15,-1.5f,-2f,2f,3,2,4);
   box(plume,64,15,-1f,-1f,5f,2,3,2);
   box(cape,73,15,-3.5f,0f,0f,7,12,1);
   box(cape,90,15,-3.5f,9f,0.05f,7,1,1);
   box(head,107,15,-2.8f,-4.04f,-4.02f,2,1,1);
   box(head,114,15,-4.15f,-4f,-1f,1,2,2);
   box(head,121,15,-3.05f,-2.9f,-4.02f,1,3,1);
   box(torso,126,15,-3.0f,-5.7f,-3.1f,2,1,1);
   box(cape,133,15,-3.0f,12f,0f,2,2,1);
   leg[0]=bone(null,-1.98f,14f,0f);
   box(leg[0],140,15,-1.5f,0f,-1.5f,3,9,3);
   box(leg[0],153,15,-2.0f,1f,-2f,4,2,4);
   box(leg[0],170,15,-1.5f,4f,-2.1f,3,2,2);
   box(leg[0],181,15,-1.5f,6f,-2f,3,3,4);
   box(leg[0],196,15,-2.0f,8f,-3f,4,2,5);
   box(leg[0],215,15,-1.5f,8f,-3.3f,3,1,1);
   arm[0]=bone(torso,-5f,-7.7f,0f);
   box(arm[0],224,15,-2.4f,-1.5f,-2.5f,4,4,5);
   box(arm[0],0,29,-2.4f,-2f,-2f,4,2,4);
   box(arm[0],17,29,-2.4f,1f,-2.6f,4,1,5);
   box(arm[0],36,29,-1.5f,2f,-1.5f,3,3,3);
   elbow[0]=bone(arm[0],0f,4f,0f);
   box(elbow[0],49,29,-1.5f,0f,-1.5f,3,3,3);
   box(elbow[0],62,29,-1.5f,1f,-1.6f,3,1,3);
   box(elbow[0],75,29,-1.5f,3f,-1.5f,3,2,3);
   box(head,88,29,0.8f,-4.04f,-4.02f,2,1,1);
   box(head,95,29,3.15f,-4f,-1f,1,2,2);
   box(head,102,29,2.05f,-2.9f,-4.02f,1,3,1);
   box(torso,107,29,1.0f,-5.7f,-3.1f,2,1,1);
   box(cape,114,29,1.0f,12f,0f,2,2,1);
   leg[1]=bone(null,1.98f,14f,0f);
   box(leg[1],121,29,-1.5f,0f,-1.5f,3,9,3);
   box(leg[1],134,29,-2.0f,1f,-2f,4,2,4);
   box(leg[1],151,29,-1.5f,4f,-2.1f,3,2,2);
   box(leg[1],162,29,-1.5f,6f,-2f,3,3,4);
   box(leg[1],177,29,-2.0f,8f,-3f,4,2,5);
   box(leg[1],196,29,-1.5f,8f,-3.3f,3,1,1);
   arm[1]=bone(torso,5f,-7.7f,0f);
   box(arm[1],205,29,-1.6f,-1.5f,-2.5f,4,4,5);
   box(arm[1],224,29,-1.6f,-2f,-2f,4,2,4);
   box(arm[1],0,42,-1.6f,1f,-2.6f,4,1,5);
   box(arm[1],19,42,-1.5f,2f,-1.5f,3,3,3);
   elbow[1]=bone(arm[1],0f,4f,0f);
   box(elbow[1],32,42,-1.5f,0f,-1.5f,3,3,3);
   box(elbow[1],45,42,-1.5f,1f,-1.6f,3,1,3);
   box(elbow[1],58,42,-1.5f,3f,-1.5f,3,2,3);
   blade=bone(elbow[0],0,4,0);
   box(blade,71,42,-0.5f,-0.5f,-2f,1,1,5);
   box(blade,84,42,-1f,-1f,2f,2,2,1);
   box(blade,91,42,-0.5f,-3f,-2.4f,1,6,1);
   box(blade,96,42,-0.5f,-1f,-12f,1,2,10);
   box(blade,119,42,-0.52f,-1.11f,-12.1f,1,1,9);
   box(blade,140,42,-0.49f,-0.5f,-13f,1,1,1);
   shield=bone(elbow[1],0,4.2f,0);
   box(shield,145,42,-4f,-5f,-3f,8,9,2);
   box(shield,166,42,-3f,-4f,-3.3f,6,8,1);
   box(shield,181,42,-4f,-5f,-3.3f,8,1,1);
   box(shield,200,42,-3f,4f,-3f,6,1,2);
   box(shield,217,42,-2f,5f,-3f,4,1,2);
   box(shield,230,42,-1f,6f,-3f,2,1,2);
   box(shield,239,42,-1.5f,-4f,-3.4f,3,8,1);
   box(shield,248,42,-0.5f,-3f,-3.5f,1,6,1);
   box(shield,0,55,-2f,-1f,-3.6f,4,1,1);
   box(shield,11,55,-0.5f,-1f,-3.7f,1,1,1);
   box(shield,16,55,-4.0f,-4f,-3.2f,1,8,1);
   box(shield,21,55,-3.0f,-3f,-3.5f,1,1,1);
   box(shield,26,55,3.0f,-4f,-3.2f,1,8,1);
   box(shield,31,55,2.0f,-3f,-3.5f,1,1,1);
  }
  float ease(float a,float b,float x){float u=Math.max(0,Math.min(1,(x-a)/(b-a)));return u*u*(3-2*u);}
  private float shape(float begin,float hit,float exit,float end,float t){
   return ease(begin,hit,t)-ease(exit,end,t);
  }
  private void stance(int style,int i,float t){
   int sign=i==0?-1:1;
   boolean lead=i==(style==1?1:0);
   float plant=ease(lead?1:2.5f,lead?8:9.5f,t),leave=ease(lead?28:25,lead?38:34,t);
   float planted=plant*(1-leave),z=(lead?(style==1?-4.1f:-2.7f):1.55f)*planted;
   float x=sign*(1.98f+(style==2?.96f:.44f)*planted);
   float y=.43f*(float)Math.sin(Math.PI*plant)*(1-leave)+.51f*(float)Math.sin(Math.PI*leave);
   float lean=Math.max(-.35f,Math.min(.36f,(z-torso.rotationPointZ)*.064f));
   leg[i].rotateAngleX=lean;leg[i].rotationPointX=x;
   leg[i].rotationPointY=24-10*(float)Math.cos(lean)-3.2f*Math.abs((float)Math.sin(lean))-y;
   leg[i].rotationPointZ=z-10*(float)Math.sin(lean);
  }
  // Invert the genuine parent bones, keeping the sword pivot in the glove.
  private static void unrotate(float[] d,ModelRenderer b){
   float c=(float)Math.cos(b.rotateAngleZ),q=(float)Math.sin(b.rotateAngleZ);
   float x=c*d[0]+q*d[1],y=-q*d[0]+c*d[1],z=d[2];
   c=(float)Math.cos(b.rotateAngleY);q=(float)Math.sin(b.rotateAngleY);
   d[0]=c*x-q*z;z=q*x+c*z;
   c=(float)Math.cos(b.rotateAngleX);q=(float)Math.sin(b.rotateAngleX);
   d[1]=c*y+q*z;d[2]=-q*y+c*z;
  }
  private void sweepEdge(float t,float coil,float cut,float drag){
   float yaw=-1.38f+2.25f*ease(13.4f,20.8f,t);
   float[] d={(float)Math.sin(yaw),.13f-.08f*cut,-(float)Math.cos(yaw)};
   unrotate(d,torso);unrotate(d,arm[0]);unrotate(d,elbow[0]);
   float w=ease(.5f,7,t)-ease(26,39,t),roll=(.11f*coil+.40f*cut+.31f*drag)*w;
   float c=(float)Math.cos(roll),q=(float)Math.sin(roll),x=d[0]*c+d[1]*q,y=-d[0]*q+d[1]*c;
   blade.rotateAngleX=.8f*(1-w)+(float)Math.atan2(y,Math.hypot(x,d[2]))*w;
   blade.rotateAngleY=(float)Math.atan2(-x,-d[2])*w;blade.rotateAngleZ=roll;
  }
  private void special(int style,float t,float pitch){
   if(style==1){
    float coil=shape(1,12,14,19,t),drive=shape(13,19,21.5f,31,t),recoil=shape(20,25,26,38,t);
    torso.rotationPointX=1.25f*drive-.56f*coil;
    torso.rotationPointY=14+.40f*coil+1.15f*drive+.38f*recoil;
    torso.rotationPointZ=2.3f*coil-8.0f*drive-1.6f*recoil;
    torso.rotateAngleX=.07f-.23f*coil+.42f*drive-.09f*recoil;
    torso.rotateAngleY=.02f-.36f*coil+.38f*drive;torso.rotateAngleZ=.038f*coil+.078f*drive-.05f*recoil;
    arm[1].rotateAngleX=-.17f+.63f*coil-1.47f*drive+.26f*recoil;
    arm[1].rotateAngleZ=-.10f-.34f*coil+.10f*drive;
    elbow[1].rotateAngleX=-.75f-.50f*coil+.79f*drive-.16f*recoil;
    shield.rotateAngleX=-arm[1].rotateAngleX-elbow[1].rotateAngleX-torso.rotateAngleX+.38f*coil-.12f*drive;
    shield.rotateAngleY=-.16f+.64f*coil-.50f*drive;shield.rotateAngleZ=.23f*coil-.26f*drive;
    arm[0].rotateAngleX=-.1f+.49f*drive-.14f*recoil;arm[0].rotateAngleZ=.12f+.21f*drive;
    cape.rotateAngleX+=.44f*drive-.15f*recoil;
   }else{
    float coil=shape(2,12.5f,14,19,t),cut=shape(14,19.5f,22.2f,33,t),drag=shape(20,24,27,39,t);
    torso.rotationPointX=-.65f*coil+.55f*cut;
    torso.rotationPointY=14+2.2f*coil+2.88f*cut+.84f*drag;
    torso.rotationPointZ=1.2f*coil-3.85f*cut-1.2f*drag;
    torso.rotateAngleX=.07f+.21f*coil+.22f*cut-.10f*drag;
    torso.rotateAngleY=.52f*coil-.26f*cut-.22f*drag;torso.rotateAngleZ=.16f*coil-.075f*cut-.06f*drag;
    arm[0].rotateAngleX=-.10f+.28f*coil-.47f*cut;arm[0].rotateAngleZ=.10f+.34f*coil+.07f*cut;
    arm[0].rotateAngleY=.22f+.63f*coil-.18f*cut-.50f*drag;elbow[0].rotateAngleX=-.38f+.25f*coil;
    sweepEdge(t,coil,cut,drag);
    arm[1].rotateAngleX=-.18f+.36f*coil+.37f*cut;arm[1].rotateAngleZ=-.10f-.52f*coil-.34f*cut;
    elbow[1].rotateAngleX=-.67f+.31f*cut;
    shield.rotateAngleX=-arm[1].rotateAngleX-elbow[1].rotateAngleX-torso.rotateAngleX;shield.rotateAngleY=-.16f+.34f*cut;
    cape.rotateAngleZ+=.37f*coil-.43f*cut;
   }
   head.rotateAngleX=-torso.rotateAngleX*.85f+.012f*pitch;
   head.rotateAngleY=-torso.rotateAngleY*.85f;head.rotateAngleZ=-.55f*torso.rotateAngleZ;
  }
  // Style zero has two distinct paths: the deliberate overhead stroke
  // and a triggered riposte. Only the former uses this authored pose.
  private void overhead(float t,float pitch){
   // Re-timed 2026-12-15: no frozen guard before the lift, no stop at the top,
   // and the blade accelerates all the way into the ground at IMPACT (clip 21).
   float blend=ease(5.5f,9.5f,t)*(1-ease(28,38,t));
   if(blend<=0)return;
   float body=blend*ease(12.5f,15.8f,t);
   float rise=ease(7.5f,15.2f,t);
   float dq=Math.max(0,Math.min(1,(t-14.4f)/6.6f)),drop=(float)Math.pow(dq,1.9);
   float lift=rise*(1-drop),strike=drop*(1-ease(21.3f,30.5f,t));
   float settle=ease(23,28,t)*(1-ease(30,38,t));
   torso.rotationPointZ=lerp(torso.rotationPointZ,1.3f*lift-3.5f*strike-.8f*settle,body);
   torso.rotateAngleX=lerp(torso.rotateAngleX,.06f-.17f*lift+.37f*strike-.055f*settle,body);
   torso.rotateAngleY=lerp(torso.rotateAngleY,.04f+.21f*lift-.13f*strike,body);
   torso.rotateAngleZ=lerp(torso.rotateAngleZ,.085f*lift-.05f*strike,body);
   arm[0].rotateAngleX=lerp(arm[0].rotateAngleX,-.21f-2.48f*lift-1.11f*strike,blend);
   arm[0].rotateAngleY=lerp(arm[0].rotateAngleY,.09f-.20f*lift-.09f*strike,blend);
   arm[0].rotateAngleZ=lerp(arm[0].rotateAngleZ,.10f-.50f*lift+.13f*strike,blend);
   elbow[0].rotateAngleX=lerp(elbow[0].rotateAngleX,-.39f+.17f*lift+.15f*strike,blend);
   float tilt=-.10f-1.96f*lift+.32f*strike;
   float[] d={.20f*lift+.41f*strike,(float)Math.sin(tilt),-(float)Math.cos(tilt)};
   unrotate(d,torso);unrotate(d,arm[0]);unrotate(d,elbow[0]);
   // Set twist independently of the blade direction, preserving the glove pivot.
   float roll=(.11f*lift+.20f*strike)*blend,c=(float)Math.cos(roll),q=(float)Math.sin(roll);
   float x=d[0]*c+d[1]*q,y=-d[0]*q+d[1]*c;
   blade.rotateAngleX=lerp(blade.rotateAngleX,(float)Math.atan2(y,Math.hypot(x,d[2])),blend);
   blade.rotateAngleY=(float)Math.atan2(-x,-d[2])*blend;blade.rotateAngleZ=roll;
   cape.rotateAngleX+=(.12f*strike-.07f*settle)*body;
   shield.rotateAngleX=-arm[1].rotateAngleX-elbow[1].rotateAngleX-torso.rotateAngleX;
   head.rotateAngleX=lerp(head.rotateAngleX,-.86f*torso.rotateAngleX+.012f*pitch,body);
   head.rotateAngleY=lerp(head.rotateAngleY,-.83f*torso.rotateAngleY,body);
  }
  private static float lerp(float a,float b,float w){return a+(b-a)*w;}
  public void render(Entity e,float stride,float speed,float age,float yaw,float pitch,float scale){
   EntityRoyalVanguard m=(EntityRoyalVanguard)e;
   float step=stride*.59f;
   float pace=Math.min(1,Math.max(0,speed));
   float toe=(float)Math.sin(step)*pace, sway=(float)Math.cos(step)*pace;
   float bounce=(float)Math.cos(2*step)*pace;
   float t=m.clipTime(age-((Entity)m).ticksExisted);
   float alt=t;
   if(m.style()!=0)t=0;
   float guard=ease(0,4.5f,t)-ease(15,21,t);
   float lift=ease(14,18,t)-ease(18,23,t);
   float slash=ease(18,23,t)-ease(24,38,t);
   float strain=ease(14,16,t)-ease(16,19,t);
   float idle=(float)Math.sin(age*.126);
   float weight=ease(14,18,t)-ease(18,25,t),kick=ease(20,23,t)-ease(23,31,t);
   float march=1-ease(0,5,t)+ease(31,40,t),walk=sway*march;
   torso.rotationPointX=.49f*toe*march-.42f*guard+.62f*kick;
   torso.rotateAngleZ=.045f*toe*march+.08f*weight-.13f*kick;
   torso.rotationPointY=14+.42f*bounce*march+.46f*weight+.105f*idle+.32f*guard+.42f*slash;
   torso.rotationPointZ=-1.42f*slash-.66f*kick+.22f*weight;
   torso.rotateAngleX=.07f+.13f*guard+.21f*slash+.012f*idle;
   torso.rotateAngleY=.12f*walk-.27f*guard+.61f*lift-.67f*slash-.095f*kick;
   head.rotateAngleX=-torso.rotateAngleX*.86f+.012f*pitch;
   head.rotateAngleY=march*.012f*net.minecraft.util.math.MathHelper.wrapDegrees(yaw)-torso.rotateAngleY*.83f;
   plume.rotateAngleX=.15f*idle-.18f*walk+.26f*lift-.3f*slash;
   cape.rotateAngleX=.2f+.25f*speed+.08f*idle+.27f*slash;
   arm[0].rotateAngleX=-.10f+.28f*walk-1.42f*lift-.84f*slash-.34f*guard;
   arm[0].rotateAngleZ=.10f+.62f*lift-.47f*slash;
   arm[0].rotateAngleY=.22f+.4f*lift-.96f*slash;
   elbow[0].rotateAngleX=-.38f-.25f*lift;
   blade.rotateAngleX=.8f-.18f*guard-.39f*lift+.79f*slash;
   arm[1].rotateAngleX=-.18f-.23f*walk-.84f*guard+.22f*slash+(m.riposte()?.27f*strain:0);
   arm[1].rotateAngleZ=-.10f-.34f*slash;
   elbow[1].rotateAngleX=-.75f-.18f*guard;
   shield.rotateAngleX=-arm[1].rotateAngleX-elbow[1].rotateAngleX-torso.rotateAngleX;
   shield.rotateAngleY=-.16f+.28f*guard;
   shield.rotationPointX=-2.7f*guard;
   arm[0].rotateAngleX+=.06f*idle-.12f*kick;
   elbow[0].rotateAngleX+=-.23f*weight+.17f*kick;
   shield.rotateAngleZ=-.08f*guard+.055f*walk;
   shield.rotationPointX-=.48f*weight;
   cape.rotateAngleZ=.08f*toe+.18f*lift-.14f*slash;
   plume.rotateAngleZ=.12f*toe-.24f*weight+.2f*kick;
   head.rotateAngleZ=0;
   blade.rotateAngleY=blade.rotateAngleZ=0;
   if(m.style()!=0&&alt>0)special(m.style(),alt,pitch);
   else if(m.style()==0&&!m.riposte())overhead(t,pitch);
   for(int i=0;i<2;i++){
    int s=i==0?-1:1;
    if(m.style()!=0&&alt>0)stance(m.style(),i,alt);
    else{
    leg[i].rotationPointX=s*1.98f;
    leg[i].rotateAngleX=.77f*walk*s+.12f*s*guard+.2f*s*slash;
    leg[i].rotationPointY=14-1.25f*Math.max(0,toe*s)*march;
    leg[i].rotationPointZ=-s*.69f*kick;
    }
    leg[i].render(scale);
   }
   torso.render(scale);
  }
 }
}
