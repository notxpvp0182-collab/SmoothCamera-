package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.EasingMode;
import com.thenotx.smoothcamera.math.SmoothInterpolation;

/**
 * Pure state machine (no Minecraft types) for the two dimension-change presentations:
 * <ul>
 *   <li>Portal transition (Nether / Overworld): a rotating circular iris that closes while the player
 *       stands in the portal, stays closed while the new dimension loads, then opens.</li>
 *   <li>End arrival: a falling-from-above camera descent with a fade-in.</li>
 * </ul>
 * Every phase has a hard time limit, so an overlay can never remain stuck on screen.
 * Nothing here touches gameplay state; it only produces numbers that the renderers read.
 */
public final class DimensionTransitionController {

    public enum Dim { OVERWORLD, NETHER, END, OTHER }

    /** Settings view so this class can be unit-tested without loading the Fabric-dependent config. */
    public interface Settings {
        boolean portalEnabled();
        float portalDurationSeconds();
        float portalSmoothnessValue();
        boolean endEnabled();
        float endDurationSeconds();
        float endHeightBlocks();
    }

    private enum Phase { IDLE, DEPART, HOLD, OPEN }

    // Portal timings (seconds)
    static final float HOLD_MIN = 0.12f;
    static final float HOLD_MAX = 4.0f;
    static final float PORTAL_RECENT_WINDOW = 3.0f;
    private static final float DEPART_MAX_COVER = 0.92f;
    private static final float NAUSEA_ON = 0.02f;

    // End fall shape: accelerate for FALL_ACCEL_END of the time, then settle with a Hermite curve.
    private static final float FALL_ACCEL_END = 0.65f;
    private static final float FALL_ACCEL_DIST = 0.75f;
    private static final float END_MAX_PITCH = 38.0f;
    private static final float END_MAX_FOV = 14.0f;
    private static final float END_FADE_PORTION = 0.30f;

    private Phase phase = Phase.IDLE;
    private float coverage;      // 0 = fully open, 1 = fully closed
    private float spin;          // degrees
    private float holdTimer;
    private float openProgress;
    private float openStartCoverage;
    private float nausea;
    private float recentPortalAge = 999.0f;

    private boolean endPending;
    private boolean endActive;
    private float endHold;
    private float endElapsed;
    private float endDuration = 2.2f;
    private float endHeight = 7.0f;

    public void onNausea(float value) {
        this.nausea = value;
        if (value > 0.25f) {
            this.recentPortalAge = 0.0f;
        }
    }

    public void onDimensionChanged(Dim from, Dim to, Settings s) {
        boolean overworldNether = (from == Dim.OVERWORLD || from == Dim.NETHER)
                && (to == Dim.OVERWORLD || to == Dim.NETHER);

        if (to == Dim.END && s.endEnabled()) {
            this.endPending = true;
            this.endActive = false;
            this.endHold = 0.0f;
            this.endElapsed = 0.0f;
            this.endDuration = Math.max(0.5f, s.endDurationSeconds());
            this.endHeight = Math.max(0.0f, s.endHeightBlocks());
            // A portal iris must not run into the End presentation.
            this.phase = Phase.IDLE;
            this.coverage = 0.0f;
            return;
        }

        if (s.portalEnabled() && (overworldNether || this.recentPortalAge < PORTAL_RECENT_WINDOW)
                && to != Dim.END) {
            this.phase = Phase.HOLD;
            this.holdTimer = 0.0f;
        }
        this.recentPortalAge = 999.0f;
        this.nausea = 0.0f;
    }

    public void update(float dt, boolean loading, Settings s) {
        if (dt <= 0.0f) {
            return;
        }
        if (dt > 0.1f) {
            dt = 0.1f;
        }
        this.recentPortalAge += dt;

        updatePortal(dt, loading, s);
        updateEnd(dt, loading, s);
    }

    private void updatePortal(float dt, boolean loading, Settings s) {
        if (!s.portalEnabled()) {
            if (this.phase != Phase.IDLE) {
                resetPortal();
            }
            return;
        }

        switch (this.phase) {
            case IDLE -> {
                if (this.nausea > NAUSEA_ON) {
                    this.phase = Phase.DEPART;
                }
            }
            case DEPART -> {
                float target = DEPART_MAX_COVER * EasingMode.EASE_IN_OUT.apply(SmoothInterpolation.clamp(this.nausea, 0.0f, 1.0f));
                this.coverage += (target - this.coverage) * Math.min(1.0f, dt * 10.0f);
                if (this.nausea <= NAUSEA_ON && this.coverage < 0.01f) {
                    resetPortal();
                }
            }
            case HOLD -> {
                this.holdTimer += dt;
                this.coverage += (1.0f - this.coverage) * Math.min(1.0f, dt * 8.0f);
                if (this.coverage > 0.995f) {
                    this.coverage = 1.0f;
                }
                boolean closed = this.coverage >= 1.0f;
                if ((this.holdTimer >= HOLD_MIN && !loading && closed) || this.holdTimer >= HOLD_MAX) {
                    this.phase = Phase.OPEN;
                    this.openProgress = 0.0f;
                    this.openStartCoverage = this.coverage;
                }
            }
            case OPEN -> {
                float duration = Math.max(0.2f, s.portalDurationSeconds());
                this.openProgress += dt / duration;
                if (this.openProgress >= 1.0f) {
                    resetPortal();
                } else {
                    float t = SmoothInterpolation.evaluateProgress(this.openProgress, s.portalSmoothnessValue(), EasingMode.EASE_IN_OUT);
                    this.coverage = this.openStartCoverage * (1.0f - t);
                }
            }
        }

        if (this.phase != Phase.IDLE) {
            this.spin = (this.spin + (60.0f + 540.0f * this.coverage) * dt) % 360.0f;
        }
    }

