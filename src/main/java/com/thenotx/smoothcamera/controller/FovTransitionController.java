package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;

/**
 * Smoothly interpolates FOV transitions caused by sprinting without modifying sprint mechanics.
 */
public final class FovTransitionController {
    private boolean initialized;
    private float currentFov;

    public float processFov(float vanillaFov, float dt, SmoothCameraConfig config) {
        if (!config.enabled || !config.sprintFovEnabled) {
            this.initialized = false;
            this.currentFov = vanillaFov;
            return vanillaFov;
        }

        if (!this.initialized || Math.abs(vanillaFov - this.currentFov) > 35.0f) {
            // Snap on initial frame or extreme changes (e.g., spyglass zoom)
            this.currentFov = vanillaFov;
            this.initialized = true;
            return vanillaFov;
        }

        this.currentFov = SmoothInterpolation.approach(
                this.currentFov, vanillaFov, dt,
                config.fovTransitionSpeed, config.fovSmoothness, config.fovEasing
        );
        return this.currentFov;
    }

    public void reset() {
        this.initialized = false;
        this.currentFov = 0.0f;
    }
}
