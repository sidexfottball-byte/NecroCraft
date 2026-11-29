package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.util.math.MathHelper;

import java.util.Map;
import java.util.WeakHashMap;

/** Vanilla skin and silhouette with staggered steps, weight transfer and a short bite. */
final class FluidSpiderModel extends ModelBase {
    private final ModelRenderer head,thorax,abdomen;
    private final ModelRenderer[] legs=new ModelRenderer[8];
    private final Map<EntitySpider,State> states=new WeakHashMap<>();
    private final boolean cave;

    FluidSpiderModel(boolean cave) {
        this.cave=cave;
        head=part(32,4,-4,-4,-8,8,8,8);
        thorax=part(0,0,-3,-3,-3,6,6,6);
        abdomen=part(0,12,-5,-4,-6,10,8,12);
        for(int i=0;i<8;i++) legs[i]=part(18,0,i<4?0:-15,-1,-1,16,2,2);
    }
    private ModelRenderer part(int u,int v,int x,int y,int z,int w,int h,int depth) {
        ModelRenderer p=new ModelRenderer(this,u,v);
        p.addBox(x,y,z,w,h,depth);
        return p;
    }
    @Override public void render(Entity entity,float stride,float speed,float age,float yaw,float pitch,float scale) {
        setRotationAngles(stride,speed,age,yaw,pitch,scale,entity);
        thorax.render(scale);abdomen.render(scale);head.render(scale);
        for(ModelRenderer leg:legs) leg.render(scale);
    }
    @Override public void setRotationAngles(float stride,float speed,float age,float yaw,float pitch,float scale,Entity entity) {
        EntitySpider spider=(EntitySpider)entity;
        State s=states.computeIfAbsent(spider,e->new State(age));
        float dt=MathHelper.clamp(age-s.age,0,4);
        s.age=age;
        float climb=spider.isBesideClimbableBlock()?Math.min(1,(float)Math.abs(spider.posY-spider.prevPosY)*9):0;
        s.climb=SpiderMotion.follow(s.climb,climb,dt,.39F);
        s.air=SpiderMotion.follow(s.air,spider.onGround || spider.isBesideClimbableBlock() || spider.ticksExisted==0?0:1,dt,.45F);
        s.walk=SpiderMotion.follow(s.walk,MathHelper.clamp(speed,0,1),dt,.72F);
        s.wallStride+=dt*(cave?1.08:.87);
        float walk=s.walk*(1-s.air*.84F),wall=s.climb*(1-s.air);
        float gait=stride*(cave?1.58F:1.41F);
        float bite=0;
        if(swingProgress>0 && swingProgress<1) bite=(float)(SpiderMotion.ease(swingProgress/.25)*(1-SpiderMotion.ease((swingProgress-.25)/.75)));
        float breath=MathHelper.sin(age*(cave?.19F:.13F)+spider.getEntityId()*.47F);
        float sway=MathHelper.sin(gait)*walk+MathHelper.sin(s.wallStride)*wall*.5F;
        float bob=(.5F-.5F*MathHelper.cos(gait*2))*walk;
        float y=15+.22F*breath-.46F*bob-.44F*s.air+.25F*bite;
        thorax.setRotationPoint(0,y,0);
        thorax.rotateAngleX=.13F*wall-.09F*s.air;
        thorax.rotateAngleZ=.047F*sway;
        head.setRotationPoint(.22F*sway,y-.22F*bite,-3-1.15F*bite);
        head.rotateAngleY=MathHelper.clamp(yaw*.017453292F,-.76F,.76F);
        head.rotateAngleX=MathHelper.clamp(pitch*.017453292F,-.61F,.61F)-.18F*wall+.33F*bite;
        head.rotateAngleZ=.032F*sway;
        abdomen.setRotationPoint(-.27F*sway,y-.12F,9);
        abdomen.rotateAngleX=.041F*breath-.10F*wall+.13F*s.air-.075F*bite;
        abdomen.rotateAngleZ=-.060F*sway;
        for(int i=0;i<8;i++) {
            int side=i<4?1:-1,k=i%4;
            double offset=k*.31+((k+(i>=4?1:0))%2)*Math.PI;
            double foot=SpiderMotion.cycle(gait+offset),vertical=SpiderMotion.cycle(s.wallStride+offset);
            float blend=Math.min(1,wall);
            float sweep=(float)(SpiderMotion.sweep(foot,.59)*walk*(1-blend)+SpiderMotion.sweep(vertical,.59)*wall);
            float lift=(float)(SpiderMotion.lift(foot,.59)*walk*(1-blend)+SpiderMotion.lift(vertical,.59)*wall);
            legs[i].setRotationPoint(side*4,y,2-k*1.34F);
            legs[i].rotateAngleY=side*((1.5F-k)*.53F+sweep*.31F+(k==0?.25F*bite:0));
            legs[i].rotateAngleZ=side*(.49F+(k==0||k==3?.23F:0)-.38F*lift-.30F*s.air-(k==0?.20F*bite:0));
            legs[i].rotateAngleX=(k<2?-.11F:.08F)*wall;
        }
    }
    private static final class State {
        float age,walk,climb,air,wallStride;
        State(float age) {this.age=age;}
    }
}