    private void updateEnd(float dt, boolean loading, Settings s) {
        if (!s.endEnabled()) {
            resetEnd();
            return;
        }
        if (this.endPending) {
            this.endHold += dt;
            if ((this.endHold >= 0.1f && !loading) || this.endHold >= HOLD_MAX) {
                this.endPending = false;
                this.endActive = true;
                this.endElapsed = 0.0f;
            }
        } else if (this.endActive) {
            this.endElapsed += dt;
            if (this.endElapsed >= this.endDuration) {
                resetEnd();
            }
        }
    }

    /** Fraction of the fall distance already covered, 0..1, with continuous velocity. */
    static float fallProgress(float u) {
        if (u <= 0.0f) return 0.0f;
        if (u >= 1.0f) return 1.0f;
        if (u < FALL_ACCEL_END) {
            float a = u / FALL_ACCEL_END;
            return FALL_ACCEL_DIST * a * a;
        }
        float span = 1.0f - FALL_ACCEL_END;
        float w = (u - FALL_ACCEL_END) / span;
        // Match the velocity of the acceleration phase at the join (per unit of w).
        float v0 = (2.0f * FALL_ACCEL_DIST / FALL_ACCEL_END) * span;
        float w2 = w * w;
        float w3 = w2 * w;
        float h00 = 2.0f * w3 - 3.0f * w2 + 1.0f;
        float h10 = w3 - 2.0f * w2 + w;
        float h01 = -2.0f * w3 + 3.0f * w2;
        float f = h00 * FALL_ACCEL_DIST + h10 * v0 + h01;
        return SmoothInterpolation.clamp(f, 0.0f, 1.0f);
    }

    private float endU() {
        return this.endActive ? SmoothInterpolation.clamp(this.endElapsed / this.endDuration, 0.0f, 1.0f) : 0.0f;
    }

    // ---- Portal outputs ----
    public float getPortalCoverage() {
        return this.coverage;
    }

    public float getPortalSpin() {
        return this.spin;
    }

    public boolean isPortalVisible() {
        return this.phase != Phase.IDLE && this.coverage > 0.002f;
    }

    // ---- End outputs ----
    /** Camera height above the vanilla position, in blocks. */
    public float getEndCameraYOffset() {
        if (this.endPending) return this.endHeight;
        if (!this.endActive) return 0.0f;
        return this.endHeight * (1.0f - fallProgress(endU()));
    }

    /** Extra downward pitch in degrees (looking down while falling). */
    public float getEndPitchOffset() {
        if (this.endPending) return END_MAX_PITCH;
        if (!this.endActive) return 0.0f;
        return END_MAX_PITCH * (1.0f - fallProgress(endU()));
    }

    public float getEndFovBonus() {
        if (!this.endActive) return 0.0f;
        return END_MAX_FOV * (float) Math.sin(Math.PI * endU());
    }

    /** Black overlay alpha 0..1. */
    public float getEndFade() {
        if (this.endPending) return 1.0f;
        if (!this.endActive) return 0.0f;
        float p = SmoothInterpolation.clamp(endU() / END_FADE_PORTION, 0.0f, 1.0f);
        return 1.0f - EasingMode.SMOOTH.apply(p);
    }

    public boolean isEndActive() {
        return this.endPending || this.endActive;
    }

    public boolean isActive() {
        return this.phase != Phase.IDLE || isEndActive();
    }

    private void resetPortal() {
        this.phase = Phase.IDLE;
        this.coverage = 0.0f;
        this.spin = 0.0f;
        this.holdTimer = 0.0f;
        this.openProgress = 0.0f;
        this.openStartCoverage = 0.0f;
    }

    private void resetEnd() {
        this.endPending = false;
        this.endActive = false;
        this.endHold = 0.0f;
        this.endElapsed = 0.0f;
    }

    public void reset() {
        resetPortal();
        resetEnd();
        this.nausea = 0.0f;
        this.recentPortalAge = 999.0f;
    }
}
