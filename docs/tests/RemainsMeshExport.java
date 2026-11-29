package studio.osx2.necrocraft.client;

import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.Locale;
import net.minecraft.client.model.*;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.Vec3d;

/** Export actual vanilla ModelBox surfaces from the renderer's three new poses, without OpenGL. */
public final class RemainsMeshExport {
    private static Object field(Object instance,Class<?> owner,String name) throws Exception {
        Field f=owner.getDeclaredField(name); f.setAccessible(true); return f.get(instance);
    }
    private static void part(PrintWriter out,String pose,String texture,ModelRenderer part,double scale,double y,double z) throws Exception {
        for (ModelBox box:part.cubeList) for (TexturedQuad quad:(TexturedQuad[])field(box,ModelBox.class,"quadList")) {
            out.printf("%s %s",pose,texture);
            for (PositionTextureVertex vertex:quad.vertexPositions) {
                Vec3d p=vertex.vector3D.rotatePitch(-part.rotateAngleX).rotateYaw(-part.rotateAngleY);
                double c=Math.cos(part.rotateAngleZ),s=Math.sin(part.rotateAngleZ);
                double x=p.x*c-p.y*s+part.rotationPointX;
                double yp=p.x*s+p.y*c+part.rotationPointY;
                out.printf(Locale.ROOT," %.7f %.7f %.7f %.7f %.7f",-x*scale,y-yp*scale,z+(p.z+part.rotationPointZ)*scale,
                        vertex.texturePositionX,vertex.texturePositionY);
            }
            out.println();
        }
    }
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        SkeletonRemainsRenderer renderer=new SkeletonRemainsRenderer();
        try(PrintWriter out=new PrintWriter("build/plague-remains-mesh.txt")) {
            for(String pose:new String[]{"seated","slumped","hanging"}) {
                boolean seat=pose.equals("seated"), low=pose.equals("slumped");
                ModelBiped top=(ModelBiped)field(renderer,SkeletonRemainsRenderer.class,pose);
                ModelBiped legs=seat ? (ModelBiped)field(renderer,SkeletonRemainsRenderer.class,"trousers") : top;
                double scale=(seat?.94:.91)/16, y=seat?.90:low?1.23:1.48,z=seat?.29:.19;
                for(ModelRenderer p:new ModelRenderer[]{top.bipedHead,top.bipedBody,top.bipedRightArm,top.bipedLeftArm})
                    part(out,pose,"skeleton",p,scale,y,z);
                for(ModelRenderer p:new ModelRenderer[]{legs.bipedLeftLeg,legs.bipedRightLeg})
                    part(out,pose,seat?"steve":"skeleton",p,scale,y,z);
                if (!seat) part(out,pose,"iron",(ModelRenderer)field(renderer,SkeletonRemainsRenderer.class,low?"lowCuffs":"raisedCuffs"),scale,y,z);
            }
        }
    }
}
