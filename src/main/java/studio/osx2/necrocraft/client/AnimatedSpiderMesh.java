package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

final class AnimatedSpiderMesh {
    private static final int[] WINDING={0,2,1};
    final float[] uv;
    final float[][][] movement;
    private final int[] bodyTriangles, eyeTriangles;

    private AnimatedSpiderMesh(float[] uv,float[][][] movement) {
        this.uv=uv;
        this.movement=movement;
        int eyes=0;
        for (int i=0;i<uv.length;i+=9) if (uv[i+2]>0) eyes++;
        bodyTriangles=new int[uv.length/9-eyes];
        eyeTriangles=new int[eyes];
        int body=0,glow=0;
        for (int i=0;i<uv.length;i+=9) {
            if (uv[i+2]>0) eyeTriangles[glow++]=i;
            else bodyTriangles[body++]=i;
        }
    }

    static AnimatedSpiderMesh load(ResourceLocation resource,int signature,int[] durations) {
        try (IResource model=Minecraft.getMinecraft().getResourceManager().getResource(resource);
             DataInputStream in=PackedSpiderMesh.open(model.getInputStream())) {
            int header=in.readInt(), vertices=in.readUnsignedShort(), clips=in.readUnsignedByte();
            if (header!=signature || vertices<3 || vertices>9000 || vertices%3!=0
                    || clips!=durations.length) throw new IOException("Spider mesh header");
            float[] uv=new float[vertices*3];
            read(in,uv);
            float[][][] movement=new float[clips][][];
            for (int i=0;i<clips;i++) {
                int count=in.readUnsignedByte();
                if (count!=durations[i]+1) throw new IOException("Spider animation frame count");
                movement[i]=new float[count][vertices*3];
                for (float[] frame : movement[i]) read(in,frame);
            }
            if (in.read()!=-1) throw new IOException("Spider mesh length");
            return new AnimatedSpiderMesh(uv,movement);
        } catch (IOException failure) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load spider model " + resource,failure);
            return new AnimatedSpiderMesh(new float[0],new float[0][][]);
        }
    }

    private static void read(DataInputStream in,float[] values) throws IOException {
        for (int i=0;i<values.length;i++) {
            float value=in.readFloat();
            if (!Float.isFinite(value)) throw new IOException("Invalid spider vertex");
            values[i]=value;
        }
    }

    void draw(float[] pos,float scale,float base,boolean eyes) {
        int[] triangles=eyes?eyeTriangles:bodyTriangles;
        if (triangles.length==0) return;
        Tessellator tess=Tessellator.getInstance();
        BufferBuilder buffer=tess.getBuffer();
        buffer.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int p:triangles) {
            // Plates, armour and eyes sit on the faces of the cubes under them, in exactly the same plane, and the depth
            // buffer cannot tell them apart: they flicker against each other. Every quad is lifted a hair off its plane,
            // by a different amount from its neighbours, and the glowing eyes a little more than any of them.
            int quad=p/18;
            float lift=eyes?.0065F:((quad*2654435761L>>>11)%6)*.0008F;
            float ax=pos[p+6]-pos[p], ay=pos[p+1]-pos[p+7], az=pos[p+8]-pos[p+2];
            float bx=pos[p+3]-pos[p], by=pos[p+1]-pos[p+4], bz=pos[p+5]-pos[p+2];
            float x=ay*bz-az*by,y=az*bx-ax*bz,z=ax*by-ay*bx;
            float n=MathHelper.sqrt(x*x+y*y+z*z);
            if (n<.00001F) continue;
            float nx=x/n,ny=y/n,nz=z/n;
            for (int corner:WINDING) {
                int v=p+corner*3;
                buffer.pos(pos[v]*scale+nx*lift,(base-pos[v+1])*scale+ny*lift,pos[v+2]*scale+nz*lift)
                        .tex(uv[v],uv[v+1]) .normal(nx,ny,nz).endVertex();
            }
        }
        tess.draw();
    }

    static final class Frame {
        private final float[] pose,previous;
        private int clip=-1;
        private float transition;
        private int timedClip=-1;
        private float localTick,lastAge;

        Frame(int size) {pose=new float[size];previous=new float[size];}

        float[] sampleFor(Entity entity,float[][] sequence,int next,float tick,float age,float blendTicks,boolean looping) {
            if (!looping) {
                float elapsed=age-lastAge;
                if (timedClip!=next || elapsed<0 || elapsed>7) localTick=tick;
                else localTick+=elapsed*MathHelper.clamp(1+.22F*(tick-localTick),.62F,1.38F);
                tick=localTick;
            }
            timedClip=next;
            lastAge=age;
            Entity camera=Minecraft.getMinecraft().getRenderViewEntity();
            if (camera!=null && entity.getDistanceSq(camera)>27*27)
                return sample(sequence,next,tick,age,blendTicks);
            return sampleSmooth(sequence,next,tick,age,blendTicks,looping);
        }

        float[] sample(float[][] sequence,int next,float tick,float age) {
            return sample(sequence,next,tick,age,2.75F);
        }

        float[] sample(float[][] sequence,int next,float tick,float age,float blendTicks) {
            if (clip!=next) {
                transition=clip<0?age-3:age;
                System.arraycopy(pose,0,previous,0,pose.length);
                clip=next;
            }
            float time=MathHelper.clamp(tick,0,sequence.length-1);
            int i=(int)time;
            float[] a=sequence[i], b=sequence[Math.min(i+1,sequence.length-1)];
            float lerp=time-i;
            float fade=blendTicks<=0?1:MathHelper.clamp((age-transition)/blendTicks,0,1);
            fade=fade*fade*(3-2*fade);
            for (int q=0;q<pose.length;q++) {
                float target=a[q]+(b[q]-a[q])*lerp;
                pose[q]=previous[q]+(target-previous[q])*fade;
            }
            return pose;
        }

        /** C1-continuous Catmull-Rom sampling across baked 20 Hz keyframes with smooth phase blending. */
        float[] sampleSmooth(float[][] sequence,int next,float tick,float age,float blendTicks,boolean looping) {
            if (clip!=next) {
                transition=clip<0?age-blendTicks:age;
                System.arraycopy(pose,0,previous,0,pose.length);
                clip=next;
            }
            int last=sequence.length-1;
            if (last<3) return sample(sequence,next,tick,age,blendTicks);
            int i0,i1,i2,i3;
            float u;
            if (looping) {
                float wrapped=tick%last;
                if (wrapped<0) wrapped+=last;
                i1=(int)wrapped;
                u=wrapped-i1;
                i0=(i1-1+last)%last;
                i2=(i1+1)%last;
                i3=(i1+2)%last;
            } else {
                float clamped=MathHelper.clamp(tick,0,last);
                i1=Math.min((int)clamped,last-1);
                u=clamped-i1;
                i0=Math.max(0,i1-1);
                i2=Math.min(last,i1+1);
                i3=Math.min(last,i1+2);
            }
            float[] p0=sequence[i0], p1=sequence[i1], p2=sequence[i2], p3=sequence[i3];
            float u2=u*u, u3=u2*u;
            float w0=.5F*(-u+2*u2-u3);
            float w1=.5F*(2-5*u2+3*u3);
            float w2=.5F*(u+4*u2-3*u3);
            float w3=.5F*(-u2+u3);
            float fade=blendTicks<=0?1:MathHelper.clamp((age-transition)/blendTicks,0,1);
            fade=fade*fade*(3-2*fade);
            for (int q=0;q<pose.length;q++) {
                float target=w0*p0[q]+w1*p1[q]+w2*p2[q]+w3*p3[q];
                pose[q]=previous[q]+(target-previous[q])*fade;
            }
            return pose;
        }
    }
}
