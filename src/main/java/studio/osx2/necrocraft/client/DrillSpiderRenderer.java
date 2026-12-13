package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityDrillSpider;
import studio.osx2.necrocraft.NecroCraft;

final class DrillSpiderRenderer extends RenderLiving<EntityDrillSpider> {
    @Override protected void applyRotations(EntityDrillSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/drill_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation(NecroCraft.ID,"models/entity/drill_spider.mesh.gz");
    private static AnimatedSpiderMesh baked;

    DrillSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.90F);
    }

    @Override protected ResourceLocation getEntityTexture(EntityDrillSpider mob) {return TEXTURE;}
    @Override protected float getDeathMaxRotation(EntityDrillSpider mob) {return 0;}

    @Override public boolean shouldRender(EntityDrillSpider spider,ICamera camera,double x,double y,double z) {
        return spider.phase()!=EntityDrillSpider.TUNNEL && super.shouldRender(spider,camera,x,y,z);
    }

    static void warmMesh() {mesh();}

    private static AnimatedSpiderMesh mesh() {
        if (baked==null) baked=AnimatedSpiderMesh.load(MESH,0x44524931,EntityDrillSpider.DURATION);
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
            EntityDrillSpider spider=(EntityDrillSpider)entity;
            AnimatedSpiderMesh data=mesh();
            if (data.movement.length==0) return;
            int clip=spider.deathTime>0?EntityDrillSpider.DEATH:spider.phase();
            float t;
            if (clip==EntityDrillSpider.IDLE && SpiderTurn.walking(spider,speed)) {
                clip=EntityDrillSpider.WALK;
                t=(SpiderTurn.stride(spider,step)*4.4F)%EntityDrillSpider.DURATION[clip];
            } else if (clip==EntityDrillSpider.IDLE) {
                t=(age+spider.getEntityId()*3)%EntityDrillSpider.DURATION[clip];
            } else {
                float partial=MathHelper.clamp(age-spider.ticksExisted,0,1);
                t=(clip==EntityDrillSpider.DEATH?spider.deathTime:spider.phaseAge())+partial;
            }
            AnimatedSpiderMesh.Frame played=frames.computeIfAbsent(entity,key->new AnimatedSpiderMesh.Frame(data.uv.length));
            float blend=clip==EntityDrillSpider.ERUPT?.55F:2.75F;
            float[] pose=played.sampleFor(entity,data.movement[clip],clip,t,age,blend,clip<2);
            data.draw(pose,scale,24.016F,false);
            if (!spider.isInvisible()) glow(data,pose,scale,24.016F);
        }
    }

}
