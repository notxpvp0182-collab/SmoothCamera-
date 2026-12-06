package com.thenotx.smoothcamera.compat;

import com.thenotx.smoothcamera.SmoothCameraClient;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Soft compatibility layer. Detection is by mod id only (no compile-time dependency on other mods).
 * When "Compatibility auto-yield" is on, Smooth Camera backs off from the one effect that overlaps
 * with a detected mod instead of disabling itself entirely. These rules are conservative and have
 * NOT been verified against every mod version; see the README for the status of each.
 */
public final class CompatHelper {
    private static boolean betterCombat;
    private static boolean cameraOverhaul;
    private static boolean realCamera;

    private CompatHelper() {
    }

    public static void init() {
        FabricLoader loader = FabricLoader.getInstance();
        betterCombat = loader.isModLoaded("bettercombat");
        cameraOverhaul = loader.isModLoaded("cameraoverhaul");
        realCamera = loader.isModLoaded("realcamera");
        if (betterCombat || cameraOverhaul || realCamera) {
            SmoothCameraClient.LOGGER.info("Compat: detected bettercombat={}, cameraoverhaul={}, realcamera={}",
                    betterCombat, cameraOverhaul, realCamera);
        }
    }

    /** Spear thrust uses swing progress, which Better Combat drives itself. */
    public static boolean yieldSpearThrust(SmoothCameraConfig config) {
        return config.compatAutoYield && betterCombat;
    }

    /** Both mods apply their own hurt/roll camera tilt. */
    public static boolean yieldDamageTilt(SmoothCameraConfig config) {
        return config.compatAutoYield && (cameraOverhaul || realCamera);
    }

    /** RealCamera replaces the first-person camera position entirely. */
    public static boolean yieldCameraPosition(SmoothCameraConfig config) {
        return config.compatAutoYield && realCamera;
    }
}
