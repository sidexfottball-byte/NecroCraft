package studio.osx2.necrocraft.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import studio.osx2.necrocraft.SpiderAttackVisual;

final class SpiderAttackRenderer extends Render<SpiderAttackVisual> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("necrocraft","textures/entity/spider_attacks.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/spider_attacks.mesh.gz");
    private static float[][] meshes;

    SpiderAttackRenderer(RenderManager manager) {super(manager);}
    @Override protected ResourceLocation getEntityTexture(SpiderAttackVisual visual) {return TEXTURE;}

    private static float[][] models() {
        if(meshes!=null) return meshes;
        int count=SpiderAttackVisual.Shape.values().length;
        float[][] loaded=new float[count][];
        try(IResource resource=Minecraft.getMinecraft().getResourceManager().getResource(MESH);
            DataInputStream in=new DataInputStream(new GZIPInputStream(resource.getInputStream()))) {
            if(in.readInt()!=0x53465831 || in.readUnsignedByte()!=count) throw new IOException("Spider attack mesh signature");
            for(int i=0;i<count;i++) {
                int quads=in.readUnsignedShort();
                if(quads<1 || quads>120) throw new IOException("Spider attack mesh bounds");
                loaded[i]=new float[quads*16];
                for(int j=0;j<loaded[i].length;j++) {
                    loaded[i][j]=in.readFloat();
                    if(!Float.isFinite(loaded[i][j])) throw new IOException("Invalid spider attack vertex");
                }
            }
        } catch(IOException ex) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load spider attack models",ex);
            loaded=new float[count][0];
        }
        return meshes=loaded;
    }

    @Override public void doRender(SpiderAttackVisual fx,double x,double y,double z,float yaw,float partial) {
        SpiderAttackVisual.Shape shape=fx.shape();
        float[] model=models()[shape.ordinal()];
        if(model.length==0 || !bindEntityTexture(fx)) return;
        float age=fx.ticksExisted+partial;
        float progress=MathHelper.clamp(age/fx.lifetime(),0,1);
        float pulse=.91F+.09F*MathHelper.sin(age*.49F+fx.getEntityId());
        float sx=1,sy=1,sz=1,opacity=1;
        float spin=fx.getEntityId()%16*22.5F;
        Vec3d direction=fx.direction(partial);
        switch(shape) {
            case ACID_JET: sx=sy=pulse;sz=1.18F-pulse*.14F;break;
            case CRYSTAL_BOLT: sx=sy=.76F;sz=.93F;break;
            case ACID_SPLASH:
                float scatter=direction.lengthSquared()>1.e-5?.50F:1F;
                sx=sz=(.42F+progress*.85F)*scatter;
                sy=(.60F+.53F*MathHelper.sin(progress*(float)Math.PI))*scatter;
                opacity=1-progress;
                break;
            case CRYSTAL_SPIKES: sy=Math.min(1,progress*7)*(1-.32F*progress);opacity=Math.min(1,(1-progress)*3);break;
            case COCOON_CAST: sx=sy=.78F;sz=.86F;break;
            case PARASITE_PULSE: sx=sy=sz=.56F+.48F*progress;opacity=1-progress;break;
            default: break;
        }
        GlStateManager.pushMatrix();
        float oldX=OpenGlHelper.lastBrightnessX,oldY=OpenGlHelper.lastBrightnessY;
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableCull();
        GlStateManager.depthMask(opacity>=.98F);
        try {
            GlStateManager.translate(x,y,z);
            if(direction.lengthSquared()>1.e-5) {
                GlStateManager.rotate((float)Math.toDegrees(Math.atan2(direction.x,direction.z)),0,1,0);
                GlStateManager.rotate(-(float)Math.toDegrees(Math.atan2(direction.y,Math.hypot(direction.x,direction.z))),1,0,0);
                if(shape==SpiderAttackVisual.Shape.CRYSTAL_BOLT) GlStateManager.rotate(age*22,0,0,1);
                else if(shape==SpiderAttackVisual.Shape.COCOON_CAST) GlStateManager.rotate(age*27,0,0,1);
            } else GlStateManager.rotate(spin,0,1,0);
            GlStateManager.scale(sx,-sy,sz);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
            GlStateManager.color(pulse,1,pulse,opacity);
            IncubatorRenderers.drawMesh(model,model,0,.0625F,0,model.length);
        } finally {
            GlStateManager.color(1,1,1,1);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,oldX,oldY);
            GlStateManager.depthMask(true);
            GlStateManager.enableCull();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    }
}
