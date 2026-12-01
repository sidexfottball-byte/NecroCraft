package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import studio.osx2.necrocraft.EntityCrystalSpider;

final class CrystalSpiderRenderer extends RenderLiving<EntityCrystalSpider> {
    private static final ResourceLocation TEX=new ResourceLocation("necrocraft","textures/entity/crystal_spider.png");
    private static final ResourceLocation GLOW=new ResourceLocation("necrocraft","textures/entity/crystal_spider_charge.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/crystal_spider.mesh.gz");
    private static final int[] TICKS={1,EntityCrystalSpider.CHARGE_TICKS,EntityCrystalSpider.VOLLEY_TICKS,
            EntityCrystalSpider.BRACE_TICKS,EntityCrystalSpider.SPIKES_TICKS,EntityCrystalSpider.STAGGER_TICKS,EntityCrystalSpider.BITE_TICKS};
    private static float[][][] cached;
    CrystalSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.81F);
        addLayer(new LayerRenderer<EntityCrystalSpider>() {
            @Override public void doRenderLayer(EntityCrystalSpider mob,float step,float speed,float partial,float age,float yaw,float pitch,float scale) {
                int p=mob.pose(); if(mob.isInvisible() || (p>>>8)!=EntityCrystalSpider.CHARGE) return;
                bindTexture(GLOW);
                float oldX=OpenGlHelper.lastBrightnessX,oldY=OpenGlHelper.lastBrightnessY;
                GlStateManager.enableBlend();GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
                try {
                    float progress=(p&255)/(float)EntityCrystalSpider.CHARGE_TICKS;
                    GlStateManager.color(.67F,1F,.63F,.34F+progress*.60F);
                    mainModel.render(mob,step,speed,age,yaw,pitch,scale);
                } finally {
                    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,oldX,oldY);
                    GlStateManager.disableBlend();GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                    GlStateManager.color(1,1,1,1);
                }
            }
            @Override public boolean shouldCombineTextures() {return false;}
        });
    }
    @Override protected ResourceLocation getEntityTexture(EntityCrystalSpider mob) {return TEX;}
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
        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            EntityCrystalSpider mob=(EntityCrystalSpider)entity;
            int pose=mob.pose(),phase=pose>>>8;
            if(phase>=TICKS.length) phase=0;
            int clip=phase>0?phase:speed>.045F?7:0;
            float[][] frames=clips()[clip];
            float cycle=step*.24F;
            float f=clip==7?(cycle-MathHelper.floor(cycle))*(frames.length-1):phase>0?
                    MathHelper.clamp(((pose&255)+MathHelper.clamp(age-entity.ticksExisted,0,1))/TICKS[phase],0,1)*(frames.length-1):0;
            int lo=(int)f;
            IncubatorRenderers.drawMesh(frames[lo],frames[Math.min(lo+1,frames.length-1)],f-lo,scale,scale,
                    frames[lo].length-(mob.crystalBroken()?9*16:0));
        }
    }
}
