package com.thenotx.smoothcamera.controller;

/**
 * Timer for the custom Totem of Undying pop effect (screen burst + brief FOV punch).
 * The vanilla floating-totem render is left untouched; this adds to it.
 */
public final class TotemAnimationController {
    public static final float DURATION = 1.1f;

    private float timer = -1.0f;

    public void trigger() {
        this.timer = 0.0f;
    }

    public void update(float dt) {
        if (this.timer < 0.0f) {
            return;
        }
        this.timer += Math.min(dt, 0.1f);
        if (this.timer >= DURATION) {
            this.timer = -1.0f;
        }
    }

    public boolean isActive() {
        return this.timer >= 0.0f;
    }

    /** 0..1 while active, -1 otherwise. */
    public float getProgress() {
        return this.timer < 0.0f ? -1.0f : this.timer / DURATION;
    }

    /** Small FOV change in degrees (narrow then relax). */
    public float getFovPunch() {
        if (this.timer < 0.0f) {
            return 0.0f;
        }
        float p = this.timer / DURATION;
        return -7.0f * (float) Math.sin(Math.PI * Math.min(1.0f, p)) * (1.0f - p);
    }

    public void reset() {
        this.timer = -1.0f;
    }
}
