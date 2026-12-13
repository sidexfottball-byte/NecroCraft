package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityHammerSpider;
import studio.osx2.necrocraft.NamedShadows;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.ServantType;

final class HammerSpiderRenderer extends RenderLiving<EntityHammerSpider> {
    @Override protected void applyRotations(EntityHammerSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/hammer_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation(NecroCraft.ID,"models/entity/hammer_spider.mesh.gz");
    private static AnimatedSpiderMesh baked;

    HammerSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.90F);
    }

    private static final ResourceLocation FANG=new ResourceLocation(NecroCraft.ID,"textures/entity/shadow_fang.png");

    @Override protected ResourceLocation getEntityTexture(EntityHammerSpider mob) {
        return NamedShadows.of(mob)==ServantType.FANG?FANG:TEXTURE;
    }
    @Override protected void preRenderCallback(EntityHammerSpider mob,float partial) {
        if (NamedShadows.of(mob)==ServantType.FANG) net.minecraft.client.renderer.GlStateManager.scale(1.12F,1.12F,1.12F);
    }
    @Override protected float getDeathMaxRotation(EntityHammerSpider mob) {return 0;}

    static void warmMesh() {mesh();}

    private static AnimatedSpiderMesh mesh() {
        if (baked==null) baked=AnimatedSpiderMesh.load(MESH,0x48414D31,EntityHammerSpider.DURATION);
        return baked;
    }

    private static void glow(AnimatedSpiderMesh mesh,float[] pose,float scale,float base) {
        float lightX=OpenGlHelper.lastBrightnessX, lightY=OpenGlHelper.lastBrightnessY;
        GL11.glPushAttrib(GL11.GL_LIGHTING_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
            mesh.draw(pose,scale,base,true);
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lightX,lightY);
            GL11.glPopAttrib();
        }
    }

    private static FangParts fangs;

    private static final class Pose extends ModelBase {
        private final Map<Entity,AnimatedSpiderMesh.Frame> frames=new WeakHashMap<>();

        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            EntityHammerSpider spider=(EntityHammerSpider)entity;
            AnimatedSpiderMesh data=mesh();
            if (data.movement.length==0) return;
            int clip=spider.deathTime>0?EntityHammerSpider.DEATH:spider.phase();
            float t;
            if (clip==EntityHammerSpider.IDLE && SpiderTurn.walking(spider,speed)) {
                clip=EntityHammerSpider.WALK;
                t=(SpiderTurn.stride(spider,step)*4.4F)%EntityHammerSpider.DURATION[clip];
            } else if (clip==EntityHammerSpider.IDLE) {
                t=(age+spider.getEntityId()*3)%EntityHammerSpider.DURATION[clip];
            } else {
                float partial=MathHelper.clamp(age-spider.ticksExisted,0,1);
                t=(clip==EntityHammerSpider.DEATH?spider.deathTime:spider.phaseAge())+partial;
            }
            AnimatedSpiderMesh.Frame played=frames.computeIfAbsent(entity,key->new AnimatedSpiderMesh.Frame(data.uv.length));
            float blend=clip==EntityHammerSpider.STUCK || clip==EntityHammerSpider.RECOVER?.55F:2.75F;
            float[] pose=played.sampleFor(entity,data.movement[clip],clip,t,age,blend,clip<2);
            data.draw(pose,scale,24.016F,false);
            if (!spider.isInvisible()) glow(data,pose,scale,24.016F);
            if (NamedShadows.of(spider)==ServantType.FANG) {
                if (fangs==null) fangs=new FangParts(data);
                fangs.draw(data,pose,scale,24.016F);
            }
        }
    }

}
