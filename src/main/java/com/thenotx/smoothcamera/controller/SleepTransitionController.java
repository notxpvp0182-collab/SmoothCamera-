package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.EasingMode;
import com.thenotx.smoothcamera.math.SmoothInterpolation;

/**
 * Time-based camera blend for entering and leaving a bed.
 * <p>
 * Vanilla snaps the camera position AND rotation when the player starts or stops sleeping.
 * This controller remembers the camera of the previous frame and, when the sleeping state flips,
 * blends position and rotation (shortest-path yaw) from that remembered camera to the vanilla one
 * over a fixed duration. Because position and rotation are blended together and always converge
 * on the real vanilla camera, the view never drifts away from the player/bed.
 * No Minecraft types are used so the logic is unit-testable.
 */
public final class SleepTransitionController {
    private static final double MAX_BLEND_DISTANCE_SQ = 16.0 * 16.0;

    private boolean initialized;
    private boolean wasSleeping;
    private boolean blending;
    private float t;
    private float duration = 0.6f;

    private double lastX, lastY, lastZ;
    private float lastYaw, lastPitch;

    private double fromX, fromY, fromZ;
    private float fromYaw, fromPitch;

    private double outX, outY, outZ;
    private float outYaw, outPitch;

    /**
     * @return true if the output fields should replace the camera this frame.
     */
    public boolean update(boolean sleeping,
                          double x, double y, double z, float yaw, float pitch,
                          float dt, boolean enabled, float speed, float smoothness, EasingMode easing) {
        if (!enabled) {
            reset();
            return false;
        }

        if (!this.initialized) {
            this.initialized = true;
            this.wasSleeping = sleeping;
            capture(x, y, z, yaw, pitch);
            return false;
        }

        if (sleeping != this.wasSleeping) {
            this.wasSleeping = sleeping;
            double dx = this.lastX - x;
            double dy = this.lastY - y;
            double dz = this.lastZ - z;
            if (dx * dx + dy * dy + dz * dz <= MAX_BLEND_DISTANCE_SQ) {
                this.fromX = this.lastX;
                this.fromY = this.lastY;
                this.fromZ = this.lastZ;
                this.fromYaw = this.lastYaw;
                this.fromPitch = this.lastPitch;
                this.duration = SmoothInterpolation.clamp(6.0f / Math.max(0.5f, speed), 0.2f, 2.5f);
                this.t = 0.0f;
                this.blending = true;
            } else {
                this.blending = false;
            }
        }

        if (this.blending) {
            this.t += dt / this.duration;
            if (this.t >= 1.0f) {
                this.blending = false;
            }
        }

        if (this.blending) {
            float e = SmoothInterpolation.evaluateProgress(this.t, smoothness, easing);
            this.outX = SmoothInterpolation.lerp(this.fromX, x, e);
            this.outY = SmoothInterpolation.lerp(this.fromY, y, e);
            this.outZ = SmoothInterpolation.lerp(this.fromZ, z, e);
            this.outYaw = SmoothInterpolation.lerpAngle(this.fromYaw, yaw, e);
            this.outPitch = SmoothInterpolation.lerp(this.fromPitch, pitch, e);
            capture(this.outX, this.outY, this.outZ, this.outYaw, this.outPitch);
            return true;
        }

        capture(x, y, z, yaw, pitch);
        return false;
    }

    private void capture(double x, double y, double z, float yaw, float pitch) {
        this.lastX = x;
        this.lastY = y;
        this.lastZ = z;
        this.lastYaw = yaw;
        this.lastPitch = pitch;
    }

    public boolean isBlending() {
        return this.blending;
    }

    public double getX() { return this.outX; }
    public double getY() { return this.outY; }
    public double getZ() { return this.outZ; }
    public float getYaw() { return this.outYaw; }
    public float getPitch() { return this.outPitch; }

    public void reset() {
        this.initialized = false;
        this.blending = false;
        this.wasSleeping = false;
        this.t = 0.0f;
    }
}
