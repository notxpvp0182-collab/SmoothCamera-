package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.EasingMode;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.math.SmoothInterpolation;
import net.minecraft.util.Hand;

/**
 * Handles lightweight client-side visual animation smoothing for:
 *  - Damage camera tilt
 *  - Shield raise/lower
 *  - First-person hand/equip transitions
 *  - Bow & Crossbow pull transitions
 *  - Nether Portal visual swirl intensity
 */
public final class VisualTransitionController {
    private float smoothDamageTilt;

    // Indexed by Hand.ordinal() (0 = MAIN_HAND, 1 = OFF_HAND)
    private final float[] shieldProgress = new float[2];
    private final float[] handEquipProgress = new float[2];
    private final float[] bowChargeProgress = new float[2];

    private boolean portalInitialized;
    private float smoothPortalIntensity;

    public float smoothDamageTilt(float targetTilt, float dt, SmoothCameraConfig config) {
        if (!config.enabled || !config.damageCameraEnabled) {
            this.smoothDamageTilt = targetTilt;
            return targetTilt;
        }
        this.smoothDamageTilt = SmoothInterpolation.approach(
                this.smoothDamageTilt, targetTilt, dt,
                config.damageSpeed, config.damageSmoothness, EasingMode.EASE_OUT
        );
        return this.smoothDamageTilt;
    }

    public float smoothShieldProgress(Hand hand, boolean isBlockingWithThisHand, float dt, SmoothCameraConfig config) {
        int idx = hand.ordinal();
        float target = isBlockingWithThisHand ? 1.0f : 0.0f;
        if (!config.enabled || !config.shieldAnimationEnabled) {
            this.shieldProgress[idx] = target;
            return target;
        }
        this.shieldProgress[idx] = SmoothInterpolation.approach(
                this.shieldProgress[idx], target, dt,
                config.shieldSpeed, config.shieldSmoothness, EasingMode.EASE_OUT
        );
        return this.shieldProgress[idx];
    }

    public float smoothHandEquip(Hand hand, float vanillaEquipProgress, float dt, SmoothCameraConfig config) {
        int idx = hand.ordinal();
        if (!config.enabled || !config.handAnimationEnabled) {
            this.handEquipProgress[idx] = vanillaEquipProgress;
            return vanillaEquipProgress;
        }
        this.handEquipProgress[idx] = SmoothInterpolation.approach(
                this.handEquipProgress[idx], vanillaEquipProgress, dt,
                config.handSpeed, config.handSmoothness, EasingMode.EASE_OUT
        );
        return this.handEquipProgress[idx];
    }

    public float smoothBowCharge(Hand hand, float targetCharge, float dt, SmoothCameraConfig config) {
        int idx = hand.ordinal();
        if (!config.enabled || !config.bowTransitionEnabled) {
            this.bowChargeProgress[idx] = targetCharge;
            return targetCharge;
        }
        this.bowChargeProgress[idx] = SmoothInterpolation.approach(
                this.bowChargeProgress[idx], targetCharge, dt,
                config.bowSpeed, config.bowSmoothness, EasingMode.EASE_IN_OUT
        );
        return this.bowChargeProgress[idx];
    }

    public float smoothPortalIntensity(float vanillaIntensity, float dt, SmoothCameraConfig config) {
        if (!config.enabled || !config.portalTransitionEnabled) {
            this.portalInitialized = false;
            this.smoothPortalIntensity = vanillaIntensity;
            return vanillaIntensity;
        }
        if (!this.portalInitialized) {
            this.smoothPortalIntensity = vanillaIntensity;
            this.portalInitialized = true;
            return vanillaIntensity;
        }
        this.smoothPortalIntensity = SmoothInterpolation.approach(
                this.smoothPortalIntensity, vanillaIntensity, dt,
                6.0f, config.portalSmoothness, EasingMode.SMOOTH
        );
        return this.smoothPortalIntensity;
    }

    public void reset() {
        this.smoothDamageTilt = 0.0f;
        this.shieldProgress[0] = 0.0f;
        this.shieldProgress[1] = 0.0f;
        this.handEquipProgress[0] = 0.0f;
        this.handEquipProgress[1] = 0.0f;
        this.bowChargeProgress[0] = 0.0f;
        this.bowChargeProgress[1] = 0.0f;
        this.portalInitialized = false;
        this.smoothPortalIntensity = 0.0f;
    }
}
