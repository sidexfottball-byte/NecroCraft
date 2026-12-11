package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.GoblinBrews;
import studio.osx2.necrocraft.NecroCraft;

/** Brief highlights on exposed ore faces. Never draws marks through terrain. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class OreEyeClient {
    private static final int RADIUS=12, LIMIT=7, RAY_BUDGET=30;
    private static final List<BlockPos> OFFSETS=offsets();
    private static List<Face> visible=new ArrayList<>();
    private static World lastWorld;
    private OreEyeClient(){}

    private static class Face {
        final BlockPos pos;
        final EnumFacing dir;
        final Vec3d origin;
        Face(BlockPos pos,EnumFacing dir,Vec3d origin){
            this.pos=pos;this.dir=dir;this.origin=origin;
        }
    }

    private static List<BlockPos> offsets(){
        List<BlockPos> found=new ArrayList<>();
        for(int x=-RADIUS;x<=RADIUS;x++)for(int y=-RADIUS;y<=RADIUS;y++)for(int z=-RADIUS;z<=RADIUS;z++){
            if(x*x+y*y+z*z<=RADIUS*RADIUS)found.add(new BlockPos(x,y,z));
        }
        found.sort(Comparator.comparingDouble(p->p.distanceSq(0,0,0)));
        return found;
    }

    private static boolean active(Minecraft mc){
        return mc.player!=null&&mc.world!=null&&mc.player.isEntityAlive()&&!mc.player.isSpectator()
            &&mc.getRenderViewEntity()==mc.player&&GoblinBrews.hasOreEye(mc.player);
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.getMinecraft();
        if(!active(mc)){visible.clear();lastWorld=null;return;}
        if(lastWorld!=mc.world){visible.clear();lastWorld=mc.world;}
        if(mc.player.ticksExisted%8!=0)return;
        visible=scan(mc.world,mc.player.getPositionEyes(1),mc.player.getLookVec());
    }

    private static List<Face> scan(World world,Vec3d eyes,Vec3d look){
        List<Face> found=new ArrayList<>(LIMIT);
        BlockPos base=new BlockPos(eyes);
        BlockPos.MutableBlockPos at=new BlockPos.MutableBlockPos();
        int rays=0;
        for(BlockPos offset:OFFSETS){
            at.setPos(base.getX()+offset.getX(),base.getY()+offset.getY(),base.getZ()+offset.getZ());
            if(at.getY()<0||at.getY()>=world.getHeight()||!world.isBlockLoaded(at)
                    ||!GoblinBrews.oreEyeTracks(world.getBlockState(at).getBlock()))continue;
            Vec3d center=new Vec3d(at.getX()+.5,at.getY()+.5,at.getZ()+.5);
            Vec3d toward=center.subtract(eyes);
            double distance=toward.lengthSquared();
            if(distance>RADIUS*RADIUS||distance<.25||toward.dotProduct(look)<.35*Math.sqrt(distance))continue;
            for(EnumFacing dir:EnumFacing.VALUES){
                Vec3d normal=new Vec3d(dir.getDirectionVec());
                if(normal.dotProduct(toward)>=-.51)continue; // Back faces cannot be seen.
                BlockPos front=at.offset(dir);
                if(!world.isBlockLoaded(front)||!world.isAirBlock(front))continue;
                if(rays++>=RAY_BUDGET)return found;
                RayTraceResult hit=world.rayTraceBlocks(eyes,center.add(normal.scale(.49)),false,true,false);
                if(hit!=null&&hit.typeOfHit==RayTraceResult.Type.BLOCK&&at.equals(hit.getBlockPos())&&hit.sideHit==dir){
                    found.add(new Face(at.toImmutable(),dir,center.add(normal.scale(.503))));
                    if(found.size()>=LIMIT)return found;
                    break;
                }
            }
        }
        return found;
    }

    @SubscribeEvent public static void render(RenderWorldLastEvent event){
        Minecraft mc=Minecraft.getMinecraft();
        if(!active(mc)||lastWorld!=mc.world||visible.isEmpty())return;
        RenderManager manager=mc.getRenderManager();
        double time=mc.world.getTotalWorldTime()+event.getPartialTicks();
        Vec3d eye=mc.player.getPositionEyes(event.getPartialTicks());
        boolean lit=GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean textured=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean blended=GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthWrite=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int srcRGB=GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
        int dstRGB=GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
        int srcAlpha=GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha=GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
        GlStateManager.disableLighting();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770,771,1,0);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(false);
        boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.disableCull();
        Tessellator tess=Tessellator.getInstance();
        BufferBuilder b=tess.getBuffer();
        b.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
        for(Face face:visible){
            if(face.origin.squareDistanceTo(eye)>RADIUS*RADIUS||!mc.world.isBlockLoaded(face.pos)
                    ||!mc.world.isBlockLoaded(face.pos.offset(face.dir))
                    ||!GoblinBrews.oreEyeTracks(mc.world.getBlockState(face.pos).getBlock())
                    ||!mc.world.isAirBlock(face.pos.offset(face.dir)))continue;
            Vec3d n=new Vec3d(face.dir.getDirectionVec());
            if(n.dotProduct(eye.subtract(face.origin))<=0)continue;
            Vec3d o=face.origin.addVector(-manager.viewerPosX,-manager.viewerPosY,-manager.viewerPosZ);
            Vec3d u=face.dir.getAxis()==EnumFacing.Axis.X?new Vec3d(0,0,1):new Vec3d(1,0,0);
            Vec3d v=face.dir.getAxis()==EnumFacing.Axis.Y?new Vec3d(0,0,1):new Vec3d(0,1,0);
            double pulse=.5+.5*Math.sin(time*.27+(face.pos.hashCode()&63)*.37);
            star(b,o,u,v,.10+.065*pulse,(int)(144+100*pulse));
            star(b,o.add(u.scale(.20)).add(v.scale(.22)),u,v,.045+.03*(1-pulse),(int)(110+75*(1-pulse)));
        }
        tess.draw();
        GlStateManager.tryBlendFuncSeparate(srcRGB,dstRGB,srcAlpha,dstAlpha);
        GlStateManager.depthMask(depthWrite);
        if(!depth)GlStateManager.disableDepth();
        if(cull)GlStateManager.enableCull();
        if(!blended)GlStateManager.disableBlend();
        if(textured)GlStateManager.enableTexture2D();
        if(lit)GlStateManager.enableLighting();
        GlStateManager.color(1,1,1,1);
    }

    private static void star(BufferBuilder b,Vec3d p,Vec3d u,Vec3d v,double size,int alpha){
        double inner=size*.22;
        Vec3d[] points={p.add(u.scale(size*.75)),p.add(u.scale(inner)).add(v.scale(inner)),p.add(v.scale(size)),
            p.add(u.scale(-inner)).add(v.scale(inner)),p.add(u.scale(-size*.75)),
            p.add(u.scale(-inner)).add(v.scale(-inner)),p.add(v.scale(-size)),p.add(u.scale(inner)).add(v.scale(-inner))};
        for(int i=0;i<points.length;i++){
            b.pos(p.x,p.y,p.z).color(255,246,188,alpha).endVertex();
            point(b,points[i],alpha);
            point(b,points[(i+1)%points.length],alpha);
        }
    }

    private static void point(BufferBuilder b,Vec3d p,int alpha){
        b.pos(p.x,p.y,p.z).color(255,187,68,alpha/2).endVertex();
    }
}
