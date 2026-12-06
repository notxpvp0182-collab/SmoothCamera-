package com.thenotx.smoothcamera.math;

import com.thenotx.smoothcamera.config.EasingMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmoothInterpolationTest {
    @Test
    void clampKeepsValuesInRange() {
        assertEquals(0.0f, SmoothInterpolation.clamp(-5.0f, 0.0f, 1.0f));
        assertEquals(1.0f, SmoothInterpolation.clamp(5.0f, 0.0f, 1.0f));
        assertEquals(0.5f, SmoothInterpolation.clamp(0.5f, 0.0f, 1.0f));
    }

    @Test
    void lerpAngleTakesShortestPath() {
        assertEquals(180.0f, SmoothInterpolation.lerpAngle(170.0f, -170.0f, 0.5f), 0.0001f);
        float mid = SmoothInterpolation.lerpAngle(170.0f, 190.0f, 0.5f);
        assertEquals(180.0f, mid, 0.0001f);
        assertEquals(10.0f, SmoothInterpolation.wrapDegrees(SmoothInterpolation.lerpAngle(350.0f, 30.0f, 0.5f)), 0.0001f);
    }

    @Test
    void approachConvergesWithoutOvershoot() {
        float value = 0.0f;
        for (int i = 0; i < 600; i++) {
            float next = SmoothInterpolation.approach(value, 1.0f, 1.0f / 60.0f, 12.0f, 0.6f, EasingMode.EASE_OUT);
            assertTrue(next >= value && next <= 1.0f, "monotonic and bounded");
            value = next;
        }
        assertEquals(1.0f, value, 0.001f);
    }

    @Test
    void evaluateProgressHasExactEndpoints() {
        for (EasingMode mode : EasingMode.values()) {
            assertEquals(0.0f, SmoothInterpolation.evaluateProgress(0.0f, 0.8f, mode), 1.0e-6f);
            assertEquals(1.0f, SmoothInterpolation.evaluateProgress(1.0f, 0.8f, mode), 1.0e-6f);
        }
    }
}
