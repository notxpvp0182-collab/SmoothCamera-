package com.thenotx.smoothcamera;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.CameraRotationController;
import com.thenotx.smoothcamera.controller.DimensionTransitionController;
import com.thenotx.smoothcamera.controller.FovTransitionController;
import com.thenotx.smoothcamera.controller.MovementTransitionController;
import com.thenotx.smoothcamera.controller.PerspectiveTransitionController;
import com.thenotx.smoothcamera.controller.SleepTransitionController;
import com.thenotx.smoothcamera.controller.TeleportTransitionController;
import com.thenotx.smoothcamera.controller.TotemAnimationController;
import com.thenotx.smoothcamera.controller.VisualTransitionController;
import com.thenotx.smoothcamera.controller.WeaponAnimationController;

/**
 * Centralized coordinator for all Smooth Camera controllers and frame timing.
 * Render-thread only.
 */
public final class SmoothCameraManager {
    private static final SmoothCameraManager INSTANCE = new SmoothCameraManager();
    private static final float MAX_FRAME_DT = 0.05f; // Clamp delta to prevent spikes after lag/alt-tab
    private static final int FAILURES_BEFORE_SAFE_MODE = 8;

    private SmoothCameraConfig config = new SmoothCameraConfig();

    private final CameraRotationController rotationController = new CameraRotationController();
    private final PerspectiveTransitionController perspectiveController = new PerspectiveTransitionController();
    private final TeleportTransitionController teleportController = new TeleportTransitionController();
    private final MovementTransitionController movementController = new MovementTransitionController();
    private final FovTransitionController fovController = new FovTransitionController();
    private final VisualTransitionController visualController = new VisualTransitionController();
    private final SleepTransitionController sleepController = new SleepTransitionController();
    private final DimensionTransitionController dimensionController = new DimensionTransitionController();
    private final WeaponAnimationController weaponController = new WeaponAnimationController();
    private final TotemAnimationController totemController = new TotemAnimationController();

    private long lastFrameNanos;
    private float frameDeltaSeconds = 1.0f / 60.0f;
    private long lastOverlayNanos;

    private int failureCount;
    private boolean safeMode;

    private SmoothCameraManager() {
    }

    public static SmoothCameraManager getInstance() {
        return INSTANCE;
    }

    public void init(SmoothCameraConfig loadedConfig) {
        this.config = loadedConfig;
        resetAll();
    }

    /**
     * Updates the cached frame delta once per render frame.
     */
    public float updateFrameDelta() {
        long now = System.nanoTime();
        if (this.lastFrameNanos == 0L) {
            this.lastFrameNanos = now;
            this.frameDeltaSeconds = 1.0f / 60.0f;
            return this.frameDeltaSeconds;
        }
        float dt = (now - this.lastFrameNanos) * 1.0e-9f;
        this.lastFrameNanos = now;
        if (dt < 0.0f) dt = 0.0f;
        if (dt > MAX_FRAME_DT) dt = MAX_FRAME_DT;
        this.frameDeltaSeconds = dt;
        return dt;
    }

    public float getFrameDelta() {
        return this.frameDeltaSeconds;
    }

    /**
     * Wall-clock driven update of the dimension/totem presentations. Safe to call from both the
     * client tick and the HUD render callback; each call only advances by the time since the last.
     */
    public void tickOverlays(boolean loading) {
        long now = System.nanoTime();
        float dt = this.lastOverlayNanos == 0L ? 0.0f : (now - this.lastOverlayNanos) * 1.0e-9f;
        this.lastOverlayNanos = now;
        if (dt <= 0.0f) {
            return;
        }
        if (dt > 0.1f) dt = 0.1f;
        this.dimensionController.update(dt, loading, this.config);
        this.totemController.update(dt);
    }

    public SmoothCameraConfig getConfig() {
        return this.config;
    }

    /** True when the mod should apply effects: enabled by the user and not in crash-safe mode. */
    public boolean isActive() {
        return this.config.enabled && !this.safeMode;
    }

    /**
     * Called by mixins when an effect throws. After repeated failures the mod stops applying effects for the
     * rest of the session instead of crashing the game or spamming the log every frame.
     */
    public void onModuleFailure(String module, Throwable error) {
        this.failureCount++;
        if (this.failureCount <= 3) {
            SmoothCameraClient.LOGGER.error("Smooth Camera module '{}' failed; continuing without it this frame.", module, error);
        }
        if (this.failureCount >= FAILURES_BEFORE_SAFE_MODE && !this.safeMode) {
            this.safeMode = true;
            SmoothCameraClient.LOGGER.error("Smooth Camera entered safe mode after repeated failures; effects are disabled until the next world join.");
            resetAll();
        }
    }

    public boolean isSleepBlending() {
        return this.sleepController.isBlending();
    }

    public CameraRotationController getRotationController() {
        return this.rotationController;
    }

    public PerspectiveTransitionController getPerspectiveController() {
        return this.perspectiveController;
    }

    public TeleportTransitionController getTeleportController() {
        return this.teleportController;
    }

    public MovementTransitionController getMovementController() {
        return this.movementController;
    }

    public FovTransitionController getFovController() {
        return this.fovController;
    }

    public VisualTransitionController getVisualController() {
        return this.visualController;
    }

    public SleepTransitionController getSleepController() {
        return this.sleepController;
    }

    public DimensionTransitionController getDimensionController() {
        return this.dimensionController;
    }

    public WeaponAnimationController getWeaponController() {
        return this.weaponController;
    }

    public TotemAnimationController getTotemController() {
        return this.totemController;
    }

    /**
     * Called when the player's dimension changed. Camera-follow state refers to the old entity, so it is
     * dropped; the dimension presentation itself must survive and is therefore NOT reset here.
     */
    public void onDimensionChanged(DimensionTransitionController.Dim from, DimensionTransitionController.Dim to) {
        this.rotationController.reset();
        this.teleportController.reset();
        this.movementController.reset();
        this.sleepController.reset();
        this.fovController.reset();
        this.weaponController.reset();
        this.lastFrameNanos = 0L;
        this.dimensionController.onDimensionChanged(from, to, this.config);
    }

    /**
     * Failsafe reset called on world join and disconnect.
     */
    public void resetAll() {
        this.lastFrameNanos = 0L;
        this.lastOverlayNanos = 0L;
        this.rotationController.reset();
        this.perspectiveController.reset();
        this.teleportController.reset();
        this.movementController.reset();
        this.fovController.reset();
        this.visualController.reset();
        this.sleepController.reset();
        this.dimensionController.reset();
        this.weaponController.reset();
        this.totemController.reset();
    }

    /** New session (world join): also lifts crash-safe mode. */
    public void onWorldJoin() {
        this.failureCount = 0;
        this.safeMode = false;
        resetAll();
    }
}
