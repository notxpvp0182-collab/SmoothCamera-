package com.thenotx.smoothcamera.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.thenotx.smoothcamera.SmoothCameraClient;
import com.thenotx.smoothcamera.controller.DimensionTransitionController;
import com.thenotx.smoothcamera.math.SmoothInterpolation;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Lightweight, dependency-free JSON configuration persisted to config/smoothcamera.json.
 */
public final class SmoothCameraConfig implements DimensionTransitionController.Settings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("smoothcamera.json");

    // Master switch
    public boolean enabled = true;

    // 1. Smooth Camera Rotation
    public boolean rotationEnabled = true;
    public float horizontalSmoothness = 0.35f;   // 0.0 - 0.95
    public float verticalSmoothness = 0.35f;     // 0.0 - 0.95
    public float rotationSpeed = 28.0f;          // 5.0 - 60.0
    public float interpolationStrength = 0.75f;  // 0.0 - 1.0
    public EasingMode rotationEasing = EasingMode.EASE_OUT;

    // 2. Smooth Perspective (F5)
    public boolean perspectiveEnabled = true;
    public float perspectiveDuration = 0.22f;    // seconds (0.05 - 1.0)
    public float perspectiveSmoothness = 0.85f;  // 0.0 - 1.0
    public EasingMode perspectiveEasing = EasingMode.EASE_IN_OUT;

    // 3. Smooth Ender Pearl Teleport Camera
    public boolean enderPearlEnabled = true;
    public float enderPearlDuration = 0.16f;     // seconds (0.05 - 0.5)
    public float enderPearlSmoothness = 0.85f;   // 0.0 - 1.0
    public EasingMode enderPearlEasing = EasingMode.EASE_OUT;

    // 4. Smooth Step / Camera Height
    public boolean stepEnabled = true;
    public float stepSmoothness = 0.60f;         // 0.0 - 0.95
    public float stepSpeed = 18.0f;              // 4.0 - 40.0

    // 5. Smooth Sprint FOV
    public boolean sprintFovEnabled = true;
    public float fovTransitionSpeed = 12.0f;     // 2.0 - 30.0
    public float fovSmoothness = 0.65f;          // 0.0 - 0.95
    public EasingMode fovEasing = EasingMode.EASE_OUT;

    // 6. Smooth Damage Camera
    public boolean damageCameraEnabled = true;
    public float damageSmoothness = 0.55f;       // 0.0 - 0.95
    public float damageSpeed = 16.0f;            // 4.0 - 40.0

    // 7. Smooth Shield Animation
    public boolean shieldAnimationEnabled = true;
    public float shieldSpeed = 14.0f;            // 4.0 - 35.0
    public float shieldSmoothness = 0.65f;       // 0.0 - 0.95

    // 8. Smooth Attack / Hand Transitions
    public boolean handAnimationEnabled = true;
    public float handSmoothness = 0.50f;         // 0.0 - 0.95
    public float handSpeed = 18.0f;              // 4.0 - 40.0

    // 9. Smooth Bow / Crossbow Visual Transition
    public boolean bowTransitionEnabled = true;
    public float bowSmoothness = 0.60f;          // 0.0 - 0.95
    public float bowSpeed = 16.0f;               // 4.0 - 35.0

    // 10. Smooth Portal Transition
    public boolean portalTransitionEnabled = true;
    public float portalSmoothness = 0.75f;       // 0.0 - 0.95

    // 11. Smooth Sleep / Wake Camera
    public boolean sleepWakeEnabled = true;
    public float sleepSpeed = 10.0f;             // 2.0 - 30.0
    public float sleepSmoothness = 0.75f;        // 0.0 - 0.95
    public EasingMode sleepEasing = EasingMode.EASE_IN_OUT;

    // 12. Portal (Nether) circular transition extras
    public float portalDuration = 0.9f;          // seconds (0.3 - 3.0)

    // 13. End arrival falling transition
    public boolean endTransitionEnabled = true;
    public float endFallDuration = 2.2f;         // seconds (0.8 - 5.0)
    public float endFallHeight = 7.0f;           // blocks (2.0 - 16.0)

    // 14. Weapon / item animations
    public boolean crossbowAnimationEnabled = true;
    public boolean spearAnimationEnabled = true;
    public boolean totemAnimationEnabled = true;
    public float weaponIntensity = 1.0f;         // 0.0 - 1.5

    // 15. Compatibility + updates
    public boolean compatAutoYield = true;
    public boolean updateCheckEnabled = true;
    public long lastUpdateCheckMs = 0L;
    public String cachedLatestVersion = "";
    public String cachedDownloadUrl = "";
    public String cachedReleaseUrl = "";

    // DimensionTransitionController.Settings
    @Override public boolean portalEnabled() { return enabled && portalTransitionEnabled; }
    @Override public float portalDurationSeconds() { return portalDuration; }
    @Override public float portalSmoothnessValue() { return portalSmoothness; }
    @Override public boolean endEnabled() { return enabled && endTransitionEnabled; }
    @Override public float endDurationSeconds() { return endFallDuration; }
    @Override public float endHeightBlocks() { return endFallHeight; }

    public static SmoothCameraConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                SmoothCameraConfig loaded = GSON.fromJson(reader, SmoothCameraConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    return loaded;
                }
            } catch (Exception e) {
                SmoothCameraClient.LOGGER.warn("Failed to read Smooth Camera config, using defaults.", e);
            }
        }
        SmoothCameraConfig defaults = new SmoothCameraConfig();
        defaults.save();
        return defaults;
    }

    public void save() {
        sanitize();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Path tempFile = CONFIG_PATH.resolveSibling("smoothcamera.json.tmp");
            try (Writer writer = Files.newBufferedWriter(tempFile)) {
                GSON.toJson(this, writer);
            }
            Files.move(tempFile, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            // Fallback if filesystem does not support ATOMIC_MOVE
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(this, writer);
            } catch (IOException inner) {
                SmoothCameraClient.LOGGER.error("Failed to save Smooth Camera config.", inner);
            }
        }
    }

    public void resetDefaults() {
        SmoothCameraConfig defaults = new SmoothCameraConfig();
        this.enabled = defaults.enabled;

        this.rotationEnabled = defaults.rotationEnabled;
        this.horizontalSmoothness = defaults.horizontalSmoothness;
        this.verticalSmoothness = defaults.verticalSmoothness;
        this.rotationSpeed = defaults.rotationSpeed;
        this.interpolationStrength = defaults.interpolationStrength;
        this.rotationEasing = defaults.rotationEasing;

        this.perspectiveEnabled = defaults.perspectiveEnabled;
        this.perspectiveDuration = defaults.perspectiveDuration;
        this.perspectiveSmoothness = defaults.perspectiveSmoothness;
        this.perspectiveEasing = defaults.perspectiveEasing;

        this.enderPearlEnabled = defaults.enderPearlEnabled;
        this.enderPearlDuration = defaults.enderPearlDuration;
        this.enderPearlSmoothness = defaults.enderPearlSmoothness;
        this.enderPearlEasing = defaults.enderPearlEasing;

        this.stepEnabled = defaults.stepEnabled;
        this.stepSmoothness = defaults.stepSmoothness;
        this.stepSpeed = defaults.stepSpeed;

        this.sprintFovEnabled = defaults.sprintFovEnabled;
        this.fovTransitionSpeed = defaults.fovTransitionSpeed;
        this.fovSmoothness = defaults.fovSmoothness;
        this.fovEasing = defaults.fovEasing;

        this.damageCameraEnabled = defaults.damageCameraEnabled;
        this.damageSmoothness = defaults.damageSmoothness;
        this.damageSpeed = defaults.damageSpeed;

        this.shieldAnimationEnabled = defaults.shieldAnimationEnabled;
        this.shieldSpeed = defaults.shieldSpeed;
        this.shieldSmoothness = defaults.shieldSmoothness;

        this.handAnimationEnabled = defaults.handAnimationEnabled;
        this.handSmoothness = defaults.handSmoothness;
        this.handSpeed = defaults.handSpeed;

        this.bowTransitionEnabled = defaults.bowTransitionEnabled;
        this.bowSmoothness = defaults.bowSmoothness;
        this.bowSpeed = defaults.bowSpeed;

        this.portalTransitionEnabled = defaults.portalTransitionEnabled;
        this.portalSmoothness = defaults.portalSmoothness;

        this.sleepWakeEnabled = defaults.sleepWakeEnabled;
        this.sleepSpeed = defaults.sleepSpeed;
        this.sleepSmoothness = defaults.sleepSmoothness;
        this.sleepEasing = defaults.sleepEasing;

        this.portalDuration = defaults.portalDuration;
        this.endTransitionEnabled = defaults.endTransitionEnabled;
        this.endFallDuration = defaults.endFallDuration;
        this.endFallHeight = defaults.endFallHeight;

        this.crossbowAnimationEnabled = defaults.crossbowAnimationEnabled;
        this.spearAnimationEnabled = defaults.spearAnimationEnabled;
        this.totemAnimationEnabled = defaults.totemAnimationEnabled;
        this.weaponIntensity = defaults.weaponIntensity;

        this.compatAutoYield = defaults.compatAutoYield;
        this.updateCheckEnabled = defaults.updateCheckEnabled;
        // update cache fields are intentionally not reset
    }

    public void sanitize() {
        horizontalSmoothness = SmoothInterpolation.clamp(horizontalSmoothness, 0.0f, 0.95f);
        verticalSmoothness = SmoothInterpolation.clamp(verticalSmoothness, 0.0f, 0.95f);
        rotationSpeed = SmoothInterpolation.clamp(rotationSpeed, 5.0f, 60.0f);
        interpolationStrength = SmoothInterpolation.clamp(interpolationStrength, 0.0f, 1.0f);
        if (rotationEasing == null) rotationEasing = EasingMode.EASE_OUT;

        perspectiveDuration = SmoothInterpolation.clamp(perspectiveDuration, 0.05f, 1.0f);
        perspectiveSmoothness = SmoothInterpolation.clamp(perspectiveSmoothness, 0.0f, 1.0f);
        if (perspectiveEasing == null) perspectiveEasing = EasingMode.EASE_IN_OUT;

        enderPearlDuration = SmoothInterpolation.clamp(enderPearlDuration, 0.05f, 0.5f);
        enderPearlSmoothness = SmoothInterpolation.clamp(enderPearlSmoothness, 0.0f, 1.0f);
        if (enderPearlEasing == null) enderPearlEasing = EasingMode.EASE_OUT;

        stepSmoothness = SmoothInterpolation.clamp(stepSmoothness, 0.0f, 0.95f);
        stepSpeed = SmoothInterpolation.clamp(stepSpeed, 4.0f, 40.0f);

        fovTransitionSpeed = SmoothInterpolation.clamp(fovTransitionSpeed, 2.0f, 30.0f);
        fovSmoothness = SmoothInterpolation.clamp(fovSmoothness, 0.0f, 0.95f);
        if (fovEasing == null) fovEasing = EasingMode.EASE_OUT;

        damageSmoothness = SmoothInterpolation.clamp(damageSmoothness, 0.0f, 0.95f);
        damageSpeed = SmoothInterpolation.clamp(damageSpeed, 4.0f, 40.0f);

        shieldSpeed = SmoothInterpolation.clamp(shieldSpeed, 4.0f, 35.0f);
        shieldSmoothness = SmoothInterpolation.clamp(shieldSmoothness, 0.0f, 0.95f);

        handSmoothness = SmoothInterpolation.clamp(handSmoothness, 0.0f, 0.95f);
        handSpeed = SmoothInterpolation.clamp(handSpeed, 4.0f, 40.0f);

        bowSmoothness = SmoothInterpolation.clamp(bowSmoothness, 0.0f, 0.95f);
        bowSpeed = SmoothInterpolation.clamp(bowSpeed, 4.0f, 35.0f);

        portalSmoothness = SmoothInterpolation.clamp(portalSmoothness, 0.0f, 0.95f);

        sleepSpeed = SmoothInterpolation.clamp(sleepSpeed, 2.0f, 30.0f);
        sleepSmoothness = SmoothInterpolation.clamp(sleepSmoothness, 0.0f, 0.95f);
        if (sleepEasing == null) sleepEasing = EasingMode.EASE_IN_OUT;

        portalDuration = SmoothInterpolation.clamp(portalDuration, 0.3f, 3.0f);
        endFallDuration = SmoothInterpolation.clamp(endFallDuration, 0.8f, 5.0f);
        endFallHeight = SmoothInterpolation.clamp(endFallHeight, 2.0f, 16.0f);
        weaponIntensity = SmoothInterpolation.clamp(weaponIntensity, 0.0f, 1.5f);
        if (lastUpdateCheckMs < 0L) lastUpdateCheckMs = 0L;
        if (cachedLatestVersion == null) cachedLatestVersion = "";
        if (cachedDownloadUrl == null) cachedDownloadUrl = "";
        if (cachedReleaseUrl == null) cachedReleaseUrl = "";
    }
}
