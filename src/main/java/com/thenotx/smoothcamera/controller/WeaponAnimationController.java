package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;

/**
 * Per-hand state for first-person weapon presentation: bow draw/release, crossbow load/charged/shot,
 * and spear charge/thrust. Everything is allocation-free primitives indexed by Hand.ordinal().
 * Values are only used as small additive visual offsets; item use logic is never touched.
 */
public final class WeaponAnimationController {
    private static final float KICK_DECAY_PER_SECOND = 5.0f;

    private final float[] bowPull = new float[2];
    private final float[] bowPrevTarget = new float[2];
    private final float[] bowKick = new float[2];

    private final float[] xbowPull = new float[2];
    private final float[] xbowCharged = new float[2];
    private final boolean[] xbowWasCharged = new boolean[2];
    private final float[] xbowKick = new float[2];

    private final float[] spearCharge = new float[2];

    private static Item cachedItem;
    private static boolean cachedIsSpear;

    /** Modded spears are detected by registry path, so no hard dependency on a specific item constant. */
    public static boolean isSpear(Item item) {
        if (item == cachedItem) {
            return cachedIsSpear;
        }
        String path = Registries.ITEM.getId(item).getPath();
        boolean spear = path.endsWith("_spear") || path.equals("spear");
        cachedItem = item;
        cachedIsSpear = spear;
        return spear;
    }

    public void bowStep(int idx, float target, float dt, SmoothCameraConfig config) {
        float prev = this.bowPrevTarget[idx];
        if (prev > 0.15f && target <= 0.001f) {
            this.bowKick[idx] = Math.min(1.0f, prev);
        }
        this.bowPrevTarget[idx] = target;
        this.bowPull[idx] = SmoothInterpolation.approach(this.bowPull[idx], target, dt,
                config.bowSpeed, config.bowSmoothness, com.thenotx.smoothcamera.config.EasingMode.EASE_IN_OUT);
        this.bowKick[idx] = Math.max(0.0f, this.bowKick[idx] - dt * KICK_DECAY_PER_SECOND);
    }

    public float getBowPull(int idx) {
        return this.bowPull[idx];
    }

    public float getBowKick(int idx) {
        return this.bowKick[idx];
    }

    public void crossbowStep(int idx, boolean using, float usePull, boolean charged, float dt, SmoothCameraConfig config) {
        if (this.xbowWasCharged[idx] && !charged) {
            this.xbowKick[idx] = 1.0f;
        }
        this.xbowWasCharged[idx] = charged;
        float pullTarget = using ? usePull : 0.0f;
        this.xbowPull[idx] = SmoothInterpolation.approach(this.xbowPull[idx], pullTarget, dt,
                config.bowSpeed, config.bowSmoothness, com.thenotx.smoothcamera.config.EasingMode.EASE_IN_OUT);
        this.xbowCharged[idx] = SmoothInterpolation.approach(this.xbowCharged[idx], charged ? 1.0f : 0.0f, dt,
                12.0f, 0.4f, com.thenotx.smoothcamera.config.EasingMode.EASE_OUT);
        this.xbowKick[idx] = Math.max(0.0f, this.xbowKick[idx] - dt * KICK_DECAY_PER_SECOND);
    }

    public float getCrossbowPull(int idx) {
        return this.xbowPull[idx];
    }

    public float getCrossbowCharged(int idx) {
        return this.xbowCharged[idx];
    }

    public float getCrossbowKick(int idx) {
        return this.xbowKick[idx];
    }

    public void spearStep(int idx, float target, float dt, SmoothCameraConfig config) {
        this.spearCharge[idx] = SmoothInterpolation.approach(this.spearCharge[idx], target, dt,
                config.handSpeed, config.handSmoothness, com.thenotx.smoothcamera.config.EasingMode.EASE_OUT);
    }

    public float getSpearCharge(int idx) {
        return this.spearCharge[idx];
    }

    public void reset() {
        for (int i = 0; i < 2; i++) {
            this.bowPull[i] = 0.0f;
            this.bowPrevTarget[i] = 0.0f;
            this.bowKick[i] = 0.0f;
            this.xbowPull[i] = 0.0f;
            this.xbowCharged[i] = 0.0f;
            this.xbowWasCharged[i] = false;
            this.xbowKick[i] = 0.0f;
            this.spearCharge[i] = 0.0f;
        }
    }
}
