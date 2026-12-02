package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityHookSpider;
import studio.osx2.necrocraft.HookSpiderShot;
import studio.osx2.necrocraft.NecroCraft;

final class HookSpiderShotRenderer extends Render<HookSpiderShot> {
    private static final ResourceLocation TEX=new ResourceLocation(NecroCraft.ID,"textures/entity/hook_spider.png");
    private static final ResourceLocation ROPE=new ResourceLocation(NecroCraft.ID,"textures/items/harpoon_rope.png");
    private static final ResourceLocation MESH=new ResourceLocation(NecroCraft.ID,"models/entity/hook_spider_hook.mesh.gz");
    private static AnimatedSpiderMesh baked;

    HookSpiderShotRenderer(RenderManager manager) {super(manager);}

    static void warmMesh() {
        if (baked==null) baked=AnimatedSpiderMesh.load(MESH,0x48534B31,new int[]{1});
    }

    @Override public void doRender(HookSpiderShot hook,double x,double y,double z,float yaw,float partial) {
        EntityHookSpider owner=hook.owner();
        if (owner==null) return;
        Vec3d origin=owner.muzzle(partial);
        Vec3d current=new Vec3d(hook.lastTickPosX+(hook.posX-hook.lastTickPosX)*partial,
                hook.lastTickPosY+(hook.posY-hook.lastTickPosY)*partial,
                hook.lastTickPosZ+(hook.posZ-hook.lastTickPosZ)*partial);
        EntityLivingBase hooked=hook.hooked();
        Vec3d tip=hook.mode()==HookSpiderShot.LATCHED && hooked!=null?HookSpiderShot.anchor(hooked,partial):current;
        Vec3d forward=tip.subtract(origin).normalize();
        if (forward.lengthSquared()<.01) return;
        if (hook.mode()==HookSpiderShot.LATCHED) tip=tip.subtract(forward.scale(.22));
        Vec3d offset=new Vec3d(x,y,z).subtract(current);
        Vec3d mouth=origin.add(offset), point=tip.add(offset);
        double length=point.distanceTo(mouth);
        Vec3d shank=point.subtract(forward.scale(.18));

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            if (length>.23) {
                bindTexture(ROPE);
                double sag=hook.mode()==HookSpiderShot.LATCHED?.018:Math.min(.38,.09+length*.038);
                Tessellator tessellator=Tessellator.getInstance();
                BufferBuilder mesh=tessellator.getBuffer();
                mesh.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_TEX_COLOR);
                HarpoonClient.appendCable(mesh,mouth,shank,sag,.063);
                if (length>2.2) appendLoops(mesh,mouth,shank,sag,length);
                tessellator.draw();
            }
            warmMesh();
            if (baked.movement.length==0) return;
            bindEntityTexture(hook);
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(point.x,point.y,point.z);
                float body=(float)Math.toDegrees(Math.atan2(-forward.x,forward.z));
                float tilt=(float)Math.toDegrees(Math.atan2(forward.y,Math.hypot(forward.x,forward.z)));
                GlStateManager.rotate(180F-body,0,1,0);
                GlStateManager.rotate(tilt,1,0,0);
                GlStateManager.scale(-1,-1,1);
                baked.draw(baked.movement[0][0],1F/16,0,false);
            } finally {GlStateManager.popMatrix();}
        } finally {GL11.glPopAttrib();}
    }

    private static void appendLoops(BufferBuilder mesh,Vec3d from,Vec3d to,double sag,double length) {
        Vec3d span=to.subtract(from);
        int loops=Math.min(3,(int)(length/1.45));
        for (int i=0;i<loops;i++) {
            double mid=(i+1.0)/(loops+1), spread=Math.min(.13,.37/length);
            Vec3d a=ropePosition(from,span,sag,mid-spread);
            Vec3d b=ropePosition(from,span,sag,mid).addVector(0,-.19-.04*(i&1),0);
            Vec3d c=ropePosition(from,span,sag,mid+spread);
            HarpoonClient.appendCable(mesh,a,b,.015,.020);
            HarpoonClient.appendCable(mesh,b,c,.015,.020);
        }
    }

    private static Vec3d ropePosition(Vec3d from,Vec3d span,double sag,double t) {
        return from.add(span.scale(t)).addVector(0,-sag*4*t*(1-t),0);
    }

    @Override protected ResourceLocation getEntityTexture(HookSpiderShot hook) {return TEX;}
}
