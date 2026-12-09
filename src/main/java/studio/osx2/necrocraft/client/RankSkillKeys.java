package studio.osx2.necrocraft.client;

import java.io.File;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraft;

/** The keys of the rank skills: lunge, shell and grapple. Each sends its number to the server, which checks the rank. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
final class RankSkillKeys {
    static final KeyBinding[] KEYS = {
            new KeyBinding("key.necrocraft.rank_dash", Keyboard.KEY_H, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.rank_ward", Keyboard.KEY_J, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.rank_hook", Keyboard.KEY_F7, "key.categories.necrocraft")};

    private RankSkillKeys() {}

    static void register() {
        for (KeyBinding key : KEYS) ClientRegistry.registerKeyBinding(key);
    }

    static String name(int skill) { return KEYS[skill].getDisplayName(); }

    private static boolean moved;

    /**
     * The old keys of three skills were Minecraft's own: achievements and the creative hotbars. A player who never changed
     * them is moved once to the new keys; a key chosen by hand stays.
     */
    private static void moveOldKeys(Minecraft client) {
        moved = true;
        File done = new File(client.mcDataDir, "config/necrocraft-keys-2.txt");
        if (done.exists()) return;
        move(client, RitualWheel.KEY, Keyboard.KEY_X, Keyboard.KEY_Z);
        move(client, KEYS[0], Keyboard.KEY_C, Keyboard.KEY_H);
        move(client, KEYS[1], Keyboard.KEY_L, Keyboard.KEY_J);
        KeyBinding.resetKeyBindingArrayAndHash();
        try {
            done.getParentFile().mkdirs();
            done.createNewFile();
        } catch (IOException ignored) {
            // Without the mark the same check merely runs again.
        }
    }

    private static void move(Minecraft client, KeyBinding key, int from, int to) {
        if (key.getKeyCode() == from) client.gameSettings.setOptionKeyBinding(key, to);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        if (!moved && client.currentScreen != null) moveOldKeys(client);

        for (int i = 0; i < KEYS.length; i++) {
            while (KEYS[i].isPressed()) {
                if (client.world != null && client.currentScreen == null) BestiaryProgressNetwork.systemAction(10 + i, "");
            }
        }
    }
}
