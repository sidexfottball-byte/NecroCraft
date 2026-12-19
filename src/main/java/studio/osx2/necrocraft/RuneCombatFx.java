package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.ArrayDeque;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/** Procedural meshes only; this channel has no serverbound message. */
final class RuneCombatFx {
    private static final int BLOOD=0, FROST=1, FLAME=2, THORNS=3, THUNDER=4, SHAPE=5;
    private static final SimpleNetworkWrapper NET=NetworkRegistry.INSTANCE.newSimpleChannel("necro_rune_fx");
    private static boolean registered;

    static void register() {
        if (registered) return;
        NET.registerMessage(Handler.class, Wire.class, 0, Side.CLIENT);
        registered=true;
    }

    private static Vec3d center(Entity e) {
        return new Vec3d(e.posX,e.posY+e.height*.58,e.posZ);
    }

    static void blood(WorldServer world, EntityLivingBase victim, EntityPlayerMP owner, boolean plated) {
        // the thread follows both bodies: the owner's id is the seed slot, the victim's id sits above the rune number
        send(world,new Wire(SHAPE,RuneShapes.life(RuneShapes.BLOOD),owner.getEntityId(),RuneShapes.BLOOD|victim.getEntityId()<<4,
                center(victim),center(owner),0,plated));
    }
    /** A rune's own picture (see {@link RuneShapes}); {@code a} is the place, {@code delay} waits that many ticks first. */
    static void shape(WorldServer world,int rune,boolean plated,int seed,Vec3d a,Vec3d b,int delay) {
        send(world,new Wire(SHAPE,RuneShapes.life(rune),seed,rune,a,b,Math.max(0,Math.min(delay,8)),plated));
    }
    static void frost(WorldServer world, EntityLivingBase victim) {
        send(world,new Wire(FROST,16,victim.getEntityId(),-1,
                new Vec3d(victim.posX,victim.posY,victim.posZ),Vec3d.ZERO,0,false));
    }
    static void frostAt(WorldServer world, Vec3d ground,float fallHeight) {
        send(world,new Wire(FROST,16,-1,-1,ground,Vec3d.ZERO,fallHeight,true));
    }
    static void flame(WorldServer world, EntityLivingBase victim,int durationTicks) {
        flame(world,victim,durationTicks,null);
    }
    static void flame(WorldServer world, EntityLivingBase victim,int durationTicks,EntityLivingBase origin) {
        Vec3d from=origin!=null?center(origin):Vec3d.ZERO;
        boolean link=durationTicks>0 && origin!=null && origin!=victim && origin.world==world
            && center(victim).squareDistanceTo(from)<=16*16;
        send(world,new Wire(FLAME,Math.max(0,Math.min(durationTicks,60)),victim.getEntityId(),link?origin.getEntityId():-1,center(victim),link?from:Vec3d.ZERO,
                (float)Math.max(.27, Math.min(1.2,victim.width*.59)),false));
    }
    /** One stroke of the Thunder rune: {@code a} is the ground (or the start of a chain link), {@code b} the sky (or its end). */
    static void thunder(WorldServer world,Vec3d a,Vec3d b,int style,boolean plated,int seed,int delay) {
        send(world,new Wire(THUNDER,ThunderShape.LIFE,seed,Math.max(0,Math.min(delay,60)),a,b,style,plated));
    }
    static void thorns(WorldServer world,Vec3d ground,float radius,int durationTicks,boolean burst) {
        send(world,new Wire(THORNS,Math.max(1,Math.min(durationTicks,80)),-1,-1,ground,Vec3d.ZERO,
                Math.max(.35f,Math.min(radius,8f)),burst));
    }
    private static void send(WorldServer world,Wire effect) {
        if (!registered || !effect.valid()) return;
        effect.dimension=world.provider.getDimension();
        NET.sendToAllAround(effect,new NetworkRegistry.TargetPoint(effect.dimension,effect.a.x,effect.a.y,effect.a.z,48));
    }

    public static final class Wire implements IMessage {
        private int kind,ticks,source,target,dimension;
        private Vec3d a=Vec3d.ZERO,b=Vec3d.ZERO;
        private float radius;
        private boolean burst;
        public Wire() {}
        private Wire(int kind,int ticks,int source,int target,Vec3d a,Vec3d b,float radius,boolean burst) {
            this.kind=kind; this.ticks=ticks; this.source=source; this.target=target;
            this.a=a; this.b=b; this.radius=radius; this.burst=burst;
        }
        @Override public void toBytes(ByteBuf out) {
            out.writeByte(kind).writeByte(ticks).writeInt(source).writeInt(target).writeInt(dimension);
            out.writeDouble(a.x).writeDouble(a.y).writeDouble(a.z);
            out.writeDouble(b.x).writeDouble(b.y).writeDouble(b.z);
            out.writeFloat(radius).writeBoolean(burst);
        }
        @Override public void fromBytes(ByteBuf in) {
            kind=in.readUnsignedByte(); ticks=in.readUnsignedByte(); source=in.readInt(); target=in.readInt(); dimension=in.readInt();
            a=new Vec3d(in.readDouble(),in.readDouble(),in.readDouble());
            b=new Vec3d(in.readDouble(),in.readDouble(),in.readDouble());
            radius=in.readFloat(); burst=in.readBoolean();
        }
        private static boolean pos(Vec3d v) {
            return Math.abs(v.x)<=3.1e7 && Math.abs(v.y)<=4096 && Math.abs(v.z)<=3.1e7;
        }
        private boolean valid() {
            return kind>=BLOOD && kind<=SHAPE && (kind!=SHAPE || (target&15)<RuneShapes.KINDS && target>=0) && ticks>=(kind==FLAME?0:1) && ticks<=80 && radius>=0 && radius<=8f
                    && pos(a) && pos(b) && (kind!=BLOOD || a.squareDistanceTo(b)<=48*48);
        }
    }

