package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.EasingMode;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/**
 * Handles purely visual camera height smoothing when stepping up/down blocks, slabs and stairs.
 * Bed enter/leave smoothing lives in {@link SleepTransitionController}.
 */
public final class MovementTransitionController {
    private static final double MAX_STEP_DELTA = 1.35;
    private static final double MIN_STEP_DELTA = 0.12;

    private boolean initialized;
    private double lastCameraY;
    private double stepOffsetY;

    /**
     * @param suppress true while another effect owns the camera height (sleep blend, dimension fall).
     */
    public void update(Entity focusedEntity, double targetCameraY, float dt, SmoothCameraConfig config, boolean suppress) {
        if (focusedEntity == null || !config.enabled) {
            reset();
            return;
        }

        if (!this.initialized) {
            this.lastCameraY = targetCameraY;
            this.initialized = true;
            return;
        }

        double deltaY = targetCameraY - this.lastCameraY;
        this.lastCameraY = targetCameraY;

        boolean sleeping = focusedEntity instanceof LivingEntity living && living.isSleeping();
        if (suppress || sleeping || !config.stepEnabled) {
            this.stepOffsetY = 0.0;
            return;
        }

        double absDelta = Math.abs(deltaY);
        if (focusedEntity.isOnGround() && absDelta >= MIN_STEP_DELTA && absDelta <= MAX_STEP_DELTA) {
            this.stepOffsetY = SmoothInterpolation.clamp(this.stepOffsetY - deltaY, -MAX_STEP_DELTA, MAX_STEP_DELTA);
        }
        if (Math.abs(this.stepOffsetY) > 1.0e-4) {
            this.stepOffsetY = SmoothInterpolation.approach(
                    this.stepOffsetY, 0.0, dt,
                    config.stepSpeed, config.stepSmoothness, EasingMode.EASE_OUT
            );
            if (Math.abs(this.stepOffsetY) < 1.0e-4) {
                this.stepOffsetY = 0.0;
            }
        }
    }

    public double getTotalOffsetY() {
        return this.stepOffsetY;
    }

    public void reset() {
        this.initialized = false;
        this.lastCameraY = 0.0;
        this.stepOffsetY = 0.0;
    }
}
