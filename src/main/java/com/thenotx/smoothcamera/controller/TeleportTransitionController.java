package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;

/**
 * Purely visual camera offset smoothing for Ender Pearl teleports.
 * Never delays, alters, or desynchronizes the vanilla player teleport.
 */
public final class TeleportTransitionController {
    private static final double MIN_TELEPORT_DIST_SQ = 4.0;      // >= 2 blocks
    private static final double MAX_TELEPORT_DIST_SQ = 4096.0;   // <= 64 blocks (safety cap)
    private static final long PEARL_WINDOW_NANOS = 8_000_000_000L; // 8 seconds after throwing a pearl

    private long lastPearlThrowNanos;

    private boolean active;
    private float elapsed;

    private double startOffsetX;
    private double startOffsetY;
    private double startOffsetZ;

    private double currentOffsetX;
    private double currentOffsetY;
    private double currentOffsetZ;

    public void markEnderPearlThrown() {
        this.lastPearlThrowNanos = System.nanoTime();
    }

    /**
     * Called when a sudden client position jump is detected in the same world.
     * Triggers a short visual camera offset only if an Ender Pearl was recently thrown.
     */
    public void onPotentialTeleport(double oldX, double oldY, double oldZ,
                                    double newX, double newY, double newZ,
                                    SmoothCameraConfig config) {
        if (!config.enabled || !config.enderPearlEnabled) {
            return;
        }

        long now = System.nanoTime();
        if (now - this.lastPearlThrowNanos > PEARL_WINDOW_NANOS) {
            return;
        }

        double dx = oldX - newX;
        double dy = oldY - newY;
        double dz = oldZ - newZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        if (distSq < MIN_TELEPORT_DIST_SQ || distSq > MAX_TELEPORT_DIST_SQ) {
            return;
        }

        // Preserve any ongoing offset cleanly and start short decay toward (0, 0, 0)
        this.startOffsetX = this.currentOffsetX + dx;
        this.startOffsetY = this.currentOffsetY + dy;
        this.startOffsetZ = this.currentOffsetZ + dz;
        this.currentOffsetX = this.startOffsetX;
        this.currentOffsetY = this.startOffsetY;
        this.currentOffsetZ = this.startOffsetZ;
        this.elapsed = 0.0f;
        this.active = true;
    }

    public void update(float dt, SmoothCameraConfig config) {
        if (!this.active) {
            return;
        }
        if (!config.enabled || !config.enderPearlEnabled) {
            reset();
            return;
        }

        float duration = Math.max(0.05f, config.enderPearlDuration);
        this.elapsed += dt;
        float rawProgress = this.elapsed / duration;

        if (rawProgress >= 1.0f) {
            reset();
            return;
        }

        float t = SmoothInterpolation.evaluateProgress(rawProgress, config.enderPearlSmoothness, config.enderPearlEasing);
        double remaining = 1.0 - t;
        this.currentOffsetX = this.startOffsetX * remaining;
        this.currentOffsetY = this.startOffsetY * remaining;
        this.currentOffsetZ = this.startOffsetZ * remaining;
    }

    public boolean isActive() {
        return active;
    }

    public double getOffsetX() {
        return currentOffsetX;
    }

    public double getOffsetY() {
        return currentOffsetY;
    }

    public double getOffsetZ() {
        return currentOffsetZ;
    }

    public void reset() {
        this.active = false;
        this.elapsed = 0.0f;
        this.startOffsetX = 0.0;
        this.startOffsetY = 0.0;
        this.startOffsetZ = 0.0;
        this.currentOffsetX = 0.0;
        this.currentOffsetY = 0.0;
        this.currentOffsetZ = 0.0;
    }
}
