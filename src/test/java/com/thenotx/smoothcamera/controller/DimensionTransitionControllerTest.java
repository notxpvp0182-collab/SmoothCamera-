package com.thenotx.smoothcamera.controller;

import com.thenotx.smoothcamera.controller.DimensionTransitionController.Dim;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DimensionTransitionControllerTest {
    private static final float DT = 1.0f / 60.0f;

    private static final DimensionTransitionController.Settings ON = new DimensionTransitionController.Settings() {
        public boolean portalEnabled() { return true; }
        public float portalDurationSeconds() { return 0.9f; }
        public float portalSmoothnessValue() { return 0.75f; }
        public boolean endEnabled() { return true; }
        public float endDurationSeconds() { return 2.2f; }
        public float endHeightBlocks() { return 7.0f; }
    };

    private static void run(DimensionTransitionController c, float seconds, boolean loading) {
        int steps = Math.round(seconds / DT);
        for (int i = 0; i < steps; i++) {
            c.update(DT, loading, ON);
        }
    }

    @Test
    void portalIrisClosesWhileInPortalAndNeverSticksAfterArrival() {
        DimensionTransitionController c = new DimensionTransitionController();
        // 4 seconds standing in the portal: nausea ramps 0 -> 1
        for (int i = 0; i < 240; i++) {
            c.onNausea(Math.min(1.0f, i / 240.0f));
            c.update(DT, false, ON);
        }
        assertTrue(c.getPortalCoverage() > 0.5f, "iris should be mostly closed before the teleport");

        c.onDimensionChanged(Dim.OVERWORLD, Dim.NETHER, ON);
        c.onNausea(0.0f);
        run(c, 0.5f, true); // still loading terrain
        assertTrue(c.getPortalCoverage() > 0.99f, "stays closed while loading");

        run(c, 3.0f, false); // finished loading: must open and disappear
        assertEquals(0.0f, c.getPortalCoverage(), 1.0e-6f);
        assertFalse(c.isPortalVisible());
    }

    @Test
    void portalIsReleasedEvenIfLoadingNeverFinishes() {
        DimensionTransitionController c = new DimensionTransitionController();
        c.onDimensionChanged(Dim.OVERWORLD, Dim.NETHER, ON);
        run(c, 10.0f, true);
        assertFalse(c.isPortalVisible(), "hard time limit must clear the overlay");
    }

    @Test
    void leavingPortalWithoutTeleportFadesOut() {
        DimensionTransitionController c = new DimensionTransitionController();
        for (int i = 0; i < 60; i++) { c.onNausea(0.6f); c.update(DT, false, ON); }
        assertTrue(c.getPortalCoverage() > 0.1f);
        c.onNausea(0.0f);
        run(c, 2.0f, false);
        assertFalse(c.isPortalVisible());
    }

    @Test
    void endFallStartsHighDescendsMonotonicallyAndLandsAtZero() {
        DimensionTransitionController c = new DimensionTransitionController();
        c.onDimensionChanged(Dim.OVERWORLD, Dim.END, ON);
        assertEquals(7.0f, c.getEndCameraYOffset(), 1.0e-5f);
        assertEquals(1.0f, c.getEndFade(), 1.0e-5f);

        run(c, 0.2f, false); // leaves the pending state
        float last = c.getEndCameraYOffset();
        assertTrue(last <= 7.0f + 1.0e-4f);
        boolean landed = false;
        for (int i = 0; i < 600; i++) {
            c.update(DT, false, ON);
            float y = c.getEndCameraYOffset();
            assertTrue(y <= last + 0.01f, "camera must never move back up");
            assertTrue(y >= 0.0f, "camera must never go below the real position");
            last = y;
            if (!c.isEndActive()) { landed = true; break; }
        }
        assertTrue(landed, "fall must finish");
        assertEquals(0.0f, c.getEndCameraYOffset(), 1.0e-6f);
        assertEquals(0.0f, c.getEndPitchOffset(), 1.0e-6f);
        assertEquals(0.0f, c.getEndFovBonus(), 1.0e-6f);
    }

    @Test
    void fallProgressHasContinuousVelocityAndEndpoints() {
        assertEquals(0.0f, DimensionTransitionController.fallProgress(0.0f), 1.0e-6f);
        assertEquals(1.0f, DimensionTransitionController.fallProgress(1.0f), 1.0e-6f);
        float prev = 0.0f;
        float prevStep = 0.0f;
        for (int i = 1; i <= 1000; i++) {
            float f = DimensionTransitionController.fallProgress(i / 1000.0f);
            float step = f - prev;
            assertTrue(step >= -1.0e-4f, "monotonic");
            if (i > 1) {
                assertTrue(Math.abs(step - prevStep) < 0.004f, "no sudden velocity jump at i=" + i);
            }
            prev = f;
            prevStep = step;
        }
    }

    @Test
    void endIsReleasedEvenIfLoadingNeverFinishes() {
        DimensionTransitionController c = new DimensionTransitionController();
        c.onDimensionChanged(Dim.OVERWORLD, Dim.END, ON);
        run(c, 12.0f, true);
        assertFalse(c.isActive(), "hold limit + fall duration must release the screen");
    }
}
