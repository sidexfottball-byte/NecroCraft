package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import studio.osx2.necrocraft.EntityGoblinRailCart;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** Same model and texture as the placed furnishing, aligned to the track. */
final class GoblinRailCartRenderer extends Render<EntityGoblinRailCart> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NecroCraft.ID,"textures/entity/goblin_prop_ore_cart.png");
    private RigMesh mesh;
    GoblinRailCartRenderer(RenderManager manager) { super(manager); }
    @Override protected ResourceLocation getEntityTexture(EntityGoblinRailCart cart) { return TEXTURE; }

    @Override public void doRender(EntityGoblinRailCart cart,double x,double y,double z,float yaw,float partial) {
        SandWormRig rig = SandWormRig.of("goblin_prop_ore_cart");
        if (mesh == null) mesh = new RigMesh(rig);
        double cx = cart.lastTickPosX+(cart.posX-cart.lastTickPosX)*partial;
        double cy = cart.lastTickPosY+(cart.posY-cart.lastTickPosY)*partial;
        double cz = cart.lastTickPosZ+(cart.posZ-cart.lastTickPosZ)*partial;
        Vec3d point = cart.getPos(cx,cy,cz);
        Vec3d fore = cart.getPosOffset(cx,cy,cz,.28), aft = cart.getPosOffset(cx,cy,cz,-.28);
        double pitch = 0;
        if (point != null && (fore == null || aft == null)) {
            BlockPos rail=new BlockPos(point.x,point.y,point.z);
            if (!net.minecraft.block.BlockRailBase.isRailBlock(cart.world.getBlockState(rail))) rail=rail.down();
            fore=cart.getPosOffset(rail.getX()+.5,rail.getY()+.0625,rail.getZ()+.5,.18);
            aft=cart.getPosOffset(rail.getX()+.5,rail.getY()+.0625,rail.getZ()+.5,-.18);
        }
        if (point != null && fore != null && aft != null) {
            x += point.x-cx; y += point.y-cy; z += point.z-cz;
            double dx = fore.x-aft.x, dz = fore.z-aft.z;
            if (Math.hypot(dx,dz) > .0001) {
                yaw = (float)Math.toDegrees(Math.atan2(-dx,dz));
                pitch = Math.toDegrees(Math.atan2(fore.y-aft.y,Math.hypot(dx,dz)));
            }
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,y,z);
        // The sculpted wheelbase runs along model X, unlike the vanilla cart mesh.
        GlStateManager.rotate(-yaw-90,0,1,0);
        GlStateManager.rotate((float)pitch,0,0,1);
        GlStateManager.scale(1F/16,1F/16,.76F/16);
        GlStateManager.enableNormalize();
        bindEntityTexture(cart);
        float[][] pose=rig.pose("",0);
        for (int i=0;i<rig.bones.length;i++) if (rig.bones[i].parent<0) mesh.draw(i,pose,true);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }
}
