package studio.osx2.necrocraft.client;
import studio.osx2.necrocraft.EntityRoyalHalberd;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import static net.minecraft.client.renderer.GlStateManager.*;
import org.lwjgl.opengl.GL11;

public final class HalberdRender extends RenderLiving<EntityRoyalHalberd>{
 private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/royal_halberd.png");
 public static void register(){RenderingRegistry.registerEntityRenderingHandler(EntityRoyalHalberd.class,HalberdRender::new);}
 public HalberdRender(RenderManager rm){super(rm,new Rig(),.55f);}
 protected ResourceLocation getEntityTexture(EntityRoyalHalberd m){return SKIN;}
 // This hook runs before RenderLivingBase translates to the model's Y=24 foot plane.
 protected void preRenderCallback(EntityRoyalHalberd m,float pt){
  scale(1.15f,1.15f,1.15f);
 }
 protected void applyRotations(EntityRoyalHalberd m,float a,float yaw,float pt){
  super.applyRotations(m,a,m.age()>0?m.facing():yaw,pt);
 }
 private static void point(BufferBuilder b,double a,double r,double h,int alpha){
  b.pos(Math.sin(a)*r,h,Math.cos(a)*r).color(115,228,255,alpha).endVertex();
 }
 private static void fx(BufferBuilder b,double x,double y,double z,int color,double alpha){
  b.pos(x,y,z).color((color>>16)&255,(color>>8)&255,color&255,(int)Math.min(255,Math.max(0,alpha))).endVertex();
 }
 private static double RigSmooth(double a,double b,double x){
  double q=Math.max(0,Math.min(1,(x-a)/(b-a)));return q*q*(3-2*q);
 }
 public void doRender(EntityRoyalHalberd m,double x,double y,double z,float yaw,float pt){
  super.doRender(m,x,y,z,yaw,pt);
  if(((net.minecraft.entity.EntityLivingBase)m).deathTime>0||renderOutlines)return;
  float t=m.age()+pt;boolean incoming=((Entity)m).ticksExisted<13;
  if(!incoming&&(t<2||t>32))return;
  GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
  pushMatrix();
  try{
  translate(x,y+.025,z);rotate(-m.facing(),0,1,0);
  GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_CULL_FACE);
  GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(770,771);GL11.glDepthMask(false);
  Tessellator tes=Tessellator.getInstance(); BufferBuilder b=tes.getBuffer();
  b.begin(7,DefaultVertexFormats.POSITION_COLOR);
  if(incoming){
   float k=(((Entity)m).ticksExisted+pt)/13f;
   for(int i=0;i<8;i++){
    double a=i*Math.PI/4+k*.55;
    int alpha=(int)(220*(1-k));
    point(b,a,.74,0,alpha);point(b,a+.21,.74,0,alpha);
    point(b,a+.23,.68,k*2.35,0);point(b,a,.68,k*2.35,0);
   }
  }
  if(t>2&&t<22){
   double arc=EntityRoyalHalberd.HALF_ARC;
   int n=(int)Math.min(255,60+10*t);
   for(int i=0;i<32;i++){
    double a=-arc+2*i*arc/32,z1=a+arc*.054;
    for(double r:new double[]{EntityRoyalHalberd.INNER,EntityRoyalHalberd.OUTER}){
     point(b,a,r,0,n);point(b,z1,r,0,n);point(b,z1,r-.06,0,n);point(b,a,r-.06,0,n);
    }
    point(b,a,1.45,0,n/9);point(b,z1,1.45,0,n/9);point(b,z1,3.65,0,n/6);point(b,a,3.65,0,n/6);
   }
  }
  if(t>=16&&t<27){
   double head=Rig.ease(16,24,t),tail=Rig.ease(19,27,t);
   for(int i=0;i<28;i++){
    double u=tail+(head-tail)*i/28,v=tail+(head-tail)*(i+1)/28;
    double a=1.309-u*2.618,c=1.309-v*2.618;
    int alpha=(int)(195*(i+1)/28f*Math.min(1,(27-t)*.33));
    point(b,a,3.65,1.42-.43*u,alpha);point(b,c,3.65,1.42-.43*v,alpha);
    point(b,c,2.4,1.36-.43*v,0);point(b,a,2.4,1.36-.43*u,0);
   }
  }

  // Paired facets of a crest, confined to the outer edge of the sweep.
  if(t>5&&t<32){
   for(int i=0;i<19;i++){
    double a=1.238-i*2.476/18;
    double q=RigSmooth(5,16,t)*(1-RigSmooth(19+i*.29,26+i*.29,t));
    double hit=RigSmooth(15+i*.31,18+i*.31,t)*(1-RigSmooth(18+i*.31,25+i*.31,t));
    double r=EntityRoyalHalberd.OUTER-.11,top=.075+.28*q+.93*hit+(i%3==0?.21*q:0);
    double sine=Math.sin(a),cos=Math.cos(a);
    for(int side=-1;side<=1;side+=2){
     double spread=side*.128*q;
     fx(b,sine*(r-.04),.048,cos*(r-.04),0x226ccd,110*q);
     fx(b,sine*r+cos*spread,.09+.07*q,cos*r-sine*spread,0x24bdf7,190*q);
     fx(b,sine*r+cos*spread*.64,.6*top,cos*r-sine*spread*.64,0x69edff,145*q);
     fx(b,sine*r-cos*.088*hit,top,cos*r+sine*.088*hit,0xdfffff,236*q);
    }
   }
  }

  tes.draw();
  }finally{popMatrix();GL11.glPopAttrib();}
 }
 static final class Rig extends ModelBase {
  ModelRenderer torso,head,plume,pole,cape;
  ModelRenderer[] leg=new ModelRenderer[2],upper=new ModelRenderer[2],fore=new ModelRenderer[2],pad=new ModelRenderer[2];
  ModelRenderer bone(ModelRenderer p,float x,float y,float z){
   ModelRenderer b=new ModelRenderer(this); b.setRotationPoint(x,y,z); if(p!=null)p.addChild(b);return b;
  }
  void box(ModelRenderer b,int u,int v,float x,float y,float z,int w,int h,int d){
   // Keep the tip at its old world radius: 48*1.15 ~= 55. The hands keep both anchors.
   if(b==pole && x<=-36){
    x+=7;
    if(w==63||w==26)w-=7;
   }
   b.setTextureOffset(u,v).addBox(x,y,z,w,h,d);
  }
  Rig(){
   textureWidth=256;textureHeight=256;
   torso=bone(null,0,8,0);
   head=bone(torso,0,-13,0);
   plume=bone(head,0,-9,0);
   cape=bone(torso,0,-13,4.2f);
   pole=bone(torso,0,-6,-10);
   // generated
   box(torso,0,0,-5f,-13f,-3.5f,10,14,7);
   box(torso,35,0,-6f,-13f,-4f,12,8,8);
   box(torso,76,0,-5f,-12f,-4.5f,10,4,1);
   box(torso,99,0,-4f,-10f,-4.75f,8,4,1);
   box(torso,118,0,-1f,-12f,-4.9f,2,6,1);
   box(torso,125,0,-2f,-10f,-5.1f,4,3,1);
   box(torso,136,0,-1f,-9.6f,-5.2f,2,2,1);
   box(torso,143,0,-5.5f,-4f,-4.1f,11,3,8);
   box(torso,182,0,-2f,-3.3f,-4.35f,4,2,1);
   box(torso,193,0,-2.5f,-1f,-4f,5,8,1);
   box(torso,206,0,-0.5f,-1f,-4.1f,1,7,1);
   box(head,211,0,-4.5f,-9f,-4.5f,9,10,9);
   box(head,0,22,-4f,-10f,-4f,8,2,8);
   box(head,33,22,-4.5f,-6f,-5f,9,2,1);
   box(head,54,22,-4f,-5.75f,-5.1f,8,1,1);
   box(head,73,22,-5f,-8f,-5.2f,10,2,3);
   box(head,100,22,-0.5f,-10.25f,-5.5f,1,8,9);
   box(head,121,22,-3f,-4f,-5.25f,6,5,1);
   box(head,136,22,-2.5f,-3.7f,-5.35f,1,3,1);
   box(head,141,22,-0.5f,-3.7f,-5.35f,1,3,1);
   box(head,146,22,1.5f,-3.7f,-5.35f,1,3,1);
   box(plume,151,22,-1.5f,-2f,2f,3,2,5);
   box(plume,168,22,-1f,-1f,6f,2,5,2);
   box(cape,177,22,-5.5f,0f,0f,11,20,1);
   box(cape,202,22,-5.5f,17f,0.05f,11,1,1);
   box(cape,227,22,-1.5f,1f,0.04f,3,13,1);
   box(head,236,22,-3.5f,-5.64f,-5.25f,3,1,1);
   box(head,245,22,-5.7f,-6f,-1f,2,3,3);
   box(head,0,44,-4.65f,-4.1f,-5.1f,2,5,2);
   box(head,9,44,-6.7f,-8f,-1f,2,4,2);
   box(head,18,44,-7.9f,-11f,-1f,2,5,2);
   box(head,27,44,-7.9f,-13f,-1f,1,3,2);
   box(torso,34,44,-4.0f,-10f,-4.95f,1,2,1);
   box(torso,39,44,-5.5f,-1.5f,-3.7f,3,4,6);
   box(cape,58,44,-5.4f,20f,0f,4,2,1);
   leg[0]=bone(null,-3.2f,8f,0f);
   box(leg[0],69,44,-2.5f,0f,-2.5f,5,15,5);
   box(leg[0],90,44,-3.0f,1f,-3f,6,4,6);
   box(leg[0],115,44,-2.5f,6f,-3.7f,5,3,3);
   box(leg[0],132,44,-1.5f,6f,-3.85f,3,1,1);
   box(leg[0],141,44,-2.5f,9f,-3f,5,4,6);
   box(leg[0],164,44,-3.0f,13f,-4f,6,3,8);
   box(leg[0],193,44,-2.5f,13f,-4.25f,5,1,2);
   box(leg[0],208,44,-3.0f,15f,-4.1f,6,1,1);
   pad[0]=bone(torso,-9f,-10.5f,0f);
   box(pad[0],223,44,-4.0f,-3.2f,-4f,8,6,8);
   box(pad[0],0,65,-3.5f,-4f,-3.5f,7,3,7);
   box(pad[0],29,65,-4.0f,-2f,-4.15f,8,1,8);
   box(pad[0],62,65,-4.3f,1.3f,-4.3f,5,3,8);
   box(pad[0],89,65,-1.5f,-0.8f,-4.15f,3,2,1);
   box(pad[0],98,65,-0.5f,-0.7f,-4.23f,1,2,1);
   upper[0]=bone(torso,-9f,-10.5f,0f);
   box(upper[0],103,65,-2.0f,0f,-2f,4,10,4);
   fore[0]=bone(torso,0f,0f,0f);
   box(fore[0],120,65,-2.5f,-1f,-2.5f,5,9,5);
   box(fore[0],141,65,-2.5f,5f,-2.6f,5,1,5);
   box(fore[0],162,65,-2.5f,2f,-2.65f,5,2,5);
   box(pole,183,65,-8.3f,-2.5f,-2.5f,5,5,5);
   box(pole,204,65,-8.3f,-1.8f,-2.6f,5,3,1);
   box(head,217,65,0.5f,-5.64f,-5.25f,3,1,1);
   box(head,226,65,3.7f,-6f,-1f,2,3,3);
   box(head,237,65,2.65f,-4.1f,-5.1f,2,5,2);
   box(head,246,65,4.7f,-8f,-1f,2,4,2);
   box(head,0,80,5.9f,-11f,-1f,2,5,2);
   box(head,9,80,6.9f,-13f,-1f,1,3,2);
   box(torso,16,80,3.0f,-10f,-4.95f,1,2,1);
   box(torso,21,80,2.5f,-1.5f,-3.7f,3,4,6);
   box(cape,40,80,1.4f,20f,0f,4,2,1);
   leg[1]=bone(null,3.2f,8f,0f);
   box(leg[1],51,80,-2.5f,0f,-2.5f,5,15,5);
   box(leg[1],72,80,-3.0f,1f,-3f,6,4,6);
   box(leg[1],97,80,-2.5f,6f,-3.7f,5,3,3);
   box(leg[1],114,80,-1.5f,6f,-3.85f,3,1,1);
   box(leg[1],123,80,-2.5f,9f,-3f,5,4,6);
   box(leg[1],146,80,-3.0f,13f,-4f,6,3,8);
   box(leg[1],175,80,-2.5f,13f,-4.25f,5,1,2);
   box(leg[1],190,80,-3.0f,15f,-4.1f,6,1,1);
   pad[1]=bone(torso,9f,-10.5f,0f);
   box(pad[1],205,80,-4.0f,-3.2f,-4f,8,6,8);
   box(pad[1],0,101,-3.5f,-4f,-3.5f,7,3,7);
   box(pad[1],29,101,-4.0f,-2f,-4.15f,8,1,8);
   box(pad[1],62,101,-0.7f,1.3f,-4.3f,5,3,8);
   box(pad[1],89,101,-1.5f,-0.8f,-4.15f,3,2,1);
   box(pad[1],98,101,-0.5f,-0.7f,-4.23f,1,2,1);
   upper[1]=bone(torso,9f,-10.5f,0f);
   box(upper[1],103,101,-2.0f,0f,-2f,4,10,4);
   fore[1]=bone(torso,0f,0f,0f);
   box(fore[1],120,101,-2.5f,-1f,-2.5f,5,9,5);
   box(fore[1],141,101,-2.5f,5f,-2.6f,5,1,5);
   box(fore[1],162,101,-2.5f,2f,-2.65f,5,2,5);
   box(pole,183,101,3.3f,-2.5f,-2.5f,5,5,5);
   box(pole,204,101,3.3f,-1.8f,-2.6f,5,3,1);
   box(pole,0,116,-46f,-1f,-1f,63,2,2);
   box(pole,131,116,-39f,-0.6f,-1.1f,26,1,1);
   box(pole,186,116,-42f,-1.5f,-1.5f,2,3,3);
   box(pole,197,116,-36f,-1.5f,-1.5f,2,3,3);
   box(pole,208,116,-13f,-1.5f,-1.5f,2,3,3);
   box(pole,219,116,-10f,-1.5f,-1.5f,2,3,3);
   box(pole,230,116,10f,-1.5f,-1.5f,2,3,3);
   box(pole,241,116,15f,-1.5f,-1.5f,2,3,3);
   box(pole,0,123,-46f,-2f,-2f,5,4,4);
   box(pole,19,123,-51f,-1f,-1f,6,2,2);
   box(pole,36,123,-55f,-0.5f,-0.5f,5,1,1);
   box(pole,49,123,-46f,-5f,-1.65f,10,4,3);
   box(pole,76,123,-48f,-8f,-1f,14,4,2);
   box(pole,109,123,-47f,-8.25f,-1.25f,12,2,1);
   box(pole,136,123,-46f,-8.6f,-1.1f,10,1,2);
   box(pole,161,123,-47f,-9.4f,-0.9f,12,1,2);
   box(pole,190,123,-48f,-7.5f,-0.95f,2,3,2);
   box(pole,199,123,-44f,1f,-1.1f,6,3,2);
   box(pole,216,123,-43f,4f,-1f,4,2,2);
   box(pole,229,123,-42f,6f,-0.5f,2,2,1);
  }
  static float ease(float a,float b,float x){float u=Math.max(0,Math.min(1,(x-a)/(b-a)));return u*u*(3-2*u);}
  // Local +Y along the two segments, palm anchors on the pole, not on the shoulder.
  void reach(ModelRenderer b,double x,double y,double z){
   b.rotateAngleX=(float)Math.atan2(z,Math.hypot(x,y));
   b.rotateAngleZ=(float)-Math.atan2(x,y);
  }
  void arms(int i,int s){
   double grip=5.8*s,cp=Math.cos(pole.rotateAngleZ),sp=Math.sin(pole.rotateAngleZ);
   double dx=pole.rotationPointX+grip*cp,pY=pole.rotationPointY+grip*sp;
   double px=dx*Math.cos(pole.rotateAngleY)-9*s,pz=pole.rotationPointZ-dx*Math.sin(pole.rotateAngleY);
   double py=pY+10.5, len=Math.sqrt(px*px+py*py+pz*pz);
   double k=(px*s*.75+py*.65+pz*.35)/(len*len);
   double nx=s*.75-px*k,ny=.65-py*k,nz=.35-pz*k;
   double f=Math.sqrt(Math.max(0,9*9-len*len/4)/(nx*nx+ny*ny+nz*nz));
   double ex=.5*px+nx*f,ey=.5*py+ny*f,ez=.5*pz+nz*f;
   reach(upper[i],ex,ey,ez);
   fore[i].setRotationPoint((float)ex+9*s,(float)ey-10.5f,(float)ez);
   reach(fore[i],px-ex,py-ey,pz-ez);
  }
  public void render(Entity e,float stride,float speed,float age,float yaw,float pitch,float scale){
   EntityRoyalHalberd m=(EntityRoyalHalberd)e;
   float step=stride*.51f;
   float pace=Math.min(1,Math.max(0,speed));
   float toe=(float)Math.sin(step)*pace, sway=(float)Math.cos(step)*pace;
   float bounce=(float)Math.cos(2*step)*pace;
   float t=m.age()>0?m.age()+age-((Entity)m).ticksExisted:0;
   float guard=ease(0,15,t)-ease(26,41,t);
   float swing=ease(16,24,t)-ease(26,41,t);
   float lean=ease(13,22,t)-ease(26,42,t);
   float back=ease(42,46,t)-ease(47,53,t);
   float idle=(float)Math.sin(age*.126),walk=sway*(1-ease(0,5,t)+ease(42,49,t));
   float march=1-ease(0,7,t)+ease(42,52,t);
   float sink=ease(18,24,t)-ease(24,34,t);
   float breath=(float)Math.sin(age*.17);
   torso.rotationPointX=.64f*toe*march+.76f*guard-1.48f*sink;
   torso.rotateAngleZ=.047f*toe*march+.048f*guard-.13f*sink;
   torso.rotationPointY=8+.56f*bounce*march+.36f*sink+.145f*idle+.7f*guard+1.6f*lean;
   torso.rotationPointZ=-1.42f*lean+back;
   torso.rotateAngleX=.04f+.16f*lean+.011f*idle;
   torso.rotateAngleY=.12f*walk+.26f*guard-1.6f*swing;
   head.rotateAngleX=-torso.rotateAngleX*.86f+.012f*pitch;
   head.rotateAngleY=(1-ease(0,5,t))*.012f*yaw-torso.rotateAngleY*.76f;
   plume.rotateAngleX=.12f*idle-.18f*walk+.34f*lean;
   cape.rotateAngleX=.16f+.28f*speed+.06f*idle+.35f*lean;
   cape.rotateAngleZ=-.18f*swing+.076f*toe*march-.18f*sink;
   pole.rotateAngleZ=.88f+.035f*idle-.8f*guard-.13f*swing;
   pole.rotateAngleY=-.15f-.16f*guard-1.05f*swing;
   pole.rotationPointY=-6f+.17f*idle-1.3f*guard+2.6f*swing;
   pole.rotateAngleZ+=.04f*walk-.061f*sink;
   pole.rotationPointY+=.22f*walk+.26f*breath+.4f*sink;
   plume.rotateAngleZ=.085f*toe*march-.22f*guard+.32f*sink;
   for(int i=0;i<2;i++){
    int s=i==0?-1:1;
    leg[i].rotationPointY=8-1.55f*Math.max(0,toe*s)*march;
    leg[i].rotationPointZ=-s*.78f*lean;
    leg[i].rotateAngleX=.69f*walk*s+.12f*s*guard-.26f*s*lean;
    pad[i].rotateAngleZ=-s*(.12f+.27f*guard+.14f*swing);
    leg[i].render(scale);
    arms(i,s);
   }
   torso.render(scale);
  }
 }
}