    public static final class Handler implements IMessageHandler<Wire,IMessage> {
        @Override public IMessage onMessage(Wire wire,MessageContext ctx) {
            if (ctx.side==Side.CLIENT && wire.valid()) Client.schedule(wire);
            return null;
        }
    }

    @SideOnly(Side.CLIENT)
    @Mod.EventBusSubscriber(value=Side.CLIENT, modid="necrocraft")
    public static final class Client {
        private static final ArrayDeque<Fx> ACTIVE=new ArrayDeque<>();
        private static net.minecraft.client.multiplayer.WorldClient current;
        private static final class Fx {
            final Wire p;
            final long start;
            final Vec3d[] impacts;
            Fx(Wire p,long start) { this.p=p; this.start=start; this.impacts=p.kind==FROST?new Vec3d[5]:null; }
        }
        static void schedule(Wire p) {
            Minecraft mc=Minecraft.getMinecraft();
            mc.addScheduledTask(()->{
                sync(mc);
                if (current==null || current.provider.getDimension()!=p.dimension) return;
                if (p.kind==FLAME) {
                    ACTIVE.removeIf(fx->fx.p.kind==FLAME && fx.p.source==p.source);
                    if (p.ticks==0) return;
                }
                if (ACTIVE.size()>=64) ACTIVE.removeFirst();
                ACTIVE.addLast(new Fx(p,current.getTotalWorldTime()));
            });
        }
        private static void sync(Minecraft mc) {
            if (mc.world!=current) { ACTIVE.clear(); current=mc.world; }
        }
        @SubscribeEvent public static void draw(RenderWorldLastEvent evt) {
            Minecraft mc=Minecraft.getMinecraft(); sync(mc);
            Entity camera=mc.getRenderViewEntity();
            if (current==null || camera==null || ACTIVE.isEmpty()) return;
            float q=Math.max(0f,Math.min(1f,evt.getPartialTicks()));
            long tick=current.getTotalWorldTime();
            for (Iterator<Fx> it=ACTIVE.iterator();it.hasNext();) {
                Fx fx=it.next();
                if (tick<fx.start || tick-fx.start>=fx.p.ticks+(fx.p.kind==FROST?5:fx.p.kind==THUNDER?fx.p.target:fx.p.kind==SHAPE?(int)fx.p.radius:0)) it.remove();
            }
            if (ACTIVE.isEmpty()) return;
            Vec3d eye=new Vec3d(camera.lastTickPosX+(camera.posX-camera.lastTickPosX)*q,
                    camera.lastTickPosY+(camera.posY-camera.lastTickPosY)*q,camera.lastTickPosZ+(camera.posZ-camera.lastTickPosZ)*q);
            BufferBuilder bb=Tessellator.getInstance().getBuffer();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT);
            try {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glDepthMask(false);
                boolean ice=false;
                for (Fx fx:ACTIVE) {
                    if (fx.p.a.squareDistanceTo(eye)>64*64) continue;
                    ice|=fx.p.kind==FROST;
                }
                // Opaque ice must occlude its own rear facets before the normal translucent pass.
                if (ice) {
                    GL11.glDepthMask(true);
                    bb.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
                    for (Fx fx:ACTIVE)
                        if (fx.p.kind==FROST && fx.p.a.squareDistanceTo(eye)<=64*64)
                            frostMesh(bb,fx,tick-fx.start+q,eye,q,true);
                    Tessellator.getInstance().draw();
                    GL11.glDepthMask(false);
                }
                bb.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
                for (Fx fx:ACTIVE) {
                    if (fx.p.a.squareDistanceTo(eye)>64*64) continue;
                    mesh(bb,fx,tick-fx.start+q,eye,q);
                }
                Tessellator.getInstance().draw();
            } finally { GL11.glPopAttrib(); }
        }
        private static Vec3d track(int id,Vec3d fallback,float q,boolean feet) {
            Entity e=current.getEntityByID(id);
            if (e==null || e.isDead) return fallback;
            Vec3d v=new Vec3d(e.lastTickPosX+(e.posX-e.lastTickPosX)*q,
                e.lastTickPosY+(e.posY-e.lastTickPosY)*q+(feet?0:e.height*.58),
                e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*q);
            return v.squareDistanceTo(fallback)<=24*24?v:fallback;
        }
        private static void mesh(BufferBuilder bb,Fx fx,float time,Vec3d eye,float q) {
            Wire p=fx.p;
            float t=time/p.ticks;
            if (p.kind==BLOOD) {
                Vec3d a=track(p.source,p.a,q,false), owner=track(p.target,p.b,q,false);
                Vec3d toward=a.subtract(owner);
                Vec3d b=owner.add(toward.normalize().scale(Math.min(.64,toward.lengthVector()*.25))).addVector(0,.14,0);
                double head=smooth((t-.02)/.70), tail=smooth((t-.27)/.69);
                for (int i=0;i<18;i++) {
                    double f=i/18., g=(i+1)/18., u=tail+(head-tail)*f, v=tail+(head-tail)*g;
                    Vec3d from=arc(a,b,u,time).subtract(eye), to=arc(a,b,v,time).subtract(eye);
                    Vec3d side=to.subtract(from).crossProduct(from.add(to)).normalize();
                    if (side.lengthSquared()<.01) side=new Vec3d(0,1,0);
                    double body=smooth(f*4)*smooth((1-f)*4)*smooth(t*9)*smooth((1-t)*7);
                    ribbon(bb,from,to,side.scale(.026+.013*body),0x68102a,(int)(215*body));
                    ribbon(bb,from,to,side.scale(.010+.007*body),0xc33649,(int)(243*body));
                }
                // The clot leads the original thread along the very same moving arc.
                if (t < .75) {
                    Vec3d clot=arc(a,b,head,time).subtract(eye);
                    double grow=smooth(t/.10), settle=smooth((t-.10)/.52);
                    double fade=grow*smooth((.75-t)/.14)*smooth((clot.lengthVector()-.36)/.48);
                    double w=(.077-.024*settle)*grow;
                    bloodCube(bb,clot,w,.47+2.5*t,0xbf2944,(int)(220*fade));
                }
                if (t>.67) {
                    double drift=(t-.67)/.33;
                    for (int i=0;i<3;i++) {
                        double angle=.65+i*2.0944;
                        double spread=.026+.13*drift;
                        Vec3d fleck=arc(a,b,head,time).subtract(eye).addVector(
                            Math.cos(angle)*spread,.018+drift*(.10+i*.016),Math.sin(angle)*spread);
                        double fade=Math.sin(Math.PI*drift)*smooth((fleck.lengthVector()-.36)/.48);
                        bloodCube(bb,fleck,.018*(1-.55*drift),angle,0xc13e53,(int)(153*fade));
                    }
                }
                if (t>.65) {
                    double r=(t-.65)/.35, size=.09+.26*r;
                    Vec3d c=b.subtract(eye), up=new Vec3d(0,1,0), across=up.crossProduct(c).normalize();
                    if (across.lengthSquared()<.01) across=new Vec3d(1,0,0);
                    pulse(bb,c,up,across,size,0xb82c46,(int)(140*Math.sin(Math.PI*r)));
                }
            } else if (p.kind==FROST) {
                // Validate the visual input here without changing the private wire layout.
                if (p.radius>=0) frostMesh(bb,fx,time,eye,q,false);
            } else if (p.kind==FLAME) {
                flameMesh(bb,p,time,eye,q);
            } else if (p.kind==THUNDER) {
                thunderMesh(bb,p,time,eye);
            } else if (p.kind==SHAPE) {
                shapeMesh(bb,p,time,eye,q);
            } else {
                Vec3d a=p.a.subtract(eye).addVector(0,.045,0);
                boolean wide=p.radius>3;
                if (!p.burst) {
                    double radius=wide?p.radius-.047:(Math.min(3,p.radius)-.047)*(.92+.08*Math.sin(time*.63));
                    int segments=wide?52:40;
                    for (int i=0;i<segments;i++) {
                        double u=wide?i*2*Math.PI/segments:i*Math.PI/20,
                               v=wide?(i+1)*2*Math.PI/segments:(i+1)*Math.PI/20;
                        Vec3d x=a.addVector(Math.cos(u)*radius,0,Math.sin(u)*radius);
                        Vec3d y=a.addVector(Math.cos(v)*radius,0,Math.sin(v)*radius);
                        ribbon(bb,x,y,new Vec3d(Math.cos((u+v)/2)*.047,0,Math.sin((u+v)/2)*.047),
                            0x907d73,177);
                    }
                } else {
                    double rise=smooth(time/3), fall=smooth((p.ticks-time)/5);
                    double area=wide?p.radius:Math.min(3,p.radius);
                    thornsGrit(bb,a,area,time,p.ticks);
                    if (wide && time>=0 && time<9) {
                        for (int i=0;i<8;i++) {
                            double u=(time-(i%4)*.36)/7.4;
                            if (u<=0 || u>=1) continue;
                            double angle=i*Math.PI/4+.19*Math.sin(i*2.51);
                            double r=area-.35-.40*(1-u)*(1-u);
                            Vec3d grain=a.addVector(Math.cos(angle)*r,.025+.064*Math.sin(u*Math.PI),Math.sin(angle)*r);
                            thornsChip(bb,grain,angle,.039+(i%3)*.012,.052,
                                (int)(189*Math.sin(u*Math.PI)),i+9);
                        }
                    }
                    int count=wide?Math.min(26,(int)(area*6.5)):Math.min(18,Math.max(7,(int)(area*5)));
                    for (int i=0;i<count;i++) {
                        double angle=i*2.399963, r=Math.max(0,area-.38)*Math.sqrt((i+.45)/count);
                        double height=(.72+(i%5)*.32)*rise*fall;
                        Vec3d x=a.addVector(Math.cos(angle)*r,0,Math.sin(angle)*r);
                        // The broad fractured foot stays charcoal; upper planes pick up a cool ash rim.
                        column(bb,x,angle,height,new double[]{.23,.175,.12,.078,.034},
                            new double[]{.19,.22,.23,.21,.15},1,245,i*17);
                    }
                }
            }
        }
        /** A short, broken front of grit, not a second telegraph or damage boundary. */
        private static void thornsGrit(BufferBuilder bb,Vec3d ground,double area,float time,int life) {
            // Stagger falloff and endpoint by grain so the front never forms a continuous ring.
            // Fixed geometry budget: at most 32 cuboids, independent of players and frame rate.
            double cutoff=Math.min(10.,life);
            if (time<0 || time>=cutoff) return;
            for (int i=0;i<32;i++) {
                double start=(i*13%17)*.086;
                double travel=(time-start)/(5.1+(i*7%11)*.14);
                if (travel<=0 || travel>=1.65) continue;
                double v=Math.min(1.,travel);
                double angle=i*2.399963+.17*Math.sin(i*9.);
                double width=.047+(i%4)*.013;
                double reach=(area-.12)*(.33+(i*19%31)*.0205);
                double r=Math.min(Math.max(0.,area-width*1.415),.06+reach*(1.-(1.-v)*(1.-v)));
                double loft=.019+(.08+.018*(i%4))*Math.sin(Math.PI*v)*(1.-.39*v);
                double settle=1.-smooth((travel-.64)/.88);
                int alpha=(int)(236*smooth(travel/.11)*settle*smooth((cutoff-time)/1.75));
                if (alpha<8) continue;
                Vec3d at=ground.addVector(Math.cos(angle)*r,loft,Math.sin(angle)*r);
                thornsChip(bb,at,angle+v*.61,width,.045+(i%3)*.027,alpha,i);
            }
        }
        private static void thornsChip(BufferBuilder bb,Vec3d at,double angle,double width,double h,int a,int seed) {
            double c=Math.cos(angle),s=Math.sin(angle);
            Vec3d p=cell(at,c,s,-width,-width,0),q=cell(at,c,s,-width,width,0),
                  r=cell(at,c,s,width,width,0),t=cell(at,c,s,width,-width,0);
            Vec3d P=p.addVector(0,h,0),Q=q.addVector(0,h,0),R=r.addVector(0,h,0),T=t.addVector(0,h,0);
            int n=seed%5*3, dark=rgb(30+n,26+n,25+n), side=rgb(51+n,45+n,41+n);
            quad(bb,p,q,Q,P,dark,a); quad(bb,q,r,R,Q,side,a);
            quad(bb,r,t,T,R,dark,a); quad(bb,t,p,P,T,side,a);
            quad(bb,P,Q,R,T,rgb(83+n,72+n,65+n),a);
        }
        private static void bloodCube(BufferBuilder bb,Vec3d point,double w,double angle,int color,int alpha) {
            if (alpha<4 || w<=0) return;
            double c=Math.cos(angle),s=Math.sin(angle);
            Vec3d a=cell(point,c,s,-w,-w,-w),b=cell(point,c,s,-w,w,-w),
                d=cell(point,c,s,w,w,-w),e=cell(point,c,s,w,-w,-w);
            Vec3d A=a.addVector(0,2*w,0),B=b.addVector(0,2*w,0),
                D=d.addVector(0,2*w,0),E=e.addVector(0,2*w,0);
            quad(bb,a,b,B,A,0x791731,alpha);
            quad(bb,b,d,D,B,color,alpha);
            quad(bb,d,e,E,D,0x921b36,alpha);
            quad(bb,e,a,A,E,color,alpha);
            quad(bb,A,B,D,E,0xd45364,alpha);
            quad(bb,a,e,d,b,0x73152b,alpha);
        }

