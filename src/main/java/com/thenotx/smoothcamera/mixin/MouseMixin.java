package com.thenotx.smoothcamera.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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

/**
 * Wraps only the final look delta sent to ClientPlayerEntity.changeLookDirection,
 * preserving vanilla mouse sensitivity, raw input, and spyglass scaling.
 * Uses MixinExtras @WrapOperation (bundled with Fabric Loader) instead of @Redirect so that other mods wrapping
 * the same call chain with @WrapOperation can coexist; a second @Redirect on the same call would crash the game.
 */
@Mixin(value = Mouse.class, priority = 1200)
public abstract class MouseMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @WrapOperation(
            method = "updateMouse",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"
            )
    )
    private void smoothcamera$smoothLookDirection(ClientPlayerEntity player, double cursorDeltaX, double cursorDeltaY,
                                                  Operation<Void> original) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();

        // Yield to vanilla if disabled, if vanilla cinematic camera is active, or if another entity is the camera
        // (freecam / spectate / replay).
        if (!manager.isActive() || !config.rotationEnabled || this.client.options.smoothCameraEnabled
                || this.client.getCameraEntity() != player) {
            original.call(player, cursorDeltaX, cursorDeltaY);
            return;
        }

        double outX = cursorDeltaX;
        double outY = cursorDeltaY;
        try {
            CameraRotationController rotation = manager.getRotationController();
            rotation.processLookDelta(cursorDeltaX, cursorDeltaY, manager.getFrameDelta(), config);
            outX = rotation.getOutX();
            outY = rotation.getOutY();
        } catch (Throwable t) {
            manager.onModuleFailure("mouse", t);
        }
        original.call(player, outX, outY);
    }
}
