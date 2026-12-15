package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityGoblinKing;
import studio.osx2.necrocraft.EntityPlayerKingFork;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SandWormRig;

/** Same authored tines, binding and shaft as the king's rig, with independent flight state. */
final class PlayerKingForkRenderer extends Render<EntityPlayerKingFork> {
    private static final ResourceLocation TEXTURE=new ResourceLocation(NecroCraft.ID,"textures/entity/goblin_king.png");
    private RigMesh mesh;
    PlayerKingForkRenderer(RenderManager manager){super(manager);}
    @Override protected ResourceLocation getEntityTexture(EntityPlayerKingFork fork){return TEXTURE;}
    @Override public void doRender(EntityPlayerKingFork fork,double x,double y,double z,float yaw,float partial){
        SandWormRig rig=SandWormRig.of("goblin_king");
        if(mesh==null)mesh=new RigMesh(rig);
        int weapon=rig.bone("weapon");
        if(weapon<0)return;
        float[][] pose=rig.pose("",0);
        for(int i=0;i<3;i++)pose[weapon][i+3]=-rig.bones[weapon].rest[i];
        float heading=(float)Math.toDegrees(Math.atan2(fork.motionX,fork.motionZ));
        float pitch=(float)Math.toDegrees(Math.atan2(fork.motionY,Math.hypot(fork.motionX,fork.motionZ)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x,y,z);
        GlStateManager.rotate(heading,0,1,0);
        GlStateManager.rotate(90-pitch,1,0,0);
        float size=EntityGoblinKing.SIZE/16F;
        GlStateManager.scale(size,size,size);
        GlStateManager.rotate((fork.ticksExisted+partial)*32,0,1,0);
        GlStateManager.translate(-11,-19.5F,0);
        GlStateManager.enableNormalize();
        bindEntityTexture(fork);
        mesh.draw(weapon,pose);
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }
}
