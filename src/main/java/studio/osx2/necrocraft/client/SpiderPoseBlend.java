package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/** Bridges baked clips per spider, while still sampling each clip at its original combat time. */
final class SpiderPoseBlend {
    private static final float BLEND_TICKS=3F;
    private final Map<Entity, Sample> spiders=new WeakHashMap<>();

    Sample pose(Entity spider,int clip,float[][] frames,float frame,float age) {
        return pose(spider,clip,frames,frame,age,BLEND_TICKS);
    }

    Sample pose(Entity spider,int clip,float[][] frames,float frame,float age,float blendTicks) {
        Sample sample=spiders.computeIfAbsent(spider,key->new Sample());
        int lo=(int)frame;
        float[] a=frames[lo],b=frames[Math.min(lo+1,frames.length-1)];
        float mix=frame-lo;
        if(sample.clip!=clip) {
            sample.previous=sample.a!=null && sample.a.length==a.length?sample.snapshot():null;
            sample.start=age;
            sample.clip=clip;
        }
        float t=MathHelper.clamp((age-sample.start)/blendTicks,0,1);
        if(sample.previous!=null && t<1) {
            t=t*t*(3-2*t);
            if(sample.blended==null || sample.blended.length!=a.length) sample.blended=new float[a.length];
            for(int i=0;i<a.length;i+=16) {
                for(int v=i;v<i+12;v++) {
                    float target=a[v]+(b[v]-a[v])*mix;
                    sample.blended[v]=sample.previous[v]+(target-sample.previous[v])*t;
                }
                System.arraycopy(a,i+12,sample.blended,i+12,4);
            }
            a=b=sample.blended;
            mix=0;
        } else sample.previous=null;
        sample.a=a;sample.b=b;sample.mix=mix;
        return sample;
    }

    static final class Sample {
        float[] a,b;
        float mix;
        private int clip=-1;
        private float start;
        private float[] previous,blended;

        private float[] snapshot() {
            float[] result=a.clone();
            if(a!=b) for(int i=0;i<a.length;i+=16)
                for(int v=i;v<i+12;v++) result[v]=a[v]+(b[v]-a[v])*mix;
            return result;
        }
    }
}
