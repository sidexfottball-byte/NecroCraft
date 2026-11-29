package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class ParrotScoutCamera {
    private static EntityParrot camera;
    private static int pending = -1;
    private static int ticks;
    private static int previousPerspective;
    private static boolean aerial;
    private static float tilt;

    private ParrotScoutCamera() {}

    public static void receive(int entityId, int duration) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            restore(client);
            pending = entityId;
            ticks = Math.abs(duration);
            aerial=duration<0;
        });
    }

    static boolean isViewing() { return camera != null || pending >= 0; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !isViewing()) return;
        Minecraft client = Minecraft.getMinecraft();
        if(aerial && (Keyboard.isKeyDown(Keyboard.KEY_ESCAPE) || client.gameSettings.keyBindSneak.isKeyDown())) {
            BestiaryProgressNetwork.requestParrotSkill(1);
            restore(client);
            return;
        }
        tilt+=(72-tilt)*.18F;
        if (client.world == null || client.player == null || !client.player.isEntityAlive() || --ticks <= 0) {
            restore(client);
            return;
        }
        if (camera == null) {
            Entity entity = client.world.getEntityByID(pending);
            if (entity instanceof EntityParrot && client.getRenderViewEntity() == client.player) {
                camera = (EntityParrot) entity;
                pending = -1;
                previousPerspective = client.gameSettings.thirdPersonView;
                client.gameSettings.thirdPersonView = 0;
                client.setRenderViewEntity(camera);
            }
        } else if (!camera.isEntityAlive() || camera.world != client.world
                || client.world.getEntityByID(camera.getEntityId()) != camera || client.getRenderViewEntity() != camera) {
            restore(client);
        }
    }

    @SubscribeEvent
    public static void view(EntityViewRenderEvent.CameraSetup event) {
        if(aerial && camera!=null && event.getEntity()==camera) event.setPitch(tilt);
    }

    @SubscribeEvent
    public static void movement(InputUpdateEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (camera == null || event.getEntityPlayer() != client.player) return;
        event.getMovementInput().moveForward = 0;
        event.getMovementInput().moveStrafe = 0;
        event.getMovementInput().jump = false;
        event.getMovementInput().sneak = false;
    }

    private static void restore(Minecraft client) {
        if (camera != null && client.getRenderViewEntity() == camera) {
            client.setRenderViewEntity(client.player);
            client.gameSettings.thirdPersonView = previousPerspective;
        }
        camera = null;
        pending = -1;
        ticks = 0;
        aerial=false;
        tilt=0;
    }
}
