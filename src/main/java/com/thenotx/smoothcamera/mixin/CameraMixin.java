package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.compat.CompatHelper;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.DimensionTransitionController;
import com.thenotx.smoothcamera.controller.MovementTransitionController;
import com.thenotx.smoothcamera.controller.PerspectiveTransitionController;
import com.thenotx.smoothcamera.controller.SleepTransitionController;
import com.thenotx.smoothcamera.controller.TeleportTransitionController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies purely visual camera presentation offsets:
 *  - Smooth F5 perspective transition (distance + yaw flip, collision-clipped via clipToSpace)
 *  - Smooth Ender Pearl visual offset
 *  - Smooth step height
 *  - End arrival falling descent
 *  - Bed enter/leave blend of position + rotation
 * Runs at TAIL (late priority) so other mods' camera changes are already applied and we blend on top.
 */
@Mixin(value = Camera.class, priority = 1200)
public abstract class CameraMixin {
    @Shadow private Vec3d pos;
    @Shadow private float cameraY;
    @Shadow private float lastCameraY;
    @Shadow private boolean thirdPerson;

    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void moveBy(float f, float g, float h);
    @Shadow protected abstract float clipToSpace(float f);
    @Shadow public abstract float getYaw();
    @Shadow public abstract float getPitch();

    @Inject(method = "update", at = @At("TAIL"))
    private void smoothcamera$applyCameraSmoothing(World area, Entity focusedEntity,
                                                   boolean thirdPerson, boolean inverseView,
                                                   float tickProgress, CallbackInfo ci) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        float dt = manager.updateFrameDelta();
        SmoothCameraConfig config = manager.getConfig();

        if (!manager.isActive() || focusedEntity == null) {
            return;
        }

        try {
            smoothcamera$apply(manager, config, focusedEntity, tickProgress, dt);
        } catch (Throwable t) {
            manager.onModuleFailure("camera", t);
        }
    }

    private void smoothcamera$apply(SmoothCameraManager manager, SmoothCameraConfig config,
                                    Entity focusedEntity, float tickProgress, float dt) {
        MinecraftClient client = MinecraftClient.getInstance();
        // Freecam / replay / spectate cameras use a different focused entity: never alter those.
        boolean playerView = focusedEntity == client.player;
        boolean yieldPosition = CompatHelper.yieldCameraPosition(config);

        DimensionTransitionController dimension = manager.getDimensionController();
        SleepTransitionController sleep = manager.getSleepController();

        double baseX = MathHelper.lerp(tickProgress, focusedEntity.lastX, focusedEntity.getX());
        double baseY = MathHelper.lerp(tickProgress, focusedEntity.lastY, focusedEntity.getY())
                + MathHelper.lerp(tickProgress, this.lastCameraY, this.cameraY);
        double baseZ = MathHelper.lerp(tickProgress, focusedEntity.lastZ, focusedEntity.getZ());

        float endYOffset = playerView && !yieldPosition ? dimension.getEndCameraYOffset() : 0.0f;

        MovementTransitionController movement = manager.getMovementController();
        movement.update(focusedEntity, baseY, dt, config,
                sleep.isBlending() || dimension.isEndActive() || !playerView || yieldPosition);

        TeleportTransitionController teleport = manager.getTeleportController();
        teleport.update(dt, config);

        double offsetX = teleport.getOffsetX();
        double offsetY = movement.getTotalOffsetY() + teleport.getOffsetY() + endYOffset;
        double offsetZ = teleport.getOffsetZ();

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
            this.thirdPerson = dist > 0.25f;
        } else if (offsetX != 0.0 || offsetY != 0.0 || offsetZ != 0.0) {
            this.setPos(this.pos.x + offsetX, this.pos.y + offsetY, this.pos.z + offsetZ);
        }

        if (!playerView) {
            sleep.reset();
            return;
        }

        // End arrival: look down while falling, straightening out as the camera lands.
        float endPitch = dimension.getEndPitchOffset();
        if (endPitch != 0.0f && !yieldPosition) {
            this.setRotation(this.getYaw(), MathHelper.clamp(this.getPitch() + endPitch, -90.0f, 90.0f));
        }

        // Bed enter / leave: blend position + rotation from the previous frame's camera.
        boolean sleeping = focusedEntity instanceof LivingEntity living && living.isSleeping();
        boolean blended = sleep.update(sleeping,
                this.pos.x, this.pos.y, this.pos.z, this.getYaw(), this.getPitch(),
                dt, config.sleepWakeEnabled && !yieldPosition,
                config.sleepSpeed, config.sleepSmoothness, config.sleepEasing);
        if (blended) {
            this.setRotation(sleep.getYaw(), sleep.getPitch());
            this.setPos(sleep.getX(), sleep.getY(), sleep.getZ());
        }
    }
}
