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
  float t=m.clipTime(pt);boolean incoming=((Entity)m).ticksExisted<13;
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
  if(m.style()!=0){
   boolean first=m.style()==1;
   double hit=20,k=RigSmooth(1,hit-4,t)*(1-RigSmooth(hit,hit+6,t));
   double out=RigSmooth(hit-5,hit,t),r=first?4.42:2.05;
   int color=0x6edfff;
   for(int i=0;i<24;i++){
    double a=i*Math.PI/12,c=a+.23;
    for(int j=0;j<4;j++){
     double an=j==0||j==3?a:c,q=j<2?1:.91;
     double xx,yy,zz;
     if(first){
      xx=Math.sin(an)*q*.25;
      yy=1.26+Math.cos(an)*q*.25;
      zz=.86+(r-.86)*out;
     }else{
      xx=Math.sin(an)*q*1.18;
      yy=.05+.35*out*(i%3);
      zz=2.05+Math.cos(an)*q*1.18;
     }
     fx(b,xx,yy,zz,color,(j<2?225:38)*k);
    }
   }
  }else{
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

  }
  tes.draw();
  }finally{popMatrix();GL11.glPopAttrib();}
 }
 static final class Rig extends ModelBase {
  ModelRenderer torso,head,plume,pole,cape,hinge;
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
   // A different tiny inflation per box keeps overlapping armour faces from flickering.
   b.setTextureOffset(u,v).addBox(x,y,z,w,h,d,((boxes++%9)-4)*.012f);
  }
  private int boxes;
  Rig(){
   textureWidth=256;textureHeight=256;
   torso=bone(null,0,8,0);
   head=bone(torso,0,-13,0);
   plume=bone(head,0,-9,0);
   cape=bone(torso,0,-13,4.2f);
   hinge=bone(torso,0,0,0);pole=bone(hinge,0,-6,-10);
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
  // Keyframe channels: grip centre xyz, shaft yaw/roll, swing pitch in the
  // hinge, edge roll, and torso pitch/y/z. The strike is authored around
  // the server clock. Lead the first damage frame across packet interpolation.
  private static final float[][] CHOP={
   // Re-timed 2026-12-15: same poses as the old table, but the blade now speeds up
   // evenly into the ground (impact at real tick ~11 = damage), no hold or dip.
   {0,0,-6,-10,-.15f,.88f,0,0,.04f,8,0},
   {.5f,.003f,-6.026f,-9.999f,-.15f,.878f,0,0,.04f,7.997f,.001f},
   {1,.019f,-6.189f,-9.992f,-.149f,.868f,-.001f,.003f,.04f,7.981f,.011f},
   {1.5f,.063f,-6.62f,-9.973f,-.145f,.842f,-.002f,.009f,.039f,7.937f,.036f},
   {2,.137f,-7.37f,-9.938f,-.14f,.796f,-.005f,.02f,.038f,7.863f,.082f},
   {2.5f,.252f,-8.555f,-9.88f,-.131f,.725f,-.009f,.039f,.036f,7.748f,.155f},
   {3,.407f,-10.221f,-9.789f,-.119f,.626f,-.016f,.068f,.033f,7.593f,.263f},
   {3.5f,.608f,-12.516f,-9.647f,-.103f,.495f,-.028f,.112f,.029f,7.392f,.421f},
   {4,.847f,-15.617f,-9.408f,-.082f,.328f,-.047f,.184f,.022f,7.153f,.66f},
   {4.5f,.95f,-20.399f,-8.468f,-.052f,.142f,-.138f,.403f,-.002f,7,1.213f},
   {5,.593f,-23.625f,-5.701f,-.036f,.067f,-.475f,.827f,-.059f,7,1.854f},
   {5.5f,.151f,-26.244f,-1.747f,-.024f,.014f,-.965f,1.399f,-.134f,7,2.573f},
   {6,0,-26.331f,2.321f,-.065f,0,-1.457f,1.997f,-.198f,7,3.174f},
   {6.5f,0,-23.854f,4.277f,-.23f,0,-1.689f,2.289f,-.223f,7,3.405f},
   {7,0,-21.612f,5.591f,-.379f,0,-1.843f,2.485f,-.239f,7,3.55f},
   {7.5f,0,-19.669f,6.6f,-.509f,0,-1.962f,2.635f,-.251f,7,3.658f},
   {8,0,-17.935f,7.437f,-.624f,0,-2.06f,2.76f,-.261f,7,3.745f},
   {8.5f,0,-16.432f,8.126f,-.725f,0,-2.141f,2.863f,-.269f,7,3.815f},
   {9,0,-15.146f,8.694f,-.81f,0,-2.207f,2.947f,-.275f,7,3.872f},
   {9.5f,0,-14.136f,9.126f,-.878f,0,-2.258f,3.011f,-.28f,7,3.915f},
   {10,0,-13.316f,9.468f,-.932f,0,-2.298f,3.062f,-.284f,7,3.949f},
   {10.5f,0,-12.72f,9.712f,-.972f,0,-2.326f,3.099f,-.287f,7,3.972f},
   {11,0,-12.324f,9.872f,-.998f,0,-2.345f,3.122f,-.289f,7,3.988f},
   {11.5f,0,-12.098f,9.961f,-1.013f,0,-2.355f,3.136f,-.29f,7,3.996f},
   {12,0,-12.014f,9.995f,-1.019f,0,-2.359f,3.141f,-.29f,7,3.999f},
   {12.5f,0,-12,10,-1.02f,0,-2.36f,3.142f,-.29f,7,4},
   {13,0,-12.048f,10,-1.019f,0,-2.35f,3.142f,-.289f,7,4},
   {13.5f,0,-12.216f,10,-1.014f,0,-2.318f,3.142f,-.285f,7,4},
   {14,0,-12.528f,10,-1.004f,0,-2.261f,3.142f,-.279f,7,4},
   {14.5f,0,-13.04f,9.999f,-.988f,0,-2.175f,3.142f,-.269f,7,3.999f},
   {15,.056f,-14.172f,9.274f,-.894f,0,-2.083f,3.142f,-.257f,7,3.908f},
   {15.5f,.208f,-15.384f,7.476f,-.76f,0,-1.975f,3.142f,-.243f,7,3.765f},
   {16,.432f,-16.596f,4.86f,-.574f,0,-1.828f,3.142f,-.221f,7,3.548f},
   {16.5f,.704f,-17.609f,1.648f,-.331f,0,-1.616f,3.142f,-.187f,7,3.206f},
   {17,1,-18.534f,-3.874f,-.05f,0,-1.214f,3.142f,-.087f,7,2.368f},
   {17.5f,1.593f,-15.878f,-8.335f,-.14f,0,-.9f,3.142f,.039f,7.318f,.259f},
   {18,2.067f,-13.265f,-10.122f,-.363f,0,-.669f,3.142f,.133f,7.93f,-1.862f},
   {18.5f,2.153f,-11.455f,-10.584f,-.67f,0,-.361f,3.142f,.183f,8.652f,-2.705f},
   {19,2.073f,-10.673f,-10.876f,-1.03f,0,-.123f,3.142f,.217f,9.322f,-3.341f},
   {19.5f,2,-10.5f,-11,-1.43f,0,.065f,3.142f,.25f,10,-4},
   {21.5f,2,-10.5f,-11,-1.43f,0,.085f,3.142f,.29f,11,-4},
   {24.5f,2,-10.5f,-11,-1.34f,.09f,.055f,3.03f,.21f,9.7f,-3},
   {28.5f,2.067f,-10.837f,-10.768f,-1.11f,.38f,.06f,2.38f,.14f,8.7f,-1.7f},
   {34,1.394f,-9.59f,-11.606f,-.48f,.78f,.15f,.75f,.08f,8,-1},
   {42,0,-6,-10,-.15f,.88f,0,0,.04f,8,0}
  };
  private static float tangent(int i,int c){
   if(i==0||i==CHOP.length-1)return 0;
   float[] a=CHOP[i-1],b=CHOP[i],d=CHOP[i+1];
   float m=(b[c]-a[c])/(b[0]-a[0]),n=(d[c]-b[c])/(d[0]-b[0]);
   return m*n>0?2*m*n/(m+n):0;
  }
  private static float key(int i,int c,float t){
   float[] a=CHOP[i],b=CHOP[i+1];
   float dt=b[0]-a[0],x=Math.max(0,Math.min(1,(t-a[0])/dt)),y=x*x,z=y*x;
   return (2*z-3*y+1)*a[c]+(z-2*y+x)*dt*tangent(i,c)
       +(-2*z+3*y)*b[c]+(z-y)*dt*tangent(i+1,c);
  }
  private void overhead(float t){
   int i=0;
   while(i<CHOP.length-2&&t>CHOP[i+1][0])i++;
   pole.setRotationPoint(key(i,1,t),key(i,2,t),key(i,3,t));
   pole.rotateAngleY=key(i,4,t);
   pole.rotateAngleZ=key(i,5,t);
   hinge.rotateAngleX=key(i,6,t);
   pole.rotateAngleX=key(i,7,t);
   torso.rotateAngleX=key(i,8,t);
   torso.rotationPointY=key(i,9,t);
   torso.rotationPointZ=key(i,10,t);
   torso.rotateAngleY=0;
   torso.rotateAngleZ=0;
   head.rotateAngleX=-torso.rotateAngleX*.85f;
   head.rotateAngleY=0;
  }
  // Rigid boot/greave mesh: rotate about the sole, then solve the bone
  // origin back from the planted foot. In the loaded stance only the hips
  // move; the soles hold their world-relative positions through contact.
  private void overheadFoot(int i,int s,float t){
   boolean lead=s<0;
   float step=lead?ease(.4f,5.6f,t):ease(1.4f,6.6f,t);
   float leave=lead?ease(31,39,t):ease(28,36,t);
   float extension=step*(1-leave);
   float dx=(lead?-.5f:.43f)*extension;
   float dz=(lead?-2.8f:2.08f)*extension;
   float lift=.42f*(float)Math.sin(Math.PI*step)*(1-leave);
   lift+=.54f*(float)Math.sin(Math.PI*leave);
   // Lower the heel during load; keep the foot pinned instead of sliding
   // the whole thigh model along its rotation axis.
   float bend=(dz-torso.rotationPointZ)*(.60f/16f);
   float side=(torso.rotationPointX-dx)*(.40f/16f);
   leg[i].rotateAngleX=bend;
   leg[i].rotateAngleZ=side;
   leg[i].rotationPointX=s*3.2f+dx+16*(float)(Math.sin(side)*Math.cos(bend));
   leg[i].rotationPointY=24-lift-16*(float)(Math.cos(side)*Math.cos(bend))-3*(float)Math.abs(Math.sin(side))-4.25f*(float)Math.abs(Math.sin(bend)*Math.cos(side));
   leg[i].rotationPointZ=dz-16*(float)Math.sin(bend);
  }
  void arms(int i,int s,boolean split,float chopClock){
   double grip=(split?7.3:5.8)*s,cp=Math.cos(pole.rotateAngleZ),sp=Math.sin(pole.rotateAngleZ);
   double dx=grip*cp,pY=pole.rotationPointY+grip*sp;
   double px=pole.rotationPointX+dx*Math.cos(pole.rotateAngleY)-9*s,pz=pole.rotationPointZ-dx*Math.sin(pole.rotateAngleY);
   // Transform both hand anchors through the same X hinge as the shaft.
   double cs=Math.cos(hinge.rotateAngleX),sn=Math.sin(hinge.rotateAngleX);
   if(split){
    // ModelRenderer transforms shaft points as Rx(hinge)*Rz*Ry*Rx(edge).
    // Physical grips are centered at +/-5.8 in the pole mesh.
    // In the downswing the hands sit closer together, so the rear arm stays
    // in front of the chest instead of folding into the shoulder.
    grip=(5.8-2.5*(chopClock>0?motion(12,16,28,34,chopClock):0))*s;
    double cy=Math.cos(pole.rotateAngleY),sy=Math.sin(pole.rotateAngleY);
    double vy=grip*cy*sp,vz=-grip*sy;
    px=pole.rotationPointX+grip*cy*cp-9*s;
    pY=pole.rotationPointY+cs*vy-sn*vz;
    pz=pole.rotationPointZ+sn*vy+cs*vz;
   }else{
    double rel=pz-pole.rotationPointZ;
    pY+=grip*sp*(cs-1)-rel*sn;
    pz+=rel*(cs-1)+grip*sp*sn;
   }
   double py=pY+10.5, len=Math.sqrt(px*px+py*py+pz*pz);
   double bx=split?s*3.1:s*.75,by=split?.25:.65,bz=split?.82:.35;
   if(s>0&&chopClock>0){
    // Positive model X is anatomically left. Bias only this elbow out
    // and around the pauldron; the glove stays on its exact shaft anchor.
    float feed=motion(13,15.2f,20.5f,26,chopClock);
    bx+=1.85*feed;bz-=1.4*feed;
   }
   double k=(px*bx+py*by+pz*bz)/(len*len);
   double nx=bx-px*k,ny=by-py*k,nz=bz-pz*k;
   double a=split?10:9,b=split?8:9;
   double d=Math.max(1e-4,len),along=Math.min(a,(a*a-b*b+d*d)/(2*d));
   double mid=along/d;
   double f=Math.sqrt(Math.max(0,a*a-along*along)/Math.max(1e-9,nx*nx+ny*ny+nz*nz));
   double ex=mid*px+nx*f,ey=mid*py+ny*f,ez=mid*pz+nz*f;
   reach(upper[i],ex,ey,ez);
   fore[i].setRotationPoint((float)ex+9*s,(float)ey-10.5f,(float)ez);
   reach(fore[i],px-ex,py-ey,pz-ez);
  }
  private float motion(float a,float b,float c,float d,float t){
   return ease(a,b,t)-ease(c,d,t);
  }
  private void grounded(int style,int i,int side,float t){
   boolean lead=i==(style==1?0:1);
   float lift=ease(lead?1:2.4f,lead?8:9.2f,t),leave=ease(lead?29:27,lead?40:37,t);
   float still=lift*(1-leave);
   float z=(lead?(style==1?-4.1f:-2.8f):1.55f)*still;
   float x=side*(3.2f+(style==0?.63f:.32f)*still);
   float hop=.46f*(float)Math.sin(Math.PI*lift)*(1-leave)+.42f*(float)Math.sin(Math.PI*leave);
   float bend=(z-torso.rotationPointZ)*.0405f;
   leg[i].rotateAngleX=bend;leg[i].rotateAngleZ=0;
   leg[i].rotationPointX=x;leg[i].rotationPointZ=z-16*(float)Math.sin(bend);
   leg[i].rotationPointY=24-hop-16*(float)Math.cos(bend)-4.25f*Math.abs((float)Math.sin(bend));
  }
  // Alternate clips intentionally share only the impact clock. The thrust
  // slips along the shaft axis; the sweep is a horizontal shoulder turn.
  private void weaponPass(int style,float t,float pitch){
   float load=motion(0,10.8f,12,17.4f,t);
   float plant=motion(1,11,26,41,t);
   float strike=motion(style==0?12:13,18.55f,21.6f,33,t);
   float carry=motion(20,25,26,39,t);
   if(style==0){
    torso.rotationPointX=1.02f*load-.65f*strike-.55f*carry;
    torso.rotationPointY=8+1.15f*load+1.65f*strike+.54f*carry;
    torso.rotationPointZ=1.9f*load-3.1f*strike-1.6f*carry;
    torso.rotateAngleX=.04f-.06f*load+.18f*strike-.08f*carry;
    torso.rotateAngleY=.48f*load-.17f*strike-.68f*carry;
    torso.rotateAngleZ=.055f*load-.052f*strike;
    pole.setRotationPoint(1.6f*load-.74f*strike,-6+.6f*load+.92f*strike,-10+2.7f*load+1.6f*strike+.75f*carry);
    float arc=motion(9.3f,18.4f,24,40,t);
    pole.rotateAngleY=-.15f-1.42f*arc;
    pole.rotateAngleZ=.88f*(1-plant)+.11f*load-.025f*strike;
    pole.rotateAngleX=1.05f*plant+.55f*strike;
    hinge.rotateAngleX=-.10f*strike-.04f*carry;
    cape.rotateAngleZ-=.31f*carry;
   }else{
    torso.rotationPointX=-.65f*load+.66f*strike-.13f*carry;
    torso.rotationPointY=8+.56f*load+2.4f*strike+.61f*carry;
    torso.rotationPointZ=2.15f*load-5.0f*strike-1.0f*carry;
    torso.rotateAngleX=.04f-.12f*load+.28f*strike-.09f*carry;
    torso.rotateAngleY=-.12f*load+.105f*strike-.025f*carry;
    torso.rotateAngleZ=-.05f*load+.046f*strike;
    pole.setRotationPoint(-1.0f*load+.48f*strike,-6+.2f*load+2.3f*strike,-10+8.35f*load+1.8f*strike+2.04f*carry);
    float aim=motion(1.7f,10.5f,24.5f,40,t);
    pole.rotateAngleY=-.15f-1.42f*aim;
    pole.rotateAngleZ=.88f*(1-aim)+.055f*load;
    pole.rotateAngleX=.42f*aim-.22f*strike;
    hinge.rotateAngleX=.05f*load-.245f*strike+.045f*carry;
    cape.rotateAngleZ+=.13f*strike-.08f*carry;
   }
   head.rotateAngleX=-.87f*torso.rotateAngleX+.012f*pitch;
   head.rotateAngleY=-.78f*torso.rotateAngleY;
   cape.rotateAngleX+=.23f*strike-.12f*carry;
  }
  public void render(Entity e,float stride,float speed,float age,float yaw,float pitch,float scale){
   EntityRoyalHalberd m=(EntityRoyalHalberd)e;
   float step=stride*.565f;
   float pace=Math.min(1,Math.max(0,speed));
   float toe=(float)Math.sin(step)*pace, sway=(float)Math.cos(step)*pace;
   float bounce=(float)Math.cos(2*step)*pace;
   float t=m.clipTime(age-((Entity)m).ticksExisted);
   float alt=t;
   if(m.style()!=0)t=0;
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
   head.rotateAngleY=(1-ease(0,5,t)+ease(42,53,t))*.012f*yaw-torso.rotateAngleY*.76f;
   plume.rotateAngleX=.12f*idle-.18f*walk+.34f*lean;
   cape.rotateAngleX=.16f+.28f*speed+.06f*idle+.35f*lean;
   cape.rotateAngleZ=-.18f*swing+.076f*toe*march-.18f*sink;
   pole.rotateAngleZ=.88f+.035f*idle-.8f*guard-.13f*swing;
   pole.rotateAngleY=-.15f-.16f*guard-1.05f*swing;
   pole.rotationPointY=-6f+.17f*idle-1.3f*guard+2.6f*swing;
   pole.rotateAngleZ+=.04f*walk-.061f*sink;
   pole.rotationPointY+=.22f*walk+.26f*breath+.4f*sink;
   plume.rotateAngleZ=.085f*toe*march-.22f*guard+.32f*sink;
   torso.rotationPointX=0;
   pole.rotationPointZ=-10;
   pole.rotationPointX=0;
   hinge.rotateAngleX=0;
   pole.rotateAngleX=0;
   if(alt>0&&m.style()==2){
    boolean jab=m.style()==1;
    float wind=ease(0,12,alt)-ease(25,42,alt);
    float snap=ease(jab?14:12,20,alt)-ease(24,40,alt);
    float impact=ease(16,20,alt)-ease(21,27,alt);
    float weight=snap+.23f*impact;
    lean=weight;
    torso.rotationPointZ=back+1.35f*wind-(jab?6:3)*weight;
    torso.rotationPointY=8+.145f*idle-1.6f*wind+3.45f*weight;
    torso.rotateAngleX=.04f-.13f*wind+.39f*weight;
    torso.rotateAngleY=.12f*walk*(1-wind)+.18f*(wind-snap);
    torso.rotateAngleZ=.047f*toe*march-.055f*impact;
    head.rotateAngleX=-torso.rotateAngleX*.86f+.012f*pitch;
    head.rotateAngleY=.012f*yaw*(1-wind)-torso.rotateAngleY*.76f;
    pole.rotateAngleZ=(.88f+.035f*idle+.04f*walk)*(1-wind);
    pole.rotateAngleY=-.15f-1.42f*wind;
    pole.rotationPointY=-6+.17f*idle+.22f*walk+.26f*breath-(jab?2:8)*wind+(jab?1:8)*snap;
    pole.rotationPointZ=-10+(jab?4:1)*wind-(jab?6:0)*snap;
    hinge.rotateAngleX=jab?.08f*wind-.25f*snap:-1.22f*wind+(m.style()==0?1.27f:1.41f)*snap;
    if(!jab){
     // The cutting head is at LOCAL -X. With yaw -PI/2 it points
     // toward local -Z (forward), never rotating through the butt end.
     float load=ease(0,11,alt)-ease(12,20,alt);
     float chop=ease(12,20,alt)-ease(23,39,alt);
     torso.rotationPointZ=back+4.4f*load-3.1f*chop;
     torso.rotationPointY=8-.9f*load+3.1f*chop;
     torso.rotateAngleX=.04f-.25f*load+.22f*chop;
     torso.rotateAngleY=.11f*load;
     head.rotateAngleX=-torso.rotateAngleX*.86f+.012f*pitch;
     head.rotateAngleY=-torso.rotateAngleY*.76f;
     pole.rotationPointY=-6-10*load+3*chop;
     pole.rotationPointZ=-10+14*load-2*chop;
     pole.rotateAngleZ=(.88f+.035f*idle)*(1-wind);
     pole.rotateAngleY=-.15f-(float)(Math.PI/2-.15)*wind;
     hinge.rotateAngleX=-1.87f*load+.18f*chop;
    }
    if(m.style()==2){
     overhead(alt);
     // Keep the RC21 striking path frozen through the damage window. Add
     // asymmetric weight transfer in the wind-up and an easing recoil
     // after contact, returning gradually to the guard.
     float load=ease(4.5f,11.5f,alt)-ease(12.4f,15.55f,alt);
     float follow=ease(21.5f,24.5f,alt)-ease(26.5f,38f,alt);
     float settle=ease(26,31,alt)-ease(34,41.5f,alt);
     torso.rotationPointX=.58f*load-.79f*follow+.12f*settle;
     torso.rotationPointY-=.36f*load;
     torso.rotationPointY+=.28f*follow;
     torso.rotateAngleX-=.05f*load;
     torso.rotateAngleX+=.064f*follow-.038f*settle;
     torso.rotateAngleZ=.047f*load-.041f*follow;
     head.rotateAngleX=-torso.rotateAngleX*.85f+.034f*settle;
     cape.rotateAngleX+=.21f*follow-.17f*settle;
     cape.rotateAngleZ+=.17f*follow-.08f*settle;
    }
    cape.rotateAngleX+=.28f*snap;
    cape.rotateAngleZ=-.18f*weight;
    // Keep the approved swing and contact; settle the cloth and plume after
    // the cutting head has passed the target.
    float settle=motion(24,28,30,39,alt);
    cape.rotateAngleZ+=.12f*settle;
    plume.rotateAngleX-=.16f*settle;
   }else if(alt>0)weaponPass(m.style(),alt,pitch);
   for(int i=0;i<2;i++){
    int s=i==0?-1:1;
    if(m.style()==2 && alt>0)overheadFoot(i,s,alt);
    else if(alt>0)grounded(m.style(),i,s,alt);
    else{
     leg[i].rotationPointX=s*3.2f;
     leg[i].rotationPointY=8-1.55f*Math.max(0,toe*s)*march;
     leg[i].rotationPointZ=-s*.78f*lean;
     leg[i].rotateAngleX=.69f*walk*s+.12f*s*guard-.26f*s*lean;
     leg[i].rotateAngleZ=0;
    }
    pad[i].rotateAngleZ=-s*(.12f+.27f*guard+.14f*swing);
    leg[i].render(scale);
    arms(i,s,m.style()==2||alt>0,m.style()==2?alt:0);
   }
   hinge.setRotationPoint(pole.rotationPointX,pole.rotationPointY,pole.rotationPointZ);
   pole.setRotationPoint(0,0,0);
   torso.render(scale);
  }
 }
}
