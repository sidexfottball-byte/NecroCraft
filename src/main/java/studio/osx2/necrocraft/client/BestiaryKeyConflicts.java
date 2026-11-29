package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import studio.osx2.necrocraft.NecroCraft;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class BestiaryKeyConflicts {
    private static boolean checkedSavedBindings;
    private static GuiControls rejectedScreen;
    private static KeyBinding rejectedBinding;
    private static String rejection;

    private BestiaryKeyConflicts() {}

    static boolean isNecroCraft(KeyBinding binding) {
        return binding.getKeyDescription().startsWith("key.necrocraft.");
    }

    static boolean isNarratorChord(int keyCode) {
        return keyCode == Keyboard.KEY_B && GuiScreen.isCtrlKeyDown();
    }

    private static boolean isReserved(int keyCode, KeyModifier modifier) {
        return keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_F1 || keyCode == Keyboard.KEY_F3
                || keyCode == Keyboard.KEY_B && modifier == KeyModifier.CONTROL;
    }

    @Nullable
    private static KeyBinding conflict(GameSettings settings, KeyBinding binding, int code, KeyModifier modifier, boolean repair) {
        boolean necroCraft = isNecroCraft(binding);
        for (KeyBinding other : settings.keyBindings) {
            int otherCode = other.getKeyCode();
            if (other == binding || otherCode == Keyboard.KEY_NONE || !necroCraft && !isNecroCraft(other)
                    || repair && binding == RitualWheel.KEY && isNecroCraft(other)) continue;
            KeyModifier otherModifier = other.getKeyModifier();
            // NecroCraft uses Forge's universal context. In-game an unmodified binding reserves its base key.
            if (modifier.matches(otherCode) || otherModifier.matches(code) || code == otherCode
                    && (modifier == otherModifier || modifier == KeyModifier.NONE || otherModifier == KeyModifier.NONE)) {
                return other;
            }
        }
        return null;
    }

    @Nullable
    static String problem(GameSettings settings, KeyBinding binding, int code, KeyModifier modifier) {
        if (code == Keyboard.KEY_NONE) return null;
        if (isNecroCraft(binding) && isReserved(code, modifier)) {
            return I18n.format("necrocraft.bestiary.binding.reserved", modifier.getLocalizedComboName(code));
        }
        KeyBinding other = conflict(settings, binding, code, modifier, false);
        return other == null ? null : I18n.format("necrocraft.bestiary.binding.occupied", I18n.format(other.getKeyDescription()));
    }

    @SubscribeEvent
    public static void onFirstClientTick(TickEvent.ClientTickEvent event) {
        if (checkedSavedBindings || event.phase != TickEvent.Phase.END) return;
        checkedSavedBindings = true;
        repairConflicts(Minecraft.getMinecraft().gameSettings);
    }

    private static void repairConflicts(GameSettings settings) {
        boolean changed = false;
        // Resolve the wheel first: older options could contain a pet binding on its base key.
        KeyBinding[] ordered = new KeyBinding[settings.keyBindings.length+1];
        ordered[0]=RitualWheel.KEY;
        System.arraycopy(settings.keyBindings,0,ordered,1,settings.keyBindings.length);
        for (int i=0;i<ordered.length;i++) {
            KeyBinding binding=ordered[i];
            if(i!=0 && binding==RitualWheel.KEY) continue;
            int code = binding.getKeyCode();
            if (code == Keyboard.KEY_NONE || !isNecroCraft(binding)) continue;
            KeyModifier modifier = binding.getKeyModifier();
            if (!isReserved(code, modifier) && conflict(settings, binding, code, modifier, true) == null) continue;
            int defaultCode = binding.getKeyCodeDefault();
            KeyModifier defaultModifier = binding.getKeyModifierDefault();
            if (defaultCode != Keyboard.KEY_NONE && !isReserved(defaultCode, defaultModifier)
                    && conflict(settings, binding, defaultCode, defaultModifier, true) == null) {
                binding.setToDefault();
            } else {
                binding.setKeyModifierAndCode(KeyModifier.NONE, Keyboard.KEY_NONE);
            }
            changed = true;
        }
        if (changed) {
            KeyBinding.resetKeyBindingArrayAndHash();
            KeyBinding.unPressAllKeys();
            settings.saveOptions();
        }
    }

    @SubscribeEvent
    public static void beforeKeyboardAssign(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        int code = Keyboard.getEventKey();
        char character = Keyboard.getEventCharacter();
        if (!Keyboard.getEventKeyState() && (code != Keyboard.KEY_NONE || character < ' ')) {
            // Vanilla clears GuiControls.buttonId on release. Keep capture open after a rejection.
            if (rejectedScreen != null && event.getGui() == rejectedScreen && rejectedScreen.buttonId == rejectedBinding) {
                event.setCanceled(true);
            }
            return;
        }
        if (code == Keyboard.KEY_ESCAPE) return; // The vanilla controls screen uses Esc to clear a binding.
        if (KeyModifier.isKeyCodeModifier(code)) return; // Let Forge capture the modifier before the base key.
        if (code == Keyboard.KEY_NONE && character > 0) code = character + 256;
        rejectIfOccupied(event, code);
    }

    @SubscribeEvent
    public static void beforeMouseAssign(GuiScreenEvent.MouseInputEvent.Pre event) {
        int button = Mouse.getEventButton();
        if (button >= 0 && Mouse.getEventButtonState()) rejectIfOccupied(event, button - 100);
    }

    private static void rejectIfOccupied(GuiScreenEvent event, int code) {
        if (!(event.getGui() instanceof GuiControls)) return;
        GuiControls controls = (GuiControls) event.getGui();
        KeyBinding binding = controls.buttonId;
        if (binding == null) return;
        KeyModifier modifier = KeyModifier.getActiveModifier();
        String problem = problem(Minecraft.getMinecraft().gameSettings, binding, code,
                modifier.matches(code) ? KeyModifier.NONE : modifier);
        if (problem != null) {
            rejectedScreen = controls;
            rejectedBinding = binding;
            rejection = problem;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void afterControlsClick(GuiScreenEvent.MouseInputEvent.Post event) {
        // Reset and Reset All restore defaults without entering the key capture mode.
        if (event.getGui() instanceof GuiControls && ((GuiControls)event.getGui()).buttonId==null
                && Mouse.getEventButton() == 0 && Mouse.getEventButtonState()) {
            repairConflicts(Minecraft.getMinecraft().gameSettings);
        }
    }

    @SubscribeEvent
    public static void drawRejection(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (rejectedScreen != null && (event.getGui() != rejectedScreen || rejectedScreen.buttonId != rejectedBinding)) {
            rejectedScreen = null;
            rejectedBinding = null;
            rejection = null;
        }
        if (rejectedScreen != null) {
            GuiScreen screen = event.getGui();
            GuiScreen.drawRect(0, screen.height - 52, screen.width, screen.height - 30, 0xe0202020);
            Minecraft.getMinecraft().fontRenderer.drawSplitString(rejection, 5, screen.height - 50, screen.width - 10, 0xffffa794);
        }
    }
}
