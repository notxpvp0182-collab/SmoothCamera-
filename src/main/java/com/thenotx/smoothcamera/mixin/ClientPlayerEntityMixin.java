package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Read-only observation of client position jumps (for Ender Pearl visual camera transition)
 * and client-side smoothing of Nether Portal visual intensity without altering portal mechanics.
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
    @Shadow public float nauseaIntensity;
    @Shadow public float lastNauseaIntensity;

    @Unique private boolean smoothcamera$hasLastPos;
    @Unique private double smoothcamera$lastX;
    @Unique private double smoothcamera$lastY;
    @Unique private double smoothcamera$lastZ;

    @Inject(method = "tick", at = @At("TAIL"))
    private void smoothcamera$observePositionAndPortal(CallbackInfo ci) {
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();

        double x = self.getX();
        double y = self.getY();
        double z = self.getZ();

        if (this.smoothcamera$hasLastPos && config.enabled && config.enderPearlEnabled && self.isAlive()) {
            manager.getTeleportController().onPotentialTeleport(
                    this.smoothcamera$lastX, this.smoothcamera$lastY, this.smoothcamera$lastZ,
                    x, y, z, config
            );
        }

        this.smoothcamera$lastX = x;
        this.smoothcamera$lastY = y;
        this.smoothcamera$lastZ = z;
        this.smoothcamera$hasLastPos = true;

        // Smooth Nether Portal visual intensity presentation only
        if (config.enabled && config.portalTransitionEnabled) {
            float smoothed = manager.getVisualController()
                    .smoothPortalIntensity(this.nauseaIntensity, 0.05f, config);
            this.lastNauseaIntensity = this.nauseaIntensity;
            this.nauseaIntensity = smoothed;
        }
    }
}
