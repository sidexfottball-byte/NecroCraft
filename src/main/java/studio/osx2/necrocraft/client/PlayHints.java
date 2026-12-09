package studio.osx2.necrocraft.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PlayerStats;

/**
 * A hint at the moment it is needed: what to press when the first shadow rises, the first soul is won, and so on. Each is
 * shown once for this copy of the game, stays long enough to be read and never lies over an open window.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class PlayHints {
    private static final int SHOWN_TICKS = 280, WIDTH = 170;
    /** The keys named in the texts, in the order of their numbers there. */
    private static final String[] KEYS = {"key.necrocraft.bestiary", "key.necrocraft.boost", "key.necrocraft.recall",
            "key.necrocraft.mode", "key.necrocraft.squad", "key.necrocraft.ritual_wheel",
            "key.necrocraft.mark"};

    private static Set<String> seen;
    private static String current;
    private static int left;

    private PlayHints() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) {
            current = null;
            return;
        }
        // The time runs only while the card can be seen.
        if (mc.currentScreen != null) return;
        if (current != null) {
            if (--left <= 0) current = null;
            return;
        }
        if (mc.player.ticksExisted < 100 || mc.player.ticksExisted % 10 != 0) return;
        if (seen == null) load(mc);
        if (fresh("shadow") && ShadowGhosts.any()) show(mc, "shadow");
        else if (fresh("squad") && !SquadClient.rows().isEmpty()) show(mc, "squad");
        else if (fresh("soul") && SummonWheel.hasSoul()) show(mc, "soul");
        else if (fresh("skill") && RitualWheel.mask != 0) show(mc, "skill");
        else if (fresh("points") && PlayerStats.free(SystemClient.level(), SystemClient.stats) > 0) show(mc, "points");
    }

    private static boolean fresh(String hint) { return !seen.contains(hint); }

    private static File file(Minecraft mc) { return new File(mc.mcDataDir, "config/necrocraft-hints.txt"); }

    private static void load(Minecraft mc) {
        seen = new HashSet<>();
        try {
            if (file(mc).exists()) seen.addAll(Files.readAllLines(file(mc).toPath(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // An unreadable file only means that the hints come again.
        }
    }

    private static void show(Minecraft mc, String hint) {
        current = hint;
        left = SHOWN_TICKS;
        seen.add(hint);
        try {
            file(mc).getParentFile().mkdirs();
            Files.write(file(mc).toPath(), java.util.Collections.singletonList(hint), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // The hint is remembered until the game is closed.
        }
    }

    private static String key(String name) {
        for (KeyBinding binding : Minecraft.getMinecraft().gameSettings.keyBindings)
            if (binding.getKeyDescription().equals(name)) return "§e[" + binding.getDisplayName() + "]§r";
        return "?";
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || current == null || mc.currentScreen != null
                || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) return;
        Object[] keys = new Object[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) keys[i] = key(KEYS[i]);
        List<String> lines = new ArrayList<>();
        for (String step : I18n.format("necrocraft.hint." + current, keys).split("\\|"))
            lines.addAll(SmoothFont.get().listFormattedStringToWidth(step.trim(), WIDTH - 12));
        int height = 22 + lines.size() * 10;
        int x = event.getResolution().getScaledWidth() - WIDTH - 4, y = event.getResolution().getScaledHeight() / 2 - height / 2;
        Gui.drawRect(x - 1, y - 1, x + WIDTH + 1, y + height + 1, 0xff4fc3ff);
        Gui.drawRect(x, y, x + WIDTH, y + height, 0xee091426);
        SmoothFont.get().drawStringWithShadow(I18n.format("necrocraft.hint.title"), x + 6, y + 5, 0x7fd2ff);
        for (int i = 0; i < lines.size(); i++) SmoothFont.get().drawStringWithShadow(lines.get(i), x + 6, y + 18 + i * 10, 0xe4f3ff);
        // A thin line runs out with the time.
        Gui.drawRect(x, y + height - 1, x + WIDTH * left / SHOWN_TICKS, y + height, 0xff8fe0ff);
    }
}
