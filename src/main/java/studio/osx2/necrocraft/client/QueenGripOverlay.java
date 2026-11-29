package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.MathHelper;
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
    private static int progress, ticksLeft, duration, age, lastClick;
    private static float previousFill, fill;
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
                if (gripId != id || !held(client)) {
                    duration = Math.max(1, time);
                    age = 0;
                    lastClick = -10;
                    previousFill = fill = MathHelper.clamp(meter, 0, 100);
                }
                gripId = id;
                gripWorld = client.world;
                gripPlayer = client.player;
                progress = MathHelper.clamp(meter, 0, 100);
                if (progress == 100) previousFill = fill = 100;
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
            ++age;
            if (ticksLeft > 0) --ticksLeft;
            previousFill = fill;
            fill = Math.abs(progress - fill) < .25F ? progress : fill + (progress - fill) * .55F;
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
            if (ticksLeft > 0) lastClick = age;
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
        float partial = event.getPartialTicks();
        float elapsed = age + partial;
        float entry = 1F - MathHelper.clamp(elapsed / 5F, 0F, 1F);
        float press = 1F - MathHelper.clamp((elapsed - lastClick) / 4F, 0F, 1F);
        float time = MathHelper.clamp(ticksLeft - partial, 0F, duration);
        float urgency = time <= 20 ? (.5F + .5F * MathHelper.sin(elapsed * .65F)) : 0F;
        boolean critical = time <= 20;

        int width = Math.min(168, screen.getScaledWidth() - 8);
        if (width < 80) return;
        int left = (screen.getScaledWidth() - width) / 2;
        int right = left + width;
        int y = Math.max(0, Math.min(screen.getScaledHeight() * 2 / 3 - 13,
                screen.getScaledHeight() - 98) + Math.round(8F * entry * entry));
        int edge = tint(0xff815052, 0xffff5f57, urgency);
        Gui.drawRect(left + 2, y + 3, right + 2, y + 52, 0x8009000c);
        Gui.drawRect(left, y, right, y + 49, tint(edge, 0xffffbc95, press * .6F));
        Gui.drawRect(left + 1, y + 1, right - 1, y + 48, 0xee21151b);

        int icon = left + 9;
        int down = Math.round(press * 2F);
        Gui.drawRect(icon, y + 6, icon + 12, y + 20, 0xff9f7073);
        Gui.drawRect(icon + 1, y + 7, icon + 11, y + 19, 0xff4c363d);
        Gui.drawRect(icon + 1, y + 7 + down, icon + 6, y + 13 + down, tint(0xffdb665c, 0xffffd0a0, press));
        Gui.drawRect(icon + 6, y + 7, icon + 7, y + 14, 0xff21151b);
        String message = I18n.format("necrocraft.queen.grab.hud");
        String percent = progress + "%";
        int percentX = right - 9 - client.fontRenderer.getStringWidth(percent);
        client.fontRenderer.drawStringWithShadow(client.fontRenderer.trimStringToWidth(message, percentX - left - 29),
                left + 26, y + 9, tint(0xffffdfda, 0xffffbf88, press));
        client.fontRenderer.drawStringWithShadow(percent, percentX, y + 9, 0xffffc3a8);

        int inner = width - 18;
        int filled = Math.round(inner * (previousFill + (fill - previousFill) * partial) / 100F);
        Gui.drawRect(icon, y + 24, icon + inner, y + 32, 0xff4b2c32);
        if (filled > 0) {
            Gui.drawRect(icon, y + 24, icon + filled, y + 32, tint(0xffdf615a, 0xfffa9367, press));
            Gui.drawRect(icon, y + 24, icon + filled, y + 25, 0xffffa186);
        }

        String timer = I18n.format("necrocraft.queen.grab.timer", (ticksLeft + 19) / 20);
        int timerX = right - 9 - client.fontRenderer.getStringWidth(timer);
        client.fontRenderer.drawStringWithShadow(timer, timerX, y + 36,
                critical ? tint(0xffffb1a8, 0xffff766a, urgency) : 0xfff2e4e0);
        int track = Math.max(0, timerX - icon - 7);
        int remaining = Math.round(track * time / duration);
        Gui.drawRect(icon, y + 39, icon + track, y + 43, 0xff3e2931);
        if (remaining > 0) Gui.drawRect(icon, y + 39, icon + remaining, y + 43,
                critical ? edge : 0xffcbb09a);
    }

    private static int tint(int from, int to, float amount) {
        int r = (from >> 16 & 255), g = (from >> 8 & 255), b = from & 255;
        return 0xff000000 | (r + Math.round(((to >> 16 & 255) - r) * amount)) << 16
                | (g + Math.round(((to >> 8 & 255) - g) * amount)) << 8
                | (b + Math.round(((to & 255) - b) * amount));
    }
}
