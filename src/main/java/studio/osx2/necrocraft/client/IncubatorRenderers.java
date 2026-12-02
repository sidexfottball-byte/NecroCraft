package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityIncubator;
import studio.osx2.necrocraft.EntityIncubatorCocoon;
import studio.osx2.necrocraft.EntityIncubatorSpider;

final class IncubatorRenderers {
    private static final ResourceLocation TEX=new ResourceLocation("necrocraft","textures/entity/incubator.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/incubator.mesh.gz");
    private static final int[] TICKS={1,EntityIncubator.LAY_TICKS,EntityIncubator.WINDUP_TICKS,
            EntityIncubator.LUNGE_TICKS,EntityIncubator.RECOVER_TICKS,EntityIncubator.BITE_TICKS,EntityIncubator.STUMBLE_TICKS};
    private static float[][][] clips;
    private IncubatorRenderers() {}

    static final class Adult extends RenderLiving<EntityIncubator> {
        Adult(RenderManager manager) {
            super(manager,new PoseModel(false),.79F);
            addLayer(new SpiderGlowLayer<>(mainModel,"incubator",EntityIncubator::pose,
                    phase->phase==EntityIncubator.LAY || phase==EntityIncubator.WINDUP));
        }
        @Override protected ResourceLocation getEntityTexture(EntityIncubator mob) {return TEX;}
    }
    static final class Cocoon extends RenderLiving<EntityIncubatorCocoon> {
        Cocoon(RenderManager manager) {
            super(manager,new PoseModel(true),.22F);
            addLayer(new SpiderGlowLayer<>(mainModel,"incubator",cocoon->0,phase->false));
        }
        @Override protected ResourceLocation getEntityTexture(EntityIncubatorCocoon mob) {return TEX;}
    }
    static final class Brood extends RenderLiving<EntityIncubatorSpider> {
        private static final ResourceLocation BROOD=new ResourceLocation("necrocraft","textures/entity/incubator_brood.png");
        Brood(RenderManager manager) {
            super(manager,new ParasiteSpiderRenderer.Pose(.72F),.27F);
            addLayer(new SpiderGlowLayer<>(mainModel,"incubator_brood",mob->0,phase->false));
        }
        @Override protected ResourceLocation getEntityTexture(EntityIncubatorSpider mob) {return BROOD;}
    }

    static void warmMesh() { clips(); }

    private static float[][][] clips() {
        if(clips!=null) return clips;
        try(net.minecraft.client.resources.IResource resource=Minecraft.getMinecraft().getResourceManager().getResource(MESH);
            DataInputStream in=new DataInputStream(new GZIPInputStream(resource.getInputStream()))) {
            if(in.readInt()!=0x494e4331 || in.readUnsignedByte()!=8) throw new IOException("Incubator mesh signature");
            float[][][] result=new float[8][][];
            for(int i=0;i<result.length;i++) {
                int count=in.readUnsignedByte(),quads=in.readUnsignedShort();
                if(count<1 || count>32 || quads<1 || quads>640) throw new IOException("Incubator mesh bounds");
                result[i]=new float[count][quads*16];
                for(float[] frame:result[i]) for(int j=0;j<frame.length;j++) {
                    frame[j]=in.readFloat();
                    if(!Float.isFinite(frame[j])) throw new IOException("Invalid incubator vertex");
                }
            }
            clips=result;
        } catch(IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load incubator mesh",ex);
            clips=new float[8][1][0];
        }
        return clips;
    }

