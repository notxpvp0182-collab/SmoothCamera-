package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.config.EasingMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SleepTransitionControllerTest {
    private static final float DT = 1.0f / 60.0f;

    private static boolean step(SleepTransitionController c, boolean sleeping, double x, double y, double z, float yaw, float pitch) {
        return c.update(sleeping, x, y, z, yaw, pitch, DT, true, 10.0f, 0.75f, EasingMode.EASE_IN_OUT);
    }

    @Test
    void enteringBedBlendsFromStandingCameraAndConvergesOnVanilla() {
        SleepTransitionController c = new SleepTransitionController();
        for (int i = 0; i < 5; i++) step(c, false, 10.0, 65.62, 10.0, 45.0f, 20.0f);

        // First sleeping frame: vanilla snaps to bed height and bed-facing rotation.
        boolean blended = step(c, true, 10.5, 64.2, 10.5, 180.0f, 0.0f);
        assertTrue(blended);
        assertEquals(65.62, c.getY(), 0.05, "starts at the old camera, no snap");
        assertEquals(45.0f, c.getYaw(), 3.0f);

        boolean ended = false;
        for (int i = 0; i < 200; i++) {
            boolean b = step(c, true, 10.5, 64.2, 10.5, 180.0f, 0.0f);
            if (!b) { ended = true; break; }
            assertTrue(c.getY() <= 65.63 && c.getY() >= 64.19, "stays between old and new camera");
        }
        assertTrue(ended, "blend must finish");
        assertFalse(c.isBlending());
    }

    @Test
    void wakingBlendsBackAndDoesNotRunWhenDisabled() {
        SleepTransitionController c = new SleepTransitionController();
        for (int i = 0; i < 5; i++) step(c, true, 0.0, 64.2, 0.0, 180.0f, 0.0f);
        assertTrue(step(c, false, 0.5, 65.62, 1.5, 180.0f, 10.0f));
        assertEquals(64.2, c.getY(), 0.05);

        SleepTransitionController off = new SleepTransitionController();
        for (int i = 0; i < 5; i++) off.update(false, 0, 65, 0, 0, 0, DT, false, 10.0f, 0.75f, EasingMode.EASE_IN_OUT);
        assertFalse(off.update(true, 0, 64, 0, 90, 0, DT, false, 10.0f, 0.75f, EasingMode.EASE_IN_OUT));
    }

    @Test
    void hugeJumpsAreNotBlended() {
        SleepTransitionController c = new SleepTransitionController();
        for (int i = 0; i < 5; i++) step(c, false, 0.0, 65.0, 0.0, 0.0f, 0.0f);
        assertFalse(step(c, true, 500.0, 65.0, 500.0, 0.0f, 0.0f));
    }

    @Test
    void yawTakesShortestPath() {
        SleepTransitionController c = new SleepTransitionController();
        for (int i = 0; i < 5; i++) step(c, false, 0.0, 65.0, 0.0, 170.0f, 0.0f);
        step(c, true, 0.0, 64.2, 0.0, -170.0f, 0.0f);
        // Halfway through the blend the yaw must be near +/-180, never near 0.
        for (int i = 0; i < 18; i++) step(c, true, 0.0, 64.2, 0.0, -170.0f, 0.0f);
        assertTrue(Math.abs(Math.abs(c.getYaw()) - 180.0f) < 15.0f, "yaw = " + c.getYaw());
    }
}
