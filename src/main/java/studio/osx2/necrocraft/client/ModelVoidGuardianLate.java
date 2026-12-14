package studio.osx2.necrocraft.client;

import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import studio.osx2.necrocraft.EntityVoidGuardian;

/** Jointed silk moth-spider (3) and two-headed echo spider (4). All motion is local
 * to the renderer; a shared model never shares a transition between two mobs. */
public final class ModelVoidGuardianLate extends ModelBase {
    private static final float PI = (float)Math.PI;
    private static final class Blend {
        float age, wind, cast, expose;
        boolean started;
        void sample(float now,int pose){
            float delta=now-age;
            float amount=!started||delta<0||delta>10 ? 1f : 1f-(float)Math.exp(-.36f*delta);
            started=true;
            age=now;
            wind+=((pose==1?1f:0f)-wind)*amount;
            cast+=((pose==2?1f:0f)-cast)*amount;
            expose+=((pose==3?1f:0f)-expose)*amount;
        }
    }
    private final WeakHashMap<Entity,Blend> motion=new WeakHashMap<>();
    private final boolean moth;
    private final ModelRenderer body,heart;
    private final ModelRenderer[] hip=new ModelRenderer[8], shin=new ModelRenderer[8],
        arm=new ModelRenderer[8],petal=new ModelRenderer[8],head=new ModelRenderer[2],
        half=new ModelRenderer[2],mandible=new ModelRenderer[4],sail=new ModelRenderer[2];
    private ModelRenderer bulb;
    private ModelRenderer pivot(ModelRenderer parent,float x,float y,float z){
        ModelRenderer child=new ModelRenderer(this,0,0);
        child.setRotationPoint(x,y,z);
        if(parent!=null)parent.addChild(child);
        return child;
    }
    private static void box(ModelRenderer m,int tile,float x,float y,float z,int w,int h,int d){
        m.setTextureOffset((tile%4)*64,(tile/4)*32).addBox(x,y,z,w,h,d,.012f*(m.cubeList.size()+1));
    }
    public ModelVoidGuardianLate(int variant){
        textureWidth=textureHeight=256;
        moth=variant==3;
        body=pivot(null,0,moth?14:16,0);
        heart=pivot(body,0,moth?-8:-1,moth?4:0);
        if(moth){
            box(body,0,-5,-3,-6,10,7,10);
            face(body,0,-6);
            bulb=pivot(body,0,-1,5);
            box(bulb,12,-6,-4,-5,12,8,11);
            box(bulb,13,-4,-5,-4,8,3,8);
            box(heart,14,-2.5f,-2.5f,-2.5f,5,5,5);
            for(int i=0;i<8;i++){
                ModelRenderer spokes=pivot(bulb,0,-4,0);
                spokes.rotateAngleY=i*PI/4;
                ModelRenderer leaf=petal[i]=pivot(spokes,0,0,-3.6f);
                box(leaf,15,-2,-6,-1,4,6,2);
                box(leaf,16,-2.5f,-9,-1,5,3,2);
                box(leaf,17,-1.5f,-11,-1,3,2,2);
                box(leaf,18,-.5f,-13,-.5f,1,2,1);
                box(leaf,19,-.5f,-8,-1.7f,1,7,1);
            }
            for(int i=0;i<2;i++){
                int s=i==0?-1:1;
                ModelRenderer wing=sail[i]=pivot(body,s*4,0,2);
                box(wing,20,s<0?-6:0,0,-2,6,1,7);
                box(wing,21,s<0?-10:6,0,-1,4,1,5);
                box(wing,30,s<0?-10:9,-.6f,0,1,1,4);
            }
        }else{
            box(heart,25,-2.5f,-3,-2.5f,5,6,5);
            for(int i=0;i<2;i++){
                ModelRenderer shell=half[i]=pivot(body,0,0,0);
                shell.rotateAngleY=i*PI;
                box(shell,22,-5,-3,-8.2f,10,7,8);
                box(shell,23,-6,-5,-6,12,3,5);
                box(shell,24,-4,-6,-6.5f,8,3,4);
                box(shell,31,-3,-3,-2.1f,6,2,2);
                for(int s:new int[]{-1,1}){
                    ModelRenderer horn=pivot(shell,4.7f*s,-3,-4);
                    horn.rotateAngleZ=s*.55f;
                    horn.rotateAngleX=.4f;
                    box(horn,28,-1,-5,-1,2,5,2);
                    box(horn,26,-.5f,-6,-.5f,1,5,1);
                }
                face(shell,i,-8);
            }
        }
        for(int i=0;i<8;i++){
            int side=(i&1)==0?-1:1;
            int pair=i/2;
            ModelRenderer joint=hip[i]=pivot(body,4.5f*side,0,(pair-1.5f)*3.2f);
            ModelRenderer femur=arm[i]=pivot(joint,0,0,0);
            box(femur,7,side<0?-8:0,-1,-1,8,2,2);
            ModelRenderer knee=shin[i]=pivot(femur,8*side,0,0);
            box(knee,6,-1.5f,-1.5f,-1.5f,3,3,3);
            int length=moth?13:9;
            box(knee,moth?8:9,-1,1,-1,2,length,2);
            box(knee,10,-.5f,length+1,-.5f,1,4,1);
            if(pair==0||pair==3){
                box(knee,11,-1.5f,2,-2,3,2,4);
                ModelRenderer crest=pivot(knee,0,-1,0);
                crest.rotateAngleZ=.48f*side;
                box(crest,29,-1,-3,-1,2,3,2);
            }
        }
    }
    private void face(ModelRenderer parent,int index,int z){
        ModelRenderer skull=head[index]=pivot(parent,0,-.4f,z);
        box(skull,1,-4,-2.5f,-6,8,5,7);
        for(int i=0;i<2;i++){
            int s=i==0?-1:1;
            box(skull,2,s<0?-3.5f:.5f,-1.1f,-6.55f,3,2,1);
            box(skull,3,s*2-.5f,-2.3f,-6.32f,1,1,1);
            box(skull,3,s*4-.5f,-1,-5,1,1,1);
            ModelRenderer fang=mandible[index*2+i]=pivot(skull,s*2,1,-5);
            box(fang,4,-1,0,-1.5f,2,3,2);
            box(fang,5,-.5f,3,-1.3f,1,3,1);
        }
    }
    private static float wave(float phase){return (float)Math.sin(phase);}
    @Override public void setRotationAngles(float step,float speed,float age,float yaw,float pitch,float scale,Entity e){
        int pose=e instanceof EntityVoidGuardian?((EntityVoidGuardian)e).getPose():0;
        Blend blend=motion.computeIfAbsent(e,key->new Blend());
        blend.sample(age,pose);
        float prep=blend.wind,active=blend.cast,open=blend.expose;
        float t=age+e.getEntityId()%213;
        float move=Math.max(0,Math.min(1,speed*1.7f)),breath=wave(t*.14f);
        body.rotationPointY=(moth?14:16)+.34f*breath+1.4f*prep-.85f*active+1.1f*open
                +move*.36f*wave(step*1.56f);
        body.rotateAngleX=.022f*breath+.055f*prep-.083f*active+.022f*open*wave(t*.57f);
        body.rotateAngleZ=.018f*wave(t*.16f)+move*.047f*wave(step*.78f);
        for(int i=0;i<8;i++){
            int side=(i&1)==0?-1:1, pair=i/2;
            float phase=(step*.78f)+(((pair+i)&1)==0?0:PI)+pair*.19f;
            float swing=move*wave(phase);
            hip[i].rotateAngleY=side*((1.5f-pair)*.62f+swing*.32f+.065f*wave(t*.12f+pair));
            float bend=(moth?.52f:.43f)+prep*.12f+.07f*wave(t*.21f+pair)+.09f*open;
            arm[i].rotateAngleZ=-side*bend;
            float lift=Math.max(0,wave(phase+PI/2))*move*2.7f;
            // Keep each foot near the floor while the thorax rises and the near hip rolls.
            float y=24-body.rotationPointY+8*wave(bend)-lift
                    -side*body.rotateAngleZ*14+hip[i].rotationPointZ*body.rotateAngleX;
            float angle=(float)Math.acos(Math.max(.12f,Math.min(.995f,y/(moth?18:14))));
            shin[i].rotateAngleZ=side*(bend-angle);
            shin[i].rotateAngleX=swing*.14f;
        }
        for(int j=0;j<(moth?1:2);j++){
            head[j].rotateAngleX=.012f*Math.max(-25,Math.min(25,pitch))+.05f*breath+.16f*prep-.1f*active;
            head[j].rotateAngleY=.07f*wave(t*.11f+j*PI);
            for(int i=0;i<2;i++){
                ModelRenderer fang=mandible[j*2+i];
                fang.rotateAngleZ=(i==0?1:-1)*(.18f+.13f*wave(.35f*t+i)+.31f*active-.2f*open);
                fang.rotateAngleX=-.34f+.09f*breath-.28f*prep;
            }
        }
        heart.rotateAngleY=t*.062f;
        heart.rotateAngleZ=.7854f+wave(t*.23f)*.13f;
        if(moth){
            float spread=.28f+.24f*prep+.53f*active+1.03f*open;
            bulb.rotateAngleX=-.05f+.065f*breath-.17f*prep+.14f*active;
            heart.rotationPointY=-8.5f-1.6f*spread+.47f*wave(t*.27f);
            for(int i=0;i<8;i++){
                petal[i].rotateAngleX=spread+.1f*(i%2)+.09f*wave(t*.21f+i*.79f)
                        +active*.14f*wave(t*.42f+i*PI*.5f);
            }
            for(int i=0;i<2;i++){
                int s=i==0?-1:1;
                sail[i].rotateAngleZ=s*(-.29f-.26f*prep-.36f*open+.12f*wave(t*.21f)+.28f*active*wave(t*.68f));
                sail[i].rotateAngleY=-s*(.23f+.14f*breath-.13f*active);
            }
        }else{
            float gap=.26f+.6f*prep+1.27f*active+5.25f*open;
            heart.rotationPointY=-.6f-open*2.9f+.39f*breath;
            for(int j=0;j<2;j++){
                int sign=j==0?-1:1;
                half[j].rotationPointZ=sign*gap;
                half[j].rotationPointY=.27f*wave(.25f*t+PI*j)-.9f*active;
                half[j].rotateAngleX=sign*(.09f*prep-.13f*open);
                half[j].rotateAngleY=j*PI+.08f*active*wave(.35f*t)+.18f*open;
            }
        }
    }

    @Override public void render(Entity e,float step,float speed,float age,float yaw,float pitch,float scale){
        setRotationAngles(step,speed,age,yaw,pitch,scale,e);
        body.render(scale);
    }
}

