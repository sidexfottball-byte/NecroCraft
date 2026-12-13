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
import studio.osx2.necrocraft.EntityHookSpider;
import studio.osx2.necrocraft.NecroCraft;

final class HookSpiderRenderer extends RenderLiving<EntityHookSpider> {
    @Override protected void applyRotations(EntityHookSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/hook_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation(NecroCraft.ID,"models/entity/hook_spider.mesh.gz");
    private static AnimatedSpiderMesh baked;

    HookSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.90F);
    }

    @Override protected ResourceLocation getEntityTexture(EntityHookSpider mob) {return TEXTURE;}
    @Override protected float getDeathMaxRotation(EntityHookSpider mob) {return 0;}

    static void warmMesh() {mesh();}

    private static AnimatedSpiderMesh mesh() {
        if (baked==null) baked=AnimatedSpiderMesh.load(MESH,0x48535031,EntityHookSpider.DURATION);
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

    private static final class Pose extends ModelBase {
        private final Map<Entity,AnimatedSpiderMesh.Frame> frames=new WeakHashMap<>();

        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            EntityHookSpider spider=(EntityHookSpider)entity;
            AnimatedSpiderMesh data=mesh();
            if (data.movement.length==0) return;
            int clip=spider.deathTime>0?EntityHookSpider.DEATH:spider.phase();
            float t;
            if (clip==EntityHookSpider.IDLE && SpiderTurn.walking(spider,speed)) {
                clip=EntityHookSpider.WALK;
                t=(SpiderTurn.stride(spider,step)*4.4F)%EntityHookSpider.DURATION[clip];
            } else if (clip==EntityHookSpider.IDLE) {
                t=(age+spider.getEntityId()*3)%EntityHookSpider.DURATION[clip];
            } else {
                float partial=MathHelper.clamp(age-spider.ticksExisted,0,1);
                t=(clip==EntityHookSpider.DEATH?spider.deathTime:spider.phaseAge())+partial;
            }
            AnimatedSpiderMesh.Frame played=frames.computeIfAbsent(entity,key->new AnimatedSpiderMesh.Frame(data.uv.length));
            float[] pose=played.sampleFor(entity,data.movement[clip],clip,t,age,2.75F,clip<2);
            data.draw(pose,scale,24.016F,false);
            if (!spider.isInvisible()) glow(data,pose,scale,24.016F);
        }
    }

}
