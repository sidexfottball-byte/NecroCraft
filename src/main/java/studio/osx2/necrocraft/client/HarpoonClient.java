package studio.osx2.necrocraft.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PlagueHarpoon;
import studio.osx2.necrocraft.SpiderQueenLoot;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class HarpoonClient {
    private static final Map<Integer,Shot> SHOTS=new HashMap<>();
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
            if (age<2) return 1;
            if (age<s.flight+PlagueHarpoon.TICKS) return 2+(age/2)%4;
            return age<s.flight+PlagueHarpoon.TICKS+4 ? 6 : 0;
        });
    }

    public static void receive(INetHandler connection,int id,int dimension,int hand,Vec3d contact,int flight) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()-> {
            if (mc.getConnection()!=connection || mc.world==null || mc.world.provider.getDimension()!=dimension) return;
            if (scene!=mc.world) { SHOTS.clear(); scene=mc.world; }
            if (flight==0) SHOTS.remove(id);
            else SHOTS.put(id,new Shot(EnumHand.values()[hand],contact,flight,scene.getTotalWorldTime()));
        });
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload e) {
        if (e.getWorld()==scene) { SHOTS.clear(); scene=null; }
    }

    @SubscribeEvent public static void draw(RenderWorldLastEvent e) {
        Minecraft mc=Minecraft.getMinecraft();
        Entity camera=mc.getRenderViewEntity();
        if (scene==null || scene!=mc.world || camera==null || SHOTS.isEmpty()) return;
        float partial=e.getPartialTicks();
        Vec3d view=position(camera,partial);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_LINE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT|GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            Iterator<Map.Entry<Integer,Shot>> iter=SHOTS.entrySet().iterator();
            while (iter.hasNext()) {
                Map.Entry<Integer,Shot> entry=iter.next(); Shot shot=entry.getValue();
                double age=scene.getTotalWorldTime()-shot.start+partial;
                if (age>=shot.flight+PlagueHarpoon.TICKS+4) { iter.remove(); continue; }
                Entity entity=scene.getEntityByID(entry.getKey());
                if (!(entity instanceof EntityPlayer) || !entity.isEntityAlive()) continue;
                EntityPlayer p=(EntityPlayer)entity;
                ItemStack stack=p.getHeldItem(shot.hand);
                if (stack.getItem()!=SpiderQueenLoot.Items.HARPOON) continue;
                Vec3d f=p.getLook(partial), lateral=new Vec3d(-f.z,0,f.x).normalize();
                boolean right=(p.getPrimaryHand()==EnumHandSide.RIGHT)==(shot.hand==EnumHand.MAIN_HAND);
                boolean first=p==camera && mc.gameSettings.thirdPersonView==0;
                Vec3d from=position(p,partial).addVector(0,p.getEyeHeight()-(first?.29:.44),0)
                        .add(f.scale(first?.68:.38)).add(lateral.scale(right?.26:-.26));
                Vec3d delta=shot.contact.subtract(from);
                if (delta.lengthSquared()<.015 || delta.lengthSquared()>256 || age>=shot.flight+PlagueHarpoon.TICKS) continue;
                double t=Math.max(0,Math.min(1,age/shot.flight));
                Vec3d tip=from.add(delta.scale(t));
                Vec3d a=from.subtract(view), b=tip.subtract(view);
                double sag=(1-t)*.13+.024;
                rope(a,b,sag,3.4F,.17F,.106F,.055F);
                rope(a,b,sag,1.6F,.88F,.68F,.40F);
                Vec3d direction=delta.normalize(), base=b.subtract(direction.scale(.24));
                Vec3d wing=new Vec3d(-direction.z,0,direction.x).normalize().scale(.095);
                GL11.glLineWidth(2.5F);
                GL11.glColor4f(.84F,.90F,.78F,1);
                GL11.glBegin(GL11.GL_LINES);
                vertex(base); vertex(b);
                vertex(base.add(wing)); vertex(b);
                vertex(base.subtract(wing)); vertex(b);
                GL11.glEnd();
            }
        } finally { GL11.glPopAttrib(); }
    }

    private static void rope(Vec3d a,Vec3d b,double sag,float width,float r,float g,float blue) {
        GL11.glLineWidth(width); GL11.glColor4f(r,g,blue,.95F);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i=0;i<=12;i++) {
            double t=i/12.0;
            vertex(a.add(b.subtract(a).scale(t)).addVector(0,-sag*4*t*(1-t),0));
        }
        GL11.glEnd();
    }

    private static void vertex(Vec3d v) { GL11.glVertex3d(v.x,v.y,v.z); }
    private static Vec3d position(Entity e,float f) {
        return new Vec3d(e.lastTickPosX+(e.posX-e.lastTickPosX)*f,e.lastTickPosY+(e.posY-e.lastTickPosY)*f,
                e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*f);
    }
    private static final class Shot {
        final EnumHand hand; final Vec3d contact; final int flight; final long start;
        Shot(EnumHand hand,Vec3d contact,int flight,long start) { this.hand=hand; this.contact=contact; this.flight=flight; this.start=start; }
    }
}
