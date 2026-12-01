package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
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
    private static final ResourceLocation TEX=new ResourceLocation("necrocraft","textures/entity/scorpion_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/scorpion_spider.mesh.gz");
    private static float[][][] cached;
    ScorpionSpiderRenderer(RenderManager manager) {super(manager,new Pose(),.90F);}
    @Override protected ResourceLocation getEntityTexture(EntityScorpionSpider mob) {return TEX;}

    private static float[][][] clips() {
        if(cached!=null) return cached;
        try(IResource resource=Minecraft.getMinecraft().getResourceManager().getResource(MESH);
            DataInputStream in=new DataInputStream(new GZIPInputStream(resource.getInputStream()))) {
            if(in.readInt()!=0x53435031 || in.readUnsignedByte()!=7) throw new IOException("Scorpion mesh signature");
            float[][][] result=new float[7][][];
            int expected=-1;
            for(int i=0;i<result.length;i++) {
                int count=in.readUnsignedByte(),quads=in.readUnsignedShort();
                int frames=i==0?1:i==6?17:EntityScorpionSpider.TICKS[i]+1;
                if(count!=frames || quads<1 || quads>900 || (i>0 && quads!=expected)) throw new IOException("Scorpion mesh bounds");
                expected=quads;result[i]=new float[count][quads*16];
                for(float[] frame:result[i]) for(int j=0;j<frame.length;j++) {
                    frame[j]=in.readFloat();if(!Float.isFinite(frame[j])) throw new IOException("Invalid scorpion vertex");
                }
            }
            cached=result;
        } catch(IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load scorpion mesh",ex);
            cached=new float[7][1][0];
        }
        return cached;
    }
    private static final class Pose extends ModelBase {
        @Override public void render(Entity e,float step,float speed,float age,float yaw,float pitch,float scale) {
            int pose=((EntityScorpionSpider)e).pose(),phase=pose>>>8;
            if(phase>=EntityScorpionSpider.TICKS.length) phase=0;
            int clip=phase>0?phase:speed>.045F?6:0;
            float[][] frames=clips()[clip];float cycle=step*.24F;
            float elapsed=(pose&255)+MathHelper.clamp(age-e.ticksExisted,0,1);
            float progress=phase>0?MathHelper.clamp(elapsed/EntityScorpionSpider.TICKS[phase],0,1):
                    clip==6?cycle-MathHelper.floor(cycle):0;
            float f=progress*(frames.length-1);int lo=(int)f;
            IncubatorRenderers.drawMesh(frames[lo],frames[Math.min(lo+1,frames.length-1)],f-lo,scale,scale,frames[lo].length);
        }
    }
}
