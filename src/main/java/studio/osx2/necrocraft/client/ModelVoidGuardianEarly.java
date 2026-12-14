package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import studio.osx2.necrocraft.EntityVoidGuardian;

/** Local axes are in sixteenths of a block; front is -Z. Shared model, per-mob pose blending. */
public final class ModelVoidGuardianEarly extends ModelBase {
    private static final int CARAPACE=0, SPECIAL=1, UNDER=2, EDGE=3,
        LIGHT=4, BLACK=5, IRIS=6, GLINT=7, GOLD=8, BONE=9;
    private final int kind;
    private final ModelRenderer body, head, back;
    private final ModelRenderer[] leg=new ModelRenderer[8], shin=new ModelRenderer[8],
        foot=new ModelRenderer[8], fork=new ModelRenderer[2], mask=new ModelRenderer[4];
    private ModelRenderer tongue;
    private static final class Blend {
        int pose=-1;
        float start;
        final float[] from=new float[4], weight=new float[4];
        void update(int next,float time) {
            if (next!=pose || time<start) {
                if (pose<0) weight[next]=1;
                System.arraycopy(weight,0,from,0,4);
                pose=next; start=time;
            }
            float t=Math.min(1,(time-start)/(pose==2 ? 3f : 5f));
            float a=t*t*(3-2*t);
            for (int i=0;i<4;i++) weight[i]=from[i]*(1-a)+(i==pose?a:0);
        }
    }
    private final Map<Entity,Blend> blends=new WeakHashMap<>();

    private ModelRenderer joint(ModelRenderer parent,float x,float y,float z) {
        ModelRenderer m=new ModelRenderer(this,0,0);
        m.setRotationPoint(x,y,z);
        if (parent!=null) parent.addChild(m);
        return m;
    }

    private void box(ModelRenderer m,int mat,float x,float y,float z,int w,int h,int d) {
        int u=mat<4?0:64, v=mat<4?32*mat:20*(mat-4);
        m.setTextureOffset(u,v).addBox(x,y,z,w,h,d,.012f*(m.cubeList.size()+1));
    }
    private void center(ModelRenderer m,int mat,float x,float y,float z,int w,int h,int d) {
        box(m,mat,x-w*.5f,y-h*.5f,z-d*.5f,w,h,d);
    }
    public ModelVoidGuardianEarly(int variant) {
        kind=variant;
        textureWidth=textureHeight=128;
        body=joint(null,0,0,0);
        head=joint(body,0,0,kind==2?-6:-5);
        back=joint(body,0,0,kind==2?6:5);
        center(body,UNDER,0,0,0,8,5,11);
        center(body,CARAPACE,0,-1.5f,-1,10,4,8);
        for (int i=0;i<8;i++) makeLeg(i);
        if (kind==2) {
            for (int side : new int[]{-1,1}) {
                center(body,GOLD,side*5,0,0,2,4,3);
                center(body,IRIS,side*6,0,0,1,2,2);
            }
            face(head,0); face(back,2);
        } else {
            center(head,CARAPACE,0,0,-2,8,5,6);
            center(head,EDGE,0,-2.5f,-2,6,1,5);
            for (int side : new int[]{-1,1}) {
                center(head,BLACK,side*2,-.25f,-5,4,3,1);
                center(head,LIGHT,side*1.5f,-.5f,-5.7f,2,2,1);
                center(head,IRIS,side*3.35f,-1,-5.6f,1,1,1);
                center(head,GLINT,side*1.25f,-1,-5.85f,1,1,1);
                ModelRenderer fang=joint(head,side*2.5f,1,-4.5f);
                fang.rotateAngleZ=side*.28f;
                box(fang,EDGE,-1,0,-1,2,2,2);
                box(fang,BONE,-.5f,2,-1,1,kind==1?1:2,1);
            }
            if (kind==0) bell(); else bladder();
        }
    }

