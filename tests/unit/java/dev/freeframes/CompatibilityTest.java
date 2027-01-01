package dev.freeframes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class CompatibilityTest {
    @Test
    void everythingRunsOnTheMainVersion() {
        assertEquals(EnumSet.allOf(Feature.class), new Compatibility(true, 16).available());
    }

    @Test
    void followsTheComputerAndTheGame() {
        assertNull(new Compatibility(false, 16).unavailable(Feature.PACING));
        assertEquals("version", new Compatibility(false, 16).unavailable(Feature.RELOAD_FIX));
        assertEquals("version", new Compatibility(false, 16).unavailable(Feature.MOTION));
        assertNull(new Compatibility(false, 16).unavailable(Feature.MESHES));
        assertNull(new Compatibility(true, 2).unavailable(Feature.PACING));
        assertEquals("cpu", new Compatibility(true, 2).unavailable(Feature.REPORT));
    }
}
