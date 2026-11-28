package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.MovementTransitionController;
import com.thenotx.smoothcamera.controller.PerspectiveTransitionController;
import com.thenotx.smoothcamera.controller.TeleportTransitionController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies purely visual camera presentation offsets:
 *  - Smooth F5 perspective transition (distance + yaw flip, collision-clipped via clipToSpace)
 *  - Smooth Ender Pearl visual offset
 *  - Smooth Step / Sleep-Wake height offset
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private Vec3d pos;
    @Shadow private float cameraY;
    @Shadow private float lastCameraY;

    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void moveBy(float f, float g, float h);
    @Shadow protected abstract float clipToSpace(float f);

    @Inject(method = "update", at = @At("TAIL"))
    private void smoothcamera$applyCameraSmoothing(BlockView area, Entity focusedEntity,
                                                   boolean thirdPerson, boolean inverseView,
                                                   float tickProgress, CallbackInfo ci) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        float dt = manager.updateFrameDelta();
        SmoothCameraConfig config = manager.getConfig();

        if (!config.enabled || focusedEntity == null) {
            return;
        }

        // Compute vanilla base eye position (zero heap allocations)
        double baseX = MathHelper.lerp(tickProgress, focusedEntity.lastX, focusedEntity.getX());
        double baseY = MathHelper.lerp(tickProgress, focusedEntity.lastY, focusedEntity.getY())
                + MathHelper.lerp(tickProgress, this.lastCameraY, this.cameraY);
        double baseZ = MathHelper.lerp(tickProgress, focusedEntity.lastZ, focusedEntity.getZ());

        // 1. Update Movement (Step & Sleep/Wake) and Ender Pearl visual offsets
        MovementTransitionController movement = manager.getMovementController();
        movement.update(focusedEntity, baseY, dt, config);

        TeleportTransitionController teleport = manager.getTeleportController();
        teleport.update(dt, config);

        double offsetX = teleport.getOffsetX();
        double offsetY = movement.getTotalOffsetY() + teleport.getOffsetY();
        double offsetZ = teleport.getOffsetZ();

        // 2. Update Perspective (F5) transition
        MinecraftClient client = MinecraftClient.getInstance();
        Perspective perspective = client.options.getPerspective();
        float entityScale = focusedEntity instanceof LivingEntity living ? living.getScale() : 1.0f;
        float desiredThirdPersonDist = 4.0f * entityScale;

        PerspectiveTransitionController perspectiveController = manager.getPerspectiveController();
        perspectiveController.update(perspective, desiredThirdPersonDist, dt, config);

        if (perspectiveController.isTransitioning()) {
            float entityYaw = focusedEntity.getYaw(tickProgress);
            float entityPitch = focusedEntity.getPitch(tickProgress);

            float smoothYaw = entityYaw + perspectiveController.getCurrentYawOffset();
            float smoothPitch = entityPitch * perspectiveController.getCurrentPitchSign();

            this.setRotation(smoothYaw, smoothPitch);
            this.setPos(baseX + offsetX, baseY + offsetY, baseZ + offsetZ);

            float dist = perspectiveController.getCurrentDistance();
            if (dist > 0.001f) {
                this.moveBy(-this.clipToSpace(dist), 0.0f, 0.0f);
            }
        } else if (offsetX != 0.0 || offsetY != 0.0 || offsetZ != 0.0) {
            // Apply subtle step/sleep/teleport offset on top of vanilla camera position
            this.setPos(this.pos.x + offsetX, this.pos.y + offsetY, this.pos.z + offsetZ);
        }
    }
}