    private void makeLeg(int i) {
        int side=i<4?-1:1, k=i%4;
        int reach=kind==1 ? (k==0 || k==3 ? 15:12) : (kind==0 ? 9:8);
        int fall=kind==0?16:kind==1?8:11;
        ModelRenderer l=leg[i]=joint(body,side*3.5f,0,(k-1.5f)*2.8f);
        center(l,CARAPACE,side*reach*.5f,0,0,reach,2,2);
        center(l,EDGE,side*(reach-1),0,0,3,3,3);
        center(l,IRIS,side*(reach-1),-1.6f,0,1,1,2);
        ModelRenderer s=shin[i]=joint(l,side*reach,0,0);
        center(s,CARAPACE,0,fall*.26f,0,2,fall/2+1,2);
        center(s,EDGE,0,fall*.5f,0,2,2,3);
        center(s,UNDER,0,fall*.75f,0,1,fall/2+1,1);
        ModelRenderer f=foot[i]=joint(s,0,fall,0);
        if (kind==1) {
            center(f,CARAPACE,0,-.8f,0,3,1,10);
            center(f,LIGHT,0,-.45f,0,2,1,11);
            center(f,EDGE,0,-1.45f,-5,2,1,2);
        } else {
            center(f,kind==0?GOLD:BONE,0,-.7f,0,1,2,2);
            if (kind==2) center(s,EDGE,0,2,0,3,4,3);
        }
    }

    private void bell() {
        // Hollow bronze skirt with a separate swinging clapper, not a solid yellow cube.
        center(back,GOLD,0,-11,2,3,3,3);
        center(back,SPECIAL,0,-9,2,7,3,7);
        center(back,EDGE,0,-7,2,10,2,10);
        center(back,SPECIAL,0,-4,2,12,5,12);
        for (int side : new int[]{-1,1}) {
            center(back,SPECIAL,side*6,-.5f,2,2,4,10);
            center(back,SPECIAL,0,-.5f,2+side*6,12,4,2);
            center(back,GOLD,side*7,1.5f,2,2,2,12);
            center(back,GOLD,0,1.5f,2+side*7,14,2,2);
            for (int n=0;n<4;n++) {
                float y=-6+n*2;
                center(back,IRIS,side*(n<2?6.1f:7.1f),y,2+(n%2),1,2,1);
                center(back,LIGHT,side*(n<2?6.25f:7.25f),y+.25f,2+(n%2),1,1,1);
            }
            ModelRenderer a=fork[side<0?0:1]=joint(body,side*4,0,-3);
            box(a,SPECIAL,-1,-1,-7,2,2,8);
            center(a,GOLD,0,-1,-7,5,2,2);
            for (int u : new int[]{-2,2}) {
                center(a,EDGE,u,-5,-7,1,7,1);
                center(a,LIGHT,u,-8,-7,1,2,2);
            }
        }
        tongue=joint(back,0,-2,2);
        box(tongue,BLACK,-1,0,-1,2,6,2);
        center(tongue,IRIS,0,7,0,4,4,4);
        center(tongue,LIGHT,0,9,0,2,1,2);
    }

    private void bladder() {
        center(back,CARAPACE,0,-.1f,2,12,5,10);
        center(back,SPECIAL,0,-2.5f,2,10,4,12);
        center(back,SPECIAL,0,-4.75f,2,8,2,9);
        for (int side : new int[]{-1,1}) {
            center(back,SPECIAL,side*6,-1.5f,2,2,4,8);
            center(back,LIGHT,side*7,-1,2,1,1,6);
            center(back,EDGE,side*5,-3.3f,2,2,2,10);
            center(back,GLINT,side*3,-5.85f,1,1,1,4);
            ModelRenderer fin=fork[side<0?0:1]=joint(back,side*4,-1,6);
            box(fin,CARAPACE,-1,-1,0,2,2,8);
            box(fin,IRIS,-.5f,-1.15f,1,1,1,8);
        }
        center(back,EDGE,0,-5.85f,1,2,1,11);
    }

    private void face(ModelRenderer at,int index) {
        // Both identical skulls face away from the narrow waist. Each half has its own hinge.
        center(at,BLACK,0,0,-1,9,8,5);
        center(at,IRIS,0,0,-3,6,5,3);
        center(at,LIGHT,0,0,-4,2,4,2);
        for (int side : new int[]{-1,1}) {
            ModelRenderer m=mask[index+(side<0?0:1)]=joint(at,side*4,0,-4);
            center(m,SPECIAL,-side*1.5f,-3,-1,5,5,3);
            center(m,SPECIAL,-side*1.5f,1,-1,5,3,3);
            center(m,SPECIAL,side*1.5f,-1,0,2,7,3);
            center(m,BONE,-side*1.5f,-5,-1,5,1,4);
            center(m,BLACK,-side*1.25f,-1,-2.5f,4,3,1);
            center(m,IRIS,-side*1.25f,-1,-3,2,1,1);
            center(m,GOLD,-side*.75f,1,-2.7f,1,3,1);
            center(m,GOLD,side*1.5f,-3,-1.7f,1,4,1);
            center(m,BONE,-side*2.5f,3.8f,-1,2,4,2);
            center(m,BONE,side*.5f,3,-1,1,3,2);
            ModelRenderer spike=joint(m,side*1.5f,-4,0);
            spike.rotateAngleZ=side*.41f;
            center(spike,CARAPACE,0,-2,0,2,5,2);
            center(spike,GOLD,0,-5,0,1,2,1);
        }
    }

