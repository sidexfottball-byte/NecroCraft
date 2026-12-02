package studio.osx2.necrocraft.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PlagueHarpoon;
import studio.osx2.necrocraft.SpiderQueenLoot;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class HarpoonClient {
    private static final Map<Integer,Shot> SHOTS=new HashMap<>();
    private static final ResourceLocation ROPE = new ResourceLocation(NecroCraft.ID, "textures/items/harpoon_rope.png");
    private static final ResourceLocation STEEL = new ResourceLocation(NecroCraft.ID, "textures/items/harpoon_steel.png");
    private static final double CABLE_WIDTH = 1.0 / 16;
    private static World scene;
    private HarpoonClient() {}

    @SubscribeEvent public static void properties(ModelRegistryEvent event) {
        SpiderQueenLoot.Items.HARPOON.addPropertyOverride(new ResourceLocation(NecroCraft.ID,"harpoon_wood"),
                (stack,world,holder)->PlagueHarpoon.wood(stack));
        SpiderQueenLoot.Items.HARPOON.addPropertyOverride(new ResourceLocation(NecroCraft.ID,"harpoon_pose"),(stack,world,holder)-> {
            if (!(holder instanceof EntityPlayer) || holder.world!=scene) return 0;
            Shot s=SHOTS.get(holder.getEntityId());
            if (s==null || holder.getHeldItem(s.hand)!=stack) return 0;
            long age=holder.world.getTotalWorldTime()-s.start;
            if (age<0) return 0;
            if (age<s.flight) return 1;
            if (age<s.flight+s.duration) return 2;
            return age<s.flight+s.duration+2 ? 6 : 0;
        });
    }

    public static void receive(INetHandler connection,int id,int dimension,int hand,Vec3d contact,int flight,int duration,
                               Vec3d from,Vec3d goal,boolean climb) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()-> {
            if (mc.getConnection()!=connection || mc.world==null || mc.world.provider.getDimension()!=dimension) return;
            if (scene!=mc.world) { SHOTS.clear(); scene=mc.world; }
            if (flight==0) SHOTS.remove(id);
            else {
                EnumHand usedHand = EnumHand.values()[hand];
                Entity shooter = scene.getEntityByID(id);
                Vec3d launch = shooter instanceof EntityPlayer ? muzzle((EntityPlayer) shooter, usedHand, mc, 1) : null;
                SHOTS.put(id,new Shot(usedHand,launch,contact,flight,duration,scene.getTotalWorldTime(),from,goal,climb));
            }
        });
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload e) {
        if (e.getWorld()==scene) { SHOTS.clear(); scene=null; }
    }

    private static Shot localPull(EntityPlayer player) {
        Minecraft mc=Minecraft.getMinecraft();
        if (player==null || player!=mc.player || scene!=mc.world || !player.isEntityAlive()) return null;
        Shot shot=SHOTS.get(player.getEntityId());
        return shot!=null && shot.from!=null && shot.pullTick<shot.duration && !player.isRiding() && !player.isElytraFlying()
                && !player.capabilities.isFlying && player.getHeldItem(shot.hand).getItem()==SpiderQueenLoot.Items.HARPOON
                ? shot : null;
    }

    @SubscribeEvent public static void holdMovement(InputUpdateEvent event) {
        EntityPlayer player=event.getEntityPlayer();
        Shot shot=localPull(player);
        if (shot==null || shot.delay>0) return;
        event.getMovementInput().moveForward=0;
        event.getMovementInput().moveStrafe=0;
        event.getMovementInput().jump=false;
        event.getMovementInput().sneak=false;
        player.motionX=player.motionY=player.motionZ=0;
    }

    @SubscribeEvent public static void pull(TickEvent.PlayerTickEvent event) {
        if (event.side!=Side.CLIENT || event.phase!=TickEvent.Phase.END) return;
        EntityPlayer player=event.player;
        Shot shot=localPull(player);
        if (shot==null || shot.delay>0 && --shot.delay>0) return;
        Vec3d actual=player.getPositionVector();
        Vec3d next=PlagueHarpoon.pullPoint(shot.from,shot.goal,shot.climb,++shot.pullTick,shot.duration);
        Vec3d safe=PlagueHarpoon.reachableStep(player,scene,actual,actual,next);
        Vec3d step=safe.subtract(actual);
        // Move before the usual walking packet, so Minecraft interpolates the camera between real positions.
        player.move(MoverType.SELF,step.x,step.y,step.z);
        player.motionX=player.motionY=player.motionZ=0;
        player.fallDistance=0;
        shot.lastMove=player.ticksExisted;
        if (!next.equals(safe)) shot.pullTick=shot.duration;
    }

    @SubscribeEvent public static void steadyCamera(TickEvent.RenderTickEvent event) {
        if (event.phase!=TickEvent.Phase.START) return;
        Minecraft mc=Minecraft.getMinecraft();
        EntityPlayer player=mc.player;
        if (player==null || player!=mc.getRenderViewEntity() || scene!=mc.world) return;
        Shot shot=SHOTS.get(player.getEntityId());
        if (shot==null || localPull(player)==null && player.ticksExisted-shot.lastMove>1) return;
        player.prevDistanceWalkedModified=player.distanceWalkedModified;
        player.cameraYaw=player.prevCameraYaw=0;
        player.cameraPitch=player.prevCameraPitch=0;
    }

    @SubscribeEvent public static void draw(RenderWorldLastEvent e) {
        Minecraft mc=Minecraft.getMinecraft();
        Entity camera=mc.getRenderViewEntity();
        if (scene==null || scene!=mc.world || camera==null || SHOTS.isEmpty()) return;
        float partial=e.getPartialTicks();
        Vec3d view=position(camera,partial);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(true);
            Iterator<Map.Entry<Integer, Shot>> iter = SHOTS.entrySet().iterator();
            while (iter.hasNext()) {
                Map.Entry<Integer, Shot> entry = iter.next();
                Shot shot = entry.getValue();
                double age = scene.getTotalWorldTime() - shot.start + partial;
                if (age >= shot.flight + shot.duration + 4) {
                    iter.remove();
                    continue;
                }
                Entity entity = scene.getEntityByID(entry.getKey());
                if (!(entity instanceof EntityPlayer) || !entity.isEntityAlive()) continue;
                EntityPlayer player = (EntityPlayer) entity;
                ItemStack stack = player.getHeldItem(shot.hand);
                if (stack.getItem() != SpiderQueenLoot.Items.HARPOON || age >= shot.flight + shot.duration) continue;

                Vec3d muzzle = muzzle(player, shot.hand, mc, partial);
                if (shot.launch == null) shot.launch = muzzle;
                Vec3d travel = shot.contact.subtract(shot.launch);
                if (travel.lengthSquared() < .015) continue;

                double t = Math.max(0, Math.min(1, age / shot.flight));
                Vec3d direction = travel.normalize();
                Vec3d tip = shot.launch.add(travel.scale(t)).subtract(view);
                Vec3d eyelet = tip.subtract(direction.scale(.24));
                Vec3d start = muzzle.subtract(view);
                if (t >= .12 && start.squareDistanceTo(eyelet) > .005) {
                    mc.getTextureManager().bindTexture(ROPE);
                    drawCable(start, eyelet, (1 - t) * .047 + .009);
                }
                mc.getTextureManager().bindTexture(STEEL);
                drawHead(tip, direction);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static Vec3d muzzle(EntityPlayer p, EnumHand hand, Minecraft mc, float partial) {
        Vec3d forward = p.getLook(partial);
        Vec3d side = new Vec3d(-forward.z, 0, forward.x).normalize();
        boolean right = (p.getPrimaryHand() == EnumHandSide.RIGHT) == (hand == EnumHand.MAIN_HAND);
        boolean first = p == mc.getRenderViewEntity() && mc.gameSettings.thirdPersonView == 0;
        return position(p, partial).addVector(0, p.getEyeHeight() - (first ? .29 : .44), 0)
                .add(forward.scale(first ? .68 : .38)).add(side.scale(right ? .26 : -.26));
    }

    private static void drawCable(Vec3d from,Vec3d to,double sag) {
        drawCable(from,to,sag,CABLE_WIDTH);
    }

    private static void drawCable(Vec3d from,Vec3d to,double sag,double width) {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder mesh = tessellator.getBuffer();
        mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        appendCable(mesh,from,to,sag,width);
        tessellator.draw();
    }

    static void appendCable(BufferBuilder mesh,Vec3d from,Vec3d to,double sag,double width) {
        Vec3d span = to.subtract(from);
        double length = span.lengthVector();
        sag = Math.min(sag, length / 8);
        int steps = Math.max(2, Math.min(24, (int) Math.ceil(length / 1.5)));
        Vec3d side = lateral(span.normalize());
        Vec3d[] last = cableRing(from,span,side,sag,0,width);
        for (int i = 1; i <= steps; i++) {
            Vec3d[] next = cableRing(from,span,side,sag,(double)i/steps,width);
            double u0 = length * 4 * (i - 1) / steps, u1 = length * 4 * i / steps;
            for (int j = 0; j < 4; j++) {
                int k = (j + 1) & 3;
                int shade = j == 0 ? 255 : j == 2 ? 152 : 207;
                quad(mesh, last[j], next[j], next[k], last[k], u0, u1, shade);
            }
            last = next;
        }
    }

    private static Vec3d[] cableRing(Vec3d from,Vec3d span,Vec3d side,double sag,double t,double diameter) {
        Vec3d center = from.add(span.scale(t)).addVector(0, -sag * 4 * t * (1 - t), 0);
        Vec3d tangent = span.addVector(0, -sag * 4 * (1 - 2 * t), 0).normalize();
        Vec3d width = side.scale(diameter / 2);
        Vec3d height = side.crossProduct(tangent).normalize().scale(diameter / 2);
        return new Vec3d[]{center.subtract(width).add(height), center.add(width).add(height),
                center.add(width).subtract(height), center.subtract(width).subtract(height)};
    }

    private static Vec3d lateral(Vec3d direction) {
        return direction.x * direction.x + direction.z * direction.z < 1e-8 ? new Vec3d(1, 0, 0)
                : new Vec3d(-direction.z, 0, direction.x).normalize();
    }

    private static void drawHead(Vec3d tip, Vec3d forward) {
        Vec3d right = lateral(forward);
        Vec3d up = right.crossProduct(forward).normalize();
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder mesh = tessellator.getBuffer();
        mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        box(mesh, tip, forward, right, up, -.27, -.20, -.027, .027, -.03, .03);
        box(mesh, tip, forward, right, up, -.20, -.10, -.055, .055, -.056, .056);
        box(mesh, tip, forward, right, up, -.10, -.045, -.039, .039, -.037, .037);
        box(mesh, tip, forward, right, up, -.045, 0, -.024, .024, -.023, .023);
        box(mesh, tip, forward, right, up, -.20, -.143, -.092, -.055, -.038, .038);
        box(mesh, tip, forward, right, up, -.20, -.143, .055, .092, -.038, .038);
        tessellator.draw();
    }

    private static void box(BufferBuilder mesh, Vec3d origin, Vec3d forward, Vec3d right, Vec3d up,
                            double z0, double z1, double x0, double x1, double y0, double y1) {
        Vec3d base = origin.add(forward.scale(z0)).add(right.scale(x0)).add(up.scale(y0));
        Vec3d x = right.scale(x1 - x0), y = up.scale(y1 - y0), z = forward.scale(z1 - z0);
        Vec3d a = base, b = a.add(x), c = b.add(y), d = a.add(y);
        Vec3d e = a.add(z), f = b.add(z), g = c.add(z), h = d.add(z);
        quad(mesh, a, b, c, d, 0, 1, 155);
        quad(mesh, e, f, g, h, 0, 1, 219);
        quad(mesh, a, e, h, d, 0, 1, 177);
        quad(mesh, b, f, g, c, 0, 1, 205);
        quad(mesh, a, b, f, e, 0, 1, 142);
        quad(mesh, d, c, g, h, 0, 1, 245);
    }

    private static void quad(BufferBuilder mesh, Vec3d a, Vec3d b, Vec3d c, Vec3d d,
                             double u0, double u1, int shade) {
        mesh.pos(a.x, a.y, a.z).tex(u0, 0).color(shade, shade, shade, 255).endVertex();
        mesh.pos(b.x, b.y, b.z).tex(u1, 0).color(shade, shade, shade, 255).endVertex();
        mesh.pos(c.x, c.y, c.z).tex(u1, 1).color(shade, shade, shade, 255).endVertex();
        mesh.pos(d.x, d.y, d.z).tex(u0, 1).color(shade, shade, shade, 255).endVertex();
    }

    private static Vec3d position(Entity e,float f) {
        return new Vec3d(e.lastTickPosX+(e.posX-e.lastTickPosX)*f,e.lastTickPosY+(e.posY-e.lastTickPosY)*f,
                e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*f);
    }
    private static final class Shot {
        final EnumHand hand;
        final Vec3d contact,from,goal;
        final boolean climb;
        final int flight, duration;
        final long start;
        Vec3d launch;
        int pullTick,delay;
        int lastMove=-2;

        Shot(EnumHand hand,Vec3d launch,Vec3d contact,int flight,int duration,long start,Vec3d from,Vec3d goal,boolean climb) {
            this.hand = hand;
            this.launch = launch;
            this.contact = contact;
            this.flight = flight;
            this.duration = duration;
            this.start = start;
            this.from=from;
            this.goal=goal;
            this.climb=climb;
            this.delay=flight;
        }
    }
}
