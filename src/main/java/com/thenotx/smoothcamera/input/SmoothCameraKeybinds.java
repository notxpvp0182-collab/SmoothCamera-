package com.thenotx.smoothcamera.input;

import com.thenotx.smoothcamera.SmoothCameraClient;
import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Registers the native Minecraft keybinding for toggling Smooth Camera.
 * Default state is Not Bound (GLFW_KEY_UNKNOWN) so no keys are forced.
 */
public final class SmoothCameraKeybinds {
    private static final KeyBinding.Category CATEGORY =
            new KeyBinding.Category(Identifier.of(SmoothCameraClient.MOD_ID, "main"));

    private static KeyBinding toggleKey;

    private SmoothCameraKeybinds() {
    }

    public static void register() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.smoothcamera.toggle",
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
        });
    }
}
