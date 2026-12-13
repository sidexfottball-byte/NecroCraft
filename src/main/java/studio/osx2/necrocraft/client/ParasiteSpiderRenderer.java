package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityParasiteSpider;

final class ParasiteSpiderRenderer extends RenderLiving<EntityParasiteSpider> {
    @Override protected void applyRotations(EntityParasiteSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEX=new ResourceLocation("necrocraft","textures/entity/parasite_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/parasite_spider.mesh.gz");
    private static final int[] TICKS={1,EntityParasiteSpider.WINDUP_TICKS,EntityParasiteSpider.LEAP_TICKS,16,EntityParasiteSpider.FALL_TICKS};
    private static float[][][] cached;
    ParasiteSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(1),.38F);
        addLayer(new SpiderGlowLayer<>(mainModel,"parasite_spider",EntityParasiteSpider::pose,
                phase->phase==EntityParasiteSpider.WINDUP || phase==EntityParasiteSpider.LATCH));
    }
    @Override protected ResourceLocation getEntityTexture(EntityParasiteSpider mob) {return TEX;}

    static void warmMesh() { clips(); }

    private static float[][][] clips() {
        if(cached!=null) return cached;
        try(net.minecraft.client.resources.IResource resource=Minecraft.getMinecraft().getResourceManager().getResource(MESH);
            DataInputStream in=new DataInputStream(new GZIPInputStream(resource.getInputStream()))) {
            if(in.readInt()!=0x50415231 || in.readUnsignedByte()!=6) throw new IOException("Parasite spider mesh signature");
            float[][][] result=new float[6][][];
            int expected=-1;
            for(int i=0;i<result.length;i++) {
                int count=in.readUnsignedByte(),quads=in.readUnsignedShort();
                if(count<1 || count>32 || quads<1 || quads>640 || i>0 && quads!=expected) throw new IOException("Parasite mesh bounds");
                expected=quads;result[i]=new float[count][quads*16];
                for(float[] frame:result[i]) for(int j=0;j<frame.length;j++) {
                    frame[j]=in.readFloat();if(!Float.isFinite(frame[j])) throw new IOException("Invalid parasite vertex");
                }
            }
            cached=result;
        } catch(IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load parasite spider mesh",ex);
            cached=new float[6][1][0];
        }
        return cached;
    }
    static final class Pose extends ModelBase {
        private final float size;
        private final SpiderPoseBlend blend=new SpiderPoseBlend();
        Pose(float size) {this.size=size;}

        @Override public void render(Entity e,float step,float speed,float age,float yaw,float pitch,float scale) {
            int pose=e instanceof EntityParasiteSpider?((EntityParasiteSpider)e).pose():0,phase=pose>>>8;
            if(phase>=TICKS.length) phase=0;
            int clip=phase>0?phase:SpiderTurn.walking((net.minecraft.entity.EntityLivingBase)e,speed)?5:0;
            float[][] frames=clips()[clip];float cycle=SpiderTurn.stride((net.minecraft.entity.EntityLivingBase)e,step)*.24F;
            float elapsed=(pose&255)+MathHelper.clamp(age-e.ticksExisted,0,1);
            float progress=phase==EntityParasiteSpider.LATCH?(elapsed%16)/16F:phase>0?MathHelper.clamp(elapsed/TICKS[phase],0,1):
                    clip==5?cycle-MathHelper.floor(cycle):0;
            SpiderPoseBlend.Sample sample=blend.pose(e,clip,frames,progress*(frames.length-1),age);
            IncubatorRenderers.drawMesh(sample.a,sample.b,sample.mix,scale*size,scale,sample.a.length);
        }
    }
}
