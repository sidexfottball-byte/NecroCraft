package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class QueenGripOverlay {
    private static int presses;
    private static WorldClient gripWorld;

    private QueenGripOverlay() {}

    public static void receive(int left) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            presses = left;
            gripWorld = left > 0 ? client.world : null;
        });
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || presses <= 0) return;
        Minecraft client = Minecraft.getMinecraft();
        if (client.player == null || !client.player.isEntityAlive() || client.world != gripWorld) {
            presses = 0;
            gripWorld = null;
        }
    }

    @SubscribeEvent
    public static void movement(InputUpdateEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (presses <= 0 || client.player != event.getEntityPlayer()) return;
        event.getMovementInput().moveForward = 0;
        event.getMovementInput().moveStrafe = 0;
        event.getMovementInput().jump = false;
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft client = Minecraft.getMinecraft();
        if (client.player == null || !client.player.isEntityAlive()) {
            presses = 0;
            return;
        }
        if (presses <= 0) return;
        ScaledResolution screen = event.getResolution();
        String message = I18n.format("necrocraft.queen.grab.hud", client.gameSettings.keyBindSneak.getDisplayName(), presses);
        client.fontRenderer.drawStringWithShadow(message, (screen.getScaledWidth() - client.fontRenderer.getStringWidth(message)) * .5F,
                screen.getScaledHeight() * .66F, 0xffff9690);
    }
}
