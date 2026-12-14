package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.GateRules;
import static java.lang.Math.*;

/** Local presentation only. Nothing here creates a gate, charges the player or alters a block. */
@Mod.EventBusSubscriber(modid="necrocraft", value=Side.CLIENT)
public final class RunePortalRitualFx {
    private static final List<RunePortalRitualFx> ACTIVE=new ArrayList<>();
    private static World world;
    private static final int END=40;
    private static final int[][] SIGILS={
        {4,10,17,10,4,4,4}, {17,10,4,4,14,4,4}, {4,6,5,4,20,12,4},
        {4,10,17,21,17,10,4}, {8,4,2,31,8,4,2}, {4,14,21,4,21,14,4}
    };
    private final BlockPos stone,portal;
    private final long start;
    private final double size,sideX,sideZ;
    private final int color,light;
    private double ux,uz,upX,upY,upZ;
    private RunePortalRitualFx(BlockPos source,BlockPos target,int rank,int facing,long tick){
        stone=source.toImmutable();portal=target.toImmutable();start=tick;
        size=1+.09*rank;color=GateRules.COLORS[rank];light=0x808080+((color&0xfefefe)>>>1);
        EnumFacing dir=EnumFacing.getHorizontal(facing&3);
        sideX=dir.getFrontOffsetZ();sideZ=-dir.getFrontOffsetX();
    }

    /** Called once on the client thread after a successful purchase. */
    public static void begin(int dimension,BlockPos stone,BlockPos portal,int rank,int facingIndex){
        World current=Minecraft.getMinecraft().world;
        if(current==null||current.provider.getDimension()!=dimension||stone==null||portal==null
                ||rank<0||rank>=GateRules.COLORS.length)return;
        if(current!=world){ACTIVE.clear();world=current;}
        ACTIVE.removeIf(f->f.portal.equals(portal));
        if(ACTIVE.size()>=16)ACTIVE.remove(0);
        ACTIVE.add(new RunePortalRitualFx(stone,portal,rank,facingIndex,current.getTotalWorldTime()));
    }
    private static double ease(double x){
        x=max(0,min(1,x));return x*x*x*(10+x*(6*x-15));
    }
    private static double opening(double age){return ease((age-15)/21);}
    public static boolean isShowing(){
        if(world==null||Minecraft.getMinecraft().world!=world)return false;
        long tick=world.getTotalWorldTime();
        for(RunePortalRitualFx fx:ACTIVE)if(tick>=fx.start&&tick-fx.start<END)return true;
        return false;
    }

    public static float openingScale(Entity portal,float partialTicks){
        if(ACTIVE.isEmpty()||portal==null||world!=portal.world)return 1;
        for(RunePortalRitualFx effect:ACTIVE){
            BlockPos p=effect.portal;
            if(abs(p.getX()+.5-portal.posX)>.48||abs(p.getZ()+.5-portal.posZ)>.48
                    ||abs(p.getY()-portal.getEntityBoundingBox().minY)>.48)continue;
            double age=world.getTotalWorldTime()-effect.start+partialTicks;
            if(age>=0&&age<END)return (float)opening(age);
        }
        return 1;
    }
    @SubscribeEvent public static void unload(WorldEvent.Unload event){
        if(event.getWorld()==world){ACTIVE.clear();world=null;}
    }
    @SubscribeEvent public static void render(RenderWorldLastEvent event){
        Minecraft mc=Minecraft.getMinecraft();
        if(world==null||mc.world!=world||ACTIVE.isEmpty())return;
        long tick=world.getTotalWorldTime();
        ACTIVE.removeIf(f->tick<f.start||tick-f.start>=END);
        if(ACTIVE.isEmpty())return;
        RenderManager camera=mc.getRenderManager();
        Tessellator tess=Tessellator.getInstance();
        BufferBuilder b=tess.getBuffer();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
        try{
            GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            b.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
            for(RunePortalRitualFx fx:ACTIVE){
                fx.draw(b,tick-fx.start+event.getPartialTicks(),camera.viewerPosX,camera.viewerPosY,camera.viewerPosZ,
                        toRadians(camera.playerViewY),toRadians(camera.playerViewX));
            }
            tess.draw();
        }finally{GL11.glPopAttrib();}
    }

    private static void vertex(BufferBuilder b,double x,double y,double z,int rgb,int a){
        b.pos(x,y,z).color((rgb>>16)&255,(rgb>>8)&255,rgb&255,a).endVertex();
    }
    // Pixel glyphs face the actual camera, including third-person and overhead views.
    private void pixel(BufferBuilder b,double x,double y,double z,double r,int rgb,double opacity){
        int a=(int)min(255,opacity);
        if(a<=0||r<=0)return;
        double dx=ux*r,dz=uz*r,hx=upX*r,hy=upY*r,hz=upZ*r;
        vertex(b,x-dx-hx,y-hy,z-dz-hz,rgb,a);vertex(b,x+dx-hx,y-hy,z+dz-hz,rgb,a);
        vertex(b,x+dx+hx,y+hy,z+dz+hz,rgb,a);vertex(b,x-dx+hx,y+hy,z-dz+hz,rgb,a);
    }
    private void rune(BufferBuilder b,int index,double x,double y,double z,double r,double fade){
        if(fade<.005)return;
        int[] rows=SIGILS[index%SIGILS.length];
        pixel(b,x,y,z,3.8*r,color,22*fade);
        for(int i=0;i<7;i++)for(int j=0;j<5;j++)if((rows[i]&(1<<j))!=0){
            double h=(3-i)*r,w=(j-2)*r;
            pixel(b,x+ux*w+upX*h,y+upY*h,z+uz*w+upZ*h,.53*r,i<3?light:color,246*fade);
        }
    }
    private void arc(BufferBuilder b,double x,double y,double z,double rx,double ry,
                     double a,double d,double w,int col,double alpha){
        int opacity=(int)min(255,alpha);
        if(opacity<1)return;
        double ca=cos(a),sa=sin(a),cd=cos(d),sd=sin(d);
        vertex(b,x+ux*ca*(rx-w),y+sa*(ry-w),z+uz*ca*(rx-w),col,opacity);
        vertex(b,x+ux*ca*(rx+w),y+sa*(ry+w),z+uz*ca*(rx+w),col,opacity);
        vertex(b,x+ux*cd*(rx+w),y+sd*(ry+w),z+uz*cd*(rx+w),col,opacity);
        vertex(b,x+ux*cd*(rx-w),y+sd*(ry-w),z+uz*cd*(rx-w),col,opacity);
    }

