package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.EasingMode;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/**
 * Handles purely visual camera height smoothing for:
 *  - Stepping up/down blocks, slabs, and stairs
 *  - Entering and leaving a bed (Sleep / Wake camera)
 */
public final class MovementTransitionController {
    private static final double MAX_STEP_DELTA = 1.35;
    private static final double MIN_STEP_DELTA = 0.12;
    private static final double SLEEP_MAX_OFFSET = 2.5;

    private boolean initialized;
    private double lastCameraY;
    private double stepOffsetY;

    private boolean wasSleeping;
    private boolean sleepTransitionActive;
    private double sleepOffsetY;

    public void update(Entity focusedEntity, double targetCameraY, float dt, SmoothCameraConfig config) {
        if (focusedEntity == null || !config.enabled) {
            reset();
            return;
        }

        if (!this.initialized) {
            this.lastCameraY = targetCameraY;
            this.wasSleeping = focusedEntity instanceof LivingEntity living && living.isSleeping();
            this.initialized = true;
            return;
        }

        boolean isSleeping = focusedEntity instanceof LivingEntity living && living.isSleeping();
        double deltaY = targetCameraY - this.lastCameraY;
        this.lastCameraY = targetCameraY;

        // Sleep / Wake transition
        if (config.sleepWakeEnabled && isSleeping != this.wasSleeping) {
            this.wasSleeping = isSleeping;
            double clamped = SmoothInterpolation.clamp(-deltaY, -SLEEP_MAX_OFFSET, SLEEP_MAX_OFFSET);
            this.sleepOffsetY += clamped;
            this.sleepTransitionActive = true;
        } else {
            this.wasSleeping = isSleeping;
        }

        if (this.sleepTransitionActive) {
            if (!config.sleepWakeEnabled) {
                this.sleepOffsetY = 0.0;
                this.sleepTransitionActive = false;
            } else {
                this.sleepOffsetY = SmoothInterpolation.approach(
                        this.sleepOffsetY, 0.0, dt,
                        config.sleepSpeed, config.sleepSmoothness, config.sleepEasing
                );
                if (Math.abs(this.sleepOffsetY) < 1.0e-4) {
                    this.sleepOffsetY = 0.0;
                    this.sleepTransitionActive = false;
                }
            }
        }

        // Smooth Step / Camera Height transition (only when grounded/stepping, never during sleep/teleport)
        if (config.stepEnabled && !isSleeping && !this.sleepTransitionActive) {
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
        } else {
            this.stepOffsetY = 0.0;
        }
    }

    public double getTotalOffsetY() {
        return this.stepOffsetY + this.sleepOffsetY;
    }

    public void reset() {
        this.initialized = false;
        this.lastCameraY = 0.0;
        this.stepOffsetY = 0.0;
        this.wasSleeping = false;
        this.sleepTransitionActive = false;
        this.sleepOffsetY = 0.0;
    }
}
