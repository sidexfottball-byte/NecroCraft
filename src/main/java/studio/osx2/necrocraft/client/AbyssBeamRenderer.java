package studio.osx2.necrocraft.client;

import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.AbyssPuzzleFixtures;

final class AbyssBeamRenderer extends TileEntitySpecialRenderer<AbyssPuzzleFixtures.Beam> {
    @Override public boolean isGlobalRenderer(AbyssPuzzleFixtures.Beam tile) {return true;}

    @Override public void render(AbyssPuzzleFixtures.Beam tile,double x,double y,double z,float partial,int damage,float alpha) {
        List<BlockPos> path=tile.corners();
        if (path.size()<2) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE);
            GL11.glDepthMask(false);
            Tessellator renderer=Tessellator.getInstance();
            BufferBuilder mesh=renderer.getBuffer();
            mesh.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            BlockPos origin=tile.getPos();
            for (int i=1;i<path.size();i++) {
                BlockPos a=path.get(i-1), b=path.get(i);
                double ax=x+.5+a.getX()-origin.getX(), az=z+.5+a.getZ()-origin.getZ();
                double bx=x+.5+b.getX()-origin.getX(), bz=z+.5+b.getZ()-origin.getZ();
                beam(mesh,ax,az,bx,bz,y+.606,.070,58);
                beam(mesh,ax,az,bx,bz,y+.606,.021,226);
            }
            renderer.draw();
        } finally { GL11.glPopAttrib(); }
    }

    private static void beam(BufferBuilder mesh,double x,double z,double endX,double endZ,double y,double radius,int alpha) {
        double dx=z==endZ?0:radius, dz=x==endX?0:radius;
        for (int sign=-1;sign<=1;sign+=2) {
            double plane=y+radius*sign;
            vertex(mesh,x-dx,plane,z-dz,alpha); vertex(mesh,x+dx,plane,z+dz,alpha);
            vertex(mesh,endX+dx,plane,endZ+dz,alpha); vertex(mesh,endX-dx,plane,endZ-dz,alpha);
            vertex(mesh,x+dx*sign,y-radius,z+dz*sign,alpha); vertex(mesh,x+dx*sign,y+radius,z+dz*sign,alpha);
            vertex(mesh,endX+dx*sign,y+radius,endZ+dz*sign,alpha); vertex(mesh,endX+dx*sign,y-radius,endZ+dz*sign,alpha);
        }
    }

    private static void vertex(BufferBuilder mesh,double x,double y,double z,int alpha) {
        mesh.pos(x,y,z).color(132,208,255,alpha).endVertex();
    }
}
