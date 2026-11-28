package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;
import net.minecraft.client.option.Perspective;

/**
 * Smoothly interpolates F5 perspective switches between First Person, Third Person Back,
 * and Third Person Front without altering player position, collision, or gameplay.
 */
public final class PerspectiveTransitionController {
    private Perspective lastPerspective;
    private boolean transitioning;
    private float elapsed;

    private float startDistance;
    private float targetDistance;
    private float currentDistance;

    private float startYawOffset;
    private float targetYawOffset;
    private float currentYawOffset;

    private float startPitchSign;
    private float targetPitchSign;
    private float currentPitchSign = 1.0f;

    public void update(Perspective currentPerspective, float desiredThirdPersonDistance, float dt, SmoothCameraConfig config) {
        if (!config.enabled || !config.perspectiveEnabled || currentPerspective == null) {
            snapTo(currentPerspective, desiredThirdPersonDistance);
            return;
        }

        if (this.lastPerspective == null) {
            snapTo(currentPerspective, desiredThirdPersonDistance);
            return;
        }

        if (currentPerspective != this.lastPerspective) {
            this.startDistance = this.currentDistance;
            this.targetDistance = distanceFor(currentPerspective, desiredThirdPersonDistance);

            this.startYawOffset = this.currentYawOffset;
            this.targetYawOffset = yawOffsetFor(currentPerspective);

            this.startPitchSign = this.currentPitchSign;
            this.targetPitchSign = pitchSignFor(currentPerspective);

            this.elapsed = 0.0f;
            this.transitioning = true;
            this.lastPerspective = currentPerspective;
        }

        if (!this.transitioning) {
            this.currentDistance = distanceFor(currentPerspective, desiredThirdPersonDistance);
            this.currentYawOffset = yawOffsetFor(currentPerspective);
            this.currentPitchSign = pitchSignFor(currentPerspective);
            return;
        }

        // Update target distance in case vehicle/scale changes mid-transition
        this.targetDistance = distanceFor(currentPerspective, desiredThirdPersonDistance);

        float duration = Math.max(0.05f, config.perspectiveDuration);
        this.elapsed += dt;
        float rawProgress = this.elapsed / duration;

        if (rawProgress >= 1.0f) {
            this.currentDistance = this.targetDistance;
            this.currentYawOffset = this.targetYawOffset;
            this.currentPitchSign = this.targetPitchSign;
            this.transitioning = false;
            return;
        }

        float t = SmoothInterpolation.evaluateProgress(rawProgress, config.perspectiveSmoothness, config.perspectiveEasing);
        this.currentDistance = SmoothInterpolation.lerp(this.startDistance, this.targetDistance, t);
        this.currentYawOffset = SmoothInterpolation.lerpAngle(this.startYawOffset, this.targetYawOffset, t);
        this.currentPitchSign = SmoothInterpolation.lerp(this.startPitchSign, this.targetPitchSign, t);
    }

    private void snapTo(Perspective perspective, float desiredDistance) {
        this.lastPerspective = perspective;
        this.transitioning = false;
        this.elapsed = 0.0f;
        this.currentDistance = perspective == null ? 0.0f : distanceFor(perspective, desiredDistance);
        this.currentYawOffset = perspective == null ? 0.0f : yawOffsetFor(perspective);
        this.currentPitchSign = perspective == null ? 1.0f : pitchSignFor(perspective);
    }

    private static float distanceFor(Perspective perspective, float thirdPersonDistance) {
        return perspective.isFirstPerson() ? 0.0f : thirdPersonDistance;
    }

    private static float yawOffsetFor(Perspective perspective) {
        return perspective == Perspective.THIRD_PERSON_FRONT ? 180.0f : 0.0f;
    }

    private static float pitchSignFor(Perspective perspective) {
        return perspective == Perspective.THIRD_PERSON_FRONT ? -1.0f : 1.0f;
    }

    public boolean isTransitioning() {
        return transitioning;
    }

    public float getCurrentDistance() {
        return currentDistance;
    }

    public float getCurrentYawOffset() {
        return currentYawOffset;
    }

    public float getCurrentPitchSign() {
        return currentPitchSign;
    }

    public void reset() {
        this.lastPerspective = null;
        this.transitioning = false;
        this.elapsed = 0.0f;
        this.currentDistance = 0.0f;
        this.currentYawOffset = 0.0f;
        this.currentPitchSign = 1.0f;
    }
}
