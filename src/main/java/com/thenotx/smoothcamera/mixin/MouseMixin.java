package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.CameraRotationController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Intercepts only the final look delta sent to ClientPlayerEntity.changeLookDirection,
 * preserving vanilla mouse sensitivity, raw input, and spyglass scaling.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Redirect(
            method = "updateMouse",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"
            )
    )
    private void smoothcamera$smoothLookDirection(ClientPlayerEntity player, double cursorDeltaX, double cursorDeltaY) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();

        // Yield to vanilla if disabled or if vanilla cinematic camera (smoothCameraEnabled) is active
        if (!config.enabled || !config.rotationEnabled || this.client.options.smoothCameraEnabled) {
            player.changeLookDirection(cursorDeltaX, cursorDeltaY);
            return;
        }

        CameraRotationController rotation = manager.getRotationController();
        rotation.processLookDelta(cursorDeltaX, cursorDeltaY, manager.getFrameDelta(), config);
        player.changeLookDirection(rotation.getOutX(), rotation.getOutY());
    }
}
