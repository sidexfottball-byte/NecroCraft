package studio.osx2.necrocraft.client;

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
            new KeyBinding("key.necrocraft.rank_dash", Keyboard.KEY_C, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.rank_ward", Keyboard.KEY_L, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.rank_hook", Keyboard.KEY_F7, "key.categories.necrocraft")};

    private RankSkillKeys() {}

    static void register() {
        for (KeyBinding key : KEYS) ClientRegistry.registerKeyBinding(key);
    }

    static String name(int skill) { return KEYS[skill].getDisplayName(); }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        for (int i = 0; i < KEYS.length; i++) {
            while (KEYS[i].isPressed()) {
                if (client.world != null && client.currentScreen == null) BestiaryProgressNetwork.systemAction(10 + i, "");
            }
        }
    }
}
