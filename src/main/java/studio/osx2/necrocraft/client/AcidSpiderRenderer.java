package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityAcidSpider;

final class AcidSpiderRenderer extends RenderLiving<EntityAcidSpider> {
    @Override protected void applyRotations(EntityAcidSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEX=new ResourceLocation("necrocraft","textures/entity/acid_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/acid_spider.mesh.gz");
    private static final ResourceLocation FLOW=new ResourceLocation("necrocraft","textures/entity/acid_spider_flow.png");
    private static final int[] TICKS={1,EntityAcidSpider.CHARGE_TICKS,EntityAcidSpider.STREAM_TICKS,
            EntityAcidSpider.RECOVER_TICKS,EntityAcidSpider.FUSE_TICKS,EntityAcidSpider.BURST_TICKS};
    private static float[][][] cached;
    private static int solidEnd;
    AcidSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.85F);
        addLayer(new SpiderGlowLayer<>(mainModel,"acid_spider",EntityAcidSpider::pose,
                phase->phase==EntityAcidSpider.CHARGE || phase==EntityAcidSpider.STREAM || phase==EntityAcidSpider.FUSE));
    }
    @Override protected ResourceLocation getEntityTexture(EntityAcidSpider mob) {return TEX;}

    static void warmMesh() { clips(); }

    private static float[][][] clips() {
        if(cached!=null) return cached;
        try(net.minecraft.client.resources.IResource resource=Minecraft.getMinecraft().getResourceManager().getResource(MESH);
            DataInputStream in=new DataInputStream(new GZIPInputStream(resource.getInputStream()))) {
            if(in.readInt()!=0x41434431 || in.readUnsignedByte()!=7) throw new IOException("Acid spider mesh signature");
            float[][][] result=new float[7][][];
            int expected=-1;
            for(int i=0;i<result.length;i++) {
                int count=in.readUnsignedByte(),quads=in.readUnsignedShort(),solid=in.readUnsignedShort();
                if(count<1 || count>32 || quads<1 || quads>800 || solid<1 || solid>=quads ||
                        i>0 && (quads!=expected || solidEnd!=solid*16)) throw new IOException("Acid spider mesh bounds");
                expected=quads;solidEnd=solid*16;result[i]=new float[count][quads*16];
                for(float[] frame:result[i]) for(int j=0;j<frame.length;j++) {
                    frame[j]=in.readFloat();if(!Float.isFinite(frame[j])) throw new IOException("Invalid acid spider vertex");
                }
            }
            cached=result;
        } catch(IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load acid spider mesh",ex);
            cached=new float[7][1][0];solidEnd=0;
        }
        return cached;
    }
    private static final class Pose extends ModelBase implements SpiderGlowLayer.EmissiveModel {
        private final SpiderPoseBlend blend=new SpiderPoseBlend();

        @Override public void render(Entity e,float step,float speed,float age,float yaw,float pitch,float scale) {
            draw(e,step,speed,age,scale,false);
        }

        @Override public void renderEmissive(EntityLivingBase mob,float step,float speed,float age,float yaw,float pitch,float scale) {
            draw(mob,step,speed,age,scale,true);
        }

        private void draw(Entity e,float step,float speed,float age,float scale,boolean emissive) {
            int pose=((EntityAcidSpider)e).pose(),phase=pose>>>8;
            if(phase>=TICKS.length) phase=0;
            int clip=phase>0?phase:SpiderTurn.walking((net.minecraft.entity.EntityLivingBase)e,speed)?6:0;
            float[][] frames=clips()[clip];float cycle=SpiderTurn.stride((net.minecraft.entity.EntityLivingBase)e,step)*.24F;
            float f=phase>0?MathHelper.clamp(((pose&255)+MathHelper.clamp(age-e.ticksExisted,0,1))/TICKS[phase],0,1)*(frames.length-1):
                    clip==6?(cycle-MathHelper.floor(cycle))*(frames.length-1):0;
            SpiderPoseBlend.Sample sample=blend.pose(e,clip,frames,f,age);
            IncubatorRenderers.drawMesh(sample.a,sample.b,sample.mix,scale*.93F,scale,solidEnd);
            if(emissive) {
                if(phase==EntityAcidSpider.CHARGE) {
                    Minecraft.getMinecraft().getTextureManager().bindTexture(FLOW);
                    float progress=f/Math.max(1,frames.length-1);
                    IncubatorRenderers.drawMesh(sample.a,sample.b,sample.mix,scale*.93F,scale,0,sample.a.length,16-progress*27);
                }
                return;
            }
            if(sample.a.length==0 || phase==EntityAcidSpider.BURST && (pose&255)>=4) return;
            GlStateManager.enableBlend();GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.enableCull();GlStateManager.depthMask(false);
            try {IncubatorRenderers.drawMesh(sample.a,sample.b,sample.mix,scale*.93F,scale,solidEnd,sample.a.length);}
            finally {GlStateManager.depthMask(true);GlStateManager.disableCull();GlStateManager.disableBlend();}
        }
    }
}
