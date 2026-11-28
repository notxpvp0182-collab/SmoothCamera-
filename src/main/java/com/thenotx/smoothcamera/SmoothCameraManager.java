package com.thenotx.smoothcamera;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.CameraRotationController;
import com.thenotx.smoothcamera.controller.FovTransitionController;
import com.thenotx.smoothcamera.controller.MovementTransitionController;
import com.thenotx.smoothcamera.controller.PerspectiveTransitionController;
import com.thenotx.smoothcamera.controller.TeleportTransitionController;
import com.thenotx.smoothcamera.controller.VisualTransitionController;

/**
 * Centralized coordinator for all Smooth Camera controllers and frame timing.
 */
public final class SmoothCameraManager {
    private static final SmoothCameraManager INSTANCE = new SmoothCameraManager();
    private static final float MAX_FRAME_DT = 0.05f; // Clamp delta to prevent spikes after lag/alt-tab

    private SmoothCameraConfig config = new SmoothCameraConfig();

    private final CameraRotationController rotationController = new CameraRotationController();
    private final PerspectiveTransitionController perspectiveController = new PerspectiveTransitionController();
    private final TeleportTransitionController teleportController = new TeleportTransitionController();
    private final MovementTransitionController movementController = new MovementTransitionController();
    private final FovTransitionController fovController = new FovTransitionController();
    private final VisualTransitionController visualController = new VisualTransitionController();

    private long lastFrameNanos;
    private float frameDeltaSeconds = 1.0f / 60.0f;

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

    public SmoothCameraConfig getConfig() {
        return this.config;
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

    /**
     * Failsafe reset called on world join, disconnect, dimension change, or respawn.
     */
    public void resetAll() {
        this.lastFrameNanos = 0L;
        this.rotationController.reset();
        this.perspectiveController.reset();
        this.teleportController.reset();
        this.movementController.reset();
        this.fovController.reset();
        this.visualController.reset();
    }
}
