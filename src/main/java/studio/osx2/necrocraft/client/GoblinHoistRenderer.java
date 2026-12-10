package studio.osx2.necrocraft.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import studio.osx2.necrocraft.EntityGoblinHoist;

/** The floor and cable tips share the rider's interpolated transform. */
final class GoblinHoistRenderer extends Render<EntityGoblinHoist> {
    GoblinHoistRenderer(RenderManager rm){super(rm);}
    @Override protected ResourceLocation getEntityTexture(EntityGoblinHoist car){return TextureMap.LOCATION_BLOCKS_TEXTURE;}
    @Override public void doRender(EntityGoblinHoist car,double x,double y,double z,float yaw,float partial){
        double surface=car.lastTickPosY+(car.posY-car.lastTickPosY)*partial;
        double length=Math.max(0,EntityGoblinHoist.cableTop()-surface);
        BlockRendererDispatcher blocks=Minecraft.getMinecraft().getBlockRendererDispatcher();
        BlockPos lamp=new BlockPos(car.posX,surface+1.6,car.posZ);
        int light=car.world.getCombinedLight(lamp,3);
        bindEntityTexture(car);
        GlStateManager.disableLighting();
        GlStateManager.enableAlpha();
        GlStateManager.color(1,1,1,1);
        Tessellator t=Tessellator.getInstance();
        BufferBuilder b=t.getBuffer();
        b.begin(7,DefaultVertexFormats.BLOCK);
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
            model(b,blocks,EntityGoblinHoist.deckState(dx,dz),x+dx-.5,y-1,z+dz-.5,1,light);
        IBlockState cable=EntityGoblinHoist.chainState();
        // Keep the link pattern anchored to the floor. Full links never change size;
        // the only clipping plane is inside the fixed overhead tackle.
        for(int i=0;i<length;i++){
            double top=Math.min(1,length-i);
            for(int side:new int[]{-1,1}){
                BlockPos actual=new BlockPos(car.posX,surface+i+.5,car.posZ+side);
                int linkLight=car.world.getCombinedLight(actual,4);
                model(b,blocks,cable,x-.5,y+i,z+side-.5,top,linkLight);
            }
        }
        t.draw();
        GlStateManager.enableLighting();
    }
    private static void model(BufferBuilder b,BlockRendererDispatcher r,IBlockState state,
                              double x,double y,double z,double top,int light){
        IBakedModel m=r.getModelForState(state);
        for(EnumFacing side:EnumFacing.VALUES)emit(b,m.getQuads(state,side,0),x,y,z,top,light);
        emit(b,m.getQuads(state,null,0),x,y,z,top,light);
    }
    private static void emit(BufferBuilder b,Iterable<BakedQuad> quads,double x,double y,double z,double top,int light){
        for(BakedQuad q:quads){
            int[] d=q.getVertexData();
            int stride=d.length/4;
            EnumFacing face=q.getFace();
            int shade=face==EnumFacing.UP?255:face==EnumFacing.DOWN?135:
                    face.getAxis()==EnumFacing.Axis.Z?212:181;
            if(top>=1){
                for(int i=0;i<d.length;i+=stride)
                    vertex(b,x+f(d,i),y+f(d,i+1),z+f(d,i+2),f(d,i+4),f(d,i+5),shade,light);
                continue;
            }
            int inside=0;
            for(int i=0;i<4;i++)if(f(d,i*stride+1)<=top)inside++;
            if(inside==0)continue;
            if(inside==4){
                for(int i=0;i<d.length;i+=stride)
                    vertex(b,x+f(d,i),y+f(d,i+1),z+f(d,i+2),f(d,i+4),f(d,i+5),shade,light);
                continue;
            }
            // Clip the last visible link at the socket, preserving its UVs and cross-section.
            double[][] poly=new double[8][];
            int n=0;
            for(int j=0;j<4;j++){
                int a=((j+3)&3)*stride,c=j*stride;
                double ah=f(d,a+1),ch=f(d,c+1);
                boolean ain=ah<=top,cin=ch<=top;
                if(ain!=cin){
                    double t=(top-ah)/(ch-ah);
                    poly[n++]=new double[]{mix(f(d,a),f(d,c),t),top,mix(f(d,a+2),f(d,c+2),t),
                            mix(f(d,a+4),f(d,c+4),t),mix(f(d,a+5),f(d,c+5),t)};
                }
                if(cin)poly[n++]=new double[]{f(d,c),ch,f(d,c+2),f(d,c+4),f(d,c+5)};
            }
            if(n==4){
                for(int k=0;k<4;k++)vertex(b,poly[k],x,y,z,shade,light);
            }else{
                for(int k=1;k+1<n;k++){
                    vertex(b,poly[0],x,y,z,shade,light);
                    vertex(b,poly[k],x,y,z,shade,light);
                    vertex(b,poly[k+1],x,y,z,shade,light);
                    vertex(b,poly[k+1],x,y,z,shade,light);
                }
            }
        }
    }
    private static float f(int[] a,int i){return Float.intBitsToFloat(a[i]);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static void vertex(BufferBuilder b,double[] p,double x,double y,double z,int shade,int light){
        vertex(b,x+p[0],y+p[1],z+p[2],p[3],p[4],shade,light);
    }
    private static void vertex(BufferBuilder b,double x,double y,double z,double u,double v,int shade,int light){
        b.pos(x,y,z).color(shade,shade,shade,255).tex(u,v).lightmap(light&65535,light>>>16).endVertex();
    }
}
