package dev.loadweave;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DevicePolicyTest {
    private static final long GIB = 1L << 30;

    @Test
    void pacingNeedsTheTestedHardware() {
        assertTrue(DevicePolicy.pacing("Windows 11", "NVIDIA", true, 16));
        assertFalse(DevicePolicy.pacing("Windows 11", "AMD", true, 16));
        assertFalse(DevicePolicy.pacing("Windows 11", "NVIDIA", false, 16));
        assertFalse(DevicePolicy.pacing("Linux", "NVIDIA", true, 16));
        assertFalse(DevicePolicy.pacing("Windows 11", "NVIDIA", true, 4));
    }

    @Test
    void windowImagesFitTheirLimits() {
        assertEquals(6, DevicePolicy.imageCount(3, 0, 1920, 1080, 8 * GIB));
        assertEquals(4, DevicePolicy.imageCount(3, 4, 1920, 1080, 8 * GIB));
        assertEquals(3, DevicePolicy.imageCount(3, 0, 3840, 2160, GIB));
        assertEquals(3, DevicePolicy.imageCount(3, 0, 0, 0, 8 * GIB));
        assertEquals(8, DevicePolicy.imageCount(8, 0, 1920, 1080, 8 * GIB));
    }
}
