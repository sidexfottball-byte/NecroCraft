package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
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
import studio.osx2.necrocraft.client.RestorationDomeMesh;

/** Cosmetic, server-to-client only. It does not cast a skill, control its clock, or apply healing. */
final class RestorationDomeFx {
    private static final int OPEN=0, HEAL=1, HEAL_TICKS=12;
    private static final int WIRE_SIZE=2+4+4+3*8;
    private static final SimpleNetworkWrapper NET=NetworkRegistry.INSTANCE.newSimpleChannel("necro_restore_dome");
    private static boolean registered;

    private RestorationDomeFx() {}

    static void register() {
        if (registered) return;
        NET.registerMessage(Handler.class, Wire.class, 0, Side.CLIENT);
        registered=true;
    }

    static void open(WorldServer w,Vec3d center) {
        send(w,new Wire(OPEN,RestorationCircle.DURATION,(float)RestorationCircle.RUNE_RADIUS,center));
    }

    static void heal(WorldServer w,Vec3d feet) {
        send(w,new Wire(HEAL,HEAL_TICKS,0F,feet));
    }

    private static void send(WorldServer w, Wire fx) {
        if (!registered || !fx.valid()) return;
        Vec3d p=fx.point; fx.dim=w.provider.getDimension();
        NET.sendToAllAround(fx,new NetworkRegistry.TargetPoint(fx.dim,p.x,p.y,p.z,48));
    }

    public static final class Wire implements IMessage {
        private int kind=-1,ticks,dim;
        private float radius;
        private Vec3d point=Vec3d.ZERO;

        public Wire() {}

        private Wire(int kind,int ticks,float radius,Vec3d point) {
            this.kind=kind; this.ticks=ticks; this.radius=radius; this.point=point;
        }

        @Override public void toBytes(ByteBuf out) {
            out.writeByte(kind).writeByte(ticks).writeInt(dim).writeFloat(radius);
            out.writeDouble(point.x).writeDouble(point.y).writeDouble(point.z);
        }

        @Override public void fromBytes(ByteBuf in) {
            kind=-1;
            if (in.readableBytes()!=WIRE_SIZE) { in.skipBytes(in.readableBytes()); return; }
            kind=in.readUnsignedByte(); ticks=in.readUnsignedByte(); dim=in.readInt(); radius=in.readFloat();
            point=new Vec3d(in.readDouble(),in.readDouble(),in.readDouble());
        }

        private boolean valid() {
            return (kind==OPEN && ticks==RestorationCircle.DURATION && radius==(float)RestorationCircle.RUNE_RADIUS
                    || kind==HEAL && ticks==HEAL_TICKS && radius==0F)
                    && Math.abs(point.x)<=3.1e7 && Math.abs(point.y)<=4096 && Math.abs(point.z)<=3.1e7;
        }
    }

    public static final class Handler implements IMessageHandler<Wire,IMessage> {
        @Override public IMessage onMessage(Wire fx,MessageContext context) {
            if (context.side==Side.CLIENT && fx.valid()) Client.accept(context.netHandler,fx);
            return null;
        }
    }

    @SideOnly(Side.CLIENT)
    @Mod.EventBusSubscriber(value=Side.CLIENT,modid=NecroCraft.ID)
    public static final class Client {
        private static final ArrayDeque<Frame> DOMES=new ArrayDeque<>(), PULSES=new ArrayDeque<>();
        private static WorldClient world;

        private static final class Frame {
            final Wire effect;
            final long start;
            Frame(Wire effect,long start) { this.effect=effect; this.start=start; }
            boolean expired(long tick) { return tick<start || tick-start>=effect.ticks; }
        }

        static void accept(INetHandler connection,Wire effect) {
            Minecraft mc=Minecraft.getMinecraft();
            mc.addScheduledTask(()->{
                if (mc.getConnection()!=connection) return;
                sync(mc);
                if (world==null || world.provider.getDimension()!=effect.dim) return;
                boolean isDome=effect.kind==OPEN;
                ArrayDeque<Frame> list=isDome?DOMES:PULSES;
                if (list.size()>=(isDome?16:32)) list.removeFirst();
                list.addLast(new Frame(effect,world.getTotalWorldTime()));
            });
        }

        private static void sync(Minecraft mc) {
            if (mc.world!=world) { DOMES.clear(); PULSES.clear(); world=mc.world; }
        }

        @SubscribeEvent public static void unload(WorldEvent.Unload e) {
            if (e.getWorld()==world) { DOMES.clear(); PULSES.clear(); world=null; }
        }

        @SubscribeEvent public static void draw(RenderWorldLastEvent event) {
            Minecraft mc=Minecraft.getMinecraft();
            sync(mc);
            Entity camera=mc.getRenderViewEntity();
            if (world==null || camera==null || DOMES.isEmpty() && PULSES.isEmpty()) return;
            long tick=world.getTotalWorldTime();
            DOMES.removeIf(frame->frame.expired(tick)); PULSES.removeIf(frame->frame.expired(tick));
            if (DOMES.isEmpty() && PULSES.isEmpty()) return;
            float part=Math.max(0,Math.min(1,event.getPartialTicks()));
            Vec3d view=new Vec3d(camera.lastTickPosX+(camera.posX-camera.lastTickPosX)*part,
                    camera.lastTickPosY+(camera.posY-camera.lastTickPosY)*part,
                    camera.lastTickPosZ+(camera.posZ-camera.lastTickPosZ)*part);

            Tessellator tess=Tessellator.getInstance();
            BufferBuilder out=tess.getBuffer();
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
            try {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glDisable(GL11.GL_ALPHA_TEST);
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glDepthMask(false);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
                out.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
                for (Frame frame:DOMES) {
                    Wire fx=frame.effect;
                    if (fx.point.squareDistanceTo(view)>56*56) continue;
                    RestorationDomeMesh.shell(out,fx.point.subtract(view),fx.radius,tick-frame.start+part,fx.ticks);
                }
                for (Frame frame:PULSES) {
                    Wire fx=frame.effect;
                    if (fx.point.squareDistanceTo(view)>56*56) continue;
                    RestorationDomeMesh.heal(out,fx.point.subtract(view),tick-frame.start+part,fx.ticks);
                }
                tess.draw();
            } finally { GL11.glPopAttrib(); }
        }
    }
}
