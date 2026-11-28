package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;

/**
 * Smooths raw mouse look deltas into responsive, frame-rate independent camera rotation
 * without modifying mouse sensitivity or introducing noticeable input lag.
 */
public final class CameraRotationController {
    private static final double STOP_EPSILON = 1.0e-4;

    private double remainingX;
    private double remainingY;
    private double outX;
    private double outY;

    public void processLookDelta(double rawDeltaX, double rawDeltaY, double dt, SmoothCameraConfig config) {
        if (!config.enabled || !config.rotationEnabled || config.interpolationStrength <= 0.001f) {
            reset();
            this.outX = rawDeltaX;
            this.outY = rawDeltaY;
            return;
        }

        // Accumulate target delta so 100% of mouse travel is preserved (zero drift)
        this.remainingX += rawDeltaX;
        this.remainingY += rawDeltaY;

        if (Math.abs(this.remainingX) < STOP_EPSILON && Math.abs(this.remainingY) < STOP_EPSILON) {
            this.remainingX = 0.0;
            this.remainingY = 0.0;
            this.outX = 0.0;
            this.outY = 0.0;
            return;
        }

        double alphaX = computeAlpha(dt, config.rotationSpeed, config.horizontalSmoothness, config);
        double alphaY = computeAlpha(dt, config.rotationSpeed, config.verticalSmoothness, config);

        double stepX = this.remainingX * alphaX;
        double stepY = this.remainingY * alphaY;

        // Blend between instant vanilla delta and smoothed delta using interpolationStrength
        double strength = config.interpolationStrength;
        double finalX = SmoothInterpolation.lerp(this.remainingX, stepX, strength);
        double finalY = SmoothInterpolation.lerp(this.remainingY, stepY, strength);

        this.remainingX -= finalX;
        this.remainingY -= finalY;

        if (Math.abs(this.remainingX) < STOP_EPSILON) {
            finalX += this.remainingX;
            this.remainingX = 0.0;
        }
        if (Math.abs(this.remainingY) < STOP_EPSILON) {
            finalY += this.remainingY;
            this.remainingY = 0.0;
        }

        this.outX = finalX;
        this.outY = finalY;
    }

    private double computeAlpha(double dt, float speed, float smoothness, SmoothCameraConfig config) {
        if (smoothness <= 0.001f) {
            return 1.0;
        }
        double alpha = SmoothInterpolation.expFactor(dt, speed, smoothness);
        if (config.rotationEasing != null) {
            alpha = SmoothInterpolation.clamp(config.rotationEasing.apply(alpha), 0.0, 1.0);
        }
        return SmoothInterpolation.clamp(alpha, 0.02, 1.0);
    }

    public double getOutX() {
        return outX;
    }

    public double getOutY() {
        return outY;
    }

    public void reset() {
        this.remainingX = 0.0;
        this.remainingY = 0.0;
        this.outX = 0.0;
        this.outY = 0.0;
    }
}
