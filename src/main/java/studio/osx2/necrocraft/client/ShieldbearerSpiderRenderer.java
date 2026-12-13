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
import studio.osx2.necrocraft.EntityShieldbearerSpider;

final class ShieldbearerSpiderRenderer extends RenderLiving<EntityShieldbearerSpider> {
    @Override protected void applyRotations(EntityShieldbearerSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEXTURE=new ResourceLocation("necrocraft","textures/entity/shieldbearer.png");
    private static final ResourceLocation MESH=new ResourceLocation("necrocraft","models/entity/shieldbearer.mesh.gz");
    private static AnimatedSpiderMesh baked;

    ShieldbearerSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.90F);
    }

    @Override protected ResourceLocation getEntityTexture(EntityShieldbearerSpider mob) {return TEXTURE;}
    @Override protected float getDeathMaxRotation(EntityShieldbearerSpider mob) {return 0;}

    static void warmMesh() {mesh();}

    private static AnimatedSpiderMesh mesh() {
        if (baked==null) baked=AnimatedSpiderMesh.load(MESH,0x53484231,EntityShieldbearerSpider.DURATION);
        return baked;
    }

    private static final class Pose extends ModelBase {
        private final Map<Entity,AnimatedSpiderMesh.Frame> frames=new WeakHashMap<>();

        @Override public void render(Entity entity,float step,float speed,float age,float yaw,float pitch,float scale) {
            EntityShieldbearerSpider spider=(EntityShieldbearerSpider)entity;
            AnimatedSpiderMesh data=mesh();
            if (data.movement.length==0) return;
            int clip=spider.deathTime>0?EntityShieldbearerSpider.DEATH:spider.phase();
            float t;
            if (clip==EntityShieldbearerSpider.IDLE && SpiderTurn.walking(spider,speed)) {
                clip=EntityShieldbearerSpider.WALK;
                t=(SpiderTurn.stride(spider,step)*4.4F)%EntityShieldbearerSpider.DURATION[clip];
            } else if (clip==EntityShieldbearerSpider.IDLE) {
                t=(age+spider.getEntityId()*3)%EntityShieldbearerSpider.DURATION[clip];
            } else {
                float partial=MathHelper.clamp(age-spider.ticksExisted,0,1);
                t=(clip==EntityShieldbearerSpider.DEATH?spider.deathTime:spider.phaseAge())+partial;
            }
            float[][] sequence=data.movement[clip];
            AnimatedSpiderMesh.Frame played=frames.computeIfAbsent(entity,key->new AnimatedSpiderMesh.Frame(data.uv.length));
            float[] pose=played.sampleFor(entity,sequence,clip,t,age,2.75F,clip<2);
            data.draw(pose,scale,24.016F,false);
            float lightX=OpenGlHelper.lastBrightnessX, lightY=OpenGlHelper.lastBrightnessY;
            GL11.glPushAttrib(GL11.GL_LIGHTING_BIT);
            try {
                GL11.glDisable(GL11.GL_LIGHTING);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
                data.draw(pose,scale,24.016F,true);
            } finally {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lightX,lightY);
                GL11.glPopAttrib();
            }
        }
    }

}
