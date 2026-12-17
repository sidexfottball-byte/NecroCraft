package studio.osx2.necrocraft.client;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.TavernFurniture;
import studio.osx2.necrocraft.TavernHearthTile;

/** Sculpted flame silhouettes and rising sparks. Visual only, no vanilla fire or block updates. */
final class TavernHearthRenderer extends TileEntitySpecialRenderer<TavernHearthTile> {
    @Override public void render(TavernHearthTile tile,double x,double y,double z,float partial,int damage,float alpha){
        IBlockState s=tile.getWorld().getBlockState(tile.getPos());
        if(!tile.lit(s)) return;
        boolean small=s.getBlock()==TavernFurniture.HEARTH;
        double t=(tile.getWorld().getTotalWorldTime()%4800+partial)/20D;
        long seed=tile.getPos().toLong()*0xAFE31L;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x+.5,y,z+.5);
        if(small)GlStateManager.rotate(-s.getValue(BlockHorizontal.FACING).getHorizontalAngle()+180,0,1,0);
        GlStateManager.disableTexture2D();GlStateManager.disableLighting();GlStateManager.disableCull();
        try{
            Tessellator ts=Tessellator.getInstance(); BufferBuilder b=ts.getBuffer();
            b.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
            int n=small?4:8;
            for(int i=0;i<n;i++){
                double p=(i*2.117)+(seed&63)*.147, fx=(i%4-1.5)*.212, fz=i/4*.20+.129;
                double breath=Math.sin(t*7.0+p)*.135+Math.sin(t*11.4+p*2)*.072;
                double h=(small?.35:.72)+breath+(i%3)*.06;
                for(int k=0;k<2;k++){
                    double a=p+k*Math.PI*.42, dx=Math.cos(a), dz=Math.sin(a);
                    flame(b,fx,small?.244:.31,fz,dx,dz,h,.106,breath*.8,0);
                    flame(b,fx,small?.245:.311,fz-.009,dx,dz,h*.67,.065,-breath*.5,1);
                }
                double rise=(t*.82+p)%1;
                spark(b,fx+Math.sin(t*3+p)*.087,.47+rise*(small?.24:.88),fz-.02,.022*(1-rise)+.005);
            }
            ts.draw();
        }finally{GlStateManager.enableCull();GlStateManager.enableLighting();GlStateManager.enableTexture2D();GlStateManager.popMatrix();}
    }

    private static void v(BufferBuilder b,double x,double y,double z,int r,int g,int k){b.pos(x,y,z).color(r,g,k,255).endVertex();}
    private static void flame(BufferBuilder b,double x,double y,double z,double dx,double dz,double h,double width,double lean,int core){
        int red=core==0?234:255,low=core==0?48:138, high=core==0?147:239, blue=core==0?19:117;
        double m=y+h*.43, tip=y+h;
        v(b,x-dx*width,y,z-dz*width,red,low,18); v(b,x+dx*width,y,z+dz*width,red,low,18);v(b,x+dx*width*.6,m,z+dz*width*.6,red,high,blue);
        v(b,x-dx*width,y,z-dz*width,red,low,18); v(b,x+dx*width*.6,m,z+dz*width*.6,red,high,blue);v(b,x-dx*width*.71,m,z-dz*width*.71,red,high,blue);
        v(b,x-dx*width*.71,m,z-dz*width*.71,red,high,blue);v(b,x+dx*width*.6,m,z+dz*width*.6,red,high,blue);v(b,x+lean,tip,z+dz*lean,red,high,blue);
    }
    private static void spark(BufferBuilder b,double x,double y,double z,double s){
        v(b,x-s,y,z,255,158,43);v(b,x,y+s*1.7,z,255,221,107);v(b,x+s,y,z,255,192,60);
    }
}
