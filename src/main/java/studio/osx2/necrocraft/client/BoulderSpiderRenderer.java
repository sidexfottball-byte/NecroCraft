package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.AbyssBoulderRoom;
import studio.osx2.necrocraft.EntityBoulderSpider;
import studio.osx2.necrocraft.NecroCraft;

final class BoulderSpiderRenderer extends RenderLiving<EntityBoulderSpider> {
    @Override protected void applyRotations(EntityBoulderSpider mob,float age,float bodyYaw,float partial) {
        super.applyRotations(mob,age,SpiderTurn.yaw(mob,bodyYaw,age),partial);
    }

    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/boulder_spider.png");
    private static final ResourceLocation MESH=new ResourceLocation(NecroCraft.ID,"models/entity/boulder_spider.mesh.gz");
    private static AnimatedSpiderMesh baked;

    BoulderSpiderRenderer(RenderManager manager) {
        super(manager,new Pose(),.90F);
    }

    @Override protected ResourceLocation getEntityTexture(EntityBoulderSpider mob) {return TEXTURE;}
    @Override protected float getDeathMaxRotation(EntityBoulderSpider mob) {return 0;}

    static void warmMesh() {mesh();}

    private static AnimatedSpiderMesh mesh() {
        if (baked==null) baked=AnimatedSpiderMesh.load(MESH,0x424F5531,EntityBoulderSpider.DURATION);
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
            EntityBoulderSpider spider=(EntityBoulderSpider)entity;
            AnimatedSpiderMesh data=mesh();
            if (data.movement.length==0) return;
            int clip=spider.deathTime>0?EntityBoulderSpider.DEATH:spider.phase();
            float t;
            if (clip==EntityBoulderSpider.IDLE && SpiderTurn.walking(spider,speed)) {
                clip=EntityBoulderSpider.WALK;
                t=(SpiderTurn.stride(spider,step)*4.4F)%EntityBoulderSpider.DURATION[clip];
            } else if (clip==EntityBoulderSpider.IDLE) {
                t=(age+spider.getEntityId()*3)%EntityBoulderSpider.DURATION[clip];
            } else {
                float partial=MathHelper.clamp(age-spider.ticksExisted,0,1);
                t=(clip==EntityBoulderSpider.DEATH?spider.deathTime:spider.phaseAge())+partial;
            }
            AnimatedSpiderMesh.Frame played=frames.computeIfAbsent(entity,key->new AnimatedSpiderMesh.Frame(data.uv.length));
            float[] pose=played.sampleFor(entity,data.movement[clip],clip,t,age,2.75F,clip<2);
            data.draw(pose,scale,24.016F,false);
            if (!spider.isInvisible()) glow(data,pose,scale,24.016F);
        }
    }

    static final class RockEyes extends TileEntitySpecialRenderer<AbyssBoulderRoom.Eyes> {
        @Override public void render(AbyssBoulderRoom.Eyes tile,double x,double y,double z,float partial,int damage,float alpha) {
            if (!tile.isRock()) return;
            AnimatedSpiderMesh data=mesh();
            if (data.movement.length==0) return;
            float[] crouched=data.movement[EntityBoulderSpider.DORMANT][0];
            bindTexture(TEXTURE);
            GlStateManager.pushMatrix();
            GL11.glPushAttrib(GL11.GL_POLYGON_BIT);
            try {
                GlStateManager.translate(x+.5,y,z+.5);
                GlStateManager.rotate(180F-tile.facing().getHorizontalAngle(),0,1,0);
                GlStateManager.scale(-1,-1,1);
                GL11.glDisable(GL11.GL_CULL_FACE);
                data.draw(crouched,1F/16,0,false);
                if (tile.visible()) glow(data,crouched,1F/16,0);
            } finally {
                GL11.glPopAttrib();
                GlStateManager.popMatrix();
            }
        }
    }

    static void drawEyes(float separation,float width,float height,float glow) {
        float oldX=OpenGlHelper.lastBrightnessX,oldY=OpenGlHelper.lastBrightnessY;
        GlStateManager.disableLighting();
        GlStateManager.disableTexture2D();
        try {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
            Tessellator renderer=Tessellator.getInstance();
            BufferBuilder buffer=renderer.getBuffer();
            buffer.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            eye(buffer,-separation,width,height,glow);
            eye(buffer,separation,width,height,glow);
            renderer.draw();
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,oldX,oldY);
            GlStateManager.enableTexture2D();
            GlStateManager.enableLighting();
        }
    }

    private static void eye(BufferBuilder buffer,float x,float width,float height,float glow) {
        buffer.pos(x-width/2,-height/2,0).color(glow*.83F,glow*.89F,glow,1).endVertex();
        buffer.pos(x-width/2,height/2,0).color(glow,glow,glow,1).endVertex();
        buffer.pos(x+width/2,height/2,0).color(glow,glow,glow,1).endVertex();
        buffer.pos(x+width/2,-height/2,0).color(glow*.83F,glow*.89F,glow,1).endVertex();
    }
}
