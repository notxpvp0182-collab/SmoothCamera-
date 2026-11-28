package com.thenotx.smoothcamera.config;

import net.minecraft.text.Text;

/**
 * Centralized easing curves used across all Smooth Camera controllers.
 * All math is primitive and allocation-free.
 */
public enum EasingMode {
    LINEAR("smoothcamera.easing.linear"),
    SMOOTH("smoothcamera.easing.smooth"),
    EASE_IN("smoothcamera.easing.ease_in"),
    EASE_OUT("smoothcamera.easing.ease_out"),
    EASE_IN_OUT("smoothcamera.easing.ease_in_out");

    private final String translationKey;

    EasingMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public Text getDisplayName() {
        return Text.translatable(this.translationKey);
    }

    public double apply(double t) {
        if (t <= 0.0) return 0.0;
        if (t >= 1.0) return 1.0;

        return switch (this) {
            case LINEAR -> t;
            case SMOOTH -> t * t * (3.0 - 2.0 * t); // Smoothstep
            case EASE_IN -> t * t * t;
            case EASE_OUT -> {
                double inv = 1.0 - t;
                yield 1.0 - inv * inv * inv;
            }
            case EASE_IN_OUT -> t < 0.5
                    ? 4.0 * t * t * t
                    : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) * 0.5;
        };
    }

    public float apply(float t) {
        return (float) apply((double) t);
    }
}