        /** Draws a rune's own picture from {@link RuneShapes}; the delay rides in {@code radius}. */
        private static void shapeMesh(BufferBuilder bb,Wire p,float time,Vec3d eye,float q) {
            double t=time-p.radius;
            int rune=p.target&15, seed=p.source;
            if (t<0 || t>=RuneShapes.life(rune)) return;
            Vec3d a=p.a,b=p.b;
            if (rune==RuneShapes.BLOOD) { // follow both bodies
                a=track(p.target>>4,p.a,q,false);
                b=track(p.source,p.b,q,false);
                seed=5;
            }
            RuneShapes.build(rune,p.burst,seed,a.x,a.y,a.z,b.x,b.y,b.z,t,
                (x0,y0,z0,x1,y1,z1,half,rgb,alpha)->{
                    Vec3d from=new Vec3d(x0,y0,z0).subtract(eye),to=new Vec3d(x1,y1,z1).subtract(eye);
                    Vec3d side=to.subtract(from).crossProduct(from.add(to)).normalize();
                    if (side.lengthSquared()<.01) side=new Vec3d(0,1,0);
                    ribbon(bb,from,to,side.scale(half),rgb,alpha);
                });
        }

        /** Draws the same segments the preview GIFs show; the strike's delay is carried in {@code target}. */
        private static void thunderMesh(BufferBuilder bb,Wire p,float time,Vec3d eye) {
            double t=time-p.target;
            if (t<0 || t>=ThunderShape.LIFE) return;
            ThunderShape.build(p.source,(int)p.radius,p.burst,p.a.x,p.a.y,p.a.z,p.b.x,p.b.y,p.b.z,t,
                (x0,y0,z0,x1,y1,z1,half,rgb,alpha)->{
                    Vec3d from=new Vec3d(x0,y0,z0).subtract(eye),to=new Vec3d(x1,y1,z1).subtract(eye);
                    Vec3d side=to.subtract(from).crossProduct(from.add(to)).normalize();
                    if (side.lengthSquared()<.01) side=new Vec3d(0,1,0);
                    ribbon(bb,from,to,side.scale(half),rgb,alpha);
                });
        }