    private void draw(BufferBuilder b,double t,double vx,double vy,double vz,double yaw,double pitch){
        ux=cos(yaw);uz=sin(yaw);upX=-uz*sin(pitch);upY=cos(pitch);upZ=ux*sin(pitch);
        double x=stone.getX()+.5-vx,y=stone.getY()+2.21-vy,z=stone.getZ()+.5-vz;
        double px=portal.getX()+.5-vx,py=portal.getY()+1.6*size-vy,pz=portal.getZ()+.5-vz;
        double dx=px-x,dy=py-y,dz=pz-z;
        double charge=ease(t/4)*(1-ease((t-8)/9));
        if(charge>0){
            for(int i=0;i<16;i++){
                double a=i*PI/8+t*.18,r=.48-.39*ease(t/13);
                pixel(b,x+r*cos(a),y+.08+.15*sin(a*2)+.18*ease(t/9),z+r*sin(a),.024,color,188*charge);
            }
            rune(b,0,x,y+.31,z,.059,charge);
        }
        // Three braided trails; fixed phase offsets make even slow-motion playback deterministic.
        double height=min(1.05,.20*sqrt(dx*dx+dz*dz));
        for(int strand=0;strand<3;strand++){
            double head=(t-2-2.15*strand)/14;
            for(int i=0;i<48;i++){
                double u=head-.0105*i;
                if(u<0||u>1)continue;
                double travel=u*u*(3-2*u),w=sin(PI*travel),a=2*PI*strand/3+u*7.1+t*.127;
                double lateral=w*(.19*cos(a)+.11*sin(PI*travel));
                double xx=x+dx*travel+sideX*lateral,zz=z+dz*travel+sideZ*lateral;
                double yy=y+.27+(dy-.27)*travel+w*(height+.16*sin(a));
                double fade=(1-ease(i/48.))*ease(u/.08)*(1-ease((u-.92)/.08));
                if(i==0)rune(b,1+strand,xx,yy,zz,.045,fade);
                else if(i%2==0||strand==0){
                    double s=(.013+.011*(1-i/48.))*(strand==0?1.12:.87);
                    pixel(b,xx,yy,zz,s*2.7,color,33*fade);
                    pixel(b,xx,yy,zz,s,i%6==0?light:color,221*fade);
                }
            }
        }
        if(t<=14||t>=END)return;
        // A spark forks at the lower cusp. Both arcs meet overhead as the portal unfurls.
        double birth=ease((t-14)/6),fade=birth*(1-ease((t-30)/10));
        double reach=ease((t-14)/15),spread=ease((t-14)/19),oval=opening(t);
        double rx=size*(.09+1.29*spread),ry=size*(.12+1.75*spread);
        double base=py-(1-spread)*.12;
        pixel(b,px,py,pz,.114*birth,light,192*birth*(1-ease((t-18)/6)));
        for(int sign=-1;sign<=1;sign+=2){
            for(int j=0;j<40;j++){
                double a=-PI/2+sign*PI*reach*j/40,d=-PI/2+sign*PI*reach*(j+1)/40;
                double w=(.012+.006*sin(j*.64+t*.46))*size;
                arc(b,px,base,pz,rx,ry,a,d,w*3.35,color,41*fade);
                arc(b,px,base,pz,rx,ry,a,d,w, j%5==1?light:color,207*fade);
                if(j%4==0)arc(b,px,base,pz,rx*1.065,ry*1.046,a,d,.012*size,color,157*fade);
            }
            double a=-PI/2+sign*PI*reach;
            pixel(b,px+ux*rx*cos(a),base+ry*sin(a),pz+uz*rx*cos(a),.047*size,light,245*fade);
        }
        for(int i=0;i<10;i++){
            double a=PI*(i+.5)/5+.23*(1-oval);
            if(abs(sin(a))>.96)continue;
            double radius=.19*size*spread;
            double xx=(rx+radius)*cos(a);
            rune(b,i,px+ux*xx,base+(ry+radius)*sin(a),pz+uz*xx,.045*size,
                    fade*ease((t-19-(i%3)*1.24)/5));
        }
        for(int j=0;j<27;j++){
            double u=(t-23-(j%7)*.81)/12;
            if(u<=0||u>=1)continue;
            double a=j*2.39996+.15*u,xx=(rx+.36*u)*cos(a),yy=base+(ry+.18*u)*sin(a)+.44*u;
            pixel(b,px+ux*xx,yy,pz+uz*xx,.018*size, j%3==0?light:color,180*sin(PI*u)*fade);
        }
    }
}

