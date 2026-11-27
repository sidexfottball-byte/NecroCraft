package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class FungalMarks {
    private static final int[] EMPTY = new int[0];
    private static World markedWorld;
    private static int[] markedIds = EMPTY;
    private static long until;

    private FungalMarks() {}

    public static void receive(INetHandler connection, int[] ids, int duration) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() != connection || client.world == null) return;
            markedWorld = client.world;
            markedIds = ids;
            until = markedWorld.getTotalWorldTime() + duration;
        });
    }

    @SubscribeEvent
    public static void draw(RenderWorldLastEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (markedWorld == null) return;
        if (client.world != markedWorld || client.world.getTotalWorldTime() >= until) {
            clear();
            return;
        }
        Entity camera = client.getRenderViewEntity();
        if (camera == null || markedIds.length == 0) return;
        float partial = event.getPartialTicks();
        Vec3d cameraPosition = interpolated(camera, partial);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_LINE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glLineWidth(2);
            for (int id : markedIds) {
                Entity target = markedWorld.getEntityByID(id);
                if (target == null || !target.isEntityAlive() || target == camera) continue;
                Vec3d point = interpolated(target, partial).subtract(cameraPosition);
                AxisAlignedBB bounds = target.getEntityBoundingBox().grow(.04).offset(
                        point.x - target.posX, point.y - target.posY, point.z - target.posZ);
                RenderGlobal.drawSelectionBoundingBox(bounds, .65F, .94F, .24F, .83F);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (event.getWorld() == markedWorld) clear();
    }

    private static void clear() {
        markedWorld = null;
        markedIds = EMPTY;
    }

    private static Vec3d interpolated(Entity entity, float fraction) {
        return new Vec3d(entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * fraction,
                entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * fraction,
                entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * fraction);
    }
}
