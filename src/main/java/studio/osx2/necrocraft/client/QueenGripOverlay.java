package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.INetHandler;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class QueenGripOverlay {
    private static long gripId;
    private static int progress, ticksLeft;
    private static WorldClient gripWorld;
    private static EntityPlayerSP gripPlayer;

    private QueenGripOverlay() {}

    public static void receive(INetHandler connection, long id, int meter, int time) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() != connection) return;
            if (time < 0) {
                if (gripId == id) clear();
            } else if (client.world != null && client.player != null && client.player.isEntityAlive()) {
                gripId = id;
                gripWorld = client.world;
                gripPlayer = client.player;
                progress = meter;
                ticksLeft = time;
                suppressActions(client);
            }
        });
    }

    private static boolean held(Minecraft client) {
        return gripId != 0 && client.world == gripWorld && client.player == gripPlayer && gripPlayer.isEntityAlive();
    }

    private static void clear() {
        gripId = 0;
        gripWorld = null;
        gripPlayer = null;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (!held(client)) {
            clear();
        } else if (event.phase == TickEvent.Phase.START) {
            if (ticksLeft > 0) --ticksLeft;
            suppressActions(client);
        }
    }

    @SubscribeEvent
    public static void mouse(MouseEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        int button = event.getButton();
        if (!held(client) || client.currentScreen != null || button < 0) return;
        // LWJGL emits button press/release events, not repeats while a button is held.
        if (button == 0 && event.isButtonstate() && progress < 100) {
            BestiaryProgressNetwork.sendQueenGripClick(gripId);
        }
        if (button == 0 || button - 100 == client.gameSettings.keyBindAttack.getKeyCode()
                || button - 100 == client.gameSettings.keyBindUseItem.getKeyCode()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.KeyInputEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (held(client)) suppressActions(client);
    }

    private static void suppressActions(Minecraft client) {
        suppress(client.gameSettings.keyBindAttack);
        suppress(client.gameSettings.keyBindUseItem);
    }

    private static void suppress(KeyBinding binding) {
        KeyBinding.setKeyBindState(binding.getKeyCode(), false);
        while (binding.isPressed()) { /* Discard queued gameplay input. */ }
    }

    @SubscribeEvent
    public static void movement(InputUpdateEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (!held(client) || client.player != event.getEntityPlayer()) return;
        event.getMovementInput().moveForward = 0;
        event.getMovementInput().moveStrafe = 0;
        event.getMovementInput().jump = false;
        event.getMovementInput().sneak = false;
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft client = Minecraft.getMinecraft();
        if (!held(client) || (ticksLeft <= 0 && progress < 100)) return;
        ScaledResolution screen = event.getResolution();
        int center = screen.getScaledWidth() / 2;
        int y = screen.getScaledHeight() * 2 / 3;
        String message = I18n.format("necrocraft.queen.grab.hud");
        client.fontRenderer.drawStringWithShadow(message, center - client.fontRenderer.getStringWidth(message) * .5F,
                y - 11, 0xffffd6d1);

        int left = center - 49;
        int right = center + 49;
        Gui.drawRect(left, y, right, y + 9, 0xd020171c);
        Gui.drawRect(left + 1, y + 1, right - 1, y + 8, 0xff4b2c32);
        Gui.drawRect(left + 1, y + 1, left + 1 + 96 * progress / 100, y + 8, 0xffdf615a);

        String timer = I18n.format("necrocraft.queen.grab.timer", (ticksLeft + 19) / 20);
        client.fontRenderer.drawStringWithShadow(timer, center - client.fontRenderer.getStringWidth(timer) * .5F,
                y + 12, ticksLeft <= 20 ? 0xffff8b81 : 0xfff2e4e0);
    }
}
