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
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityCrystalSpider;

final class CrystalSpiderRenderer extends RenderLiving<EntityCrystalSpider> {
    @Override protected void applyRotations(EntityCrystalSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEX=new ResourceLocation("necrocraft","textures/entity/crystal_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/crystal_spider.mesh.gz");
    private static final int[] TICKS={1,EntityCrystalSpider.CHARGE_TICKS,EntityCrystalSpider.VOLLEY_TICKS,
            EntityCrystalSpider.BRACE_TICKS,EntityCrystalSpider.SPIKES_TICKS,EntityCrystalSpider.STAGGER_TICKS,EntityCrystalSpider.BITE_TICKS};
    private static float[][][] cached;
    CrystalSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.81F);
        addLayer(new SpiderGlowLayer<>(mainModel,"crystal_spider",EntityCrystalSpider::pose,
                phase->phase==EntityCrystalSpider.CHARGE || phase==EntityCrystalSpider.BRACE || phase==EntityCrystalSpider.VOLLEY));
    }
    @Override protected ResourceLocation getEntityTexture(EntityCrystalSpider mob) {return TEX;}
    static void warmMesh() { clips(); }

    private static float[][][] clips() {
        if(cached!=null) return cached;
        try(net.minecraft.client.resources.IResource resource=Minecraft.getMinecraft().getResourceManager().getResource(MESH);
            DataInputStream in=new DataInputStream(new GZIPInputStream(resource.getInputStream()))) {
            if(in.readInt()!=0x43525931 || in.readUnsignedByte()!=8) throw new IOException("Crystal spider mesh signature");
            float[][][] result=new float[8][][];
            int expected=-1;
            for(int i=0;i<result.length;i++) {
                int count=in.readUnsignedByte(),quads=in.readUnsignedShort();
                if(count<1 || count>32 || quads<10 || quads>640 || i>0 && quads!=expected) throw new IOException("Crystal spider mesh bounds");
                expected=quads; result[i]=new float[count][quads*16];
                for(float[] frame:result[i]) for(int j=0;j<frame.length;j++) {
                    frame[j]=in.readFloat(); if(!Float.isFinite(frame[j])) throw new IOException("Invalid crystal spider vertex");
                }
            }
            cached=result;
        } catch(IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load crystal spider mesh",ex);
            cached=new float[8][1][0];
        }
        return cached;
    }
    private static final class Pose extends ModelBase {
        private final SpiderPoseBlend blend=new SpiderPoseBlend();

        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            EntityCrystalSpider mob=(EntityCrystalSpider)entity;
            int pose=mob.pose(),phase=pose>>>8;
            if(phase>=TICKS.length) phase=0;
            int clip=phase>0?phase:SpiderTurn.walking(mob,speed)?7:0;
            float[][] frames=clips()[clip];
            float cycle=SpiderTurn.stride(mob,step)*.24F;
            float f=clip==7?(cycle-MathHelper.floor(cycle))*(frames.length-1):phase>0?
                    MathHelper.clamp(((pose&255)+MathHelper.clamp(age-entity.ticksExisted,0,1))/TICKS[phase],0,1)*(frames.length-1):0;
            SpiderPoseBlend.Sample sample=blend.pose(entity,clip,frames,f,age);
            GlStateManager.pushMatrix();
            try {
                if(phase==EntityCrystalSpider.STAGGER) {
                    float ageInPose=(pose&255)+MathHelper.clamp(age-entity.ticksExisted,0,1);
                    float drop=.15F*MathHelper.sin(MathHelper.clamp(ageInPose/17F,0,1)*(float)Math.PI);
                    GlStateManager.translate(0,24.016F*scale*drop,0);
                    GlStateManager.scale(1,1-drop,1);
                }
                IncubatorRenderers.drawMesh(sample.a,sample.b,sample.mix,scale,scale,
                        sample.a.length-(mob.crystalBroken()?9*16:0));
            } finally {GlStateManager.popMatrix();}
        }
    }
}
