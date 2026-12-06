package com.thenotx.smoothcamera.update;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionUtilTest {
    @Test
    void coreStripsPrefixAndBuildMetadata() {
        assertEquals("1.2.3", VersionUtil.core("v1.2.3+mc1.21.11"));
        assertEquals("1.2.3-beta.1", VersionUtil.core("1.2.3-beta.1"));
        assertEquals("", VersionUtil.core(null));
    }

    @Test
    void compareOrdersNumerically() {
        assertTrue(VersionUtil.compare("1.10.0", "1.9.9") > 0);
        assertTrue(VersionUtil.compare("1.1.0", "1.1.0+mc1.21.11") == 0);
        assertTrue(VersionUtil.compare("1.0.0", "1.0.1") < 0);
        assertTrue(VersionUtil.compare("v2.0", "1.99.99") > 0);
    }

    @Test
    void preReleaseSortsBeforeRelease() {
        assertTrue(VersionUtil.compare("1.2.0-beta.1", "1.2.0") < 0);
        assertTrue(VersionUtil.compare("1.2.0", "1.2.0-rc.1") > 0);
    }

    @Test
    void assetMatchRequiresExactMinecraftVersion() {
        assertTrue(VersionUtil.assetMatchesMinecraft("smoothcamera-1.1.0+mc1.21.11.jar", "1.21.11"));
        assertFalse(VersionUtil.assetMatchesMinecraft("smoothcamera-1.1.0+mc1.21.11.jar", "1.21.1"));
        assertFalse(VersionUtil.assetMatchesMinecraft("smoothcamera-1.1.0+mc1.21.1.jar", "1.21.11"));
        assertFalse(VersionUtil.assetMatchesMinecraft(null, "1.21.11"));
    }
}
