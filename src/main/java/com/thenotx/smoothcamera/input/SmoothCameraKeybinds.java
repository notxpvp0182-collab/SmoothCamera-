package com.thenotx.smoothcamera.input;

import com.thenotx.smoothcamera.SmoothCameraClient;
import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.gui.SmoothCameraScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Registers the native Minecraft keybindings in the "Smooth Camera" category:
 *  - Toggle Smooth Camera
 *  - Open Smooth Camera Settings
 * Both are Not Bound by default (GLFW_KEY_UNKNOWN) so no keys are forced and no vanilla binding can conflict;
 * Minecraft's controls screen highlights conflicts if the user later picks a key that is already used.
 */
public final class SmoothCameraKeybinds {
    private static final KeyBinding.Category CATEGORY =
            new KeyBinding.Category(Identifier.of(SmoothCameraClient.MOD_ID, "main"));

    private static KeyBinding toggleKey;
    private static KeyBinding settingsKey;

    private SmoothCameraKeybinds() {
    }

    public static void register() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.smoothcamera.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN, // Not Bound by default
                CATEGORY
        ));

        settingsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.smoothcamera.settings",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN, // Not Bound by default
                CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) {
                SmoothCameraManager manager = SmoothCameraManager.getInstance();
                SmoothCameraConfig config = manager.getConfig();
                config.enabled = !config.enabled;
                config.save();

                if (!config.enabled) {
                    manager.resetAll();
                }

                if (client.player != null) {
                    client.player.sendMessage(
                            Text.translatable(config.enabled ? "smoothcamera.status.on" : "smoothcamera.status.off"),
                            true
                    );
                }
            }

            while (settingsKey.wasPressed()) {
                // Key presses are only delivered with no screen open, so this never stacks on top of another GUI.
                if (client.currentScreen == null) {
                    client.setScreen(new SmoothCameraScreen(null));
                }
            }
        });
    }
}