    private static float sin(float x) {return (float)Math.sin(x);}

    @Override public void render(Entity e,float swing,float amount,float age,float yaw,float pitch,float scale) {
        if (!(e instanceof EntityVoidGuardian)) return;
        EntityVoidGuardian g=(EntityVoidGuardian)e;
        if (g.getVariant()!=kind) return;
        Blend phase=blends.computeIfAbsent(e,key->new Blend());
        phase.update(Math.max(0,Math.min(3,g.getPose())),age);
        float prep=phase.weight[1], hit=phase.weight[2], open=phase.weight[3];
        float breath=sin(age*.15f), pulse=sin(age*.54f);
        float stride=Math.min(1,amount*1.7f)*(1-open);
        float brace=prep*(1+.1f*pulse);
        float fall=kind==0?16:kind==1?8:11;
        float reach=kind==0?9:kind==1?12:8;
        float bend=kind==1?.24f:.40f;
        float baseY=24-fall*.942f+reach*sin(bend);
        body.rotationPointY=baseY+.25f*breath + (kind==1?1:2)*brace + open*(kind==0?5:kind==1?1:3);
        body.rotateAngleX=.022f*breath-.14f*prep+.12f*hit+.12f*open;
        body.rotateAngleZ=(kind==0?.33f:.15f)*open+.035f*stride*sin(swing*.8f);
        head.rotateAngleY=0f;
        head.rotateAngleX=Math.max(-.26f,Math.min(.26f,pitch*.012f))+.03f*breath+.16f*hit;
        for (int i=0;i<8;i++) {
            int side=i<4?-1:1, k=i%4;
            float t=swing*.87f + (k%2==0?0:3.141593f) + (side<0?3.141593f:0);
            float fan=(1.5f-k)*(kind==1?.60f:.52f);
            float lift=Math.max(0,sin(t))*stride;
            float l=kind==1&&(k==0||k==3)?15:reach;
            float splay=.34f+open*.42f+prep*.18f;
            float roll=(float)Math.asin(Math.max(-.88f,Math.min(.88f,
                (24-body.rotationPointY-fall*(float)Math.cos(splay)-lift*2.1f)/l)));
            leg[i].rotateAngleY=side*(fan+.18f*stride*sin(t+1.57f)+.04f*hit*pulse);
            leg[i].rotateAngleZ=side*roll;
            shin[i].rotateAngleZ=-side*(roll+splay);
            foot[i].rotateAngleZ=side*splay;
            foot[i].rotateAngleY=-leg[i].rotateAngleY;
        }
        if (kind==0) {
            back.rotateAngleX=-.08f+.08f*breath-.28f*prep+.35f*hit;
            back.rotateAngleZ=(.045f+.14f*prep+.31f*hit)*pulse;
            tongue.rotateAngleZ=-(.13f+.55f*hit+.3f*prep)*pulse;
            for (int i=0;i<2;i++) {
                fork[i].rotateAngleX=.06f*breath-.58f*brace+.66f*hit+.5f*open;
                fork[i].rotateAngleZ=(i==0?-1:1)*(.35f+.42f*prep-.28f*hit+.42f*open);
            }
        } else if (kind==1) {
            back.rotationPointY=-.32f*breath-brace+.6f*hit;
            back.rotateAngleX=.03f*breath+.23f*prep-.1f*hit;
            for (int i=0;i<2;i++) {
                fork[i].rotateAngleY=(i==0?-1:1)*(.36f+.57f*prep-.25f*hit+.22f*open);
                fork[i].rotateAngleX=.19f+.08f*pulse+.26f*hit;
            }
        } else {
            back.rotateAngleY=(float)Math.PI+.05f*breath;
            for (int i=0;i<4;i++) {
                int side=i%2==0?-1:1;
                float spread=.04f*(1+breath)+(i>=2?.46f:.14f)*prep+.32f*hit+open;
                mask[i].rotationPointX=side*(4+spread*3);
                mask[i].rotateAngleY=-side*.71f*spread;
                mask[i].rotateAngleZ=side*.3f*spread;
                mask[i].rotationPointY=.13f*breath+open*1.6f;
            }
        }
        body.render(scale);
    }
}

