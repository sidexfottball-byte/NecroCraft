package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.QueenBladeArt;
import studio.osx2.necrocraft.QueenBladeArt.Flash;

/** One transient batch of pixel facets; no vanilla particle sprites. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID, value=Side.CLIENT)
public final class QueenBladeLight {
    private static final List<QueenBladeLight> active = new ArrayList<>();
    private final Flash fx;
    private final long birth;
    private final int life;

    static {
        QueenBladeArt.draw = f -> {
            Minecraft mc=Minecraft.getMinecraft();
            mc.addScheduledTask(() -> {
                if(mc.world==null || mc.world.provider.getDimension()!=f.dim) return;
                if(f.kind==4 || f.kind==0) active.removeIf(q->q.fx.kind==0 && q.fx.owner==f.owner);
                if(active.size()>=64) active.remove(0);
                active.add(new QueenBladeLight(f,mc.world));
            });
        };
    }

    private QueenBladeLight(Flash f,World world) {
        fx=f; birth=world.getTotalWorldTime();
        life=f.kind==0?60:f.kind==1?21:f.kind==2?25:17;
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload event) {
        if(event.getWorld().isRemote) active.clear();
    }

    @SubscribeEvent public static void render(RenderWorldLastEvent event) {
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.world==null || active.isEmpty()) return;
        float pt=event.getPartialTicks();
        long tick=mc.world.getTotalWorldTime();
        active.removeIf(q->tick<q.birth || tick-q.birth>=q.life);
        if(active.isEmpty()) return;
        Tessellator tess=Tessellator.getInstance();
        BufferBuilder batch=tess.getBuffer();
        GlStateManager.pushMatrix();
        GlStateManager.translate(-mc.getRenderManager().viewerPosX,-mc.getRenderManager().viewerPosY,-mc.getRenderManager().viewerPosZ);
        boolean lighting=GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean alphaTest=GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        GlStateManager.disableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableAlpha();
        GlStateManager.enableBlend(); GlStateManager.blendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableCull(); GlStateManager.depthMask(false);
        batch.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);
        for(QueenBladeLight q:active) q.paint(batch,mc.world,pt,(tick-q.birth+pt)/q.life);
        tess.draw();
        GlStateManager.depthMask(true); GlStateManager.enableCull();
        GlStateManager.disableBlend(); GlStateManager.enableTexture2D();
        if(lighting) GlStateManager.enableLighting();
        if(alphaTest) GlStateManager.enableAlpha();
        GlStateManager.color(1,1,1,1);
        GlStateManager.popMatrix();
    }

    private static double clip(double x) { return Math.max(0,Math.min(1,x)); }
    private static double smooth(double x) { x=clip(x);return x*x*(3-2*x); }
    private static Vec3d radial(double angle,double r,double y) {
        return new Vec3d(r*Math.cos(angle),y,r*Math.sin(angle));
    }

    // A diamond-cut spike: four dark and four light facets, with a bright edge.
    private static void shard(BufferBuilder buf,Vec3d c,Vec3d direction,double r,int dark,int light,int alpha) {
        if(alpha<2 || direction.lengthVector()<.001 || r<.001) return;
        Vec3d axis=direction.normalize();
        Vec3d x=axis.crossProduct(Math.abs(axis.y)>.96?new Vec3d(1,0,0):new Vec3d(0,1,0)).normalize().scale(r);
        Vec3d z=axis.crossProduct(x);
        Vec3d tip=c.add(direction), heel=c.subtract(direction.scale(.46));
        Vec3d[] rim={c.add(x),c.add(z),c.subtract(x),c.subtract(z)};
        for(int i=0;i<4;i++) {
            Vec3d left=rim[i],right=rim[(i+1)&3];
            vertex(buf,tip,0,0,0,light,alpha);vertex(buf,left,0,0,0,i%2==0?light:dark,alpha);
            vertex(buf,heel,0,0,0,dark,alpha);vertex(buf,right,0,0,0,dark,alpha);
        }
    }

    private static final Vec3d Y=new Vec3d(0,1,0);

    private void paint(BufferBuilder buf,World world,float pt,double t) {
        Vec3d a=fx.a, b=fx.b;
        int alpha=(int)(225*smooth(t*10+.24)*smooth((1-t)*3.8));
        Entity e=world.getEntityByID(fx.owner);
        boolean close=e!=null && e==Minecraft.getMinecraft().getRenderViewEntity()
                && Minecraft.getMinecraft().gameSettings.thirdPersonView==0;
        if(fx.kind==0) {
            if(e==null || !e.isEntityAlive()) return;
            Vec3d base=e.getPositionEyes(pt).addVector(0,close?-1.03:-e.getEyeHeight()*.7,0);
            // Faceted carapace with copper-red seams; the centre of the first-person view stays clear.
            for(int i=0;i<8;i++) {
                double theta=Math.PI*i/4+1.6*t;
                double burst=1-smooth(t*4.8);
                double r=1.03+.035*Math.cos(12*t+i)+.25*burst;
                Vec3d rim=base.add(radial(theta+.32,r+.07,.23+.08*Math.sin(10*t+i)));
                double high=close?.13+.07*burst:.32+.32*burst;
                shard(buf,rim,radial(theta+.32,.10,high),.094,0x74072e,0xffcb77,alpha);
                for(int sign:new int[]{-1,1}) {
                    Vec3d wing=base.add(radial(theta+.32+sign*.225,r+.04,.10));
                    Vec3d tooth=wing.add(radial(theta+.32+sign*.75,.11,close?.09:.26));
                    strip(buf,wing,rim,Y,.082,0xff343b,alpha);
                    strip(buf,tooth,rim,Y,.018,0xffda87,alpha);
                    if(!close) shard(buf,wing,radial(theta+.32,.10,-.31),.092,0x8c0924,0xff4a2d,alpha);
                }
                if(burst>0) {
                    Vec3d spark=base.add(radial(theta+.32,1.04+1.25*(1-burst),-.25+.30*burst));
                    shard(buf,spark,radial(theta+.32,.23,.08),.06,0xff4326,0xffd784,(int)(alpha*burst));
                }
                Vec3d prev=null;
                for(int j=0;j<=8;j++) {
                    double u=j/8., hump=Math.sin(Math.PI*u);
                    Vec3d v=base.add(radial(theta+.64*u,r+.07*hump,.08*Math.sin(10*t+i)+.30*hump));
                    if(prev!=null) {
                        strip(buf,prev,v,new Vec3d(0,1,0),.12*hump+.03,0xa41f39,alpha/2);
                        strip(buf,prev,v,new Vec3d(0,1,0),.022,0xff5564,alpha);
                    }
                    if(j==4) facet(buf,v,.043,.081,0xffdc99,alpha);
                    prev=v;
                }
            }
        } else if(fx.kind==1) {
            // Trails converge on the moving caster instead of piling 38 facets onto a single point.
            if(e!=null && e.isEntityAlive()) b=e.getPositionEyes(pt).addVector(0,close?-1.1:-e.height*.35,0);
            Vec3d d=b.subtract(a), side=d.crossProduct(new Vec3d(0,1,0)).normalize();
            double phase=a.x*2+a.z;
            // Each hit opens a six-leaf pod, then its core races down the siphon.
            double bloom=Math.sin(Math.PI*clip(t*1.35));
            for(int i=0;i<6;i++) {
                double angle=phase+i*Math.PI/3+t*2;
                Vec3d bud=a.add(radial(angle,.33+.17*bloom,-.17+.19*bloom));
                shard(buf,bud,radial(angle,.27*bloom,.39*bloom),.116*bloom,0x146e52,0xc0ff29,alpha);
                Vec3d seed=bud.add(radial(angle,.26*bloom,.42*bloom));
                facet(buf,seed,.045*bloom,.065*bloom,0xfff8a2,(int)(alpha*bloom));
            }
            Vec3d prev=null;
            for(int j=0;j<=20;j++) {
                double k=j/20., u=clip(t*1.45-k*.46);
                double arc=Math.sin(Math.PI*u);
                Vec3d v=a.add(d.scale(u)).add(side.scale(.27*arc*Math.cos(phase+u*7)))
                    .addVector(0,.35*arc+.13*Math.cos(phase+u*9)*arc,0);
                if(prev!=null && u>0 && u<1) {
                    strip(buf,prev,v,new Vec3d(0,1,0),.04*(1-k)+.008,0xb3ed3a,(int)(alpha*(1-k)));
                    if(j==2 || j==11) shard(buf,v,d.normalize().scale(.14),.078,0x51b215,0xffffaa,alpha);
                    Vec3d twine=side.scale(.094*arc*Math.sin(u*19)).addVector(0,.084*arc*Math.cos(u*19),0);
                    strip(buf,prev.add(twine),v.add(twine),Y,.017,0x61ffc1,(int)(alpha*(1-k)));
                }
                prev=v;
            }
            for(int n=0;n<6;n++) {
                double k=smooth(t*2.7), angle=n*Math.PI/3+phase+k;
                facet(buf,a.add(radial(angle,.12+.46*k,.4*k)),.06,.08,0xa0e341,(int)(alpha*(1-k)));
            }
        } else if(fx.kind==2) {
            // Lift only the art above the closest supporting surface. The actual hit stays server-side.
            net.minecraft.util.math.RayTraceResult floor=world.rayTraceBlocks(
                a.addVector(0,.15,0),a.addVector(0,-1.55,0),false,true,false);
            if(floor!=null) a=a.addVector(0,Math.max(0,1.52-(a.y-floor.hitVec.y)),0);
            // A dark aperture and orbiting teeth collapse into a flash at the focal point.
            Vec3d normal=fx.b.normalize();
            Vec3d x=normal.crossProduct(Math.abs(normal.y)>.97?new Vec3d(1,0,0):Y).normalize();
            Vec3d y=x.crossProduct(normal).normalize();
            Vec3d hub=a.addVector(0,-.32,0);
            double radius=(.39+.65*(1-smooth(t*1.38)))*smooth(t*7+.18);
            Vec3d prevEdge=null;
            for(int j=0;j<=32;j++) {
                double angle=2*Math.PI*j/32+4.4*t;
                Vec3d spoke=x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
                Vec3d edge=hub.add(spoke.scale(radius));
                if(prevEdge!=null) {
                    strip(buf,prevEdge,edge,spoke,.114,0x390766,alpha);
                    strip(buf,prevEdge,edge,spoke,.036,0xe696ff,alpha);
                }
                if(j%4==0 && j<32) {
                    shard(buf,edge,spoke.scale(.24+.08*Math.sin(t*20)),.095,0x982aff,0xffe6ff,alpha);
                    Vec3d satellite=edge.add(spoke.scale(.48*(1-t)));
                    facet(buf,satellite,.045,.066,0x67d9ff,alpha);
                }
                prevEdge=edge;
            }
            double flash=Math.pow(Math.sin(Math.PI*t),6);
            shard(buf,hub,y.scale(.30+.43*flash),.13+.095*flash,0x21033f,0xee83ff,alpha);
            strip(buf,hub.subtract(x.scale(.74*flash)),hub.add(x.scale(.74*flash)),y,.03,0xffffff,alpha);
            // A tightening knot anchored to the point of attraction.
            for(int i=0;i<4;i++) {
                Vec3d prev=null;
                for(int j=0;j<=20;j++) {
                    double u=j/20., angle=i*Math.PI/2+4*t-1.6*u;
                    double r=.12+(1-smooth(t))*(.4+3.38*u);
                    Vec3d v=a.add(radial(angle,r,-.44-.41*u+.34*Math.cos(angle+t*6)));
                    if(prev!=null) strip(buf,prev,v,new Vec3d(0,1,0),.10-.076*u,
                        j<7?0xf9d9ff:0xb978ff,(int)(alpha*(1-u*.74)));
                    if(j%5==1) facet(buf,v,.034,.06,0xdeafff,alpha);
                    prev=v;
                }
                double k=1-smooth(t);
                facet(buf,a.add(radial(i*Math.PI/2+t*5,.26*k,-.50)),.06,.34*k,0xd78aff,alpha);
            }
        } else {
            Vec3d ray=b.subtract(a);
            double distance=ray.lengthVector();
            if(distance<.08) return;
            Vec3d dir=ray.normalize();
            Vec3d side=dir.crossProduct(Math.abs(dir.y)>.97?new Vec3d(1,0,0):new Vec3d(0,1,0)).normalize();
            Vec3d up=side.crossProduct(dir).normalize();
            // Two continuous edges frame the sight line. Cut away the camera end of short slashes.
            double from=close?Math.min(.86,.95/distance):.025;
            double front=smooth(t*3.4), retreat=smooth((t-.36)*1.5);
            if(front<=from) return;
            // Paired scythes open away from the sight line; the red counter has shorter angular fangs.
            boolean counter=fx.kind==4;
            int edge=counter?0xffba70:0xc2ffff, flank=counter?0xf62623:0x4351ed;
            double size=Math.min(1,distance/3.2)*Math.sin(Math.PI*t);
            Vec3d focus=a.add(ray.scale(.42+.40*smooth(t*1.7)));
            for(int sign:new int[]{-1,1}) {
                Vec3d tail=null;
                for(int j=0;j<=18;j++) {
                    double u=j/18., curve=Math.sin(Math.PI*u);
                    double rise=(u-.5)*(counter?1.38:2.06);
                    Vec3d v=focus.add(side.scale(sign*size*(.16+.63*curve+.23*rise)))
                        .add(up.scale(size*rise)).add(dir.scale(.46*curve));
                    if(tail!=null) {
                        strip(buf,tail,v,side,.135*size*curve,flank,alpha);
                        strip(buf,tail,v,side,.042*size*curve,edge,alpha);
                    }
                    if(j%5==2) {
                        Vec3d splinter=v.add(side.scale(sign*t*.64));
                        shard(buf,splinter,side.scale(sign*.29*size).add(up.scale(rise*.16)),.052*size,flank,edge,alpha);
                    }
                    tail=v;
                }
            }
            for(int sign:new int[]{-1,1}) {
                Vec3d prev=null;
                for(int i=0;i<=28;i++) {
                    double k=i/28., u=from+(front-from)*(retreat+(1-retreat)*k);
                    double curve=Math.sin(Math.PI*k)*(.14+.24*Math.sin(t*Math.PI));
                    Vec3d v=a.add(ray.scale(u)).add(side.scale(sign*(curve+.08)))
                        .add(up.scale((fx.kind==4?.28:-.24)*Math.sin(Math.PI*u)));
                    if(prev!=null) {
                        strip(buf,prev,v,up,.035+.22*curve,fx.kind==4?0xf93d42:0x6778ef,alpha/2);
                        strip(buf,prev,v,up,.013+.055*curve,fx.kind==4?0xffbe88:0xd9fcff,alpha);
                    }
                    if(i%6==4) facet(buf,v,.027,.049,fx.kind==4?0xff9871:0xaccaff,alpha);
                    prev=v;
                }
            }
        }
    }

    private static void strip(BufferBuilder buf,Vec3d a,Vec3d b,Vec3d normal,double half,int c,int alpha) {
        Vec3d n=normal.scale(half);
        vertex(buf,a,-n.x,-n.y,-n.z,c,alpha);vertex(buf,a,n.x,n.y,n.z,c,alpha);
        vertex(buf,b,n.x,n.y,n.z,c,alpha);vertex(buf,b,-n.x,-n.y,-n.z,c,alpha);
    }

    private static void facet(BufferBuilder buf,Vec3d v,double r,double h,int color,int alpha) {
        for(int i=0;i<2;i++) {
            double x=i==0?r:0,z=i==1?r:0;
            vertex(buf,v,-x,-h,-z,color,alpha); vertex(buf,v,x,-h,z,color,alpha);
            vertex(buf,v,x,h,z,color,alpha); vertex(buf,v,-x,h,-z,color,alpha);
        }
    }

    private static void vertex(BufferBuilder buf,Vec3d v,double x,double y,double z,int c,int alpha) {
        buf.pos(v.x+x,v.y+y,v.z+z).color(c>>16,c>>8&255,c&255,alpha).endVertex();
    }
}
