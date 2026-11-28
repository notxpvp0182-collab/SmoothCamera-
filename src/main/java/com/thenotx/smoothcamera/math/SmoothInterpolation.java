package com.thenotx.smoothcamera.math;

import com.thenotx.smoothcamera.config.EasingMode;

/**
 * Allocation-free, frame-rate independent interpolation math utilities.
 */
public final class SmoothInterpolation {
    private static final double EPSILON = 1.0e-5;

    private SmoothInterpolation() {
    }

    /**
     * Frame-rate independent exponential smoothing factor in [0, 1].
     * Higher speed => faster convergence; higher smoothness => gentler response.
     */
    public static double expFactor(double dt, double speed, double smoothness) {
        if (dt <= 0.0) return 0.0;
        double clampedSmooth = clamp(smoothness, 0.0, 0.99);
        if (clampedSmooth <= 0.001) return 1.0;
        double rate = Math.max(0.5, speed) * (1.0 - clampedSmooth * 0.88);
        return 1.0 - Math.exp(-rate * dt);
    }

    public static float expFactor(float dt, float speed, float smoothness) {
        return (float) expFactor((double) dt, (double) speed, (double) smoothness);
    }

    /**
     * Smoothly approaches target from current using exponential damping + optional easing curve.
     */
    public static double approach(double current, double target, double dt, double speed, double smoothness, EasingMode easing) {
        double diff = target - current;
        if (Math.abs(diff) < EPSILON) {
            return target;
        }
        double alpha = expFactor(dt, speed, smoothness);
        if (easing != null && easing != EasingMode.LINEAR) {
            alpha = clamp(easing.apply(alpha), 0.0, 1.0);
        }
        return current + diff * alpha;
    }

    public static float approach(float current, float target, float dt, float speed, float smoothness, EasingMode easing) {
        return (float) approach((double) current, (double) target, (double) dt, (double) speed, (double) smoothness, easing);
    }

    /**
     * Evaluates a finite-duration transition t in [0, 1] with easing and smoothness blending.
     */
    public static float evaluateProgress(float rawProgress, float smoothness, EasingMode easing) {
        float clamped = clamp(rawProgress, 0.0f, 1.0f);
        float eased = easing != null ? easing.apply(clamped) : clamped;
        float blend = clamp(smoothness, 0.0f, 1.0f);
        return lerp(clamped, eased, blend);
    }

    /**
     * Shortest-path angle interpolation in degrees.
     */
    public static float lerpAngle(float fromDeg, float toDeg, float t) {
        float delta = wrapDegrees(toDeg - fromDeg);
        return fromDeg + delta * clamp(t, 0.0f, 1.0f);
    }

    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) wrapped -= 360.0f;
        if (wrapped < -180.0f) wrapped += 360.0f;
        return wrapped;
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static double clamp(double value, double min, double max) {
        return value < min ? min : (Math.min(value, max));
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : (Math.min(value, max));
    }
}