        private static void frostMesh(BufferBuilder bb,Fx fx,float time,Vec3d eye,float q,boolean body) {
                Wire p=fx.p;
                Vec3d a=track(p.source,p.a,q,true).subtract(eye);
                double drop=p.burst?p.radius:3.55;
                for (int i=0;i<(p.burst ? 3 : 5);i++) {
                    double u=(time-i*.74)/10.4, theta=i*2.39996;
                    if (u<0 || u>=1.89) continue;
                    Vec3d x=a.addVector(Math.cos(theta)*(.32+.13*i),0,Math.sin(theta)*(.32+.13*i));
                    if (body && u<1) {
                        double y=.04+(1-u*u)*drop;
                        double size=.89+(i%3)*.16;
                        Vec3d shoulder=x.addVector(0,y+.64*size,0);
                        column(bb,shoulder,theta*.38,-size,
                            new double[]{.23,.185,.136,.091,.046},
                            new double[]{.12,.19,.16,.16,.095},0,255,i*61);
                        iceCap(bb,shoulder,theta*.38,.23,i*61);
                    } else if (!body && u<1 && i==0) {
                        // Sample earlier positions of the same accelerating drop. Every voxel
                        // is physically above the shard it trails, not a floor marker or beam.
                        for (int k=0;k<5;k++) {
                            double past=u-(k+1)*.037;
                            if (past<0) continue;
                            double turn=u*8.65+k*1.36, spread=.275+k*.041;
                            double top=.04+(1-past*past)*drop+.59;
                            Vec3d at=x.addVector(Math.cos(turn)*spread,top,Math.sin(turn)*spread);
                            int alpha=(int)((235-k*19)*smooth(past*5));
                            frostVoxel(bb,at,turn*.63,.105-k*.009,.195-k*.019,
                                k%2==0?0xa9dff2:0x75b9dc,alpha);
                        }
                    } else if (!body && u>=1) {
                        if (fx.impacts[i]==null) fx.impacts[i]=x.add(eye);
                        Vec3d at=fx.impacts[i].subtract(eye);
                        if (i==0) frostRosette(bb,at,u-1);
                        else if (u<1.36) {
                            // Secondary impacts have only a small local glint, never a full ring.
                            double f=(u-1)/.36, advance=smooth(f);
                            for (int k=0;k<2;k++) {
                                double v=theta+k*2.4,d=.11+advance*.17;
                                Vec3d bit=at.addVector(Math.cos(v)*d,.032+.12*Math.sin(f*Math.PI),Math.sin(v)*d);
                                frostVoxel(bb,bit,v,.046,.09,0x8bc7df,(int)(195*(1-f)));
                            }
                        }
                    }
                }
        }
        private static void frostRosette(BufferBuilder bb,Vec3d at,double age) {
            double t=age/.89, open=smooth(t*5), scatter=smooth((t-.27)/.73);
            double life=(1-smooth((t-.48)/.52))*smooth(t*15);
            for (int petal=0;petal<8;petal++) {
                double yaw=Math.PI*petal/4;
                Vec3d axis=new Vec3d(Math.cos(yaw),0,Math.sin(yaw));
                Vec3d side=new Vec3d(-axis.z,0,axis.x);
                double longness=(petal%2==0?.68:.48)*(.47+open*.53);
                Vec3d root=at.add(axis.scale(.075+scatter*.30)).addVector(0,.032,0);
                Vec3d waist=root.add(axis.scale(longness*.30));
                Vec3d outer=root.add(axis.scale(longness*.76));
                Vec3d tip=root.add(axis.scale(longness));
                Vec3d edge=side.scale(.075*(1-.7*scatter));
                int fill=(int)(172*life*(1-scatter)), pale=(int)(230*life*(1-scatter));
                quad(bb,root,waist.subtract(edge),outer.subtract(edge.scale(.43)),tip,0x64a9cf,fill);
                quad(bb,root,tip,outer.add(edge.scale(.43)),waist.add(edge),0x9ed3e3,fill);
                ribbon(bb,waist.add(edge),outer.add(edge.scale(.43)),side.scale(.021),0xbcf0ef,pale);
                if (t>.25) {
                    double move=smooth((t-.25)/.75), hop=.15*Math.sin(move*Math.PI);
                    Vec3d frag=tip.add(axis.scale(move*.20)).addVector(0,.02+hop,0);
                    frostVoxel(bb,frag,yaw+move,.070*(1-move*.58),.126,0x9bdff1,(int)(217*life));
                    if ((petal&1)==0) {
                        Vec3d dust=waist.add(side.scale(move*.24)).addVector(0,.08+hop*.40,0);
                        frostVoxel(bb,dust,yaw,.031,.061,0xc1e9eb,(int)(150*life));
                    }
                }
            }
        }
        private static void frostVoxel(BufferBuilder bb,Vec3d at,double angle,double w,double h,int rgb,int alpha) {
            double c=Math.cos(angle),s=Math.sin(angle);
            Vec3d a=cell(at,c,s,-w,-w,0),b=cell(at,c,s,-w,w,0),
                  d=cell(at,c,s,w,w,0),e=cell(at,c,s,w,-w,0);
            Vec3d A=a.addVector(0,h,0),B=b.addVector(0,h,0),D=d.addVector(0,h,0),E=e.addVector(0,h,0);
            int shade=((rgb>>16&255)*3/4)<<16|((rgb>>8&255)*3/4)<<8|(rgb&255)*3/4;
            quad(bb,a,b,B,A,shade,alpha);
            quad(bb,b,d,D,B,rgb,alpha);
            quad(bb,d,e,E,D,shade,alpha);
            quad(bb,e,a,A,E,rgb,alpha);
            quad(bb,A,B,D,E,0xc9e9ec,alpha);
            quad(bb,a,e,d,b,shade,alpha);
        }
        private static void flameMesh(BufferBuilder bb,Wire p,float time,Vec3d eye,float q) {
            Vec3d center=track(p.source,p.a,q,false).subtract(eye);
            double fade=smooth(time/2)*Math.min(1,(1-time/p.ticks)*8);
            // Keep the N18L/N18o body fire; the new choreography is deliberately short and local.
            for (int i=0;i<10;i++) {
                double u=((time+i*3.2)%14)/14, angle=i*2.39996+time*.14;
                double r=p.radius*(1.12-u*.27);
                Vec3d a=center.addVector(Math.cos(angle)*r,-.59+u*1.28,Math.sin(angle)*r);
                Vec3d b=center.addVector(Math.cos(angle-.38)*r,-.34+u*1.28,Math.sin(angle-.38)*r);
                int alpha=(int)(221*Math.sin(Math.PI*u)*fade);
                Vec3d side=b.subtract(a).crossProduct(a.add(b)).normalize();
                ribbon(bb,a,b,side.scale(.142*(1-u)),i%2==0?0xff641c:0xffbd43,alpha);
                if ((i&1)==0) spike(bb,b,new Vec3d(.035,.12,0),.042,angle,0xffd47b,alpha);
            }
            boolean secondary=p.target>=0 && p.target!=p.source && p.a.squareDistanceTo(p.b)<=16*16;
            double direction=(p.source&15)*.3927;
            if (!secondary) {
                if (time<8) flameFan(bb,center,direction,time/8.,false);
            } else if (time<12) {
                Vec3d origin=track(p.target,p.b,q,false).subtract(eye);
                Vec3d span=center.subtract(origin);
                if (span.lengthSquared()>=.065 && span.lengthSquared()<=16*16) {
                    direction=Math.atan2(span.z,span.x);
                    for (int i=0;i<5;i++) {
                        double u=time/5.8-i*.063;
                        if (u<=0 || u>=1) continue;
                        double prev=Math.max(0,u-.078);
                        Vec3d a=origin.add(span.scale(prev)).addVector(0,.30*Math.sin(Math.PI*prev),0);
                        Vec3d b=origin.add(span.scale(u)).addVector(0,.30*Math.sin(Math.PI*u),0);
                        Vec3d side=b.subtract(a).crossProduct(a.add(b)).normalize();
                        if (side.lengthSquared()<.01) side=new Vec3d(0,1,0);
                        int alpha=(int)(220*smooth(u*6)*smooth((1-u)*6));
                        ribbon(bb,a,b,side.scale(.032),0xff822d,alpha);
                        flameCoal(bb,b,direction+i*.62,.043+.004*(i%2),.075,alpha,i%2==0);
                    }
                }
                // Let the foremost transferred coal arrive before this local impact fan opens.
                if (time>=5.5) flameFan(bb,center,direction,(time-5.5)/6.5,true);
            }
            double left=p.ticks-time;
            if (p.ticks>=20 && left>0 && left<8) {
                double t=1-left/8;
                for (int i=0;i<4;i++) {
                    double angle=direction+i*2.40,r=.20+.21*t+.055*i;
                    Vec3d pos=center.addVector(Math.cos(angle)*r,-.31+t*(.59+i*.11),Math.sin(angle)*r);
                    flameCoal(bb,pos,angle,.035*(1-.52*t),.061,
                        (int)(174*smooth(t*5)*(1-smooth(t))),false);
                }
            }
        }
        private static void flameFan(BufferBuilder bb,Vec3d center,double direction,double t,boolean landing) {
            if (t<0 || t>=1) return;
            int count=landing?5:9;
            double reach=landing?.70:1.0, opening=smooth(t*1.19);
            for (int i=0;i<count;i++) {
                double f=i/(double)(count-1), spread=(f-.5)*2.33, yaw=direction+spread;
                double bias=.78+(i*7%5)*.078;
                double r=.11+opening*reach*bias*(.85+.25*Math.abs(spread));
                double height=-.22+.52*Math.sin(t*2.48)*bias+.52*t*(1-Math.abs(f-.5))+.10*(i%3);
                Vec3d at=center.addVector(Math.cos(yaw)*r,height,Math.sin(yaw)*r);
                double edgeFade=smooth(t*9)*(1-smooth((t-.46)/.54));
                int alpha=(int)((landing?217:247)*edgeFade);
                double w=(landing?.060:.073)*(1-.52*t)*(i%3==0?1.28:1);
                flameCoal(bb,at,yaw+t*1.5,w,.095+(i%4)*.024,alpha,i%3==1);
            }
        }
        private static void flameCoal(BufferBuilder bb,Vec3d p,double yaw,double w,double h,int opacity,boolean gold) {
            if (opacity<8) return;
            double x=Math.cos(yaw)*w,z=Math.sin(yaw)*w;
            Vec3d a=p.addVector(-x+z,0,-z-x), b=p.addVector(x+z,0,z-x),
                  c=p.addVector(x-z,0,z+x), d=p.addVector(-x-z,0,-z+x);
            Vec3d A=a.addVector(0,h,0),B=b.addVector(0,h,0),C=c.addVector(0,h,0),D=d.addVector(0,h,0);
            int edge=gold?0xffaa32:0xda5014,body=gold?0xffd565:0xf67d23;
            quad(bb,a,b,B,A,edge,opacity);
            quad(bb,b,c,C,B,body,opacity);
            quad(bb,c,d,D,C,edge,opacity);
            quad(bb,d,a,A,D,body,opacity);
            quad(bb,A,B,C,D,gold?0xffe58b:0xffb144,opacity);
            quad(bb,a,d,c,b,0x9d2d0d,opacity);
        }
        private static void iceCap(BufferBuilder bb,Vec3d p,double theta,double width,int seed) {
            // Close the wide shoulder so that overhead views don't see through a hollow shard.
            double cos=Math.cos(theta),sin=Math.sin(theta),step=width*.5;
            for (int x=0;x<4;x++) for (int z=0;z<4;z++) {
                double a=-width+step*x,b=-width+step*z;
                quad(bb,cell(p,cos,sin,b,a,0),cell(p,cos,sin,b,a+step,0),
                    cell(p,cos,sin,b+step,a+step,0),cell(p,cos,sin,b+step,a,0),
                    pixel(0,seed,0,4,x,z),255);
            }
        }
        private static double smooth(double f) {
            f=Math.max(0,Math.min(1,f));
            return f*f*(3-2*f);
        }
        private static Vec3d arc(Vec3d a,Vec3d b,double u,float time) {
            return a.add(b.subtract(a).scale(u)).addVector(Math.sin(u*7-time*.36)*.085*Math.sin(Math.PI*u),
                    .25*Math.sin(u*Math.PI)+Math.sin(u*11-time*.35)*.08*Math.sin(Math.PI*u),0);
        }
        private static void pulse(BufferBuilder bb,Vec3d c,Vec3d y,Vec3d x,double size,int rgb,int alpha) {
            for (int i=0;i<16;i++) {
                double a=i*Math.PI/8., b=(i+1)*Math.PI/8., m=(a+b)/2;
                Vec3d from=c.add(x.scale(Math.cos(a)*size)).add(y.scale(Math.sin(a)*size));
                Vec3d to=c.add(x.scale(Math.cos(b)*size)).add(y.scale(Math.sin(b)*size));
                ribbon(bb,from,to,x.scale(.019*Math.cos(m)).add(y.scale(.019*Math.sin(m))),rgb,alpha);
            }
        }
        private static void column(BufferBuilder bb,Vec3d base,double angle,double height,double[] widths,double[] heights,
                                   int material,int opacity,int seed) {
            double along=0;
            boolean close=base.lengthSquared()<18*18;
            for (int i=0;i<widths.length;i++) {
                double next=along+heights[i]*height,w=widths[i], inner=i+1<widths.length?widths[i+1]:0;
                for (int face=0;face<4;face++) {
                    // Tiny grains and distant shapes keep their silhouettes without subpixel tessellation.
                    int cells=material==2||!close||w<.08?1:i<2?4:2, rows=Math.max(1,cells/2);
                    double facing=angle+face*Math.PI/2., cos=Math.cos(facing), sin=Math.sin(facing);
                    for (int j=0;j<cells;j++) for (int k=0;k<rows;k++) {
                        double from=-w+2*w*j/cells,to=-w+2*w*(j+1)/cells;
                        Vec3d a=cell(base,cos,sin,w,from,along+(next-along)*k/rows);
                        Vec3d b=cell(base,cos,sin,w,to,along+(next-along)*k/rows);
                        Vec3d c=cell(base,cos,sin,w,to,along+(next-along)*(k+1)/rows);
                        Vec3d d=cell(base,cos,sin,w,from,along+(next-along)*(k+1)/rows);
                        quad(bb,a,b,c,d,pixel(material,seed,i,face,j,k),opacity);
                    }
                    quad(bb,cell(base,cos,sin,w,-w,next),cell(base,cos,sin,w,w,next),
                        cell(base,cos,sin,inner,inner,next),cell(base,cos,sin,inner,-inner,next),
                        pixel(material,seed,i,4,face,0),opacity);
                }
            along=next;
            }
        }
        private static Vec3d cell(Vec3d v,double c,double s,double edge,double x,double h) {
            return v.addVector(x*c+edge*s,h,-x*s+edge*c);
        }
        private static int pixel(int mat,int seed,int layer,int face,int x,int y) {
            int n=(seed*971+layer*131+face*2437+x*1249+y*3137)*0x45d9f3b;
            n^=n>>>16;
            int v=(n>>>25)&31, light=face==4?14:face==1?4:face==3?-14:0;
            if (mat==0) return rgb(99+v+light+layer*6,149+v+light+layer*4,179+v+light+layer*3);
            if (mat==1) {
                int c=22+v/2+Math.max(-7,light/2)+layer*4+(v>27?12:0);
                return rgb(c,c-2,c+3);
            }
            return rgb(240+v/3,82+v*2,22+v);
        }
        private static int rgb(int r,int g,int b) {
            return (Math.min(255,r)<<16)|(Math.min(255,g)<<8)|Math.min(255,b);
        }
        private static void quad(BufferBuilder b,Vec3d a,Vec3d c,Vec3d d,Vec3d e,int rgb,int opacity) {
            tri(b,a,c,d,rgb,opacity);
            tri(b,a,d,e,rgb,opacity);
        }
        private static void ribbon(BufferBuilder b,Vec3d a,Vec3d c,Vec3d w,int color,int o) {
            tri(b,a.add(w),a.subtract(w),c.subtract(w),color,o);
            tri(b,a.add(w),c.subtract(w),c.add(w),color,o);
        }
        private static void spike(BufferBuilder b,Vec3d base,Vec3d dir,double width,double angle,int rgb,int opacity) {
            Vec3d tip=base.add(dir);
            for(int i=0;i<4;i++) {
                double u=angle+i*Math.PI/2,v=u+Math.PI/2;
                Vec3d a=base.addVector(Math.cos(u)*width,0,Math.sin(u)*width),
                    c=base.addVector(Math.cos(v)*width,0,Math.sin(v)*width);
                double shade=i==0?.60:i==1?.85:i==2?1:.73;
                int color=((int)((rgb>>16&255)*shade)<<16)|((int)((rgb>>8&255)*shade)<<8)|(int)((rgb&255)*shade);
                tri(b,a,c,tip,color,opacity);
            }
        }
        private static void tri(BufferBuilder bb,Vec3d a,Vec3d b,Vec3d c,int rgb,int opacity) {
            vert(bb,a,rgb,opacity); vert(bb,b,rgb,opacity); vert(bb,c,rgb,opacity);
        }
        private static void vert(BufferBuilder bb,Vec3d v,int rgb,int opacity) {
            bb.pos(v.x,v.y,v.z).color(rgb>>16&255,rgb>>8&255,rgb&255,Math.min(255,Math.max(0,opacity))).endVertex();
        }
    }
}
