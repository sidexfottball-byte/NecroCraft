package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.WeakHashMap;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityScorpionSpider;

final class ScorpionSpiderRenderer extends RenderLiving<EntityScorpionSpider> {
    @Override protected void applyRotations(EntityScorpionSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEX=new ResourceLocation("necrocraft","textures/entity/scorpion_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/scorpion_spider.mesh.gz");
    private static final int WALK=10, MIRROR_OFFSET=5, CLIPS=15;
    private static final int[] BAKED_FRAMES={1,18,9,20,13,17,13,25,18,25,17,13,25,18,25};
    private static float[][][] cached;
    private static byte[] turnWeights;
    ScorpionSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.90F);
        addLayer(new SpiderGlowLayer<>(mainModel,"scorpion_spider",EntityScorpionSpider::pose,
                phase->phase==EntityScorpionSpider.WIND || phase==EntityScorpionSpider.STING
                        || phase==EntityScorpionSpider.WRAP || phase==EntityScorpionSpider.THROW));
    }
    @Override protected ResourceLocation getEntityTexture(EntityScorpionSpider mob) {return TEX;}

    static void warmMesh() { clips(); }

    private static float[][][] clips() {
        if(cached!=null) return cached;
        try(IResource resource=Minecraft.getMinecraft().getResourceManager().getResource(MESH);
            DataInputStream in=new DataInputStream(new GZIPInputStream(resource.getInputStream()))) {
            if(in.readInt()!=0x53435033 || in.readUnsignedByte()!=CLIPS) throw new IOException("Scorpion mesh signature");
            float[][][] result=new float[CLIPS][][];
            int expected=in.readUnsignedShort();
            if(expected<1 || expected>900) throw new IOException("Scorpion mesh bounds");
            byte[] weights=new byte[expected*4];
            in.readFully(weights);
            for(int i=0;i<result.length;i++) {
                int count=in.readUnsignedByte(),quads=in.readUnsignedShort();
                if(count!=BAKED_FRAMES[i] || quads!=expected) throw new IOException("Scorpion mesh bounds");
                result[i]=new float[count][quads*16];
                for(float[] frame:result[i]) for(int j=0;j<frame.length;j++) {
                    frame[j]=in.readFloat();if(!Float.isFinite(frame[j])) throw new IOException("Invalid scorpion vertex");
                }
            }
            turnWeights=weights;
            cached=result;
        } catch(IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load scorpion mesh",ex);
            turnWeights=new byte[0];
            cached=new float[CLIPS][1][0];
        }
        return cached;
    }
    private static final class Pose extends ModelBase {
        private float[] steered=new float[0];
        private final SpiderPoseBlend blend=new SpiderPoseBlend();
        private final WeakHashMap<EntityScorpionSpider, Clock> clocks=new WeakHashMap<>();
        private final float[] sine=new float[256], cosine=new float[256];
        private float cachedTurn=Float.NaN;

        private static final class Clock {
            int phase=-1;
            float elapsed, age;
            float advance(int next,float now,float remote) {
                if (phase!=next || now<age || now-age>5) {phase=next;elapsed=remote;}
                else elapsed+=Math.max(0,now-age)*MathHelper.clamp(1+.18F*(remote-elapsed),.68F,1.32F);
                age=now;
                return elapsed;
            }
        }

        @Override public void render(Entity e,float step,float speed,float age,float yaw,float pitch,float scale) {
            EntityScorpionSpider spider=(EntityScorpionSpider)e;
            int pose=spider.pose(),phase=pose>>>8;
            if(phase>=EntityScorpionSpider.TICKS.length) phase=0;
            int clip=phase>0?phase:SpiderTurn.walking(spider,speed)?WALK:0;
            if(phase>=EntityScorpionSpider.WRAP && !spider.rightSide()) clip+=MIRROR_OFFSET;
            float[][] frames=clips()[clip];float cycle=SpiderTurn.stride(spider,step)*.24F;
            float partial=MathHelper.clamp(age-e.ticksExisted,0,1);
            float elapsed=clocks.computeIfAbsent(spider,key->new Clock()).advance(phase,age,(pose&255)+partial);
            float progress=phase>0?MathHelper.clamp(elapsed/EntityScorpionSpider.TICKS[phase],0,1):
                    clip==WALK?cycle-MathHelper.floor(cycle):0;
            SpiderPoseBlend.Sample sample=blend.pose(e,clip,frames,progress*(frames.length-1),age,phase==EntityScorpionSpider.STING?1.35F:2.5F);
            float[] from=sample.a,to=sample.b;
            float tailTurn=spider.visualTailYaw(partial);
            if(phase==0) tailTurn=5*MathHelper.sin(age*.17F+e.getEntityId());
            else if(phase==EntityScorpionSpider.RECOVER || phase==EntityScorpionSpider.OPEN) tailTurn*=1-progress;
            else if(phase==EntityScorpionSpider.HOLD) tailTurn*=1-MathHelper.clamp(progress*3,0,1);
            else if(phase==EntityScorpionSpider.THROW) tailTurn*=.12F*(1-progress);
            if(Math.abs(tailTurn)>.1F && from.length>0) {
                steer(from,to,sample.mix,tailTurn);
                IncubatorRenderers.drawMesh(steered,steered,0,scale,scale,steered.length);
            } else IncubatorRenderers.drawMesh(from,to,sample.mix,scale,scale,from.length);
        }

        private void steer(float[] from,float[] to,float mix,float degrees) {
            if(steered.length!=from.length) steered=new float[from.length];
            if (degrees!=cachedTurn) {
                cachedTurn=degrees;
                float step=(float)Math.toRadians(degrees)/255F;
                for(int weight=0;weight<256;weight++) {
                    sine[weight]=MathHelper.sin(weight*step);
                    cosine[weight]=MathHelper.cos(weight*step);
                }
            }
            for(int q=0;q<turnWeights.length/4;q++) {
                int start=q*16;
                for(int corner=0;corner<4;corner++) {
                    int v=start+corner*3;
                    int weight=turnWeights[4*q+corner]&255;
                    float cos=cosine[weight],sin=sine[weight];
                    float x=from[v]+(to[v]-from[v])*mix,z=from[v+2]+(to[v+2]-from[v+2])*mix;
                    steered[v]=x*cos+z*sin;
                    steered[v+1]=from[v+1]+(to[v+1]-from[v+1])*mix;
                    steered[v+2]=z*cos-x*sin;
                }
                System.arraycopy(from,start+12,steered,start+12,4);
            }
        }
    }
}
