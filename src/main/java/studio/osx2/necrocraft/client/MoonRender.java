package studio.osx2.necrocraft.client;
import studio.osx2.necrocraft.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import static net.minecraft.client.renderer.GlStateManager.*;
import org.lwjgl.opengl.GL11;

public final class MoonRender<T extends EntityMoonWolf> extends RenderLiving<T>{
 private final ResourceLocation skin;
 public static void register(){
  RenderingRegistry.registerEntityRenderingHandler(EntityTrailFang.class,r->new MoonRender<EntityTrailFang>(r,0,"trail_fang"));
  RenderingRegistry.registerEntityRenderingHandler(EntityBellMane.class,r->new MoonRender<EntityBellMane>(r,1,"bell_mane"));
  RenderingRegistry.registerEntityRenderingHandler(EntityHollowMoon.class,r->new MoonRender<EntityHollowMoon>(r,2,"hollow_moon"));
 }
 public MoonRender(RenderManager rm,int k,String id){super(rm,new Rig(k),k==2?1.32f:.56f);skin=new ResourceLocation("necrocraft","textures/entity/"+id+".png");}
 protected ResourceLocation getEntityTexture(T m){return skin;}
 protected void preRenderCallback(T m,float pt){if(m.kind()==2)scale(1.86f,1.86f,1.86f);}
 protected void applyRotations(T m,float a,float yaw,float pt){super.applyRotations(m,a,m.visualYaw(pt),pt);}
 static double ease(double a,double b,double t){double f=Math.min(1,Math.max(0,(t-a)/(b-a)));return f*f*(3-2*f);}
 static void v(BufferBuilder b,double x,double y,double z,int rgb,double f){
  b.pos(x,y,z).color((rgb>>16)&255,(rgb>>8)&255,rgb&255,(int)(Math.min(1,Math.max(0,f))*255)).endVertex();
 }
 static void print(BufferBuilder b,double x,double z,double r,int c,double q){
  for(int j=-1;j<3;j++){
   double a=(j-1)*.84,xx=x+(j<0?0:Math.sin(a)*r*.9),zz=z+(j<0?0:Math.cos(a)*r*.95),s=r*(j<0?.66:.29);
   v(b,xx-s,.061,zz,c,q);v(b,xx,.061,zz+s,c,q);v(b,xx+s,.061,zz,c,q);v(b,xx,.061,zz-s,c,q);
  }
 }
 static void pawFX(BufferBuilder b,int k,double t,double reach){
  if(k==0){
   double alpha=ease(4,6,t)*(1-ease(6,10,t));
   double u=ease(3,7,t);
   for(int j=-1;j<=1;j++){
    double x=-.36+.58*u+j*.113,y=1.12-.69*u;
    v(b,x-.023,y,reach,0xe3fff9,alpha);v(b,x+.023,y,reach,0x74ffcb,alpha);
    v(b,x-.38,y+.51,reach-.44,0x12cb90,0);v(b,x-.46,y+.51,reach-.44,0x12cb90,.17*alpha);
   }
  }else if(k==1){
   double q=ease(6,9,t)*(1-ease(10,16,t));
   for(int i=0;i<8;i++){
    double a=(i-3.5)*.24,r=.85+ease(6,11,t)*(reach-.85);
    double h=.67+.09*Math.sin(i*2);
    v(b,r*Math.sin(a-.094),h,r*Math.cos(a-.094),0xfd7e28,.38*q);
    v(b,r*Math.sin(a),h+.21*q,r*Math.cos(a),0xffbd36,q);
    v(b,r*Math.sin(a+.094),h,r*Math.cos(a+.094),0xffcf61,.38*q);
    v(b,r*Math.sin(a),h-.21*q,r*Math.cos(a),0xffeb89,q);
   }
  }else{
   double u=ease(10,19,t),q=ease(10,15,t)*(1-ease(17,24,t));
   for(int i=0;i<30;i++){
    double a=1.28-2.56*u*i/30,c=1.28-2.56*u*(i+1)/30;
    double h=1.04+.48*Math.sin(a),f=q*(.36+.64*i/30);
    v(b,reach*Math.sin(a),h,reach*Math.cos(a),0xefdbff,f);
    v(b,reach*Math.sin(c),1.04+.48*Math.sin(c),reach*Math.cos(c),0xddaaff,f);
    v(b,(reach-.57)*Math.sin(c),h-.2,(reach-.57)*Math.cos(c),0x7d37e5,0);
    v(b,(reach-.57)*Math.sin(a),h-.2,(reach-.57)*Math.cos(a),0x7d37e5,.1*f);
   }
  }
 }
 public void doRender(T m,double x,double y,double z,float yaw,float pt){
  super.doRender(m,x,y,z,yaw,pt);
  if(((net.minecraft.entity.EntityLivingBase)m).deathTime>0||renderOutlines||m.visualAge(pt)==0)return;
  Entity e=m;double t=m.visualAge(pt);
  GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
  pushMatrix();try{
   translate(x,y,z);
   GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_CULL_FACE);
   GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(770,771);GL11.glDepthMask(false);
   Tessellator tes=Tessellator.getInstance(); BufferBuilder b=tes.getBuffer();
   b.begin(7,DefaultVertexFormats.POSITION_COLOR);
   if(t>130){
    rotate(-m.facing(),0,1,0);
    pawFX(b,m.kind(),t-130,m.pawReach());
   }else if(m.kind()==0&&t<37){
    for(int i=0;i<3;i++){
     double dx=m.trailX(i)-e.lastTickPosX-(e.posX-e.lastTickPosX)*pt,dz=m.trailZ(i)-e.lastTickPosZ-(e.posZ-e.lastTickPosZ)*pt;
     if(Math.hypot(dx,dz)>26)continue;
     double q=ease(i*3,i*3+4,t)*(1-ease(26,37,t));
     print(b,dx,dz,.39+.06*Math.sin(t*.4+i),0x64ffcf,q);
     for(int j=-1;j<=1;j+=2){
      double xx=dx+j*.41;
      v(b,xx-.045,.06,dz,0x55ffe1,q);v(b,xx+.045,.06,dz,0x55ffe1,q);
      v(b,xx+.09,.72*q,dz,0x85eaff,0);v(b,xx,.72*q,dz,0x85eaff,0);
     }
    }
   }
   if(m.kind()==1&&t<50){
    double radius=t<23?1.85:.8+(t-23)*.38;
    double q=ease(0,6,t)*(1-ease(47,50,t));
    for(int i=0;i<80;i++){
     double a=i*Math.PI/40,c=a+.075;
     double h=t<23?.16+.74*ease(3,22,t)*(.5+.5*Math.sin(6*a+t*.33)):.33;
     int col=t<23?0xff963a:0xffdd65;
     v(b,radius*Math.sin(a),.04,radius*Math.cos(a),col,.92*q);
     v(b,radius*Math.sin(c),.04,radius*Math.cos(c),col,.92*q);
     v(b,radius*Math.sin(c),h,radius*Math.cos(c),col,.11*q);
     v(b,radius*Math.sin(a),h,radius*Math.cos(a),col,.38*q);
     v(b,radius*Math.sin(a),.07,radius*Math.cos(a),col,.93*q);
     v(b,radius*Math.sin(c),.07,radius*Math.cos(c),col,.93*q);
     v(b,(radius-.18)*Math.sin(c),.07,(radius-.18)*Math.cos(c),col,.36*q);
     v(b,(radius-.18)*Math.sin(a),.07,(radius-.18)*Math.cos(a),col,.36*q);
    }
   }
   if(m.kind()==2&&t<130){
    rotate(-m.facing(),0,1,0);
    if(t<29){
     for(int i=1;i<=9;i++)print(b,i%2==0?-.29:.29,i*1.89,.47,0xd990ff,ease(i*1.5,i*1.5+3,t)*(1-ease(25,29,t)));
    }else if(t>=80){
     double q=ease(79,86,t)*(1-ease(108,120,t));
     for(int i=0;i<18;i++){
      double a=i*Math.PI/9,r=1.42+.32*q,h=.42+.31*Math.cos(t*.17+i);
      v(b,r*Math.sin(a),h+.17*q,r*Math.cos(a),0xf3dbff,q);
      v(b,r*Math.sin(a-.084),h,r*Math.cos(a-.084),0xd276ff,.88*q);
      v(b,r*Math.sin(a),h-.17*q,r*Math.cos(a),0x9828ff,.6*q);
      v(b,r*Math.sin(a+.084),h,r*Math.cos(a+.084),0xd276ff,.88*q);
     }
    }
   }
   tes.draw();
   if(m.kind()==2&&t<29){
    double q=ease(1,8,t)*(1-ease(22,29,t));
    GL11.glEnable(GL11.GL_TEXTURE_2D);
    bindTexture(skin);
    for(int side=-1;side<=1;side+=2){
     pushMatrix();
     try{
      translate(side*(2.45+.84*q),2.79,0);scale(1.86f,-1.86f,-1.86f);
      GL11.glColor4f(.27f,.10f,.45f,(float)(.43*q));
      mainModel.render(e,0,0,e.ticksExisted+pt,0,0,.0625f);
     }finally{popMatrix();}
    }
   }
  }finally{popMatrix();GL11.glPopAttrib();}
 }
 static final class Rig extends ModelBase{
  int k;ModelRenderer body,head,jaw,tail,tip,ruff;ModelRenderer[] legs=new ModelRenderer[4],paws=new ModelRenderer[4],ears=new ModelRenderer[2];
  ModelRenderer node(ModelRenderer p,float x,float y,float z){ModelRenderer b=new ModelRenderer(this);b.setRotationPoint(x,y,z);if(p!=null)p.addChild(b);return b;}
  void box(ModelRenderer m,int c,double x,double y,double z,int w,int h,int d){m.setTextureOffset(c%2*64,c/2*32).addBox((float)x,(float)y,(float)z,w,h,d);}
  ModelRenderer[] mane=new ModelRenderer[14];
  Rig(int type){
   k=type;textureWidth=128;textureHeight=128;
   body=node(null,14,0,0);head=node(body,0,-1,-7);jaw=node(head,0,1,-3);tail=node(body,0,-1,7);tip=node(tail,0,0,6);ruff=node(body,0,-2,-5);
   box(body,0,-4,-4,-7,8,8,10);box(body,6,-3.5,-3.6,2.7,7,7,6);
   box(body,1,-3,-4.75,-6,6,2,12);
   box(head,0,-4,-4,-4,8,7,6);box(head,2,-3.5,-3.6,-5,7,5,2);
   box(head,3,-2.5,-1.2,-8,5,2,4);box(head,4,-2,-1.55,-8.4,4,1,1);
   box(jaw,4,-2,.1,-4.6,4,1,5);
   box(head,2,-1,-4.1,-5.35,2,4,1);
   box(tail,0,-1.5,-1.5,-.4,3,3,7);box(tip,1,-2,-2,0,4,4,5);box(tip,3,-1,-1,5,2,2,2);
   for(int i=0;i<2;i++){
    int s=i==0?-1:1;
    ears[i]=node(head,s*2.7f,-3.6f,0);box(ears[i],0,-1,-3,-1,2,4,2);box(ears[i],1,-.5,-4,-.5,1,2,1);
    box(head,4,2.23*s-1.5,-2.3,-5.18,3,2,1);box(head,5,2.3*s-1,-1.94,-5.27,2,1,1);
    box(head,2,s*1.82-.5,.7,-7.3,1,2,1);box(head,3,s*3.58-.5,-.63,-4.32,1,3,2);
    for(int n=0;n<3;n++)box(ruff,n==0?1:6,s*(4.4-.25*n)-1.5,-2.9+n*.82,n*2-2,3,5,3);
   }
   if(k==1){
    box(body,3,-2,-8,-6,4,5,6);
    box(body,2,-1.5,-9,-5,3,2,4);
    for(int i=0;i<10;i++){
     double a=(i-4.5)*.49;
     ModelRenderer h=mane[i]=node(ruff,(float)(4.8*Math.sin(a)),(float)(-4.8*Math.cos(a)),.3f);
     h.rotateAngleZ=(float)a;
     box(h,3,-1.4,-5.7,-1.3,3,7,3);box(h,2,-1.9,-6,-2,4,1,4);
     box(h,4,-1.4,-6.2,-1.45,3,1,3);box(h,5,-.5,-6.9,-.6,1,2,1);
     box(h,7,-1,-3.3,-1.68,2,1,1);
    }
    for(int i=0;i<2;i++){
     int side=i*2-1;
     box(head,3,side*3.1-1,-6,-3.4,2,4,2);
     box(head,2,side*3.1-.5,-7,-3.1,1,2,1);
     box(head,7,side*3.35-1,1,-2,2,6,2);
    }
    box(tip,3,-2.5,-2.5,2,5,5,4);box(tip,2,-3,-3,5,6,6,1);
   }
   if(k==2){
    for(int i=0;i<14;i++){
     double a=(i-6.5)*.358;
     ModelRenderer h=mane[i]=node(ruff,(float)(9.2*Math.sin(a)),(float)(-7.5-9.2*Math.cos(a)),1);
     h.rotateAngleZ=(float)a;
     box(h,4,-1.7,-1,-1,3,2,2);box(h,2,-1.8,-1.24,-1.3,3,1,2);
     box(h,5,-.6,-1.38,-1.43,1,1,1);
    }
    for(int i=-1;i<=1;i+=2){
     box(head,1,i*3.9-1,-2,-4,2,6,3);box(head,0,i*4.2-.5,1.5,-3.8,1,4,2);
     box(head,4,i*1.82-.5,.8,-7.51,1,4,1);
     for(int n=0;n<5;n++){
      box(ruff,n%2,i*(4.1+n*.33)-1.5,-5.5+n*.52,-1+n*2.35,3,6,4);
      box(ruff,6,i*(4.5+n*.33)-1,-6+n*.51,.6+n*2.35,2,2,4);
     }
     box(body,7,i*4.05-1.5,-4.2,3.8,3,4,5);
    }
   }
   for(int i=0;i<4;i++){
    int s=i%2==0?-1:1;legs[i]=node(null,s*3.3f,14,i<2?-5:5);
    paws[i]=node(legs[i],0,5,i<2?.5f:-.5f);
    if(k==1){box(legs[i],7,-1.65,-4.3,-1.91,3,5,4);box(paws[i],2,-1.5,1,-1.5,3,1,3);}
    if(k==2){box(legs[i],6,-2,-2.3,-2.1,4,6,5);box(paws[i],2,-1.5,1,-1.5,3,1,3);}
    box(legs[i],0,-1.5,-1,-2,3,7,4);box(legs[i],1,-1.65,-1.1,-2.25,3,3,4);
    box(paws[i],6,-1,0,-1,2,4,2);box(paws[i],4,-1.5,3,-2.5,3,2,4);
    for(int j=0;j<2;j++)box(paws[i],3,-1.25+j*1.5,4,-3,1,1,1);
   }
  }
  private float brace(float t){
   if(k==1)return (float)(ease(0,16,t)-ease(23,32,t));
   if(k==2)return (float)(ease(0,21,t)-ease(25,31,t));
   return (float)(ease(0,12,t)-ease(14,18,t));
  }
  private float run(float t){
   if(k==1)return 0;
   if(k==2)return (float)(ease(27,31,t)-ease(53,60,t));
   return (float)(ease(14,18,t)-ease(34,40,t));
  }
  private float rest(float t){
   if(k==1)return (float)(ease(49,52,t)-ease(54,64,t));
   if(k==2)return (float)(ease(55,61,t)-ease(69,79,t)+ease(79,84,t)-ease(110,120,t));
   return (float)(ease(35,40,t)-ease(44,55,t));
  }
  public void render(Entity e,float stride,float speed,float age,float yaw,float pitch,float scale){
   EntityMoonWolf m=(EntityMoonWolf)e;
   float pt=Math.max(0,Math.min(1,age-e.ticksExisted));
   float t=m.visualAge(pt);
   float u=t>130?t-130:0;if(u>0)t=0;
   float brace=brace(t),run=run(t),rest=rest(t);
   float mix=m.transitionWeight(pt);
   if(mix>0){
    float from=m.transitionFrom();
    mix=mix*mix*(3-2*mix);
    brace+=mix*(brace(from)-brace);
    run+=mix*(run(from)-run);
    rest+=mix*(rest(from)-rest);
   }
   float beat=stride*.68f,wind=(float)Math.sin(age*.15),pace=Math.min(1,speed+.45f*run);
   body.setRotationPoint(0,14+.21f*wind+1.6f*brace+1.08f*rest+.43f*pace*(float)Math.cos(beat*2),0);
   body.rotateAngleX=.08f*brace+.24f*rest-.075f*run;
   head.rotateAngleX=pitch*.012f+.08f*wind+.22f*rest;
   head.rotateAngleY=.014f*m.visualLook(pt); jaw.rotateAngleX=.08f+.39f*run+.06f*wind;
   tail.rotateAngleX=-.45f+.21f*wind+.5f*run;tail.rotateAngleY=.38f*(float)Math.sin(age*.18);tip.rotateAngleY=.27f*(float)Math.sin(age*.18-.73);
   for(int i=0;i<2;i++)ears[i].rotateAngleZ=(i==0?-1:1)*(.25f+.08f*wind+.6f*brace);
   float pull=(float)(k==0?ease(1,4,u)-ease(4,6,u):k==1?ease(1,6,u)-ease(6,10,u):ease(1,11,u)-ease(11,16,u));
   float lash=(float)(k==0?ease(4,6,u)-ease(7,14,u):k==1?ease(6,10,u)-ease(11,21,u):ease(11,16,u)-ease(18,30,u));
   float recoil=(float)(k==2?ease(16,21,u)-ease(21,31,u):0);
   body.rotateAngleY=k==0?.21f*pull-.25f*lash:k==1?-.36f*pull+.49f*lash:.51f*pull-.68f*lash+.2f*recoil;
   body.rotateAngleZ=k==0?.1f*pull-.14f*lash:k==1?-.2f*pull+.16f*lash:.21f*pull-.26f*lash+.09f*recoil;
   body.rotateAngleX+=-.17f*pull+.19f*lash-.08f*recoil;
   body.rotationPointZ=-1.5f*lash+.73f*recoil;
   head.rotateAngleY-=body.rotateAngleY*.81f;
   jaw.rotateAngleX+=.22f*lash;
   for(int i=0;i<4;i++){
    float s=i==0||i==3?1:-1,lift=Math.max(0,(float)Math.sin(beat)*s)*pace;
    legs[i].rotateAngleX=s*.74f*pace*(float)Math.cos(beat)+(i<2?-.46f:.46f)*(brace+rest);
    paws[i].rotateAngleX=-.42f*legs[i].rotateAngleX+.38f*lift;
    legs[i].rotationPointY=14-1.27f*lift;
    legs[i].rotationPointZ=i<2?-5:5;
    legs[i].rotateAngleY=legs[i].rotateAngleZ=paws[i].rotateAngleZ=0;
    if(i==(k==1?1:0)){
     legs[i].rotateAngleX-=k==0?1.06f*pull+1.54f*lash:k==1?.81f*pull+1.29f*lash:1.54f*pull+1.42f*lash-.07f*recoil;
     legs[i].rotateAngleY=k==0?.43f*pull-.34f*lash:k==1?.62f*pull-.72f*lash:.85f*pull-.87f*lash;
     legs[i].rotateAngleZ=k==0?.37f*pull:k==1?-.43f*pull:.64f*pull-.31f*lash;
     paws[i].rotateAngleX+=.65f*pull-.15f*lash;
     paws[i].rotateAngleZ=.27f*lash;
     legs[i].rotationPointY-=k==2?3.1f*pull+1.1f*lash:1.85f*pull+.71f*lash;
     legs[i].rotationPointZ-=2.2f*lash;
    }else if(i<2)legs[i].rotateAngleX-=.16f*lash;
    legs[i].render(scale);
   }
   if(k==1){
    body.rotationPointY-=3.4f+2.6f*brace;
    for(int i=0;i<10;i++)mane[i].rotateAngleX=.22f*lash+.07f*wind+.46f*brace+.09f*(float)Math.sin(age*.23+i);
    head.rotateAngleX-=.86f*brace;jaw.rotateAngleX+=.68f*brace;
   }
   if(k==2){
    float broken=(float)(ease(79,84,t)-ease(110,120,t));
    for(int i=0;i<14;i++){
     double a=(i-6.5)*.358;ModelRenderer h=mane[i];
     h.rotationPointX=(float)(Math.sin(a)*(9.2+3.4*broken));
     h.rotationPointY=(float)(-7.5-9.2*Math.cos(a)+wind*.48+broken*(4+Math.sin(age*.19+i)));
     h.rotateAngleZ=(float)a+broken*(float)Math.sin(i*18+age*.24);
    }
    body.rotationPointY+=1.67f*broken;
   }
   body.render(scale);
  }
 }
}