    private static final class PoseModel extends ModelBase {
        private final boolean egg;
        private final SpiderPoseBlend blend=new SpiderPoseBlend();
        PoseModel(boolean egg) {this.egg=egg;}
        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            float[][][] all=clips();
            int pose=egg?0:((EntityIncubator)entity).pose(),phase=pose>>>8;
            if(phase>=TICKS.length) phase=0;
            boolean stumble=phase==EntityIncubator.STUMBLE;
            int clip=egg?7:stumble?EntityIncubator.RECOVER:phase>0?phase:speed>.045F?6:0;
            float[][] frames=all[clip];
            float progress=MathHelper.clamp(((pose&255)+MathHelper.clamp(age-entity.ticksExisted,0,1))/TICKS[phase],0,1);
            float frame=(clip==6?step*.26F-MathHelper.floor(step*.26F):phase>0?progress:0)*(frames.length-1);
            SpiderPoseBlend.Sample sample=blend.pose(entity,stumble?8:clip,frames,frame,age);
            if(!egg) {
                GlStateManager.pushMatrix();
                try {
                    if(stumble) {
                        float roll=9F*MathHelper.sin(progress*12F)*(1-progress);
                        GlStateManager.translate(0,.62F,0);
                        GlStateManager.rotate(roll,0,0,1);
                        GlStateManager.translate(0,-.62F,0);
                    }
                    drawMesh(sample.a,sample.b,sample.mix,scale,scale,sample.a.length);
                } finally {GlStateManager.popMatrix();}
                return;
            }
            float readiness=MathHelper.clamp((((EntityIncubatorCocoon)entity).hatchProgress()-.66F)/.34F,0,1);
            float wave=MathHelper.sin(age*(.23F+readiness*.19F));
            float height=1+wave*(.025F+.085F*readiness);
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(0,24.016F*scale*(1-height),0);
                GlStateManager.scale(1-(height-1)*.52F,height,1-(height-1)*.52F);
                drawMesh(sample.a,sample.b,sample.mix,scale*1.18F,scale,sample.a.length);
            } finally {GlStateManager.popMatrix();}
        }
    }

    private static final int[] WINDING={0,3,2,1};
    private static float lerp(float a,float b,float t) {return a+(b-a)*t;}
    static void drawMesh(float[] a,float[] b,float t,float scale,float base,int limit) {
        drawMesh(a,b,t,scale,base,0,limit);
    }
    static void drawMesh(float[] a,float[] b,float t,float scale,float base,int start,int limit) {
        drawMesh(a,b,t,scale,base,start,limit,Float.NaN);
    }

    static void drawMesh(float[] a,float[] b,float t,float scale,float base,int start,int limit,float lightFront) {
        if(limit<=start) return;
        boolean flow=Float.isFinite(lightFront);
        Tessellator tess=Tessellator.getInstance(); BufferBuilder buf=tess.getBuffer();
        buf.begin(org.lwjgl.opengl.GL11.GL_QUADS,flow?DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL:DefaultVertexFormats.POSITION_TEX_NORMAL);
        for(int p=start;p<limit;p+=16) {
            float x0=lerp(a[p],b[p],t),y0=-lerp(a[p+1],b[p+1],t),z0=lerp(a[p+2],b[p+2],t);
            float x1=lerp(a[p+9],b[p+9],t)-x0,y1=-lerp(a[p+10],b[p+10],t)-y0,z1=lerp(a[p+11],b[p+11],t)-z0;
            float x2=lerp(a[p+3],b[p+3],t)-x0,y2=-lerp(a[p+4],b[p+4],t)-y0,z2=lerp(a[p+5],b[p+5],t)-z0;
            float nx=y1*z2-z1*y2,ny=z1*x2-x1*z2,nz=x1*y2-y1*x2;
            float len=MathHelper.sqrt(nx*nx+ny*ny+nz*nz); if(len<.00001F) continue;
            float u=a[p+12]/256F,v=a[p+13]/256F,U=a[p+14]/256F,V=a[p+15]/256F;
            for(int i:WINDING) {
                int k=p+3*i;
                float z=lerp(a[k+2],b[k+2],t);
                buf.pos(lerp(a[k],b[k],t)*scale,(24.016F*base)-lerp(a[k+1],b[k+1],t)*scale,z*scale)
                    .tex(i==0 || i==3?u:U,i<2?v:V);
                if(flow) buf.color(.83F,1F,.58F,Math.max(0,1-Math.abs(z-lightFront)/8)*.70F);
                buf.normal(nx/len,ny/len,nz/len).endVertex();
            }
        }
        tess.draw();
    }
}
